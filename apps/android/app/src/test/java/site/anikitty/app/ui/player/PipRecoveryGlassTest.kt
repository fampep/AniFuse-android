// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipRecoveryGlassTest {
    @Test
    fun pipRecoveryVisibleOnlyInPipWithoutErrorOrCastSheet() {
        assertFalse(
            pipRecoveryVisible(
                inPip = false,
                castScreenUp = false,
                error = null,
                ready = false,
                buffering = false,
                recoveryNote = null,
                refreshingSources = false,
            ),
        )
        assertFalse(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = "Stream failed",
                ready = false,
                buffering = true,
                recoveryNote = "Switching source",
                refreshingSources = true,
            ),
        )
        assertFalse(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = true,
                error = null,
                ready = false,
                buffering = true,
                recoveryNote = null,
                refreshingSources = true,
            ),
        )
        assertTrue(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = null,
                ready = false,
                buffering = false,
                recoveryNote = null,
                refreshingSources = false,
            ),
        )
        assertTrue(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = null,
                ready = true,
                buffering = true,
                recoveryNote = null,
                refreshingSources = false,
            ),
        )
        assertTrue(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = null,
                ready = true,
                buffering = false,
                recoveryNote = "Switching source",
                refreshingSources = false,
            ),
        )
        assertTrue(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = null,
                ready = true,
                buffering = false,
                recoveryNote = null,
                refreshingSources = true,
            ),
        )
        assertFalse(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = null,
                ready = true,
                buffering = false,
                recoveryNote = null,
                refreshingSources = false,
            ),
        )
        // ENDED in PiP is not a cold load — hide the spinner.
        assertFalse(
            pipRecoveryVisible(
                inPip = true,
                castScreenUp = false,
                error = null,
                ready = false,
                buffering = false,
                recoveryNote = null,
                refreshingSources = false,
                playbackEnded = true,
            ),
        )
    }

    @Test
    fun pipRecoveryLabelTruthTable() {
        assertEquals(
            "Loading",
            pipRecoveryLabel(
                ready = false,
                buffering = false,
                recoveryNote = null,
                refreshingSources = false,
            ),
        )
        assertEquals(
            "Buffering",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = null,
                refreshingSources = false,
            ),
        )
        assertEquals(
            "Switching source",
            pipRecoveryLabel(
                ready = true,
                buffering = false,
                recoveryNote = "Switching source",
                refreshingSources = false,
            ),
        )
        assertEquals(
            "Switching source",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = "Switching source · cdn.example",
                refreshingSources = true,
            ),
        )
        assertEquals(
            "Looking for a fresh stream…",
            pipRecoveryLabel(
                ready = true,
                buffering = false,
                recoveryNote = null,
                refreshingSources = true,
            ),
        )
        assertEquals(
            "Holding for CDN",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = "Holding for CDN",
                refreshingSources = true,
            ),
        )
        assertEquals(
            "",
            pipRecoveryLabel(
                ready = false,
                buffering = false,
                recoveryNote = null,
                refreshingSources = false,
                playbackEnded = true,
            ),
        )
        assertEquals(
            "Buffering",
            pipRecoveryHeldLabel(
                visible = false,
                nextLabel = "Loading",
                held = "Buffering",
            ),
        )
        assertEquals(
            "Switching source",
            pipRecoveryHeldLabel(
                visible = true,
                nextLabel = "Switching source",
                held = "Buffering",
            ),
        )
    }

    @Test
    fun pipRecoveryLabelMirrorsTheaterRebufferAndFailover() {
        val glass = PlayerBufferingGlassInput(
            recoveryNote = null,
            isCasting = false,
            castPending = false,
            castSeekArmedAt = 0L,
            phoneSeekArmedAt = 1_000L,
            nowMs = 1_000L + PHONE_SEEK_STALL_GRACE_MS - 50L,
            playingOffline = false,
            offlineRetried = false,
            shadowLeaveReady = false,
            shadowStandbyReady = true,
            phoneTrickleStallAgeMs = -1L,
            castTrickleStallAgeMs = -1L,
            sourceIndex = 0,
            playlistSize = 1,
        )
        assertEquals(
            "Catching up…",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = null,
                refreshingSources = false,
                bufferingGlass = glass,
            ),
        )
        assertEquals(
            "Switching soon",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = null,
                refreshingSources = false,
                bufferingGlass = glass.copy(
                    phoneSeekArmedAt = 0L,
                    nowMs = 90_000L,
                    phoneTrickleStallAgeMs = SHADOW_STALL_MS - 300L,
                ),
            ),
        )
        assertEquals(
            "Offline · stall",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = "Offline · stall",
                refreshingSources = false,
                bufferingGlass = glass,
            ),
        )
        assertEquals(
            "Looking for a fresh stream…",
            pipRecoveryLabel(
                ready = true,
                buffering = false,
                recoveryNote = null,
                refreshingSources = true,
                failoverMode = PlayerFailoverMode.ColdResolve,
                failoverHostHint = null,
            ),
        )
        assertEquals(
            "Switching to standby · cdn.example",
            pipRecoveryLabel(
                ready = true,
                buffering = false,
                recoveryNote = null,
                refreshingSources = true,
                failoverMode = PlayerFailoverMode.ShadowInstant,
                failoverHostHint = "cdn.example",
            ),
        )
        val castSettleBuffering = glass.copy(
            isCasting = true,
            phoneTrickleStallAgeMs = -1L,
            castTrickleStallAgeMs = 200L,
            refreshingSources = false,
            settleAfterResolve = true,
        )
        assertEquals(
            "Looking for a fresh stream…",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = null,
                refreshingSources = false,
                bufferingGlass = castSettleBuffering,
            ),
        )
        assertEquals(
            "Switching to standby · cdn.example",
            pipRecoveryLabel(
                ready = true,
                buffering = true,
                recoveryNote = null,
                refreshingSources = false,
                bufferingGlass = castSettleBuffering.copy(
                    failoverMode = PlayerFailoverMode.ShadowInstant,
                    failoverHostHint = "cdn.example",
                ),
            ),
        )
    }
}