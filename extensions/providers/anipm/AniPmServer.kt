// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import site.anikitty.app.data.skip.SkipInterval
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.data.skip.malIdFromTitleHint
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device **ani.pm** resolve against the public Partner / Player API
 * documented at https://ani.nz/developers.
 *
 * Catalogue (brand mirrors — `ani.nz` first):
 * 1. Resolve MAL (`mal:` hint, `/api/partner/v1/lookup?anilist=`, or
 *    `/api/partner/v1/titles?q=`)
 *
 * Native Media3 HLS — soft brand `/api/session` race first (405/501 = Settlar
 * only, no demote), then AnimePapa Player API:
 * 2. `POST /api/session` `{ malId, episode }` → short-lived token
 * 3. Play `/playlists/{mal}_ep{n}/master.direct.pls?lang={sub|dub}&t=…`
 *    (the `<lane>.direct.pls` fallback is video-only on remuxed titles)
 *
 * When a brand edge CF-challenges OkHttp, [cfClearance] loads the apex in a
 * hidden WebView, harvests `cf_clearance`, and seeds [jar] so Partner
 * catalogue retries hit JSON instead of the challenge page. One card —
 * never a second site. Media3 needs [AnipmXorDataSource] for PNG XOR.
 */
class AniPmServer(
    private val cache: ResolveCache? = null,
    private val jar: MemoryCookieJar = MemoryCookieJar(),
    http: OkHttpClient? = null,
    private val cfClearance: AnipmCfClearance = AnipmCfClearance.Noop,
) : StreamResolver {
    private val http: OkHttpClient = http ?: defaultClient(jar)

    override val server = StreamServer(
        id = ID,
        name = NAME,
        description = "anipm.pk Partner catalogue + Papa HLS. One card.",
        iconUrl = ICON,
        siteUrl = SITE,
    )

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val startedAt = System.nanoTime()
        val lang = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
        val watchUrl = cache?.getShow(ID, anilistId)?.watchUrl
        val brand = anipmOrderedOrigins(
            anipmUsableOrigins(BRAND_ORIGINS),
            watchUrl,
        )
        val fallback = anipmOrderedOrigins(
            anipmUsableOrigins(FALLBACK_ORIGINS),
            watchUrl,
        )
        // Partner catalogue on brand (CF-cleared) + Papa /api/v1 as backup.
        // resolveMal may have cleared CF — re-filter so brand open races only
        // usable mirrors (405 no-native stays soft and does not demote).
        // A `mal:` hint is already the right id and costs nothing. When it is
        // present, probe the playback-bootstrap JSON alongside Papa so a
        // missing dub can still fall back to sub without slowing the happy
        // path. Without a hint, the core row is the primary catalogue lookup.
        val hintedMal = malIdFromTitleHint(titleHint)
        val coreProbe = if (hintedMal > 0) async { anipmCoreInfo(anilistId) } else null
        val core = if (hintedMal > 0) null else anipmCoreInfo(anilistId)
        val bootMal = core?.malId ?: 0
        val catalogue = when {
            hintedMal > 0 -> AnipmCatalogueHit(malId = hintedMal)
            bootMal > 0 -> AnipmCatalogueHit(malId = bootMal)
            else -> resolveMal(anilistId, titleHint, brand + fallback)
        }
        val malId = catalogue.malId
        val altLang = if (lang == "dub") "sub" else "dub"
        val lastError = AtomicReference(MISSING)
        // A lane whose first segment object is shorter than the playlist's byte
        // range answers 416 on chunk one and takes the whole source down with
        // it. Prove the object before a lane is committed, then take the other
        // audio lane instead of handing Media3 something that cannot play.
        val laneBroken = AtomicBoolean(false)
        val altLaneBroken = AtomicBoolean(false)
        val brandLive = anipmUsableOrigins(brand)
        val fallbackLive = anipmUsableOrigins(fallback).ifEmpty { FALLBACK_ORIGINS }

        // Papa first. The brand lane can open a hidden WebView for Cloudflare,
        // which is expensive on a phone and is unnecessary when Papa has HLS.
        var papaHit = openFirstOnOrigins(
            origins = fallbackLive,
            malId = malId,
            episode = episode,
            lang = lang,
            brandLane = false,
            lastError = lastError,
            laneBroken = laneBroken,
        )
        // The core probe runs alongside Papa. Use it even when Papa returned a
        // playlist: a dub lane can exist but be video-only or past its released
        // episode count. The core row is the authority for Sub/Dub availability,
        // so prefer the other lane when the requested one has not landed.
        val coreWait = if (papaHit == null) CORE_FALLBACK_AWAIT_MS else CORE_HIT_AWAIT_MS
        val trackSource = core ?: withTimeoutOrNull(coreWait) { coreProbe?.await() }
        coreProbe?.cancel()
        val trackFallback = trackSource != null &&
            !trackSource.hasTrack(lang, episode) &&
            trackSource.hasTrack(altLang, episode)
        if (trackFallback) {
            val altHit = openFirstOnOrigins(
                origins = fallbackLive,
                malId = malId,
                episode = episode,
                lang = altLang,
                brandLane = false,
                lastError = lastError,
                laneBroken = altLaneBroken,
            )
            if (altHit != null) papaHit = altHit
        }
        // The requested lane opened a playlist but its first segment object is
        // truncated. Take the other audio lane before spending the brand budget
        // on a lane already known to be unplayable.
        if (papaHit == null && laneBroken.get() && !trackFallback) {
            papaHit = openFirstOnOrigins(
                origins = fallbackLive,
                malId = malId,
                episode = episode,
                lang = altLang,
                brandLane = false,
                lastError = lastError,
                laneBroken = altLaneBroken,
            )
        }
        // Both audio lanes are truncated — fail now so the source race moves on
        // instead of handing the player a source that 416s on its first chunk.
        val bothLanesBroken = laneBroken.get() && altLaneBroken.get()
        val brandHit = if (papaHit == null && !bothLanesBroken) {
            // Papa missed, so the brand is the only chance left. Do not cut it
            // off at the 1.2s soft probe: give it whatever remains inside the
            // 7.5s resolve race, enough for a Cloudflare clear + session.
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            val brandBudget = (RESOLVE_TIMEOUT_MS - 1_000L - elapsedMs)
                .coerceIn(BRAND_SOFT_OPEN_TIMEOUT_MS, BRAND_OPEN_TIMEOUT_MS)
            // A broken requested lane must never be retried on the brand edges.
            val brandLang = if (laneBroken.get()) altLang else lang
            var hit = openBestOnOrigins(
                origins = brandLive,
                malId = malId,
                episode = episode,
                lang = brandLang,
                brandLane = true,
                lastError = lastError,
                openTimeoutMs = brandBudget,
                softMissOnTimeout = brandBudget < BRAND_OPEN_TIMEOUT_MS,
                laneBroken = altLaneBroken,
            )
            if (hit == null && trackFallback && brandLang != altLang) {
                hit = openBestOnOrigins(
                    origins = brandLive,
                    malId = malId,
                    episode = episode,
                    lang = altLang,
                    brandLane = true,
                    lastError = lastError,
                    openTimeoutMs = brandBudget,
                    softMissOnTimeout = brandBudget < BRAND_OPEN_TIMEOUT_MS,
                    laneBroken = altLaneBroken,
                )
            }
            hit
        } else {
            null
        }
        val winner = papaHit ?: brandHit ?: error(lastError.get())
        // Papa may win HLS — still pin Partner brand embed for next-Play affinity.
        cache?.putShow(
            ID,
            anilistId,
            malId.toString(),
            anipmResolveWatchUrl(winner, malId, catalogue.embedUrl),
        )
        if (!winner.brand) AnipmOriginHealth.markOk(winner.origin)
        namedByServer(listOf(winner.source), server.name)
    }

    /** First successful open on [origins] (Papa lane — sequential, not raced). */
    private suspend fun openFirstOnOrigins(
        origins: List<String>,
        malId: Int,
        episode: Int,
        lang: String,
        brandLane: Boolean,
        lastError: AtomicReference<String>,
        laneBroken: AtomicBoolean? = null,
    ): AnipmOriginHit? {
        for (origin in origins) {
            val attemptStarted = System.nanoTime()
            coroutineContext.ensureActive()
            val opened = runCatching {
                openOnOrigin(origin, malId, episode, lang)
            }.getOrElse { err ->
                // Brand win cancels this lane mid-OkHttp — do not demote Papa.
                if (err is CancellationException) throw err
                if (err.message == LANE_BROKEN) laneBroken?.set(true)
                rememberOpenFailure(origin, err, lastError)
                null
            }
            if (opened != null) {
                AnipmOriginHealth.markOk(origin)
                return AnipmOriginHit(
                    origin = origin,
                    source = opened,
                    brand = brandLane,
                    height = anipmSourceHeight(opened),
                    latencyMs = (System.nanoTime() - attemptStarted) / 1_000_000L,
                )
            }
        }
        return null
    }

    private suspend fun openBestOnOrigins(
        origins: List<String>,
        malId: Int,
        episode: Int,
        lang: String,
        brandLane: Boolean,
        lastError: AtomicReference<String>,
        openTimeoutMs: Long = BRAND_OPEN_TIMEOUT_MS,
        softMissOnTimeout: Boolean = false,
        laneBroken: AtomicBoolean? = null,
    ): AnipmOriginHit? {
        if (origins.isEmpty()) return null
        val hits = coroutineScope {
            origins.map { origin ->
                async {
                    val started = System.nanoTime()
                    val opened = withTimeoutOrNull(openTimeoutMs) {
                        // Do not let runCatching swallow the timeout's own
                        // CancellationException: that would cancel the whole
                        // brand race instead of soft-missing one edge.
                        try {
                            Result.success(openOnOrigin(origin, malId, episode, lang))
                        } catch (err: CancellationException) {
                            throw err
                        } catch (err: Throwable) {
                            Result.failure(err)
                        }
                    }
                    when {
                        opened == null -> {
                            if (softMissOnTimeout) {
                                // Soft brand budget — leave Partner catalogue healthy for Papa.
                                if (lastError.get() != BLOCKED) lastError.set(MISSING)
                            } else {
                                // Hung edge — demote so the next Play skips it.
                                AnipmOriginHealth.markChallenged(origin)
                                if (lastError.get() != BLOCKED) lastError.set(BLOCKED)
                            }
                            null
                        }
                        opened.isSuccess -> {
                            val source = opened.getOrThrow()
                            AnipmOriginHealth.markOk(origin)
                            AnipmOriginHit(
                                origin = origin,
                                source = source,
                                brand = brandLane,
                                height = anipmSourceHeight(source),
                                latencyMs = (System.nanoTime() - started) / 1_000_000L,
                            )
                        }
                        else -> {
                            val err = opened.exceptionOrNull()!!
                            if (err is CancellationException) throw err
                            if (err.message == LANE_BROKEN) laneBroken?.set(true)
                            rememberOpenFailure(origin, err, lastError)
                            null
                        }
                    }
                }
            }.awaitAll().filterNotNull()
        }
        return anipmPickBestHit(hits)
    }

    private fun rememberOpenFailure(
        origin: String,
        err: Throwable,
        lastError: AtomicReference<String>,
    ) {
        val msg = err.message?.takeIf { it.isNotBlank() } ?: MISSING
        // Settlar-only brand edges (405) — soft miss, keep Partner catalogue healthy.
        if (msg == NO_NATIVE) {
            if (lastError.get() != BLOCKED) lastError.set(MISSING)
            return
        }
        if (msg == BLOCKED || isHardProviderFailure(msg)) {
            AnipmOriginHealth.markChallenged(origin)
            lastError.set(BLOCKED)
        } else if (lastError.get() != BLOCKED) {
            lastError.set(msg)
        }
    }

    /**
     * AniPm's core JSON returns the MAL id (plus per-track episode counts) by
     * AniList id without Partner lookup. It is the cheapest trustworthy
     * bootstrap, so a denied Partner edge cannot delay a playable title.
     */
    private suspend fun anipmCoreInfo(anilistId: Int): AnipmCoreInfo? {
        AnipmCoreCache.get(anilistId)?.let { return it }
        if (AnipmCoreCache.recentlyMissed(anilistId)) return null
        val deadline = System.nanoTime() + CORE_BOOTSTRAP_TOTAL_MS * 1_000_000L
        // anipm.pk leads, but ani.pm / ani.vg answer the same core JSON and are
        // often the edge that is not challenged. Try them inside one budget.
        for (origin in CORE_ORIGINS) {
            if (!AnipmOriginHealth.shouldTry(origin)) continue
            val remainingMs = (deadline - System.nanoTime()) / 1_000_000L
            if (remainingMs <= 250L) break
            val budgetMs = minOf(CORE_BOOTSTRAP_TIMEOUT_MS, remainingMs)
            val body = withTimeoutOrNull(budgetMs) {
                get("$origin/api/anime/ani/$anilistId?phase=core", jsonHeaders(origin))
            }
            if (body == null || body.code !in 200..299) {
                if (body != null && anipmChallenged(body.code, body.text)) {
                    AnipmOriginHealth.markChallenged(origin)
                }
                continue
            }
            val info = runCatching { anipmCoreInfoFromJson(body.text) }.getOrNull()
            if (info == null || info.malId <= 0) continue
            AnipmOriginHealth.markOk(origin)
            AnipmCoreCache.put(anilistId, info)
            return info
        }
        AnipmCoreCache.miss(anilistId)
        return null
    }

    /** Last JSON-only route when Partner lookup is challenged. */
    private suspend fun anipmCoreMalId(anilistId: Int): Int =
        anipmCoreInfo(anilistId)?.malId ?: 0

    private suspend fun resolveMal(
        anilistId: Int,
        titleHint: String?,
        origins: List<String>,
    ): AnipmCatalogueHit {
        // Cache / mal: hint give a MAL id fast — but only short-circuit when the
        // watch URL is already a Partner brand embed. A stale Papa CDN pin (or
        // null) must still hit /api/partner/v1 so next-Play affinity sticks.
        var knownMal = 0
        cache?.getShow(ID, anilistId)?.let { cached ->
            val mal = cached.siteId.toIntOrNull()?.takeIf { it > 0 } ?: return@let
            knownMal = mal
            val watch = cached.watchUrl?.trim().orEmpty()
            if (anipmIsBrandEmbedUrl(watch)) {
                return AnipmCatalogueHit(malId = mal, embedUrl = watch)
            }
        }
        malIdFromTitleHint(titleHint).takeIf { it > 0 }?.let { hint ->
            if (knownMal <= 0) knownMal = hint
        }

        var reachable = false
        // Partner catalogue on brand; Papa keeps legacy /api/v1. On CF, clear
        // once via WebView then retry before demoting the origin.
        for (origin in origins) {
            if (!AnipmOriginHealth.shouldTry(origin)) continue
            val lookupUrl = anipmLookupUrl(origin, anilistId)
            var lookup = get(lookupUrl, jsonHeaders(origin))
            if (anipmChallenged(lookup.code, lookup.text)) {
                lastBlocked = true
                if (clearCloudflare(origin)) {
                    lookup = get(lookupUrl, jsonHeaders(origin))
                }
            }
            when {
                anipmChallenged(lookup.code, lookup.text) -> {
                    lastBlocked = true
                    AnipmOriginHealth.markChallenged(origin)
                    continue
                }
                lookup.code in 200..299 -> {
                    reachable = true
                    AnipmOriginHealth.markOk(origin)
                    anipmCatalogueFromLookup(lookup.text, anilistId)?.let { return it }
                }
                lookup.code != 404 -> reachable = true
            }
        }

        // Cache / mal: hint already pinned a MAL id — never fuzzy /titles.
        // A same-named film or sequel can return before knownMal and stick
        // ResolveCache + playback to the wrong title when anilist lookup misses.
        if (!anipmShouldFuzzyTitles(knownMal)) {
            return AnipmCatalogueHit(malId = knownMal)
        }

        // Last JSON-only route: anipm.pk's core endpoint answers by AniList id
        // even when Partner lookup is challenged.
        val apiMal = anipmCoreMalId(anilistId)
        if (apiMal > 0) return AnipmCatalogueHit(malId = apiMal)

        val titles = anipmTitles(titleHint)
        if (titles.isNotEmpty()) {
            for (origin in origins) {
                if (!AnipmOriginHealth.shouldTry(origin)) continue
                for (title in titles) {
                    val titlesUrl = anipmTitlesUrl(origin, title)
                    var body = get(titlesUrl, jsonHeaders(origin))
                    if (anipmChallenged(body.code, body.text)) {
                        lastBlocked = true
                        if (clearCloudflare(origin)) {
                            body = get(titlesUrl, jsonHeaders(origin))
                        }
                    }
                    if (anipmChallenged(body.code, body.text)) {
                        lastBlocked = true
                        AnipmOriginHealth.markChallenged(origin)
                        break
                    }
                    if (body.code !in 200..299) {
                        if (body.code != 404) reachable = true
                        continue
                    }
                    reachable = true
                    AnipmOriginHealth.markOk(origin)
                    anipmCatalogueFromTitles(body.text, anilistId, title)?.let { return it }
                }
            }
        }
        if (titles.isEmpty()) {
            error(if (reachable || lastBlocked) MISSING else "ani.pm needs a title or MAL id to find this show.")
        }
        error(if (lastBlocked && !reachable) BLOCKED else MISSING)
    }

    @Volatile
    private var lastBlocked: Boolean = false

    /** One WebView clearance at a time per origin — parallel brand opens share it. */
    private val clearanceLocks = ConcurrentHashMap<String, Mutex>()

    /**
     * Run the WebView CF bridge and seed [jar]. Returns true when OkHttp can
     * retry the brand edge with a fresh `cf_clearance` cookie.
     */
    private suspend fun clearCloudflare(origin: String): Boolean {
        if (cfClearance === AnipmCfClearance.Noop) return false
        val key = origin.trimEnd('/').lowercase()
        val lock = clearanceLocks.getOrPut(key) { Mutex() }
        return lock.withLock {
            withTimeoutOrNull(CF_CLEAR_BUDGET_MS) {
                val cleared = cfClearance.clear(origin) ?: return@withTimeoutOrNull false
                jar.seed(cleared.origin, cleared.cookies)
                AnipmOriginHealth.markOk(origin)
                true
            } ?: false
        }
    }

    private suspend fun openOnOrigin(
        origin: String,
        malId: Int,
        episode: Int,
        lang: String,
        clearanceAttempted: Boolean = false,
    ): PlayableSource {
        coroutineContext.ensureActive()
        val embedRef = "$origin/embed/mal/$malId/$episode/$lang"
        // Session-first: Papa answers /api/session without an HTML warm. Brand
        // edges that CF-challenge get one WebView clearance then a single retry.
        var session = runCatching {
            postSession(origin, malId, episode, lang, embedRef)
        }.getOrElse { first ->
            if (first is CancellationException) throw first
            // Brand Partner surface rejects native session — do not burn a
            // WebView clearance or HTML warm chasing a Settlar-only edge.
            if (first.message == NO_NATIVE) throw first
            // A 404 from /api/session is a real absent episode, not a wall.
            if (first.message == MISSING) throw first
            val blocked = first.message == BLOCKED || isHardProviderFailure(first.message)
            if (blocked && !clearanceAttempted && clearCloudflare(origin)) {
                return openOnOrigin(origin, malId, episode, lang, clearanceAttempted = true)
            }
            val page = get(embedRef, htmlHeaders(origin, "$origin/"))
            if (page.code == 0) error(TRANSIENT)
            if (anipmChallenged(page.code, page.text)) {
                if (clearanceAttempted || !clearCloudflare(origin)) error(BLOCKED)
                return openOnOrigin(origin, malId, episode, lang, clearanceAttempted = true)
            }
            if (page.code == 404) error(MISSING)
            if (page.code !in 200..299) error(BLOCKED)
            runCatching {
                postSession(origin, malId, episode, lang, embedRef)
            }.getOrElse { second ->
                if (second is CancellationException) throw second
                if (second.message == NO_NATIVE) throw second
                if (second.message == MISSING) throw second
                throw first
            }
        }
        // Prefer the master: remuxed titles keep audio in a separate rendition
        // and their `<lane>.direct.pls` is video-only. Older edges without a
        // master fall back to the language media playlist.
        var masterLane = true
        var mediaUrl = anipmMediaPlaylistUrl(origin, malId, episode, lang, session.token)
        // Skip times and subtitles only need the session token, so they run
        // beside the playlist instead of after it — the source reaches Media3
        // one RTT sooner. A re-minted token refetches the subtitle list.
        val (playlist, skip, tracks) = coroutineScope {
            val tokenAtLaunch = session.token
            val skipAsync = async { loadSkip(origin, malId, episode, lang, embedRef) }
            val subsAsync = async {
                loadSubtitles(origin, malId, episode, lang, tokenAtLaunch, embedRef)
            }
            var body = get(mediaUrl, mediaHeaders(origin, embedRef), PLAYLIST_TIMEOUT_MS)
            if (masterLane && (
                    body.code == 404 ||
                        (body.code in 200..299 && !anipmIsHls(body.text))
                    )
            ) {
                masterLane = false
                mediaUrl = anipmDirectMediaPlaylistUrl(origin, malId, episode, lang, session.token)
                body = get(mediaUrl, mediaHeaders(origin, embedRef), PLAYLIST_TIMEOUT_MS)
            }
            // Papa tokens are short-lived. A 401/403 is usually an expired session,
            // not a blocked origin; mint one fresh token before giving up. A 5xx is
            // usually an edge hiccup, so retry the playlist once either way.
            if (body.code == 401 || body.code == 403 || body.code in 500..599) {
                if (body.code == 401 || body.code == 403) {
                    AnipmSessionCache.remove(origin, malId, episode, lang)
                    session = runCatching {
                        postSession(origin, malId, episode, lang, embedRef)
                    }.getOrElse { err ->
                        if (err is CancellationException) throw err
                        error(BLOCKED)
                    }
                    mediaUrl = if (masterLane) {
                        anipmMediaPlaylistUrl(origin, malId, episode, lang, session.token)
                    } else {
                        anipmDirectMediaPlaylistUrl(origin, malId, episode, lang, session.token)
                    }
                }
                body = get(mediaUrl, mediaHeaders(origin, embedRef), PLAYLIST_TIMEOUT_MS)
            }
            if (anipmChallenged(body.code, body.text)) {
                if (clearanceAttempted || !clearCloudflare(origin)) error(BLOCKED)
                body = get(mediaUrl, mediaHeaders(origin, embedRef), PLAYLIST_TIMEOUT_MS)
            }
            if (anipmChallenged(body.code, body.text)) error(BLOCKED)
            if (body.code == 0) error(TRANSIENT)
            if (body.code in 500..599) error(TRANSIENT)
            if (body.code == 404) error(MISSING)
            if (body.code !in 200..299) error(BLOCKED)
            if (!anipmIsHls(body.text)) error(MISSING)
            val subs = if (session.token != tokenAtLaunch) {
                loadSubtitles(origin, malId, episode, lang, session.token, embedRef)
            } else {
                subsAsync.await()
            }
            Triple(body, skipAsync.await(), subs)
        }
        // Prove the first segment object before this lane is committed. A
        // truncated upload answers 416 on chunk one, and Media3 then fails the
        // whole source — the other audio lane is the better answer.
        if (anipmLaneTruncated(mediaUrl, playlist.text, mediaHeaders(origin, embedRef))) {
            error(LANE_BROKEN)
        }
        val fields = BuiltInSourceMeta.aninz(anipmBestVariant(playlist.text), lang)
        return PlayableSource(
            url = mediaUrl,
            headers = mediaHeaders(origin, embedRef),
            label = fields.quality ?: if (lang == "dub") "DUB" else "SUB",
            // PNG HLS trailer + single-byte XOR — same wire as AnimePapa / HinataTV.
            stripBytes = 0,
            pngXor = true,
            hls = true,
            quality = fields.quality,
            audio = fields.audio ?: if (lang == "dub") "DUB" else "SUB",
            skip = skip,
            subtitles = tracks,
            audioLanguage = requestedAudioLanguage(lang),
            serverName = server.name,
        )
    }

    /**
     * True when a playlist this lane plays from advertises a byte range its
     * object cannot satisfy. A multivariant playlist is followed to the
     * variants / renditions it points at (capped), so the remuxed audio lane is
     * covered too. Every answer that is not positive proof of a short object
     * reads as healthy — nothing that plays today may start failing here.
     */
    private suspend fun anipmLaneTruncated(
        mediaUrl: String,
        playlist: String,
        headers: Map<String, String>,
    ): Boolean {
        val referenced = anipmReferencedPlaylists(playlist, mediaUrl)
        if (referenced.isEmpty()) {
            return anipmSegmentTruncated(playlist, mediaUrl, headers)
        }
        return coroutineScope {
            referenced.map { url ->
                async {
                    val body = get(url, headers, LANE_PROBE_TIMEOUT_MS)
                    if (body.code !in 200..299 || !anipmIsHls(body.text)) return@async false
                    anipmSegmentTruncated(body.text, url, headers)
                }
            }.awaitAll().any { it }
        }
    }

    /** Probe the first ranged segment of one media playlist. */
    private suspend fun anipmSegmentTruncated(
        playlist: String,
        playlistUrl: String,
        headers: Map<String, String>,
    ): Boolean {
        val segment = anipmFirstRangedSegment(playlist, playlistUrl) ?: return false
        return anipmSegmentObjectShort(http, segment, headers, LANE_PROBE_TIMEOUT_MS)
    }

    private suspend fun postSession(
        origin: String,
        malId: Int,
        episode: Int,
        lang: String,
        referer: String,
    ): AnipmSession {
        AnipmSessionCache.get(origin, malId, episode, lang)?.let { return it }
        val body = JSONObject()
            .put("malId", malId)
            .put("episode", episode)
            .toString()
            .toRequestBody("application/json".toMediaType())
        val builder = Request.Builder()
            .url("$origin/api/session")
            .post(body)
        sessionHeaders(origin, referer).forEach { (n, v) -> builder.header(n, v) }
        val response = runCatching { fetchText(builder.build(), SESSION_TIMEOUT_MS) }
            .getOrElse { err ->
                if (err is CancellationException) throw err
                error(TRANSIENT)
            } ?: error(TRANSIENT)
        val text = response.text
        if (anipmChallenged(response.code, text)) error(BLOCKED)
        if (response.code == 404) error(MISSING)
        // Partner / Settlar-only brand edges reject native Player sessions.
        if (anipmNoNativeSession(response.code)) error(NO_NATIVE)
        if (response.code !in 200..299) {
            val code = runCatching { JSONObject(text).optJSONObject("error")?.optString("code") }
                .getOrNull()
            if (code.equals("media-unavailable", true) || code.equals("source-absent", true)) {
                error(MISSING)
            }
            // Edge hiccup / rate limit — do not hold the origin for 10 min.
            if (response.code in 500..599 || response.code == 429) error(TRANSIENT)
            error(BLOCKED)
        }
        val session = anipmParseSession(text) ?: error(MISSING)
        AnipmSessionCache.put(origin, malId, episode, lang, session)
        return session
    }

    private suspend fun loadSkip(
        origin: String,
        malId: Int,
        episode: Int,
        lang: String,
        referer: String,
    ): SkipTimes {
        val body = get(
            "$origin/api/skip-times/$malId/$episode?dur=0&lang=$lang",
            jsonHeaders(origin, referer),
            SIDECAR_TIMEOUT_MS,
        )
        if (body.code !in 200..299 || anipmChallenged(body.code, body.text)) return SkipTimes()
        return anipmSkip(body.text)
    }

    private suspend fun loadSubtitles(
        origin: String,
        malId: Int,
        episode: Int,
        lang: String,
        token: String,
        referer: String,
    ): List<SubtitleTrack> {
        val body = get(
            "$origin/api/subtitles/$malId/$episode?lang=$lang&t=${enc(token)}",
            jsonHeaders(origin, referer),
            SIDECAR_TIMEOUT_MS,
        )
        if (body.code !in 200..299 || anipmChallenged(body.code, body.text)) return emptyList()
        return anipmSubtitles(body.text, origin, token)
    }

    private suspend fun get(
        url: String,
        headers: Map<String, String>,
        timeoutMs: Long = REQUEST_TIMEOUT_MS,
    ): HttpText {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        val fetched: HttpText? = runCatching { fetchText(builder.build(), timeoutMs) }
            .getOrElse { err ->
                if (err is CancellationException) throw err
                null
            }
        // A timeout / socket miss reads as code 0 — callers already treat that
        // as a transient miss, never as a missing episode.
        return fetched ?: HttpText(0, "")
    }

    /**
     * One request, body included, inside [timeoutMs]. Coroutine cancel and the
     * timeout both cancel the OkHttp call, so a hung edge can never outlive the
     * resolve race — a brand win aborts an in-flight Papa session mint instead of
     * waiting for the CDN round-trip. Null means the budget ran out; IO errors
     * propagate to the caller.
     */
    private suspend fun fetchText(request: Request, timeoutMs: Long): HttpText? =
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<HttpText> { cont ->
                val call = http.newCall(request)
                cont.invokeOnCancellation { call.cancel() }
                try {
                    val text = call.execute()
                        .use { HttpText(it.code, it.body?.string().orEmpty()) }
                    if (cont.isActive) {
                        cont.resume(text)
                    } else {
                        cont.resumeWithException(CancellationException())
                    }
                } catch (err: IOException) {
                    if (cont.isCancelled || call.isCanceled()) {
                        cont.resumeWithException(CancellationException())
                    } else {
                        cont.resumeWithException(err)
                    }
                }
            }
        }

    private fun jsonHeaders(origin: String, referer: String = "$origin/"): Map<String, String> =
        linkedMapOf(
            "Accept" to "application/json",
            "Referer" to referer,
            "Origin" to origin,
            "User-Agent" to USER_AGENT,
            "Accept-Language" to "en-US,en;q=0.9",
        )

    private fun htmlHeaders(origin: String, referer: String): Map<String, String> = linkedMapOf(
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Referer" to referer,
        "Origin" to origin,
        "User-Agent" to USER_AGENT,
        "Accept-Language" to "en-US,en;q=0.9",
        "Sec-Fetch-Dest" to "document",
        "Sec-Fetch-Mode" to "navigate",
        "Sec-Fetch-Site" to "same-origin",
    )

    private fun sessionHeaders(origin: String, referer: String): Map<String, String> = linkedMapOf(
        "Accept" to "application/json",
        "Content-Type" to "application/json",
        "Referer" to referer,
        "Origin" to origin,
        "User-Agent" to USER_AGENT,
        "Accept-Language" to "en-US,en;q=0.9",
    )

    private fun mediaHeaders(origin: String, referer: String): Map<String, String> = linkedMapOf(
        "Accept" to "application/vnd.apple.mpegurl,*/*;q=0.8",
        "Referer" to referer,
        "Origin" to origin,
        "User-Agent" to USER_AGENT,
        "Accept-Language" to "en-US,en;q=0.9",
    )

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private data class HttpText(val code: Int, val text: String)

    companion object {
        const val ID = "anipm"
        /** Store / Race card label — one card for the whole AniPM brand. */
        const val NAME = "AniPM"
        /** Brand icon of the live site. */
        const val ICON = "https://www.google.com/s2/favicons?domain=anipm.pk&sz=128"
        const val MISSING = "ani.pm does not have this episode."
        const val BLOCKED = "ani.pm could not be reached."
        /**
         * Soft miss — brand Partner surface has no native `/api/session`
         * (405/501). Must not demote the origin; Partner catalogue stays warm.
         */
        const val NO_NATIVE = "ani.pm has no native session on this mirror."
        /**
         * Transient network miss. Never demotes an origin for 10 minutes —
         * airplane mode must not poison the brand lane.
         */
        const val TRANSIENT = "ani.pm had a network hiccup."
        /**
         * Soft miss — the lane opened a playlist whose first segment object is
         * shorter than the advertised byte range, so every Range request at that
         * offset answers 416. The origin is healthy and one object was uploaded
         * truncated, so this must never demote an edge for 10 minutes.
         */
        const val LANE_BROKEN = "ani.pm has a truncated segment on this track."
        /**
         * Canonical brand site — the live AniPM origin the app deep-links into
         * (https://anipm.pk). Every brand mirror serves the Partner catalogue.
         */
        const val SITE = "https://anipm.pk"
        /**
         * AnimePapa Player API apex — **not** an ani.pm brand host.
         * Shared with HinataTV; used for native Media3 session + playlists
         * because brand Partner surfaces reject `POST /api/session` (405).
         */
        const val PAPA = "https://animepapa.cyou"
        /**
         * Real ani.pm brand mirrors from the live SPA host allow-list.
         * `ani.nz` leads — public Partner / developers API. Never includes Papa.
         */
        val BRAND_ORIGINS = listOf(
            "https://ani.nz",
            "https://ani.pm",
            "https://ani.vg",
            "https://anipm.pk",
        )
        /** Native HLS Player API (session + PNG-XOR playlists). */
        val FALLBACK_ORIGINS = listOf(PAPA)
        /**
         * Full resolve list: brand Partner catalogue first, Papa HLS last.
         * `ani.nz` / `ani.vg` stay mirrors only — never a second Race card.
         */
        val ORIGINS = BRAND_ORIGINS + FALLBACK_ORIGINS
        /**
         * Cap each parallel brand open. Sized so one WebView CF clear
         * ([CF_CLEAR_BUDGET_MS]) + session still fits inside the Race
         * [RESOLVE_TIMEOUT_MS] window before Papa fallback.
         */
        const val BRAND_OPEN_TIMEOUT_MS = 7_000L
        /**
         * Soft brand `/api/session` probe after Partner catalogue. Must leave
         * headroom inside Race [RESOLVE_TIMEOUT_MS] (7.5s) for Papa HLS —
         * a full [BRAND_OPEN_TIMEOUT_MS] awaitAll starves the fallback.
         */
        const val BRAND_SOFT_OPEN_TIMEOUT_MS = 1_200L
        /** Per-origin cap for the core JSON probe. */
        const val CORE_BOOTSTRAP_TIMEOUT_MS = 2_000L
        /** Whole core-probe budget across mirrors — must fit the resolve race. */
        const val CORE_BOOTSTRAP_TOTAL_MS = 3_500L
        /** Core JSON mirrors: ani.nz 403s this endpoint, the rest answer it. */
        val CORE_ORIGINS = listOf(
            "https://anipm.pk",
            "https://ani.pm",
            "https://ani.vg",
        )
        /** After Papa misses, wait at most this long for the side core probe. */
        const val CORE_FALLBACK_AWAIT_MS = 900L
        /** After Papa wins, a short check still lets core reject a dead lane. */
        const val CORE_HIT_AWAIT_MS = 450L
        /** WebView clearance budget — must finish before [BRAND_OPEN_TIMEOUT_MS]. */
        const val CF_CLEAR_BUDGET_MS = 4_000L
        /**
         * Per-request budgets. Every call is cancelled with the coroutine, so a
         * hung edge can never outlive the Race [RESOLVE_TIMEOUT_MS] window.
         */
        const val REQUEST_TIMEOUT_MS = 5_000L
        /** One `POST /api/session` round-trip. */
        const val SESSION_TIMEOUT_MS = 5_000L
        /** Playlist read, including the master → direct fallback. */
        const val PLAYLIST_TIMEOUT_MS = 6_000L
        /** Skip times / subtitles are optional — never hold a source for them. */
        const val SIDECAR_TIMEOUT_MS = 3_500L
        /**
         * One lane-health round trip (a variant playlist, or the ranged probe on
         * the first segment). Tight: a healthy lane must not feel this check, and
         * a timeout reads as healthy anyway.
         */
        const val LANE_PROBE_TIMEOUT_MS = 2_500L
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private fun defaultClient(jar: MemoryCookieJar): OkHttpClient =
            ProviderHttp.base.newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .retryOnConnectionFailure(true)
                .cookieJar(jar)
                .build()
    }
}

