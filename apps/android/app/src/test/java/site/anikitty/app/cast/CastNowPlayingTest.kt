// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CastNowPlayingTest {
    @Test
    fun miniBarHidesWhileTheaterIsOpen() {
        assertTrue(castMiniBarVisible(hasSnapshot = true, playerOpen = false))
        assertFalse(castMiniBarVisible(hasSnapshot = true, playerOpen = true))
        assertFalse(castMiniBarVisible(hasSnapshot = false, playerOpen = false))
    }

    @Test
    fun episodeLineOmitsEpForMovies() {
        assertEquals("Casting", castMiniEpisodeLine(isMovie = true, episode = 1, buffering = false))
        assertEquals("Buffering", castMiniEpisodeLine(isMovie = true, episode = 1, buffering = true))
        assertEquals("Casting · EP 7", castMiniEpisodeLine(isMovie = false, episode = 7, buffering = false))
        assertEquals("Buffering · EP 7", castMiniEpisodeLine(isMovie = false, episode = 7, buffering = true))
    }

    @Test
    fun progressAndSeekClampToDuration() {
        assertEquals(0f, castMiniProgressFraction(0L, 0L), 0.001f)
        assertEquals(0.5f, castMiniProgressFraction(5_000L, 10_000L), 0.001f)
        assertEquals(1f, castMiniProgressFraction(20_000L, 10_000L), 0.001f)
        assertEquals(0L, castMiniSeekTarget(500L, 10_000L, -10_000L))
        assertEquals(10_000L, castMiniSeekTarget(9_500L, 10_000L, 10_000L))
        assertEquals(15_000L, castMiniSeekTarget(5_000L, 0L, 10_000L))
    }
}
