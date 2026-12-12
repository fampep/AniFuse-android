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
 * The site keys its catalog by MyAnimeList id. The watch page is a JavaScript
 * app: it talks to an encrypted API and then puts the chosen server in a
 * `#video-player` iframe. The iframe page is a small AniPlayer page whose own
 * markup names the HLS master. None of those steps need this phone to solve the
 * site's API crypto: the hidden WebView lets the page do it, then the phone
 * follows the two public player pages with OkHttp.
 *
 * The HLS host ([as.z0r0.top] and its `c1` media host) accepts the player page
 * as the referer, which is the only header the playlist needs.
 */
class AnisnatchServer(
    private val cache: ResolveCache? = null,
    private val pages: AnisnatchPage = AnisnatchPage.Noop,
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
        description = "On-device anisnatch.to resolve. The site's own player page plays the episode.",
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

        val watchUrl = anisnatchWatchUrl(mal, episode)
        val frame = pages.playerFrame(watchUrl, dub)
            ?: error(if (dub) DUB else MISSING)
        val videoPage = read(frame, watchUrl) ?: error(BLOCKED)
        val player = anisnatchIframeSrc(videoPage, "player") ?: error(MISSING)
        val playerUrl = anisnatchAbsolute(player, frame) ?: error(MISSING)
        val playerPage = read(playerUrl, frame) ?: error(BLOCKED)
        val file = anisnatchPlaylist(playerPage) ?: error(MISSING)
        val origin = anisnatchPlayerOrigin(playerUrl) ?: ORIGIN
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

    private fun read(url: String, referer: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Referer", referer)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.code !in 200..299 -> null
                    anisnatchBlocked(text) -> null
                    text.isBlank() -> null
                    else -> text
                }
            }
        }.getOrNull()
    }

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

/** The watch page hands the chosen server to this iframe. */
fun interface AnisnatchPage {
    suspend fun playerFrame(watchUrl: String, dub: Boolean): String?

    object Noop : AnisnatchPage {
        override suspend fun playerFrame(watchUrl: String, dub: Boolean): String? = null
    }
}

internal fun anisnatchWatchUrl(malId: Int, episode: Int): String =
    "https://anisnatch.to/watch/$malId?ep=$episode"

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
