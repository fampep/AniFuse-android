package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.tenrai.TenraiAnime
import site.anikitty.app.data.tenrai.malDurationMinutes

class MalFactsTest {
    private val anime = AnimeSummary(
        id = 1, title = "T", coverImageUrl = null, episodes = 12, format = "TV", averageScore = 80,
        status = "FINISHED", season = "WINTER", seasonYear = 2023,
    )

    private fun mal(score: Double? = 8.62) = TenraiAnime(
        malId = 9, score = score, scoredBy = 1_240_000, rank = 42, popularity = 120, members = 2_000_000,
        favorites = 50_000, episodes = 13, source = "Light_novel", rating = "PG-13 - Teens 13 or older",
        broadcast = "Saturdays at 23:00 (JST)", background = null, season = "spring", year = 2024, moreInfo = null,
        studios = listOf("Studio A"), producers = listOf("P1", "P2"), licensors = listOf("L1"),
        demographics = listOf("Seinen"), status = "Finished Airing", durationMinutes = 24,
    )

    @Test
    fun ratingIsShortened() {
        assertEquals("PG-13", malRatingShort("PG-13 - Teens 13 or older"))
        assertEquals("R 17+", malRatingShort("R - 17+ (violence & profanity)"))
        assertEquals("R+", malRatingShort("R+ - Mild Nudity"))
        assertNull(malRatingShort(null))
    }

    @Test
    fun durationParses() {
        assertEquals(24, malDurationMinutes("24 min per ep"))
        assertEquals(110, malDurationMinutes("1 hr 50 min"))
        assertEquals(1, malDurationMinutes("45 sec per ep"))
        assertNull(malDurationMinutes("Unknown"))
    }

    @Test
    fun malWinsWhereBothKnow() {
        val facts = malDetailFacts(anime, mal(), episodeCount = 12, runtimeMinutes = 23).associate { it.label to it.value }
        assertEquals("13", facts["Episodes"])
        assertEquals("24 min / ep", facts["Duration"])
        assertEquals("Spring 2024", facts["Season"])
        assertEquals("Light novel", facts["Source"])
        assertEquals("P1, P2", facts["Producers"])
        assertEquals("Seinen", facts["Demographic"])
        val stats = malStatCallouts(anime, mal())
        assertEquals("8.62", stats.first().value)
        assertEquals("MAL · 1.2M votes", stats.first().label)
        assertTrue(stats.any { it.label == "AniList" && it.value == "80%" })
    }

    @Test
    fun aniListFillsWithoutMal() {
        val facts = malDetailFacts(anime, null, episodeCount = 12, runtimeMinutes = 23).associate { it.label to it.value }
        assertEquals("12", facts["Episodes"])
        assertEquals("Winter 2023", facts["Season"])
        assertEquals("80", "${anime.shownScore}")
        assertEquals(86, anime.copy(malScore = 8.62).shownScore)
    }
}
