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
        private val timers = mutableMapOf<Long, Long>()

        val gate = CastPendingResultGate(
            executeSeek = { seeks += it },
            executePlayWhenReady = { playWhenReady += it },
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
        h.gate.reset()
        assertFalse(h.gate.isBusy)
        assertNull(h.gate.queuedSeekMs)
        assertFalse(h.gate.hasQueuedPlayWhenReady)

        h.gate.seekTo(3_000L)
        assertEquals(listOf(1_000L, 3_000L), h.seeks)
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
}
