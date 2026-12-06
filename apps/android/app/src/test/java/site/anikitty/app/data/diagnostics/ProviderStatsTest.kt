// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderStatsTest {
    @Test
    fun aRecoveryClearsTheStaleLastError() {
        ProviderStats.clear()
        ProviderStats.attempt("Gogo", win = false, ms = 900, error = "could not be reached")
        assertEquals("could not be reached", ProviderStats.snapshot().single().lastError)

        ProviderStats.attempt("Gogo", win = true, ms = 400)
        val row = ProviderStats.snapshot().single()
        assertEquals(2L, row.attempts.toLong())
        assertEquals(1L, row.wins.toLong())
        assertNull(row.lastError)
        ProviderStats.clear()
    }

    @Test
    fun theLatestMissWinsWhileTheProviderIsStillFailing() {
        ProviderStats.clear()
        ProviderStats.attempt("Kaa", win = false, ms = 100, error = "timeout")
        ProviderStats.attempt("Kaa", win = false, ms = 150, error = "HTTP 503")
        assertEquals("HTTP 503", ProviderStats.snapshot().single().lastError)
        assertEquals(0L, ProviderStats.snapshot().single().winRate.toLong())
        ProviderStats.clear()
    }
}
