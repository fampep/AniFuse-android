// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryResetTest {
    @Test
    fun noResetOnTheAccountChangesNothing() {
        val d = decideHistoryReset(localFloorMs = 0L, remoteResetMs = 0L, syncedBefore = true)
        assertEquals(0L, d.floorMs)
        assertFalse(d.wipeLocal)
    }

    @Test
    fun aNewerResetWipesAPhoneThatHasSyncedBefore() {
        val d = decideHistoryReset(localFloorMs = 100L, remoteResetMs = 500L, syncedBefore = true)
        assertEquals(500L, d.floorMs)
        assertTrue(d.wipeLocal)
    }

    @Test
    fun aNewerResetNeverWipesAPhoneThatIsJustSigningIn() {
        val d = decideHistoryReset(localFloorMs = 0L, remoteResetMs = 500L, syncedBefore = false)
        assertEquals(500L, d.floorMs)
        assertFalse(d.wipeLocal)
    }

    @Test
    fun anOlderOrEqualResetIsIgnored() {
        assertEquals(500L, decideHistoryReset(500L, 500L, true).floorMs)
        assertFalse(decideHistoryReset(500L, 500L, true).wipeLocal)
        assertEquals(500L, decideHistoryReset(500L, 200L, true).floorMs)
        assertFalse(decideHistoryReset(500L, 200L, true).wipeLocal)
    }

    @Test
    fun onlyRowsChangedAfterTheResetSurvive() {
        assertFalse(rowSurvivesReset(updatedAtMs = 500L, floorMs = 500L))
        assertFalse(rowSurvivesReset(updatedAtMs = 499L, floorMs = 500L))
        assertTrue(rowSurvivesReset(updatedAtMs = 501L, floorMs = 500L))
        assertTrue(rowSurvivesReset(updatedAtMs = 1L, floorMs = 0L))
    }

    @Test
    fun aNewResetIsAlwaysAfterTheLastOneEvenWithAFastClock() {
        assertEquals(1_000L, nextResetTime(nowMs = 1_000L, floorMs = 400L))
        assertEquals(2_001L, nextResetTime(nowMs = 1_000L, floorMs = 2_000L))
        assertEquals(1L, nextResetTime(nowMs = 0L, floorMs = 0L))
    }
}
