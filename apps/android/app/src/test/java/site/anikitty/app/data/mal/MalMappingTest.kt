// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MalMappingTest {
    @Test fun statusesMapBothWays() {
        val pairs = listOf("CURRENT" to "watching", "COMPLETED" to "completed", "PAUSED" to "on_hold", "DROPPED" to "dropped", "PLANNING" to "plan_to_watch")
        pairs.forEach { (a, m) ->
            assertEquals(m, MalMapping.toMalStatus(a))
            assertEquals(a, MalMapping.fromMalStatus(m))
        }
        assertEquals("watching", MalMapping.toMalStatus("REPEATING"))
        assertNull(MalMapping.toMalStatus(null))
        assertNull(MalMapping.fromMalStatus("weird"))
    }

    @Test fun scoresRoundToTheNearestMalPoint() {
        assertEquals(0, MalMapping.toMalScore(0))
        assertEquals(1, MalMapping.toMalScore(3))
        assertEquals(8, MalMapping.toMalScore(75))
        assertEquals(7, MalMapping.toMalScore(74))
        assertEquals(10, MalMapping.toMalScore(100))
        assertEquals(10, MalMapping.toMalScore(140))
        assertEquals(80, MalMapping.fromMalScore(8))
    }

    @Test fun lastEpisodeCompletes() {
        assertEquals("completed", MalMapping.statusForProgress(12, 12))
        assertEquals("watching", MalMapping.statusForProgress(11, 12))
        assertEquals("watching", MalMapping.statusForProgress(5, null))
    }

    @Test fun importOnlyMovesForward() {
        val mal = MalListEntry(1, "x", "watching", watched = 5, score = 8)
        assertEquals(MalImportChange(5, "CURRENT", 80), malImportChange(2, "CURRENT", null, mal))
        // Local is ahead: nothing changes, score kept.
        assertNull(malImportChange(7, "CURRENT", 60, mal))
        // Not on the local list yet: takes MAL's status.
        assertEquals(MalImportChange(5, "CURRENT", 80), malImportChange(0, null, null, mal))
        // Same progress, local status kept.
        assertNull(malImportChange(5, "PAUSED", 70, mal))
    }

    @Test fun listPagesParse() {
        val body = """{"data":[{"node":{"id":21,"title":"One"},"list_status":{"status":"watching","num_episodes_watched":3,"score":7}},{"node":{"id":0}}],
            "paging":{"next":"https://api.myanimelist.net/v2/users/@me/animelist?offset=1000"}}"""
        val page = parseMalListPage(body)
        assertEquals(listOf(MalListEntry(21, "One", "watching", 3, 7)), page.entries)
        assertEquals("https://api.myanimelist.net/v2/users/@me/animelist?offset=1000", page.next)
        assertNull(parseMalListPage("""{"data":[],"paging":{"next":"https://evil.example/"}}""").next)
        assertEquals(MalUser("me", "https://x/p.jpg"), parseMalUser("""{"id":1,"name":"me","picture":"https://x/p.jpg"}"""))
    }

    @Test fun backoffUsesRetryAfterWithACap() {
        assertEquals(5_000L, malBackoffMs(0, "5"))
        assertEquals(30_000L, malBackoffMs(0, "999"))
        assertEquals(2_000L, malBackoffMs(0, null))
        assertEquals(4_000L, malBackoffMs(1, null))
    }
}
