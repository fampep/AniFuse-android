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
    }
}