/** Cookies harvested after a WebView Cloudflare / Turnstile clear. */
data class AnipmCfCookies(
    val origin: String,
    val cookies: Map<String, String>,
)

/**
 * Clears Cloudflare on an ani.pm brand apex so OkHttp can talk to the Player
 * API. App wires [AnipmWebCfBridge]; tests use [Noop].
 */
fun interface AnipmCfClearance {
    suspend fun clear(origin: String): AnipmCfCookies?

    object Noop : AnipmCfClearance {
        override suspend fun clear(origin: String): AnipmCfCookies? = null
    }
}

/** One parallel origin open — scored so brand + quality beat a slow fallback. */
internal data class AnipmOriginHit(
    val origin: String,
    val source: PlayableSource,
    val brand: Boolean,
    val height: Int,
    val latencyMs: Long,
)

/**
 * Process-wide CF demotion for ani.pm origins. A challenged brand edge stays
 * out of the parallel wave for [HOLD_MS] so Papa fallback is not blocked by
 * three serial "Just a moment…" RTTs on every Play.
 */
internal object AnipmOriginHealth {
    private val challengedUntil = ConcurrentHashMap<String, Long>()

    fun shouldTry(origin: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val key = origin.trimEnd('/').lowercase()
        val until = challengedUntil[key] ?: return true
        if (until <= nowMs) {
            challengedUntil.remove(key, until)
            return true
        }
        return false
    }

