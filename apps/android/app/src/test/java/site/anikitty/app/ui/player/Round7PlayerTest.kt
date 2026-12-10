// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Round7PlayerTest {
    @Test
    fun overflowDropsActionsTheDeviceLacks() {
        val all = playerOverflowItems(hasPip = true, hasDownload = true, hasFullscreen = true)
        assertFalse(PlayerOverflowItem.Pip in all)
        assertEquals(PlayerOverflowItem.entries.size - 1, all.size)
        assertEquals(PlayerOverflowItem.Settings, all.first())
        val bare = playerOverflowItems(hasPip = false, hasDownload = false, hasFullscreen = false)
        assertFalse(PlayerOverflowItem.Pip in bare)
        assertFalse(PlayerOverflowItem.Download in bare)
        assertFalse(PlayerOverflowItem.ExitFullscreen in bare)
        assertTrue(PlayerOverflowItem.Lock in bare)
        assertTrue(PlayerOverflowItem.Remote in bare)
    }

    @Test
    fun episodeLayoutParsesAndDefaultsToRows() {
        assertEquals("rows", parseEpisodeLayout(null))
        assertEquals("rows", parseEpisodeLayout("stills"))
        assertEquals("list", parseEpisodeLayout(" List "))
        assertEquals("grid", parseEpisodeLayout("grid"))
        assertEquals(listOf("Rows", "List", "Grid"), EpisodeLayouts.map { episodeLayoutLabel(it) })
    }

    @Test
    fun countLabelMatchesTheSheetHeader() {
        assertEquals("24 EPISODES · 7 WATCHED", episodeLayoutCountLabel(24, 7, null))
        assertEquals("1 EPISODE", episodeLayoutCountLabel(1, 0, null))
        assertEquals("120 EPISODES · 120 WATCHED · 51–100", episodeLayoutCountLabel(120, 130, 51..100))
    }

    @Test
    fun rowMetaDescribesEachState() {
        assertEquals(
            "EP 8 · 14 min left",
            playerEpisodeRowMeta(8, current = 8, watchedThrough = 7, minutesLeft = 14, runtimeMinutes = 24, airLabel = null, filler = false),
        )
        assertEquals(
            "EP 6 · 24m · Watched",
            playerEpisodeRowMeta(6, current = 8, watchedThrough = 7, minutesLeft = 14, runtimeMinutes = 24, airLabel = null, filler = false),
        )
        assertEquals(
            "EP 9 · Airing in 2d 4h",
            playerEpisodeRowMeta(9, current = 8, watchedThrough = 7, minutesLeft = null, runtimeMinutes = 24, airLabel = "Airing in 2d 4h", filler = false),
        )
        assertEquals(
            "EP 10 · 24m · Filler",
            playerEpisodeRowMeta(10, current = 8, watchedThrough = 7, minutesLeft = null, runtimeMinutes = 24, airLabel = null, filler = true),
        )
        assertEquals(
            "EP 3 · Now playing",
            playerEpisodeRowMeta(3, current = 3, watchedThrough = 0, minutesLeft = null, runtimeMinutes = null, airLabel = null, filler = false),
        )
        assertEquals("Episode 4", playerEpisodeRowTitle(4, "  "))
        assertEquals("Low tide", playerEpisodeRowTitle(6, "Low tide"))
    }

    @Test
    fun landscapeEpisodeSheetIsAboutHalfTheScreen() {
        assertEquals(400.dp, playerEpisodeSheetWidth(800.dp))
        assertEquals(340.dp, playerEpisodeSheetWidth(600.dp))
        assertEquals(480.dp, playerEpisodeSheetWidth(1200.dp))
    }
}
