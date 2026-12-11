// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * On-device zanix.tr resolve.
 *
 * The site plays through two embeds, both keyed by AniList id. Z-Cloud
 * (`zanixcloud.blog/e/ani/{id}/{episode}/{sub|dub}`) is the default server and
 * the only one that lists working subtitles: the page names a file id, the
 * player asks `/nonce` for a one-shot token, and `/getSources` answers with the
 * HLS master, the subtitle files, and the intro / credits marks. R-Cloud
 * (`novuscloud.buzz/embed/hd-1/ani/…`) is the fallback and needs no token.
 * Playback stays on this phone and sends the embed Referer the CDN checks.
 */
class ZanixServer(
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "zanix",
        description = "On-device zanix.tr resolve. Z-Cloud first, R-Cloud as the fallback. Sub and dub.",
        iconUrl = "https://www.google.com/s2/favicons?domain=zanix.tr&sz=128",
        siteUrl = ORIGIN,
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
        val type = if (dub) "dub" else "sub"
        val cloud = try {
            zanixCloud(anilistId, episode, type, dub)
        } catch (err: Exception) {
            if (err is CancellationException) throw err
            null
        }
        if (cloud != null) return@withContext listOf(cloud)
        listOf(rCloud(anilistId, episode, type, dub))
    }

    private suspend fun zanixCloud(
        anilistId: Int,
        episode: Int,
        type: String,
        dub: Boolean,
    ): PlayableSource {
        val embed = zanixCloudEmbedUrl(anilistId, episode, type)
        val page = readEmbed(embed, cloudPageHeaders()) ?: error(BLOCKED)
        if (zanixBlocked(page.code, page.text)) error(BLOCKED)
        if (page.code == 404) error(MISSING)
        if (page.code !in 200..299) error(BLOCKED)
        val fileId = zanixCloudFileId(page.text) ?: error(MISSING)
        val body = readSources(embed, "$CLOUD/getSources?id=$fileId&s=zcdn") ?: error(BLOCKED)
        if (zanixBlocked(body.code, body.text)) error(BLOCKED)
        if (body.code == 404) error(MISSING)
        if (body.code !in 200..299) error(BLOCKED)
        val link = zanixCloudLink(body.text, USER_AGENT) ?: error(MISSING)
        return playable(link, dub)
    }

    private suspend fun rCloud(
        anilistId: Int,
        episode: Int,
        type: String,
        dub: Boolean,
    ): PlayableSource {
        val embed = zanixEmbedUrl(anilistId, episode, type)
        val page = readEmbed(embed, pageHeaders()) ?: error(BLOCKED)
        if (zanixBlocked(page.code, page.text)) error(BLOCKED)
        if (page.code == 404) error(MISSING)
        if (page.code !in 200..299) error(BLOCKED)
        val sourcesPath = zanixSourcesPath(page.text) ?: error(MISSING)
        val body = read("$PLAYER$sourcesPath", ajaxHeaders(embed)) ?: error(BLOCKED)
        if (zanixBlocked(body.code, body.text)) error(BLOCKED)
        if (body.code == 404) error(MISSING)
        if (body.code !in 200..299) error(BLOCKED)
        val link = zanixLink(body.text, embed, USER_AGENT) ?: error(MISSING)
        return playable(link, dub)
    }

    private fun playable(link: ZanixLink, dub: Boolean): PlayableSource {
        val playlist = read(link.url, link.headers) ?: error(BLOCKED)
        if (playlist.code !in 200..299) error(BLOCKED)
        return zanixPlayable(link, playlist.text, dub) ?: error(MISSING)
    }

    private fun read(url: String, headers: Map<String, String>): HttpText? {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        val response = runCatching { http.newCall(builder.build()).execute() }.getOrNull() ?: return null
        response.use { return HttpText(it.code, it.body?.string().orEmpty()) }
    }

    /**
     * Both embed hosts answer 502 now and then when their CDN is busy. A miss
     * there is a hard failure the race does not retry, so one fresh page is
     * fetched — it also hands back a new token.
     */
    private suspend fun readEmbed(url: String, headers: Map<String, String>): HttpText? {
        val first = read(url, headers)
        if (first != null && first.code !in 500..599) return first
        delay(RETRY_DELAY_MS)
        return read(url, headers)
    }

    /**
     * Z-Cloud's `/getSources` wants the nonce its player fetches first, and
     * answers 403 when the token is stale. One fresh nonce is enough.
     */
    private fun readSources(embedUrl: String, url: String): HttpText? {
        repeat(2) {
            val nonce = zanixCloudNonce(read("$CLOUD/nonce", cloudAjaxHeaders(embedUrl))?.text.orEmpty())
            val headers = cloudAjaxHeaders(embedUrl) + ("X-Playback-Nonce" to nonce)
            val body = read(url, headers) ?: return null
            if (body.code != 403) return body
        }
        return null
    }

    private fun pageHeaders(): Map<String, String> = mapOf(
        "Accept" to "text/html,application/xhtml+xml",
        "Referer" to "$ORIGIN/",
        "User-Agent" to USER_AGENT,
    )

    /**
     * zanixcloud.blog only lets the embed through when the request looks like
     * the iframe navigation zanix.tr makes.
     */
    private fun cloudPageHeaders(): Map<String, String> = pageHeaders() + mapOf(
        "Sec-Fetch-Dest" to "iframe",
        "Sec-Fetch-Mode" to "navigate",
        "Sec-Fetch-Site" to "cross-site",
        "Upgrade-Insecure-Requests" to "1",
    )

    private fun cloudAjaxHeaders(embedUrl: String): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "Referer" to embedUrl,
        "User-Agent" to USER_AGENT,
        "X-Requested-With" to "XMLHttpRequest",
        "Sec-Fetch-Dest" to "empty",
        "Sec-Fetch-Mode" to "cors",
        "Sec-Fetch-Site" to "same-origin",
    )

    private fun ajaxHeaders(embedUrl: String): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "Referer" to embedUrl,
        "Origin" to PLAYER,
        "User-Agent" to USER_AGENT,
        "X-Requested-With" to "XMLHttpRequest",
    )

    private data class HttpText(val code: Int, val text: String)

    companion object {
        const val ID = "zanix"
        const val MISSING = "zanix does not have this episode."
        const val BLOCKED = "zanix could not be reached."
        const val ORIGIN = "https://zanix.tr"
        const val CLOUD = "https://zanixcloud.blog"
        const val PLAYER = "https://novuscloud.buzz"
        private const val RETRY_DELAY_MS = 400L
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}

