// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** One day of MAL's public counters for a title (`/statistics/history`). */
internal data class TenraiTrendPoint(
    val date: String,
    val score: Double?,
    val rank: Int?,
    val members: Int?,
)

/** The last ~30 days, oldest first. Deltas compare the newest day with the oldest. */
internal data class TenraiTrend(val points: List<TenraiTrendPoint>) {
    private val first get() = points.firstOrNull()
    private val last get() = points.lastOrNull()
    val score: Double? get() = last?.score
    val rank: Int? get() = last?.rank
    val members: Int? get() = last?.members

    /** +0.03 means the score went up. */
    val scoreDelta: Double?
        get() {
            val from = points.firstOrNull { it.score != null }?.score ?: return null
            val to = points.lastOrNull { it.score != null }?.score ?: return null
            return to - from
        }

    /** Positive = climbed that many places (rank 47 -> 41 is +6). */
    val rankDelta: Int?
        get() {
            val from = points.firstOrNull { it.rank != null }?.rank ?: return null
            val to = points.lastOrNull { it.rank != null }?.rank ?: return null
            return from - to
        }

    val membersDelta: Int?
        get() {
            val from = points.firstOrNull { it.members != null }?.members ?: return null
            val to = points.lastOrNull { it.members != null }?.members ?: return null
            return to - from
        }

    /** Enough days to draw a line and say something. */
    val usable: Boolean get() = points.count { it.members != null || it.score != null } >= 2 && first != last
}

/** A public MAL interest stack ("list") the title appears in. */
internal data class TenraiStack(
    val title: String,
    val author: String?,
    val entries: Int?,
    val url: String,
)

/** A MAL news item about the title. */
internal data class TenraiNews(
    val title: String,
    val date: String?,
    val excerpt: String?,
    val url: String,
    val imageUrl: String?,
    val comments: Int?,
)

/** Parses `/statistics/history` rows into oldest-first points. Pure, unit-tested. */
internal fun parseTenraiTrend(rows: JSONArray): TenraiTrend {
    val points = ArrayList<TenraiTrendPoint>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val date = row.optString("date").trim().takeIf { it.length >= 10 } ?: continue
        points += TenraiTrendPoint(
            date = date.take(10),
            score = row.optDouble("score", Double.NaN).takeIf { !it.isNaN() && it > 0.0 },
            rank = row.optInt("rank", 0).takeIf { it > 0 },
            members = row.optInt("members", 0).takeIf { it > 0 },
        )
    }
    return TenraiTrend(points.distinctBy { it.date }.sortedBy { it.date })
}

/** Parses `/anime/{id}/stacks`. MAL links only. Pure, unit-tested. */
internal fun parseTenraiStacks(rows: JSONArray, limit: Int = 6): List<TenraiStack> {
    val out = ArrayList<TenraiStack>()
    for (i in 0 until rows.length()) {
        if (out.size >= limit) break
        val row = rows.optJSONObject(i) ?: continue
        if (row.optBoolean("is_spoiler", false)) continue
        val title = row.cleanText("title") ?: continue
        val url = row.cleanText("url")?.takeIf { it.startsWith("https://myanimelist.net/") } ?: continue
        out += TenraiStack(
            title = title,
            author = row.cleanText("author_username"),
            entries = row.optInt("entry_count", 0).takeIf { it > 0 },
            url = url,
        )
    }
    return out
}

/** Parses `/anime/{id}/news`, newest first. MAL links only. Pure, unit-tested. */
internal fun parseTenraiNews(rows: JSONArray, limit: Int = 5): List<TenraiNews> {
    val out = ArrayList<TenraiNews>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val title = row.cleanText("title") ?: continue
        val url = row.cleanText("url")?.takeIf { it.startsWith("https://myanimelist.net/") } ?: continue
        out += TenraiNews(
            title = title,
            date = row.cleanText("date")?.take(10),
            excerpt = row.cleanText("excerpt"),
            url = url,
            imageUrl = malHostedImage(row.optJSONObject("images")?.optJSONObject("jpg")?.optString("image_url")),
            comments = row.optInt("comments", 0).takeIf { it > 0 },
        )
    }
    return out.sortedByDescending { it.date.orEmpty() }.take(limit)
}

private fun JSONObject.cleanText(key: String): String? =
    optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }

/**
 * Community extras for the title page: 30-day trend (Details tab), stacks and
 * news (More tab). Each loads lazily when its tab opens, is cached in memory
 * and on disk (TTL per endpoint in [tenraiTtlSeconds]) and fails as "no data".
 */
internal object TenraiCommunityStore {
    private const val BASE = TENRAI_BASE
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val trends = ConcurrentHashMap<Int, Pair<Long, TenraiTrend>>()
    private val stacks = ConcurrentHashMap<Int, Pair<Long, List<TenraiStack>>>()
    private val news = ConcurrentHashMap<Int, Pair<Long, List<TenraiNews>>>()

    suspend fun trend(malId: Int, today: LocalDate = LocalDate.now()): TenraiTrend? {
        if (malId <= 0) return null
        fresh(trends, malId)?.let { return it }
        return withContext(Dispatchers.IO) {
            val from = today.minusDays(30)
            val body = TenraiHttp.getString("$BASE/anime/$malId/statistics/history?start_date=$from&sort=asc&limit=31")
                ?: return@withContext null
            val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return@withContext null
            parseTenraiTrend(rows).takeIf { it.usable }?.also { trends[malId] = System.currentTimeMillis() to it }
        }
    }

    suspend fun stacks(malId: Int): List<TenraiStack> {
        if (malId <= 0) return emptyList()
        fresh(stacks, malId)?.let { return it }
        return withContext(Dispatchers.IO) {
            val body = TenraiHttp.getString("$BASE/anime/$malId/stacks") ?: return@withContext emptyList()
            val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return@withContext emptyList()
            parseTenraiStacks(rows).also { stacks[malId] = System.currentTimeMillis() to it }
        }
    }

    suspend fun news(malId: Int): List<TenraiNews> {
        if (malId <= 0) return emptyList()
        fresh(news, malId)?.let { return it }
        return withContext(Dispatchers.IO) {
            val body = TenraiHttp.getString("$BASE/anime/$malId/news") ?: return@withContext emptyList()
            val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return@withContext emptyList()
            parseTenraiNews(rows).also { news[malId] = System.currentTimeMillis() to it }
        }
    }

    private fun <T> fresh(map: ConcurrentHashMap<Int, Pair<Long, T>>, malId: Int): T? {
        val (at, value) = map[malId] ?: return null
        if (System.currentTimeMillis() - at <= TTL_MS) return value
        map.remove(malId)
        return null
    }
}
