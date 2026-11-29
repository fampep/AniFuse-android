// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

/**
 * How long a Cast remote command owns the gate before the next coalesced
 * seek / playWhenReady may fire. Media3 CastPlayer stamps a PendingResult
 * callback per play/pause/seek; a second call before that result lands races
 * the Cast SDK state machine (ExoPlayer #5053 — "Results have already been set").
 */
internal const val CAST_TRANSPORT_SETTLE_MS = 550L

/**
 * Earliest a [RemoteMediaClient] status tick may release the gate after a
 * command. Optimistic CastPlayer listener events fire immediately and must
 * not unlock; a short floor avoids re-entering while the SDK is still armed.
 */
internal const val CAST_TRANSPORT_MIN_SETTLE_MS = 120L

/**
 * Single-flight gate for CastPlayer seek / playWhenReady.
 *
 * While a remote command is in flight, further taps coalesce to the latest
 * desired seek position and the latest desired playWhenReady. When the flight
 * settles (timeout or a late receiver status tick), at most one seek and then
 * one playWhenReady are dispatched — never two overlapping PendingResults.
 */
internal class CastPendingResultGate(
    private val executeSeek: (Long) -> Unit,
    private val executePlayWhenReady: (Boolean) -> Unit,
    private val armSettleTimer: (token: Long, delayMs: Long) -> Unit,
    private val cancelSettleTimer: (token: Long) -> Unit,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val settleBudgetMs: Long = CAST_TRANSPORT_SETTLE_MS,
    private val minSettleMs: Long = CAST_TRANSPORT_MIN_SETTLE_MS,
) {
    private val lock = Any()

    private var busy = false
    private var flightStartedAtMs = 0L
    private var timerToken = 0L

    private var pendingSeekMs: Long? = null
    private var hasPendingPlayWhenReady = false
    private var pendingPlayWhenReady = false

    /** True while a remote seek or playWhenReady owns the Cast PendingResult slot. */
    val isBusy: Boolean
        get() = synchronized(lock) { busy }

    /** Latest coalesced seek waiting for a free flight, or null. */
    val queuedSeekMs: Long?
        get() = synchronized(lock) { pendingSeekMs }

    /** Whether a playWhenReady change is waiting behind the current flight. */
    val hasQueuedPlayWhenReady: Boolean
        get() = synchronized(lock) { hasPendingPlayWhenReady }

    fun seekTo(positionMs: Long) {
        val landed = positionMs.coerceAtLeast(0L)
        synchronized(lock) {
            pendingSeekMs = landed
            dispatchLocked()
        }
    }

    fun setPlayWhenReady(playWhenReady: Boolean) {
        synchronized(lock) {
            hasPendingPlayWhenReady = true
            pendingPlayWhenReady = playWhenReady
            dispatchLocked()
        }
    }

    /**
     * Receiver status advanced after a remote command. May release the gate
     * once [minSettleMs] has elapsed — never on the optimistic first tick.
     */
    fun onRemoteStatusTick() {
        synchronized(lock) {
            if (!busy) return
            if (nowMs() - flightStartedAtMs < minSettleMs) return
            completeFlightLocked()
        }
    }

    /** Hard settle — timeout fired or session tear-down. */
    fun markSettled(token: Long? = null) {
        synchronized(lock) {
            if (token != null && token != timerToken) return
            if (!busy && pendingSeekMs == null && !hasPendingPlayWhenReady) return
            completeFlightLocked()
        }
    }

    fun reset() {
        synchronized(lock) {
            busy = false
            flightStartedAtMs = 0L
            pendingSeekMs = null
            hasPendingPlayWhenReady = false
            pendingPlayWhenReady = false
            cancelTimerLocked()
            // Invalidate any already-posted settle Runnable.
            timerToken++
        }
    }

    private fun dispatchLocked() {
        if (busy) return
        val seek = pendingSeekMs
        if (seek != null) {
            pendingSeekMs = null
            beginFlightLocked()
            executeSeek(seek)
            return
        }
        if (hasPendingPlayWhenReady) {
            val ready = pendingPlayWhenReady
            hasPendingPlayWhenReady = false
            beginFlightLocked()
            executePlayWhenReady(ready)
        }
    }

    private fun beginFlightLocked() {
        busy = true
        flightStartedAtMs = nowMs()
        val token = ++timerToken
        armSettleTimer(token, settleBudgetMs)
    }

    private fun completeFlightLocked() {
        busy = false
        flightStartedAtMs = 0L
        cancelTimerLocked()
        dispatchLocked()
    }

    private fun cancelTimerLocked() {
        val token = timerToken
        cancelSettleTimer(token)
    }
}
