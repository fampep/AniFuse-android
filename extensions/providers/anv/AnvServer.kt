// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import site.anikitty.app.data.skip.malIdFromTitleHint
import java.util.concurrent.TimeUnit

/**
 * On-device [anv](https://anv.to/) resolve.
 *
 * `/anime/fool-night-faef2-episode-1` is their slug plus the episode.
 * Search finds that show, then `POST /api/episode` returns their own
 * `/stream/.../index.m3u8`. A source whose media playlist does not open
 * is skipped. Orange did that for Fool Night episode 1; Pear played.
 */
class AnvServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "anv",
        description = "On-device anv.to resolve. Their episode file plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=anv.to&sz=128",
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
        warm()
        val show = findShow(anilistId, titleHint)
        cache?.putShow(ID, anilistId, "${show.id}:${show.malId}", "$SITE/anime/${show.slug}")
        if (show.slug.isNotBlank()) get("$SITE/anime/${show.slug}")
        val opened = openEpisode(show, episode, dub) ?: error(if (dub) DUB else MISSING)
        namedByServer(listOf(opened), server.name)
    }

    private fun findShow(anilistId: Int, titleHint: String?): AnvShow {
        cache?.getShow(ID, anilistId)?.siteId?.let { saved ->
            val parts = saved.split(':')
            val id = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val mal = parts.getOrNull(1)?.toIntOrNull() ?: 0
            if (id > 0 && mal > 0) return AnvShow(id, mal, "")
        }
        val malId = malIdFromTitleHint(titleHint)
        val queries = anvSearchQueries(titleHint)
        if (queries.isEmpty() && malId <= 0) error("anv needs a title to find this show.")
        for (query in queries.ifEmpty { listOf("") }) {
            if (query.isBlank()) continue
            val body = post(
                "$SITE/api/catalog",
                JSONObject()
                    .put("operation", "SearchAnime")
                    .put(
                        "variables",
                        JSONObject().put("search", query).put("page", 1).put("perPage", 8),
                    )
                    .toString(),
            ) ?: continue
            anvPickShow(body, anilistId, malId)?.let { return it }
        }
        error(MISSING)
    }

    private fun openEpisode(show: AnvShow, episode: Int, dub: Boolean): PlayableSource? {
        val body = post(
            "$SITE/api/episode",
            JSONObject()
                .put("anilistId", show.id)
                .put("malId", show.malId)
                .put("episode", episode)
                .put("first", true)
                .toString(),
        ) ?: return null
        val sources = anvSources(body, dub)
        if (sources.isEmpty()) return null
        for (source in sources) {
            val absolute = anvAbsolute(source.url) ?: continue
            val master = get(absolute) ?: continue
            if (!anvLooksLikeHls(master)) continue
            val variant = anvVariantUrl(master, absolute)
            if (variant != null) {
                val media = get(variant) ?: continue
                if (!anvLooksLikeHls(media) || anvIsStub(media)) continue
            }
            val mode = if (dub) "dub" else "sub"
            val fields = BuiltInSourceMeta.anv(anvBestVariant(master), mode)
            return PlayableSource(
                url = absolute,
                headers = playbackHeaders(),
                label = fields.quality ?: source.label.ifBlank { if (dub) "DUB" else "SUB" },
                hls = true,
                quality = fields.quality,
                audio = fields.audio ?: if (dub) "DUB" else "SUB",
                audioLanguage = requestedAudioLanguage(mode),
                subtitles = source.tracks,
            )
        }
        return null
    }

    private fun warm() {
        get("$SITE/")
    }

    private fun playbackHeaders(): Map<String, String> {
        val cookie = http.cookieJar.loadForRequest("$SITE/".toHttpUrlOrNull()!!).joinToString("; ") { "${it.name}=${it.value}" }
        val headers = linkedMapOf(
            "Referer" to "$SITE/",
            "Origin" to SITE,
            "User-Agent" to USER_AGENT,
        )
        if (cookie.isNotBlank()) headers["Cookie"] = cookie
        return headers
    }

    private fun get(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .header("Origin", SITE)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (providerChallenged(it.code, text)) error(BLOCKED)
            if (it.code !in 200..299) return null
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    private fun post(url: String, json: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .header("Origin", SITE)
            .post(json.toRequestBody(JSON_MEDIA))
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (providerChallenged(it.code, text)) error(BLOCKED)
            if (it.code !in 200..299) return null
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    companion object {
        const val ID = "anv"
        const val SITE = "https://anv.to"
        const val MISSING = "anv does not have this episode."
        const val BLOCKED = "anv could not be reached."
        const val DUB = "anv does not have this episode in English."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA = "application/json".toMediaType()

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .cookieJar(MemoryCookieJar())
            .build()
    }
}

internal data class AnvShow(val id: Int, val malId: Int, val slug: String)

internal data class AnvFile(val label: String, val url: String, val tracks: List<SubtitleTrack>)

internal fun anvSearchQueries(titleHint: String?): List<String> {
    if (titleHint.isNullOrBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    for (part in titleHint.split("||")) {
        val cleaned = part.replace(Regex("""\bmal:\d+\b""", RegexOption.IGNORE_CASE), "").trim()
        if (cleaned.length < 2) continue
        out += cleaned
        if (out.size == 3) break
    }
    return out.toList()
}

internal fun anvBannerAnilistId(url: String?): Int {
    val raw = Regex("""/banner/(\d+)-""").find(url.orEmpty())?.groupValues?.getOrNull(1) ?: return 0
    return raw.toIntOrNull()?.takeIf { it > 0 } ?: 0
}

internal fun anvPickShow(payload: String, anilistId: Int, malId: Int): AnvShow? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val media = root.optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return null
    val shows = ArrayList<AnvShow>(media.length())
    val banners = ArrayList<Int>(media.length())
    val titles = ArrayList<String>(media.length())
    for (i in 0 until media.length()) {
        val row = media.optJSONObject(i) ?: continue
        val id = row.optInt("id")
        val mal = row.optInt("idMal")
        val slug = row.optString("slug").trim()
        if (id <= 0 || mal <= 0 || slug.isBlank()) continue
        shows += AnvShow(id, mal, slug)
        banners += anvBannerAnilistId(row.optString("bannerImage"))
        val title = row.optJSONObject("title")
        titles += title?.optString("english").orEmpty().ifBlank { title?.optString("romaji").orEmpty() }
    }
    if (malId > 0) shows.firstOrNull { it.malId == malId }?.let { return it }
    if (anilistId > 0) {
        val index = banners.indexOf(anilistId)
        if (index >= 0) return shows[index]
    }
    return null
}

internal fun anvSources(payload: String, dub: Boolean): List<AnvFile> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    if (!root.optString("status").equals("ready", ignoreCase = true)) return emptyList()
    val variants = root.optJSONArray("variants") ?: return emptyList()
    val want = if (dub) "dub" else "sub"
    var lane = null as org.json.JSONObject?
    for (i in 0 until variants.length()) {
        val row = variants.optJSONObject(i) ?: continue
        if (row.optString("id").equals(want, ignoreCase = true)) lane = row
    }
    val sources = lane?.optJSONArray("sources") ?: return emptyList()
    val out = ArrayList<AnvFile>(sources.length())
    for (i in 0 until sources.length()) {
        val row = sources.optJSONObject(i) ?: continue
        val url = row.optString("url").trim()
        if (url.isBlank()) continue
        out += AnvFile(
            label = row.optString("label").trim(),
            url = url,
            tracks = anvTracks(row),
        )
    }
    return out
}

