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

/**
 * Paint offline hold-recovery copy while the trickle budget is counting —
 * before [offlineCacheStallAction] trips, so theater + PiP never sit on a
 * generic "Buffering" lie through a 4.5s zombie stall.
 *
 * [LeaveShadow] paints "Switching source" for the full stall age (like
 * hold-retry); live generic budget may still show "Switching soon" in the
 * last second when [rebufferGlassSwitchingAllowed] is true.
 */
internal fun offlineRebufferGlassNote(
    offlineHold: Boolean,
    offlineRetried: Boolean,
    shadowLeaveReady: Boolean,
    stallAgeMs: Long,
    budgetMs: Long,
    progressiveStandbyArming: Boolean = false,
): String? {
    if (!offlineHold || stallAgeMs < 0L) return null
    val action = offlineCacheStallAction(
        offlineRetried = offlineRetried,
        shadowLeaveReady = shadowLeaveReady,
    )
    return offlineCacheStallRecoveryNote(
        action = action,
        standbyArming = progressiveStandbyArming && action == OfflineCacheStallAction.None,
    )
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

/**
 * Paint phone/cast failover defer copy while refresh/settle owns recovery —
 * before generic trickle budget, mirroring [offlineRebufferGlassNote].
 */
internal fun failDeferGlassNote(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    failoverHostHint: String? = null,
    failoverMode: PlayerFailoverMode? = null,
): String? {
    if (!castFailShouldDefer(refreshingSources, settleAfterResolve)) return null
    val mode = if (failoverMode == PlayerFailoverMode.ShadowInstant) {
        PlayerFailoverMode.ShadowInstant
    } else {
        PlayerFailoverMode.ColdResolve
    }
    return failoverGlassTitle(mode, failoverHostHint)
}

/** @see [failDeferGlassNote] */
internal fun castFailDeferGlassNote(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    failoverHostHint: String? = null,
    failoverMode: PlayerFailoverMode? = null,
): String? = failDeferGlassNote(
    refreshingSources = refreshingSources,
    settleAfterResolve = settleAfterResolve,
    failoverHostHint = failoverHostHint,
    failoverMode = failoverMode,
)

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

/** Inputs for theater + PiP buffering / rebuffer copy (seek grace, trickle budget). */
internal data class PlayerBufferingGlassInput(
    val recoveryNote: String?,
    val isCasting: Boolean,
    val castPending: Boolean,
    val castSeekArmedAt: Long,
    val phoneSeekArmedAt: Long,
    val nowMs: Long,
    val playingOffline: Boolean,
    val offlineRetried: Boolean,
    val shadowLeaveReady: Boolean,
    val shadowStandbyReady: Boolean,
    val phoneTrickleStallAgeMs: Long,
    val castTrickleStallAgeMs: Long,
    val sourceIndex: Int,
    val playlistSize: Int,
    val refreshingSources: Boolean = false,
    val settleAfterResolve: Boolean = false,
    val failoverHostHint: String? = null,
    val failoverMode: PlayerFailoverMode? = null,
    val progressiveStandbyArming: Boolean = false,
)

/**
 * Single source of truth for phone/cast buffering glass — theater column and PiP pill.
 * Honors [recoveryNote], seek grace ("Catching up…"), rebuffer budget, and playlist suffix.
 */
internal fun playerBufferingGlassLabel(input: PlayerBufferingGlassInput): String {
    val note = input.recoveryNote?.trim().orEmpty()
    if (note.isNotEmpty()) return note
    val phoneSeekSuppressing = !input.isCasting &&
        phoneSeekSuppressesStall(input.phoneSeekArmedAt, input.nowMs)
    val castSeekGrace = input.isCasting && (
        input.castPending ||
            castSeekSuppressesStall(input.castSeekArmedAt, input.nowMs)
    )
    when {
        phoneSeekSuppressing || castSeekGrace -> return "Catching up…"
        !input.isCasting -> {
            val offlineHold = offlinePlaybackHoldsSource(input.playingOffline)
            val budget = if (offlineHold) {
                offlineCacheStallBudgetMs(input.shadowLeaveReady)
            } else {
                shadowStallBudgetMs(input.shadowStandbyReady)
            }
            offlineRebufferGlassNote(
                offlineHold = offlineHold,
                offlineRetried = input.offlineRetried,
                shadowLeaveReady = input.shadowLeaveReady,
                stallAgeMs = input.phoneTrickleStallAgeMs,
                budgetMs = budget,
                progressiveStandbyArming = input.progressiveStandbyArming,
            )?.let { return it }
            failDeferGlassNote(
                refreshingSources = input.refreshingSources,
                settleAfterResolve = input.settleAfterResolve,
                failoverHostHint = input.failoverHostHint,
                failoverMode = input.failoverMode,
            )?.let { return it }
            return rebufferGlassLabel(
                stallAgeMs = input.phoneTrickleStallAgeMs,
                budgetMs = budget,
                seekGrace = phoneSeekSuppressing,
                switchingAllowed = rebufferGlassSwitchingAllowed(
                    offlineHold = offlineHold,
                    offlineRetried = input.offlineRetried,
                    shadowLeaveReady = input.shadowLeaveReady,
                ),
            ) ?: playlistBufferingFallback(input.sourceIndex, input.playlistSize)
        }
        else -> {
            failDeferGlassNote(
                refreshingSources = input.refreshingSources,
                settleAfterResolve = input.settleAfterResolve,
                failoverHostHint = input.failoverHostHint,
                failoverMode = input.failoverMode,
            )?.let { return it }
            val budget = castStallBudgetMs(input.shadowStandbyReady)
            return castRebufferGlassLabel(
                stallAgeMs = input.castTrickleStallAgeMs,
                budgetMs = budget,
                seekGrace = castSeekGrace,
            ) ?: playlistBufferingFallback(input.sourceIndex, input.playlistSize)
        }
    }
}

internal fun playlistBufferingFallback(sourceIndex: Int, playlistSize: Int): String =
    if (playlistSize > 1) {
        "Buffering · Source ${sourceIndex + 1} of $playlistSize"
    } else {
        "Buffering"
    }