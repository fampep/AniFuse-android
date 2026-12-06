// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.search.CatalogFilter

class SearchSessionTest {
    private val show = AnimeSummary(id = 1, title = "Frieren", coverImageUrl = null, episodes = 28, format = "TV", averageScore = 90)

    @Test
    fun savedGridComesBackOnlyForTheSameQueryAndFilter() {
        val fantasy = CatalogFilter(genres = setOf("Fantasy"))
        SearchSession.save("  frieren ", listOf(show), fantasy)
        assertEquals(listOf(show), SearchSession.restore("Frieren", fantasy))
        // A reset filter must not show the filtered grid with no pill to explain it.
        assertTrue(SearchSession.restore("frieren", CatalogFilter()).isEmpty())
        assertTrue(SearchSession.restore("other", fantasy).isEmpty())
        assertTrue(SearchSession.restore("f", fantasy).isEmpty())
        SearchSession.save("", emptyList())
    }
}
