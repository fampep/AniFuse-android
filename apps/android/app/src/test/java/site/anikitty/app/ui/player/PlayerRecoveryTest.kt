// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerRecoveryTest {
    @Test
    fun anotherServerPrefersADifferentServer() {
        val servers = listOf("hd-1", "hd-1", "hd-2", "vid")
        assertEquals(2, nextServerIndex(servers, 0))
        assertEquals(3, nextServerIndex(servers, 2))
        assertEquals(0, nextServerIndex(servers, 3))
    }

    @Test
    fun anotherServerFallsBackToNextEntryOrNothing() {
        assertEquals(1, nextServerIndex(listOf("a", "a"), 0))
        assertNull(nextServerIndex(listOf("a"), 0))
        assertNull(nextServerIndex(emptyList(), 0))
    }

    @Test
    fun otherServersCountsDistinctNames() {
        assertEquals(2, otherServerCount(listOf("hd-1", "HD-1", "hd-2", "vid"), 0))
        assertEquals(0, otherServerCount(listOf("a"), 0))
    }

    @Test
    fun errorDetailNeverShowsStreamUrlsOrTokens() {
        val out = scrubPlayerErrorDetail(
            "HTTP 403 on https://cdn.example/x/master.m3u8?token=abc123 (session=zzz)",
        )
        assertFalse(out.contains("cdn.example"))
        assertFalse(out.contains("abc123"))
        assertFalse(out.contains("zzz"))
    }

    @Test
    fun retryBackoffDoublesWithJitterAndCaps() {
        val noJitter = object : kotlin.random.Random() {
            override fun nextBits(bitCount: Int): Int = 0
        }
        assertEquals(1_500L, playerRetryDelayMs(1, noJitter))
        assertEquals(3_000L, playerRetryDelayMs(2, noJitter))
        assertEquals(6_000L, playerRetryDelayMs(3, noJitter))
        assertEquals(12_000L, playerRetryDelayMs(9, noJitter))
        repeat(50) {
            val d = playerRetryDelayMs(2)
            assertTrue(d in 3_000L..3_900L)
        }
        assertEquals(3, PLAYER_AUTO_RETRY_MAX)
    }

    @Test
    fun episodeLineMatchesSpecWithoutGuessingSeason() {
        assertEquals("EP 5 · Journey's Start", playerEpisodeLine(5, "Journey's Start"))
        assertEquals("S1 · EP 5 · Journey's Start", playerEpisodeLine(5, "Journey's Start", season = 1))
        assertEquals("EP 5", playerEpisodeLine(5, "Episode 5"))
        assertEquals("EP 5", playerEpisodeLine(5, null))
    }
}
