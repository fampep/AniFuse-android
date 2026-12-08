// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.data.skip.skipTimesFromJson
import java.util.concurrent.TimeUnit

/**
 * On-device mkissa.to resolve.
 *
 * Search is a public GraphQL shows query and is matched on the AniList id,
 * then on the show name when a catalog row carries no id. Episode sources sit
 * behind the site's aa-crypto lane. The phone seals the episode query, opens
 * the reply, then resolves the allanime-internal `/apivtwo/…clock` URLs to
 * direct HLS/MP4 links over `/clock.json`. A row that already states a direct
 * file is kept as-is. Playback stays on this phone and sends the site Referer
 * the file host requires.
 *
 * Everything here is plain HTTP: one bootstrap, one sealed episode query, one
 * clock fetch per row. The build id is not baked in on its own — the site
 * publishes it at `/_app/version.json`, so the session is opened against the
 * build the site is actually serving. No WebView, no page load.
 */
class MkissaServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
    private val now: () -> Long = System::currentTimeMillis,
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "mkissa",
        description = "On-device mkissa.to resolve. Direct files play on this phone. Iframe hosts are skipped.",
        iconUrl = "https://www.google.com/s2/favicons?domain=mkissa.to&sz=128",
        siteUrl = ORIGIN,
    )

    @Volatile private var session: Session? = null
    @Volatile private var buildStamp: BuildStamp? = null
    private val sessionLock = Mutex()

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val mode = audioMode(audio)
        // Warm the crypto session while the show search runs — the two are
        // independent, so a cold resolve drops one network round-trip.
        val sessionWarm = async { session() }
        val show = findShow(anilistId, episode, mode, titleHint)
        sessionWarm.await()
        val opened = openEpisode(show, mode)
        resolveSources(opened, mode)
    }

    private fun findShow(anilistId: Int, episode: Int, mode: String, titleHint: String?): ShowHit {
        cache?.getShow(ID, anilistId)?.let { cached ->
            if (cached.siteId.isNotBlank()) {
                return ShowHit(cached.siteId, episode.toString())
            }
        }
        val title = titleHint?.trim().orEmpty()
        if (title.isBlank()) error("mkissa needs a title to find this show.")
        val variables = JSONObject()
            .put("search", JSONObject().put("query", title).put("sortBy", "Name_ASC").put("sortDirection", "ASC"))
            .put("limit", 20)
        val body = post(API, graphql(SEARCH_QUERY, variables))
        if (body.code == 404) error(MISSING)
        if (body.code !in 200..299) error(BLOCKED)
        var hit = mkissaPickShow(body.text, anilistId, episode, mode, title)
        if (hit == null && mkissaShowsMissing(body.text)) {
            // The build rejected the wider selection set (name/englishName).
            // Ask the plain one rather than reporting the show missing.
            val plain = post(API, graphql(SEARCH_QUERY_PLAIN, variables))
            if (plain.code in 200..299) hit = mkissaPickShow(plain.text, anilistId, episode, mode)
        }
        val show = hit ?: error(MISSING)
        cache?.putShow(ID, anilistId, show.id, show.id)
        return show
    }

    private suspend fun openEpisode(show: ShowHit, mode: String): JSONObject {
        val lane = session()
        requestEpisode(show, mode, lane)?.let { return it }
        // The lane rotated between search and open, or the bootstrap handed out
        // an epoch the site had already dropped. Re-key once, then give up.
        val fresh = refreshSession(lane)
        return requestEpisode(show, mode, fresh) ?: error(UNPLAYABLE)
    }

    private suspend fun requestEpisode(show: ShowHit, mode: String, lane: Session): JSONObject? {
        val variables = JSONObject()
            .put("showId", show.id)
            .put("translationType", mode)
            .put("episodeString", show.episodeString)
        val hash = MkissaCrypto.EPISODE_HASH
        val stamp = MkissaCrypto.queryTimestamp(now())
        val token = MkissaCrypto.seal(lane.key, hash, lane.epoch, stamp)
        val extensions = JSONObject()
            .put("persistedQuery", JSONObject().put("version", 1).put("sha256Hash", hash))
            .put("k", MkissaCrypto.LANE)
            .put("aaReq", token)
        // Apollo persisted query: only variables + extensions are sent; the query
        // body itself is the server-side one addressed by EPISODE_HASH.
        var body = persistedQuery(variables, extensions)
        if (body.code == 404) return null
        // A 429 or the site's own "try again in 5 seconds" is per-caller and
        // usually clears: wait the few seconds it asks for, then ask once more.
        // Only once, so a hard throttle still fails fast instead of blocking the
        // source race for tens of seconds.
        if (body.code == 429) {
            delay(THROTTLE_RETRY_MS)
            body = persistedQuery(variables, extensions)
            if (body.code == 404) return null
        }
        if (body.code !in 200..299) error(BLOCKED)
        if (mkissaGate(body.text) == THROTTLED) {
            delay(THROTTLE_RETRY_MS)
            body = persistedQuery(variables, extensions)
            if (body.code == 404) return null
            if (body.code !in 200..299) error(BLOCKED)
        }
        // The site gates `episode` behind a Turnstile check and a 5-second
        // throttle. Both are soft: the episode is not missing, the site is just
        // asking this caller to wait or to prove itself in a page.
        mkissaGate(body.text)?.let { error(it) }
        unwrapEpisode(body.text, lane.key)?.let { return it }
        if (!mkissaPersistedQueryMiss(body.text)) return null
        // The site moved its stored query hash. Ask with the literal query text
        // and the same sealed lane token instead of failing until a rebuild.
        val literal = post(API, graphql(EPISODE_QUERY, variables, extensions.apply { remove("persistedQuery") }))
        if (literal.code == 404) return null
        if (literal.code !in 200..299) error(BLOCKED)
        return unwrapEpisode(literal.text, lane.key)
    }

    private fun persistedQuery(variables: JSONObject, extensions: JSONObject): HttpText {
        val url = "$API?variables=${enc(variables.toString())}&extensions=${enc(extensions.toString())}"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("User-Agent", USER_AGENT)
            .header("x-build-id", MkissaCrypto.BUILD_ID)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrElse { error(BLOCKED) }
        response.use { return HttpText(it.code, it.body?.string().orEmpty()) }
    }

    /**
     * Resolve the episode's allanime-internal source URLs to direct HLS/MP4
     * links. Each `sourceUrl` is hex-obfuscated (`--…`) or already a URL. A
     * `/apivtwo/…clock` path answers with a JSON `links` list over
     * `/clock.json`; every other direct file is kept as it is.
     */
    private suspend fun resolveSources(episode: JSONObject, mode: String): List<PlayableSource> = coroutineScope {
        val rows = episode.optJSONArray("sourceUrls") ?: error(UNPLAYABLE)
        val fields = BuiltInSourceMeta.mkissa(vidHeight(episode, mode), mode)
        val fallbackSkip = skipTimesFromJson(episode).takeUnless { it.isEmpty } ?: SkipTimes()
        val out = ArrayList<PlayableSource>()
        val clocks = ArrayList<Deferred<List<PlayableSource>?>>()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val raw = row.optString("sourceUrl").trim()
            if (raw.isEmpty()) continue
            val decoded = MkissaCrypto.decodeSource(raw).trim()
            if (decoded.isEmpty()) continue
            val clockPath = mkissaClockPath(decoded)
            if (clockPath != null) {
                // Every clock row is its own host, so they run together instead
                // of one after another. More than a handful is mirrors of the
                // same file, and the duplicates drop out below anyway.
                if (clocks.size < MAX_CLOCK_ROWS) {
                    clocks += async(Dispatchers.IO) { clockSources(clockPath, mode, fields, fallbackSkip) }
                }
                continue
            }
            mkissaDirectSource(row, decoded, mode, fields, fallbackSkip)?.let { out += it }
        }
        var unwired = 0
        for (job in clocks) {
            val links = job.await()
            if (links == null) unwired++ else out += links
        }
        val playable = out.distinctBy { it.url }.sortedByDescending { resolutionValue(it.quality) }
        if (playable.isEmpty()) error(if (unwired > 0) BLOCKED else UNPLAYABLE)
        playable
    }

    /** Clock reply for [path], or null when every mirror attempt failed. */
    private fun clockSources(
        path: String,
        mode: String,
        fields: SourceFields,
        fallbackSkip: SkipTimes,
    ): List<PlayableSource>? {
        val url = mkissaClockUrl(path)
        val body = getJson(url) ?: getJson(url, ORIGIN_OF_ALLANIME) ?: return null
        return mkissaClockLinks(body, mode, fields, fallbackSkip)
    }

    private fun getJson(url: String, origin: String? = null): String? {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .header("User-Agent", USER_AGENT)
        if (origin != null) {
            builder.header("Origin", origin).header("Referer", "$origin/")
        }
        val response = runCatching { http.newCall(builder.get().build()).execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty().trim()
            if (it.code !in 200..299) return null
            return text.takeIf { body -> body.startsWith("{") }
        }
    }

    private suspend fun session(): Session = sessionLock.withLock {
        val clock = now()
        session?.takeIf { clock < it.untilMs - 60_000L }?.let { return@withLock it }
        val opened = bootstrapFirst(clock) ?: error(BLOCKED)
        session = opened
        opened
    }

    /** Drop [stale] and bootstrap again, unless another caller already did. */
    private suspend fun refreshSession(stale: Session): Session = sessionLock.withLock {
        session?.takeIf { it !== stale }?.let { return@withLock it }
        session = null
        val opened = bootstrapFirst(now()) ?: error(BLOCKED)
        session = opened
        opened
    }

    /**
     * Boot with the build the site is on right now, then with the one we ship.
     *
     * `/_app/version.json` is the site's own build id and costs one small GET
     * per session, so a new build does not need an APK as long as the mask
     * fragments stayed put. The baked id stays as the fallback.
     */
    private suspend fun bootstrapFirst(clock: Long): Session? {
        val builds = ArrayList<String>(2)
        liveBuildId(clock)?.let { builds += it }
        if (MkissaCrypto.BUILD_ID !in builds) builds += MkissaCrypto.BUILD_ID
        for (buildId in builds) {
            for (epoch in MkissaCrypto.epochCandidates(clock)) {
                bootstrap(buildId, epoch)?.let { return it }
            }
        }
        return null
    }

    /** The site's current build id, cached briefly. Null when it cannot be read. */
    private suspend fun liveBuildId(clock: Long): String? {
        buildStamp?.takeIf { clock < it.untilMs }?.let { return it.buildId }
        val body = getJson(BUILD_VERSION_URL) ?: return null
        val buildId = mkissaBuildId(body) ?: return null
        buildStamp = BuildStamp(buildId, clock + BUILD_TTL_MS)
        return buildId
    }

    /** Opens a client-crypto session, or null when this build/epoch is not accepted. */
    private fun bootstrap(buildId: String, epoch: Long): Session? {
        if (epoch < 0) return null
        val boot = MkissaCrypto.bootToken(epoch, HOST, GROUP, buildId = buildId)
        val url = "$API_ORIGIN/client-crypto/v1/bootstrap?buildId=$buildId&k=${MkissaCrypto.LANE}"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("User-Agent", USER_AGENT)
            .header("x-build-id", buildId)
            .header("x-aa-boot", boot)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrElse { error(BLOCKED) }
        response.use { httpResponse ->
            val text = httpResponse.body?.string().orEmpty()
            if (httpResponse.code == 403 && text.contains("invalid_boot_token")) return null
            // Any other refusal just moves on to the next build/epoch.
            if (httpResponse.code !in 200..299) return null
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
            return runCatching { sessionFrom(json, epoch, buildId) }.getOrNull()
        }
    }

    private fun sessionFrom(json: JSONObject, epoch: Long, buildId: String): Session {
        val partB = json.optString("partB")
        if (partB.isBlank() || json.optString("k") != MkissaCrypto.LANE) error(BLOCKED)
        val until = json.optLong("switchAt", now() + MkissaCrypto.EPOCH_MS)
        return Session(
            epoch = json.optLong("epoch", epoch),
            key = MkissaCrypto.aesKey(partB, buildId),
            untilMs = until,
        )
    }

    private fun enc(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun post(url: String, json: String): HttpText {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("User-Agent", USER_AGENT)
            .header("x-build-id", MkissaCrypto.BUILD_ID)
            .post(json.toRequestBody(JSON_MEDIA))
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrElse { error(BLOCKED) }
        response.use { return HttpText(it.code, it.body?.string().orEmpty()) }
    }

    private data class Session(val epoch: Long, val key: ByteArray, val untilMs: Long)
    private data class HttpText(val code: Int, val text: String)
    private data class BuildStamp(val buildId: String, val untilMs: Long)

    companion object {
        const val ID = "mkissa"
        const val MISSING = "mkissa does not have this episode."
        const val UNPLAYABLE = "mkissa has no playable file for this episode."
        const val BLOCKED = "mkissa could not be reached."
        const val CAPTCHA = "mkissa is asking for a captcha on this episode."
        const val THROTTLED = "mkissa is busy right now, try again in a minute."
        /** The site asks for five seconds; give it a little more. */
        private const val THROTTLE_RETRY_MS = 5_600L
        const val ORIGIN = "https://mkissa.to"
        private const val HOST = "mkissa.to"
        private const val GROUP = "mkissa"
        private const val API_ORIGIN = "https://api.mkissa.net"
        private const val API = "$API_ORIGIN/api"
        const val ORIGIN_OF_ALLANIME = "https://allanime.day"
        /** The site publishes its own build id here; one small GET per session. */
        const val BUILD_VERSION_URL = "$ORIGIN/_app/version.json"
        const val BUILD_TTL_MS = 600_000L
        /** Clock rows to fetch at once; the rest are mirrors of the same file. */
        private const val MAX_CLOCK_ROWS = 6
        private val JSON_MEDIA = "application/json".toMediaType()
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private const val SEARCH_QUERY =
            "query(\$search:SearchInput,\$limit:Int){shows(search:\$search,limit:\$limit){" +
                "edges{_id aniListId name englishName availableEpisodesDetail}}}"

        /** The oldest search shape the site has always answered. */
        private const val SEARCH_QUERY_PLAIN =
            "query(\$search:SearchInput,\$limit:Int){shows(search:\$search,limit:\$limit){" +
                "edges{_id aniListId availableEpisodesDetail}}}"

        /** The literal episode query the site persists, used when its hash moved. */
        private const val EPISODE_QUERY =
            "query(\$showId:String!,\$translationType:VaildTranslationTypeEnumType!,\$episodeString:String!){" +
                "episode(showId:\$showId,translationType:\$translationType,episodeString:\$episodeString){" +
                "episodeString sourceUrls show{countryOfOrigin} " +
                "episodeInfo{vidInforssub vidInforsdub vidInforsraw}}}"

        fun playbackHeaders(): Map<String, String> = mapOf(
            "Referer" to "$ORIGIN/",
            "Origin" to ORIGIN,
            "User-Agent" to USER_AGENT,
        )
    }
}

