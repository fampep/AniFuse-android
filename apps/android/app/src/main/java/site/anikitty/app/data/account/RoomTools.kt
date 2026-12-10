// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import java.time.OffsetDateTime

/**
 * Pure helpers for live rooms: presence with level / role / shared playback,
 * message grouping, quoted replies, slow mode refusals and the members list.
 * No Android types so they run in unit tests.
 */

/** What someone chose to share about their playback (opt-in). */
data class SharedWatch(
    val title: String,
    val anilistId: Long = 0,
    val episode: Int = 0,
    val positionMs: Long = 0,
)

/** One person in the room right now, from a presence frame. */
data class RoomMember(
    val username: String,
    val avatarUrl: String = "",
    val level: Int = 0,
    val role: String? = null,
    val watching: SharedWatch? = null,
) {
    val isStaff: Boolean get() = role == "admin" || role == "moderator"
}

/** Presence users; old servers send only username and avatar_url. */
fun parsePresence(root: JSONObject): List<RoomMember> {
    val arr = root.optJSONArray("users") ?: return emptyList()
    val out = ArrayList<RoomMember>(arr.length())
    for (i in 0 until arr.length()) {
        val row = arr.optJSONObject(i)
        if (row == null) {
            // An entry that is only a name still says who is here.
            if (arr.isNull(i)) continue
            val bare = arr.optString(i).trim()
            if (bare.isNotEmpty()) out += RoomMember(username = bare)
            continue
        }
        val name = row.optString("username").trim()
        if (name.isEmpty()) continue
        val w: JSONObject? = row.optJSONObject("watching")
        val wTitle = w?.optString("title")?.trim().orEmpty()
        val watch = if (w == null || wTitle.isEmpty()) {
            null
        } else {
            SharedWatch(
                title = wTitle,
                anilistId = w.optLong("anilist_id").coerceAtLeast(0),
                episode = w.optInt("episode").coerceAtLeast(0),
                positionMs = w.optLong("position_ms").coerceAtLeast(0),
            )
        }
        out += RoomMember(
            username = name,
            avatarUrl = row.optString("avatar_url"),
            level = row.optInt("level").coerceAtLeast(0),
            role = row.optString("role").trim().takeIf { it == "admin" || it == "moderator" },
            watching = watch,
        )
    }
    return out.distinctBy { it.username.lowercase() }
}

/** The socket frame that shares (or, with null, stops sharing) playback. */
fun presenceFrame(watch: SharedWatch?): String {
    val o = JSONObject().put("type", "presence").put("share", watch != null)
    if (watch != null) {
        o.put("title", watch.title.take(80))
        if (watch.anilistId > 0) o.put("anilist_id", watch.anilistId)
        if (watch.episode > 0) o.put("episode", watch.episode)
        if (watch.positionMs > 0) o.put("position_ms", watch.positionMs)
    }
    return o.toString()
}

/**
 * The frame for a text message. With [replyTo] the server links the quote;
 * servers without quotes ignore the id, so [mentionFallback] adds "@name "
 * in front instead.
 */
fun chatSendFrame(body: String, replyTo: ChatReplyDto?, mentionFallback: Boolean): String {
    var text = body.trim()
    if (replyTo != null && mentionFallback) {
        val mention = "@${replyTo.username} "
        if (!text.startsWith(mention)) text = mention + text
    }
    val o = JSONObject().put("body", text.take(500))
    if (replyTo != null && !mentionFallback && replyTo.id > 0) o.put("reply_to_id", replyTo.id)
    return o.toString()
}

/**
 * A GIF or image. The server stores [kind] and [url] on the message and, for a
 * gif, also fills gif_url so older clients still see it.
 */
fun chatAttachmentFrame(kind: String, url: String, replyTo: ChatReplyDto?): String {
    val o = JSONObject().put(
        "attachment",
        JSONObject().put("kind", kind).put("url", url),
    )
    if (replyTo != null && replyTo.id > 0) o.put("reply_to_id", replyTo.id)
    return o.toString()
}

/** The frame that toggles one emoji on a message; the server answers with a [ReactionFrame]. */
fun chatReactionFrame(messageId: Long, emoji: String): String =
    JSONObject()
        .put("type", "reaction")
        .put("message_id", messageId)
        .put("emoji", emoji)
        .toString()

/** One reaction the server broadcast: who picked which emoji on which message. */
data class ReactionFrame(
    val messageId: Long,
    val emoji: String,
    val username: String,
    /** True when the server says the reaction came off again. */
    val removed: Boolean = false,
)

/** Reads a broadcast reaction frame; null when the frame is not one. */
fun parseReactionFrame(root: JSONObject): ReactionFrame? {
    if (!root.optString("type").equals("reaction", ignoreCase = true)) return null
    val id = root.optLong("message_id")
    val emoji = root.optString("emoji").trim()
    val name = root.optString("username").trim()
    if (id <= 0 || emoji.isEmpty() || name.isEmpty()) return null
    val removed = root.optBoolean("removed") ||
        root.optString("action").equals("remove", ignoreCase = true)
    return ReactionFrame(id, emoji.take(16), name.take(64), removed)
}

/** Reactions kept on the phone: message id → emoji → the people who picked it. */
typealias ChatReactions = Map<Long, Map<String, Set<String>>>

/**
 * Folds one frame into the state. A frame from someone who already has that
 * emoji takes it off again, which is what the server's toggle does; an empty
 * emoji or message leaves the state alone.
 */
