// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.tenrai.TenraiAnime

class Round8WatchTest {
    private fun meta(
        score: Double? = 8.41,
        rank: Int? = 112,
        season: String? = "fall",
        year: Int? = 2024,
        studios: List<String> = listOf("Studio Pine"),
        source: String? = "Manga",
        status: String? = "Currently Airing",
    ) = TenraiAnime(
        malId = 1,
        score = score,
        scoredBy = null,
        rank = rank,
        popularity = null,
        members = null,
        favorites = null,
        episodes = 24,
        source = source,
        rating = null,
        broadcast = null,
        background = null,
        season = season,
        year = year,
        moreInfo = null,
        studios = studios,
        status = status,
    )

    @Test
    fun tabsDropEpisodesForMovies() {
        assertEquals(listOf(WATCH_TAB_EPISODES, WATCH_TAB_COMMENTS, WATCH_TAB_INFO), watchTabs(hasEpisodes = true))
        assertEquals(listOf(WATCH_TAB_COMMENTS, WATCH_TAB_INFO), watchTabs(hasEpisodes = false))
    }

    @Test
    fun commentTabShowsCountOnlyWhenKnown() {
        assertEquals("Comments 18", watchTabLabel(WATCH_TAB_COMMENTS, 18))
        assertEquals("Comments", watchTabLabel(WATCH_TAB_COMMENTS, 0))
        assertEquals("Comments", watchTabLabel(WATCH_TAB_COMMENTS, -1))
        assertEquals("Episodes", watchTabLabel(WATCH_TAB_EPISODES, 5))
        assertEquals("Info", watchTabLabel(WATCH_TAB_INFO, 5))
    }

    @Test
    fun genericEpisodeTitlesFallBackToTheShow() {
        assertNull(watchEpisodeTitle("Episode 8", 8, isMovie = false))
        assertNull(watchEpisodeTitle("  ", 8, isMovie = false))
        assertNull(watchEpisodeTitle("The Last Light", 1, isMovie = true))
        assertEquals("The Last Light", watchEpisodeTitle(" The Last Light ", 8, isMovie = false))
    }

    @Test
    fun factsLineReadsEpisodeOfTotal() {
        assertEquals("EP 8 of 24 · 24m", watchFactsLine(false, 8, 24, 24, null))
        assertEquals("EP 1 · 12m left", watchFactsLine(false, 1, 1, null, 12))
        assertEquals("Movie · 110m", watchFactsLine(true, 1, 1, 110, null))
        assertEquals("EP 8 of 24 · 24m · 12m left", watchFactsLine(false, 8, 24, 24, 12))
    }

    @Test
    fun watchingCountStaysShort() {
        assertEquals("0", watchingCountLabel(0))
        assertEquals("37", watchingCountLabel(37))
        assertEquals("1K", watchingCountLabel(1_000))
        assertEquals("2.1K", watchingCountLabel(2_100))
        assertEquals("12.3K", watchingCountLabel(12_345))
        assertEquals("150K", watchingCountLabel(150_000))
        assertEquals("1.2M", watchingCountLabel(1_200_000))
    }

    @Test
    fun malLineUsesStudioAndSeason() {
        assertEquals(listOf("MAL", "Studio Pine", "Fall 2024"), malMetaParts(meta()))
        assertEquals(listOf("MAL"), malMetaParts(meta(studios = emptyList(), season = null, year = null)))
        assertTrue(malMetaParts(null).isEmpty())
        assertEquals("2024", malSeasonLabel(null, 2024))
        assertNull(malSeasonLabel(" ", null))
    }

    @Test
    fun scoresAndSpeedsTrimZeros() {
        assertEquals("8.41", formatMalScore(8.41))
        assertEquals("8.4", formatMalScore(8.40))
        assertEquals("9", formatMalScore(9.0))
        assertEquals("1×", watchSpeedLabel(1f))
        assertEquals("1.25×", watchSpeedLabel(1.25f))
        assertEquals("1.5×", watchSpeedLabel(1.5f))
    }

    @Test
    fun detailRowsSkipMissingFields() {
        val rows = malDetailRows(meta())
        assertEquals(listOf("MAL score", "Studio", "Season", "Source", "Status"), rows.map { it.first })
        assertEquals("8.41  ·  #112", rows.first().second)
        val sparse = malDetailRows(meta(score = null, studios = emptyList(), source = null, status = null))
        assertEquals(listOf("Season"), sparse.map { it.first })
    }

    @Test
    fun watchTabGetsTheLayoutSwitcherButTvDoesNot() {
        assertTrue(episodeLayoutSwitchShown(showNowPlaying = false, layoutSwitcher = true, television = false))
        assertTrue(episodeLayoutSwitchShown(showNowPlaying = true, layoutSwitcher = false, television = false))
        assertFalse(episodeLayoutSwitchShown(showNowPlaying = false, layoutSwitcher = false, television = false))
        assertFalse(episodeLayoutSwitchShown(showNowPlaying = false, layoutSwitcher = true, television = true))
    }

    @Test
    fun compactDockInlinesTheClockOnlyWhenWide() {
        assertTrue(dockClockInline(compact = true, widthDp = 465f))
        assertFalse(dockClockInline(compact = true, widthDp = 380f))
        assertFalse(dockClockInline(compact = false, widthDp = 900f))
    }
}
