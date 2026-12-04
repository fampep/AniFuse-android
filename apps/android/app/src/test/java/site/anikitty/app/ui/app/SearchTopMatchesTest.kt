package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class SearchTopMatchesTest {
    @Test
    fun matchesEachWordCaseInsensitive() {
        assertEquals(listOf(0..2, 6..11), searchMatchRanges("Spy x Family", "spy family"))
    }

    @Test
    fun overlappingHitsMerge() {
        assertEquals(listOf(0..6), searchMatchRanges("Frieren", "frie eren"))
    }

    @Test
    fun shortOrMissingWordsAreIgnored() {
        assertTrue(searchMatchRanges("Bleach", "x").isEmpty())
        assertTrue(searchMatchRanges("Bleach", "naruto").isEmpty())
        assertEquals("Bleach", highlightedTitle("Bleach", "zz").text)
        assertEquals("Spy x Family", highlightedTitle("Spy x Family", "family").text)
    }

    @Test
    fun metaPrefersMalScore() {
        val anime = AnimeSummary(id = 1, title = "T", coverImageUrl = null, episodes = 12, format = "TV", averageScore = 80, seasonYear = 2024, malScore = 8.62)
        assertEquals("TV · 2024 · 12 eps · ★ 8.6", searchMatchMeta(anime))
    }
}
