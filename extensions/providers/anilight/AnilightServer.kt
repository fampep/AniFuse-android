// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * On-device [AniLight](https://anilight.live/) resolve.
 *
 * Search is by title, then the AniList id on `/api/anime/{slug}` confirms the
 * season. Episode files come from `/api/sources` after a direct session.
 * The file tokens are not URLs; they play from the proxy host the API names,
 * as plain MP4. Captions are VTT from `/api/proxy/captions`.
 */
class AnilightServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "AniLight",
        description = "On-device anilight.live resolve. The episode file plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=anilight.live&sz=128",
        siteUrl = SITE,
    )

    private val session = AtomicReference<Session?>(null)

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val dub = audio.equals("dub", ignoreCase = true)
        val slug = findSlug(anilistId, titleHint) ?: error(MISSING)
        cache?.putShow(ID, anilistId, slug, "$SITE/anime/$slug")
        val payload = loadSources(slug, episode, dub) ?: error(if (dub) DUB else MISSING)
        val files = anilightPlayables(payload, dub, USER_AGENT)
        if (files.isEmpty()) error(if (dub) DUB else UNPLAYABLE)
        namedByServer(files, server.name)
    }

    private fun findSlug(anilistId: Int, titleHint: String?): String? {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { it.isNotBlank() }?.let { cached ->
            val details = anime(cached)
            if (details != null && details.anilistId == anilistId) return details.slug
        }
        val queries = anilightSearchQueries(titleHint)
        if (queries.isEmpty()) error("AniLight needs a title to find this show.")
        for (query in queries) {
            val hits = search(query)
            hits.firstOrNull { it.anilistId == anilistId }?.let { return it.slug }
            for (hit in hits.take(4)) {
                if (hit.anilistId > 0) continue
                val details = anime(hit.slug) ?: continue
                if (details.anilistId == anilistId) return details.slug
            }
        }
        return null
    }

    private fun search(query: String): List<AnilightHit> {
        val url = "$API/search?q=${enc(query)}&hideAdult=false"
        val body = get(url) ?: return emptyList()
        return anilightSearchHits(body)
    }

    private fun anime(slug: String): AnilightShow? {
        val body = get("$API/anime/${enc(slug)}") ?: return null
        return anilightAnime(body)
    }

    private fun loadSources(slug: String, episode: Int, dub: Boolean): String? {
        val primary = sources(slug, episode, dub, backup = false)
        if (primary != null && anilightHasSources(primary)) return primary
        return sources(slug, episode, dub, backup = true)?.takeIf { anilightHasSources(it) }
            ?: primary
    }

    private fun sources(slug: String, episode: Int, dub: Boolean, backup: Boolean): String? {
        val lang = if (dub) "dub" else "sub"
        val extra = if (backup) "&backup=true" else ""
        val url = "$API/sources?slug=${enc(slug)}&episode=$episode&language=$lang$extra"
        var token = sessionToken(force = false) ?: return null
        var reply = get(url, token)
        if (reply == null) {
            token = sessionToken(force = true) ?: return null
            reply = get(url, token)
        }
        return reply
    }

    private fun sessionToken(force: Boolean): String? {
        val now = System.currentTimeMillis()
        if (!force) {
            session.get()?.takeIf { it.expiresAt > now + 60_000L }?.let { return it.token }
        }
        val body = post("$API/sources/verify", """{"token":"direct"}""") ?: return null
        val opened = anilightSession(body) ?: return null
        session.set(Session(opened.first, opened.second))
        return opened.first
    }

    private fun get(url: String, sessionToken: String? = null): String? {
        val builder = Request.Builder().url(url).get()
        headers(sessionToken).forEach { (name, value) -> builder.header(name, value) }
        return read(builder.build())
    }

    private fun post(url: String, json: String): String? {
        val builder = Request.Builder()
            .url(url)
            .post(json.toRequestBody(JSON))
        headers(null).forEach { (name, value) -> builder.header(name, value) }
        return read(builder.build())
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

    private fun headers(sessionToken: String?): Map<String, String> {
        val out = linkedMapOf(
            "Accept" to "application/json, text/plain, */*",
            "Origin" to SITE,
            "Referer" to "$SITE/",
            "User-Agent" to USER_AGENT,
        )
        if (!sessionToken.isNullOrBlank()) out["x-source-session"] = sessionToken
        return out
    }

    @Suppress("DEPRECATION")
    private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    private data class Session(val token: String, val expiresAt: Long)

    companion object {
        const val ID = "anilight"
        const val SITE = "https://anilight.live"
        const val API = "https://api.anilight.live/api"
        const val MISSING = "AniLight does not have this episode."
        const val BLOCKED = "AniLight could not be reached."
        const val DUB = "AniLight only has subbed audio for this episode."
        const val UNPLAYABLE = "AniLight did not return a file this player can open."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal data class AnilightHit(
    val slug: String,
    val anilistId: Int,
)

internal data class AnilightShow(
    val slug: String,
    val anilistId: Int,
)

internal fun anilightSearchQueries(titleHint: String?): List<String> {
    val raw = titleHint.orEmpty().substringBefore("||").trim()
    if (raw.isEmpty()) return emptyList()
    val out = LinkedHashSet<String>()
    out += raw
    raw.split(Regex("""\s*[|/·]\s*"""))
        .map { it.trim() }
        .filter { it.length >= 3 }
        .forEach { out += it }
    return out.toList().take(4)
}

internal fun anilightSearchHits(json: String): List<AnilightHit> {
    val root = runCatching { JSONArray(json) }.getOrNull()
        ?: runCatching { JSONObject(json).optJSONArray("data") }.getOrNull()
        ?: return emptyList()
    val out = ArrayList<AnilightHit>()
    for (index in 0 until root.length()) {
        val row = root.optJSONObject(index) ?: continue
        val slug = row.optString("slug").trim()
        if (slug.isEmpty()) continue
        out += AnilightHit(slug = slug, anilistId = row.optInt("anilistId", 0))
    }
    return out
}

internal fun anilightAnime(json: String): AnilightShow? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val data = root.optJSONObject("data") ?: root
    val slug = data.optString("slug").trim()
    val anilistId = data.optInt("anilistId", 0)
    if (slug.isEmpty() || anilistId <= 0) return null
    return AnilightShow(slug, anilistId)
}

internal fun anilightSession(json: String): Pair<String, Long>? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val token = root.optString("sessionToken").trim()
    if (token.isEmpty() || token.contains(" ") || token.contains("\n")) return null
    val expires = root.optLong("expiresAt", 0L)
    return token to expires
}

