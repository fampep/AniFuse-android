// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class LatestSubDubLedgerTest {
    @Test
    fun mergeKeepsMaxSubAndDubAcrossProviders() {
        val frieren = summary(154587, "Frieren")
        val snapshot = LatestSubDubLedger.merge(
            hints = listOf(
                LatestSubDubLedger.Hint(
                    title = "Frieren",
                    sub = 12,
                    dub = null,
                    imageUrl = "https://a",
                    provider = "anihosts",
                ),
                LatestSubDubLedger.Hint(
                    title = "Frieren",
                    sub = 14,
                    dub = 8,
                    imageUrl = null,
                    provider = "anikoto-site",
                ),
                LatestSubDubLedger.Hint(
                    title = "Frieren",
                    sub = null,
                    dub = 10,
                    imageUrl = null,
                    provider = "animegg",
                ),
            ),
            resolved = mapOf("Frieren" to frieren),
        )
        assertEquals(14, snapshot.subById[154587])
        assertEquals(10, snapshot.dubById[154587])
        assertEquals(1, snapshot.subSlots.size)
        assertEquals(14, snapshot.subSlots[0].episode)
        assertEquals(14, snapshot.subSlots[0].subEpisodes)
        assertEquals(10, snapshot.subSlots[0].dubEpisodes)
        assertEquals(1, snapshot.dubSlots.size)
        assertEquals(10, snapshot.dubSlots[0].episode)
    }

    @Test
    fun mergeDropsUnresolvedTitles() {
        val snapshot = LatestSubDubLedger.merge(
            hints = listOf(
                LatestSubDubLedger.Hint(
                    title = "Ghost Show",
                    sub = 3,
                    dub = 1,
                    imageUrl = null,
                    provider = "x",
                ),
            ),
            resolved = emptyMap(),
        )
        assertTrue(snapshot.isEmpty)
        assertNull(snapshot.subById[1])
    }

    @Test
    fun railLimitCapsSlotsButMapsStayComplete() {
        val hints = (1..6).map { n ->
            LatestSubDubLedger.Hint(
                title = "Show $n",
                sub = n,
                dub = if (n % 2 == 0) n else null,
                imageUrl = null,
                provider = "p",
            )
        }
        val resolved = hints.associate { it.title to summary(it.sub!!, it.title) }
        val snapshot = LatestSubDubLedger.merge(hints, resolved, railLimit = 3)
        assertEquals(3, snapshot.subSlots.size)
        assertEquals(6, snapshot.subById.size)
        assertEquals(3, snapshot.dubById.size)
    }

    private fun summary(id: Int, title: String) = AnimeSummary(
        id = id,
        title = title,
        coverImageUrl = null,
        episodes = 28,
        format = "TV",
        averageScore = 80,
    )
}