internal data class ShowHit(val id: String, val episodeString: String)

/** The build id from the site's `/_app/version.json`, or null when it is not one. */
internal fun mkissaBuildId(payload: String): String? {
    val id = runCatching { JSONObject(payload).optString("version") }.getOrNull().orEmpty().trim()
    if (id.isEmpty() || id.length > 32) return null
    if (id.any { it.isWhitespace() }) return null
    return id
}

/**
 * Pick the show row for [anilistId], else the row whose name matches [titleHint].
 * A row that lists the episode wins over a fallback that only carries the id.
 */
internal fun mkissaPickShow(
    payload: String,
    anilistId: Int,
    episode: Int,
    mode: String,
    titleHint: String? = null,
): ShowHit? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val edges = root.optJSONObject("data")
        ?.optJSONObject("shows")
        ?.optJSONArray("edges")
        ?: return null
    val want = anilistId.toString()
    val hint = mkissaTitleKey(titleHint)
    var byName: ShowHit? = null
    var byId: ShowHit? = null
    for (i in 0 until edges.length()) {
        val edge = edges.optJSONObject(i) ?: continue
        val id = edge.optString("_id").trim()
        if (id.isEmpty()) continue
        val sameId = edge.opt("aniListId")?.toString() == want
        val sameName = !sameId && hint.isNotEmpty() && (
            mkissaTitleKey(edge.optString("name")) == hint ||
                mkissaTitleKey(edge.optString("englishName")) == hint
            )
        if (!sameId && !sameName) continue
        val detail = edge.optJSONObject("availableEpisodesDetail")
        val listed = episodeStringFor(detail, mode, episode)
        if (listed != null) return ShowHit(id, listed)
        // The row lists episodes for this language and this one is not among
        // them: a real miss. Asking the episode query anyway costs a captcha
        // budget for an answer the catalog already gave.
        if (mkissaListsMode(detail, mode)) continue
        val candidate = ShowHit(id, episode.toString())
        if (sameId && byId == null) byId = candidate
        if (sameName && byName == null) byName = candidate
    }
    return byId ?: byName
}

