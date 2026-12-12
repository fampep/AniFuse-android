// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import site.anikitty.app.data.skip.malIdFromTitleHint
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * On-device [AniSnatch](https://anisnatch.to/) resolve.
 *
 * The site keys episodes by MyAnimeList id. The public embed page
 * ` /embed/server-1/mal/{mal}/{episode}/{sub|dub}` is plain HTML and names a
 * `/video/embed-1/` player. That player page names the `as.z0r0.top` file
 * page, whose markup names the `c1.z0r0.top` HLS master. The phone follows
 * those three pages with OkHttp. No WebView, and no site API crypto.
 *
 * The playlist is requested with the player origin as `Referer`. That is the
 * only header the media host asks for.
 */
class AnisnatchServer(
    private val cache: ResolveCache? = null,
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
        name = "AniSnatch",
        description = "On-device anisnatch.to resolve. The public embed page plays the episode.",
        iconUrl = "https://www.google.com/s2/favicons?domain=anisnatch.to&sz=128",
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
        val mal = cachedMal(anilistId)
            ?: malIdFromTitleHint(titleHint).takeIf { it > 0 }
            ?: fetchMalId(anilistId)
        if (mal <= 0) error("AniSnatch needs a MAL id to find this show.")
        cache?.putShow(ID, anilistId, mal.toString(), "$ORIGIN/watch/$mal")

        val embedUrl = anisnatchEmbedUrl(mal, episode, dub)
        val embed = open(embedUrl, "$ORIGIN/") ?: error(BLOCKED)
        if (embed.code == 404) error(if (dub) DUB else MISSING)
        if (embed.code !in 200..299 || anisnatchBlocked(embed.text)) error(BLOCKED)
        val frame = anisnatchIframeSrc(embed.text, "player")
            ?: error(if (dub) DUB else MISSING)
        val frameUrl = anisnatchAbsolute(frame, embedUrl) ?: error(MISSING)

        val video = openReady(frameUrl, embedUrl)
        val playerSrc = anisnatchIframeSrc(video, "player")
        val playerUrl = playerSrc?.let { anisnatchAbsolute(it, frameUrl) }
        val playerPage = if (playerUrl != null && playerUrl != frameUrl) {
            openReady(playerUrl, frameUrl)
        } else {
            video
        }
        val file = anisnatchPlaylist(playerPage) ?: error(MISSING)
        val origin = anisnatchPlayerOrigin(playerUrl ?: frameUrl) ?: ORIGIN
        listOf(
            anisnatchPlayable(
                url = file,
                dub = dub,
                referer = "$origin/",
                origin = origin,
                userAgent = USER_AGENT,
            ),
        )
    }

    /** One quiet retry when the player page is the site's "wait a second" gate. */
    private fun openReady(url: String, referer: String): String {
        val first = open(url, referer) ?: error(BLOCKED)
        val page = if (first.code in 200..299 && !anisnatchBlocked(first.text)) {
            first
        } else {
            open(url, referer) ?: error(BLOCKED)
        }
        if (page.code == 404) error(MISSING)
        if (page.code !in 200..299 || anisnatchBlocked(page.text)) error(BLOCKED)
        if (page.text.isBlank()) error(MISSING)
        return page.text
    }

    private fun cachedMal(anilistId: Int): Int? =
        cache?.getShow(ID, anilistId)?.siteId?.toIntOrNull()?.takeIf { it > 0 }

    private fun fetchMalId(anilistId: Int): Int {
        val body = JSONObject()
            .put("query", "query(\$id:Int){Media(id:\$id,type:ANIME){idMal}}")
            .put("variables", JSONObject().put("id", anilistId))
            .toString()
        val request = Request.Builder()
            .url("https://graphql.anilist.co")
            .header("Accept", "application/json")
            .post(body.toRequestBody(JSON))
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use 0
                val json = JSONObject(response.body?.string().orEmpty())
                json.optJSONObject("data")
                    ?.optJSONObject("Media")
                    ?.optInt("idMal", 0)
                    ?: 0
            }
        }.getOrDefault(0)
    }

    private fun open(url: String, referer: String): Page? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Referer", referer)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                Page(response.code, response.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private data class Page(val code: Int, val text: String)

    private companion object {
        const val ID = "anisnatch"
        const val ORIGIN = "https://anisnatch.to"
        const val MISSING = "AniSnatch does not have this episode."
        const val DUB = "AniSnatch does not have this dub."
        const val BLOCKED = "AniSnatch could not be reached."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"

        val JSON = "application/json".toMediaType()
    }
}

internal fun anisnatchEmbedUrl(malId: Int, episode: Int, dub: Boolean): String {
    val mode = if (dub) "dub" else "sub"
    return "https://anisnatch.to/embed/server-1/mal/$malId/$episode/$mode"
}

internal fun anisnatchAbsolute(raw: String, base: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    if (text.startsWith("https://")) return text
    if (text.startsWith("//")) return "https:$text"
    return runCatching { URI(base).resolve(text).toString() }.getOrNull()
}

internal fun anisnatchIframeSrc(html: String, id: String): String? {
    for (tag in IFRAME.findAll(html)) {
        val text = tag.value
        if (!hasId(text, id)) continue
        val src = SRC_ATTR.find(text)?.groupValues?.get(1)?.trim()
        if (!src.isNullOrEmpty()) return src
    }
    return null
}

internal fun anisnatchPlaylist(html: String): String? {
    val text = html.replace("\\/", "/")
    return M3U8.find(text)?.value?.trim()?.takeIf { it.startsWith("https://") }
}

internal fun anisnatchPlayerOrigin(url: String): String? =
    runCatching {
        val uri = URI(url)
        val scheme = uri.scheme?.takeIf { it == "https" || it == "http" } ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        "$scheme://$host"
    }.getOrNull()

internal fun anisnatchBlocked(html: String): Boolean {
    val head = html.take(5_000).lowercase()
    return "just a moment" in head ||
        "wait a second" in head ||
        "cf-browser-verification" in head ||
        "challenge-platform" in head ||
        "attention required" in head
}

internal fun anisnatchPlayable(
    url: String,
    dub: Boolean,
    referer: String,
    origin: String,
    userAgent: String,
): PlayableSource {
    val mode = if (dub) "dub" else "sub"
    return PlayableSource(
        url = url,
        headers = mapOf(
            "Referer" to referer,
            "Origin" to origin,
            "User-Agent" to userAgent,
        ),
        label = if (dub) "DUB" else "SUB",
        quality = null,
        audio = if (dub) "DUB" else "SUB",
        hls = true,
        audioLanguage = requestedAudioLanguage(mode),
    )
}

private fun hasId(tag: String, id: String): Boolean =
    Regex("""\bid\s*=\s*["']${Regex.escape(id)}["']""", RegexOption.IGNORE_CASE)
        .containsMatchIn(tag)

private val IFRAME = Regex("""<iframe\b[^>]*>""", RegexOption.IGNORE_CASE)

private val SRC_ATTR =
    Regex("""\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

private val M3U8 =
    Regex("""https://[^"'\s<>]+\.m3u8[^"'\s<>]*""", RegexOption.IGNORE_CASE)
