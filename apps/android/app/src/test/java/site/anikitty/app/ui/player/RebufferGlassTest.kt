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
    fun offlineRebufferGlassNotePaintsBeforeTrip() {
        assertNull(
            offlineRebufferGlassNote(
                offlineHold = false,
                offlineRetried = false,
                shadowLeaveReady = true,
                stallAgeMs = 500L,
                budgetMs = COLD_STALL_MS,
            ),
        )
        assertNull(
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = false,
                shadowLeaveReady = true,
                stallAgeMs = -1L,
                budgetMs = SHADOW_STALL_MS,
            ),
        )
        assertEquals(
            "Offline · retry",
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = false,
                shadowLeaveReady = true,
                stallAgeMs = 400L,
                budgetMs = SHADOW_STALL_MS,
            ),
        )
        assertEquals(
            "Offline · retry",
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = false,
                shadowLeaveReady = false,
                stallAgeMs = COLD_STALL_MS - 2_000L,
                budgetMs = COLD_STALL_MS,
            ),
        )
        assertEquals(
            "Switching source",
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = true,
                shadowLeaveReady = true,
                stallAgeMs = SHADOW_STALL_MS - 2_000L,
                budgetMs = SHADOW_STALL_MS,
            ),
        )
        assertEquals(
            "Switching source",
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = true,
                shadowLeaveReady = true,
                stallAgeMs = SHADOW_STALL_MS - 500L,
                budgetMs = SHADOW_STALL_MS,
            ),
        )
        assertEquals(
            "Offline · stall",
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = true,
                shadowLeaveReady = false,
                stallAgeMs = 1_000L,
                budgetMs = COLD_STALL_MS,
            ),
        )
        assertEquals(
            "Offline · warming standby",
            offlineRebufferGlassNote(
                offlineHold = true,
                offlineRetried = true,
                shadowLeaveReady = false,
                stallAgeMs = 1_000L,
                budgetMs = COLD_STALL_MS,
                progressiveStandbyArming = true,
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
    fun castFailDeferGlassNoteMirrorsColdResolveCopy() {
        assertNull(
            castFailDeferGlassNote(
                refreshingSources = false,
                settleAfterResolve = false,
            ),
        )
        assertEquals(
            "Looking for a fresh stream…",
            castFailDeferGlassNote(
                refreshingSources = true,
                settleAfterResolve = false,
            ),
        )
        assertEquals(
            "Looking for a fresh stream…",
            castFailDeferGlassNote(
                refreshingSources = false,
                settleAfterResolve = true,
            ),
        )
        assertEquals(
            "Fresh stream · skipping cdn.example",
            castFailDeferGlassNote(
                refreshingSources = true,
                settleAfterResolve = false,
                failoverHostHint = "cdn.example",
            ),
        )
        assertEquals(
            "Switching to standby",
            castFailDeferGlassNote(
                refreshingSources = true,
                settleAfterResolve = false,
                failoverMode = PlayerFailoverMode.ShadowInstant,
            ),
        )
        assertEquals(
            "Switching to standby · edge.example",
            castFailDeferGlassNote(
                refreshingSources = false,
                settleAfterResolve = true,
                failoverHostHint = "edge.example",
                failoverMode = PlayerFailoverMode.ShadowInstant,
            ),
        )
    }

    @Test
    fun phoneFailDeferGlassNoteWinsOverGenericRebufferDuringRefresh() {
        val phoneMidRefresh = PlayerBufferingGlassInput(
            recoveryNote = null,
            isCasting = false,
            castPending = false,
            castSeekArmedAt = 0L,
            phoneSeekArmedAt = 0L,
            nowMs = 50_000L,
            playingOffline = false,
            offlineRetried = false,
            shadowLeaveReady = false,
            shadowStandbyReady = true,
            phoneTrickleStallAgeMs = SHADOW_STALL_MS - 500L,
            castTrickleStallAgeMs = -1L,
            sourceIndex = 0,
            playlistSize = 1,
            refreshingSources = true,
            settleAfterResolve = false,
            failoverMode = PlayerFailoverMode.ShadowInstant,
            failoverHostHint = "edge.example",
        )
        assertEquals(
            "Switching to standby · edge.example",
            playerBufferingGlassLabel(phoneMidRefresh),
        )
        val phoneColdResolve = phoneMidRefresh.copy(
            failoverMode = PlayerFailoverMode.ColdResolve,
            failoverHostHint = null,
            phoneTrickleStallAgeMs = SHADOW_STALL_MS - 400L,
        )
        assertEquals("Looking for a fresh stream…", playerBufferingGlassLabel(phoneColdResolve))
        val phoneSettle = phoneMidRefresh.copy(
            refreshingSources = false,
            settleAfterResolve = true,
            failoverMode = null,
            failoverHostHint = null,
        )
        assertEquals("Looking for a fresh stream…", playerBufferingGlassLabel(phoneSettle))
        val phoneSeekGrace = phoneMidRefresh.copy(
            phoneSeekArmedAt = 10_000L,
            nowMs = 10_000L + PHONE_SEEK_STALL_GRACE_MS - 50L,
        )
        assertEquals("Catching up…", playerBufferingGlassLabel(phoneSeekGrace))
    }

    @Test
    fun castFailDeferGlassNoteWinsOverGenericCastBuffering() {
        val castSettle = PlayerBufferingGlassInput(
            recoveryNote = null,
            isCasting = true,
            castPending = false,
            castSeekArmedAt = 0L,
            phoneSeekArmedAt = 0L,
            nowMs = 50_000L,
            playingOffline = false,
            offlineRetried = false,
            shadowLeaveReady = false,
            shadowStandbyReady = true,
            phoneTrickleStallAgeMs = -1L,
            castTrickleStallAgeMs = 500L,
            sourceIndex = 0,
            playlistSize = 1,
            refreshingSources = false,
            settleAfterResolve = true,
            failoverHostHint = null,
        )
        assertEquals("Looking for a fresh stream…", playerBufferingGlassLabel(castSettle))
        val castShadowMidRefresh = castSettle.copy(
            refreshingSources = true,
            settleAfterResolve = false,
            failoverMode = PlayerFailoverMode.ShadowInstant,
            failoverHostHint = "edge.example",
        )
        assertEquals(
            "Switching to standby · edge.example",
            playerBufferingGlassLabel(castShadowMidRefresh),
        )
        val castRefresh = castSettle.copy(
            refreshingSources = true,
            settleAfterResolve = false,
            castTrickleStallAgeMs = CAST_STALL_MS - 400L,
        )
        assertEquals("Looking for a fresh stream…", playerBufferingGlassLabel(castRefresh))
        val castSeekGrace = castSettle.copy(
            castPending = true,
            settleAfterResolve = true,
        )
        assertEquals("Catching up…", playerBufferingGlassLabel(castSeekGrace))
        val castWithRecovery = castSettle.copy(recoveryNote = "Offline · retry")
        assertEquals("Offline · retry", playerBufferingGlassLabel(castWithRecovery))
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

    @Test
    fun playerBufferingGlassParitySeekGraceAndSwitchingSoon() {
        val seekArmed = 10_000L
        val nowInsideGrace = seekArmed + PHONE_SEEK_STALL_GRACE_MS - 100L
        val phoneGrace = PlayerBufferingGlassInput(
            recoveryNote = null,
            isCasting = false,
            castPending = false,
            castSeekArmedAt = 0L,
            phoneSeekArmedAt = seekArmed,
            nowMs = nowInsideGrace,
            playingOffline = false,
            offlineRetried = false,
            shadowLeaveReady = false,
            shadowStandbyReady = true,
            phoneTrickleStallAgeMs = SHADOW_STALL_MS - 200L,
            castTrickleStallAgeMs = -1L,
            sourceIndex = 0,
            playlistSize = 1,
        )
        assertEquals("Catching up…", playerBufferingGlassLabel(phoneGrace))
        val phoneSwitch = phoneGrace.copy(
            phoneSeekArmedAt = 0L,
            nowMs = 50_000L,
            phoneTrickleStallAgeMs = SHADOW_STALL_MS - 500L,
        )
        assertEquals("Switching soon", playerBufferingGlassLabel(phoneSwitch))
        val offlineHold = phoneSwitch.copy(
            playingOffline = true,
            offlineRetried = false,
            phoneTrickleStallAgeMs = COLD_STALL_MS - 500L,
        )
        assertEquals("Offline · retry", playerBufferingGlassLabel(offlineHold))
        assertEquals(
            "Offline · retry",
            playerBufferingGlassLabel(offlineHold.copy(recoveryNote = "Offline · retry")),
        )
        val offlineLeaveSoon = phoneSwitch.copy(
            playingOffline = true,
            offlineRetried = true,
            shadowLeaveReady = true,
            phoneTrickleStallAgeMs = SHADOW_STALL_MS - 400L,
        )
        assertEquals("Switching source", playerBufferingGlassLabel(offlineLeaveSoon))
        val offlineLeaveEarly = offlineLeaveSoon.copy(
            phoneTrickleStallAgeMs = SHADOW_STALL_MS - 2_000L,
        )
        assertEquals("Switching source", playerBufferingGlassLabel(offlineLeaveEarly))
        val offlineWarmingStandby = phoneSwitch.copy(
            playingOffline = true,
            offlineRetried = true,
            shadowLeaveReady = false,
            phoneTrickleStallAgeMs = COLD_STALL_MS - 2_000L,
            progressiveStandbyArming = true,
        )
        assertEquals("Offline · warming standby", playerBufferingGlassLabel(offlineWarmingStandby))
        val castSwitch = PlayerBufferingGlassInput(
            recoveryNote = null,
            isCasting = true,
            castPending = false,
            castSeekArmedAt = 0L,
            phoneSeekArmedAt = 0L,
            nowMs = 60_000L,
            playingOffline = false,
            offlineRetried = false,
            shadowLeaveReady = false,
            shadowStandbyReady = true,
            phoneTrickleStallAgeMs = -1L,
            castTrickleStallAgeMs = CAST_STALL_MS - 400L,
            sourceIndex = 1,
            playlistSize = 3,
        )
        assertEquals("Switching soon", playerBufferingGlassLabel(castSwitch))
        assertEquals(
            "Buffering",
            playerBufferingGlassLabel(castSwitch.copy(castTrickleStallAgeMs = 200L)),
        )
        assertEquals(
            "Buffering · Source 2 of 3",
            playerBufferingGlassLabel(
                castSwitch.copy(
                    castTrickleStallAgeMs = -1L,
                    phoneSeekArmedAt = 0L,
                ),
            ),
        )
    }
}