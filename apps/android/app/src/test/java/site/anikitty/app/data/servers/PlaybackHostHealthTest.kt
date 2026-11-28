// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlaybackHostHealthTest {
    @After
    fun reset() {
        PlaybackHostHealth.detach()
    }

    @Test
    fun castOwnerKeepsPlayingHostAfterLocalLeave() {
        PlaybackHostHealth.detach()
        val local = Any()
        val cast = Any()
        PlaybackHostHealth.notePlaying("cdn-a.example", local)
        PlaybackHostHealth.notePlaying("cdn-a.example", cast)
        PlaybackHostHealth.clearPlaying(local)
        assertEquals("cdn-a.example", PlaybackHostHealth.playingHost())
        PlaybackHostHealth.clearPlaying(cast)
        assertEquals(null, PlaybackHostHealth.playingHost())
    }

    @Test
    fun noteAdvancesLedgerGenerationOnlyForNewHosts() {
        PlaybackHostHealth.detach()
        val before = PlaybackHostHealth.ledgerGeneration()
        PlaybackHostHealth.note("cdn.gen.example", ok = true, latencyMs = 40L, nowMs = 1_000L)
        val afterInsert = PlaybackHostHealth.ledgerGeneration()
        assertTrue(afterInsert > before)
        // Probe RTT refresh of the same host must keep coalesce joinable.
        PlaybackHostHealth.note("cdn.gen.example", ok = true, latencyMs = 25L, nowMs = 1_100L)
        assertEquals(afterInsert, PlaybackHostHealth.ledgerGeneration())
        PlaybackHostHealth.note("cdn.other.example", ok = true, latencyMs = 30L, nowMs = 1_200L)
        assertTrue(PlaybackHostHealth.ledgerGeneration() > afterInsert)
    }

    @Test
    fun aLeavingPlayerDoesNotClearTheHostTheNextEpisodeRecorded() {
        val first = Any()
        val next = Any()
        PlaybackHostHealth.notePlaying("cdn-a.example", first)
        PlaybackHostHealth.notePlaying("cdn-b.example", next)
        PlaybackHostHealth.clearPlaying(first)
        assertEquals("cdn-b.example", PlaybackHostHealth.playingHost())
        PlaybackHostHealth.clearPlaying(next)
        assertEquals(null, PlaybackHostHealth.playingHost())
    }

    @Test
    fun aFailureSinksAndAFasterSuccessOutranksASlowOne() {
        PlaybackHostHealth.detach()
        PlaybackHostHealth.note("cdn-a.example", ok = false, nowMs = 5_000L)
        PlaybackHostHealth.note("cdn-b.example", ok = true, latencyMs = 2_000L, nowMs = 5_000L)
        PlaybackHostHealth.note("cdn-c.example", ok = true, latencyMs = 100L, nowMs = 5_000L)
        assertEquals(-1_000, PlaybackHostHealth.score("cdn-a.example", nowMs = 5_000L))
        assertTrue(
            PlaybackHostHealth.score("cdn-c.example", nowMs = 5_000L) >
                PlaybackHostHealth.score("cdn-b.example", nowMs = 5_000L),
        )
        assertEquals(0, PlaybackHostHealth.score("cdn-a.example", nowMs = 5_000L + PlaybackHostHealth.HOLD_MS + 1))
    }

    @Test
    fun marksSurviveANewProcessWithoutRewritingAnUnchangedLedger() {
        val dir = File.createTempFile("hosts", "").apply {
            delete()
            mkdirs()
        }
        val now = System.currentTimeMillis()
        PlaybackHostHealth.detach()
        PlaybackHostHealth.attach(dir)
        PlaybackHostHealth.note("CDN-A.example", ok = false, latencyMs = 40L, nowMs = now)
        PlaybackHostHealth.detach()
        PlaybackHostHealth.attach(dir)
        assertEquals(-1_000, PlaybackHostHealth.score("cdn-a.example", nowMs = now))
        dir.deleteRecursively()
    }

    @Test
    fun providerCdnMappingSurvivesProcessDeath() {
        val dir = File.createTempFile("hosts-cdn", "").apply {
            delete()
            mkdirs()
        }
        val now = System.currentTimeMillis()
        PlaybackHostHealth.detach()
        PlaybackHostHealth.attach(dir)
        PlaybackHostHealth.note("cdn.persist", ok = true, latencyMs = 55L, nowMs = now)
        PlaybackHostHealth.note("site.persist", ok = false, nowMs = now)
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.persist", nowMs = now)
        PlaybackHostHealth.detach()
        PlaybackHostHealth.attach(dir)
        assertTrue(
            PlaybackHostHealth.scoreProvider("anipm", "https://site.persist/", nowMs = now) > 0,
        )
        assertEquals(
            55L,
            PlaybackHostHealth.providerLatencyMs("anipm", "https://site.persist/", nowMs = now),
        )
        dir.deleteRecursively()
    }

    @Test
    fun noteProviderCdnOnlyAdvancesGenerationForNewProviders() {
        PlaybackHostHealth.detach()
        val before = PlaybackHostHealth.ledgerGeneration()
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.a", nowMs = 1_000L)
        val afterInsert = PlaybackHostHealth.ledgerGeneration()
        assertTrue(afterInsert > before)
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.b", nowMs = 1_100L)
        assertEquals(afterInsert, PlaybackHostHealth.ledgerGeneration())
    }

    @Test
    fun providerScoreUsesCdnNotSiteUrl() {
        PlaybackHostHealth.detach()
        PlaybackHostHealth.note("cdn.good", ok = true, latencyMs = 50L, nowMs = 1_000L)
        PlaybackHostHealth.note("site.example", ok = false, nowMs = 1_000L)
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.good")
        assertTrue(
            PlaybackHostHealth.scoreProvider("anipm", "https://site.example/", nowMs = 1_000L) > 0,
        )
        // Unknown provider falls back to site host mark.
        assertEquals(
            -1_000,
            PlaybackHostHealth.scoreProvider("other", "https://site.example/", nowMs = 1_000L),
        )
    }

    @Test
    fun rememberedHostsPreferTheFreshestMarks() {
        PlaybackHostHealth.detach()
        PlaybackHostHealth.note("cdn.old", ok = true, latencyMs = 80L, nowMs = 1_000L)
        PlaybackHostHealth.note("cdn.new", ok = true, latencyMs = 40L, nowMs = 2_000L)
        assertEquals(
            listOf("cdn.new", "cdn.old"),
            PlaybackHostHealth.rememberedHosts(nowMs = 2_500L),
        )
    }

    @Test
    fun healthyOnlyProbeWaveDropsSunkMarks() {
        PlaybackHostHealth.detach()
        PlaybackHostHealth.note("cdn.live", ok = true, latencyMs = 50L, nowMs = 2_000L)
        PlaybackHostHealth.note("cdn.dead", ok = false, latencyMs = 0L, nowMs = 2_100L)
        assertEquals(
            listOf("cdn.dead", "cdn.live"),
            PlaybackHostHealth.rememberedHosts(nowMs = 2_500L),
        )
        assertEquals(
            listOf("cdn.live"),
            PlaybackHostHealth.rememberedHosts(nowMs = 2_500L, healthyOnly = true),
        )
        PlaybackHostHealth.noteProviderCdn("anikoto", "cdn.live", nowMs = 2_000L)
        assertEquals("cdn.live", PlaybackHostHealth.providerCdnHost("anikoto", nowMs = 2_500L))
        assertNull(PlaybackHostHealth.providerCdnHost("missing", nowMs = 2_500L))
    }

    @Test
    fun aZeroLatencyOkNoteKeepsTheStampedResolveRtt() {
        PlaybackHostHealth.detach()
        PlaybackHostHealth.note("cdn.fast", ok = true, latencyMs = 420L, nowMs = 1_000L)
        PlaybackHostHealth.noteProviderCdn("anikoto", "cdn.fast")
        // Playback ready / shadow arm used to wipe this to 0.
        PlaybackHostHealth.note("cdn.fast", ok = true, latencyMs = 0L, nowMs = 1_200L)
        assertEquals(
            420L,
            PlaybackHostHealth.providerLatencyMs("anikoto", "https://site.example/", nowMs = 1_200L),
        )
        // A real new sample still replaces the old one.
        PlaybackHostHealth.note("cdn.fast", ok = true, latencyMs = 90L, nowMs = 1_400L)
        assertEquals(
            90L,
            PlaybackHostHealth.providerLatencyMs("anikoto", "https://site.example/", nowMs = 1_400L),
        )
    }

    @Test
    fun healthyOkMarkSurvivesPastHoldInsideAffinityTtl() {
        PlaybackHostHealth.detach()
        val t0 = 10_000L
        PlaybackHostHealth.note("cdn.binge", ok = true, latencyMs = 40L, nowMs = t0)
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.binge", nowMs = t0)
        val pastHold = t0 + PlaybackHostHealth.HOLD_MS + 1L
        assertTrue(PlaybackHostHealth.score("cdn.binge", nowMs = pastHold) > 0)
        assertEquals(40L, PlaybackHostHealth.latencyMs("cdn.binge", nowMs = pastHold))
        assertTrue(
            PlaybackHostHealth.scoreProvider("anipm", "https://site.example/", nowMs = pastHold) > 0,
        )
        assertEquals(
            40L,
            PlaybackHostHealth.providerLatencyMs("anipm", "https://site.example/", nowMs = pastHold),
        )
        assertEquals("cdn.binge", PlaybackHostHealth.providerCdnHost("anipm", nowMs = pastHold))
        assertEquals(
            listOf("cdn.binge"),
            PlaybackHostHealth.rememberedHosts(nowMs = pastHold, healthyOnly = true),
        )
    }

    @Test
    fun healthyOkMarkExpiresAtOkTtl() {
        PlaybackHostHealth.detach()
        val t0 = 10_000L
        PlaybackHostHealth.note("cdn.cold", ok = true, latencyMs = 40L, nowMs = t0)
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.cold", nowMs = t0)
        val pastOk = t0 + PlaybackHostHealth.OK_TTL_MS + 1L
        assertEquals(0, PlaybackHostHealth.score("cdn.cold", nowMs = pastOk))
        assertNull(PlaybackHostHealth.latencyMs("cdn.cold", nowMs = pastOk))
        assertEquals(
            0,
            PlaybackHostHealth.scoreProvider("anipm", "https://site.example/", nowMs = pastOk),
        )
        assertNull(
            PlaybackHostHealth.providerLatencyMs("anipm", "https://site.example/", nowMs = pastOk),
        )
        assertNull(PlaybackHostHealth.providerCdnHost("anipm", nowMs = pastOk))
        assertTrue(PlaybackHostHealth.rememberedHosts(nowMs = pastOk).isEmpty())
    }

    @Test
    fun sunkMarkStillClearsAfterHold() {
        PlaybackHostHealth.detach()
        val t0 = 5_000L
        PlaybackHostHealth.note("cdn.sunk", ok = false, nowMs = t0)
        assertEquals(-1_000, PlaybackHostHealth.score("cdn.sunk", nowMs = t0))
        assertEquals(0, PlaybackHostHealth.score("cdn.sunk", nowMs = t0 + PlaybackHostHealth.HOLD_MS + 1))
    }

    @Test
    fun diskReloadKeepsHealthyMarkPastHold() {
        val dir = File.createTempFile("hosts-ok-ttl", "").apply {
            delete()
            mkdirs()
        }
        val t0 = System.currentTimeMillis() - PlaybackHostHealth.HOLD_MS - 60_000L
        PlaybackHostHealth.detach()
        PlaybackHostHealth.attach(dir)
        PlaybackHostHealth.note("cdn.persist-ok", ok = true, latencyMs = 55L, nowMs = t0)
        PlaybackHostHealth.noteProviderCdn("anipm", "cdn.persist-ok", nowMs = t0)
        PlaybackHostHealth.detach()
        PlaybackHostHealth.attach(dir)
        val now = System.currentTimeMillis()
        assertTrue(now - t0 > PlaybackHostHealth.HOLD_MS)
        assertTrue(now - t0 < PlaybackHostHealth.OK_TTL_MS)
        assertTrue(PlaybackHostHealth.score("cdn.persist-ok", nowMs = now) > 0)
        assertEquals(55L, PlaybackHostHealth.latencyMs("cdn.persist-ok", nowMs = now))
        assertEquals("cdn.persist-ok", PlaybackHostHealth.providerCdnHost("anipm", nowMs = now))
        dir.deleteRecursively()
    }
}
