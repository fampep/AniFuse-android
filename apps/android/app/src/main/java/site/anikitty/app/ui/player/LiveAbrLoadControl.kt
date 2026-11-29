// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator
import java.util.concurrent.atomic.AtomicReference

/**
 * Live [AbrLoadControlMs] targets for Media3 1.5. Mid-episode Wi‑Fi ↔ cell
 * flips call [rebind] without tearing down ExoPlayer — build-once
 * DefaultLoadControl kept metered buffers on Wi‑Fi (and vice versa).
 */
@UnstableApi
internal class LiveAbrLoadControl(
    private val targets: AtomicReference<AbrLoadControlMs>,
) : LoadControl {
    private val allocator = DefaultAllocator(/* trimOnReset = */ true, C.DEFAULT_BUFFER_SEGMENT_SIZE)
    private var targetBufferBytes = DefaultLoadControl.DEFAULT_TARGET_BUFFER_BYTES
    private var isLoading = false

    fun rebind(profile: AbrLoadControlMs) {
        requireAbrLoadControlValid(profile)
        targets.set(profile)
    }

    fun snapshot(): AbrLoadControlMs = targets.get()

    override fun onPrepared() {
        reset(/* trimAllocator = */ false)
    }

    override fun onTracksSelected(
        timeline: Timeline,
        mediaPeriodId: MediaSource.MediaPeriodId,
        renderers: Array<Renderer>,
        trackGroups: TrackGroupArray,
        trackSelections: Array<ExoTrackSelection?>,
    ) {
        targetBufferBytes = calculateTargetBufferBytes(renderers, trackSelections)
        allocator.setTargetBufferSize(targetBufferBytes)
    }

    override fun onStopped() {
        reset(/* trimAllocator = */ true)
    }

    override fun onReleased() {
        reset(/* trimAllocator = */ true)
    }

    override fun getAllocator() = allocator

    override fun getBackBufferDurationUs(): Long =
        targets.get().backBufferMs * 1_000L

    override fun retainBackBufferFromKeyframe(): Boolean = true

    override fun shouldContinueLoading(
        playbackPositionUs: Long,
        bufferedDurationUs: Long,
        playbackSpeed: Float,
    ): Boolean {
        val profile = targets.get()
        val targetUs = profile.maxBufferMs * 1_000L
        val minUs = profile.minBufferMs * 1_000L
        val targetReached = bufferedDurationUs >= targetUs
        val underMin = bufferedDurationUs < minUs
        isLoading = underMin || (!targetReached && isLoading)
        return isLoading
    }

    override fun shouldStartPlayback(
        timeline: Timeline,
        mediaPeriodId: MediaSource.MediaPeriodId,
        bufferedDurationUs: Long,
        playbackSpeed: Float,
        rebuffering: Boolean,
        targetLiveOffsetUs: Long,
    ): Boolean {
        val profile = targets.get()
        val needMs = if (rebuffering) {
            profile.bufferForPlaybackAfterRebufferMs
        } else {
            profile.bufferForPlaybackMs
        }
        return bufferedDurationUs >= needMs * 1_000L
    }

    private fun calculateTargetBufferBytes(
        renderers: Array<Renderer>,
        trackSelections: Array<ExoTrackSelection?>,
    ): Int {
        var target = 0
        for (i in renderers.indices) {
            if (trackSelections.getOrNull(i) != null) {
                target += when (renderers[i].trackType) {
                    C.TRACK_TYPE_VIDEO -> DefaultLoadControl.DEFAULT_VIDEO_BUFFER_SIZE
                    C.TRACK_TYPE_AUDIO -> DefaultLoadControl.DEFAULT_AUDIO_BUFFER_SIZE
                    C.TRACK_TYPE_TEXT -> DefaultLoadControl.DEFAULT_TEXT_BUFFER_SIZE
                    C.TRACK_TYPE_METADATA -> DefaultLoadControl.DEFAULT_METADATA_BUFFER_SIZE
                    C.TRACK_TYPE_CAMERA_MOTION -> DefaultLoadControl.DEFAULT_CAMERA_MOTION_BUFFER_SIZE
                    C.TRACK_TYPE_IMAGE -> DefaultLoadControl.DEFAULT_IMAGE_BUFFER_SIZE
                    else -> DefaultLoadControl.DEFAULT_MUXED_BUFFER_SIZE
                }
            }
        }
        return target.coerceAtLeast(DefaultLoadControl.DEFAULT_TARGET_BUFFER_BYTES)
    }

    private fun reset(trimAllocator: Boolean) {
        targetBufferBytes = DefaultLoadControl.DEFAULT_TARGET_BUFFER_BYTES
        isLoading = false
        if (trimAllocator) {
            allocator.reset()
        } else {
            allocator.setTargetBufferSize(targetBufferBytes)
        }
    }
}