internal data class ZanixLink(
    val url: String,
    val headers: Map<String, String>,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val skip: site.anikitty.app.data.skip.SkipTimes = site.anikitty.app.data.skip.SkipTimes(),
)

/** The Z-Cloud embed for one AniList entry, episode, and audio track. */
internal fun zanixCloudEmbedUrl(anilistId: Int, episode: Int, type: String): String =
    "${ZanixServer.CLOUD}/e/ani/$anilistId/$episode/$type"

/** The R-Cloud embed for one AniList entry, episode, and audio track. */
internal fun zanixEmbedUrl(anilistId: Int, episode: Int, type: String): String =
    "${ZanixServer.PLAYER}/embed/hd-1/ani/$anilistId/$episode/$type"

/** The Z-Cloud page names the file it plays: `window.__ZX_FILE_ID = 4239;`. */
internal fun zanixCloudFileId(html: String): String? =
    FILE_ID.find(html)?.groupValues?.get(1)?.takeIf { it.isNotEmpty() }

/** The one-shot token `/getSources` wants in `X-Playback-Nonce`. */
internal fun zanixCloudNonce(payload: String): String {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return ""
    return root.optJSONObject("result")?.optString("nonce")?.trim().orEmpty()
}

internal fun zanixCloudLink(payload: String, userAgent: String): ZanixLink? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val result = root.optJSONObject("result") ?: return null
    val url = zanixAbsolute(result.optString("file").trim(), ZanixServer.CLOUD) ?: return null
    return ZanixLink(
        url = url,
        // cdn.zanix.cyou answers 403 without the embed Referer.
        headers = mapOf(
            "Referer" to "${ZanixServer.CLOUD}/",
            "User-Agent" to userAgent,
        ),
        subtitles = zanixCloudTracks(result.optJSONArray("tracks")),
        skip = site.anikitty.app.data.skip.skipTimesFromJson(result),
    )
}

