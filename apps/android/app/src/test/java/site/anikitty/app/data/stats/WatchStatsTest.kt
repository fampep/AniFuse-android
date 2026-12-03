// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.local.WatchHistoryEntity
import java.time.LocalDate
import java.time.ZoneOffset

class WatchStatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 2)
    private val now = today.atTime(12, 0).toInstant(zone).toEpochMilli()

    private fun entry(
        id: Int,
        title: String,
        episode: Int,
        updatedDay: LocalDate,
        status: String? = "CURRENT",
    ) = WatchHistoryEntity(
        anilistId = id,
        title = title,
        coverImageUrl = null,
        episode = episode,
        positionMs = 0L,
        durationMs = 24 * 60_000L,
        updatedAtEpochMs = updatedDay.atTime(20, 0).toInstant(zone).toEpochMilli(),
        listStatus = status,
    )

    @Test
    fun totalsAndStatusCountsComeFromHistory() {
        val stats = computeWatchStats(
            listOf(
                entry(1, "A", 10, today),
                entry(2, "B", 5, today.minusDays(1), status = "COMPLETED"),
            ),
            nowMs = now,
            zone = zone,
        )
        assertEquals(2, stats.shows)
        assertEquals(15, stats.episodes)
        assertEquals(360L, stats.minutes)
        assertEquals(1, stats.watching)
        assertEquals(1, stats.completed)
        assertEquals("A", stats.topShows.first().title)
    }

    @Test
    fun streakCountsConsecutiveDaysEndingToday() {
        val history = (0L..2L).map { offset ->
            entry(offset.toInt(), "Show $offset", 1, today.minusDays(offset))
        }
        assertEquals(3, computeWatchStats(history, now, zone).streakDays)
    }

    @Test
    fun emptyHistoryIsAllZero() {
        val stats = computeWatchStats(emptyList(), now, zone)
        assertEquals(0, stats.shows)
        assertEquals(0, stats.episodes)
        assertTrue(stats.topShows.isEmpty())
        assertEquals(ACTIVITY_DAYS, stats.activity.size)
    }
}
