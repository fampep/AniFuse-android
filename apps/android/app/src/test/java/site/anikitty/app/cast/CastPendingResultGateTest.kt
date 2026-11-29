// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastPendingResultGateTest {
    private class Harness {
        var clock = 0L
        val seeks = mutableListOf<Long>()
        val playWhenReady = mutableListOf<Boolean>()
        val speeds = mutableListOf<Float>()
        val mediaMutations = mutableListOf<String>()
        val captionTracks = mutableListOf<String>()
        val captionStyles = mutableListOf<String>()
        private val timers = mutableMapOf<Long, Long>()

        val gate = CastPendingResultGate(
            executeSeek = { seeks += it },
            executePlayWhenReady = { playWhenReady += it },
            executePlaybackSpeed = { speeds += it },
            executeCaptionTracks = { captionTracks += "tracks" },
            executeCaptionStyle = { captionStyles += "style" },
            armSettleTimer = { token, delayMs -> timers[token] = clock + delayMs },
            cancelSettleTimer = { token -> timers.remove(token) },
            nowMs = { clock },
            settleBudgetMs = 550L,
            minSettleMs = 120L,
        )

        fun advanceTo(ms: Long) {
            clock = ms
            val due = timers.filter { it.value <= clock }.keys.toList()
            due.forEach { token ->
                timers.remove(token)
                gate.markSettled(token)
            }
        }
    }

    @Test
    fun firstSeekFiresImmediatelyAndBlocksSecond() {
        val h = Harness()
        h.gate.seekTo(10_000L)
        assertEquals(listOf(10_000L), h.seeks)
        assertTrue(h.gate.isBusy)

        h.gate.seekTo(20_000L)
        h.gate.seekTo(30_000L)
        assertEquals(listOf(10_000L), h.seeks)
        assertEquals(30_000L, h.gate.queuedSeekMs)

        h.advanceTo(550L)
        assertEquals(listOf(10_000L, 30_000L), h.seeks)
        assertNull(h.gate.queuedSeekMs)
        assertTrue(h.gate.isBusy)
    }

    @Test
    fun rapidPausePlayCoalescesToFinalPlayWhenReady() {
        val h = Harness()
        h.gate.setPlayWhenReady(false)
        assertEquals(listOf(false), h.playWhenReady)
        assertTrue(h.gate.isBusy)

        // ExoPlayer #5053: pause then play while the first PendingResult is live.
        h.gate.setPlayWhenReady(true)
        h.gate.setPlayWhenReady(false)
        h.gate.setPlayWhenReady(true)
        assertEquals(listOf(false), h.playWhenReady)
        assertTrue(h.gate.hasQueuedPlayWhenReady)

        h.advanceTo(550L)
        assertEquals(listOf(false, true), h.playWhenReady)
    }

    @Test
    fun seekThenPlayWhenReadyFlushInOrderAfterSettle() {
        val h = Harness()
        h.gate.seekTo(90_000L)
        h.gate.setPlayWhenReady(true)
        assertEquals(listOf(90_000L), h.seeks)
        assertTrue(h.playWhenReady.isEmpty())
        assertTrue(h.gate.hasQueuedPlayWhenReady)

        h.advanceTo(550L)
        assertEquals(listOf(true), h.playWhenReady)
        assertTrue(h.gate.isBusy)

        h.advanceTo(1_100L)
        assertFalse(h.gate.isBusy)
        assertFalse(h.gate.hasQueuedPlayWhenReady)
    }

    @Test
    fun remoteStatusBeforeMinSettleDoesNotUnlock() {
        val h = Harness()
        h.gate.setPlayWhenReady(false)
        h.clock = 50L
        h.gate.onRemoteStatusTick()
        assertTrue(h.gate.isBusy)
        assertEquals(listOf(false), h.playWhenReady)

        h.gate.setPlayWhenReady(true)
        assertEquals(listOf(false), h.playWhenReady)

        h.clock = 150L
        h.gate.onRemoteStatusTick()
        assertEquals(listOf(false, true), h.playWhenReady)
    }

    @Test
    fun resetDropsBusyAndQueuedWork() {
        val h = Harness()
        h.gate.seekTo(1_000L)
        h.gate.seekTo(2_000L)
        h.gate.setPlayWhenReady(false)
        h.gate.setPlaybackSpeed(1.5f)
        h.gate.runMediaMutation { h.mediaMutations += "stale" }
        h.gate.requestCaptionUpdate(selectTracks = true, applyStyle = true)
        h.gate.reset()
        assertFalse(h.gate.isBusy)
        assertNull(h.gate.queuedSeekMs)
        assertFalse(h.gate.hasQueuedPlayWhenReady)
        assertNull(h.gate.queuedPlaybackSpeed)
        assertFalse(h.gate.hasQueuedMediaMutation)
        assertFalse(h.gate.hasQueuedCaptionTracks)
        assertFalse(h.gate.hasQueuedCaptionStyle)
        assertTrue(h.gate.queuedCaptionIntent.isEmpty)

        h.gate.seekTo(3_000L)
        assertEquals(listOf(1_000L, 3_000L), h.seeks)
        assertTrue(h.mediaMutations.isEmpty())
        assertTrue(h.captionTracks.isEmpty())
        assertTrue(h.captionStyles.isEmpty())
    }

    @Test
    fun staleSettleTokenIsIgnored() {
        val h = Harness()
        h.gate.seekTo(5_000L)
        h.gate.markSettled(token = 0L) // wrong token
        assertTrue(h.gate.isBusy)
        assertEquals(listOf(5_000L), h.seeks)

        h.advanceTo(550L)
        assertFalse(h.gate.isBusy)
    }

    @Test
    fun firstSpeedFiresImmediatelyAndCoalescesRapidTaps() {
        val h = Harness()
        h.gate.setPlaybackSpeed(1.25f)
        assertEquals(listOf(1.25f), h.speeds)
        assertTrue(h.gate.isBusy)

        h.gate.setPlaybackSpeed(1.5f)
        h.gate.setPlaybackSpeed(1.75f)
        h.gate.setPlaybackSpeed(2f)
        assertEquals(listOf(1.25f), h.speeds)
        assertEquals(2f, h.gate.queuedPlaybackSpeed)

        h.advanceTo(550L)
        assertEquals(listOf(1.25f, 2f), h.speeds)
        assertNull(h.gate.queuedPlaybackSpeed)
        assertTrue(h.gate.isBusy)
    }

    @Test
    fun speedQueuedBehindSeekAndPlayWhenReadyFlushesLast() {
        val h = Harness()
        h.gate.seekTo(40_000L)
        h.gate.setPlayWhenReady(true)
        h.gate.setPlaybackSpeed(1.5f)
        assertEquals(listOf(40_000L), h.seeks)
        assertTrue(h.playWhenReady.isEmpty())
        assertTrue(h.speeds.isEmpty())
        assertEquals(1.5f, h.gate.queuedPlaybackSpeed)

        h.advanceTo(550L)
        assertEquals(listOf(true), h.playWhenReady)
        assertTrue(h.speeds.isEmpty())

        h.advanceTo(1_100L)
        assertEquals(listOf(1.5f), h.speeds)
        assertTrue(h.gate.isBusy)

        h.advanceTo(1_650L)
        assertFalse(h.gate.isBusy)
        assertNull(h.gate.queuedPlaybackSpeed)
    }

    @Test
    fun speedDuringBusySeekDoesNotRacePendingResult() {
        val h = Harness()
        h.gate.seekTo(12_000L)
        h.gate.setPlaybackSpeed(0.75f)
        h.gate.setPlaybackSpeed(1.25f)
        assertEquals(listOf(12_000L), h.seeks)
        assertTrue(h.speeds.isEmpty())
        assertEquals(1.25f, h.gate.queuedPlaybackSpeed)

        h.advanceTo(550L)
        assertEquals(listOf(1.25f), h.speeds)
    }

    @Test
    fun playbackSpeedIsClampedToCastBounds() {
        val h = Harness()
        h.gate.setPlaybackSpeed(0.01f)
        assertEquals(listOf(CAST_PLAYBACK_SPEED_MIN), h.speeds)

        h.advanceTo(550L)
        h.gate.setPlaybackSpeed(9f)
        assertEquals(listOf(CAST_PLAYBACK_SPEED_MIN, CAST_PLAYBACK_SPEED_MAX), h.speeds)
    }

    @Test
    fun firstMediaMutationFiresImmediatelyAndCoalescesLatest() {
        val h = Harness()
        h.gate.runMediaMutation { h.mediaMutations += "720p" }
        assertEquals(listOf("720p"), h.mediaMutations)
        assertTrue(h.gate.isBusy)

        // Mid-cast quality / source / caption SoftReplace while PendingResult live.
        h.gate.runMediaMutation { h.mediaMutations += "1080p" }
        h.gate.runMediaMutation { h.mediaMutations += "source-b" }
        h.gate.runMediaMutation { h.mediaMutations += "captions" }
        assertEquals(listOf("720p"), h.mediaMutations)
        assertTrue(h.gate.hasQueuedMediaMutation)

        h.advanceTo(550L)
        assertEquals(listOf("720p", "captions"), h.mediaMutations)
        assertFalse(h.gate.hasQueuedMediaMutation)
        assertTrue(h.gate.isBusy)
    }

    @Test
    fun mediaMutationQueuedBehindSeekFlushesFirstThenTransport() {
        val h = Harness()
        h.gate.seekTo(8_000L)
        h.gate.runMediaMutation { h.mediaMutations += "replace" }
        h.gate.setPlayWhenReady(true)
        h.gate.setPlaybackSpeed(1.25f)
        assertEquals(listOf(8_000L), h.seeks)
        assertTrue(h.mediaMutations.isEmpty())
        assertTrue(h.gate.hasQueuedMediaMutation)

        h.advanceTo(550L)
        assertEquals(listOf("replace"), h.mediaMutations)
        assertTrue(h.playWhenReady.isEmpty())
        assertTrue(h.speeds.isEmpty())

        h.advanceTo(1_100L)
        assertEquals(listOf(true), h.playWhenReady)
        assertTrue(h.speeds.isEmpty())

        h.advanceTo(1_650L)
        assertEquals(listOf(1.25f), h.speeds)
        assertTrue(h.gate.isBusy)

        h.advanceTo(2_200L)
        assertFalse(h.gate.isBusy)
    }

    @Test
    fun mediaMutationDuringBusySpeedDoesNotRacePendingResult() {
        val h = Harness()
        h.gate.setPlaybackSpeed(1.5f)
        h.gate.runMediaMutation { h.mediaMutations += "quality" }
        h.gate.runMediaMutation { h.mediaMutations += "quality-final" }
        assertEquals(listOf(1.5f), h.speeds)
        assertTrue(h.mediaMutations.isEmpty())
        assertTrue(h.gate.hasQueuedMediaMutation)

        h.advanceTo(550L)
        assertEquals(listOf("quality-final"), h.mediaMutations)
        assertTrue(h.speeds.size == 1)
    }

    @Test
    fun nestedSeekInsideMediaMutationQueuesAfterFlight() {
        val h = Harness()
        h.gate.runMediaMutation {
            h.mediaMutations += "soft-replace"
            // Same-thread reentrant: SoftReplace stamps playhead via the gate.
            h.gate.seekTo(42_000L)
            h.gate.setPlayWhenReady(true)
        }
        assertEquals(listOf("soft-replace"), h.mediaMutations)
        assertEquals(42_000L, h.gate.queuedSeekMs)
        assertTrue(h.gate.hasQueuedPlayWhenReady)
        assertTrue(h.seeks.isEmpty())
        assertTrue(h.playWhenReady.isEmpty())

        h.advanceTo(550L)
        assertEquals(listOf(42_000L), h.seeks)
        assertTrue(h.playWhenReady.isEmpty())

        h.advanceTo(1_100L)
        assertEquals(listOf(true), h.playWhenReady)
    }

    @Test
    fun firstCaptionTracksFiresImmediatelyAndQueuesStyle() {
        val h = Harness()
        h.gate.requestCaptionUpdate(selectTracks = true, applyStyle = true)
        assertEquals(listOf("tracks"), h.captionTracks)
        assertTrue(h.captionStyles.isEmpty())
        assertTrue(h.gate.isBusy)
        assertTrue(h.gate.hasQueuedCaptionStyle)
        assertFalse(h.gate.hasQueuedCaptionTracks)

        h.advanceTo(550L)
        assertEquals(listOf("style"), h.captionStyles)
        assertTrue(h.gate.isBusy)
        assertTrue(h.gate.queuedCaptionIntent.isEmpty)

        h.advanceTo(1_100L)
        assertFalse(h.gate.isBusy)
    }

    @Test
    fun rapidCaptionTapsCoalesceTrackAndStyleIntent() {
        val h = Harness()
        h.gate.requestCaptionUpdate(selectTracks = true, applyStyle = false)
        assertEquals(listOf("tracks"), h.captionTracks)

        // SoftReplace + chrome while track PendingResult is live.
        h.gate.requestCaptionUpdate(selectTracks = true, applyStyle = true)
        h.gate.requestCaptionUpdate(selectTracks = false, applyStyle = true)
        assertEquals(listOf("tracks"), h.captionTracks)
        assertTrue(h.captionStyles.isEmpty())
        assertTrue(h.gate.hasQueuedCaptionTracks)
        assertTrue(h.gate.hasQueuedCaptionStyle)

        h.advanceTo(550L)
        assertEquals(listOf("tracks", "tracks"), h.captionTracks)
        assertTrue(h.captionStyles.isEmpty())
        assertTrue(h.gate.hasQueuedCaptionStyle)

        h.advanceTo(1_100L)
        assertEquals(listOf("style"), h.captionStyles)
        assertFalse(h.gate.hasQueuedCaptionTracks)
        assertFalse(h.gate.hasQueuedCaptionStyle)
    }

    @Test
    fun captionUpdateQueuedBehindMediaDoesNotRaceSoftReplace() {
        val h = Harness()
        h.gate.runMediaMutation {
            h.mediaMutations += "soft-replace"
            // Nested: SoftReplace must not stamp setActiveMediaTracks live.
            h.gate.requestCaptionUpdate(selectTracks = true, applyStyle = true)
        }
        assertEquals(listOf("soft-replace"), h.mediaMutations)
        assertTrue(h.captionTracks.isEmpty())
        assertTrue(h.captionStyles.isEmpty())
        assertTrue(h.gate.hasQueuedCaptionTracks)
        assertTrue(h.gate.hasQueuedCaptionStyle)

        h.advanceTo(550L)
        assertEquals(listOf("tracks"), h.captionTracks)
        assertTrue(h.captionStyles.isEmpty())

        h.advanceTo(1_100L)
        assertEquals(listOf("style"), h.captionStyles)
    }

    @Test
    fun captionFlushesAfterSpeedInDispatchOrder() {
        val h = Harness()
        h.gate.setPlaybackSpeed(1.25f)
        h.gate.requestCaptionUpdate(selectTracks = true, applyStyle = true)
        assertEquals(listOf(1.25f), h.speeds)
        assertTrue(h.captionTracks.isEmpty())
        assertTrue(h.gate.hasQueuedCaptionTracks)

        h.advanceTo(550L)
        assertEquals(listOf("tracks"), h.captionTracks)
        assertTrue(h.captionStyles.isEmpty())

        h.advanceTo(1_100L)
        assertEquals(listOf("style"), h.captionStyles)
    }

    @Test
    fun emptyCaptionRequestIsNoOp() {
        val h = Harness()
        h.gate.requestCaptionUpdate(selectTracks = false, applyStyle = false)
        assertFalse(h.gate.isBusy)
        assertTrue(h.captionTracks.isEmpty())
        assertTrue(h.captionStyles.isEmpty())
        assertTrue(h.gate.queuedCaptionIntent.isEmpty)
    }
}