internal fun anilightHasSources(json: String): Boolean = anilightSources(json).isNotEmpty()

internal fun anilightSources(json: String): List<AnilightFile> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    val proxies = ArrayList<String>()
    val proxyRows = root.optJSONArray("streamProxies") ?: JSONArray()
    for (index in 0 until proxyRows.length()) {
        val host = proxyRows.optString(index).trim()
        if (anilightProxy(host)) proxies += host.trimEnd('/')
    }
    val rows = root.optJSONArray("sources") ?: return emptyList()
    val files = ArrayList<AnilightFile>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val raw = row.optString("url").trim()
        val url = anilightFileUrl(raw, proxies) ?: continue
        val quality = row.optString("quality").trim().ifBlank { "HD" }
        val type = row.optString("type").trim()
        files += AnilightFile(url = url, quality = quality, hls = anilightHls(url, type))
    }
    return files.sortedByDescending { anilightHeight(it.quality) }
}

internal data class AnilightFile(
    val url: String,
    val quality: String,
    val hls: Boolean,
)

internal fun anilightFileUrl(raw: String, proxies: List<String>): String? {
    val text = raw.trim()
    if (text.isEmpty() || text.contains("..") || text.contains("\\") || text.contains(" ")) return null
    if (text.startsWith("https://")) {
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        if (uri.userInfo != null) return null
        val host = uri.host ?: return null
        val allowed = host.equals("api.anilight.live", true) ||
            proxies.any { proxyHost(it).equals(host, true) }
        if (!allowed) return null
        val path = uri.path.orEmpty()
        if (!path.endsWith(".mp4") && !path.endsWith(".m3u8") && !path.contains("/e/")) return null
        return text
    }
    if (text.startsWith("/") || text.contains("/")) return null
    if (!text.contains('.')) return null
    val proxy = proxies.firstOrNull { anilightProxy(it) } ?: return null
    return proxy.trimEnd('/') + "/e/" + text
}

