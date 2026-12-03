// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
import java.util.concurrent.ConcurrentHashMap

internal data class TenraiTopItem(
    val malId: Int,
    val title: String,
    val imageUrl: String?,
    val score: Double?,
    val episodes: Int?,
    val year: Int?,
    val season: String?,
)

/** MAL top charts (airing / upcoming / all-time) for the shelf rails. */
internal object TenraiTopStore {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 30 * 60 * 1000L
    private val cache = ConcurrentHashMap<String, Pair<Long, List<TenraiTopItem>>>()

    suspend fun airing(limit: Int = 12): List<TenraiTopItem> = chart("airing", limit)

    suspend fun upcoming(limit: Int = 12): List<TenraiTopItem> = chart("upcoming", limit)

    suspend fun byPopularity(limit: Int = 12): List<TenraiTopItem> = chart("bypopularity", limit)

    suspend fun chart(filter: String, limit: Int = 25, page: Int = 1): List<TenraiTopItem> =
        load("filter=$filter&page=$page", "chart:$filter:$limit:$page", limit)

    suspend fun topMovies(limit: Int = 25, page: Int = 1): List<TenraiTopItem> =
        load("type=movie&page=$page", "movies:$limit:$page", limit)

    private suspend fun load(query: String, key: String, limit: Int): List<TenraiTopItem> {
        if (limit <= 0) return emptyList()
        cache[key]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(key)
        }
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$BASE/top/anime?$query&limit=$limit&sfw")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val body = runCatching {
                PlaybackHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext emptyList()
            val rows = runCatching {
                JSONObject(body).optJSONArray("data")
            }.getOrNull() ?: return@withContext emptyList()
            val out = ArrayList<TenraiTopItem>(rows.length())
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val malId = row.optInt("mal_id", 0)
                if (malId <= 0) continue
                val title = row.optString("title").trim()
                if (title.isEmpty()) continue
                out += TenraiTopItem(
                    malId = malId,
                    title = title,
                    imageUrl = row.optJSONObject("images")
                        ?.optJSONObject("jpg")
                        ?.optString("large_image_url")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() },
                    score = row.optDouble("score", Double.NaN)
                        .takeIf { !it.isNaN() && it > 0.0 },
                    episodes = row.optInt("episodes", 0).takeIf { it > 0 },
                    year = row.optInt("year", 0).takeIf { it > 0 },
                    season = row.optString("season").trim()
                        .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                )
            }
            cache[key] = System.currentTimeMillis() to out
            out
        }
    }
}
