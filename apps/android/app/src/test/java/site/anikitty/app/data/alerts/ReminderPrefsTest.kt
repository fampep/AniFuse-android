// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryEntity

class ReminderPrefsTest {
    @Test
    fun quietWindowWrapsPastMidnight() {
        assertTrue(inQuietWindow(23, 23, 8))
        assertTrue(inQuietWindow(0, 23, 8))
        assertTrue(inQuietWindow(7, 23, 8))
        assertFalse(inQuietWindow(8, 23, 8))
        assertFalse(inQuietWindow(22, 23, 8))
        assertFalse(inQuietWindow(12, 23, 8))
    }

    @Test
    fun quietWindowSameDayAndEmpty() {
        assertTrue(inQuietWindow(13, 12, 14))
        assertFalse(inQuietWindow(14, 12, 14))
        assertFalse(inQuietWindow(5, 6, 6))
    }

    @Test
    fun quietLabel() {
        assertEquals("23:00–08:00", quietWindowLabel(23, 8))
    }

    @Test
    fun muteSetToggles() {
        assertEquals(setOf(1, 2), toggledMuteSet(setOf(1), 2, true))
        assertEquals(setOf(1), toggledMuteSet(setOf(1, 2), 2, false))
        assertEquals(setOf(1), toggledMuteSet(setOf(1), 1, true))
    }

    private fun entry(id: Int, episode: Int, status: String?) = WatchHistoryEntity(
        anilistId = id, title = "t$id", coverImageUrl = null, episode = episode,
        positionMs = 0L, durationMs = 0L, updatedAtEpochMs = id.toLong(), listStatus = status,
    )

    private fun slot(id: Int, episode: Int, at: Long) = AiringSlot(
        AnimeSummary(id = id, title = "t$id", coverImageUrl = null, episodes = null, format = null, averageScore = null),
        episode,
        at,
    )

    @Test
    fun mutedShowsGetNoAlarms() {
        val now = 1_000_000L
        val followed = mapOf(1 to entry(1, 7, "CURRENT"), 2 to entry(2, 3, "CURRENT"))
        val plan = planAlarms(
            listOf(slot(1, 8, now + 3 * 3600), slot(2, 4, now + 5 * 3600)),
            followed,
            now,
            muted = setOf(1),
        )
        assertEquals(setOf(2), plan.map { it.anilistId }.toSet())
    }

    @Test
    fun alertTargetsDropMutedAndAddPinned() {
        val history = listOf(entry(1, 3, "CURRENT"), entry(2, 4, "CURRENT"), entry(3, 12, "COMPLETED"))
        val got = alertTargets(history, muted = setOf(2), pinned = setOf(3, 9, 2))
        assertEquals(setOf(1, 3, 9), got.keys)
        assertEquals(12, got.getValue(3).episode)
        assertEquals(0, got.getValue(9).episodesFinished())
    }
}
