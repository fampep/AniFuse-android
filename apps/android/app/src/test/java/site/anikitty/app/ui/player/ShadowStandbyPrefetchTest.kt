// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowStandbyPrefetchTest {
    @Test
    fun lanePrefersStandbyCdnOverNextEpisode() {
        assertEquals(
            ShadowPrefetchLane.StandbyCdn,
            shadowPrefetchLane(
                casting = false,
                network = AbrNetworkClass.Wifi,
                standbyReady = true,
                standbyUrl = "https://cdn-b/master.m3u8",
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = true,
            ),
        )
    }

    @Test
    fun castHoldsPhoneShadowPrefetch() {
        assertEquals(
            ShadowPrefetchLane.Hold,
            shadowPrefetchLane(
                casting = true,
                network = AbrNetworkClass.Wifi,
                standbyReady = true,
                standbyUrl = "https://cdn-b/master.m3u8",
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = true,
            ),
        )
    }

    @Test
    fun browseAwayCastingArmsStandbyCdn() {
        assertEquals(
            ShadowPrefetchLane.StandbyCdn,
            shadowPrefetchLane(
                casting = true,
                network = AbrNetworkClass.Wifi,
                standbyReady = true,
                standbyUrl = "https://cdn-b/master.m3u8",
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = true,
                browseAwayCasting = true,
            ),
        )
    }

    @Test
    fun meteredSkipsNextEpisodeButKeepsStandby() {
        assertEquals(
            ShadowPrefetchLane.StandbyCdn,
            shadowPrefetchLane(
                casting = false,
                network = AbrNetworkClass.Metered,
                standbyReady = true,
                standbyUrl = "https://cdn-b/master.m3u8",
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = true,
            ),
        )
        assertEquals(
            ShadowPrefetchLane.Hold,
            shadowPrefetchLane(
                casting = false,
                network = AbrNetworkClass.Metered,
                standbyReady = false,
                standbyUrl = null,
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = true,
            ),
        )
    }

    @Test
    fun wifiNearCreditsWarmsNextEpisode() {
        assertEquals(
            ShadowPrefetchLane.NextEpisode,
            shadowPrefetchLane(
                casting = false,
                network = AbrNetworkClass.Wifi,
                standbyReady = false,
                standbyUrl = null,
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = true,
            ),
        )
        assertEquals(
            ShadowPrefetchLane.Hold,
            shadowPrefetchLane(
                casting = false,
                network = AbrNetworkClass.Wifi,
                standbyReady = false,
                standbyUrl = null,
                nextUrl = "https://cdn-next/master.m3u8",
                nearCredits = false,
            ),
        )
    }

    @Test
    fun seekAndReseekPolicyTracksPlayheadWindow() {
        assertEquals(0L, shadowPrefetchSeekMs(ShadowPrefetchLane.NextEpisode, 90_000L))
        assertEquals(
            90_000L - SHADOW_PREFETCH_STANDBY_LEAD_MS,
            shadowPrefetchSeekMs(ShadowPrefetchLane.StandbyCdn, 90_000L),
        )
        assertEquals(0L, shadowPrefetchSeekMs(ShadowPrefetchLane.StandbyCdn, 500L))
        assertTrue(
            shadowPrefetchNeedsReseek(
                lane = ShadowPrefetchLane.StandbyCdn,
                playheadMs = 50_000L,
                shadowPositionMs = 40_000L,
                shadowBufferedMs = 8_000L,
            ),
        )
        assertFalse(
            shadowPrefetchNeedsReseek(
                lane = ShadowPrefetchLane.StandbyCdn,
                playheadMs = 42_000L,
                shadowPositionMs = 40_000L,
                shadowBufferedMs = 10_000L,
            ),
        )
        assertFalse(
            shadowPrefetchNeedsReseek(
                lane = ShadowPrefetchLane.NextEpisode,
                playheadMs = 50_000L,
                shadowPositionMs = 0L,
                shadowBufferedMs = 1_000L,
            ),
        )
    }

    @Test
    fun hotThresholdAndGlassLabels() {
        assertTrue(shadowPrefetchIsHot(SHADOW_PREFETCH_READY_MS))
        assertFalse(shadowPrefetchIsHot(SHADOW_PREFETCH_READY_MS - 1))
        assertEquals(
            "STANDBY · 55ms · BUF",
            glassShadowStandbyPrefetchLabel(55L, prefetchHot = true),
        )
        assertEquals(
            "STANDBY · 55ms",
            glassShadowStandbyPrefetchLabel(55L, prefetchHot = false),
        )
        assertEquals(
            "Shadow buffer hot — near-zero rebuffer",
            failoverGlassSubtitle(PlayerFailoverMode.ShadowInstant, prefetchHot = true),
        )
        assertEquals(
            "Instant shadow lane — no resolve",
            failoverGlassSubtitle(PlayerFailoverMode.ShadowInstant, prefetchHot = false),
        )
        shadowPrefetchLoadControlMs() // validates Media3 invariants
        assertEquals(
            "shadow:12:3:standbycdn",
            shadowPrefetchMediaId(12, 3, ShadowPrefetchLane.StandbyCdn),
        )
        assertTrue(shadowPrefetchUrlsMatch("https://a/x", "https://a/x"))
        assertFalse(shadowPrefetchUrlsMatch("https://a/x", "https://b/x"))
    }

    @Test
    fun offMainCallsHopToMainLooper() {
        // Browse-away Cast warm arms the muted ExoPlayer from its executor;
        // touching the player there threw and killed the app on leave.
        assertEquals(ShadowPrefetchThread.PostToMain, shadowPrefetchThreadRoute(onMainThread = false))
        assertEquals(ShadowPrefetchThread.RunHere, shadowPrefetchThreadRoute(onMainThread = true))
    }
}
