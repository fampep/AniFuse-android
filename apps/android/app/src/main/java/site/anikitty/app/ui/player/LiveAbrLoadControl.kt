// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

/**
 * Live [AbrLoadControlMs] targets for Media3 1.5. Mid-episode Wi‑Fi ↔ cell
 * flips call [rebind] without tearing down ExoPlayer.
 *
 * Must implement the **Parameters / PlayerId** LoadControl entry points —
 * Media3 1.5's deprecated overloads throw [IllegalStateException] by default
 * ("onTracksSelected not implemented"), which surfaces as an unexpected
 * runtime error and blocks playback entirely.
 */
@UnstableApi
internal class LiveAbrLoadControl(
    private val targets: AtomicReference<AbrLoadControlMs>,
) : LoadControl {
    private val allocator = DefaultAllocator(/* trimOnReset = */ true, C.DEFAULT_BUFFER_SEGMENT_SIZE)
    private var targetBufferBytes = DefaultLoadControl.DEFAULT_MIN_BUFFER_SIZE
    private var isLoading = false

    fun rebind(profile: AbrLoadControlMs) {
        requireAbrLoadControlValid(profile)
        targets.set(profile)
    }

    fun snapshot(): AbrLoadControlMs = targets.get()

    override fun onPrepared(playerId: PlayerId) {
        reset(/* trimAllocator = */ false)
    }

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<ExoTrackSelection?>,
    ) {
        targetBufferBytes = calculateTargetBufferBytes(trackSelections)
        allocator.setTargetBufferSize(targetBufferBytes)
    }

    override fun onStopped(playerId: PlayerId) {
        reset(/* trimAllocator = */ true)
    }

    override fun onReleased(playerId: PlayerId) {
        reset(/* trimAllocator = */ true)
    }

    override fun getAllocator() = allocator

    override fun getBackBufferDurationUs(playerId: PlayerId): Long =
        targets.get().backBufferMs * 1_000L

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean = true

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val profile = targets.get()
        val targetUs = profile.maxBufferMs * 1_000L
        val minUs = profile.minBufferMs * 1_000L
        val buffered = parameters.bufferedDurationUs
        val targetReached = buffered >= targetUs
        val underMin = buffered < minUs
        isLoading = underMin || (!targetReached && isLoading)
        return isLoading
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
        val profile = targets.get()
        val needMs = if (parameters.rebuffering) {
            profile.bufferForPlaybackAfterRebufferMs
        } else {
            profile.bufferForPlaybackMs
        }
        return parameters.bufferedDurationUs >= needMs * 1_000L
    }

    private fun calculateTargetBufferBytes(
        trackSelections: Array<ExoTrackSelection?>,
    ): Int {
        var target = 0
        for (selection in trackSelections) {
            if (selection == null) continue
            target += when (selection.trackGroup.type) {
                C.TRACK_TYPE_VIDEO -> DefaultLoadControl.DEFAULT_VIDEO_BUFFER_SIZE
                C.TRACK_TYPE_AUDIO -> DefaultLoadControl.DEFAULT_AUDIO_BUFFER_SIZE
                C.TRACK_TYPE_TEXT -> DefaultLoadControl.DEFAULT_TEXT_BUFFER_SIZE
                C.TRACK_TYPE_METADATA -> DefaultLoadControl.DEFAULT_METADATA_BUFFER_SIZE
                C.TRACK_TYPE_CAMERA_MOTION -> DefaultLoadControl.DEFAULT_CAMERA_MOTION_BUFFER_SIZE
                C.TRACK_TYPE_IMAGE -> DefaultLoadControl.DEFAULT_IMAGE_BUFFER_SIZE
                C.TRACK_TYPE_DEFAULT -> DefaultLoadControl.DEFAULT_MUXED_BUFFER_SIZE
                else -> DefaultLoadControl.DEFAULT_MIN_BUFFER_SIZE
            }
        }
        return max(DefaultLoadControl.DEFAULT_MIN_BUFFER_SIZE, target)
    }

    private fun reset(trimAllocator: Boolean) {
        targetBufferBytes = DefaultLoadControl.DEFAULT_MIN_BUFFER_SIZE
        isLoading = false
        if (trimAllocator) {
            allocator.reset()
        } else {
            allocator.setTargetBufferSize(targetBufferBytes)
        }
    }
}