/** The R-Cloud embed page names its one-shot source endpoint: `var sourcesUrl = '/stream/getSources?t=…'`. */
internal fun zanixSourcesPath(html: String): String? =
    SOURCES_URL.find(html)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

internal fun zanixBlocked(code: Int, body: String): Boolean {
    if (code == 403 || code == 503) return true
    val head = body.take(5_000).lowercase()
    return "just a moment" in head ||
        "cf-browser-verification" in head ||
        "challenge-platform" in head
}

internal fun zanixLink(payload: String, embedUrl: String, userAgent: String): ZanixLink? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    var file = ""
    val sources = root.optJSONArray("sources")
    if (sources != null) {
        for (i in 0 until sources.length()) {
            val candidate = sources.optJSONObject(i)?.optString("file")?.trim().orEmpty()
            if (candidate.isNotEmpty()) {
                file = candidate
                break
            }
        }
    }
    if (file.isEmpty()) file = root.optJSONObject("link")?.optString("file")?.trim().orEmpty()
    if (file.isEmpty()) file = root.optString("file").trim()
    val url = zanixAbsolute(file, ZanixServer.PLAYER) ?: return null
    return ZanixLink(
        url = url,
        headers = mapOf(
            "Referer" to embedUrl,
            "Origin" to ZanixServer.PLAYER,
            "User-Agent" to userAgent,
        ),
        // The R-Cloud track endpoint answers 404, so the app's own subtitle
        // library stays the caption source for this server.
        skip = site.anikitty.app.data.skip.skipTimesFromJson(root),
    )
}

internal fun zanixPlayable(link: ZanixLink, playlist: String, dub: Boolean): PlayableSource? {
    if (!playlist.trimStart().startsWith("#EXTM3U")) return null
    val mode = if (dub) "dub" else "sub"
    val fields = BuiltInSourceMeta.zanix(zanixBestVariant(playlist), mode)
    return PlayableSource(
        url = link.url,
        headers = link.headers,
        label = fields.quality ?: if (dub) "DUB" else "SUB",
        stripBytes = 0,
        subtitles = link.subtitles,
        quality = fields.quality,
        audio = fields.audio,
        hls = !link.url.contains(".m3u8", ignoreCase = true),
        skip = link.skip,
        audioLanguage = requestedAudioLanguage(mode),
    )
}

internal fun zanixBestVariant(playlist: String): String {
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

private fun zanixCloudTracks(rows: JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val tracks = ArrayList<SubtitleTrack>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val file = row.optString("file").trim()
        if (!file.startsWith("https://") && !file.startsWith("http://")) continue
        val kind = row.optString("kind").trim().lowercase()
        if (kind.isNotEmpty() && kind != "captions" && kind != "subtitles") continue
        val label = row.optString("label").trim().ifBlank { "English" }
        tracks += SubtitleTrack(
            url = file,
            label = label,
            language = label,
            mimeType = zanixSubtitleMime(row.optString("format"), file),
        )
    }
    return tracks.distinctBy { it.url }
}

private fun zanixSubtitleMime(format: String, file: String): String {
    val kind = format.trim().lowercase()
    val probe = file.lowercase()
    return when {
        kind == "ass" || kind == "ssa" -> "text/x-ssa"
        kind == "srt" -> "application/x-subrip"
        ".ass" in probe || ".ssa" in probe -> "text/x-ssa"
        ".srt" in probe -> "application/x-subrip"
        else -> "text/vtt"
    }
}

private fun zanixAbsolute(raw: String, base: String): String? {
    val path = raw.trim()
    return when {
        path.startsWith("https://") || path.startsWith("http://") -> path
        path.startsWith("//") -> "https:$path"
        path.startsWith("/") -> base + path
        else -> null
    }
}

private val FILE_ID = Regex("""__ZX_FILE_ID\s*=\s*(\d+)""")
private val SOURCES_URL = Regex("""sourcesUrl\s*=\s*['"]([^'"]+)['"]""")
