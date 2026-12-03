// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
import java.util.concurrent.ConcurrentHashMap

/** The MAL fields AniList does not keep: rank, members, source, broadcast, background. */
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
)

internal object TenraiAnimeStore {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, TenraiAnime>>()

    suspend fun load(malId: Int): TenraiAnime? {
        if (malId <= 0) return null
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$BASE/anime/$malId/full")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val body = runCatching {
                PlaybackHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext null
            val data = runCatching {
                JSONObject(body).optJSONObject("data")
            }.getOrNull() ?: return@withContext null
            val parsed = TenraiAnime(
                malId = data.optInt("mal_id", malId),
                score = data.optDouble("score", Double.NaN)
                    .takeIf { !it.isNaN() && it > 0.0 },
                scoredBy = data.optInt("scored_by", 0).takeIf { it > 0 },
                rank = data.optInt("rank", 0).takeIf { it > 0 },
                popularity = data.optInt("popularity", 0).takeIf { it > 0 },
                members = data.optInt("members", 0).takeIf { it > 0 },
                favorites = data.optInt("favorites", 0).takeIf { it > 0 },
                episodes = data.optInt("episodes", 0).takeIf { it > 0 },
                source = data.optString("source").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                rating = data.optString("rating").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                broadcast = data.optJSONObject("broadcast")
                    ?.optString("string")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
                    ?: data.optString("broadcast").trim()
                        .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                background = data.optString("background").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                season = data.optString("season").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                year = data.optInt("year", 0).takeIf { it > 0 },
                moreInfo = data.optString("moreinfo").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
            )
            cache[malId] = System.currentTimeMillis() to parsed
            parsed
        }
    }
}
