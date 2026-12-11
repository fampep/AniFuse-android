// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.skip.SkipInterval
import site.anikitty.app.data.skip.SkipTimes
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * On-device [Animetsu](https://animetsu.site/) resolve.
 *
 * Search is by title. The row's AniList id picks the season. Episode files
 * come from `/v2/api/anime/oppai`. Playback stays on the proxy URL that
 * response names, and a server is kept only when its first segment answers.
 */
class AnimetsuServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Animetsu",
        description = "On-device animetsu.site resolve. The episode playlist plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=animetsu.site&sz=128",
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
        val dub = audio.equals("dub", ignoreCase = true)
        val showId = findShow(anilistId, titleHint) ?: error(MISSING)
        cache?.putShow(ID, anilistId, showId, "$SITE/watch/$showId")
        if (dub && audioHasDub(showId, episode) == false) error(DUB)
        val mode = if (dub) "dub" else "sub"
        val opened = openServer(showId, episode, mode) ?: error(if (dub) DUB else MISSING)
        namedByServer(listOf(opened), server.name)
    }

    private fun findShow(anilistId: Int, titleHint: String?): String? {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { animetsuId(it) }?.let { cached ->
            if (animeAnilist(cached) == anilistId) return cached
        }
        val queries = animetsuSearchQueries(titleHint)
        if (queries.isEmpty()) error("Animetsu needs a title to find this show.")
        for (query in queries) {
            val hit = search(query).firstOrNull { it.anilistId == anilistId } ?: continue
            return hit.id
        }
        return null
    }

    private fun search(query: String): List<AnimetsuHit> {
        val body = get("$API/v2/api/search?q=${enc(query)}") ?: return emptyList()
        return animetsuSearchHits(body)
    }

    private fun animeAnilist(id: String): Int {
        if (!animetsuId(id)) return 0
        val body = get("$API/v2/api/anime/$id") ?: return 0
        return animetsuAnilistId(body)
    }

    private fun audioHasDub(id: String, episode: Int): Boolean? {
        val body = get("$API/v2/api/anime/audio/$id/$episode") ?: return null
        return animetsuHasDub(body)
    }

    private fun openServer(id: String, episode: Int, mode: String): PlayableSource? {
        val servers = serverIds(id, episode)
        for (serverId in servers) {
            val payload = get(
                "$API/v2/api/anime/oppai/$id/$episode?server=${enc(serverId)}&source_type=$mode",
            ) ?: continue
            val opened = animetsuOpened(payload, mode) ?: continue
            if (!animetsuProxyCanPlay(opened.url)) continue
            if (!playlistPlays(opened.url, AnimetsuServer.SITE + "/")) continue
            return opened
        }
        return null
    }

    private fun serverIds(id: String, episode: Int): List<String> {
        val body = get("$API/v2/api/anime/servers/$id/$episode")
        val listed = body?.let { animetsuServers(it) }.orEmpty()
        return if (listed.isEmpty()) listOf("default") else listed
    }

    private fun playlistPlays(url: String, referer: String): Boolean {
        val master = getText(url, referer) ?: return false
        if (!master.trimStart().startsWith("#EXTM3U")) return false
        val media = if (animetsuIsMaster(master)) {
            val variant = animetsuStreamUrl(master) ?: return false
            getText(variant, referer) ?: return false
        } else {
            master
        }
        if (!media.trimStart().startsWith("#EXTM3U")) return false
        val segment = animetsuSegmentUrl(media) ?: return false
        return headOk(segment, referer)
    }

    private fun get(url: String): String? = read(jsonRequest(url))

    private fun getText(url: String, referer: String): String? = read(mediaRequest(url, referer))

    private fun headOk(url: String, referer: String): Boolean {
        val call = http.newCall(mediaRequest(url, referer).newBuilder().head().build())
        call.timeout().timeout(8, TimeUnit.SECONDS)
        val response = runCatching { call.execute() }.getOrNull() ?: return false
        response.use { return it.code in 200..299 || it.code == 405 }
    }

    private fun jsonRequest(url: String): Request {
        val builder = Request.Builder().url(url).get()
        apiHeaders().forEach { (name, value) -> builder.header(name, value) }
        return builder.build()
    }

    private fun mediaRequest(url: String, referer: String): Request {
        val builder = Request.Builder().url(url).get()
        animetsuPlaybackHeaders(USER_AGENT, referer).forEach { (name, value) ->
            builder.header(name, value)
        }
        return builder.build()
    }

    private fun read(request: Request): String? {
        val call = http.newCall(request)
        call.timeout().timeout(12, TimeUnit.SECONDS)
        val response = runCatching { call.execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (providerChallenged(it.code, text)) return null
            if (it.code !in 200..299) return null
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    private fun apiHeaders(): Map<String, String> = linkedMapOf(
        "Accept" to "application/json, text/plain, */*",
        "Origin" to SITE,
        "Referer" to "$SITE/",
        "User-Agent" to USER_AGENT,
    )

    @Suppress("DEPRECATION")
    private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    companion object {
        const val ID = "animetsu"
        const val SITE = "https://animetsu.site"
        const val API = "https://api.animetsu.site"
        const val MISSING = "Animetsu does not have this episode."
        const val BLOCKED = "Animetsu could not be reached."
        const val DUB = "Animetsu only has subbed audio for this episode."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal data class AnimetsuHit(
    val id: String,
    val anilistId: Int,
)

internal fun animetsuSearchQueries(titleHint: String?): List<String> {
    val raw = titleHint.orEmpty()
    if (raw.isBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    raw.split(Regex("""\s*\|\|\s*"""))
        .map { it.trim() }
        .filter { it.length >= 2 && !it.startsWith("mal:", ignoreCase = true) }
        .forEach { out += it }
    return out.toList().take(4)
}

internal fun animetsuSearchHits(json: String): List<AnimetsuHit> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("results") ?: root.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<AnimetsuHit>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val id = row.optString("id").trim()
        val anilistId = row.optInt("anilist_id", 0)
        if (!animetsuId(id) || anilistId <= 0) continue
        out += AnimetsuHit(id, anilistId)
    }
    return out
}

internal fun animetsuAnilistId(json: String): Int {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return 0
    return root.optInt("anilist_id", 0)
}

internal fun animetsuHasDub(json: String): Boolean? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    if (!root.has("dub")) return null
    return root.optBoolean("dub", false)
}

internal fun animetsuServers(json: String): List<String> {
    val rows = runCatching { JSONArray(json) }.getOrNull()
        ?: runCatching { JSONObject(json).optJSONArray("servers") }.getOrNull()
        ?: return emptyList()
    val ranked = ArrayList<Pair<String, Boolean>>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val id = row.optString("id").trim()
        if (id.isEmpty() || id.length > 32 || id.any { !it.isLetterOrDigit() && it != '-' && it != '_' }) continue
        ranked += id to row.optBoolean("default", false)
    }
    return ranked.sortedByDescending { it.second }.map { it.first }.distinct()
}

