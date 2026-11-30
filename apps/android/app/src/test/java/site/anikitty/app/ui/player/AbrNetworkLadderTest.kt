// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbrNetworkLadderTest {

    @Test
    fun abrNetworkClassMapsConnectivityFlags() {
        assertEquals(
            AbrNetworkClass.Offline,
            abrNetworkClass(hasInternet = false, isWifi = false, isMetered = true),
        )
        assertEquals(
            AbrNetworkClass.Wifi,
            abrNetworkClass(hasInternet = true, isWifi = true, isMetered = false),
        )
        assertEquals(
            AbrNetworkClass.Wifi,
            abrNetworkClass(hasInternet = true, isWifi = true, isMetered = true),
        )
        assertEquals(
            AbrNetworkClass.Metered,
            abrNetworkClass(hasInternet = true, isWifi = false, isMetered = true),
        )
        assertEquals(
            AbrNetworkClass.UnmeteredCellular,
            abrNetworkClass(hasInternet = true, isWifi = false, isMetered = false),
        )
    }

    @Test
    fun wifiLoadControlMatchesLegacyDefaultsWithoutRtt() {
        val wifi = abrLoadControlMs(AbrNetworkClass.Wifi)
        assertEquals(2_000, wifi.minBufferMs)
        assertEquals(50_000, wifi.maxBufferMs)
        assertEquals(320, wifi.bufferForPlaybackMs)
        assertEquals(800, wifi.bufferForPlaybackAfterRebufferMs)
        assertEquals(40_000, wifi.backBufferMs)
    }

    @Test
    fun hotRttShortensWifiStartupBuffers() {
        val cold = abrLoadControlMs(AbrNetworkClass.Wifi, hostRttMs = null)
        val hot = abrLoadControlMs(AbrNetworkClass.Wifi, hostRttMs = 80L)
        assertTrue(hot.bufferForPlaybackMs < cold.bufferForPlaybackMs)
        assertTrue(hot.bufferForPlaybackAfterRebufferMs < cold.bufferForPlaybackAfterRebufferMs)
        assertEquals(200, hot.bufferForPlaybackMs)
        assertEquals(600, hot.bufferForPlaybackAfterRebufferMs)
    }

    @Test
    fun meteredRaisesMinAndShrinksMaxBuffers() {
        val wifi = abrLoadControlMs(AbrNetworkClass.Wifi)
        val metered = abrLoadControlMs(AbrNetworkClass.Metered)
        assertTrue(metered.minBufferMs > wifi.minBufferMs)
        assertTrue(metered.maxBufferMs < wifi.maxBufferMs)
        assertTrue(metered.bufferForPlaybackAfterRebufferMs > wifi.bufferForPlaybackAfterRebufferMs)
        assertTrue(metered.backBufferMs < wifi.backBufferMs)
    }

    @Test
    fun everyNetworkProfileSatisfiesMedia3Invariants() {
        for (network in AbrNetworkClass.entries) {
            for (rtt in listOf(null, 80L, 200L, 500L)) {
                requireAbrLoadControlValid(abrLoadControlMs(network, rtt))
            }
        }
    }

    @Test
    fun meteredAdaptiveClimbsSlowerAndDumpsFasterThanWifi() {
        val wifi = abrAdaptiveWindows(AbrNetworkClass.Wifi)
        val metered = abrAdaptiveWindows(AbrNetworkClass.Metered)
        assertTrue(metered.minDurationForQualityIncreaseMs > wifi.minDurationForQualityIncreaseMs)
        assertTrue(metered.maxDurationForQualityDecreaseMs < wifi.maxDurationForQualityDecreaseMs)
        assertTrue(metered.bandwidthFraction < wifi.bandwidthFraction)
    }

    @Test
    fun hotRttTightensWifiAdaptiveClimbWindow() {
        val cold = abrAdaptiveWindows(AbrNetworkClass.Wifi, hostRttMs = null)
        val hot = abrAdaptiveWindows(AbrNetworkClass.Wifi, hostRttMs = 90L)
        assertTrue(hot.minDurationForQualityIncreaseMs < cold.minDurationForQualityIncreaseMs)
        assertTrue(hot.bandwidthFraction > cold.bandwidthFraction)
    }

    @Test
    fun abrSeedBitrateClampsMeteredAndCellular() {
        assertEquals(4_000_000, abrSeedBitrate(4_000_000, AbrNetworkClass.Wifi))
        assertEquals(2_400_000, abrSeedBitrate(4_000_000, AbrNetworkClass.UnmeteredCellular))
        assertEquals(1_200_000, abrSeedBitrate(4_000_000, AbrNetworkClass.Metered))
        assertEquals(800_000, abrSeedBitrate(4_000_000, AbrNetworkClass.Offline))
        assertEquals(500_000, abrSeedBitrate(500_000, AbrNetworkClass.Metered))
    }

    @Test
    fun abrNetworkStatusPillStaysQuietOnWifi() {
        assertNull(abrNetworkStatusPill(AbrNetworkClass.Wifi))
        assertEquals("ABR · NET · CELL", abrNetworkStatusPill(AbrNetworkClass.UnmeteredCellular))
        assertEquals("ABR · NET · METERED", abrNetworkStatusPill(AbrNetworkClass.Metered))
        assertEquals("ABR · NET · OFFLINE", abrNetworkStatusPill(AbrNetworkClass.Offline))
    }

    @Test
    fun hostPathCeilingClampsWeakMirrorsEvenOnWifi() {
        assertEquals(Int.MAX_VALUE, abrHostPathCeilingBps(null))
        assertEquals(Int.MAX_VALUE, abrHostPathCeilingBps(0L))
        assertEquals(Int.MAX_VALUE, abrHostPathCeilingBps(80L))
        assertEquals(4_800_000, abrHostPathCeilingBps(200L))
        assertEquals(2_400_000, abrHostPathCeilingBps(400L))
        assertEquals(1_200_000, abrHostPathCeilingBps(600L))
        // Path ∩ network — weak Wi‑Fi mirror hard-caps; metered stays tighter.
        assertEquals(1_200_000, abrPathMaxVideoBitrate(AbrNetworkClass.Wifi, 600L))
        assertEquals(2_400_000, abrPathMaxVideoBitrate(AbrNetworkClass.Wifi, 400L))
        assertEquals(Int.MAX_VALUE, abrPathMaxVideoBitrate(AbrNetworkClass.Wifi, 90L))
        assertEquals(1_200_000, abrPathMaxVideoBitrate(AbrNetworkClass.Metered, 90L))
        assertEquals(800_000, abrPathMaxVideoBitrate(AbrNetworkClass.Offline, 600L))
        assertTrue(abrPathLiveShouldCap(AbrNetworkClass.Wifi, 600L))
        assertFalse(abrPathLiveShouldCap(AbrNetworkClass.Wifi, 90L))
        assertEquals("ABR · PATH · WEAK", abrPathStatusPill(AbrNetworkClass.Wifi, 600L))
        assertEquals("ABR · PATH · HOLD", abrPathStatusPill(AbrNetworkClass.Wifi, 400L))
        assertEquals("ABR · PATH · SOFT", abrPathStatusPill(AbrNetworkClass.Wifi, 200L))
        assertNull(abrPathStatusPill(AbrNetworkClass.Wifi, 90L))
        assertEquals("ABR · NET · METERED", abrPathStatusPill(AbrNetworkClass.Metered, 90L))
    }

    @Test
    fun everyAdaptiveProfileSatisfiesMedia3RetainInvariant() {
        for (network in AbrNetworkClass.entries) {
            for (rtt in listOf(null, 80L, 200L, 500L)) {
                requireAbrAdaptiveValid(abrAdaptiveWindows(network, rtt))
            }
        }
    }

    @Test
    fun offlineRetainIsAtLeastQualityIncrease() {
        val offline = abrAdaptiveWindows(AbrNetworkClass.Offline)
        assertTrue(offline.minDurationToRetainAfterDiscardMs >= offline.minDurationForQualityIncreaseMs)
        assertEquals(7_000, offline.minDurationToRetainAfterDiscardMs)
    }

    @Test
    fun liveCeilingUsesFixedNetworkCapsNotPrefs() {
        // Fixed caps — must not follow last_video_bitrate or rebinds ratchet down.
        assertEquals(Int.MAX_VALUE, abrNetworkLiveCeilingBps(AbrNetworkClass.Wifi))
        assertEquals(2_400_000, abrNetworkLiveCeilingBps(AbrNetworkClass.UnmeteredCellular))
        assertEquals(1_200_000, abrNetworkLiveCeilingBps(AbrNetworkClass.Metered))
        assertEquals(800_000, abrNetworkLiveCeilingBps(AbrNetworkClass.Offline))
        // Cold abrSeedBitrate still clamps prefs; live path stays class-fixed.
        assertEquals(500_000, abrSeedBitrate(500_000, AbrNetworkClass.Metered))
        assertEquals(1_200_000, abrNetworkLiveCeilingBps(AbrNetworkClass.Metered))
    }

    @Test
    fun networkShouldRebindOnlyOnClassChange() {
        assertTrue(
            abrNetworkShouldRebind(AbrNetworkClass.Wifi, AbrNetworkClass.Metered),
        )
        assertFalse(
            abrNetworkShouldRebind(AbrNetworkClass.Wifi, AbrNetworkClass.Wifi),
        )
        assertTrue(
            abrNetworkShouldRebind(
                AbrNetworkClass.Metered,
                AbrNetworkClass.UnmeteredCellular,
            ),
        )
    }

    @Test
    fun liveCapAppliesOnlyOffWifi() {
        assertFalse(abrNetworkLiveShouldCap(AbrNetworkClass.Wifi))
        assertTrue(abrNetworkLiveShouldCap(AbrNetworkClass.UnmeteredCellular))
        assertTrue(abrNetworkLiveShouldCap(AbrNetworkClass.Metered))
        assertTrue(abrNetworkLiveShouldCap(AbrNetworkClass.Offline))
        assertEquals(Int.MAX_VALUE, abrNetworkLiveMaxVideoBitrate(AbrNetworkClass.Wifi))
        assertEquals(1_200_000, abrNetworkLiveMaxVideoBitrate(AbrNetworkClass.Metered))
        assertEquals(
            2_400_000,
            abrNetworkLiveMaxVideoBitrate(AbrNetworkClass.UnmeteredCellular),
        )
        assertEquals(800_000, abrNetworkLiveMaxVideoBitrate(AbrNetworkClass.Offline))
    }

    @Test
    fun castMaxHeightNullOnWifi_480Metered_720Cellular_360Offline() {
        assertEquals(null, abrNetworkCastMaxHeight(AbrNetworkClass.Wifi))
        assertEquals(720, abrNetworkCastMaxHeight(AbrNetworkClass.UnmeteredCellular))
        assertEquals(480, abrNetworkCastMaxHeight(AbrNetworkClass.Metered))
        assertEquals(360, abrNetworkCastMaxHeight(AbrNetworkClass.Offline))
        // Bitrate → HLS height buckets mirror phone path ceilings.
        assertEquals(null, abrBitrateToCastMaxHeight(Int.MAX_VALUE))
        assertEquals(1080, abrBitrateToCastMaxHeight(4_800_000))
        assertEquals(720, abrBitrateToCastMaxHeight(2_400_000))
        assertEquals(480, abrBitrateToCastMaxHeight(1_200_000))
        assertEquals(360, abrBitrateToCastMaxHeight(800_000))
    }

    @Test
    fun castMaxHeightIntersectsHostPathCeilingLikePhoneAbr() {
        // Weak Wi‑Fi mirror SoftReplace cannot thrash 4K while phone ABR is clamped.
        assertEquals(480, abrNetworkCastMaxHeight(AbrNetworkClass.Wifi, hostRttMs = 600L))
        assertEquals(720, abrNetworkCastMaxHeight(AbrNetworkClass.Wifi, hostRttMs = 400L))
        assertEquals(1080, abrNetworkCastMaxHeight(AbrNetworkClass.Wifi, hostRttMs = 200L))
        assertEquals(null, abrNetworkCastMaxHeight(AbrNetworkClass.Wifi, hostRttMs = 90L))
        // Metered stays tighter than a soft path; Offline floors at 360.
        assertEquals(480, abrNetworkCastMaxHeight(AbrNetworkClass.Metered, hostRttMs = 90L))
        assertEquals(480, abrNetworkCastMaxHeight(AbrNetworkClass.Metered, hostRttMs = 600L))
        assertEquals(360, abrNetworkCastMaxHeight(AbrNetworkClass.Offline, hostRttMs = 600L))
        assertEquals(720, abrNetworkCastMaxHeight(AbrNetworkClass.UnmeteredCellular, hostRttMs = 90L))
        assertEquals(480, abrNetworkCastMaxHeight(AbrNetworkClass.UnmeteredCellular, hostRttMs = 600L))
    }

    @Test
    fun failoverUpgradeReclampsWhenIdleRebindBlocked() {
        assertFalse(abrNetworkLiveRebindAllowed(AbrFailoverPhase.Cap))
        assertTrue(
            abrFailoverShouldReclampCeiling(
                AbrNetworkClass.Metered,
                AbrNetworkClass.Wifi,
                AbrFailoverPhase.Cap,
            ),
        )
        val seed = 1_500_000
        val softOnWifi = abrFailoverCappedBitrate(
            abrFailoverReleaseBitrate(seed),
            AbrNetworkClass.Wifi,
        )
        val softOnMetered = abrFailoverCappedBitrate(
            abrFailoverReleaseBitrate(seed),
            AbrNetworkClass.Metered,
        )
        assertTrue(softOnWifi > softOnMetered)
    }

    @Test
    fun wifiClearsLiveCapWhenIdle() {
        assertTrue(abrNetworkLiveRebindAllowed(AbrFailoverPhase.Idle))
        assertFalse(abrNetworkLiveRebindAllowed(AbrFailoverPhase.Cap))
        assertFalse(abrNetworkLiveRebindAllowed(AbrFailoverPhase.Soft))
        assertFalse(abrNetworkLiveRebindAllowed(AbrFailoverPhase.Climb))
        // Idle + Wi‑Fi → clear path (no live cap).
        assertTrue(
            abrNetworkLiveRebindAllowed(AbrFailoverPhase.Idle) &&
                !abrNetworkLiveShouldCap(AbrNetworkClass.Wifi),
        )
        // Idle + metered → apply ceiling.
        assertTrue(
            abrNetworkLiveRebindAllowed(AbrFailoverPhase.Idle) &&
                abrNetworkLiveShouldCap(AbrNetworkClass.Metered),
        )
    }

    @Test
    fun abrWifiLikeSurvivesVpnOnlyActiveNetwork() {
        // VPN-only active + unmetered → Wi‑Fi ladder (home Wi‑Fi under VPN).
        assertTrue(
            abrWifiLike(
                activeHasWifiOrEthernet = false,
                activeHasVpn = true,
                isMetered = false,
                anyNetworkWifiOrEthernet = false,
            ),
        )
        // Sibling Wi‑Fi while VPN is active (underlay).
        assertTrue(
            abrWifiLike(
                activeHasWifiOrEthernet = false,
                activeHasVpn = true,
                isMetered = true,
                anyNetworkWifiOrEthernet = true,
            ),
        )
        // Metered VPN without Wi‑Fi underneath → not Wi‑Fi.
        assertTrue(
            !abrWifiLike(
                activeHasWifiOrEthernet = false,
                activeHasVpn = true,
                isMetered = true,
                anyNetworkWifiOrEthernet = false,
            ),
        )
        // Sibling Wi‑Fi with NO VPN while metered cellular is default → not Wi‑Fi.
        assertTrue(
            !abrWifiLike(
                activeHasWifiOrEthernet = false,
                activeHasVpn = false,
                isMetered = true,
                anyNetworkWifiOrEthernet = true,
            ),
        )
    }
}
