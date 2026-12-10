// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import site.anikitty.app.data.skip.SkipInterval
import site.anikitty.app.data.skip.SkipTimes

/**
 * Share of an episode that counts as watched when nothing else says so.
 * The progress saver already marks at the credits / outro start; this is the
 * fallback for a stream that never sent an outro, and the ceiling for a long
 * episode whose credits start so late that only the last few seconds count.
 */
internal const val WATCHED_SHARE = 0.90f

/**
 * Playhead at which [share] of [durationMs] has played. Zero for an unknown
 * length — an episode whose duration has not arrived yet is never "watched".
 */
internal fun watchedShareMarkMs(durationMs: Long, share: Float = WATCHED_SHARE): Long {
    if (durationMs <= 0L || share <= 0f) return 0L
    val clamped = share.coerceIn(0f, 1f)
    val mark = (durationMs.toDouble() * clamped.toDouble()).toLong()
    return mark.coerceIn(1L, durationMs)
}

/**
 * Outro start the progress saver should see.
 *
 * The existing watched rule (credits start, else the last 90 seconds) is fed
 * this instead of the raw marker, so an episode is also marked once [share] of
 * it has played. A real outro that starts earlier still wins, and an unknown
 * duration leaves the marker exactly as the source sent it.
 */
internal fun watchedShareOutroStartMs(
    outroStartMs: Long?,
    durationMs: Long,
    share: Float = WATCHED_SHARE,
): Long? {
    val real = outroStartMs?.takeIf { it > 0L }
    val mark = watchedShareMarkMs(durationMs, share)
    if (mark <= 0L) return real
    return real?.let { minOf(it, mark) } ?: mark
}

/**
 * [skip] with its outro pulled back to the share mark for the progress saver.
 *
 * Only the payload handed to the save path is shaped — the markers the chrome
 * and the skip chips read stay exactly as the source / AniSkip sent them.
 * Never returns a marker that starts after the episode ends.
 */
internal fun watchedShareSkipTimes(
    skip: SkipTimes,
    durationMs: Long,
    share: Float = WATCHED_SHARE,
): SkipTimes {
    val start = watchedShareOutroStartMs(skip.outro?.startMs, durationMs, share) ?: return skip
    val existing = skip.outro
    if (existing != null && existing.startMs == start) return skip
    val endMs = existing?.endMs?.takeIf { it > start } ?: durationMs.takeIf { it > start } ?: start
    return skip.copy(outro = SkipInterval(start / 1000.0, endMs / 1000.0))
}