/** True when the catalog row lists at least one episode for [mode]. */
internal fun mkissaListsMode(detail: JSONObject?, mode: String): Boolean {
    val rows = detail?.optJSONArray(mode) ?: return false
    return rows.length() > 0
}

/** Lower-case letters and digits only, so "Frieren: Beyond Journey's End" maps to one key. */
internal fun mkissaTitleKey(raw: String?): String =
    raw.orEmpty().lowercase().filter { it.isLetterOrDigit() }

/**
 * The clock path for a decoded `sourceUrl`, or null when the row is a plain file.
 * Accepts a relative `/apivtwo/…clock` path and an absolute URL on the same API.
 */
internal fun mkissaClockPath(decoded: String): String? {
    val text = decoded.trim()
    if (text.isEmpty() || !text.contains("/clock", ignoreCase = true)) return null
    return when {
        text.startsWith("https://", ignoreCase = true) || text.startsWith("http://", ignoreCase = true) -> text
        text.startsWith("/") -> text
        else -> "/$text"
    }
}

/** `/apivtwo/…clock?id=…` becomes the `/clock.json` endpoint that answers with `links`. */
internal fun mkissaClockUrl(path: String, origin: String = MkissaServer.ORIGIN_OF_ALLANIME): String {
    val text = path.trim()
    val absolute = if (text.startsWith("https://", ignoreCase = true) || text.startsWith("http://", ignoreCase = true)) {
        text
    } else {
        origin.trimEnd('/') + "/" + text.trimStart('/')
    }
    if (Regex("""/clock\.json(\?|$)""").containsMatchIn(absolute)) return absolute
    return absolute.replace("/clock?", "/clock.json?")
}

