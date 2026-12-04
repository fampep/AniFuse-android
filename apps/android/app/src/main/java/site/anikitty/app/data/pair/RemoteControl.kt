// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.pair

import org.json.JSONObject

/** What the TV is playing, or null when the player is closed. */
data class RemoteNow(
    val playing: Boolean,
    val title: String,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val anilistId: Int,
    val coverUrl: String?,
)

/** A button on the phone remote. The TV applies it on the main thread. */
data class RemoteCommand(
    val action: String,
    val deltaMs: Long = 0L,
    val deviceName: String = "",
)

/** Ask the TV app to open a title and start it. The TV resolves the stream. */
data class RemotePlay(
    val anilistId: Int,
    val episode: Int,
    val positionMs: Long = 0L,
    val title: String = "",
    val coverUrl: String? = null,
    val deviceName: String = "",
)

data class RemoteReply(
    val ok: Boolean,
    val error: String?,
    val now: RemoteNow?,
)

private val REMOTE_ACTIONS = setOf("toggle", "play", "pause", "seekBy", "next", "previous", "close")

fun remoteClock(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000L
    val hours = total / 3600L
    val minutes = (total % 3600L) / 60L
    val seconds = total % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun remoteCommandJson(command: RemoteCommand): String =
    JSONObject()
        .put("action", command.action)
        .put("deltaMs", command.deltaMs)
        .put("deviceName", command.deviceName)
        .toString()

fun parseRemoteCommand(raw: String?): RemoteCommand? {
    val obj = runCatching { JSONObject(raw ?: return null) }.getOrNull() ?: return null
    val action = obj.optString("action")
    if (action !in REMOTE_ACTIONS) return null
    val delta = obj.optLong("deltaMs").coerceIn(-3 * 60 * 60_000L, 3 * 60 * 60_000L)
    return RemoteCommand(action, delta, cleanRemoteName(obj.optString("deviceName")))
}

fun remotePlayJson(play: RemotePlay): String =
    JSONObject()
        .put("anilistId", play.anilistId)
        .put("episode", play.episode)
        .put("positionMs", play.positionMs)
        .put("title", play.title)
        .put("coverUrl", play.coverUrl)
        .put("deviceName", play.deviceName)
        .toString()

fun parseRemotePlay(raw: String?): RemotePlay? {
    val obj = runCatching { JSONObject(raw ?: return null) }.getOrNull() ?: return null
    val id = obj.optInt("anilistId")
    val episode = obj.optInt("episode")
    if (id !in 1..99_999_999 || episode !in 1..10_000) return null
    val cover = obj.optString("coverUrl").takeIf { it.startsWith("https://") || it.startsWith("http://") }
        ?.take(500)
    return RemotePlay(
        anilistId = id,
        episode = episode,
        positionMs = obj.optLong("positionMs").coerceIn(0L, 24 * 60 * 60_000L),
        title = obj.optString("title").replace(Regex("[\\p{Cntrl}]"), "").take(120),
        coverUrl = cover,
        deviceName = cleanRemoteName(obj.optString("deviceName")),
    )
}

fun remoteNowJson(now: RemoteNow?): String {
    if (now == null) return "null"
    return JSONObject()
        .put("playing", now.playing)
        .put("title", now.title)
        .put("episode", now.episode)
        .put("positionMs", now.positionMs)
        .put("durationMs", now.durationMs)
        .put("anilistId", now.anilistId)
        .put("coverUrl", now.coverUrl)
        .toString()
}

fun parseRemoteNow(raw: String?): RemoteNow? {
    if (raw.isNullOrBlank() || raw == "null") return null
    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
    val title = obj.optString("title")
    if (title.isBlank()) return null
    return RemoteNow(
        playing = obj.optBoolean("playing"),
        title = title.take(120),
        episode = obj.optInt("episode").coerceAtLeast(0),
        positionMs = obj.optLong("positionMs").coerceAtLeast(0L),
        durationMs = obj.optLong("durationMs").coerceAtLeast(0L),
        anilistId = obj.optInt("anilistId"),
        coverUrl = obj.optString("coverUrl").takeIf { it.isNotBlank() },
    )
}

fun remoteReplyJson(reply: RemoteReply): String =
    JSONObject()
        .put("ok", reply.ok)
        .put("error", reply.error)
        .put("now", if (reply.now == null) JSONObject.NULL else JSONObject(remoteNowJson(reply.now)))
        .toString()

fun parseRemoteReply(raw: String?): RemoteReply? {
    val obj = runCatching { JSONObject(raw ?: return null) }.getOrNull() ?: return null
    if (!obj.has("ok")) return null
    val now = obj.optJSONObject("now")?.let { parseRemoteNow(it.toString()) }
    return RemoteReply(obj.optBoolean("ok"), obj.optString("error").takeIf { it.isNotBlank() }, now)
}

private fun cleanRemoteName(raw: String): String =
    raw.replace(Regex("[\\p{Cntrl}]"), "").trim().take(48)
