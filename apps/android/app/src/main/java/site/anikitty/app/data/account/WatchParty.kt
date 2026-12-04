// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject

/** Last host playback frame in a watch party ("sync" on the room socket). */
data class PartySync(
    val action: String,
    val positionMs: Long,
    val episode: Int,
    val playing: Boolean,
    val host: String,
    /** Server clock when the host sent it. */
    val serverMs: Long,
    /** Phone clock when it arrived, used to estimate the live position. */
    val receivedAtMs: Long,
) {
    /** Where the host is now: frozen when paused, moving when playing. */
    fun positionAt(nowMs: Long): Long =
        if (playing) positionMs + (nowMs - receivedAtMs).coerceAtLeast(0L) else positionMs

    companion object {
        fun parse(root: JSONObject, nowMs: Long): PartySync? {
            if (root.optString("type") != "sync") return null
            val action = root.optString("action")
            if (action !in setOf("play", "pause", "seek", "episode")) return null
            return PartySync(
                action = action,
                positionMs = root.optLong("position_ms").coerceAtLeast(0L),
                episode = root.optInt("episode"),
                playing = root.optBoolean("playing"),
                host = root.optString("host"),
                serverMs = root.optLong("server_ms"),
                receivedAtMs = nowMs,
            )
        }
    }
}

/** Host → server frame. */
internal fun partySyncFrame(action: String, positionMs: Long, episode: Int, playing: Boolean? = null): String =
    JSONObject()
        .put("type", "sync")
        .put("action", action)
        .put("position_ms", positionMs.coerceIn(0L, 6L * 60L * 60L * 1000L))
        .put("episode", episode)
        .apply { if (playing != null) put("playing", playing) }
        .toString()

/** Invite code shown to people: the random part of "party-xxxxxxxxxx" as "xxxxx-xxxxx". */
fun partyInviteCode(roomId: String): String {
    val raw = roomId.removePrefix("party-")
    return if (raw.length == 10) raw.substring(0, 5) + "-" + raw.substring(5) else raw
}

/** Accepts "abcde-fghij", "abcdefghij", "party-abcdefghij" or a pasted invite line. */
fun partyRoomIdFromCode(input: String): String? {
    val match = Regex("(?:party-)?([a-z2-7]{5})-?([a-z2-7]{5})").find(input.trim().lowercase()) ?: return null
    return "party-" + match.groupValues[1] + match.groupValues[2]
}

/** "12:34" or "1:02:03". */
fun partyClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