    fun markChallenged(origin: String, nowMs: Long = System.currentTimeMillis()) {
        val key = origin.trimEnd('/').lowercase()
        challengedUntil[key] = nowMs + HOLD_MS
    }

    fun markOk(origin: String) {
        challengedUntil.remove(origin.trimEnd('/').lowercase())
    }

    fun clear() {
        challengedUntil.clear()
    }

    internal const val HOLD_MS = 10 * 60_000L
}

internal fun anipmUsableOrigins(
    origins: List<String>,
    nowMs: Long = System.currentTimeMillis(),
): List<String> = origins.filter { AnipmOriginHealth.shouldTry(it, nowMs) }

/**
 * Rank parallel hits: brand lane first, then height, then subtitles, then RTT.
 * Guarantees the "best real result" when more than one mirror answers.
 */
internal fun anipmPickBestHit(hits: List<AnipmOriginHit>): AnipmOriginHit? {
    if (hits.isEmpty()) return null
    // Boolean: compareBy + max → true (brand) wins. Height / subs higher;
    // latency lower (thenByDescending on latency with max).
    return hits.maxWithOrNull(
        compareBy<AnipmOriginHit> { it.brand }
            .thenBy { it.height }
            .thenBy { it.source.subtitles.size }
            .thenByDescending { it.latencyMs },
    )
}

