// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * On-device mkissa.to resolve.
 *
 * Search is a public GraphQL shows query and is matched on the AniList id.
 * Episode sources sit behind the site's aa-crypto lane. The phone seals the
 * episode query, opens the reply, then resolves the allanime-internal
 * `/apivtwo/…clock` URLs to direct HLS/MP4 links over `/clock.json`. Playback
 * stays on this phone and sends the site Referer the file host requires.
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
        val sources = resolveSources(opened, mode)
        if (sources.isEmpty()) error(MISSING)
        sources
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
        val hit = mkissaPickShow(body.text, anilistId, episode, mode) ?: error(MISSING)
        cache?.putShow(ID, anilistId, hit.id, hit.id)
        return hit
    }

    private suspend fun openEpisode(show: ShowHit, mode: String): JSONObject =
        requestEpisode(show, mode) ?: error(MISSING)

    private suspend fun requestEpisode(show: ShowHit, mode: String): JSONObject? {
        val lane = session()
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
        return unwrapEpisode(body.text, lane.key)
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
     * links. Each `sourceUrl` is hex-obfuscated (`--…`) or a `/apivtwo/…clock`
     * path; the latter answers with a JSON `links` list over `/clock.json`.
     */
    private suspend fun resolveSources(episode: JSONObject, mode: String): List<PlayableSource> {
        val rows = episode.optJSONArray("sourceUrls") ?: return emptyList()
        val out = ArrayList<PlayableSource>()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val decoded = MkissaCrypto.decodeSource(row.optString("sourceUrl"))
            if (decoded.startsWith("/apivtwo/")) {
                out += clockSources(decoded, mode)
            }
        }
        return out
    }

    private suspend fun clockSources(path: String, mode: String): List<PlayableSource> {
        val url = ALLANIME_ORIGIN + path.replace("/clock?", "/clock.json?")
        val body = getNoReferer(url) ?: return emptyList()
        val links = runCatching { JSONObject(body).optJSONArray("links") }.getOrNull() ?: return emptyList()
        val out = ArrayList<PlayableSource>(links.length())
        for (i in 0 until links.length()) {
            val link = links.optJSONObject(i) ?: continue
            val videoUrl = link.optString("link").trim()
            if (!videoUrl.startsWith("http")) continue
            val subtitles = mkissaSubtitles(link.optJSONArray("subtitles"))
            val resolution = link.optString("resolutionStr").trim().takeIf { it.isNotBlank() }
            val audio = if (mode == "dub") "DUB" else "SUB"
            val audioLanguage = if (mode == "dub") "en" else "ja"
            when {
                link.optBoolean("hls", false) -> out += PlayableSource(
                    url = videoUrl,
                    headers = playbackHeaders(),
                    label = resolution ?: "mkissa",
                    hls = true,
                    subtitles = subtitles,
                    quality = resolution,
                    audio = audio,
                    audioLanguage = audioLanguage,
                )
                link.optBoolean("mp4", false) -> out += PlayableSource(
                    url = videoUrl,
                    headers = playbackHeaders(),
                    label = resolution ?: "mkissa",
                    subtitles = subtitles,
                    quality = resolution,
                    audio = audio,
                    audioLanguage = audioLanguage,
                )
            }
        }
        return out.sortedByDescending { it.quality?.let(::resolutionValue) ?: 0 }
    }

    private fun getNoReferer(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (it.code !in 200..299) return null
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    private suspend fun session(): Session {
        val clock = now()
        session?.takeIf { clock < it.untilMs - 60_000L }?.let { return it }
        val epoch = MkissaCrypto.epoch(clock)
        val opened = bootstrap(epoch) ?: bootstrap(epoch - 1) ?: error(BLOCKED)
        session = opened
        return opened
    }

    private suspend fun bootstrap(epoch: Long): Session? {
        if (epoch < 0) return null
        val token = MkissaCrypto.bootToken(epoch, HOST, GROUP)
        return requestBootstrap(token, MkissaCrypto.BUILD_ID, epoch)
    }

    private fun requestBootstrap(token: String, buildId: String, epoch: Long): Session? {
        val url = "$API_ORIGIN/client-crypto/v1/bootstrap?buildId=$buildId&k=${MkissaCrypto.LANE}"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("User-Agent", USER_AGENT)
            .header("x-build-id", buildId)
            .header("x-aa-boot", token)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrElse { error(BLOCKED) }
        response.use { httpResponse ->
            val text = httpResponse.body?.string().orEmpty()
            if (httpResponse.code == 403 && text.contains("invalid_boot_token")) return null
            if (httpResponse.code !in 200..299) error(BLOCKED)
            val json = runCatching { JSONObject(text) }.getOrElse { error(BLOCKED) }
            return sessionFrom(json, epoch)
        }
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
        const val BLOCKED = "mkissa could not be reached."
        const val ORIGIN = "https://mkissa.to"
        private const val HOST = "mkissa.to"
        private const val GROUP = "mkissa"
        private const val API_ORIGIN = "https://api.mkissa.net"
        private const val API = "$API_ORIGIN/api"
        private const val ALLANIME_ORIGIN = "https://allanime.day"
        private val JSON_MEDIA = "application/json".toMediaType()
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private const val SEARCH_QUERY =
            "query(\$search:SearchInput,\$limit:Int){shows(search:\$search,limit:\$limit){" +
                "edges{_id aniListId availableEpisodesDetail}}}"

        fun playbackHeaders(): Map<String, String> = mapOf(
            "Referer" to "$ORIGIN/",
            "Origin" to ORIGIN,
            "User-Agent" to USER_AGENT,
        )
    }
}

internal data class ShowHit(val id: String, val episodeString: String)

internal fun mkissaPickShow(payload: String, anilistId: Int, episode: Int, mode: String): ShowHit? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val edges = root.optJSONObject("data")
        ?.optJSONObject("shows")
        ?.optJSONArray("edges")
        ?: return null
    val want = anilistId.toString()
    var fallback: ShowHit? = null
    for (i in 0 until edges.length()) {
        val edge = edges.optJSONObject(i) ?: continue
        if (edge.opt("aniListId")?.toString() != want) continue
        val id = edge.optString("_id")
        if (id.isBlank()) continue
        val listed = episodeStringFor(edge.optJSONObject("availableEpisodesDetail"), mode, episode)
        if (listed != null) return ShowHit(id, listed)
        if (fallback == null) fallback = ShowHit(id, episode.toString())
    }
    return fallback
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

/** Build the `SubtitleTrack` list from a `/clock.json` link's `subtitles` rows. */
internal fun mkissaSubtitles(rows: org.json.JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val out = ArrayList<SubtitleTrack>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val src = row.optString("src").trim()
        if (!src.startsWith("http")) continue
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

private fun resolutionValue(quality: String): Int =
    Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE).find(quality)?.groupValues?.get(1)?.toIntOrNull() ?: 0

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
