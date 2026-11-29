// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

/**
 * How long a Cast remote command owns the gate before the next coalesced
 * seek / playWhenReady / playback-speed / media-queue / volume / caption
 * mutation may fire. Media3 CastPlayer stamps a PendingResult callback per
 * play/pause/seek/rate and per queue replace/load; [CastSession.setVolume] /
 * [setMute] and [RemoteMediaClient.setActiveMediaTracks] /
 * [setTextTrackStyle] do the same. A second call before that result lands
 * races the Cast SDK state machine (ExoPlayer #5053 — "Results have already
 * been set").
 */
internal const val CAST_TRANSPORT_SETTLE_MS = 550L

/**
 * Earliest a [RemoteMediaClient] status tick may release the gate after a
 * command. Optimistic CastPlayer listener events fire immediately and must
 * not unlock; a short floor avoids re-entering while the SDK is still armed.
 */
internal const val CAST_TRANSPORT_MIN_SETTLE_MS = 120L

/**
 * Single-flight gate for CastPlayer seek / playWhenReady / playback rate /
 * media-queue mutations ([replaceMediaItem] / [setMediaItem]), session
 * volume + mute ([CastSession.setVolume] / [setMute]), and caption track
 * select + text-track style ([setActiveMediaTracks] / [setTextTrackStyle]).
 *
 * While a remote command is in flight, further taps coalesce to the latest
 * desired seek position, playWhenReady, playback speed, media mutation,
 * volume+mute intent, and caption track+style intent. When the flight
 * settles (timeout or a late receiver status tick), work flushes in order —
 * media, then seek, then playWhenReady, then speed, then volume, then mute,
 * then caption tracks, then caption style — never two overlapping
 * PendingResults.
 */