internal fun animetsuOpened(json: String, mode: String): PlayableSource? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val source = root.optJSONArray("sources")?.optJSONObject(0) ?: return null
    if (source.optString("type").equals("iframe", true)) return null
    val url = animetsuProxyUrl(source.optString("url")) ?: return null
    val quality = source.optString("quality").trim().ifBlank { "HD" }
    val fields = BuiltInSourceMeta.animegg(quality, mode)
    // The proxy 403s when Referer is the upstream site. It answers for animetsu.site.
    return PlayableSource(
        url = url,
        headers = animetsuPlaybackHeaders(AnimetsuServer.USER_AGENT, "${AnimetsuServer.SITE}/"),
        label = fields.quality ?: quality,
        subtitles = animetsuSubtitles(root),
        skip = animetsuSkip(root),
        hls = true,
        quality = fields.quality ?: quality,
        audio = fields.audio,
        audioLanguage = requestedAudioLanguage(mode),
    )
}

/**
 * The proxy can name a file it cannot fetch. Those playlists open and every
 * segment 404s, so they must not win the race.
 */
internal fun animetsuProxyCanPlay(proxyUrl: String): Boolean {
    val host = animetsuInnerHost(proxyUrl).lowercase()
    if (host.isEmpty()) return false
    if (host == "flixcloud.cc" || host.endsWith(".flixcloud.cc")) return false
    if (host == "fernbucket.cc" || host.endsWith(".fernbucket.cc")) return false
    return true
}

