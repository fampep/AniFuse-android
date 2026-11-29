// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.skip.SkipInterval
import site.anikitty.app.data.skip.SkipTimes

class CastAwayBingeTest {
    private val intro = SkipTimes(
        intro = SkipInterval(10.0, 100.0),
        outro = SkipInterval(1200.0, 1320.0),
    )

    @Test
    fun autoSkipIntroSeeksPastOpening() {
        val action = castAwayTickDecision(
            positionMs = 15_000L,
            durationMs = 1_440_000L,
            skipTimes = intro,
            hasNext = true,
            autoSkip = true,
            autoNext = true,
            nextTriggered = false,
            lastAutoSkippedKey = null,
            warmedNext = true,
            creditsArmed = true,
            captionsWarmed = true,
        )
        assertTrue(action is CastAwayTickAction.SeekSkip)
        assertEquals("intro", (action as CastAwayTickAction.SeekSkip).kind)
        assertEquals(100_000L, action.endMs)
    }

    @Test
    fun creditsWithAutoNextQueuesEpisodeNotSeek() {
        val action = castAwayTickDecision(
            positionMs = 1_210_000L,
            durationMs = 1_440_000L,
            skipTimes = intro,
            hasNext = true,
            autoSkip = true,
            autoNext = true,
            nextTriggered = false,
            lastAutoSkippedKey = null,
            warmedNext = true,
            creditsArmed = true,
            captionsWarmed = true,
        )
        assertEquals(CastAwayTickAction.AdvanceNext, action)
    }

    @Test
    fun creditsWithoutAutoNextStillSoftSkipsWhenAutoSkipOn() {
        val action = castAwayTickDecision(
            positionMs = 1_210_000L,
            durationMs = 1_440_000L,
            skipTimes = intro,
            hasNext = true,
            autoSkip = true,
            autoNext = false,
            nextTriggered = false,
            lastAutoSkippedKey = null,
            warmedNext = true,
            creditsArmed = true,
            captionsWarmed = true,
        )
        assertTrue(action is CastAwayTickAction.SeekSkip)
        assertEquals("credits", (action as CastAwayTickAction.SeekSkip).kind)
    }

    @Test
    fun nearEndWithoutMarkersStillAdvances() {
        val action = castAwayTickDecision(
            positionMs = 1_430_000L,
            durationMs = 1_440_000L,
            skipTimes = SkipTimes(),
            hasNext = true,
            autoSkip = false,
            autoNext = true,
            nextTriggered = false,
            lastAutoSkippedKey = null,
            warmedNext = true,
            creditsArmed = true,
            captionsWarmed = true,
        )
        assertEquals(CastAwayTickAction.AdvanceNext, action)
    }

    @Test
    fun skipChipAndNextVisibility() {
        assertTrue(castAwayShowSkipChip("intro"))
        assertTrue(castAwayShowSkipChip("credits"))
        assertFalse(castAwayShowSkipChip(null))
        assertTrue(castAwayShowNext(isMovie = false, hasNext = true, queueBusy = false))
        assertFalse(castAwayShowNext(isMovie = true, hasNext = true, queueBusy = false))
        assertFalse(castAwayShowNext(isMovie = false, hasNext = true, queueBusy = true))
    }
}
