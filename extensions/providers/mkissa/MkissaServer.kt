// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.net.runCatchingCancellable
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
 * The baked build constants are the fast path. When the site moves to a new
 * build they stop minting a token it accepts, so the resolver reads the live
 * build id and boot token off the site's own bootstrap call, and falls back to
 * the reply the page itself received. That keeps a build bump from killing the
 * provider until the next release.
 */
class MkissaServer(
    private val cache: ResolveCache? = null,
    private val sniffer: WebRequestSniffer = WebRequestSniffer.Noop,
    private val responseSniffer: WebResponseSniffer = WebResponseSniffer.Noop,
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
    @Volatile private var live: MkissaLiveKeys? = null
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
        val body = persistedQuery(variables, extensions)
        if (body.code == 404) return null
        if (body.code !in 200..299) error(BLOCKED)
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
    private suspend fun resolveSources(episode: JSONObject, mode: String): List<PlayableSource> {
        val rows = episode.optJSONArray("sourceUrls") ?: error(UNPLAYABLE)
        val fields = BuiltInSourceMeta.mkissa(vidHeight(episode, mode), mode)
        val fallbackSkip = skipTimesFromJson(episode).takeUnless { it.isEmpty } ?: SkipTimes()
        val out = ArrayList<PlayableSource>()
        var unwired = 0
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val raw = row.optString("sourceUrl").trim()
            if (raw.isEmpty()) continue
            val decoded = MkissaCrypto.decodeSource(raw).trim()
            if (decoded.isEmpty()) continue
            val clockPath = mkissaClockPath(decoded)
            if (clockPath != null) {
                val links = clockSources(clockPath, mode, fields, fallbackSkip)
                if (links == null) unwired++ else out += links
                continue
            }
            mkissaDirectSource(row, decoded, mode, fields, fallbackSkip)?.let { out += it }
        }
        val playable = out.distinctBy { it.url }.sortedByDescending { resolutionValue(it.quality) }
        if (playable.isEmpty()) error(if (unwired > 0) BLOCKED else UNPLAYABLE)
        return playable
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
        // The epoch may have turned over with the lane; a sniffed token from the
        // old one is dead weight, so let the next bootstrap decide again.
        live = null
        val opened = bootstrapFirst(now()) ?: error(BLOCKED)
        session = opened
        opened
    }

    /**
     * Bootstrap with the baked constants first. When the site rejects them it
     * means the build moved, so read the live build id and boot token off the
     * site's own call and try those before giving up.
     */
    private suspend fun bootstrapFirst(clock: Long): Session? {
        val epochs = MkissaCrypto.epochCandidates(clock)
        var rejected = false
        for (epoch in epochs) {
            when (val boot = bootstrap(epoch)) {
                is Boot.Ok -> return boot.session
                Boot.Rejected -> rejected = true
                Boot.Failed -> Unit
            }
        }
        // A network failure must not spend ten seconds on a WebView.
        if (!rejected) return null
        val keys = liveKeys(clock)
        if (keys != null) {
            for (epoch in epochs) {
                when (val boot = bootstrap(keys.boot, keys.buildId, epoch)) {
                    is Boot.Ok -> return boot.session
                    Boot.Rejected -> live = null
                    Boot.Failed -> Unit
                }
            }
        }
        // Last resort: the reply the page itself received, valid for its session.
        return sniffedSession(epochs.first())
    }

    /** Build id and boot token as the site itself signed them. Cached briefly. */
    private suspend fun liveKeys(clock: Long): MkissaLiveKeys? {
        live?.takeIf { clock < it.untilMs }?.let { return it }
        val headers = runCatchingCancellable { sniffer.headersFor(BOOTSTRAP_MARKER, ORIGIN) }.getOrNull()
        return mkissaLiveKeys(headers, clock)?.also { live = it }
    }

    private suspend fun sniffedSession(epoch: Long): Session? {
        val captured = runCatchingCancellable { responseSniffer.capture(BOOTSTRAP_MARKER, ORIGIN) }.getOrNull()
        val json = runCatching { JSONObject(captured) }.getOrNull() ?: return null
        return runCatching { sessionFrom(json, epoch) }.getOrNull()
    }

    private fun bootstrap(epoch: Long): Boot =
        bootstrap(MkissaCrypto.bootToken(epoch, HOST, GROUP), MkissaCrypto.BUILD_ID, epoch)

    private fun bootstrap(boot: String, buildId: String, epoch: Long): Boot {
        if (epoch < 0) return Boot.Failed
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
        val response = runCatching { http.newCall(request).execute() }.getOrNull() ?: return Boot.Failed
        response.use { httpResponse ->
            val text = httpResponse.body?.string().orEmpty()
            if (httpResponse.code == 403 && text.contains("invalid_boot_token")) return Boot.Rejected
            if (httpResponse.code !in 200..299) return Boot.Failed
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return Boot.Failed
            val opened = runCatching { sessionFrom(json, epoch) }.getOrNull() ?: return Boot.Failed
            return Boot.Ok(opened)
        }
    }

    private sealed class Boot {
        class Ok(val session: Session) : Boot()
        object Rejected : Boot()
        object Failed : Boot()
    }

    private fun sessionFrom(json: JSONObject, epoch: Long): Session {
        val partB = json.optString("partB")
        if (partB.isBlank() || json.optString("k") != MkissaCrypto.LANE) error(BLOCKED)
        val until = json.optLong("switchAt", now() + MkissaCrypto.EPOCH_MS)
        return Session(
            epoch = json.optLong("epoch", epoch),
            key = MkissaCrypto.aesKey(partB),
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

    companion object {
        const val ID = "mkissa"
        const val MISSING = "mkissa does not have this episode."
        const val UNPLAYABLE = "mkissa has no playable file for this episode."
        const val BLOCKED = "mkissa could not be reached."
        const val ORIGIN = "https://mkissa.to"
        private const val HOST = "mkissa.to"
        private const val GROUP = "mkissa"
        private const val API_ORIGIN = "https://api.mkissa.net"
        private const val API = "$API_ORIGIN/api"
        const val ORIGIN_OF_ALLANIME = "https://allanime.day"
        /** Marker the site's own bootstrap call carries, used by both sniffers. */
        const val BOOTSTRAP_MARKER = "client-crypto/v1/bootstrap"
        /** How long a sniffed token is reused before asking the site again. */
        const val LIVE_KEY_TTL_MS = 600_000L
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

/** Build id and boot token read off the site's own bootstrap request. */
internal data class MkissaLiveKeys(val boot: String, val buildId: String, val untilMs: Long)

/**
 * Take the build id and boot token the site signed, so a build bump does not
 * need a new APK. Null when the request carried no token.
 */
internal fun mkissaLiveKeys(
    headers: Map<String, String>?,
    clock: Long,
    ttlMs: Long = MkissaServer.LIVE_KEY_TTL_MS,
): MkissaLiveKeys? {
    if (headers == null) return null
    val lower = HashMap<String, String>(headers.size)
    for ((key, value) in headers) lower[key.lowercase()] = value
    val boot = lower["x-aa-boot"]?.trim().orEmpty()
    if (boot.isEmpty()) return null
    val buildId = lower["x-build-id"]?.trim()?.takeIf { it.isNotEmpty() } ?: MkissaCrypto.BUILD_ID
    return MkissaLiveKeys(boot, buildId, clock + ttlMs)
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
        val listed = episodeStringFor(edge.optJSONObject("availableEpisodesDetail"), mode, episode)
        if (listed != null) return ShowHit(id, listed)
        val candidate = ShowHit(id, episode.toString())
        if (sameId && byId == null) byId = candidate
        if (sameName && byName == null) byName = candidate
    }
    return byId ?: byName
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
    return out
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