/** Parse `1080p` / `1920x1080` style quality labels into a height score. */
internal fun anipmSourceHeight(source: PlayableSource): Int {
    val raw = source.quality?.trim().orEmpty()
    if (raw.isEmpty()) return 0
    Regex("""(\d{3,4})\s*p""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        ?.toIntOrNull()?.let { return it }
    Regex("""\d{3,4}x(\d{3,4})""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        ?.toIntOrNull()?.let { return it }
    return 0
}

internal data class AnipmSession(
    val token: String,
    val expiresAt: Long,
)

/**
 * Process-wide session tokens for ani.pm / anipm.pk / AnimePapa origins.
 * Race retries and HinataTV↔ani.pm handoffs skip a cold `/api/session` RTT
 * when the token is still inside its expiry skew.
 */
internal object AnipmSessionCache {
    private val store = ConcurrentHashMap<String, AnipmSession>()

    fun get(
        origin: String,
        malId: Int,
        episode: Int,
        lang: String,
        nowMs: Long = System.currentTimeMillis(),
    ): AnipmSession? {
        val key = key(origin, malId, episode, lang)
        val hit = store[key] ?: return null
        if (hit.token.isBlank()) {
            store.remove(key, hit)
            return null
        }
        if (hit.expiresAt > 0L && hit.expiresAt <= nowMs + SKEW_MS) {
            store.remove(key, hit)
            return null
        }
        return hit
    }

    fun put(origin: String, malId: Int, episode: Int, lang: String, session: AnipmSession) {
        if (session.token.isBlank()) return
        store[key(origin, malId, episode, lang)] = session
    }

    fun clear() {
        store.clear()
    }

    fun remove(origin: String, malId: Int, episode: Int, lang: String) {
        store.remove(key(origin, malId, episode, lang))
    }

    private fun key(origin: String, malId: Int, episode: Int, lang: String): String {
        val host = origin.trimEnd('/').lowercase()
        val lane = if (lang.equals("dub", ignoreCase = true)) "dub" else "sub"
        return "$host|$malId|$episode|$lane"
    }

    /** Drop tokens this early so Media3 never hits a mid-playback 401. */
    internal const val SKEW_MS = 30_000L
}

/** In-memory cookies so ani.pm / anipm.pk share a warm same-origin session. */
class MemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host.lowercase()
        val bucket = store.getOrPut(host) { ConcurrentHashMap() }
        cookies.forEach { cookie -> bucket[cookie.name] = cookie }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host.lowercase()
        val now = System.currentTimeMillis()
        val out = ArrayList<Cookie>()
        store.forEach { (cookieHost, bucket) ->
            if (!hostEndsWith(host, cookieHost)) return@forEach
            val iter = bucket.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                val cookie = entry.value
                if (cookie.expiresAt < now) {
                    iter.remove()
                    continue
                }
                if (cookie.matches(url)) out += cookie
            }
        }
        return out
    }

    /**
     * Inject WebView-harvested CF cookies so the next OkHttp call to [origin]
     * carries `cf_clearance` / `__cf_bm` without another HTML warm.
     */
    fun seed(origin: String, cookies: Map<String, String>) {
        val parsed = origin.trim().trimEnd('/').toHttpUrlOrNull() ?: return
        val host = parsed.host.lowercase()
        if (host.isBlank() || cookies.isEmpty()) return
        val bucket = store.getOrPut(host) { ConcurrentHashMap() }
        val expires = System.currentTimeMillis() + 55 * 60_000L
        cookies.forEach { (name, value) ->
            if (name.isBlank() || value.isBlank()) return@forEach
            val built = runCatching {
                Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain(host)
                    .path("/")
                    .expiresAt(expires)
                    .secure()
                    .build()
            }.getOrNull() ?: return@forEach
            bucket[name] = built
        }
    }

    private fun hostEndsWith(host: String, cookieHost: String): Boolean =
        host == cookieHost || host.endsWith(".$cookieHost")
}