private fun proxyHost(raw: String): String =
    runCatching { URI(raw.trim()).host }.getOrNull().orEmpty()

internal fun anilightProxy(raw: String): Boolean {
    val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.userInfo != null) return false
    val host = uri.host ?: return false
    if (host.equals("localhost", true) || host.endsWith(".local")) return false
    return host.any { it == '.' }
}

internal fun anilightCaptionUrl(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty() || text.contains("..") || text.contains("\\") || text.contains(" ")) return null
    if (text.startsWith("https://")) {
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        if (uri.userInfo != null) return null
        if (!uri.host.equals("api.anilight.live", true)) return null
        if (uri.path != "/api/proxy/captions") return null
        return text
    }
    if (text.contains("/") || !text.contains('.')) return null
    val token = java.net.URLEncoder.encode(text, Charsets.UTF_8.name())
    return "${AnilightServer.API}/proxy/captions?token=$token"
}

internal fun anilightCaptions(json: String): List<SubtitleTrack> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("tracks") ?: return emptyList()
    val tracks = ArrayList<SubtitleTrack>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        if (row.optString("kind").equals("thumbnails", true)) continue
        val url = anilightCaptionUrl(row.optString("url").ifBlank { row.optString("file") }) ?: continue
        val lang = row.optString("lang").ifBlank { row.optString("label") }.trim()
        if (lang.isEmpty()) continue
        tracks += SubtitleTrack(
            url = url,
            label = anilightCaptionLabel(lang),
            language = lang.substringBefore('-').lowercase(),
            mimeType = "text/vtt",
        )
    }
    return tracks.sortedBy { if (it.language == "en") 0 else 1 }
}

internal fun anilightPlayables(json: String, dub: Boolean, userAgent: String): List<PlayableSource> {
    val files = anilightSources(json)
    if (files.isEmpty()) return emptyList()
    val captions = anilightCaptions(json)
    val mode = if (dub) "dub" else "sub"
    return files.map { file ->
        val fields = BuiltInSourceMeta.animegg(file.quality, mode)
        PlayableSource(
            url = file.url,
            headers = anilightPlaybackHeaders(userAgent),
            label = fields.quality ?: file.quality,
            stripBytes = 0,
            subtitles = captions,
            hls = file.hls,
            quality = fields.quality ?: file.quality,
            audio = fields.audio,
            audioLanguage = requestedAudioLanguage(mode),
        )
    }
}

internal fun anilightPlaybackHeaders(userAgent: String): Map<String, String> = linkedMapOf(
    "Referer" to "${AnilightServer.SITE}/",
    "Origin" to AnilightServer.SITE,
    "User-Agent" to userAgent,
    "Accept" to "*/*",
)

internal fun anilightHls(url: String, type: String): Boolean =
    type.equals("hls", true) || url.contains(".m3u8", ignoreCase = true)

internal fun anilightHeight(quality: String): Int =
    Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE).find(quality)?.groupValues?.get(1)?.toIntOrNull() ?: 0

private fun anilightCaptionLabel(lang: String): String = when (lang.lowercase()) {
    "en" -> "English"
    "en-sdh" -> "English SDH"
    "en-signs" -> "English Signs"
    "es" -> "Spanish"
    "ja", "jp" -> "Japanese"
    else -> lang
}
