// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** The MAL fields AniList does not keep: rank, members, source, broadcast, background, alt titles, themes. */
internal data class TenraiAnime(
    val malId: Int,
    val score: Double?,
    val scoredBy: Int?,
    val rank: Int?,
    val popularity: Int?,
    val members: Int?,
    val favorites: Int?,
    val episodes: Int?,
    val source: String?,
    val rating: String?,
    val broadcast: String?,
    val background: String?,
    val season: String?,
    val year: Int?,
    val moreInfo: String?,
    val titleEnglish: String? = null,
    val titleJapanese: String? = null,
    /** MAL synonyms plus any non-default alternate title, deduplicated. */
    val titleSynonyms: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val themes: List<String> = emptyList(),
    val demographics: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val producers: List<String> = emptyList(),
    val licensors: List<String> = emptyList(),
    /** MAL airing status ("Currently Airing", "Finished Airing"…). */
    val status: String? = null,
    /** MAL aired range as MAL prints it ("Apr 3, 2024 to Jun 26, 2024"). */
    val aired: String? = null,
    /** Minutes per episode parsed from MAL's "24 min per ep" / "1 hr 50 min". */
    val durationMinutes: Int? = null,
    /** Anime-only relations (sequels, prequels, side stories…); manga adaptations are dropped. */
    val relations: List<MalRelation> = emptyList(),
    /** MAL large cover, used only when AniList has none. */
    val coverUrl: String? = null,
    /** MAL's default (romaji) title. */
    val titleRomaji: String? = null,
    /** Weekly slot as parts, so the UI can show it in the viewer's time zone. */
    val broadcastSlot: MalBroadcast? = null,
    /** Manga, novels and other non-anime relations (the source material). Info only. */
    val sourceWorks: List<MalRelation> = emptyList(),
    /** Official streaming services MAL lists. Names only: never opened, never a source. */
    val officialServices: List<String> = emptyList(),
)

/** One related anime on MAL. Opened through the existing MAL-id resolver, not an AniList id. */
@androidx.compose.runtime.Immutable
data class MalRelation(
    val malId: Int,
    val title: String,
    val relation: String,
    val imageUrl: String? = null,
    /** "anime", "manga"… Non-anime entries open as an info card, never a watch page. */
    val kind: String = "anime",
    /** MAL media type ("TV", "Manga", "Light Novel"…) when Tenrai sends it. */
    val mediaType: String? = null,
    /** MAL page for link-out (source works only). */
    val url: String? = null,
)

internal object TenraiAnimeStore {
    private const val BASE = TENRAI_BASE
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, TenraiAnime>>()
    private val locks = ConcurrentHashMap<Int, Mutex>()

    /** Memory, then the disk HTTP cache. Never touches the network, so it is safe per card. */
    suspend fun cached(malId: Int): TenraiAnime? {
        if (malId <= 0) return null
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
        }
        return withContext(Dispatchers.IO) {
            val body = TenraiHttp.peek("$BASE/anime/$malId/full")
                ?: TenraiHttp.peek("$TENRAI_FALLBACK_BASE/anime/$malId/full")
                ?: return@withContext null
            val data = runCatching { JSONObject(body).optJSONObject("data") }.getOrNull()
                ?: return@withContext null
            parseTenraiAnime(data, malId).also { cache[malId] = System.currentTimeMillis() to it }
        }
    }

    /** One request per title even when the page and a shelf ask at the same moment. */
    suspend fun load(malId: Int): TenraiAnime? {
        if (malId <= 0) return null
        return locks.getOrPut(malId) { Mutex() }.withLock { loadLocked(malId) }
    }

    private suspend fun loadLocked(malId: Int): TenraiAnime? {
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val body = TenraiHttp.getString("$BASE/anime/$malId/full")
                ?: return@withContext null
            val data = runCatching {
                JSONObject(body).optJSONObject("data")
            }.getOrNull() ?: return@withContext null
            val parsed = parseTenraiAnime(data, malId)
            cache[malId] = System.currentTimeMillis() to parsed
            parsed
        }
    }
}

private fun JSONObject.clean(key: String): String? =
    optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }

private fun JSONObject.names(key: String): List<String> {
    val rows = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<String>(rows.length())
    for (i in 0 until rows.length()) {
        val name = rows.optJSONObject(i)?.clean("name") ?: continue
        if (name !in out) out += name
    }
    return out
}

