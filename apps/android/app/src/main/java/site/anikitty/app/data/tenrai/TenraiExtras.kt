// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Opening/ending themes that AniList keeps only as free text, if at all. */
internal data class TenraiThemes(
    val openings: List<String>,
    val endings: List<String>,
) {
    val isEmpty: Boolean get() = openings.isEmpty() && endings.isEmpty()
}

internal data class TenraiScoreBucket(
    val score: Int,
    val votes: Int,
    val percentage: Double,
)

/** MAL's community counters and vote histogram for a title. */
internal data class TenraiStats(
    val watching: Int,
    val completed: Int,
    val onHold: Int,
    val dropped: Int,
    val planToWatch: Int,
    val total: Int,
    val buckets: List<TenraiScoreBucket>,
)

internal data class TenraiRecommendation(
    val malId: Int,
    val title: String,
    val imageUrl: String?,
    val votes: Int?,
)

internal data class TenraiStaffEntry(
    val personMalId: Int,
    val name: String,
    val imageUrl: String?,
    val positions: String,
)

internal data class TenraiVideo(
    val title: String,
    val youtubeId: String?,
    val url: String?,
    /** "PV" for promos and trailers, "MV" for music videos. */
    val kind: String = "PV",
)

internal data class TenraiLink(
    val name: String,
    val url: String,
)

internal data class TenraiExtras(
    val themes: TenraiThemes?,
    val stats: TenraiStats?,
    val recommendations: List<TenraiRecommendation>,
    val staff: List<TenraiStaffEntry> = emptyList(),
    val videos: List<TenraiVideo> = emptyList(),
    val links: List<TenraiLink> = emptyList(),
    val pictures: List<String> = emptyList(),
)

/**
 * Extra MAL rows for the title page: themes, community statistics and the
 * "users recommend" lane. One cached bundle per title, fetched in parallel.
 */
internal object TenraiExtrasStore {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, TenraiExtras>>()

    suspend fun load(malId: Int): TenraiExtras? {
        if (malId <= 0) return null
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            coroutineScope {
                val themesTask = async {
                    runCatching { fetchThemes(malId) }.getOrNull()
                }
                val statsTask = async {
                    runCatching { fetchStats(malId) }.getOrNull()
                }
                val recsTask = async {
                    runCatching { fetchRecommendations(malId) }.getOrDefault(emptyList())
                }
                val staffTask = async {
                    runCatching { fetchStaff(malId) }.getOrDefault(emptyList())
                }
                val videosTask = async {
                    runCatching { fetchVideos(malId) }.getOrDefault(emptyList())
                }
                val linksTask = async {
                    runCatching { fetchLinks(malId) }.getOrDefault(emptyList())
                }
                val picturesTask = async {
                    runCatching { fetchPictures(malId) }.getOrDefault(emptyList())
                }
                val extras = TenraiExtras(
                    themes = themesTask.await(),
                    stats = statsTask.await(),
                    recommendations = recsTask.await(),
                    staff = staffTask.await(),
                    videos = videosTask.await(),
                    links = linksTask.await(),
                    pictures = picturesTask.await(),
                )
                if (extras.themes != null || extras.stats != null || extras.staff.isNotEmpty()) {
                    cache[malId] = System.currentTimeMillis() to extras
                }
                extras
            }
        }
    }

    private fun fetchThemes(malId: Int): TenraiThemes? {
        val data = get("$BASE/anime/$malId/themes")?.optJSONObject("data") ?: return null
        return TenraiThemes(
            openings = readStrings(data.optJSONArray("openings")),
            endings = readStrings(data.optJSONArray("endings")),
        ).takeIf { !it.isEmpty }
    }

    private fun fetchStats(malId: Int): TenraiStats? {
        val data = get("$BASE/anime/$malId/statistics")?.optJSONObject("data") ?: return null
        val buckets = ArrayList<TenraiScoreBucket>()
        data.optJSONArray("scores")?.let { scores ->
            for (i in 0 until scores.length()) {
                val row = scores.optJSONObject(i) ?: continue
                val score = row.optInt("score", 0)
                if (score <= 0) continue
                buckets += TenraiScoreBucket(
                    score = score,
                    votes = row.optInt("votes", 0),
                    percentage = row.optDouble("percentage", 0.0),
                )
            }
        }
        val stats = TenraiStats(
            watching = data.optInt("watching", 0),
            completed = data.optInt("completed", 0),
            onHold = data.optInt("on_hold", 0),
            dropped = data.optInt("dropped", 0),
            planToWatch = data.optInt("plan_to_watch", 0),
            total = data.optInt("total", 0),
            buckets = buckets,
        )
        return stats.takeIf { it.total > 0 || it.buckets.isNotEmpty() }
    }

    private fun fetchRecommendations(malId: Int): List<TenraiRecommendation> {
        val body = get("$BASE/anime/$malId/recommendations") ?: return emptyList()
        val rows = body.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<TenraiRecommendation>(rows.length())
        for (i in 0 until rows.length()) {
            if (out.size >= 12) break
            val row = rows.optJSONObject(i) ?: continue
            val entry = row.optJSONObject("entry") ?: continue
            val entryMalId = entry.optInt("mal_id", 0)
            if (entryMalId <= 0 || entryMalId == malId) continue
            val title = entry.optString("title").trim()
            if (title.isEmpty()) continue
            out += TenraiRecommendation(
                malId = entryMalId,
                title = title,
                imageUrl = entry.optJSONObject("images")
                    ?.optJSONObject("jpg")
                    ?.optString("large_image_url")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() },
                votes = row.optInt("votes", 0).takeIf { it > 0 },
            )
        }
        return out
    }

    private fun fetchStaff(malId: Int): List<TenraiStaffEntry> {
        val body = get("$BASE/anime/$malId/staff") ?: return emptyList()
        val rows = body.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<TenraiStaffEntry>(rows.length())
        for (i in 0 until rows.length()) {
            if (out.size >= MAX_STAFF) break
            val row = rows.optJSONObject(i) ?: continue
            val person = row.optJSONObject("person") ?: continue
            val personId = person.optInt("mal_id", 0)
            val name = person.optString("name").trim()
            if (personId <= 0 || name.isEmpty()) continue
            val positions = ArrayList<String>()
            row.optJSONArray("positions")?.let { array ->
                for (j in 0 until array.length()) {
                    val position = array.optString(j).trim()
                    if (position.isNotEmpty()) positions += position
                }
            }
            if (positions.isEmpty()) continue
            out += TenraiStaffEntry(
                personMalId = personId,
                name = name,
                imageUrl = person.optJSONObject("images")
                    ?.optJSONObject("jpg")
                    ?.optString("image_url")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() },
                positions = positions.joinToString(", "),
            )
        }
        return out
    }

    private fun fetchVideos(malId: Int): List<TenraiVideo> {
        val data = get("$BASE/anime/$malId/videos")?.optJSONObject("data") ?: return emptyList()
        return parseTenraiVideos(data)
    }

    private fun fetchLinks(malId: Int): List<TenraiLink> {
        val body = get("$BASE/anime/$malId/external") ?: return emptyList()
        val rows = body.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<TenraiLink>(rows.length())
        for (i in 0 until rows.length()) {
            if (out.size >= 6) break
            val row = rows.optJSONObject(i) ?: continue
            val name = row.optString("name").trim()
            val url = row.optString("url").trim()
            if (name.isEmpty() || url.isEmpty()) continue
            out += TenraiLink(name = name, url = url)
        }
        return out
    }

    private fun fetchPictures(malId: Int): List<String> {
        val body = get("$BASE/anime/$malId/pictures") ?: return emptyList()
        val rows = body.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<String>(rows.length())
        for (i in 0 until rows.length()) {
            if (out.size >= 10) break
            val row = rows.optJSONObject(i) ?: continue
            val url = row.optJSONObject("jpg")
                ?.optString("large_image_url")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: row.optJSONObject("jpg")
                    ?.optString("image_url")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                ?: continue
            out += url
        }
        return out
    }

    private const val MAX_STAFF = 160

    private fun readStrings(array: org.json.JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i).trim()
            if (value.isNotEmpty()) out += value
        }
        return out
    }

    private fun get(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        return runCatching {
            TenraiHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()?.let(::JSONObject)
            }
        }.getOrNull()
    }
}

