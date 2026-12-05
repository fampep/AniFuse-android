// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Tenrai is a free, Jikan-compatible MyAnimeList catalogue API. Its episode
 * list carries the titles, air dates, filler/recap flags and the saga/arc
 * footer MAL uses for long shows. The app already has AniList artwork; this
 * fills in the episode metadata that AniList does not expose.
 */
internal data class TenraiEpisode(
    val number: Int,
    val title: String,
    val synopsis: String?,
    val filler: Boolean,
    val recap: Boolean,
    val aired: String?,
    val durationSeconds: Int?,
    val imageUrl: String?,
    val score: Double?,
    /** MAL's romaji episode title, shown under the English one. */
    val titleRomaji: String? = null,
)

internal data class TenraiArc(
    val name: String,
    val from: Int,
    val to: Int,
)

internal data class TenraiEpisodeSet(
    val episodes: List<TenraiEpisode>,
    val arcs: List<TenraiArc>,
) {
    val byNumber: Map<Int, TenraiEpisode> = episodes.associateBy { it.number }
}

internal object TenraiEpisodes {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private const val MAX_PAGES = 20
    private val cache = ConcurrentHashMap<Int, Pair<Long, TenraiEpisodeSet>>()
    private val arcLine = Regex(
        """(?i)(?:([^\n:]{2,80}?)\s+saga:\s*)?([^\n:]{2,80}?)\s+arc:\s*\(\s*(\d+)\s*/\s*(\d+)\s*\)""",
    )

    suspend fun load(malId: Int, finished: Boolean = false): TenraiEpisodeSet? {
        if (malId <= 0) return null
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val episodes = ArrayList<TenraiEpisode>()
            var page = 1
            var lastPage = 1
            while (page <= lastPage && page <= MAX_PAGES) {
                val body = fetchPage(malId, page, finished) ?: break
                val root = runCatching { JSONObject(body) }.getOrNull() ?: break
                val data = root.optJSONArray("data") ?: break
                for (i in 0 until data.length()) {
                    val row = data.optJSONObject(i) ?: continue
                    val number = row.optInt("mal_id", 0).takeIf { it > 0 }
                        ?: ((page - 1) * 100 + i + 1)
                    episodes += TenraiEpisode(
                        number = number,
                        title = row.optString("title").trim(),
                        synopsis = row.optString("synopsis").trim()
                            .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                        filler = row.optBoolean("filler", false),
                        recap = row.optBoolean("recap", false),
                        aired = row.optString("aired").trim()
                            .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                        durationSeconds = row.optInt("duration", 0).takeIf { it > 0 },
                        // Only MAL-hosted art: episode thumbs that sit on a streaming CDN are never used.
                        imageUrl = malHostedImage(
                            row.optJSONObject("images")
                                ?.optJSONObject("jpg")
                                ?.optString("image_url"),
                        ),
                        score = row.optDouble("score", Double.NaN)
                            .takeIf { !it.isNaN() && it > 0.0 },
                        titleRomaji = row.optString("title_romanji").trim()
                            .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                    )
                }
                val pagination = root.optJSONObject("pagination")
                lastPage = pagination?.optInt("last_visible_page", page) ?: page
                if (pagination?.optBoolean("has_next_page", false) != true) break
                page++
                delay(280)
            }
            if (episodes.isEmpty()) return@withContext null
            val sorted = episodes.sortedBy { it.number }
            val set = TenraiEpisodeSet(
                episodes = sorted,
                arcs = buildArcs(sorted),
            )
            cache[malId] = System.currentTimeMillis() to set
            set
        }
    }

    private fun fetchPage(malId: Int, page: Int, finished: Boolean): String? {
        val request = Request.Builder()
            .url("$BASE/anime/$malId/episodes?page=$page")
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            // A finished show's episode list does not change: keep it a month. Airing: one hour.
            .header(TENRAI_TTL_HINT, (if (finished) TENRAI_TTL_MONTH else TENRAI_TTL_HOUR).toString())
            .build()
        return runCatching {
            TenraiHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        }.getOrNull()
    }

    /** Last saga/arc footer in a MAL synopsis, e.g. "East Blue saga: Romance Dawn arc: (1/4)". */
    internal fun arcLabel(synopsis: String?): String? {
        if (synopsis.isNullOrBlank()) return null
        var saga: String? = null
        var arc: String? = null
        for (hit in arcLine.findAll(synopsis)) {
            val namedSaga = hit.groupValues[1].trim()
            if (namedSaga.isNotEmpty()) saga = namedSaga
            arc = hit.groupValues[2].trim()
        }
        val currentArc = arc?.takeIf { it.isNotEmpty() } ?: return null
        val currentSaga = saga?.takeIf { it.isNotEmpty() }
        return if (currentSaga == null || currentSaga.equals(currentArc, ignoreCase = true)) {
            currentArc
        } else {
            "$currentSaga · $currentArc"
        }
    }

    internal fun buildArcs(episodes: List<TenraiEpisode>): List<TenraiArc> {
        val out = ArrayList<TenraiArc>()
        var current: String? = null
        var start = 0
        var last = 0
        for (episode in episodes) {
            last = episode.number
            val label = arcLabel(episode.synopsis)
            if (label != null && label != current) {
                if (current != null) {
                    out += TenraiArc(current, start, episode.number - 1)
                }
                current = label
                start = episode.number
            }
        }
        current?.let { name ->
            if (last >= start) out += TenraiArc(name, start, last)
        }
        return out
    }
}

/** MAL-hosted image only. Episode thumbs on a streaming CDN are dropped (TMDB or the poster fill in). */
internal fun malHostedImage(url: String?): String? {
    val clean = url?.trim()?.takeIf { it.startsWith("https://") } ?: return null
    val host = clean.removePrefix("https://").substringBefore('/').substringBefore(':').lowercase()
    return clean.takeIf { host == "myanimelist.net" || host.endsWith(".myanimelist.net") }
}

private val STREAMING_CDN_HOSTS = listOf("crunchyroll", "hidive", "funimation", "nflxso", "netflix", "aniplus", "bilibili")

/** True for episode art served from a streaming service's CDN. Those thumbs are never shown. */
internal fun isStreamingCdnImage(url: String?): Boolean {
    val clean = url?.trim()?.lowercase() ?: return false
    val host = clean.substringAfter("://").substringBefore('/').substringBefore(':')
    return STREAMING_CDN_HOSTS.any { host.contains(it) }
}
