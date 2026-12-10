// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.media3.ui.AspectRatioFrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSpeedAndGesturesTest {
    @Test
    fun speedLabelKeepsTwoDecimals() {
        assertEquals("1×", speedLabel(1f))
        assertEquals("2×", speedLabel(2f))
        assertEquals("1.25×", speedLabel(1.25f))
        assertEquals("1.5×", speedLabel(1.5f))
        assertEquals("0.75×", speedLabel(0.75f))
        assertEquals("0.25×", speedLabel(0.25f))
    }

    @Test
    fun quietBadgeHidesWhenIdle() {
        assertNull(playerQuietBadge(1f, 0, 0L))
        assertEquals("1.5×", playerQuietBadge(1.5f, 0, 0L))
        assertEquals("1.5× · Sleep 14:32", playerQuietBadge(1.5f, 30, 14 * 60_000L + 32_000L))
    }

    @Test
    fun fineStepsSnapAndClamp() {
        assertEquals(1.05f, stepSpeed(1f, up = true), 0.001f)
        assertEquals(0.95f, stepSpeed(1f, up = false), 0.001f)
        assertEquals(1.3f, stepSpeed(1.27f, up = true), 0.001f)
        assertEquals(PLAYER_SPEED_MAX, stepSpeed(3f, up = true), 0.001f)
        assertEquals(PLAYER_SPEED_MIN, stepSpeed(0.25f, up = false), 0.001f)
        assertEquals(1.5f, snapSpeed(1.512f), 0.001f)
        assertEquals(PLAYER_SPEED_MAX, snapSpeed(9f), 0.001f)
    }

    @Test
    fun presetsCoverTheRange() {
        assertEquals(PLAYER_SPEED_MIN, PLAYER_SPEED_PRESETS.first(), 0.001f)
        assertEquals(PLAYER_SPEED_MAX, PLAYER_SPEED_PRESETS.last(), 0.001f)
        assertTrue(1f in PLAYER_SPEED_PRESETS)
    }

    @Test
    fun speedMoodWords() {
        assertEquals("Normal", speedMood(1f))
        assertEquals("Slower", speedMood(0.5f))
        assertEquals("Faster", speedMood(1.5f))
        assertEquals("Rewatch pace", speedMood(2.5f))
    }

    @Test
    fun pinchSpreadsToFillAndSqueezesToFit() {
        val fit = AspectRatioFrameLayout.RESIZE_MODE_FIT
        val zoom = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        assertEquals(zoom, pinchResizeMode(fit, 200f, 300f))
        assertEquals(fit, pinchResizeMode(zoom, 300f, 200f))
        // Jitter keeps the mode.
        assertEquals(fit, pinchResizeMode(fit, 200f, 210f))
        assertEquals(zoom, pinchResizeMode(zoom, 0f, 300f))
    }

    @Test
    fun autoSkipSplitsIntrosAndCredits() {
        assertTrue(autoSkipFor("recap", intros = false, credits = false))
        assertTrue(autoSkipFor("intro", intros = true, credits = false))
        assertFalse(autoSkipFor("intro", intros = false, credits = true))
        assertTrue(autoSkipFor("credits", intros = false, credits = true))
        assertTrue(autoSkipFor("preview", intros = false, credits = true))
        assertFalse(autoSkipFor("credits", intros = true, credits = false))
        assertFalse(autoSkipFor("unknown", intros = true, credits = true))
    }
}
