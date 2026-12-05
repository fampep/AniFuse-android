// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStageTest {
    @Test
    fun televisionAlwaysOpensTheater() {
        assertTrue(playerOpensInTheater(television = true, savedTheater = false))
        assertTrue(playerOpensInTheater(television = true, savedTheater = true))
    }

    @Test
    fun phoneFollowsSavedTheaterPreference() {
        assertFalse(playerOpensInTheater(television = false, savedTheater = false))
        assertTrue(playerOpensInTheater(television = false, savedTheater = true))
    }

    @Test
    fun orientationMatchesStage() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            playerRequestedOrientation(television = true, theater = true),
        )
        // Phone watch page rotates too; sideways it splits video | page.
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR,
            playerRequestedOrientation(television = false, theater = false),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR,
            playerRequestedOrientation(television = false, theater = true),
        )
    }

    @Test
    fun leavingTheaterClosesOnlyOnTelevision() {
        assertTrue(leavingTheaterClosesPlayer(television = true))
        assertFalse(leavingTheaterClosesPlayer(television = false))
    }

    @Test
    fun menuGateClaimsASingleTarget() {
        val gate = MenuFocusGate()
        assertTrue(gate.claim())
        assertFalse(gate.claim())
    }

    @Test
    fun castingKeepsThePhoneWatchPage() {
        // Starting a Cast session must not drop the phone into fullscreen.
        assertTrue(phoneWatchPageVisible(television = false, theater = false, inPip = false, casting = true))
        assertTrue(phoneWatchPageVisible(television = false, theater = false, inPip = false, casting = false))
        assertFalse(phoneWatchPageVisible(television = false, theater = true, inPip = false, casting = true))
        assertFalse(phoneWatchPageVisible(television = true, theater = true, inPip = false, casting = true))
        assertFalse(phoneWatchPageVisible(television = false, theater = false, inPip = true, casting = true))
        assertFalse(playerOpensInTheater(television = false, savedTheater = false))
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR,
            playerRequestedOrientation(television = false, theater = false),
        )
    }

    @Test
    fun sidewaysPhoneSplitsTheWatchPage() {
        assertTrue(watchPageSplit(widthDp = 915, heightDp = 412))
        assertFalse(watchPageSplit(widthDp = 412, heightDp = 915))
        // A small window (split screen) stays stacked.
        assertFalse(watchPageSplit(widthDp = 500, heightDp = 300))
    }

    @Test
    fun splitVideoLeavesRoomForTheDock() {
        val w = watchSplitVideoWidthDp(widthDp = 915, heightDp = 412)
        assertTrue(w <= (915 * 0.55f).toInt())
        assertTrue(w * 9 / 16 + WATCH_SPLIT_RESERVED_DP <= 412)
        assertEquals((1200 * 0.55f).toInt(), watchSplitVideoWidthDp(widthDp = 1200, heightDp = 900))
    }
}
