// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.json.JSONObject

internal data class MalUser(val name: String, val picture: String?)

internal data class MalListPage(val entries: List<MalListEntry>, val next: String?)

/** `GET /users/@me`. Pure, unit-tested. */
internal fun parseMalUser(body: String): MalUser? = runCatching {
    val o = JSONObject(body)
    val name = o.optString("name").takeIf { it.isNotBlank() } ?: return null
    MalUser(name, o.optString("picture").takeIf { it.isNotBlank() && it != "null" })
}.getOrNull()

/** `GET /users/@me/animelist?fields=list_status`. Pure, unit-tested. */
internal fun parseMalListPage(body: String): MalListPage {
    val o = runCatching { JSONObject(body) }.getOrNull() ?: return MalListPage(emptyList(), null)
    val rows = o.optJSONArray("data")
    val out = ArrayList<MalListEntry>()
    if (rows != null) {
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val node = row.optJSONObject("node") ?: continue
            val id = node.optInt("id", 0).takeIf { it > 0 } ?: continue
            val ls = row.optJSONObject("list_status") ?: node.optJSONObject("my_list_status")
            out += MalListEntry(
                malId = id,
                title = node.optString("title"),
                status = ls?.optString("status")?.takeIf { it.isNotBlank() },
                watched = ls?.optInt("num_episodes_watched", 0) ?: 0,
                score = ls?.optInt("score", 0) ?: 0,
                updatedAtMs = parseMalTime(ls?.optString("updated_at")),
            )
        }
    }
    val next = o.optJSONObject("paging")?.optString("next")?.takeIf { it.startsWith("https://api.myanimelist.net/") }
    return MalListPage(out, next)
}

/** Seconds to wait after a 429: Retry-After when sent (capped), else 2 s, 4 s. */
internal fun malBackoffMs(attempt: Int, retryAfter: String?): Long {
    val header = retryAfter?.trim()?.toLongOrNull()?.takeIf { it > 0 }
    return (header?.times(1000L) ?: (2_000L shl attempt.coerceIn(0, 4))).coerceAtMost(30_000L)
}
