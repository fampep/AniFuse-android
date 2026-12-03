// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
import java.util.concurrent.ConcurrentHashMap

internal data class TenraiReview(
    val author: String,
    val score: Int?,
    val date: String?,
    val text: String,
    val spoiler: Boolean,
    val tags: List<String>,
    val url: String?,
)

/** First page of MAL reviews, normalized for the title page. */
internal object TenraiReviews {
    private const val BASE = "https://api.tenrai.org/v1"
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, List<TenraiReview>>>()

    suspend fun load(malId: Int): List<TenraiReview> {
        if (malId <= 0) return emptyList()
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$BASE/anime/$malId/reviews")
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
            val out = ArrayList<TenraiReview>(rows.length())
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val review = row.optString("review").trim()
                if (review.isEmpty()) continue
                val tags = ArrayList<String>()
                row.optJSONArray("tags")?.let { list ->
                    for (t in 0 until list.length()) {
                        val tag = list.optString(t).trim()
                        if (tag.isNotEmpty()) tags += tag
                    }
                }
                out += TenraiReview(
                    author = row.optJSONObject("user")
                        ?.optString("username")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: "MAL reviewer",
                    score = row.optInt("score", 0).takeIf { it > 0 },
                    date = row.optString("date").trim().takeIf { it.isNotEmpty() },
                    text = review,
                    spoiler = row.optBoolean("is_spoiler", false),
                    tags = tags,
                    url = row.optString("url").trim().takeIf { it.isNotEmpty() },
                )
            }
            cache[malId] = System.currentTimeMillis() to out
            out
        }
    }
}