/**
 * Process-wide FlixCloud cookies. AniRex and Reanime both play through
 * flixcloud.cc, so a clearance/session cookie harvested by one provider is
 * reused by the other instead of starting a cold embed every time.
 */
object FlixCookieJar {
    val jar = MemoryCookieJar()
}

internal fun anipmChallenged(code: Int, body: String): Boolean {
    // nginx 405 / 501 pages carry the Cloudflare challenge script too. That is
    // "this mirror has no native session", not a wall — never demote for it.
    if (anipmNoNativeSession(code)) return false
    if (code == 403 || code == 503) return true
    val probe = body.take(800).lowercase()
    return "just a moment" in probe ||
        "cf-mitigated" in probe ||
        "challenge-platform" in probe ||
        "cf-browser-verification" in probe
}

internal fun anipmTitles(titleHint: String?): List<String> =
    titleHint.orEmpty()
        .split("||")
        .map { part ->
            part.replace(Regex("""\bmal:\d+\b""", RegexOption.IGNORE_CASE), "").trim()
        }
        .filter { it.length >= 2 }
        .distinct()

/** HTTP statuses that mean "this origin has no native Player session". */
internal fun anipmNoNativeSession(code: Int): Boolean =
    code == 405 || code == 501

/**
 * Soft brand + Papa race: prefer a real brand native hit when both lanes
 * succeed; otherwise take whichever finished.
 */
