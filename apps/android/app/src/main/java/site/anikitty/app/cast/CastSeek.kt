// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player

/**
 * Clamp a seek so Chromecast (and local) never snap to 0 when duration is
 * still unknown — TIME_UNSET / 0 must not collapse the upper bound.
 *
 * Skip Intro and scrub both call this so cast seeks land on the marker, not
 * the start of the stream.
 */
fun safeSeekTarget(positionMs: Long, playerDurationMs: Long, knownDurationMs: Long): Long {
    val limit = when {
        playerDurationMs > 0L -> playerDurationMs
        knownDurationMs > 0L -> knownDurationMs
        else -> Long.MAX_VALUE
    }
    return positionMs.coerceIn(0L, limit)
}

/**
 * Seek [player], routing this session's CastPlayer through the single-flight
 * PendingResult gate so rapid transport taps cannot overlap Cast SDK results.
 */
fun seekPlayerCastAware(
    player: Player?,
    helper: CastSessionHelper?,
    positionMs: Long,
) {
    if (player == null) return
    if (helper?.seekIfCastPlayer(player, positionMs) == true) return
    player.seekTo(positionMs)
}

/** Play/pause [player], routing CastPlayer through the PendingResult gate. */
fun setPlayWhenReadyCastAware(
    player: Player?,
    helper: CastSessionHelper?,
    playWhenReady: Boolean,
) {
    if (player == null) return
    if (helper?.setPlayWhenReadyIfCastPlayer(player, playWhenReady) == true) return
    player.playWhenReady = playWhenReady
}

/**
 * Playback rate for [player], routing CastPlayer through the PendingResult gate
 * so speed taps cannot race seek / playWhenReady on the Cast SDK.
 */
fun setPlaybackParametersCastAware(
    player: Player?,
    helper: CastSessionHelper?,
    parameters: PlaybackParameters,
) {
    if (player == null) return
    if (helper?.setPlaybackParametersIfCastPlayer(player, parameters) == true) return
    player.playbackParameters = parameters
}

fun playPlayerCastAware(player: Player?, helper: CastSessionHelper?) {
    setPlayWhenReadyCastAware(player, helper, playWhenReady = true)
}

fun pausePlayerCastAware(player: Player?, helper: CastSessionHelper?) {
    setPlayWhenReadyCastAware(player, helper, playWhenReady = false)
}

/**
 * Run a CastPlayer media-queue mutation through the session PendingResult gate
 * when [helper] owns the cast session. Local-only callers ignore [helper].
 */
fun runMediaMutationCastAware(
    helper: CastSessionHelper?,
    mutation: () -> Unit,
) {
    if (helper != null) {
        helper.runGatedMediaMutation(mutation)
        return
    }
    mutation()
}

/**
 * Enqueue Cast caption track select and/or text-track style through the
 * session PendingResult gate. Local-only callers are no-ops (phone Exo uses
 * TrackSelector + CaptionStyleCompat instead).
 */
fun runCaptionUpdateCastAware(
    helper: CastSessionHelper?,
    selectTracks: Boolean = false,
    applyStyle: Boolean = false,
) {
    helper?.runGatedCaptionUpdate(
        selectTracks = selectTracks,
        applyStyle = applyStyle,
    )
}

/**
 * Enqueue Cast session volume and/or mute through the PendingResult gate.
 * Local-only callers are no-ops (phone stream uses AudioManager instead).
 */
fun runVolumeUpdateCastAware(
    helper: CastSessionHelper?,
    applyVolume: Boolean = false,
    level: Float = 0f,
    applyMute: Boolean = false,
    muted: Boolean = false,
) {
    helper?.runGatedVolumeUpdate(
        applyVolume = applyVolume,
        level = level,
        applyMute = applyMute,
        muted = muted,
    )
}
