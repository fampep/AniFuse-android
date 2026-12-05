// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONArray
import org.json.JSONObject

data class AnnOptionDto(val id: Long, val text: String, val votes: Int)

data class AnnPollDto(
    val question: String,
    val options: List<AnnOptionDto>,
    val total: Int,
    /** Option id you picked, or null. */
    val myVote: Long?,
) {
    /** 0..1 share of the votes for [option]. */
    fun share(option: AnnOptionDto): Float = if (total <= 0) 0f else (option.votes.toFloat() / total).coerceIn(0f, 1f)
}

data class AnnouncementDto(
    val id: Long,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val author: String,
    val authorRole: String?,
    val createdAt: String,
    val likes: Int,
    val liked: Boolean,
    val unread: Boolean,
    val poll: AnnPollDto?,
)

data class AnnouncementsDto(val items: List<AnnouncementDto>, val unread: Int)

/** One line of your own XP log. */
data class XpHistoryDto(val kind: String, val xp: Int, val mediaId: Long?, val episode: Int?, val at: String)

internal fun parseAnnPoll(o: JSONObject?): AnnPollDto? {
    if (o == null) return null
    val q = o.optString("question").trim()
    if (q.isEmpty()) return null
    val arr = o.optJSONArray("options") ?: JSONArray()
    val opts = buildList {
        for (i in 0 until arr.length()) {
            val x = arr.optJSONObject(i) ?: continue
            val id = x.optLong("id")
            if (id <= 0) continue
            add(AnnOptionDto(id, x.optString("text"), x.optInt("votes").coerceAtLeast(0)))
        }
    }
    val total = o.optInt("total", opts.sumOf { it.votes }).coerceAtLeast(0)
    val mine = o.optLong("my_vote").takeIf { v -> v > 0 && opts.any { it.id == v } }
    return AnnPollDto(q, opts, total, mine)
}

internal fun parseAnnouncements(json: JSONObject): AnnouncementsDto {
    val arr = json.optJSONArray("announcements") ?: JSONArray()
    val items = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optLong("id")
            if (id <= 0) continue
            add(
                AnnouncementDto(
                    id = id,
                    title = o.optString("title"),
                    body = o.optString("body"),
                    pinned = o.optBoolean("pinned"),
                    author = o.optString("author").ifBlank { "AniFuse" },
                    authorRole = o.optStringOrNull("author_role")?.takeIf { LevelRules.staffFor(it) != null },
                    createdAt = o.optString("created_at"),
                    likes = o.optInt("likes").coerceAtLeast(0),
                    liked = o.optBoolean("liked"),
                    unread = o.optBoolean("unread"),
                    poll = parseAnnPoll(o.optJSONObject("poll")),
                ),
            )
        }
    }
    return AnnouncementsDto(items, json.optInt("unread").coerceAtLeast(0))
}

internal fun parseXpHistory(json: JSONObject): List<XpHistoryDto> {
    val arr = json.optJSONArray("events") ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val xp = o.optInt("xp")
            if (xp == 0) continue
            add(
                XpHistoryDto(
                    kind = o.optString("kind"),
                    xp = xp,
                    mediaId = o.optLong("media_id").takeIf { it > 0 },
                    episode = o.optInt("episode").takeIf { it > 0 },
                    at = o.optString("at"),
                ),
            )
        }
    }
}

/** Human line for an XP log entry. */
internal fun xpKindLabel(e: XpHistoryDto): String = when (e.kind) {
    "episode" -> e.episode?.let { "Episode $it" } ?: "Episode"
    "complete", "completed" -> "Finished a series"
    "rating", "rate" -> "Rated a title"
    "comment" -> "Posted a comment"
    "daily", "streak", "daily_bonus" -> "Daily bonus"
    "admin" -> "Staff adjustment"
    else -> e.kind.replace('_', ' ').replaceFirstChar { it.uppercase() }.ifBlank { "XP" }
}

/** Request body for a new team post; the poll is dropped when it has no question. */
internal fun announcementBody(title: String, body: String, pinned: Boolean, question: String, options: List<String>): JSONObject {
    val o = JSONObject().put("title", title.trim()).put("body", body.trim()).put("pinned", pinned)
    val opts = options.map { it.trim() }.filter { it.isNotEmpty() }
    if (question.isNotBlank() && opts.size >= 2) {
        o.put("poll", JSONObject().put("question", question.trim()).put("options", JSONArray(opts)))
    }
    return o
}

/** "2h", "3d", "Dec 4" style age for an RFC 3339 time; blank when unreadable. */
internal fun shortAge(iso: String, nowMs: Long = System.currentTimeMillis()): String {
    val at = runCatching { java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrNull() ?: return ""
    val s = ((nowMs - at) / 1000).coerceAtLeast(0)
    return when {
        s < 60 -> "now"
        s < 3600 -> "${s / 60}m"
        s < 86_400 -> "${s / 3600}h"
        s < 7 * 86_400 -> "${s / 86_400}d"
        else -> java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().let {
            "${it.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)} ${it.dayOfMonth}"
        }
    }
}