internal fun anipmPreferBrandOverPapa(
    brandHit: AnipmOriginHit?,
    papaHit: AnipmOriginHit?,
): AnipmOriginHit? {
    // Native Papa HLS is the reliable lane for ani.pm/anipm.pk mirrors; brand
    // Settlar embeds are still kept as the affinity pin when Papa misses.
    if (papaHit != null) return papaHit
    return brandHit
}

/** anipm.pk and Settlar-only brand edges need the Papa HLS lane. */
internal fun anipmNeedsPapaFallback(origin: String): Boolean =
    origin.trimEnd('/').toHttpUrlOrNull()?.host?.lowercase() == "anipm.pk"

/** Never cancel Papa: the brand response may only be a Settlar frame. */
internal fun anipmShouldCancelPapa(brandHit: AnipmOriginHit?): Boolean = false

/**
 * Brand Partner catalogue (`/api/partner/v1/…` on ani.nz / mirrors).
 * Papa keeps the legacy Player API under `/api/v1/…`.
 */
internal fun anipmIsBrandOrigin(origin: String): Boolean {
    val host = origin.trimEnd('/').toHttpUrlOrNull()?.host?.lowercase() ?: return false
    return AniPmServer.BRAND_ORIGINS.any {
        it.toHttpUrlOrNull()?.host?.lowercase() == host
    }
}

