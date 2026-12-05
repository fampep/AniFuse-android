// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryCacheTest {
    private var now = 0L
    private fun cache(max: Int = 64) = SearchQueryCache<String>(maxEntries = max, ttlMs = 1_000L, staleMs = 10_000L, clock = { now })
    private val contains: (String, String) -> Boolean = { item, q -> item.lowercase().contains(q) }

    @Test
    fun keyIgnoresCaseSpacingAndAccents() {
        val c = cache()
        c.put("  Pokémon ", "", listOf("a"), complete = true)
        assertEquals(listOf("a"), c.get("pokemon")?.items)
        assertNull(c.get("pokemon", "TV"))
    }

    @Test
    fun freshThenStaleThenGone() {
        val c = cache()
        c.put("kite", "", listOf("Kite Run"), complete = false)
        assertFalse(c.get("kite")!!.stale)
        now = 1_500L
        assertTrue(c.get("kite")!!.stale)
        now = 10_001L
        assertNull(c.get("kite"))
    }

    @Test
    fun evictsLeastRecentlyUsed() {
        val c = cache(max = 2)
        c.put("a", "", listOf("1"), complete = false)
        c.put("b", "", listOf("2"), complete = false)
        c.get("a")
        c.put("c", "", listOf("3"), complete = false)
        assertNull(c.get("b"))
        assertEquals(listOf("1"), c.get("a")?.items)
        assertEquals(2, c.size())
    }

    @Test
    fun narrowsALongerQueryFromACompletePrefix() {
        val c = cache()
        c.put("lan", "", listOf("Lantern Hours", "Landfall", "Lantern Row"), complete = true)
        assertEquals(listOf("Lantern Hours", "Lantern Row"), c.narrow("lant", "", contains))
        // A different filter never borrows results.
        assertNull(c.narrow("lant", "TV", contains))
    }

    @Test
    fun anIncompleteOrStalePrefixIsNotUsed() {
        val c = cache()
        c.put("lan", "", listOf("Lantern Hours"), complete = false)
        assertNull(c.narrow("lant", "", contains))
        c.put("la", "", listOf("Lantern Hours"), complete = true)
        now = 2_000L
        assertNull(c.narrow("lant", "", contains))
    }

    @Test
    fun anEmptyCompletePrefixMeansNoResults() {
        val c = cache()
        c.put("zzq", "", emptyList(), complete = true)
        assertEquals(emptyList<String>(), c.narrow("zzqx", "", contains))
    }

    @Test
    fun usesTheLongestPrefix() {
        val c = cache()
        c.put("l", "", listOf("Lantern", "Lake", "Lull"), complete = true)
        c.put("lan", "", listOf("Lantern"), complete = true)
        assertEquals(listOf("Lantern"), c.narrow("lant", "", contains))
        // The exact cached query is never its own base; the shorter "l" answers it.
        assertEquals(listOf("Lantern"), c.narrow("lan", "", contains))
    }
}
