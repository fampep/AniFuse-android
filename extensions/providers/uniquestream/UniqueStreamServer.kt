// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * On-device [anime.uniquestream.net](https://anime.uniquestream.net/) resolve.
 *
 * Search is `GET /search?query=`. A series (`/series/{id}`) owns one or more
 * seasons; `/season/{id}/episodes` lists them. The player is
 * `/episode/{content_id}/media/hls/{locale}`, which returns the original
 * Japanese master plus every dubbed `versions.hls` entry. Playlists are plain
 * HLS on the mediacache CDN, signed with `?sign=…&expires=…`. Playback stays
 * on this phone.
 */
class UniqueStreamServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "UniqueStream",
        description = "On-device anime.uniquestream.net resolve. The signed episode playlist plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=anime.uniquestream.net&sz=128",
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
        val show = findShow(anilistId, titleHint)
        val contentId = episodeContent(show, episode) ?: error(MISSING)
        val media = media(contentId) ?: error(BLOCKED)
        val picked = uniquePickMedia(media, dub) ?: error(if (dub) DUB else MISSING)
        listOf(
            PlayableSource(
                url = picked.playlist,
                headers = playbackHeaders(),
                label = if (dub) "UniqueStream · DUB" else "UniqueStream · SUB",
                subtitles = picked.subtitles,
                audio = if (dub) "DUB" else "SUB",
                audioLanguage = if (dub) "en" else "ja",
            ),
        )
    }

    private fun findShow(anilistId: Int, titleHint: String?): UniqueShow {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { it.isNotBlank() }?.let { cached ->
            val parts = cached.split('|', limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                return UniqueShow(seriesId = parts[0], seasonId = parts[1])
            }
            if (parts.last().isNotBlank()) return UniqueShow(seriesId = "", seasonId = parts.last())
        }
        val hint = uniqueCleanHint(titleHint)
        if (hint.isEmpty()) error("UniqueStream needs a title to find this show.")
        for (query in uniqueSearchQueries(titleHint)) {
            val hits = search(query)
            val hit = hits.firstOrNull { uniqueTitleEquals(it.title, hint) } ?: continue
            val detail = seriesDetail(hit.seriesId) ?: continue
            val seasonId = detail.seasons.firstOrNull()?.seasonId ?: continue
            cache?.putShow(ID, anilistId, "${hit.seriesId}|$seasonId", "$SITE/watch/${hit.seriesId}/")
            return UniqueShow(seriesId = hit.seriesId, seasonId = seasonId)
        }
        error(MISSING)
    }

    private fun episodeContent(show: UniqueShow, episode: Int): String? {
        if (show.seasonId.isBlank()) return null
        if (show.seriesId.isBlank()) {
            return uniqueEpisodeContent(seasonEpisodes(show.seasonId), episode)
        }
        val seasons = seriesDetail(show.seriesId)?.seasons.orEmpty()
        if (seasons.isEmpty()) return uniqueEpisodeContent(seasonEpisodes(show.seasonId), episode)
        var before = 0
        for (season in seasons) {
            val count = season.episodeCount
            if (episode in (before + 1)..(before + count)) {
                return uniqueEpisodeContent(seasonEpisodes(season.seasonId), episode - before)
            }
            before += count
        }
        return null
    }

    private fun search(query: String): List<UniqueHit> {
        val body = get("$API/search?query=${enc(query)}") ?: return emptyList()
        return uniqueSearchHits(body)
    }

    private fun seriesDetail(seriesId: String): UniqueDetail? {
        val body = get("$API/series/${enc(seriesId)}") ?: return null
        return uniqueSeriesDetail(body)
    }

    private fun seasonEpisodes(seasonId: String): List<UniqueEpisode> {
        val body = get("$API/season/${enc(seasonId)}/episodes?page=1&limit=500") ?: return emptyList()
        return uniqueEpisodes(body)
    }

    private fun media(contentId: String): UniqueMedia? {
        val body = get("$API/episode/${enc(contentId)}/media/hls/en") ?: return null
        return uniqueMediaJson(body)
    }

    private fun get(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .header("Referer", "$SITE/")
            .header("Origin", SITE)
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

    private fun enc(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    companion object {
        const val ID = "uniquestream"
        const val SITE = "https://anime.uniquestream.net"
        const val API = "$SITE/api/v1"
        const val MISSING = "UniqueStream does not have this episode."
        const val BLOCKED = "UniqueStream could not be reached."
        const val DUB = "UniqueStream has no English dub for this episode."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun playbackHeaders(): Map<String, String> = linkedMapOf(
            "Referer" to "$SITE/",
            "Origin" to SITE,
            "User-Agent" to USER_AGENT,
            "Accept" to "*/*",
        )

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal data class UniqueShow(val seriesId: String, val seasonId: String)
internal data class UniqueHit(val seriesId: String, val title: String)
internal data class UniqueSeason(val seasonId: String, val episodeCount: Int)
internal data class UniqueDetail(val seasons: List<UniqueSeason>)
internal data class UniqueEpisode(val contentId: String, val number: Int)
internal data class UniqueMedia(
    val original: UniqueTrack?,
    val versions: List<UniqueTrack>,
)
internal data class UniqueTrack(val locale: String, val playlist: String, val subtitles: List<SubtitleTrack>)

/** Drop `|| mal:id` and everything after it, then trim. */
internal fun uniqueCleanHint(titleHint: String?): String =
    titleHint.orEmpty().substringBefore("||").trim()

internal fun uniqueSearchQueries(titleHint: String?): List<String> {
    val raw = uniqueCleanHint(titleHint)
    if (raw.isEmpty()) return emptyList()
    val out = LinkedHashSet<String>()
    out += raw
    raw.split(Regex("""\s*[|/·:]\s*"""))
        .map { it.trim() }
        .filter { it.length >= 3 }
        .forEach { out += it }
    return out.toList().take(4)
}

internal fun uniqueNormalize(raw: String?): String =
    raw.orEmpty().lowercase().filter { it.isLetterOrDigit() }

/**
 * The hint carries alternatives: `Title || Alt title || mal:21`. Comparing the
 * whole string against a series title never matches, so each segment is tried
 * on its own and the `mal:` marker is skipped.
 */
internal fun uniqueHintTitles(hint: String?): List<String> =
    hint.orEmpty().split("||")
        .map { uniqueNormalize(it) }
        .filter { it.isNotEmpty() && !it.matches(Regex("""mal\d+""")) }

internal fun uniqueTitleEquals(seriesTitle: String?, hint: String?): Boolean {
    val a = uniqueNormalize(seriesTitle)
    if (a.isEmpty()) return false
    return uniqueHintTitles(hint).any { it == a }
}

internal fun uniqueSearchHits(json: String): List<UniqueHit> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("series") ?: return emptyList()
    val out = ArrayList<UniqueHit>(rows.length())
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val id = row.optString("content_id").trim()
        val title = row.optString("title").trim()
        if (id.isEmpty()) continue
        out += UniqueHit(seriesId = id, title = title)
    }
    return out
}

internal fun uniqueSeriesDetail(json: String): UniqueDetail? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val rows = root.optJSONArray("seasons") ?: return null
    val seasons = ArrayList<UniqueSeason>(rows.length())
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val id = row.optString("content_id").trim()
        if (id.isEmpty()) continue
        seasons += UniqueSeason(seasonId = id, episodeCount = row.optInt("episode_count", 0))
    }
    return UniqueDetail(seasons)
}

