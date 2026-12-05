// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Card metadata for a whole shelf in one public request:
 * `GET /anime?ids=1,2,3&limit=25` (no server key). Results are matched back by
 * MAL id, so a mirror that ignores `ids` can never put the wrong score on a card.
 */
internal object TenraiBatch {
    const val MAX_IDS = 25
    private const val BASE = TENRAI_BASE
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, TenraiAnime>>()

    fun cached(malId: Int): TenraiAnime? {
        val (at, value) = cache[malId] ?: return null
        if (System.currentTimeMillis() - at <= TTL_MS) return value
        cache.remove(malId)
        return null
    }

    /** One request for up to [MAX_IDS] ids. Ids already in memory are skipped. */
    suspend fun load(malIds: List<Int>): Map<Int, TenraiAnime> {
        val wanted = malIds.filter { it > 0 }.distinct()
        val out = HashMap<Int, TenraiAnime>()
        val missing = ArrayList<Int>()
        for (id in wanted) {
            val hit = cached(id)
            if (hit != null) out[id] = hit else missing += id
        }
        if (missing.isEmpty()) return out
        val ids = missing.sorted().take(MAX_IDS)
        val found = withContext(Dispatchers.IO) {
            val body = TenraiHttp.getString("$BASE/anime?ids=${ids.joinToString(",")}&limit=$MAX_IDS&sfw")
                ?: return@withContext emptyMap()
            parseTenraiBatch(body, ids.toSet())
        }
        val now = System.currentTimeMillis()
        found.forEach { (id, anime) -> cache[id] = now to anime }
        return out + found
    }
}

/** Parses an `/anime?ids=` page, keeping only the ids that were asked for. Pure, unit-tested. */
internal fun parseTenraiBatch(body: String, asked: Set<Int>): Map<Int, TenraiAnime> {
    val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyMap()
    val out = HashMap<Int, TenraiAnime>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0)
        if (id !in asked) continue
        out[id] = runCatching { parseTenraiAnime(row, id) }.getOrNull() ?: continue
    }
    return out
}
