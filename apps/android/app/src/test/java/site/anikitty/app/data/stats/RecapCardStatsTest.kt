// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class RecapCardStatsTest {
    private fun recap(minutes: Long, episodes: Int, titles: Int, completed: Int, days: Int, streak: Int) = YearRecap(
        year = 2026, episodes = episodes, minutes = minutes, titles = titles, completed = completed,
        activeDays = days, longestStreak = streak, months = List(12) { 0 }, busiestMonth = null,
        busiestDay = null, busiestDayEpisodes = 0, top = emptyList(), genres = emptyList(),
    )

    @Test
    fun keepsOnlyRealNumbers() {
        val full = recapCardStats(recap(minutes = 6_000, episodes = 240, titles = 18, completed = 9, days = 120, streak = 14))
        assertEquals(
            listOf("100" to "hours watched", "240" to "episodes", "18" to "titles", "9" to "finished", "14" to "day streak", "120" to "active days"),
            full,
        )
        val small = recapCardStats(recap(minutes = 24, episodes = 1, titles = 1, completed = 0, days = 1, streak = 1))
        assertEquals(listOf("24" to "minutes watched", "1" to "episode", "1" to "title", "1" to "active days"), small)
    }
}
