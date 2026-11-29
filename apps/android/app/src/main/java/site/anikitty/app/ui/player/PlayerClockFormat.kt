// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import java.util.Locale
import java.util.concurrent.TimeUnit

internal data class PlayerClock(
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    val state: Int,
    val playWhenReady: Boolean,
    val bufferedMs: Long = 0L,
)

internal fun playerClock(player: Player): PlayerClock = PlayerClock(
    positionMs = player.currentPosition.coerceAtLeast(0L),
    durationMs = player.duration,
    playing = player.isPlaying,
    state = player.playbackState,
    playWhenReady = player.playWhenReady,
    bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
)

internal fun formatPlayerClock(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

internal fun formatClock(ms: Long): String {
    val total = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

internal fun formatClockPadded(ms: Long): String {
    val total = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

internal fun formatDurationMinutes(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms.coerceAtLeast(0L)).coerceAtLeast(1L)
    return if (minutes == 1L) "1 minute" else "$minutes minutes"
}

internal fun shortQuality(label: String): String {
    val m = Regex("""(\d{3,4}p)""", RegexOption.IGNORE_CASE).find(label)
    return m?.groupValues?.get(1) ?: label.take(12)
}

internal fun resizeLabel(mode: Int): String = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Fill"
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch"
    else -> "Fit"
}

internal fun menuQualityValue(raw: String): String {
    val parts = raw.split(" · ")
    return if (parts.size == 2) "${parts[0]} (${parts[1]})" else raw
}

/** ExoPlayer + ABR plumbing PlayerScreen owns for the active session. */
internal data class PlayerBundle(
    val player: ExoPlayer,
    val trackSelector: DefaultTrackSelector,
    val pipeline: PlaybackPipeline,
    val bandwidth: ReseedableBandwidthMeter,
    val network: AbrNetworkClass = AbrNetworkClass.Wifi,
    val loadControl: LiveAbrLoadControl? = null,
)
