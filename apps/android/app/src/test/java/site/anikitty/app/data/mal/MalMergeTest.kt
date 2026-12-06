// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MalMergeTest {
    private fun mal(watched: Int, status: String?, score: Int, at: Long) =
        MalListEntry(1, "Show", status, watched, score, updatedAtMs = at)

    @Test
    fun higherProgressWinsEitherWay() {
        val up = malMergeChange(3, "CURRENT", 0, localUpdatedAtMs = 1_000, mal(7, "watching", 0, at = 500))!!
        assertEquals(7, up.episodes)
        // Local ahead: MAL never lowers it, even when MAL is newer.
        val keep = malMergeChange(9, "CURRENT", 0, 1_000, mal(4, "watching", 0, at = 5_000))
        assertNull(keep)
    }

    @Test
    fun newerEditWinsStatusAndScore() {
        val malNewer = malMergeChange(5, "CURRENT", 60, 1_000, mal(5, "on_hold", 9, at = 2_000))!!
        assertEquals("PAUSED", malNewer.status)
        assertEquals(90, malNewer.score)
        val localNewer = malMergeChange(5, "CURRENT", 60, 3_000, mal(5, "on_hold", 9, at = 2_000))
        assertNull(localNewer)
    }

    @Test
    fun nothingIsClearedSilently() {
        // MAL has no score / unknown status: local values stay.
        assertNull(malMergeChange(5, "COMPLETED", 80, 1_000, mal(5, null, 0, at = 9_000)))
        // Local empty: MAL fills the gap regardless of time.
        val fill = malMergeChange(0, null, null, 9_000, mal(2, "plan_to_watch", 7, at = 1_000))!!
        assertEquals("PLANNING", fill.status)
        assertEquals(70, fill.score)
        assertEquals(2, fill.episodes)
    }

    @Test
    fun aheadOnProgressAlsoTakesStatus() {
        val c = malMergeChange(3, "CURRENT", 0, 9_000, mal(12, "completed", 0, at = 1_000))!!
        assertEquals("COMPLETED", c.status)
    }

    @Test
    fun importRuleStaysConservative() {
        // The old one-way import never lets MAL overwrite a set local status or score.
        assertNull(malImportChange(5, "CURRENT", 60, mal(5, "dropped", 9, at = Long.MAX_VALUE - 1)))
    }

    @Test
    fun parsesMalTimestamps() {
        assertEquals(1_510_429_882_000L, parseMalTime("2017-11-11T19:51:22+00:00"))
        assertEquals(0L, parseMalTime(null))
        assertEquals(0L, parseMalTime("nope"))
    }
}