/** A direct file row (`type: player` with a named file, or a URL that names one). */
internal fun mkissaDirectSource(
    row: JSONObject,
    decoded: String,
    mode: String,
    fields: SourceFields,
    skip: SkipTimes = SkipTimes(),
): PlayableSource? {
    val url = decoded.trim()
    if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) return null
    if (row.optString("type").equals("iframe", ignoreCase = true)) return null
    val ext = row.optString("fileExtenstion").lowercase()
    val fallback = row.optString("fallBack").lowercase()
    val named = ext in DIRECT_EXTS || fallback in DIRECT_EXTS
    val byUrl = url.contains(".m3u8", ignoreCase = true) || url.contains(".mp4", ignoreCase = true)
    val player = row.optString("type").equals("player", ignoreCase = true)
    if (!((player && (named || byUrl)) || (!player && byUrl))) return null
    val hls = url.contains(".m3u8", ignoreCase = true) || ext == "m3u8" || fallback == "m3u8"
    return PlayableSource(
        url = url,
        headers = MkissaServer.playbackHeaders(),
        label = fields.quality ?: "mkissa",
        stripBytes = 0,
        hls = hls,
        quality = fields.quality,
        audio = fields.audio,
        audioLanguage = requestedAudioLanguage(mode),
        skip = skip,
    )
}

