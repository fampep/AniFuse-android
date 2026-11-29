// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Compact glass pill copy while phone trickle-stall is counting down (not seek grace).
 * Returns null so the caller keeps generic buffering / catch-up chrome.
 *
 * [switchingAllowed] is false when the trip cannot walk/swap (offline hold-retry,
 * or no leaveOffline shadow) — the last second stays "Buffering", never the lie
 * "Switching soon".
 */
internal fun rebufferGlassLabel(
    stallAgeMs: Long,
    budgetMs: Long,
    seekGrace: Boolean,
    switchingAllowed: Boolean = true,
): String? {
    if (seekGrace) return null
    if (stallAgeMs < 0L) return null
    val remaining = budgetMs - stallAgeMs
    if (budgetMs > 0L && remaining <= 1_000L && switchingAllowed) return "Switching soon"
    return "Buffering"
}

/**
 * Offline cache stall may HoldRetry / sit with no leave shadow — those trips
 * do not walk the playlist, so the glass budget must not promise a switch.
 */
internal fun rebufferGlassSwitchingAllowed(
    offlineHold: Boolean,
    offlineRetried: Boolean,
    shadowLeaveReady: Boolean,
): Boolean {
    if (!offlineHold) return true
    return offlineCacheStallAction(
        offlineRetried = offlineRetried,
        shadowLeaveReady = shadowLeaveReady,
    ) == OfflineCacheStallAction.LeaveShadow
}

/** Live fold of trickle stall wall clock for [rebufferGlassLabel]. */
internal fun foldPhoneTrickleStallAgeMs(
    stalled: Boolean,
    stallSince: Long,
    nowMs: Long,
): Long = foldTrickleStallAgeMs(stalled, stallSince, nowMs)

/** Shared phone/cast trickle-stall age fold for glass budget copy. */
internal fun foldTrickleStallAgeMs(
    stalled: Boolean,
    stallSince: Long,
    nowMs: Long,
): Long {
    if (!stalled || stallSince <= 0L) return -1L
    return (nowMs - stallSince).coerceAtLeast(0L)
}

internal fun foldCastTrickleStallAgeMs(
    stalled: Boolean,
    stallSince: Long,
    nowMs: Long,
): Long = foldTrickleStallAgeMs(stalled, stallSince, nowMs)

/** Cast always walks/shadows on trip — glass may show "Switching soon". */
internal fun castRebufferGlassLabel(
    stallAgeMs: Long,
    budgetMs: Long,
    seekGrace: Boolean,
): String? = rebufferGlassLabel(
    stallAgeMs = stallAgeMs,
    budgetMs = budgetMs,
    seekGrace = seekGrace,
    switchingAllowed = true,
)