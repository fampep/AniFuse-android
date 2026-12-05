// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchBudgetTest {
    @Test
    fun capsCallsPerMinuteAndRefills() {
        var now = 0L
        val budget = SearchBudget(perMinute = 3, clock = { now })
        assertTrue(budget.tryTake(2))
        assertFalse(budget.tryTake(2))
        assertTrue(budget.tryTake())
        assertFalse(budget.tryTake())
        assertEquals(0, budget.remaining())
        now = 60_000L
        assertEquals(3, budget.remaining())
        assertTrue(budget.tryTake(3))
    }
}