internal fun uniqueEpisodes(json: String): List<UniqueEpisode> {
    val root = runCatching { org.json.JSONArray(json) }.getOrNull() ?: return emptyList()
    val out = ArrayList<UniqueEpisode>(root.length())
    for (index in 0 until root.length()) {
        val row = root.optJSONObject(index) ?: continue
        val id = row.optString("content_id").trim()
        if (id.isEmpty()) continue
        out += UniqueEpisode(contentId = id, number = row.optInt("episode_number", 0))
    }
    return out
}

internal fun uniqueEpisodeContent(episodes: List<UniqueEpisode>, number: Int): String? =
    episodes.firstOrNull { it.number == number }?.contentId

internal fun uniqueMediaJson(json: String): UniqueMedia? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val hls = root.optJSONObject("hls")
    val original = hls?.let { uniqueTrack(it) }
    val versions = ArrayList<UniqueTrack>()
    val vhls = root.optJSONObject("versions")?.optJSONArray("hls") ?: org.json.JSONArray()
    for (index in 0 until vhls.length()) {
        val row = vhls.optJSONObject(index) ?: continue
        uniqueTrack(row)?.let { versions += it }
    }
    return UniqueMedia(original = original, versions = versions)
}

private fun uniqueTrack(node: JSONObject): UniqueTrack? {
    val playlist = node.optString("playlist").trim()
    if (!playlist.startsWith("http")) return null
    return UniqueTrack(
        locale = node.optString("locale").trim(),
        playlist = playlist,
        subtitles = uniqueSubtitles(node.optJSONArray("subtitles")),
    )
}

internal fun uniqueSubtitles(rows: org.json.JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val out = ArrayList<SubtitleTrack>(rows.length())
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val url = row.optString("url").trim()
        if (!url.startsWith("http")) continue
        val lang = row.optString("language").trim().ifBlank { "und" }
        out += SubtitleTrack(
            url = url,
            label = uniqueCaptionLabel(lang),
            language = lang.substringBefore('-').lowercase(),
            mimeType = row.optString("mimeType").ifBlank { "text/vtt" },
        )
    }
    return out.sortedBy { if (it.language == "en") 0 else 1 }
}

/** Sub → the original Japanese track; Dub → the first English version. */
internal fun uniquePickMedia(media: UniqueMedia?, dub: Boolean): UniqueTrack? {
    if (media == null) return null
    if (!dub) return media.original
    return media.versions.firstOrNull { it.locale.lowercase().startsWith("en") }
}

private fun uniqueCaptionLabel(lang: String): String = when (lang.substringBefore('-').lowercase()) {
    "en" -> "English"
    "ja", "jp" -> "Japanese"
    "es" -> "Spanish"
    "fr" -> "French"
    "de" -> "German"
    "pt" -> "Portuguese"
    "it" -> "Italian"
    "ko" -> "Korean"
    "zh" -> "Chinese"
    "ar" -> "Arabic"
    "th" -> "Thai"
    "vi" -> "Vietnamese"
    "tr" -> "Turkish"
    "pl" -> "Polish"
    "ro" -> "Romanian"
    "id" -> "Indonesian"
    "ms" -> "Malay"
    else -> lang
}
