// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test
import site.anikitty.app.data.stats.RecapTitle
import site.anikitty.app.data.stats.YearRecap

class RecapPagesTest {
    private fun recap(months: List<Int>, genres: List<Pair<String, Int>>, top: List<RecapTitle>) =
        YearRecap(2026, months.sum(), 60, top.size, 0, 3, 2, months, null, null, 0, top, genres)

    @Test
    fun skipsPagesWithNothingToShow() {
        val sparse = recap(List(12) { if (it == 0) 3 else 0 }, emptyList(), emptyList())
        assertEquals(listOf(RecapPage.Total, RecapPage.Streak), recapPages(sparse, hasLevel = false))
        val full = recap(List(12) { 2 }, listOf("Drama" to 4), listOf(RecapTitle(1, "A", null, 3)))
        assertEquals(RecapPage.values().toList(), recapPages(full, hasLevel = true))
    }
}