internal fun animetsuInnerHost(proxyUrl: String): String {
    val inner = animetsuQuery(proxyUrl, "url") ?: return ""
    return runCatching { URI(inner).host }.getOrNull().orEmpty()
}

internal fun animetsuProxyUrl(raw: String): String? {
    val text = raw.trim()
    if (!text.startsWith("https://") || text.contains(" ") || text.contains("..")) return null
    val uri = runCatching { URI(text) }.getOrNull() ?: return null
    if (uri.userInfo != null) return null
    if (!uri.host.equals("api.animetsu.site", true)) return null
    if (uri.path != "/proxy") return null
    val inner = animetsuQuery(text, "url") ?: return null
    if (!inner.startsWith("https://") || inner.contains(" ")) return null
    return text
}

internal fun animetsuIsMaster(playlist: String): Boolean =
    playlist.contains("#EXT-X-STREAM-INF", ignoreCase = true)

internal fun animetsuStreamUrl(playlist: String): String? =
    animetsuHttpLines(playlist).firstOrNull { animetsuProxyUrl(it) != null }

internal fun animetsuSegmentUrl(playlist: String): String? =
    animetsuHttpLines(playlist).firstOrNull { line ->
        animetsuProxyUrl(line) != null && !line.contains(".m3u8", ignoreCase = true)
    }

internal fun animetsuPlaybackHeaders(userAgent: String, referer: String): Map<String, String> = linkedMapOf(
    "Referer" to referer,
    "Origin" to AnimetsuServer.SITE,
    "User-Agent" to userAgent,
    "Accept" to "*/*",
)

private fun animetsuSubtitles(root: JSONObject): List<SubtitleTrack> {
    val rows = root.optJSONArray("subtitles") ?: root.optJSONArray("subs") ?: return emptyList()
    val tracks = ArrayList<SubtitleTrack>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val url = animetsuProxyUrl(row.optString("url").ifBlank { row.optString("file") }) ?: continue
        val label = row.optString("label").ifBlank { row.optString("lang") }.trim()
        if (label.isEmpty()) continue
        tracks += SubtitleTrack(
            url = url,
            label = label.substringBefore('·').trim().ifBlank { label },
            language = animetsuLanguage(label),
            mimeType = "text/vtt",
        )
        if (tracks.size >= 8) break
    }
    return tracks.sortedBy { if (it.language == "en") 0 else 1 }
}

private fun animetsuSkip(root: JSONObject): SkipTimes {
    val intro = animetsuInterval(root.optJSONObject("intro") ?: root.optJSONObject("skips")?.optJSONObject("intro"))
    val outro = animetsuInterval(root.optJSONObject("outro") ?: root.optJSONObject("skips")?.optJSONObject("outro"))
    return SkipTimes(intro = intro, outro = outro)
}

private fun animetsuInterval(row: JSONObject?): SkipInterval? {
    if (row == null) return null
    val start = row.optDouble("start", Double.NaN)
    val end = row.optDouble("end", Double.NaN)
    if (!start.isFinite() || !end.isFinite()) return null
    if (end - start < 1.0 || end - start > 300.0) return null
    return SkipInterval(start, end)
}

private fun animetsuHttpLines(playlist: String): List<String> =
    playlist.lineSequence().map { it.trim() }.filter { it.startsWith("https://") }.toList()

private fun animetsuQuery(url: String, name: String): String? {
    val query = url.substringAfter('?', "")
    for (part in query.split('&')) {
        val key = part.substringBefore('=')
        if (!key.equals(name, true)) continue
        val value = part.substringAfter('=', "")
        return runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrNull()
    }
    return null
}

private fun animetsuLanguage(label: String): String {
    val word = label.substringBefore('·').substringBefore('-').trim().lowercase()
    return when (word) {
        "english", "en" -> "en"
        "japanese", "ja", "jp" -> "ja"
        "spanish", "es" -> "es"
        else -> word.take(12)
    }
}

internal fun animetsuId(value: String): Boolean =
    value.matches(Regex("""[0-9a-fA-F]{24}"""))