internal fun anipmLookupUrl(origin: String, anilistId: Int): String {
    val base = origin.trimEnd('/')
    return if (anipmIsBrandOrigin(base)) {
        "$base/api/partner/v1/lookup?anilist=$anilistId"
    } else {
        "$base/api/v1/lookup?anilist=$anilistId"
    }
}

internal fun anipmTitlesUrl(origin: String, query: String): String {
    val base = origin.trimEnd('/')
    val q = URLEncoder.encode(query, Charsets.UTF_8.name()).replace("+", "%20")
    return if (anipmIsBrandOrigin(base)) {
        "$base/api/partner/v1/titles?q=$q&limit=10"
    } else {
        "$base/api/v1/titles?q=$q&limit=10"
    }
}

/** Partner / Papa catalogue hit — embed keeps brand affinity when Papa plays HLS. */
internal data class AnipmCatalogueHit(
    val malId: Int,
    val embedUrl: String? = null,
)

/**
 * anipm.pk `?phase=core` row. Besides the MAL id it carries the per-track
 * episode counts, which let the resolver skip a doomed dub request instead of
 * spending a session and playlist round-trip on it.
 */
internal data class AnipmCoreInfo(
    val malId: Int,
    val episodeCount: Int,
    val subCount: Int,
    val dubCount: Int,
    val hasDub: Boolean,
    val status: String,
) {
    fun hasTrack(lang: String, episode: Int): Boolean {
        if (episode <= 0) return true
        val count = if (lang.equals("dub", ignoreCase = true)) {
            when {
                dubCount > 0 -> dubCount
                // hasDub with a missing count means "exists, count unknown".
                hasDub -> -1
                else -> 0
            }
        } else {
            subCount
        }
        // Negative / absent counts are unknown, not empty.
        if (count < 0) return true
        return count >= episode
    }
}

internal fun anipmCoreInfoFromJson(payload: String): AnipmCoreInfo? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val mal = root.optString("malId").trim().toIntOrNull()
        ?: root.optInt("malId", 0).takeIf { it > 0 }
        ?: return null
    if (mal <= 0) return null
    val episodeCount = root.optInt("episodeCount", -1)
    return AnipmCoreInfo(
        malId = mal,
        episodeCount = episodeCount,
        subCount = root.optInt("subCount", -1),
        dubCount = root.optInt("dubCount", -1),
        hasDub = root.optBoolean("hasDub", false),
        status = root.optString("status").trim(),
    )
}

/** Small process cache — resolve retries and the failover lane reuse one fetch. */
internal object AnipmCoreCache {
    private const val TTL_MS = 10 * 60 * 1000L
    private const val MISS_TTL_MS = 45 * 1000L
    private val store = ConcurrentHashMap<Int, Pair<Long, AnipmCoreInfo>>()
    private val misses = ConcurrentHashMap<Int, Long>()

    fun get(anilistId: Int): AnipmCoreInfo? {
        val row = store[anilistId] ?: return null
        if (System.currentTimeMillis() - row.first > TTL_MS) {
            store.remove(anilistId)
            return null
        }
        return row.second
    }

    fun recentlyMissed(anilistId: Int): Boolean {
        val at = misses[anilistId] ?: return false
        if (System.currentTimeMillis() - at > MISS_TTL_MS) {
            misses.remove(anilistId)
            return false
        }
        return true
    }

    fun miss(anilistId: Int) {
        if (misses.size > 96) misses.clear()
        misses[anilistId] = System.currentTimeMillis()
    }

    fun put(anilistId: Int, info: AnipmCoreInfo) {
        if (store.size > 96) store.clear()
        misses.remove(anilistId)
        store[anilistId] = System.currentTimeMillis() to info
    }

    fun clear() {
        store.clear()
        misses.clear()
    }
}

/**
 * Accepts both Partner catalogue rows
 * (`available` + top-level `malId` / string `title` / `embed`) and Papa /
 * legacy rows (`found` + nested `title` object).
 */
internal fun anipmCatalogueFromLookup(payload: String, anilistId: Int): AnipmCatalogueHit? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val data = root.optJSONArray("data") ?: return null
    for (i in 0 until data.length()) {
        val row = data.optJSONObject(i) ?: continue
        if (row.has("available") && !row.optBoolean("available", false)) continue
        if (!row.optBoolean("found", true)) continue
        val nested = row.optJSONObject("title")
        val listedAnilist = nested?.optInt("anilistId", 0)?.takeIf { it > 0 }
            ?: row.optInt("anilistId", 0)
        if (anilistId > 0 && listedAnilist > 0 && listedAnilist != anilistId) continue
        val mal = nested?.optInt("malId", 0)?.takeIf { it > 0 }
            ?: row.optInt("malId", 0).takeIf { it > 0 }
            ?: continue
        val embed = anipmCatalogueEmbed(row, nested)
        return AnipmCatalogueHit(malId = mal, embedUrl = embed)
    }
    return null
}

internal fun anipmMalFromLookup(payload: String, anilistId: Int): Int? =
    anipmCatalogueFromLookup(payload, anilistId)?.malId

internal fun anipmCatalogueFromTitles(
    payload: String,
    anilistId: Int,
    query: String,
): AnipmCatalogueHit? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val data = root.optJSONArray("data") ?: return null
    val hits = ArrayList<Triple<Int, String, String?>>(data.length())
    for (i in 0 until data.length()) {
        val row = data.optJSONObject(i) ?: continue
        val mal = row.optInt("malId", 0).takeIf { it > 0 } ?: continue
        val title = row.optString("title").trim()
        if (title.isEmpty()) continue
        val listed = row.optInt("anilistId", 0)
        val embed = anipmCatalogueEmbed(row, null)
        if (anilistId > 0 && listed == anilistId) {
            return AnipmCatalogueHit(malId = mal, embedUrl = embed)
        }
        hits += Triple(mal, title, embed)
    }
    val want = FlixCrypto.cleanTitle(query).lowercase()
    if (want.isBlank()) {
        val first = hits.firstOrNull() ?: return null
        return AnipmCatalogueHit(first.first, first.third)
    }
    hits.firstOrNull { it.second.lowercase() == want }?.let {
        return AnipmCatalogueHit(it.first, it.third)
    }
    return hits.firstOrNull { (_, title, _) ->
        val t = title.lowercase()
        t.contains(want) || want.contains(t)
    }?.let { AnipmCatalogueHit(it.first, it.third) }
}

internal fun anipmPickTitle(payload: String, anilistId: Int, query: String): Int? =
    anipmCatalogueFromTitles(payload, anilistId, query)?.malId

/** Absolute https embed from a Partner / titles row (top-level or nested). */
internal fun anipmCatalogueEmbed(row: JSONObject, nested: JSONObject?): String? {
    val raw = row.optString("embed").trim().ifEmpty {
        nested?.optString("embed")?.trim().orEmpty()
    }
    return raw.takeIf { it.startsWith("https://", ignoreCase = true) }
}

/**
 * Fuzzy `/titles` is only for cold shows with no cache / mal: pin.
 * Known MAL must not be overwritten by a same-named film or sequel hit.
 */
internal fun anipmShouldFuzzyTitles(knownMal: Int): Boolean = knownMal <= 0

