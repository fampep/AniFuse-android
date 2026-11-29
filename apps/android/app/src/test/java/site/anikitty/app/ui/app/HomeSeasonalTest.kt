// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class HomeSeasonalTest {
    @Test
    fun recentSeasonsWalkBackwardFromFall() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 29)
        }
        val picks = recentHomeSeasons(3, cal)
        assertEquals(
            listOf(
                HomeSeasonPick("FALL", 2026),
                HomeSeasonPick("SUMMER", 2026),
                HomeSeasonPick("SPRING", 2026),
            ),
            picks,
        )
    }

    @Test
    fun winterRollsYearBackToFall() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 10)
        }
        val picks = recentHomeSeasons(2, cal)
        assertEquals(HomeSeasonPick("WINTER", 2026), picks[0])
        assertEquals(HomeSeasonPick("FALL", 2025), picks[1])
    }

    @Test
    fun subCountPrefersLatestThenReleasedThenNextAiring() {
        assertEquals(
            8,
            seasonalSubCount(
                animeId = 1,
                nextAiringEpisode = 9,
                totalEpisodes = 12,
                status = "RELEASING",
                latestSub = 8,
                released = 7,
            ),
        )
        assertEquals(
            7,
            seasonalSubCount(
                animeId = 1,
                nextAiringEpisode = 9,
                totalEpisodes = 12,
                status = "RELEASING",
                latestSub = null,
                released = 7,
            ),
        )
        assertEquals(
            8,
            seasonalSubCount(
                animeId = 1,
                nextAiringEpisode = 9,
                totalEpisodes = 12,
                status = "RELEASING",
                latestSub = null,
                released = null,
            ),
        )
    }

    @Test
    fun dubCountOnlyWhenFeedReports() {
        assertEquals(3, seasonalDubCount(3))
        assertNull(seasonalDubCount(null))
        assertNull(seasonalDubCount(0))
    }
}