/** Build the playable rows from a `/clock.json` reply and its `links` list. */
internal fun mkissaClockLinks(
    payload: String,
    mode: String,
    fields: SourceFields,
    fallbackSkip: SkipTimes = SkipTimes(),
): List<PlayableSource> {
    val links = runCatching { JSONObject(payload).optJSONArray("links") }.getOrNull() ?: return emptyList()
    val out = ArrayList<PlayableSource>(links.length())
    for (i in 0 until links.length()) {
        val link = links.optJSONObject(i) ?: continue
        val url = link.optString("link").trim()
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) continue
        val hls = link.optBoolean("hls", false) || url.contains(".m3u8", ignoreCase = true)
        val mp4 = link.optBoolean("mp4", false) || url.contains(".mp4", ignoreCase = true)
        if (!hls && !mp4) continue
        val quality = qualityLabel(link.optString("resolutionStr")) ?: fields.quality
        out += PlayableSource(
            url = url,
            headers = MkissaServer.playbackHeaders(),
            label = quality ?: "mkissa",
            stripBytes = 0,
            hls = hls,
            subtitles = mkissaSubtitles(link.optJSONArray("subtitles")),
            quality = quality,
            audio = fields.audio,
            audioLanguage = requestedAudioLanguage(mode),
            skip = skipTimesFromJson(link).takeUnless { it.isEmpty } ?: fallbackSkip,
        )
    }
    return out.distinctBy { it.url }
}