/**
 * True when [url] is an absolute https Partner brand embed (ani.nz / mirrors).
 * Papa CDN watch pins must not short-circuit Partner catalogue refresh.
 */
internal fun anipmIsBrandEmbedUrl(url: String?): Boolean {
    val raw = url?.trim().orEmpty()
    if (!raw.startsWith("https://", ignoreCase = true)) return false
    val hostOrigin = raw.toHttpUrlOrNull()?.let { "${it.scheme}://${it.host}" } ?: return false
    return anipmIsBrandOrigin(hostOrigin)
}

/**
 * Watch URL for ResolveCache affinity. Brand winners keep `/embed/mal/`.
 * Papa HLS winners still pin a Partner brand embed when catalogue returned one
 * so the next Play prefers ani.nz for Partner lookup.
 */
internal fun anipmResolveWatchUrl(
    winner: AnipmOriginHit,
    malId: Int,
    partnerEmbed: String?,
): String {
    if (winner.brand) return "${winner.origin}/embed/mal/$malId"
    if (anipmIsBrandEmbedUrl(partnerEmbed)) return partnerEmbed!!.trim()
    return "${winner.origin}/embed/mal/$malId"
}

/**
 * Prefer the origin that already played this title (from [ResolveCache] watch
 * URL), then the rest of [origins] in catalog order — cuts a cold CF hop when
 * the warm mirror is still healthy.
 */
internal fun anipmOrderedOrigins(origins: List<String>, watchUrl: String?): List<String> {
    if (origins.isEmpty()) return origins
    val preferred = anipmOriginFromWatchUrl(watchUrl, origins) ?: return origins
    if (origins.firstOrNull() == preferred) return origins
    return listOf(preferred) + origins.filterNot { it == preferred }
}

internal fun anipmOriginFromWatchUrl(watchUrl: String?, origins: List<String>): String? {
    if (watchUrl.isNullOrBlank()) return null
    val host = watchUrl.toHttpUrlOrNull()?.host?.lowercase() ?: return null
    return origins.firstOrNull { origin ->
        origin.toHttpUrlOrNull()?.host?.lowercase() == host
    }
}

internal fun anipmParseSession(payload: String): AnipmSession? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val token = root.optString("token").trim()
    if (token.isEmpty()) return null
    return AnipmSession(
        token = token,
        // Wire format is Unix seconds — store millis so the cache matches wall clock.
        expiresAt = anipmExpiresAtMs(root.optLong("expiresAt", 0L)),
    )
}

/**
 * Normalize `/api/session` expiry to epoch millis.
 * Values below 1e12 are treated as Unix seconds (live ani.pm / Papa tokens).
 */
internal fun anipmExpiresAtMs(raw: Long): Long = when {
    raw <= 0L -> 0L
    raw < 1_000_000_000_000L -> raw * 1_000L
    else -> raw
}

internal fun anipmMediaPlaylistUrl(
    origin: String,
    malId: Int,
    episode: Int,
    lang: String,
    token: String,
): String {
    val lane = if (lang.equals("dub", ignoreCase = true)) "dub" else "sub"
    // Papa's `<lane>.direct.pls` is the video track only when the title was
    // remuxed with a separate audio rendition. The master advertises the
    // matching audio playlist (audio_sub / audio_dub) and the single variant
    // the site's own player loads. Without it, remuxed titles play silently.
    return "$origin/playlists/${malId}_ep$episode/master.direct.pls?lang=$lane&t=${encToken(token)}"
}

/** Direct video-only media playlist, used when an edge has no master. */
internal fun anipmDirectMediaPlaylistUrl(
    origin: String,
    malId: Int,
    episode: Int,
    lang: String,
    token: String,
): String {
    val lane = if (lang.equals("dub", ignoreCase = true)) "dub" else "sub"
    return "$origin/playlists/${malId}_ep$episode/$lane.direct.pls?t=${encToken(token)}"
}

private fun encToken(token: String): String =
    URLEncoder.encode(token, Charsets.UTF_8.name()).replace("+", "%20")

internal fun anipmIsHls(body: String): Boolean {
    val head = body.trimStart()
    if (head.startsWith("#EXTM3U")) return true
    val lower = head.take(80).lowercase()
    // A generic HTML error/challenge page is not a playlist.
    if (lower.startsWith("<")) return false
    // The live edge answers a dead / wrong-episode token with plain text
    // "playback session required" — never hand that to Media3 as HLS.
    return "player required" !in lower &&
        "session required" !in lower &&
        head.isNotBlank() &&
        !head.startsWith("{")
}

internal fun anipmBestVariant(playlist: String): String {
    var best = ""
    var bestHeight = -1
    for (line in playlist.lineSequence()) {
        if (!line.contains("RESOLUTION", ignoreCase = true)) continue
        val height = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
            .find(line)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
            ?: continue
        if (height > bestHeight) {
            bestHeight = height
            best = line
        }
    }
    // Media playlists have no RESOLUTION — surface a height from BYTERANGE masters only.
    if (best.isNotEmpty()) return best
    // Heuristic: high bitrate media playlists are typically 1080p on this CDN.
    if (playlist.contains("#EXTINF", ignoreCase = true)) return "RESOLUTION=1920x1080"
    return ""
}

internal fun anipmSkip(payload: String): SkipTimes {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return SkipTimes()
    return SkipTimes(
        intro = anipmInterval(root.optJSONObject("op")),
        outro = anipmInterval(root.optJSONObject("ed")),
    )
}

private fun anipmInterval(node: JSONObject?): SkipInterval? {
    if (node == null) return null
    val start = node.optDouble("start", Double.NaN)
    val end = node.optDouble("end", Double.NaN)
    if (!start.isFinite() || !end.isFinite() || start < 0.0 || end <= start) return null
    return SkipInterval(start, end)
}

internal fun anipmSubtitles(payload: String, origin: String, token: String): List<SubtitleTrack> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("tracks") ?: return emptyList()
    val out = ArrayList<SubtitleTrack>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val raw = row.optString("url").trim()
        if (raw.isEmpty()) continue
        val absolute = when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            raw.startsWith("/") -> "$origin$raw"
            else -> "$origin/$raw"
        }
        val withToken = if (absolute.contains("t=")) {
            absolute
        } else {
            absolute + (if (absolute.contains('?')) "&" else "?") + "t=${encToken(token)}"
        }
        val type = row.optString("type").lowercase()
        out += SubtitleTrack(
            url = withToken,
            label = row.optString("label").trim().ifBlank {
                row.optString("lang").trim().ifBlank { "Caption" }
            },
            language = row.optString("lang").trim().ifBlank { null },
            mimeType = when (type) {
                "ass", "ssa" -> "text/x-ssa"
                else -> "text/vtt"
            },
        )
    }
    return out
}

/** Legacy settlar embed URL helper — kept for older unit tests / AniNz parity callers. */
internal fun anipmEmbedUrl(payload: String): String? {
    val url = runCatching { JSONObject(payload) }.getOrNull()
        ?.optString("embedUrl")
        ?.trim()
        .orEmpty()
    if (!url.startsWith("https://embed.settlar.io/")) return null
    return url
}

internal fun anipmEmbedToken(embedUrl: String): String? {
    val query = embedUrl.substringAfter('?', "")
    for (part in query.split('&')) {
        if (part.substringBefore('=') != "t") continue
        val raw = part.substringAfter('=', "")
        val token = runCatching {
            java.net.URLDecoder.decode(raw, Charsets.UTF_8.name())
        }.getOrDefault(raw)
        if (token.isNotBlank()) return token
    }
    return null
}
