// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Resume target to hold until the player actually reaches it.
 * A later request wins. Zero means nothing is waiting.
 */
internal fun armedResumeMs(armedMs: Long, requestedMs: Long): Long =
    if (requestedMs > 2_000L) maxOf(armedMs, requestedMs) else armedMs

/**
 * Duration reported by the player that is on screen now.
 * An unknown or untrusted sample stays 0. The previous file's length must
 * not be substituted, or a short leftover looks final and drops the hold.
 */
internal fun liveDurationForResume(playerDurationMs: Long, clockTrusted: Boolean): Long =
    if (clockTrusted && playerDurationMs > 0L) playerDurationMs else 0L

/**
 * Drop a resume target the player will not seek to.
 * The seek is skipped when this player's own duration is known and no longer
 * than the target. An unknown duration (0) keeps the hold until that length arrives.
 */
internal fun reachableResumeMs(heldMs: Long, durationMs: Long): Long {
    if (heldMs <= 2_000L) return 0L
    if (durationMs > 0L && durationMs <= heldMs) return 0L
    return heldMs
}

/**
 * True while [positionMs] is still behind a resume seek.
 * Quality, failover, and offline reloads start the player near zero and then
 * seek. That gap is not a rewind.
 */
internal fun resumeStillAhead(armedMs: Long, positionMs: Long): Boolean =
    armedMs > 2_000L && positionMs < armedMs - 1_000L

/**
 * Failover / standby resume — fold every stamp the user may be waiting on.
 * ExoPlayer can lag [playerPositionMs] behind [positionMs] / [playheadMs]
 * while a forward seek is still open. A rewind is the opposite: the player
 * clock (or a playhead already ratcheted to it) sits ahead of [resumeAtMs],
 * and max() would store that old time until playback catches it.
 */
internal fun phonePlaybackLiveMs(
    playerPositionMs: Long,
    positionMs: Long,
    playheadMs: Long,
    resumeAtMs: Long,
): Long {
    val player = playerPositionMs.coerceAtLeast(0L)
    val position = positionMs.coerceAtLeast(0L)
    val playhead = playheadMs.coerceAtLeast(0L)
    val resume = resumeAtMs.coerceAtLeast(0L)
    if (resume > 2_000L) {
        val playerStillPreSeek = player > resume + 1_000L &&
            playhead <= resume + 1_000L &&
            position <= resume + 1_500L
        val playheadInflated = playhead > resume + 1_000L && player <= resume + 1_500L
        if (playerStillPreSeek || playheadInflated) return resume
    }
    return maxOf(player, position, playhead, resume)
}

/**
 * Progress-loop clock on phone. Forward seeks hold the higher target until
 * the player lands. Rewinds publish the seek target while ExoPlayer is still
 * on the pre-seek clock, then follow the player once it lands — never the
 * max of the two.
 */
internal fun phoneProgressClockMs(
    rawPlayerMs: Long,
    positionMs: Long,
    playheadMs: Long,
    resumeAtMs: Long,
    seekGraceActive: Boolean,
): Long {
    val raw = rawPlayerMs.coerceAtLeast(0L)
    val position = positionMs.coerceAtLeast(0L)
    val playhead = playheadMs.coerceAtLeast(0L)
    val resume = resumeAtMs.coerceAtLeast(0L)
    // Restart into the opening. resume <= 2s is not a forward hold, but grace
    // is open and the stamps sit on the new target while the player clock
    // is still the old one. Once the gap collapses, follow the player.
    if (seekGraceActive && resume <= 2_000L && position <= 2_000L && playhead <= 2_000L && raw > playhead + 3_000L) {
        return maxOf(position, playhead, resume)
    }
    val intent = phonePlaybackLiveMs(
        playerPositionMs = raw,
        positionMs = position,
        playheadMs = playhead,
        resumeAtMs = resume,
    )
    if (intent <= 2_000L) return raw
    if (resume > 2_000L && raw > resume + 1_000L && playhead <= resume + 1_000L) {
        return resume
    }
    if (seekGraceActive || resumeStillAhead(intent, raw)) {
        return maxOf(raw, intent)
    }
    return raw
}

/**
 * Whether the playhead has moved far enough to write watch history.
 *
 * Forward playback saves every [stepMs]. A rewind does too, so leaving the
 * app after skipping back does not resume at the later spot. A drop to the
 * opening moments is the player resetting, not a seek, and is left for the
 * next real position. A resume seek that has not landed yet is skipped so
 * the pre-seek clock is not stored.
 */
internal fun progressSaveDue(
    positionMs: Long,
    lastSavedMs: Long,
    stepMs: Long = 2_000L,
    openingSeekPending: Boolean = false,
): Boolean {
    if (openingSeekPending || stepMs <= 0L || positionMs < 0L) return false
    val delta = positionMs - lastSavedMs
    if (delta >= stepMs) return true
    return delta <= -stepMs && positionMs >= 1_000L
}
