// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Compact glass pill copy while phone trickle-stall is counting down (not seek grace).
 * Returns null so the caller keeps generic buffering / catch-up chrome.
 */
internal fun rebufferGlassLabel(
    stallAgeMs: Long,
    budgetMs: Long,
    seekGrace: Boolean,
): String? {
    if (seekGrace) return null
    if (stallAgeMs < 0L) return null
    val remaining = budgetMs - stallAgeMs
    if (budgetMs > 0L && remaining <= 1_000L) return "Switching soon"
    return "Buffering"
}

/** Live fold of trickle stall wall clock for [rebufferGlassLabel]. */
internal fun foldPhoneTrickleStallAgeMs(
    stalled: Boolean,
    stallSince: Long,
    nowMs: Long,
): Long {
    if (!stalled || stallSince <= 0L) return -1L
    return (nowMs - stallSince).coerceAtLeast(0L)
}