internal class CastPendingResultGate(
    private val executeSeek: (Long) -> Unit,
    private val executePlayWhenReady: (Boolean) -> Unit,
    private val executePlaybackSpeed: (Float) -> Unit,
    private val executeVolume: (Float) -> Unit,
    private val executeMute: (Boolean) -> Unit,
    private val executeCaptionTracks: () -> Unit,
    private val executeCaptionStyle: () -> Unit,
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

    private var pendingMediaMutation: (() -> Unit)? = null
    private var pendingSeekMs: Long? = null
    private var hasPendingPlayWhenReady = false
    private var pendingPlayWhenReady = false
    private var pendingPlaybackSpeed: Float? = null
    private var pendingVolumeIntent = CastVolumeRemoteIntent()
    private var pendingCaptionIntent = CastCaptionRemoteIntent()

    /** True while a remote command owns the Cast PendingResult slot. */
    val isBusy: Boolean
        get() = synchronized(lock) { busy }

    /** Whether a media-queue mutation is waiting behind the current flight. */
    val hasQueuedMediaMutation: Boolean
        get() = synchronized(lock) { pendingMediaMutation != null }

    /** Latest coalesced seek waiting for a free flight, or null. */
    val queuedSeekMs: Long?
        get() = synchronized(lock) { pendingSeekMs }

    /** Whether a playWhenReady change is waiting behind the current flight. */
    val hasQueuedPlayWhenReady: Boolean
        get() = synchronized(lock) { hasPendingPlayWhenReady }

    /** Latest coalesced playback speed waiting for a free flight, or null. */
    val queuedPlaybackSpeed: Float?
        get() = synchronized(lock) { pendingPlaybackSpeed }

    /** Coalesced session volume+mute work waiting for a free flight. */
    val queuedVolumeIntent: CastVolumeRemoteIntent
        get() = synchronized(lock) { pendingVolumeIntent }

    /** Whether a setVolume is waiting behind the current flight. */
    val hasQueuedVolume: Boolean
        get() = synchronized(lock) { pendingVolumeIntent.applyVolume }

    /** Whether a setMute is waiting behind the current flight. */
    val hasQueuedMute: Boolean
        get() = synchronized(lock) { pendingVolumeIntent.applyMute }

    /** Coalesced caption track+style work waiting for a free flight. */
    val queuedCaptionIntent: CastCaptionRemoteIntent
        get() = synchronized(lock) { pendingCaptionIntent }

    /** Whether caption track select is waiting behind the current flight. */
    val hasQueuedCaptionTracks: Boolean
        get() = synchronized(lock) { pendingCaptionIntent.selectTracks }

    /** Whether text-track style is waiting behind the current flight. */
    val hasQueuedCaptionStyle: Boolean
        get() = synchronized(lock) { pendingCaptionIntent.applyStyle }

    /**
     * Enqueue a CastPlayer media-queue mutation ([replaceMediaItem] /
     * [setMediaItem]+prepare). Rapid quality / source / caption SoftReplace
     * coalesce to the latest [mutation] — only one PendingResult at a time.
     *
     * Nested [seekTo] / [setPlayWhenReady] / [setPlaybackSpeed] /
     * [requestVolumeUpdate] / [requestCaptionUpdate] from inside [mutation]
     * are safe (same-thread reentrant lock) and land after this flight
     * settles.
     */
    fun runMediaMutation(mutation: () -> Unit) {
        synchronized(lock) {
            pendingMediaMutation = mutation
            dispatchLocked()
        }
    }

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

    fun setPlaybackSpeed(speed: Float) {
        val rate = speed.coerceIn(CAST_PLAYBACK_SPEED_MIN, CAST_PLAYBACK_SPEED_MAX)
        synchronized(lock) {
            pendingPlaybackSpeed = rate
            dispatchLocked()
        }
    }

    /**
     * Enqueue session [setVolume] and/or [setMute]. Rapid finger / hardware
     * gestures coalesce to the latest level + mute intent; volume and mute
     * each own their own flight so they never overlap each other (or a live
     * SoftReplace / caption PendingResult).
     */
    fun requestVolumeUpdate(
        applyVolume: Boolean = false,
        level: Float = 0f,
        applyMute: Boolean = false,
        muted: Boolean = false,
    ) {
        if (!applyVolume && !applyMute) return
        synchronized(lock) {
            pendingVolumeIntent = castVolumeIntentMerge(
                current = pendingVolumeIntent,
                applyVolume = applyVolume,
                level = level,
                applyMute = applyMute,
                muted = muted,
            )
            dispatchLocked()
        }
    }

    /**
     * Enqueue caption track select and/or text-track style. Rapid SoftReplace
     * / chrome taps coalesce to the latest intent flags; tracks and style each
     * own their own flight so [setActiveMediaTracks] never overlaps
     * [setTextTrackStyle] (or a live media PendingResult).
     */
    fun requestCaptionUpdate(
        selectTracks: Boolean = false,
        applyStyle: Boolean = false,
    ) {
        if (!selectTracks && !applyStyle) return
        synchronized(lock) {
            pendingCaptionIntent = castCaptionIntentMerge(
                current = pendingCaptionIntent,
                selectTracks = selectTracks,
                applyStyle = applyStyle,
            )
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
            if (!busy &&
                pendingMediaMutation == null &&
                pendingSeekMs == null &&
                !hasPendingPlayWhenReady &&
                pendingPlaybackSpeed == null &&
                pendingVolumeIntent.isEmpty &&
                pendingCaptionIntent.isEmpty
            ) {
                return
            }
            completeFlightLocked()
        }
    }

    fun reset() {
        synchronized(lock) {
            busy = false
            flightStartedAtMs = 0L
            pendingMediaMutation = null
            pendingSeekMs = null
            hasPendingPlayWhenReady = false
            pendingPlayWhenReady = false
            pendingPlaybackSpeed = null
            pendingVolumeIntent = CastVolumeRemoteIntent()
            pendingCaptionIntent = CastCaptionRemoteIntent()
            cancelTimerLocked()
            // Invalidate any already-posted settle Runnable.
            timerToken++
        }
    }

    private fun dispatchLocked() {
        if (busy) return
        val media = pendingMediaMutation
        if (media != null) {
            pendingMediaMutation = null
            beginFlightLocked()
            media()
            return
        }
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
            return
        }
        val speed = pendingPlaybackSpeed
        if (speed != null) {
            pendingPlaybackSpeed = null
            beginFlightLocked()
            executePlaybackSpeed(speed)
            return
        }
        if (pendingVolumeIntent.applyVolume) {
            val level = pendingVolumeIntent.level
            pendingVolumeIntent = pendingVolumeIntent.copy(applyVolume = false)
            beginFlightLocked()
            executeVolume(level)
            return
        }
        if (pendingVolumeIntent.applyMute) {
            val muted = pendingVolumeIntent.muted
            pendingVolumeIntent = pendingVolumeIntent.copy(applyMute = false)
            beginFlightLocked()
            executeMute(muted)
            return
        }
        if (pendingCaptionIntent.selectTracks) {
            pendingCaptionIntent = pendingCaptionIntent.copy(selectTracks = false)
            beginFlightLocked()
            executeCaptionTracks()
            return
        }
        if (pendingCaptionIntent.applyStyle) {
            pendingCaptionIntent = pendingCaptionIntent.copy(applyStyle = false)
            beginFlightLocked()
            executeCaptionStyle()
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

/** Floor for Cast / local playback-rate taps (matches player speed sheet). */
internal const val CAST_PLAYBACK_SPEED_MIN = 0.5f

/** Ceiling for Cast / local playback-rate taps (matches player speed sheet + hold-boost). */
internal const val CAST_PLAYBACK_SPEED_MAX = 2f
