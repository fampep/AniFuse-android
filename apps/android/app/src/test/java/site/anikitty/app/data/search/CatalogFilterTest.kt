// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.tenrai.tenraiCatalogQueryString

class CatalogFilterTest {
    @Test
    fun defaultIsInactive() {
        val f = CatalogFilter()
        assertFalse(f.active())
        assertEquals(0, f.activeCount())
        assertFalse(f.malOnly())
    }

    @Test
    fun pillsAndRemoval() {
        val f = CatalogFilter(genres = setOf("Fantasy"), format = "TV", rating = "pg13", source = "manga", dub = "english",
            yearFrom = 2019, yearTo = 2026)
        assertEquals(listOf("Fantasy", "TV", "2019–2026", "PG-13", "Manga", "English dub"), f.pills().map { it.label })
        assertTrue(f.malOnly())
        val noDub = f.without("dub")
        assertNull(noDub.dub)
        assertEquals(emptySet<String>(), f.without("genre:Fantasy").genres)
        assertEquals(CatalogFilter(), f.pills().fold(f) { acc, pill -> acc.without(pill.key) })
    }

    @Test
    fun studioFromSearchKeepsItsName() {
        val f = CatalogFilter(studioId = 4242, studioName = "Kitefall")
        assertEquals("Kitefall", f.pills().single().label)
        assertEquals(CatalogFilter(), f.without("studio"))
    }

    @Test
    fun malFiltersPauseAniListOnlyFields() {
        assertFalse(CatalogFilter(tags = setOf("Isekai")).pausedByMal())
        assertTrue(CatalogFilter(tags = setOf("Isekai"), studioId = 569).pausedByMal())
    }

    @Test
    fun keyIsStableForEqualFilters() {
        val a = CatalogFilter(genres = setOf("Drama", "Action"))
        val b = CatalogFilter(genres = setOf("Action", "Drama"))
        assertEquals(a.key(), b.key())
        assertTrue(a.key() != CatalogFilter().key())
    }

    @Test
    fun tenraiQueryCarriesTextGenresAndYearRange() {
        val q = CatalogFilter(genres = setOf("Fantasy", "Action"), yearFrom = 2019, yearTo = 2026, dub = "english").toTenraiQuery(" lantern ")
        assertEquals("lantern", q.q)
        assertEquals("Action", q.genre)
        assertEquals(listOf("Fantasy"), q.extraGenres)
        val s = tenraiCatalogQueryString(q, genreId = 1, extraGenreIds = listOf(10))
        assertTrue(s, s.contains("q=lantern"))
        assertTrue(s, s.contains("genres=1,10"))
        assertTrue(s, s.contains("start_date=2019-01-01"))
        assertTrue(s, s.contains("end_date=2026-12-31"))
        assertTrue(s, s.contains("voice_language=english"))
    }

    @Test
    fun singleYearAndSeasonUseSeasonYear() {
        val q = CatalogFilter(season = "FALL", yearFrom = 2025, yearTo = 2025).toTenraiQuery()
        val s = tenraiCatalogQueryString(q, genreId = null)
        assertTrue(s, s.contains("season=fall"))
        assertTrue(s, s.contains("season_year=2025"))
        assertFalse(s, s.contains("start_date"))
        assertFalse(s, s.contains("q="))
    }

    @Test
    fun savedListRoundTripsEveryField() {
        val f = CatalogFilter(
            format = "TV", status = "RELEASING", country = "JP", season = "FALL",
            yearFrom = 2019, yearTo = 2026, episodesFrom = 1, episodesTo = 24, durationFrom = 20, durationTo = 30,
            minScore = 70, genres = setOf("Fantasy", "Drama"), tags = setOf("Isekai"), sort = "SCORE_DESC",
            studioId = 7, studioName = "Bones", rating = "pg13", source = "manga", dub = "english",
        )
        assertEquals(f, CatalogFilter.fromSavedList(f.toSavedList()))
        assertEquals(CatalogFilter(), CatalogFilter.fromSavedList(CatalogFilter().toSavedList()))
    }

    @Test
    fun savedListFromAnotherShapeIsIgnored() {
        assertNull(CatalogFilter.fromSavedList(listOf("TV")))
        assertNull(CatalogFilter.fromSavedList("nope"))
        assertNull(CatalogFilter.fromSavedList(null))
    }
}
