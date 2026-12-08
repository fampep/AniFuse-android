// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class AnimeScheduleDubTest {
    private val body = """
        [
          {"title":"Show A","romaji":"Shou A","english":"Show A EN","episodeNumber":5,
           "episodeDate":"2026-01-10T12:00:00Z","airType":"dub"},
          {"title":"Show B","episodeNumber":3,"episodeDate":"2026-01-10T13:00:00Z","airType":"raw"},
          {"title":"Show C","episodeNumber":0,"episodeDate":"2026-01-10T14:00:00Z","airType":"dub"}
        ]
    """.trimIndent()

    @Test
    fun parseKeepsRequestedTrackAndDropsEpisodeZero() {
        val rows = AnimeScheduleDub.parse(body, dub = true)
        assertEquals(1, rows.size)
        assertEquals("Show A EN", rows[0].english)
        assertEquals(5, rows[0].episode)
        assertEquals(1_768_046_400L, rows[0].airedAtEpochSec)
        assertTrue(rows[0].dub)
    }

    @Test
    fun parseToleratesGarbage() {
        assertTrue(AnimeScheduleDub.parse("not json", dub = false).isEmpty())
    }

    @Test
    fun mergeOrdersRailsNewestReleaseFirst() {
        fun anime(id: Int, title: String) = AnimeSummary(
            id = id,
            title = title,
            coverImageUrl = null,
            episodes = 12,
            format = "TV",
            averageScore = 80,
        )
        val resolved = mapOf("Old" to anime(1, "Old"), "New" to anime(2, "New"))
        val snapshot = LatestSubDubLedger.merge(
            hints = listOf(
                LatestSubDubLedger.Hint("Old", null, null, 4, null, "animeschedule", airedAtSec = 100L),
                LatestSubDubLedger.Hint("New", null, null, 2, null, "animeschedule", airedAtSec = 900L),
            ),
            resolved = resolved,
        )
        assertEquals(listOf(2, 1), snapshot.dubSlots.map { it.anime.id })
        assertEquals(900L, snapshot.dubSlots.first().airingAtEpochSec)
    }

    @Test
    fun mergeCarriesProvidersDownFlag() {
        val down = LatestSubDubLedger.merge(hints = emptyList(), resolved = emptyMap(), providersDown = true)
        val up = LatestSubDubLedger.merge(hints = emptyList(), resolved = emptyMap())
        assertTrue(down.providersDown)
        assertEquals(false, up.providersDown)
    }
}