/** "24 min per ep" -> 24, "1 hr 50 min" -> 110, "45 sec" -> 1. Null when MAL has nothing. */
internal fun malDurationMinutes(text: String?): Int? {
    if (text.isNullOrBlank()) return null
    val hours = Regex("(\\d+)\\s*hr").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val mins = Regex("(\\d+)\\s*min").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val total = hours * 60 + mins
    if (total > 0) return total
    return if (Regex("\\d+\\s*sec").containsMatchIn(text)) 1 else null
}

/** Parses the `data` object of `/anime/{id}/full` (Jikan v4 shape). Pure, unit-tested. */
internal fun parseTenraiAnime(data: JSONObject, malId: Int): TenraiAnime {
    val synonyms = LinkedHashSet<String>()
    data.optJSONArray("title_synonyms")?.let { rows ->
        for (i in 0 until rows.length()) rows.optString(i).trim().takeIf { it.isNotEmpty() }?.let(synonyms::add)
    }
    var english = data.clean("title_english")
    var romaji = data.clean("title")
    var japanese = data.clean("title_japanese")
    data.optJSONArray("titles")?.let { rows ->
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val title = row.clean("title") ?: continue
            when (row.optString("type")) {
                "English" -> if (english == null) english = title
                "Japanese" -> if (japanese == null) japanese = title
                "Default" -> if (romaji == null) romaji = title
                else -> synonyms += title
            }
        }
    }
    val relations = ArrayList<MalRelation>()
    val works = ArrayList<MalRelation>()
    data.optJSONArray("relations")?.let { groups ->
        for (i in 0 until groups.length()) {
            val group = groups.optJSONObject(i) ?: continue
            val label = group.clean("relation") ?: continue
            val entries = group.optJSONArray("entry") ?: continue
            for (j in 0 until entries.length()) {
                val entry = entries.optJSONObject(j) ?: continue
                val kind = entry.optString("type").trim().lowercase()
                val id = entry.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                val name = entry.clean("name") ?: continue
                val image = entry.optJSONObject("images")?.optJSONObject("jpg")
                    ?.let { it.clean("large_image_url") ?: it.clean("image_url") }
                if (kind != "anime") {
                    if (kind.isEmpty() || works.any { it.malId == id && it.kind == kind }) continue
                    works += MalRelation(
                        malId = id,
                        title = name,
                        relation = label,
                        imageUrl = image,
                        kind = kind,
                        mediaType = entry.clean("media_type"),
                        url = entry.clean("url")?.takeIf { it.startsWith("https://myanimelist.net/") },
                    )
                    continue
                }
                if (relations.any { it.malId == id }) continue
                relations += MalRelation(
                    malId = id,
                    title = name,
                    relation = label,
                    imageUrl = image,
                    mediaType = entry.clean("media_type"),
                )
            }
        }
    }
    val genres = data.names("genres") + data.names("explicit_genres")
    val broadcast = data.optJSONObject("broadcast")
    return TenraiAnime(
        malId = data.optInt("mal_id", malId),
        score = data.optDouble("score", Double.NaN).takeIf { !it.isNaN() && it > 0.0 },
        scoredBy = data.optInt("scored_by", 0).takeIf { it > 0 },
        rank = data.optInt("rank", 0).takeIf { it > 0 },
        popularity = data.optInt("popularity", 0).takeIf { it > 0 },
        members = data.optInt("members", 0).takeIf { it > 0 },
        favorites = data.optInt("favorites", 0).takeIf { it > 0 },
        episodes = data.optInt("episodes", 0).takeIf { it > 0 },
        source = data.clean("source"),
        rating = data.clean("rating"),
        broadcast = broadcast?.clean("string") ?: data.clean("broadcast"),
        background = data.clean("background"),
        season = data.clean("season"),
        year = data.optInt("year", 0).takeIf { it > 0 },
        moreInfo = data.clean("moreinfo"),
        titleEnglish = english,
        titleJapanese = japanese,
        titleSynonyms = synonyms.toList(),
        genres = genres,
        themes = data.names("themes"),
        demographics = data.names("demographics"),
        studios = data.names("studios"),
        producers = data.names("producers"),
        licensors = data.names("licensors"),
        status = data.clean("status"),
        aired = data.optJSONObject("aired")?.clean("string"),
        durationMinutes = malDurationMinutes(data.clean("duration")),
        relations = relations,
        coverUrl = data.optJSONObject("images")?.optJSONObject("jpg")
            ?.let { it.clean("large_image_url") ?: it.clean("image_url") },
        titleRomaji = romaji,
        broadcastSlot = broadcast?.let { parseMalBroadcast(it.clean("day"), it.clean("time"), it.clean("timezone")) },
        sourceWorks = works,
        officialServices = data.names("streaming").take(8),
    )
}
