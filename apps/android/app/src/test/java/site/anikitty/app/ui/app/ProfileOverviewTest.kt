// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.local.WatchHistoryEntity

class ProfileOverviewTest {
    private fun entry(status: String?, episode: Int = 3, score: Int? = null) = WatchHistoryEntity(
        anilistId = 1,
        title = "Show",
        coverImageUrl = null,
        episode = episode,
        positionMs = 0L,
        durationMs = 0L,
        updatedAtEpochMs = 0L,
        listStatus = status,
        listScore = score,
    )

    @Test
    fun genreSharesSumToAboutOneHundredAndScaleToTheLeader() {
        val shares = profileGenreShares(listOf("Action" to 60, "Drama" to 30, "Comedy" to 10))
        assertEquals(listOf("Action", "Drama", "Comedy"), shares.map { it.name })
        assertEquals(listOf(60, 30, 10), shares.map { it.percent })
        assertEquals(1f, shares.first().ratio, 0.0001f)
        assertEquals(0.5f, shares[1].ratio, 0.0001f)
    }

    @Test
    fun genreSharesDropZeroCountsAndCapAtSix() {
        val many = (1..9).map { "G$it" to (10 - it) } + ("Empty" to 0)
        val shares = profileGenreShares(many)
        assertEquals(6, shares.size)
        assertTrue(shares.none { it.name == "Empty" })
        assertTrue(profileGenreShares(emptyList()).isEmpty())
    }

    @Test
    fun meanScoreIgnoresUnscoredShows() {
        val history = listOf(entry("COMPLETED", score = 80), entry("COMPLETED", score = 90), entry("CURRENT", score = null))
        assertEquals("8.5", profileMeanScore(history))
        assertNull(profileMeanScore(listOf(entry("CURRENT"))))
        assertNull(profileMeanScore(emptyList()))
    }

    @Test
    fun activityLineNamesTheStatus() {
        assertEquals("Completed · EP 12", profileActivityLine(entry("COMPLETED", episode = 12)))
        assertEquals("Watching EP 3", profileActivityLine(entry("CURRENT")))
        assertEquals("Watching EP 3", profileActivityLine(entry(null)))
        assertEquals("Planned", profileActivityLine(entry("PLANNING")))
        assertEquals("Dropped at EP 5", profileActivityLine(entry("DROPPED", episode = 5)))
    }
}
