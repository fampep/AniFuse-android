// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.servers.resolveHeadStartMs
import site.anikitty.app.data.servers.resolveParallel
import site.anikitty.app.data.servers.sinkUnhealthy
import site.anikitty.app.data.servers.preferHealthyHosts
import java.io.File

class AnifuseFeedCacheTest {
    @Test
    fun aFeedSurvivesUntilTheStaleWindowAndThenExpires() {
        val dir = File.createTempFile("feeds", "").apply {
            delete()
            mkdirs()
        }
        var now = 1_000L
        val cache = AnifuseFeedCache(dir) { now }
        cache.write("latest.json", "{\"ok\":true}")
        assertEquals("{\"ok\":true}", cache.read("latest.json", AnifuseFeedCache.STALE_FEED_MS))
        now += AnifuseFeedCache.STALE_FEED_MS + 1
        assertNull(cache.read("latest.json", AnifuseFeedCache.STALE_FEED_MS))
        dir.deleteRecursively()
    }

    @Test
    fun downNamesAreLowercasedAndIgnoredOnceTheyExpire() {
        val dir = File.createTempFile("health", "").apply {
            delete()
            mkdirs()
        }
        var now = 5_000L
        val cache = AnifuseFeedCache(dir) { now }
        cache.writeDown(listOf("AniHosts", "Gogo"))
        assertEquals(setOf("anihosts", "gogo"), cache.downNames())
        now += AnifuseFeedCache.DOWN_MAX_AGE_MS + 5
        assertTrue(cache.downNames().isEmpty())
        dir.deleteRecursively()
    }

    @Test
    fun theSelectedResolverStaysFirstAndDownOnesSink() {
        val ordered = listOf("anifuse", "gogo", "anihosts", "anizone")
        val next = sinkUnhealthy(
            ordered = ordered,
            down = setOf("gogo"),
            id = { it },
            name = { it },
        )
        assertEquals(listOf("anifuse", "anihosts", "anizone", "gogo"), next)
        val selectedDown = sinkUnhealthy(
            ordered = listOf("gogo", "anizone"),
            down = setOf("gogo"),
            id = { it },
            name = { it },
        )
        assertEquals(listOf("gogo", "anizone"), selectedDown)
    }

    @Test
    fun aLocalFailureHoldsForThreeMinutesAndASuccessClearsIt() {
        val dir = File.createTempFile("pulse", "").apply {
            delete()
            mkdirs()
        }
        var now = 10_000L
        val cache = AnifuseFeedCache(dir) { now }
        cache.notePulse(listOf("AniHosts"), ok = false)
        assertEquals(setOf("anihosts"), cache.pulseDownKeys())
        cache.notePulse(listOf("AniHosts"), ok = true)
        assertTrue(cache.pulseDownKeys().isEmpty())
        cache.notePulse(listOf("gogo"), ok = false)
        now += AnifuseFeedCache.LOCAL_HOLD_MS + 5
        assertTrue(cache.pulseDownKeys().isEmpty())
        dir.deleteRecursively()
    }

    @Test
    fun repeatedPulseNotesStayInMemoryAndANewCacheReadsTheFile() {
        val dir = File.createTempFile("pulse-burst", "").apply {
            delete()
            mkdirs()
        }
        var now = 20_000L
        val cache = AnifuseFeedCache(dir) { now }
        repeat(20) { cache.notePulse(listOf("AniHosts"), ok = false) }
        assertEquals(setOf("anihosts"), cache.pulseDownKeys())
        val again = AnifuseFeedCache(dir) { now }
        assertEquals(setOf("anihosts"), again.pulseDownKeys())
        dir.deleteRecursively()
    }

    @Test
    fun revivingASourceDropsBothPulseAndRemoteDownMarks() {
        val dir = File.createTempFile("revive", "").apply {
            delete()
            mkdirs()
        }
        var now = 30_000L
        val cache = AnifuseFeedCache(dir) { now }
        cache.writeDown(listOf("Gogo", "AniHosts"))
        cache.notePulse(listOf("gogo"), ok = false)
        assertEquals(setOf("gogo"), cache.pulseDownKeys())

        cache.clearMarks(listOf("GoGo"))
        assertTrue(cache.pulseDownKeys().isEmpty())
        // Only the revived key leaves the down list; others keep their mark.
        assertEquals(setOf("anihosts"), cache.downNames())
        // The cleared pulse mark must not come back from disk either.
        val again = AnifuseFeedCache(dir) { now }
        assertTrue(again.pulseDownKeys().isEmpty())
        assertEquals(setOf("anihosts"), again.downNames())
        dir.deleteRecursively()
    }

    @Test
    fun aColdPreferredResolverLosesItsHeadStart() {
        assertEquals(900L, resolveHeadStartMs(anyDown = false, preferredCold = false))
        assertEquals(350L, resolveHeadStartMs(anyDown = true, preferredCold = false))
        assertEquals(0L, resolveHeadStartMs(anyDown = true, preferredCold = true))
        assertEquals(0L, resolveHeadStartMs(anyDown = false, preferredCold = false, warmLead = true))
        assertEquals(4, resolveParallel(count = 12, warmLead = false))
        assertEquals(12, resolveParallel(count = 12, warmLead = true))
    }
}
