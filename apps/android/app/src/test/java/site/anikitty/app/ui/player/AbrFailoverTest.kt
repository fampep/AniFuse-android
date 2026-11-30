// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbrFailoverTest {
    @Test
    fun capTracksTheSeedWithoutExceedingTwelveHundred() {
        assertEquals(500_000, abrFailoverCapBitrate(200_000))
        assertEquals(1_000_000, abrFailoverCapBitrate(1_000_000))
        assertEquals(1_200_000, abrFailoverCapBitrate(4_000_000))
    }

    @Test
    fun holdIsShorterOnAModestSeed() {
        assertTrue(abrFailoverHoldMs(900_000) < abrFailoverHoldMs(3_500_000))
        assertEquals(2_000L, abrFailoverHoldMs(900_000))
        assertEquals(3_200L, abrFailoverHoldMs(3_500_000))
    }

    @Test
    fun hotRaceDockRttSkipsCapAndShortensHolds() {
        assertTrue(abrFailoverSkipCap(80L))
        assertFalse(abrFailoverSkipCap(200L))
        assertFalse(abrFailoverSkipCap(null))
        assertFalse(abrFailoverSkipCap(0L))
        assertEquals(600L, abrFailoverHoldMs(3_500_000, hostLatencyMs = 90L))
        assertTrue(abrFailoverHoldMs(3_500_000, hostLatencyMs = 200L) < abrFailoverHoldMs(3_500_000))
        assertEquals(700L, abrFailoverReleaseHoldMs(80L))
        assertEquals(500L, abrFailoverClimbHoldMs(80L))
        assertEquals(1_400L, abrFailoverReleaseHoldMs(null))
        assertEquals(1_100L, abrFailoverClimbHoldMs(null))
    }

    @Test
    fun softReleaseSitsBetweenTheCapAndAnUncappedLadder() {
        val seed = 1_500_000
        val release = abrFailoverReleaseBitrate(seed)
        assertTrue(release > abrFailoverCapBitrate(seed))
        assertTrue(release < Int.MAX_VALUE)
        assertEquals(2_400_000, release)
        assertEquals(1_200_000, abrFailoverReleaseBitrate(400_000))
        assertEquals(4_000_000, abrFailoverReleaseBitrate(5_000_000))
        val climb = abrFailoverClimbBitrate(seed)
        assertTrue(climb > release)
        assertTrue(climb < Int.MAX_VALUE)
        assertEquals(4_200_000, climb)
        assertEquals(1_400L, abrFailoverReleaseHoldMs())
        assertEquals(1_100L, abrFailoverClimbHoldMs())
        assertEquals("ABR · HOLD", abrFailoverStatusPill(AbrFailoverPhase.Cap))
        assertEquals("ABR · SOFT", abrFailoverStatusPill(AbrFailoverPhase.Soft))
        assertEquals("ABR · CLIMB", abrFailoverStatusPill(AbrFailoverPhase.Climb))
        assertEquals(null, abrFailoverStatusPill(AbrFailoverPhase.Idle))
    }

    @Test
    fun failoverRungsRespectLiveNetworkCeiling() {
        val seed = 1_500_000
        // Soft must be recomputed after Cap delay — Wi‑Fi → Metered mid-ladder
        // must not keep the unclamped Soft rung (PlayerScreen re-reads latestAbrNetwork).
        val softWifi = abrFailoverCappedBitrate(
            abrFailoverReleaseBitrate(seed),
            AbrNetworkClass.Wifi,
        )
        val softMetered = abrFailoverCappedBitrate(
            abrFailoverReleaseBitrate(seed),
            AbrNetworkClass.Metered,
        )
        assertTrue(softWifi > softMetered)
        assertEquals(2_400_000, softWifi)
        assertEquals(1_200_000, softMetered)
        // Metered — Soft/Climb cannot thrash above 1.2M.
        assertEquals(
            1_200_000,
            abrFailoverCappedBitrate(abrFailoverReleaseBitrate(seed), AbrNetworkClass.Metered),
        )
        assertEquals(
            1_200_000,
            abrFailoverCappedBitrate(abrFailoverClimbBitrate(seed), AbrNetworkClass.Metered),
        )
        // Unmetered cellular — Soft fits; Climb clamps to 2.4M.
        assertEquals(
            2_400_000,
            abrFailoverCappedBitrate(abrFailoverReleaseBitrate(seed), AbrNetworkClass.UnmeteredCellular),
        )
        assertEquals(
            2_400_000,
            abrFailoverCappedBitrate(abrFailoverClimbBitrate(seed), AbrNetworkClass.UnmeteredCellular),
        )
        // Wi‑Fi stays uncapped.
        assertEquals(
            abrFailoverReleaseBitrate(seed),
            abrFailoverCappedBitrate(abrFailoverReleaseBitrate(seed), AbrNetworkClass.Wifi),
        )
        assertEquals(
            abrFailoverClimbBitrate(seed),
            abrFailoverCappedBitrate(abrFailoverClimbBitrate(seed), AbrNetworkClass.Wifi),
        )
        assertEquals(
            abrNetworkLiveMaxVideoBitrate(AbrNetworkClass.Metered),
            abrFailoverCappedBitrate(Int.MAX_VALUE, AbrNetworkClass.Metered),
        )
        assertEquals(Int.MAX_VALUE, abrNetworkLiveMaxVideoBitrate(AbrNetworkClass.Wifi))
        // Weak remembered CDN RTT clamps Soft/Climb even on Wi‑Fi so Cap→Climb
        // cannot thrash a 4K rung over a dying mirror after SoftReplace.
        assertEquals(
            1_200_000,
            abrFailoverCappedBitrate(
                abrFailoverClimbBitrate(seed),
                AbrNetworkClass.Wifi,
                hostRttMs = 600L,
            ),
        )
        assertEquals(
            2_400_000,
            abrFailoverCappedBitrate(
                abrFailoverReleaseBitrate(seed),
                AbrNetworkClass.Wifi,
                hostRttMs = 400L,
            ),
        )
        assertEquals(
            abrFailoverClimbBitrate(seed),
            abrFailoverCappedBitrate(
                abrFailoverClimbBitrate(seed),
                AbrNetworkClass.Wifi,
                hostRttMs = 80L,
            ),
        )
    }

    @Test
    fun reseedMatchesTheSoftCap() {
        assertEquals(1_200_000L, abrFailoverReseedBitrate(4_000_000))
        assertEquals(500_000L, abrFailoverReseedBitrate(100_000))
        assertEquals(1_000_000L, abrFailoverReseedBitrate(1_000_000))
    }

    @Test
    fun reseedOnlyWhenTheCdnHostChanges() {
        assertTrue(abrFailoverShouldReseed("cdn-a.example", "cdn-b.example"))
        assertFalse(abrFailoverShouldReseed("cdn-a.example", "cdn-a.example"))
        assertFalse(abrFailoverShouldReseed(null, "cdn-a.example"))
        assertFalse(abrFailoverShouldReseed("cdn-a.example", null))
        assertFalse(abrFailoverShouldReseed(" CDN-A.example ", "cdn-a.example"))
    }

    @Test
    fun holdThroughSettleWhileRefreshingOrSettling() {
        assertTrue(abrFailoverHoldThroughSettle(refreshingSources = true, settleAfterResolve = false))
        assertTrue(abrFailoverHoldThroughSettle(refreshingSources = false, settleAfterResolve = true))
        assertTrue(abrFailoverHoldThroughSettle(refreshingSources = true, settleAfterResolve = true))
        assertFalse(abrFailoverHoldThroughSettle(refreshingSources = false, settleAfterResolve = false))
    }

    @Test
    fun mayReleaseOnlyWhenSettleAndRefreshClear() {
        assertFalse(abrFailoverMayRelease(refreshingSources = true, settleAfterResolve = false))
        assertFalse(abrFailoverMayRelease(refreshingSources = false, settleAfterResolve = true))
        assertTrue(abrFailoverMayRelease(refreshingSources = false, settleAfterResolve = false))
        assertEquals(200L, ABR_SETTLE_POLL_MS)
    }

    @Test
    fun shouldReclampCeilingOnlyOnUpgradeDuringFailoverPhases() {
        val metered = AbrNetworkClass.Metered
        val cell = AbrNetworkClass.UnmeteredCellular
        val wifi = AbrNetworkClass.Wifi
        assertTrue(
            abrFailoverShouldReclampCeiling(metered, wifi, AbrFailoverPhase.Cap),
        )
        assertTrue(
            abrFailoverShouldReclampCeiling(metered, cell, AbrFailoverPhase.Soft),
        )
        assertTrue(
            abrFailoverShouldReclampCeiling(cell, wifi, AbrFailoverPhase.Climb),
        )
        assertFalse(
            abrFailoverShouldReclampCeiling(wifi, metered, AbrFailoverPhase.Cap),
        )
        assertFalse(
            abrFailoverShouldReclampCeiling(metered, cell, AbrFailoverPhase.Idle),
        )
        assertFalse(
            abrFailoverShouldReclampCeiling(metered, metered, AbrFailoverPhase.Cap),
        )
        assertFalse(
            abrFailoverShouldReclampCeiling(wifi, wifi, AbrFailoverPhase.Soft),
        )
    }
}