/** Build the `SubtitleTrack` list from a `/clock.json` link's `subtitles` rows. */
internal fun mkissaSubtitles(rows: JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val out = ArrayList<SubtitleTrack>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val src = row.optString("src").trim()
        if (!src.startsWith("http://", ignoreCase = true) && !src.startsWith("https://", ignoreCase = true)) continue
        if (out.any { it.url == src }) continue
        val lang = row.optString("lang").trim().ifBlank { "und" }
        val label = row.optString("label").trim()
        out += SubtitleTrack(
            url = src,
            label = if (label.isNotBlank()) label else lang,
            language = lang.substringBefore('-').lowercase(),
        )
    }
    return out.sortedBy { if (it.language == "en") 0 else 1 }
}

/** The site answered that the persisted query hash is gone. */
internal fun mkissaPersistedQueryMiss(payload: String): Boolean {
    val text = payload.lowercase()
    return "persistedquerynotfound" in text || "persisted query" in text
}

/** First GraphQL error message in a reply, when the reply carries one. */
internal fun mkissaGraphqlMessage(payload: String): String? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val errors = root.optJSONArray("errors") ?: return null
    for (i in 0 until errors.length()) {
        val message = errors.optJSONObject(i)?.optString("message").orEmpty().trim()
        if (message.isNotEmpty()) return message
    }
    return null
}

/**
 * The site's two soft refusals on `episode`: a Turnstile check and a rolling
 * five-second throttle. Both mean "not now", not "no such episode", so they map
 * to a soft provider message that leaves the source usable for the next title.
 */
internal fun mkissaGate(payload: String): String? {
    val message = mkissaGraphqlMessage(payload)?.lowercase() ?: return null
    return when {
        "captcha" in message -> MkissaServer.CAPTCHA
        "too many requests" in message || "rate limit" in message -> MkissaServer.THROTTLED
        else -> null
    }
}

/** True when the reply carried no `shows.edges` at all (bad selection set or a challenge). */
internal fun mkissaShowsMissing(payload: String): Boolean {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return true
    return root.optJSONObject("data")?.optJSONObject("shows")?.optJSONArray("edges") == null
}

/** `1080p` / `1080` / `2160` to the badge the sources page draws. */
internal fun qualityLabel(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    if (Regex("""\b4\s*k\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) return "4K"
    val height = Regex("""(\d{3,4})""").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
    return when {
        height >= 2000 -> "4K"
        height >= 360 -> "${height}p"
        else -> null
    }
}

internal fun resolutionValue(quality: String?): Int {
    val text = quality.orEmpty().trim()
    if (text.isEmpty()) return 0
    if (text.equals("4K", ignoreCase = true)) return 2160
    return Regex("""(\d{3,4})""").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
}

internal fun vidHeight(episode: JSONObject, mode: String): Int? {
    val info = episode.optJSONObject("episodeInfo") ?: return null
    val key = when (mode) {
        "dub" -> "vidInforsdub"
        "raw" -> "vidInforsraw"
        else -> "vidInforssub"
    }
    val height = info.optJSONObject(key)?.optInt("vidResolution", 0) ?: 0
    return height.takeIf { it > 0 }
}

internal fun unwrapEpisode(payload: String, key: ByteArray): JSONObject? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    if (root.optJSONArray("errors") != null && root.optJSONObject("data")?.has("tobeparsed") != true) {
        return null
    }
    val data = root.optJSONObject("data") ?: return null
    val packed = data.optString("tobeparsed")
    val plain = if (packed.isNotBlank()) {
        runCatching { MkissaCrypto.open(key, packed) }.getOrNull() ?: return null
    } else {
        data.toString()
    }
    return runCatching { JSONObject(plain).optJSONObject("episode") }.getOrNull()
}

private val DIRECT_EXTS = setOf("mp4", "m3u8", "m4v")

private fun episodeStringFor(detail: JSONObject?, mode: String, episode: Int): String? {
    val rows = detail?.optJSONArray(mode) ?: return null
    val want = episode.toString()
    for (i in 0 until rows.length()) {
        if (rows.optString(i) == want) return want
    }
    return null
}

private fun audioMode(audio: String): String = when {
    audio.equals("dub", ignoreCase = true) -> "dub"
    audio.equals("raw", ignoreCase = true) -> "raw"
    else -> "sub"
}

private fun graphql(query: String, variables: JSONObject, extensions: JSONObject? = null): String {
    val body = JSONObject().put("query", query).put("variables", variables)
    if (extensions != null) body.put("extensions", extensions)
    return body.toString()
}
