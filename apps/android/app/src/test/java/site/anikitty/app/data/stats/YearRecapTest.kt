// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.local.WatchEventEntity
import site.anikitty.app.data.local.WatchHistoryEntity
import java.time.LocalDate
import java.time.ZoneOffset

class YearRecapTest {
    private val zone = ZoneOffset.UTC

    private fun ev(id: Int, ep: Int, day: LocalDate, minutes: Int = 0) =
        WatchEventEntity(anilistId = id, episode = ep, watchedAtEpochMs = day.atTime(21, 0).toInstant(zone).toEpochMilli(), minutes = minutes)

    private fun show(id: Int, title: String, genres: String?, completed: LocalDate? = null) = WatchHistoryEntity(
        anilistId = id,
        title = title,
        coverImageUrl = null,
        episode = 1,
        positionMs = 0L,
        durationMs = 0L,
        updatedAtEpochMs = 0L,
        genres = genres,
        durationMinutes = 20,
        completedAtEpochMs = completed?.atStartOfDay()?.toInstant(zone)?.toEpochMilli(),
    )

    @Test
    fun countsOnlyThisYearAndDeduplicatesRemarks() {
        val d = LocalDate.of(2026, 3, 1)
        val events = listOf(
            ev(1, 1, d, minutes = 24),
            ev(1, 1, d), // re-marked the same day
            ev(1, 2, d.plusDays(1)),
            ev(2, 1, d.plusDays(2)),
            ev(2, 2, LocalDate.of(2026, 7, 9)),
            ev(3, 1, LocalDate.of(2025, 12, 31)),
        )
        val history = listOf(
            show(1, "Alpha", "Action|Drama", completed = LocalDate.of(2026, 3, 2)),
            show(2, "Beta", "Drama"),
            show(3, "Gamma", "Comedy", completed = LocalDate.of(2025, 5, 1)),
        )
        val r = buildYearRecap(events, history, 2026, zone)
        assertEquals(4, r.episodes)
        assertEquals(24L + 20 + 20 + 20, r.minutes)
        assertEquals(2, r.titles)
        assertEquals(1, r.completed)
        assertEquals(4, r.activeDays)
        assertEquals(3, r.longestStreak)
        assertEquals(12, r.months.size)
        assertEquals(3, r.months[2])
        assertEquals(3, r.busiestMonth)
        assertEquals("Alpha", r.top.first().title)
        assertEquals("Drama" to 4, r.genres.first())
    }

    @Test
    fun emptyYearIsEmpty() {
        val r = buildYearRecap(emptyList(), emptyList(), 2026, zone)
        assertTrue(r.isEmpty)
        assertEquals(null, r.busiestMonth)
        assertEquals(0, r.longestStreak)
    }
}
