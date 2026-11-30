// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.ui.player.ShadowPrefetchLane
import site.anikitty.app.ui.player.AbrNetworkClass
import site.anikitty.app.ui.player.shadowPrefetchLane

class CastAwayStandbyWarmTest {
    private val live = PlayableSource(url = "https://live.example/a.m3u8")
    private val standby = PlayableSource(url = "https://standby.example/b.m3u8")
    private val spare = PlayableSource(url = "https://spare.example/c.m3u8")

    @Test
    fun warmAllowedOnlyBrowseAwaySettled() {
        assertTrue(
            castAwayStandbyWarmAllowed(
                casting = true,
                hasScreen = false,
                loadInFlight = false,
                failoverBusy = false,
            ),
        )
        assertFalse(
            castAwayStandbyWarmAllowed(
                casting = true,
                hasScreen = true,
                loadInFlight = false,
                failoverBusy = false,
            ),
        )
        assertFalse(
            castAwayStandbyWarmAllowed(
                casting = true,
                hasScreen = false,
                loadInFlight = true,
                failoverBusy = false,
            ),
        )
        assertFalse(
            castAwayStandbyWarmAllowed(
                casting = true,
                hasScreen = false,
                loadInFlight = false,
                failoverBusy = true,
            ),
        )
        assertFalse(
            castAwayStandbyWarmAllowed(
                casting = false,
                hasScreen = false,
                loadInFlight = false,
                failoverBusy = false,
            ),
        )
    }

    @Test
    fun leadPrefersWarmedStandbyThenShadowThenRace() {
        val playlist = listOf(live, spare, standby)
        assertEquals(
            standby.url,
            castAwayStandbyLead(
                playlist = playlist,
                playingIndex = 0,
                deadHosts = emptySet(),
                peekedStandby = listOf(standby),
                peekedShadow = listOf(spare),
                settledUrl = live.url,
            )?.url,
        )
        assertEquals(
            spare.url,
            castAwayStandbyLead(
                playlist = playlist,
                playingIndex = 0,
                deadHosts = emptySet(),
                peekedStandby = null,
                peekedShadow = listOf(spare),
                settledUrl = live.url,
            )?.url,
        )
        assertEquals(
            standby.url,
            castAwayStandbyLead(
                playlist = playlist,
                playingIndex = 0,
                deadHosts = emptySet(),
                peekedStandby = null,
                peekedShadow = null,
                settledUrl = live.url,
                scoreOf = { host -> if (host == "standby.example") 99 else 1 },
            )?.url,
        )
    }

    @Test
    fun leadSkipsDeadAndSettledHosts() {
        assertNull(
            castAwayStandbyLead(
                playlist = listOf(live, standby),
                playingIndex = 0,
                deadHosts = setOf("standby.example"),
                peekedStandby = listOf(standby),
                peekedShadow = null,
                settledUrl = live.url,
            ),
        )
        assertNull(
            castAwayStandbyLead(
                playlist = listOf(live),
                playingIndex = 0,
                deadHosts = emptySet(),
                peekedStandby = listOf(live),
                peekedShadow = null,
                settledUrl = live.url,
            ),
        )
    }

    @Test
    fun laneNeedsFillWhenEmptyOrSettledDuplicate() {
        assertTrue(castAwayStandbyLaneNeedsFill(null, live.url))
        assertTrue(castAwayStandbyLaneNeedsFill(listOf(live), live.url))
        assertFalse(castAwayStandbyLaneNeedsFill(listOf(standby), live.url))
        assertTrue(castAwayShadowLaneNeedsFill(emptyList(), live.url))
        assertFalse(castAwayShadowLaneNeedsFill(listOf(spare), live.url))
    }

    @Test
    fun planFillsLanesAndPrefetchesColdStandby() {
        val playlist = listOf(live, standby, spare)
        val plan = castAwayStandbyWarmPlan(
            playlist = playlist,
            playingIndex = 0,
            deadHosts = emptySet(),
            peekedStandby = null,
            peekedShadow = null,
            settledUrl = live.url,
            warmUrls = emptySet(),
            warmKeyCount = 0,
            scoreOf = { host -> if (host == "standby.example") 90 else 10 },
        )
        assertEquals(standby.url, plan.fillStandby?.firstOrNull()?.url)
        assertNotNull(plan.fillShadow)
        assertEquals(standby.url, plan.prefetch?.url)
        assertEquals(standby.url, plan.shadowPrefetch?.url)
        assertTrue(plan.siblings.any { it.url == spare.url })
    }

    @Test
    fun planSkipsPrefetchWhenCastRelayAlreadyWarm() {
        val plan = castAwayStandbyWarmPlan(
            playlist = listOf(live, standby),
            playingIndex = 0,
            deadHosts = emptySet(),
            peekedStandby = listOf(standby),
            peekedShadow = listOf(standby),
            settledUrl = live.url,
            warmUrls = setOf(standby.url),
            warmKeyCount = 1,
            scoreOf = { 0 },
        )
        assertNull(plan.fillStandby)
        assertNull(plan.prefetch)
        assertEquals(standby.url, plan.shadowPrefetch?.url)
    }

    @Test
    fun browseAwayShadowPrefetchArmsStandbyWhileCasting() {
        assertEquals(
            ShadowPrefetchLane.Hold,
            shadowPrefetchLane(
                casting = true,
                network = AbrNetworkClass.Wifi,
                standbyReady = true,
                standbyUrl = standby.url,
                nextUrl = null,
                nearCredits = false,
                browseAwayCasting = false,
            ),
        )
        assertEquals(
            ShadowPrefetchLane.StandbyCdn,
            shadowPrefetchLane(
                casting = true,
                network = AbrNetworkClass.Wifi,
                standbyReady = true,
                standbyUrl = standby.url,
                nextUrl = null,
                nearCredits = false,
                browseAwayCasting = true,
            ),
        )
    }

    @Test
    fun rollingForwardWarmTracksLiveCastPlayhead() {
        // Stale exact-hit stamp at 18s must not win over a 45s Cast clock.
        assertEquals(
            45_000L,
            castRollingForwardWarmPlayheadMs(
                liveShadowPositionMs = 0L,
                receiverPlayheadMs = 45_000L,
                rememberedPlayheadMs = 18_000L,
            ),
        )
        // Lagging muted shadow still loses to the live receiver.
        assertEquals(
            45_000L,
            castRollingForwardWarmPlayheadMs(
                liveShadowPositionMs = 20_000L,
                receiverPlayheadMs = 45_000L,
                rememberedPlayheadMs = 18_000L,
            ),
        )
        assertTrue(
            castRollingForwardWarmNeeded(
                rememberedPlayheadMs = 18_000L,
                rememberedSpanMs = 4_000L,
                livePlayheadMs = 45_000L,
            ),
        )
    }
}
