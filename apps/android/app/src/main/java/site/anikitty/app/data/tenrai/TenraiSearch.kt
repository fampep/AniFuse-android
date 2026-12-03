// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

/**
 * MAL title search used only as a fallback when AniList finds nothing, so an
 * alternate or regional MAL title still lands on the right show. Returns MAL
 * ids in MAL's relevance order; the caller resolves them to AniList media.
 * One request per query (cached 10 min on disk); no per-keystroke traffic
 * because the search page only asks after AniList came back empty.
 */
internal object TenraiSearchStore {
    suspend fun malIds(query: String, limit: Int = 12): List<Int> {
        val q = query.trim()
        if (q.length < 3) return emptyList()
        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(q, Charsets.UTF_8.name())
            val body = TenraiHttp.getString("$TENRAI_BASE/anime?q=$encoded&limit=$limit&sfw")
                ?: return@withContext emptyList()
            parseSearchIds(body)
        }
    }

    internal fun parseSearchIds(body: String): List<Int> {
        val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull()
            ?: return emptyList()
        val out = ArrayList<Int>(rows.length())
        for (i in 0 until rows.length()) {
            val id = rows.optJSONObject(i)?.optInt("mal_id", 0) ?: 0
            if (id > 0 && id !in out) out += id
        }
        return out
    }
}
