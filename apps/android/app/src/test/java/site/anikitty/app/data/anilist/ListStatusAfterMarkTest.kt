// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import org.junit.Assert.assertEquals
import org.junit.Test

class ListStatusAfterMarkTest {
    @Test
    fun lastEpisodeCompletes() {
        assertEquals("COMPLETED", listStatusAfterMark("CURRENT", 12, 12))
        assertEquals("COMPLETED", listStatusAfterMark(null, 1, 1))
    }

    @Test
    fun markBringsPlannedPausedDroppedBackToWatching() {
        listOf(null, "PLANNING", "PAUSED", "DROPPED").forEach {
            assertEquals("CURRENT", listStatusAfterMark(it, 3, 12))
        }
    }

    @Test
    fun repeatingAndCompletedAreKept() {
        assertEquals("REPEATING", listStatusAfterMark("REPEATING", 12, 12))
        assertEquals("COMPLETED", listStatusAfterMark("COMPLETED", 2, 12))
        assertEquals("CURRENT", listStatusAfterMark("CURRENT", 2, null))
    }

    @Test
    fun zeroEpisodeChangesNothing() {
        assertEquals("PLANNING", listStatusAfterMark("PLANNING", 0, 12))
    }
}
