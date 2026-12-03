// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal data class TenraiSeasonItem(
    val malId: Int,
    val title: String,
    val imageUrl: String?,
    val score: Double?,
    val episodes: Int?,
    val airing: Boolean,
)

internal data class TenraiSeason(
    val label: String,
    val items: List<TenraiSeasonItem>,
)

/** MAL's current season, for the Discover shelf. AniList ids come from [mediaByMalIds]. */
internal object TenraiSeasonStore {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<String, Pair<Long, TenraiSeason>>()

    suspend fun current(): TenraiSeason? {
        val today = LocalDate.now()
        val month = today.monthValue
        val season = when (month) {
            in 1..3 -> "winter"
            in 4..6 -> "spring"
            in 7..9 -> "summer"
            else -> "fall"
        }
        return load(today.year, season)
    }

    suspend fun load(year: Int, season: String, page: Int = 1): TenraiSeason? {
        val seasonKey = season.lowercase(Locale.US)
        val key = "$year-$seasonKey:$page"
        cache[key]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(key)
        }
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$BASE/seasons/$year/$seasonKey?limit=24&page=$page&sfw")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val body = runCatching {
                PlaybackHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext null
            val rows = runCatching {
                JSONObject(body).optJSONArray("data")
            }.getOrNull() ?: return@withContext null
            val items = ArrayList<TenraiSeasonItem>(rows.length())
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val malId = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                val english = row.optString("title_english").trim()
                val title = english.takeIf { it.isNotEmpty() && !it.equals("null", true) }
                    ?: row.optString("title").trim()
                if (title.isEmpty()) continue
                items += TenraiSeasonItem(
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
                    airing = row.optBoolean("airing", false),
                )
            }
            if (items.isEmpty()) return@withContext null
            val label = season.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
            } + " $year"
            val seasonValue = TenraiSeason(label = label, items = items)
            cache[key] = System.currentTimeMillis() to seasonValue
            seasonValue
        }
    }
}
