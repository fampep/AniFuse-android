// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ProviderStatsTest {
    @Before
    fun clear() {
        ProviderStats.clear()
    }

    @Test
    fun winsAttemptsAndLatencyAreAveraged() {
        ProviderStats.attempt("anigato", win = true, ms = 100)
        ProviderStats.attempt("anigato", win = false, ms = 300, error = "timeout")

        val stat = ProviderStats.snapshot().single()
        assertEquals("anigato", stat.name)
        assertEquals(1, stat.wins)
        assertEquals(2, stat.attempts)
        assertEquals(200L, stat.averageMs)
        assertEquals(50, stat.winRate)
        assertEquals("timeout", stat.lastError)
    }

    @Test
    fun providersWithMoreWinsComeFirst() {
        ProviderStats.attempt("miss", win = false, ms = 40, error = "403")
        ProviderStats.attempt("hit", win = true, ms = 60)
        ProviderStats.attempt("hit", win = true, ms = 60)

        assertEquals(listOf("hit", "miss"), ProviderStats.snapshot().map { it.name })
    }

    @Test
    fun clearEmptiesTheSession() {
        ProviderStats.attempt("kaa", win = true, ms = 10)
        ProviderStats.clear()
        assertEquals(0, ProviderStats.snapshot().size)
    }
}