internal fun anvAbsolute(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) return trimmed
    if (trimmed.startsWith("/")) return "${AnvServer.SITE}$trimmed"
    return null
}

internal fun anvVariantUrl(master: String, masterUrl: String): String? {
    val rows = master.lineSequence().map { it.trim() }.toList()
    for (i in rows.indices) {
        if (!rows[i].startsWith("#EXT-X-STREAM-INF")) continue
        val path = rows.getOrNull(i + 1)?.takeIf { it.isNotBlank() && !it.startsWith("#") } ?: continue
        return anvResolve(masterUrl, path)
    }
    return null
}

internal fun anvResolve(base: String, relative: String): String? {
    val root = base.toHttpUrlOrNull() ?: return anvAbsolute(relative)
    return root.resolve(relative)?.toString()
}

internal fun anvLooksLikeHls(body: String): Boolean = body.trimStart().startsWith("#EXTM3U")

internal fun anvIsStub(playlist: String): Boolean {
    val seconds = anvDurationSeconds(playlist)
    return seconds > 0.0 && seconds < 180.0
}

internal fun anvDurationSeconds(playlist: String): Double {
    var total = 0.0
    var any = false
    for (line in playlist.lineSequence()) {
        if (!line.startsWith("#EXTINF:")) continue
        val seconds = line.removePrefix("#EXTINF:").substringBefore(',').toDoubleOrNull() ?: continue
        total += seconds
        any = true
    }
    return if (any) total else 0.0
}

internal fun anvBestVariant(playlist: String): String {
    var best = ""
    var bestHeight = -1
    for (line in playlist.lineSequence()) {
        if (!line.startsWith("#EXT-X-STREAM-INF")) continue
        val height = Regex("""RESOLUTION=\d+x(\d+)""")
            .find(line)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
            ?: 0
        if (height >= bestHeight) {
            best = line
            bestHeight = height
        }
    }
    return best
}

private fun anvTracks(source: JSONObject): List<SubtitleTrack> {
    val rows = source.optJSONArray("tracks") ?: return emptyList()
    val out = ArrayList<SubtitleTrack>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val src = anvAbsolute(row.optString("src").ifBlank { row.optString("file") }) ?: continue
        val label = row.optString("label").ifBlank { "English" }
        val language = row.optString("language").ifBlank { anvLanguage(label) }
        out += SubtitleTrack(
            url = src,
            label = label,
            language = language,
            mimeType = "text/vtt",
        )
    }
    return out.sortedByDescending { it.language == "en" }
}

private fun anvLanguage(label: String): String = when (label.trim().lowercase()) {
    "english" -> "en"
    "japanese" -> "ja"
    else -> "und"
}
