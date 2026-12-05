// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * On-device [MeguAnime](https://meguanime.com/) resolve.
 *
 * `/anime/19` is the AniList id. The only file used is their own library at
 * `lib.meguanime.com`. MegaPlay, VidHawk, ani.pm, and the other site scrapers
 * on that page are never opened.
 */
class MeguanimeServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "MeguAnime",
        description = "On-device meguanime.com resolve. Their own library plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=meguanime.com&sz=128",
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
        val playlist = meguanimePlaylistUrl(anilistId, episode, dub)
        val body = get(playlist) ?: error(if (dub) DUB else MISSING)
        if (!meguanimeLooksLikeHls(body)) error(if (dub) DUB else MISSING)
        cache?.putShow(ID, anilistId, anilistId.toString(), "$SITE/anime/$anilistId")
        val captions = captions(anilistId, episode, dub)
        val mode = if (dub) "dub" else "sub"
        val fields = BuiltInSourceMeta.meguanime(meguanimeBestVariant(body), mode)
        namedByServer(
            listOf(
                PlayableSource(
                    url = playlist,
                    headers = playbackHeaders(),
                    label = fields.quality ?: if (dub) "DUB" else "SUB",
                    hls = true,
                    quality = fields.quality,
                    audio = fields.audio ?: if (dub) "DUB" else "SUB",
                    audioLanguage = requestedAudioLanguage(mode),
                    subtitles = captions,
                ),
            ),
            server.name,
        )
    }

    private fun captions(anilistId: Int, episode: Int, dub: Boolean): List<SubtitleTrack> {
        val url = meguanimeCaptionUrl(anilistId, episode, dub)
        val body = runCatching { get(url) }.getOrNull() ?: return emptyList()
        if (!body.trimStart().startsWith("WEBVTT")) return emptyList()
        return listOf(
            SubtitleTrack(
                url = url,
                label = "English",
                language = "en",
                mimeType = "text/vtt",
            ),
        )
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
            if (it.code == 404) return null
            if (it.code !in 200..299) error(BLOCKED)
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    companion object {
        const val ID = "meguanime"
        const val SITE = "https://meguanime.com"
        const val LIB = "https://lib.meguanime.com"
        const val MISSING = "MeguAnime does not have this episode."
        const val BLOCKED = "MeguAnime could not be reached."
        const val DUB = "MeguAnime does not have this episode in English."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun playbackHeaders(): Map<String, String> = mapOf(
            "Referer" to "$SITE/",
            "Origin" to SITE,
            "User-Agent" to USER_AGENT,
        )

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(16, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal fun meguanimePlaylistUrl(anilistId: Int, episode: Int, dub: Boolean): String {
    val lane = if (dub) "dub" else "sub"
    return "${MeguanimeServer.LIB}/lib/$anilistId/$lane/$episode/index.m3u8"
}

internal fun meguanimeCaptionUrl(anilistId: Int, episode: Int, dub: Boolean): String {
    val lane = if (dub) "dub" else "sub"
    return "${MeguanimeServer.LIB}/lib/$anilistId/$lane/$episode/eng.vtt?v=3"
}

internal fun meguanimeLooksLikeHls(body: String): Boolean {
    val head = body.trimStart()
    return head.startsWith("#EXTM3U")
}

internal fun meguanimeBestVariant(playlist: String): String {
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
