// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RebufferGlassTest {

    @Test
    fun rebufferGlassGraceReturnsNull() {
        assertNull(
            rebufferGlassLabel(
                stallAgeMs = 500L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = true,
            ),
        )
    }

    @Test
    fun rebufferGlassIdleReturnsNull() {
        assertNull(
            rebufferGlassLabel(
                stallAgeMs = -1L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
            ),
        )
    }

    @Test
    fun rebufferGlassEarlyStallIsBuffering() {
        assertEquals(
            "Buffering",
            rebufferGlassLabel(
                stallAgeMs = 400L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
            ),
        )
        assertEquals(
            "Buffering",
            rebufferGlassLabel(
                stallAgeMs = SHADOW_STALL_MS - 1_001L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
            ),
        )
    }

    @Test
    fun rebufferGlassLastSecondIsSwitchingSoon() {
        assertEquals(
            "Switching soon",
            rebufferGlassLabel(
                stallAgeMs = SHADOW_STALL_MS - 1_000L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
            ),
        )
        assertEquals(
            "Switching soon",
            rebufferGlassLabel(
                stallAgeMs = SHADOW_STALL_MS - 500L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
            ),
        )
    }

    @Test
    fun rebufferGlassPastBudgetStillSwitchingSoon() {
        assertEquals(
            "Switching soon",
            rebufferGlassLabel(
                stallAgeMs = SHADOW_STALL_MS + 200L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
            ),
        )
    }

    @Test
    fun offlineHoldWithoutLeaveKeepsBufferingNotSwitchingSoon() {
        assertEquals(
            "Buffering",
            rebufferGlassLabel(
                stallAgeMs = COLD_STALL_MS - 500L,
                budgetMs = COLD_STALL_MS,
                seekGrace = false,
                switchingAllowed = false,
            ),
        )
        assertFalse(
            rebufferGlassSwitchingAllowed(
                offlineHold = true,
                offlineRetried = false,
                shadowLeaveReady = true,
            ),
        )
        assertFalse(
            rebufferGlassSwitchingAllowed(
                offlineHold = true,
                offlineRetried = true,
                shadowLeaveReady = false,
            ),
        )
        assertTrue(
            rebufferGlassSwitchingAllowed(
                offlineHold = true,
                offlineRetried = true,
                shadowLeaveReady = true,
            ),
        )
        assertTrue(
            rebufferGlassSwitchingAllowed(
                offlineHold = false,
                offlineRetried = false,
                shadowLeaveReady = false,
            ),
        )
        assertEquals(
            "Switching soon",
            rebufferGlassLabel(
                stallAgeMs = SHADOW_STALL_MS - 500L,
                budgetMs = SHADOW_STALL_MS,
                seekGrace = false,
                switchingAllowed = true,
            ),
        )
    }

    @Test
    fun foldPhoneTrickleStallAgeMs() {
        assertEquals(-1L, foldPhoneTrickleStallAgeMs(stalled = false, stallSince = 5_000L, nowMs = 6_000L))
        assertEquals(-1L, foldPhoneTrickleStallAgeMs(stalled = true, stallSince = 0L, nowMs = 6_000L))
        assertEquals(400L, foldPhoneTrickleStallAgeMs(stalled = true, stallSince = 5_000L, nowMs = 5_400L))
        assertEquals(400L, foldCastTrickleStallAgeMs(stalled = true, stallSince = 5_000L, nowMs = 5_400L))
    }

    @Test
    fun castRebufferGlassUsesCastBudgetAndAlwaysSwitchingSoon() {
        assertEquals(
            "Buffering",
            castRebufferGlassLabel(
                stallAgeMs = 500L,
                budgetMs = CAST_STALL_MS,
                seekGrace = false,
            ),
        )
        assertEquals(
            "Switching soon",
            castRebufferGlassLabel(
                stallAgeMs = CAST_STALL_MS - 500L,
                budgetMs = CAST_STALL_MS,
                seekGrace = false,
            ),
        )
        assertNull(
            castRebufferGlassLabel(
                stallAgeMs = 500L,
                budgetMs = CAST_STALL_MS,
                seekGrace = true,
            ),
        )
    }
}