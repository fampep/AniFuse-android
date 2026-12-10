// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.ui.graphics.vector.ImageVector
import site.anikitty.app.data.servers.PlayableSource

/** Phrases TalkBack reads for the player and cast controls. */
internal fun downloadActionDescription(label: String): String {
    val saving = SAVING_PERCENT.matchEntire(label)
    if (saving != null) return "Saving this episode, ${saving.groupValues[1]} percent"
    return when {
        label == "Download" -> "Download this episode"
        label == "Queued" -> "Download queued"
        label == "Saving…" -> "Saving this episode"
        label == "Saved" -> "Saved on this device"
        label == "Retry download" -> "Retry download"
        label.startsWith("Retry · ") -> "Retry download. ${label.removePrefix("Retry · ")}"
        else -> label
    }
}

internal fun removeDownloadDescription(label: String = "Remove"): String = when (label) {
    "Cancel" -> "Cancel download"
    "Clear" -> "Clear failed download"
    else -> "Remove downloaded episode"
}

/** Center transport. After the episode ends, the same button starts the next one. */
internal fun centerTransportDescription(playing: Boolean, ended: Boolean, hasNext: Boolean): String = when {
    ended && hasNext -> "Next episode"
    playing -> "Pause"
    else -> "Play"
}

internal fun skipActionDescription(kind: String): String = when (kind) {
    "intro" -> "Skip intro"
    "credits" -> "Skip outro"
    "recap" -> "Skip recap"
    "preview" -> "Skip preview"
    else -> "Skip"
}

internal fun castButtonDescription(unavailable: String?): String =
    if (unavailable.isNullOrBlank()) "Cast" else "Cast unavailable. $unavailable"

internal fun castStatusDescription(
    buffering: Boolean,
    isMovie: Boolean,
    episode: Int,
    title: String,
    connecting: Boolean = false,
    warmReady: Boolean = false,
    deviceName: String? = null,
): String {
    val state = castStatusHeadline(
        connecting = connecting,
        warmReady = warmReady,
        buffering = buffering,
        deviceName = deviceName,
    ).removeSuffix("…")
    val what = if (isMovie) title else "Episode $episode, $title"
    return "$state. $what"
}

internal fun playerToolDescription(
    label: String,
    value: String,
    enabled: Boolean,
    selected: Boolean,
): String {
    val shown = value.takeIf { it.isNotBlank() && it != "—" }
    val core = if (shown == null) label else "$label, $shown"
    return when {
        !enabled -> "$core, unavailable"
        selected -> "$core, selected"
        else -> core
    }
}

internal fun episodeCellDescription(number: Int, selected: Boolean, watched: Boolean): String {
    val state = when {
        selected && watched -> "playing, watched"
        selected -> "playing"
        watched -> "watched"
        else -> null
    }
    return if (state == null) "Episode $number" else "Episode $number, $state"
}

internal fun menuRowDescription(label: String, value: String, selected: Boolean): String {
    val core = if (value.isBlank()) label else "$label, $value"
    return if (selected) "$core, selected" else core
}

internal fun audioChoiceDescription(label: String, selected: Boolean): String =
    if (selected) "$label, selected" else label

internal fun autoplayDescription(on: Boolean): String =
    if (on) "Autoplay next episode, on" else "Autoplay next episode, off"

internal fun seekFlashDescription(deltaMs: Long): String {
    val seconds = (kotlin.math.abs(deltaMs) / 1000L).toInt().coerceAtLeast(1)
    val direction = if (deltaMs < 0L) "Back" else "Forward"
    return "$direction ${countWord(seconds, "second")}"
}

/** Compact HUD label for stacked double-tap seeks (+20s / −10s). */
/** The 10-second glyph only when the skip really is 10 seconds. */
internal fun seekFlashUsesTenIcon(deltaMs: Long): Boolean =
    kotlin.math.abs(deltaMs) in 9_500L..10_500L

internal fun seekFlashIcon(deltaMs: Long): ImageVector = when {
    seekFlashUsesTenIcon(deltaMs) && deltaMs < 0L -> Icons.Outlined.Replay10
    seekFlashUsesTenIcon(deltaMs) -> Icons.Outlined.Forward10
    deltaMs < 0L -> Icons.Outlined.Replay
    else -> Icons.AutoMirrored.Outlined.Forward
}

internal fun seekFlashLabel(deltaMs: Long): String {
    val secs = (kotlin.math.abs(deltaMs) / 1000L).toInt().coerceAtLeast(1)
    return if (deltaMs < 0L) "−${secs}s" else "+${secs}s"
}

internal fun playbackClockDescription(positionMs: Long, durationMs: Long): String {
    val position = positionMs.coerceAtLeast(0L)
    val duration = durationMs.coerceAtLeast(0L)
    val remain = (duration - position).coerceAtLeast(0L)
    return "Elapsed ${spokenDuration(position)}, ${spokenDuration(remain)} remaining"
}

internal fun seekBarDescription(progress: Float, durationMs: Long): String {
    if (durationMs <= 0L) return "Seek"
    val at = (progress.coerceIn(0f, 1f) * durationMs).toLong()
    return "Seek, ${spokenDuration(at)} of ${spokenDuration(durationMs)}"
}

/** Pills on the episode shelf. The provider comes first, then picture and audio. */
internal fun playerShelfMarks(source: PlayableSource?): List<String> = listOfNotNull(
    source?.serverName?.takeIf { it.isNotBlank() },
    source?.quality?.takeIf { it.isNotBlank() },
    source?.qualityRating?.takeIf { it.isNotBlank() },
    source?.audio?.takeIf { it.isNotBlank() },
)

internal fun spokenDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    val parts = mutableListOf<String>()
    if (hours > 0) parts += countWord(hours, "hour")
    if (minutes > 0 || hours > 0) parts += countWord(minutes, "minute")
    if (seconds > 0 || parts.isEmpty()) parts += countWord(seconds, "second")
    return parts.joinToString(" ")
}

private fun countWord(count: Int, singular: String): String =
    "$count ${if (count == 1) singular else "${singular}s"}"

private val SAVING_PERCENT = Regex("""Saving (\d+)%""")
