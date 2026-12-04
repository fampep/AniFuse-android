// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class UpcomingPageTest {

    private fun anime(
        id: Int,
        title: String = "Show $id",
        format: String? = "TV",
        episodes: Int? = 12,
        season: String? = "WINTER",
        seasonYear: Int? = 2027,
        score: Int? = null,
    ) = AnimeSummary(
        id = id,
        title = title,
        coverImageUrl = null,
        episodes = episodes,
        format = format,
        averageScore = score,
        status = "NOT_YET_RELEASED",
        season = season,
        seasonYear = seasonYear,
    )

    @Test
    fun groupsByMonthInFirstSeenOrder() {
        val groups = groupUpcoming(
            listOf(
                anime(1) to "Mar 4",
                anime(2) to "Mar 18",
                anime(3) to "Apr 2",
                anime(4) to "Soon",
            )
        )

        assertEquals(listOf("March", "April", "Date to be announced"), groups.map { it.first })
        assertEquals(2, groups[0].second.size)
        assertEquals(1, groups[1].second.size)
        assertEquals(1, groups[2].second.size)
    }

    @Test
    fun keepsUnknownLabelsTogether() {
        val groups = groupUpcoming(
            listOf(
                anime(1) to "Soon",
                anime(2) to "",
                anime(3) to "TBA",
            )
        )

        assertEquals(2, groups.size)
        assertEquals(2, groups[0].second.size)
        assertEquals(1, groups[1].second.size)
    }

    @Test
    fun emptyInputHasNoGroups() {
        assertTrue(groupUpcoming(emptyList()).isEmpty())
    }

    @Test
    fun metaLineReadsLikeACard() {
        assertEquals(
            "TV · 12 episodes · WINTER 2027 · ★ 8.2",
            upcomingMetaLine(anime(1, score = 82)),
        )
        assertEquals("TV", upcomingMetaLine(anime(2, episodes = 0, season = null, seasonYear = null)))
    }
}
