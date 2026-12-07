// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary

class HomeV2Test {
    private fun show(id: Int, format: String? = "TV", episodes: Int? = 12) = AnimeSummary(
        id = id,
        title = "Show $id",
        coverImageUrl = null,
        episodes = episodes,
        format = format,
        averageScore = null,
    )

    @Test
    fun airingTodayKeepsOnlyTheNext24HoursSoonestFirst() {
        val now = 1_000_000L
        val slots = listOf(
            AiringSlot(show(1), episode = 5, airingAtEpochSec = now + 7_200),
            AiringSlot(show(2), episode = 9, airingAtEpochSec = now - 60), // already aired
            AiringSlot(show(3), episode = 2, airingAtEpochSec = now + 600),
            AiringSlot(show(4), episode = 1, airingAtEpochSec = now + 90_000), // tomorrow
            AiringSlot(show(1), episode = 6, airingAtEpochSec = now + 9_000), // same show again
        )
        val today = homeAiringToday(slots, now)
        assertEquals(listOf(3, 1), today.map { it.anime.id })
        assertEquals(5, today.last().episode)
    }

    @Test
    fun posterShapeLineIsFormatAndEpisodeCount() {
        assertEquals("TV · 24 eps", homePosterShapeLine(show(1, "TV", 24)))
        // A single-episode film shows just its format.
        assertTrue(homePosterShapeLine(show(2, "MOVIE", 1))?.contains("eps") == false)
        assertNull(homePosterShapeLine(show(3, format = null, episodes = null)))
    }

    @Test
    fun phoneContinueCardsShowAboutOneAndAHalf() {
        val phone = homeAdaptiveFor(360.dp)
        assertTrue(phone.continueWidth in 168.dp..220.dp)
        assertTrue(phone.heroHeight in 190.dp..260.dp)
    }
}
