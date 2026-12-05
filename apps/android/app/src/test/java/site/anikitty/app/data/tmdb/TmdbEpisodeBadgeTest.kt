// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbEpisodeBadgeTest {
    @Test
    fun finaleTypesBecomeRowBadges() {
        assertEquals("FINALE", tmdbEpisodeBadge("finale"))
        assertEquals("MID-SEASON FINALE", tmdbEpisodeBadge("mid_season"))
        assertNull(tmdbEpisodeBadge("standard"))
        assertNull(tmdbEpisodeBadge(null))
    }
}
