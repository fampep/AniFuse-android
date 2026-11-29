// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeWarmTest {
    private fun source(url: String) = PlayableSource(url = url, label = url)

    @Test
    fun aDeadWarmUrlIsDroppedAndTheFreshRaceIsKept() = runBlocking {
        val cached = listOf(source("https://dead.cdn/a.m3u8"))
        val fresh = listOf(source("https://live.cdn/b.m3u8"))
        val chosen = warmPlayable(
            existing = cached,
            resolve = { fresh },
            probe = { sources -> sources.filter { "live" in it.url } },
        )
        assertEquals("https://live.cdn/b.m3u8", chosen.single().url)
    }

    @Test
    fun aLiveWarmUrlSkipsTheRace() = runBlocking {
        var resolved = 0
        val cached = listOf(source("https://live.cdn/a.m3u8"))
        val chosen = warmPlayable(
            existing = cached,
            resolve = {
                resolved += 1
                listOf(source("https://other.cdn/b.m3u8"))
            },
            probe = { it },
        )
        assertEquals(0, resolved)
        assertEquals(cached, chosen)
    }

    @Test
    fun aSecondMissDoesNotKeepTheDeadUrl() = runBlocking {
        val chosen = warmPlayable(
            existing = listOf(source("https://dead.cdn/a.m3u8")),
            resolve = { listOf(source("https://also-dead.cdn/b.m3u8")) },
            probe = { emptyList() },
        )
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun sourcesExcludingHostsDropsEveryBlockedCdn() {
        val sources = listOf(
            source("https://cdn-a.example/ep.m3u8"),
            source("https://cdn-b.example:443/ep.m3u8"),
            source("https://user@cdn-c.example/other.m3u8"),
        )
        val kept = sourcesExcludingHosts(
            sources,
            setOf("cdn-a.example", "cdn-c.example"),
        )
        assertEquals(listOf("https://cdn-b.example:443/ep.m3u8"), kept.map { it.url })
        assertEquals(sources, sourcesExcludingHosts(sources, emptySet()))
    }

    @Test
    fun standbyDropsTheHostThatIsAlreadyPlaying() {
        val sources = listOf(
            source("https://cdn-a.example/ep.m3u8"),
            source("https://cdn-b.example:443/ep.m3u8"),
            source("https://user@cdn-a.example/other.m3u8"),
        )
        val standby = creditsStandby(sources, "cdn-a.example")
        assertEquals(listOf("https://cdn-b.example:443/ep.m3u8"), standby.map { it.url })
        assertEquals(sources, sourcesAvoidingHost(sources, null))
        assertEquals(standby, sourcesAvoidingHost(sources, "cdn-a.example"))
    }

    @Test
    fun encryptedSourcesAreNotPrefetched() {
        assertTrue(canPrefetch(source("https://cdn.example/master.m3u8")))
        assertFalse(canPrefetch(source("file:///storage/ep.mp4")))
        assertFalse(
            canPrefetch(
                PlayableSource(
                    url = "https://cdn.example/wrapped",
                    flix = FlixUnwrap(playlistKey = "k", segmentMask = "m", englishAudio = false),
                ),
            ),
        )
    }

    @Test
    fun refreshShadowAvoidsNewLiveLeadNotDeadHost() {
        val filtered = listOf(
            source("https://cdn-b.example/ep.m3u8"),
            source("https://cdn-c.example/ep.m3u8"),
        )
        // Dead host already filtered out — avoiding it would copy LIVE into SHADOW.
        assertEquals(
            filtered.map { it.url },
            creditsStandby(filtered, "cdn-a.example").map { it.url },
        )
        val standby = refreshShadowStandby(filtered, "cdn-b.example")
        assertEquals(listOf("https://cdn-c.example/ep.m3u8"), standby.map { it.url })
        assertTrue(
            refreshShadowShouldPersist(
                candidate = standby,
                liveUrls = filtered.map { it.url },
                existingShadow = null,
            ),
        )
        assertFalse(
            refreshShadowShouldPersist(
                candidate = filtered,
                liveUrls = filtered.map { it.url },
                existingShadow = null,
            ),
        )
        // Real armLiveShadow runner-up wins over late refresh probe.
        assertFalse(
            refreshShadowShouldPersist(
                candidate = standby,
                liveUrls = filtered.map { it.url },
                existingShadow = listOf(source("https://cdn-shadow.example/ep.m3u8")),
            ),
        )
    }
}
