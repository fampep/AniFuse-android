// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MalOverwriteTest {
    private fun mal(id: Int, watched: Int, status: String?, score: Int) = MalListEntry(id, "T$id", status, watched, score)

    @Test
    fun malValuesWinEvenWhenLower() {
        val plan = malOverwritePlan(
            listOf(MalLocalRow(1, 100, episodes = 10, listStatus = "COMPLETED", score = 90)),
            listOf(mal(100, 4, "watching", 6)),
        )
        assertEquals(1, plan.updates.size)
        assertEquals(1, plan.lowered)
        val (id, change) = plan.updates.single()
        assertEquals(1, id)
        assertEquals(MalImportChange(4, "CURRENT", 60), change)
    }

    @Test
    fun malZeroScoreClearsLocalScore() {
        val plan = malOverwritePlan(
            listOf(MalLocalRow(1, 100, 3, "CURRENT", 80)),
            listOf(mal(100, 3, "watching", 0)),
        )
        assertEquals(MalImportChange(3, "CURRENT", null), plan.updates.single().second)
    }

    @Test
    fun identicalRowsAreNotTouched() {
        val plan = malOverwritePlan(
            listOf(MalLocalRow(1, 100, 3, "CURRENT", 70)),
            listOf(mal(100, 3, "watching", 7)),
        )
        assertTrue(plan.updates.isEmpty())
        assertEquals(0, plan.lowered)
    }

    @Test
    fun localOnlyListTitlesAreReportedNotChanged() {
        val plan = malOverwritePlan(
            listOf(
                MalLocalRow(1, 100, 3, "CURRENT", null),
                MalLocalRow(2, 200, 5, "PLANNING", null),
                MalLocalRow(3, null, 2, "PAUSED", null),
                // Plain watch history (no list status) is never a removal candidate.
                MalLocalRow(4, 400, 1, null, null),
            ),
            listOf(mal(100, 3, "watching", 0)),
        )
        assertEquals(listOf(2, 3), plan.localOnly)
        assertTrue(plan.updates.isEmpty())
    }

    @Test
    fun malOnlyTitlesAreMissing() {
        val plan = malOverwritePlan(emptyList(), listOf(mal(9, 1, "watching", 0), mal(8, 0, null, 0)))
        assertEquals(listOf(9), plan.missing.map { it.malId })
    }

    @Test
    fun unknownMalStatusKeepsLocal() {
        val plan = malOverwritePlan(listOf(MalLocalRow(1, 100, 3, "PAUSED", null)), listOf(mal(100, 5, null, 0)))
        assertEquals(MalImportChange(5, "PAUSED", null), plan.updates.single().second)
    }

    @Test
    fun modeParsesWithMergeDefault() {
        assertEquals(MalSyncMode.MERGE, MalSyncMode.parse(null))
        assertEquals(MalSyncMode.MERGE, MalSyncMode.parse("junk"))
        assertEquals(MalSyncMode.OVERWRITE, MalSyncMode.parse("overwrite"))
    }
}
