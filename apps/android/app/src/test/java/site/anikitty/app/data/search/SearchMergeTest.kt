// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class SearchMergeTest {
    private fun anime(id: Int, title: String, mal: Int? = null, romaji: String? = null, synonyms: List<String> = emptyList()) =
        AnimeSummary(id = id, title = title, coverImageUrl = null, episodes = null, format = "TV", averageScore = null,
            malId = mal, romajiTitle = romaji, synonyms = synonyms)

    @Test
    fun onlyMalIdsAniListDidNotReturnNeedResolving() {
        val ani = listOf(anime(1, "Harbor Lights", mal = 10), anime(2, "Kite Run", mal = 20))
        assertEquals(listOf(30, 40), missingMalIds(ani, listOf(10, 30, 20, 40, 30, -1)))
    }

    @Test
    fun dedupesByMalIdAndCountsDuplicates() {
        val ani = listOf(anime(1, "Harbor Lights", mal = 10), anime(2, "Kite Run", mal = 20), anime(1, "Harbor Lights", mal = 10))
        val resolved = mapOf(30 to anime(3, "Harbor Lights Movie", mal = 30), 20 to anime(2, "Kite Run", mal = 20))
        val merged = mergeSearchHits("", ani, listOf(10, 30, 20, 99), resolved)
        assertEquals(listOf(1, 2, 3), merged.items.map { it.id })
        // AniList twice (id 1) + Tenrai 10 + Tenrai 20 already present.
        assertEquals(3, merged.duplicates)
        assertEquals(listOf(99), merged.unresolvedMalIds)
    }

    @Test
    fun resolvedTitleWithSameAniListIdIsADuplicate() {
        val ani = listOf(anime(5, "Night Ferry", mal = null))
        val merged = mergeSearchHits("", ani, listOf(50), mapOf(50 to anime(5, "Night Ferry", mal = 50)))
        assertEquals(listOf(5), merged.items.map { it.id })
        assertEquals(1, merged.duplicates)
    }

    @Test
    fun ranksByMatchQualityAndKeepsSourceOrderInsideATier() {
        val ani = listOf(
            anime(1, "The Paper Lantern", mal = 1),
            anime(2, "Lanterns of the Tide", mal = 2),
            anime(3, "Lantern", mal = 3),
            anime(4, "Something Else", mal = 4),
            anime(5, "Lantern Street", mal = 5),
        )
        val merged = mergeSearchHits("Lantern", ani, emptyList(), emptyMap())
        // exact, prefix (2 then 5 in source order), word start (1), remote-only (4).
        assertEquals(listOf(3, 2, 5, 1, 4), merged.items.map { it.id })
    }

    @Test
    fun malOnlyHitsMatchingAnAltTitleRankLikeAniListHits() {
        val ani = listOf(anime(1, "Unrelated Show", mal = 1))
        val alt = anime(2, "Shiro Nami", mal = 2, synonyms = listOf("Lantern Tide"))
        val merged = mergeSearchHits("lantern", ani, listOf(2), mapOf(2 to alt))
        assertEquals(listOf(2, 1), merged.items.map { it.id })
    }

    @Test
    fun accentsAndPunctuationDoNotBreakMatching() {
        assertTrue(animeMatches(anime(1, "Pokémon: Résumé"), SearchText.normalize("pokemon resume")))
        assertEquals(SearchText.EXACT, matchTier(anime(1, "Re:Zero"), SearchText.normalize("re zero")))
    }
}
