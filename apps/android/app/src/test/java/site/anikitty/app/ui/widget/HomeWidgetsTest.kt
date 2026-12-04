// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import site.anikitty.app.data.local.WatchHistoryEntity

class HomeWidgetsTest {
    private fun entry(id: Int, episode: Int, pos: Long, dur: Long, status: String?, updated: Long, total: Int? = null) =
        WatchHistoryEntity(
            anilistId = id, title = "t$id", coverImageUrl = null, episode = episode,
            positionMs = pos, durationMs = dur, updatedAtEpochMs = updated, listStatus = status, totalEpisodes = total,
        )

    @Test
    fun picksRecentInProgressShows() {
        val got = continueWatching(
            listOf(
                entry(1, 5, 600_000, 1_440_000, "CURRENT", 10),
                entry(2, 12, 0, 0, "COMPLETED", 30),
                entry(3, 4, 0, 0, "CURRENT", 20, total = 12),
                entry(4, 1, 0, 0, null, 40),
            ),
            limit = 2,
        )
        assertEquals(listOf(3, 1), got.map { it.anilistId })
        assertEquals(5, got[0].nextEpisode)
        assertEquals(4f / 12f, got[0].progress, 0.001f)
        assertEquals(5, got[1].nextEpisode)
        assertEquals(600_000f / 1_440_000f, got[1].progress, 0.001f)
    }
}
