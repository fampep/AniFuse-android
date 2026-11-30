// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Durable offline queue for comments / likes / reports until vault flush. */
internal class AccountOfflineQueue(context: Context) {
    private val prefs = context.getSharedPreferences("anikitty_account_queue", Context.MODE_PRIVATE)

    sealed class Item {
        data class Comment(
            val anilistId: Long,
            val body: String,
            val episode: Int?,
            val spoiler: Boolean,
        ) : Item()

        data class Like(val commentId: Long) : Item()

        data class Report(val commentId: Long, val reason: String) : Item()
    }

    fun snapshot(): List<Item> {
        val raw = prefs.getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                when (o.optString("type")) {
                    "comment" -> add(
                        Item.Comment(
                            anilistId = o.optLong("anilistId"),
                            body = o.optString("body"),
                            episode = if (o.isNull("episode")) null else o.optInt("episode"),
                            spoiler = o.optBoolean("spoiler"),
                        ),
                    )
                    "like" -> add(Item.Like(o.optLong("commentId")))
                    "report" -> add(
                        Item.Report(
                            commentId = o.optLong("commentId"),
                            reason = o.optString("reason").ifBlank { "spam" },
                        ),
                    )
                }
            }
        }
    }

    fun enqueueComment(anilistId: Long, body: String, episode: Int?, spoiler: Boolean) {
        replaceAll(snapshot() + Item.Comment(anilistId, body, episode, spoiler))
    }

    fun enqueueLike(commentId: Long) {
        replaceAll(snapshot() + Item.Like(commentId))
    }

    fun enqueueReport(commentId: Long, reason: String) {
        replaceAll(snapshot() + Item.Report(commentId, reason))
    }

    fun replaceAll(items: List<Item>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                when (item) {
                    is Item.Comment -> JSONObject()
                        .put("type", "comment")
                        .put("anilistId", item.anilistId)
                        .put("body", item.body)
                        .put("spoiler", item.spoiler)
                        .also { o ->
                            if (item.episode != null) o.put("episode", item.episode)
                            else o.put("episode", JSONObject.NULL)
                        }
                    is Item.Like -> JSONObject()
                        .put("type", "like")
                        .put("commentId", item.commentId)
                    is Item.Report -> JSONObject()
                        .put("type", "report")
                        .put("commentId", item.commentId)
                        .put("reason", item.reason)
                },
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private companion object {
        const val KEY = "queue"
    }
}