/** Promos first (max 6), then music videos (max 4). Pure, unit-tested. */
internal fun parseTenraiVideos(data: JSONObject): List<TenraiVideo> {
    val out = ArrayList<TenraiVideo>()
    fun read(key: String, kind: String, limit: Int) {
        val rows = data.optJSONArray(key) ?: return
        var taken = 0
        for (i in 0 until rows.length()) {
            if (taken >= limit) break
            val row = rows.optJSONObject(i) ?: continue
            // Promos carry "trailer", music videos carry "video"; both are YouTube.
            val clip = row.optJSONObject("trailer") ?: row.optJSONObject("video") ?: continue
            val embed = clip.optString("embed_url").trim()
            val fromEmbed = Regex("/embed/([A-Za-z0-9_-]{6,})")
                .find(embed)
                ?.groupValues
                ?.getOrNull(1)
            val youtubeId = clip.optString("youtube_id").trim()
                .takeIf { it.isNotEmpty() && !it.equals("null", true) }
                ?: fromEmbed
            val url = clip.optString("url").trim()
                .takeIf { it.isNotEmpty() && !it.equals("null", true) }
                ?: youtubeId?.let { "https://www.youtube.com/watch?v=$it" }
            if (youtubeId == null && url == null) continue
            val meta = row.optJSONObject("meta")
            val musicTitle = listOfNotNull(
                meta?.optString("title")?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) },
                meta?.optString("author")?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) },
            ).joinToString(" · ")
            out += TenraiVideo(
                title = row.optString("title").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }
                    ?: musicTitle.ifEmpty { if (kind == "MV") "Music video" else "Promo video" },
                youtubeId = youtubeId,
                url = url,
                kind = kind,
            )
            taken++
        }
    }
    read("promo", "PV", 6)
    read("music_videos", "MV", 4)
    return out
}

/** One role group on the title page: "Director" -> people. */
internal data class TenraiStaffGroup(
    val role: String,
    val people: List<TenraiStaffEntry>,
)

/**
 * The creative leads, in the order fans read them: director first, then
 * composition, design, music, creator. Producers and the long animator
 * credits stay in the full list. Pure, unit-tested.
 */
internal fun tenraiKeyStaff(staff: List<TenraiStaffEntry>, perRole: Int = 2): List<TenraiStaffGroup> {
    val order = listOf(
        "Director" to setOf("director", "chief director", "series director"),
        "Series composition" to setOf("series composition"),
        "Script" to setOf("script", "screenplay"),
        "Character design" to setOf("character design", "original character design"),
        "Music" to setOf("music"),
        "Original creator" to setOf("original creator"),
        "Sound director" to setOf("sound director"),
        "Art director" to setOf("art director"),
    )
    val out = ArrayList<TenraiStaffGroup>()
    for ((label, keys) in order) {
        val people = staff.filter { entry ->
            entry.positions.split(',').any { it.trim().lowercase() in keys }
        }.distinctBy { it.personMalId }.take(perRole)
        if (people.isNotEmpty()) out += TenraiStaffGroup(label, people)
    }
    return out
}
