// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * On-device [MeguAnime](https://meguanime.com/) resolve.
 *
 * `/anime/19` is the AniList id. A full library file on `lib.meguanime.com`
 * is used as-is. A stub file, such as the 90-second Chainsaw Man dub, is
 * replaced by MeguAnime's own `/api/stream` file on `cdn.meguanime.com`.
 * MegaPlay, VidHawk, and ani.pm are never opened directly.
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
        val mode = if (dub) "dub" else "sub"
        val libraryUrl = meguanimePlaylistUrl(anilistId, episode, dub)
        val library = get(libraryUrl)
        val libraryFull = library != null &&
            meguanimeLooksLikeHls(library) &&
            !meguanimeIsStub(library)
        val source = if (libraryFull) {
            libraryPlayable(libraryUrl, library!!, anilistId, episode, dub, mode)
        } else {
            streamPlayable(anilistId, episode, dub, mode)
                ?: if (library != null && meguanimeLooksLikeHls(library)) {
                    libraryPlayable(libraryUrl, library, anilistId, episode, dub, mode)
                } else {
                    null
                }
        } ?: error(if (dub) DUB else MISSING)
        cache?.putShow(ID, anilistId, anilistId.toString(), "$SITE/anime/$anilistId")
        namedByServer(listOf(source), server.name)
    }

    private fun libraryPlayable(
        url: String,
        playlist: String,
        anilistId: Int,
        episode: Int,
        dub: Boolean,
        mode: String,
    ): PlayableSource {
        val fields = BuiltInSourceMeta.meguanime(meguanimeBestVariant(playlist), mode)
        return PlayableSource(
            url = url,
            headers = playbackHeaders(),
            label = fields.quality ?: if (dub) "DUB" else "SUB",
            hls = true,
            quality = fields.quality,
            audio = fields.audio ?: if (dub) "DUB" else "SUB",
            audioLanguage = requestedAudioLanguage(mode),
            subtitles = captions(anilistId, episode, dub),
        )
    }

    /** Their proxy file. Only a `*.meguanime.com` URL is kept. */
    private fun streamPlayable(
        anilistId: Int,
        episode: Int,
        dub: Boolean,
        mode: String,
    ): PlayableSource? {
        val lane = if (dub) "dub" else "sub"
        val body = get("$SITE/api/stream?ani=$anilistId&ep=$episode&lang=$lane", json = true)
            ?: return null
        val opened = meguanimeStream(body) ?: return null
        val playlist = get(opened.url) ?: return null
        if (!meguanimeLooksLikeHls(playlist)) return null
        val fields = BuiltInSourceMeta.meguanime(meguanimeBestVariant(playlist), mode)
        return PlayableSource(
            url = opened.url,
            headers = playbackHeaders(),
            label = fields.quality ?: if (dub) "DUB" else "SUB",
            hls = true,
            quality = fields.quality,
            audio = fields.audio ?: if (dub) "DUB" else "SUB",
            audioLanguage = requestedAudioLanguage(mode),
            subtitles = opened.captions,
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

    private fun get(url: String, json: Boolean = false): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", if (json) "application/json" else "*/*")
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

/** A finished playlist under 3 minutes is a preview, not the episode. */
internal fun meguanimeDurationSeconds(playlist: String): Double {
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

internal fun meguanimeIsStub(playlist: String): Boolean {
    val seconds = meguanimeDurationSeconds(playlist)
    return seconds > 0.0 && seconds < 180.0
}

internal fun meguanimeOwnHost(url: String): Boolean {
    val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
    return host == "meguanime.com" || host.endsWith(".meguanime.com")
}

internal data class MeguanimeStream(
    val url: String,
    val captions: List<SubtitleTrack>,
)

/** Keeps only MeguAnime-hosted files. A bare third-party URL is dropped. */
internal fun meguanimeStream(payload: String): MeguanimeStream? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val url = root.optString("source").trim()
    if (!url.startsWith("https://") || !meguanimeOwnHost(url)) return null
    val tracks = root.optJSONArray("tracks")
    val captions = ArrayList<SubtitleTrack>()
    if (tracks != null) {
        for (i in 0 until tracks.length()) {
            val row = tracks.optJSONObject(i) ?: continue
            if (!row.optString("kind").equals("captions", ignoreCase = true) &&
                row.optString("kind").isNotBlank()
            ) {
                continue
            }
            val file = row.optString("file").trim()
            if (!file.startsWith("https://") || !meguanimeOwnHost(file)) continue
            val label = row.optString("label").ifBlank { "English" }
            captions += SubtitleTrack(
                url = file,
                label = label,
                language = meguanimeLanguage(label),
                mimeType = "text/vtt",
            )
        }
    }
    return MeguanimeStream(
        url = url,
        captions = captions.sortedByDescending { it.language == "en" },
    )
}

internal fun meguanimeLanguage(label: String): String = when (label.trim().lowercase()) {
    "english" -> "en"
    "japanese" -> "ja"
    "spanish" -> "es"
    "arabic" -> "ar"
    "french" -> "fr"
    "german" -> "de"
    "portuguese" -> "pt"
    else -> "und"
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