fun applyReaction(current: ChatReactions, frame: ReactionFrame): ChatReactions {
    if (frame.messageId <= 0 || frame.emoji.isEmpty() || frame.username.isEmpty()) return current
    val perMessage = current[frame.messageId].orEmpty().toMutableMap()
    val people = perMessage[frame.emoji].orEmpty()
    val already = people.any { it.equals(frame.username, ignoreCase = true) }
    val next = if (frame.removed || already) {
        people.filterNot { it.equals(frame.username, ignoreCase = true) }.toSet()
    } else {
        people + frame.username
    }
    if (next.isEmpty()) perMessage.remove(frame.emoji) else perMessage[frame.emoji] = next
    val out = current.toMutableMap()
    if (perMessage.isEmpty()) out.remove(frame.messageId) else out[frame.messageId] = perMessage
    return out
}

/** Emoji → how many people picked it on one message, the biggest group first. */
fun reactionCounts(reactions: ChatReactions, messageId: Long): Map<String, Int> {
    val perMessage = reactions[messageId] ?: return emptyMap()
    return perMessage.entries
        .filter { it.value.isNotEmpty() }
        .sortedByDescending { it.value.size }
        .associate { it.key to it.value.size }
}

/** URL to draw, whether the server sent an attachment or only gif_url. */
fun ChatMessageDto.mediaUrl(): String =
    attachment?.url?.takeIf { it.isNotBlank() } ?: gifUrl

fun ChatMessageDto.mediaKind(): String =
    attachment?.kind?.takeIf { it.isNotBlank() } ?: if (gifUrl.isNotBlank()) "gif" else ""

/** The quote for a message about to be answered. */
fun ChatMessageDto.asReply(): ChatReplyDto = ChatReplyDto(
    id = id,
    username = username,
    body = body.lines().joinToString(" ").trim().let { if (it.length > 140) it.take(139) + "…" else it },
    gif = mediaUrl().isNotBlank(),
)

/** A refused message because of slow mode: wait [retryAfter] seconds. */
data class SlowModeRefusal(val retryAfter: Int, val seconds: Int)

fun parseSlowModeRefusal(root: JSONObject): SlowModeRefusal? {
    if (root.optString("code") != "slow_mode") return null
    val wait = root.optInt("retry_after")
    if (wait <= 0) return null
    return SlowModeRefusal(wait, root.optInt("slow_mode_seconds").coerceAtLeast(0))
}

/** "10 seconds", "1 minute", "2 minutes". */
fun slowModeLabel(seconds: Int): String = when {
    seconds <= 0 -> "Off"
    seconds % 60 == 0 && seconds >= 60 -> (seconds / 60).let { if (it == 1) "1 minute" else "$it minutes" }
    seconds == 1 -> "1 second"
    else -> "$seconds seconds"
}

/** Slow mode choices staff can pick from. */
val SLOW_MODE_CHOICES = listOf(0, 10, 30, 60, 300)

/** One row of the chat list: [continued] rows hide avatar and name. */
data class ChatRow(val message: ChatMessageDto, val continued: Boolean)

/** Gap after which a new message from the same person starts a fresh group. */
const val CHAT_GROUP_GAP_MS = 5 * 60 * 1000L

private fun epochMs(raw: String): Long? = runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()

/**
 * Groups consecutive messages by the same person within five minutes. A reply
 * or a GIF always starts a fresh group so the quote stays readable.
 */
fun groupChat(messages: List<ChatMessageDto>): List<ChatRow> {
    val out = ArrayList<ChatRow>(messages.size)
    var prev: ChatMessageDto? = null
    for (m in messages) {
        val p = prev
        val continued = p != null &&
            p.userId == m.userId && m.userId != 0L &&
            p.username.equals(m.username, ignoreCase = true) &&
            m.replyTo == null && m.mediaUrl().isBlank() &&
            run {
                val a = epochMs(p.createdAt)
                val b = epochMs(m.createdAt)
                a != null && b != null && b - a in 0..CHAT_GROUP_GAP_MS
            }
        out += ChatRow(m, continued)
        prev = m
    }
    return out
}

/** The members sheet sections. */
data class MemberSections(
    val watching: List<RoomMember>,
    val staff: List<RoomMember>,
    val inChat: List<RoomMember>,
) {
    val total: Int get() = watching.size + staff.size + inChat.size
}

/**
 * Splits people into Watching now, Staff and In chat (a person shows once:
 * sharing playback wins over staff). Each section is A–Z; [query] filters by name.
 */
fun memberSections(members: List<RoomMember>, query: String): MemberSections {
    val q = query.trim()
    val shown = members
        .distinctBy { it.username.lowercase() }
        .filter { q.isEmpty() || it.username.contains(q, ignoreCase = true) }
        .sortedBy { it.username.lowercase() }
    val watching = shown.filter { it.watching != null }
    val staff = shown.filter { it.watching == null && it.isStaff }
    val rest = shown.filter { it.watching == null && !it.isStaff }
    return MemberSections(watching, staff, rest)
}

/** "Harbor Lights · EP 8 · 12:04" for a member's shared playback. */
fun watchLine(w: SharedWatch): String = buildString {
    append(w.title)
    if (w.episode > 0) append(" · EP ").append(w.episode)
    if (w.positionMs > 0) append(" · ").append(partyClock(w.positionMs))
}
