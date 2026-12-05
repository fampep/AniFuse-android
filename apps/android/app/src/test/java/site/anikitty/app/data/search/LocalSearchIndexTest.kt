// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class LocalSearchIndexTest {
    private fun anime(id: Int, title: String, romaji: String? = null, popularity: Int? = null, cover: String? = "c") =
        AnimeSummary(id = id, title = title, coverImageUrl = cover, episodes = null, format = "TV", averageScore = null,
            romajiTitle = romaji, popularity = popularity)

    @Test
    fun emptyQueryFindsNothing() {
        val index = LocalSearchIndex.build(listOf(LocalSearchEntry(anime(1, "Harbor"), LocalOrigin.SEEN)))
        assertTrue(index.search("  ").isEmpty())
    }

    @Test
    fun prefixBeatsWordStartBeatsContains() {
        val index = LocalSearchIndex.build(
            listOf(
                LocalSearchEntry(anime(1, "Paper Lantern"), LocalOrigin.SEEN),
                LocalSearchEntry(anime(2, "Lanterns of the Tide"), LocalOrigin.SEEN),
                LocalSearchEntry(anime(3, "Islander"), LocalOrigin.SEEN),
            ),
        )
        assertEquals(listOf(2, 1, 3), index.search("lan").map { it.anime.id })
    }

    @Test
    fun libraryRanksAboveSeenOnEqualMatch() {
        val index = LocalSearchIndex.build(
            listOf(
                LocalSearchEntry(anime(1, "Kite Run", popularity = 900), LocalOrigin.SEEN),
                LocalSearchEntry(anime(2, "Kite Hill", popularity = 10), LocalOrigin.LIBRARY),
            ),
        )
        assertEquals(listOf(2, 1), index.search("kite").map { it.anime.id })
        assertEquals(LocalOrigin.LIBRARY, index.search("kite").first().origin)
    }

    @Test
    fun matchesRomajiAndIgnoresAccents() {
        val index = LocalSearchIndex.build(listOf(LocalSearchEntry(anime(1, "Lanterns", romaji = "Shiro Nami no Tomoshibi"), LocalOrigin.SEEN)))
        assertEquals(1, index.search("tomoshibi").single().anime.id)
        val accents = LocalSearchIndex.build(listOf(LocalSearchEntry(anime(2, "Café Röte"), LocalOrigin.SEEN)))
        assertEquals(2, accents.search("cafe ro").single().anime.id)
    }

    @Test
    fun sameTitleTwiceKeepsStrongerOriginAndRicherCard() {
        val index = LocalSearchIndex.build(
            listOf(
                LocalSearchEntry(anime(1, "Harbor", cover = "rich"), LocalOrigin.SEEN),
                LocalSearchEntry(anime(1, "Harbor", cover = null), LocalOrigin.LIBRARY),
            ),
        )
        val hit = index.search("harbor").single()
        assertEquals(LocalOrigin.LIBRARY, hit.origin)
        assertEquals("rich", hit.anime.coverImageUrl)
        assertEquals(1, index.size)
    }

    @Test
    fun limitCapsResultsAndThousandsOfTitlesStayFast() {
        val entries = (1..5_000).map { LocalSearchEntry(anime(it, "Show number $it"), LocalOrigin.SEEN) }
        val index = LocalSearchIndex.build(entries)
        val start = System.nanoTime()
        val hits = index.search("show num", limit = 6)
        val ms = (System.nanoTime() - start) / 1_000_000
        assertEquals(6, hits.size)
        assertTrue("took $ms ms", ms < 250)
    }
}
