// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostHealthProbeTest {
    @Test
    fun probeUrlRequiresAHostname() {
        assertEquals("https://cdn.example/", hostProbeUrl("CDN.example"))
        assertNull(hostProbeUrl(""))
        assertNull(hostProbeUrl("localhost"))
        assertNull(hostProbeUrl("cdn.example/path"))
    }

    @Test
    fun anyHttpAnswerMeansTheEdgeIsUp() {
        assertTrue(hostProbeOutcome(200, connected = true))
        assertTrue(hostProbeOutcome(403, connected = true))
        assertTrue(hostProbeOutcome(404, connected = true))
        assertFalse(hostProbeOutcome(null, connected = false))
        assertFalse(hostProbeOutcome(null, connected = true))
    }

    @Test
    fun softMissNeverStampsAFailedBackgroundProbe() {
        assertTrue(shouldStampHostProbe(ok = true))
        assertFalse(shouldStampHostProbe(ok = false))
    }

    @Test
    fun stampRulesDifferForHeadAndRangeGet() {
        // HEAD replaces — live edge truth for ABR soft-cap / Race dock.
        assertEquals(
            800L,
            hostProbeLatencyToStamp(
                previousMs = 40L,
                sampleMs = 800L,
                method = HostProbeMethod.Head,
            ),
        )
        assertEquals(
            40L,
            hostProbeLatencyToStamp(
                previousMs = 90L,
                sampleMs = 40L,
                method = HostProbeMethod.Head,
            ),
        )
        // Range-GET still mins so a slow fallback cannot wipe a fast stamp.
        assertEquals(
            40L,
            hostProbeLatencyToStamp(
                previousMs = 40L,
                sampleMs = 800L,
                method = HostProbeMethod.RangeGet,
            ),
        )
        assertEquals(55L, hostProbeLatencyToStamp(previousMs = null, sampleMs = 55L))
    }

    @Test
    fun probeWavePrefersLeadAndSkipsSunkBudget() {
        val healthy = listOf("cdn.new", "cdn.old", "cdn.mid")
        assertEquals(
            listOf("cdn.old", "cdn.new", "cdn.mid"),
            hostsForProbeWave(healthy, preferredHost = "cdn.old", limit = 6),
        )
        assertEquals(
            listOf("cdn.new", "cdn.old"),
            hostsForProbeWave(healthy, preferredHost = null, limit = 2),
        )
        // Preferred not yet healthy still leads — Race dock must re-probe it.
        assertEquals(
            listOf("cdn.sunk"),
            hostsForProbeWave(healthy, preferredHost = "cdn.sunk", limit = 1),
        )
        assertEquals(
            listOf("cdn.sunk", "cdn.new"),
            hostsForProbeWave(healthy, preferredHost = "cdn.sunk", limit = 2),
        )
    }

    @Test
    fun probeWaveKeepsPlaylistHostsAheadOfAffinitySeeds() {
        val healthy = listOf("cdn.hold")
        // On-sheet mirrors beat binge seeds so Sources LEAD · ms is not blank.
        assertEquals(
            listOf("cdn.live", "cdn.hold", "cdn.sib", "cdn.shadow", "seed.a", "seed.b"),
            hostsForProbeWave(
                healthyHostsNewestFirst = healthy,
                preferredHost = "cdn.live",
                playlistHosts = listOf("cdn.sib", "cdn.shadow", "cdn.live"),
                seedHosts = listOf("seed.a", "seed.b", "seed.c", "seed.d"),
                limit = 6,
            ),
        )
        // Dedupes playlist against preferred + healthy.
        assertEquals(
            listOf("cdn.live", "cdn.hold", "cdn.sib"),
            hostsForProbeWave(
                healthyHostsNewestFirst = healthy,
                preferredHost = "cdn.live",
                playlistHosts = listOf("cdn.live", "cdn.hold", "cdn.sib"),
                seedHosts = emptyList(),
                limit = 6,
            ),
        )
        // Playlist alone still warms when healthy ledger is empty.
        assertEquals(
            listOf("cdn.live", "cdn.sib", "play.anien.top"),
            hostsForProbeWave(
                healthyHostsNewestFirst = emptyList(),
                preferredHost = "cdn.live",
                playlistHosts = listOf("cdn.sib"),
                seedHosts = listOf("play.anien.top"),
                limit = 4,
            ),
        )
    }

    @Test
    fun probeWaveKeepsHealthyAheadOfAffinitySeeds() {
        val healthy = listOf("cdn.hold", "cdn.tail")
        // Live HOLD marks keep LEAD/ms badges fresh; affinity fills leftovers.
        assertEquals(
            listOf("cdn.lead", "cdn.hold", "cdn.tail"),
            hostsForProbeWave(
                healthy,
                preferredHost = "cdn.lead",
                seedHosts = listOf("play.anien.top", "cdn.hold", "localhost"),
                limit = 3,
            ),
        )
        // Seeds alone warm the dock after HOLD expires.
        assertEquals(
            listOf("play.anien.top", "cdn.affinity"),
            hostsForProbeWave(
                healthyHostsNewestFirst = emptyList(),
                preferredHost = null,
                seedHosts = listOf("play.anien.top", "cdn.affinity", "play.anien.top"),
                limit = 4,
            ),
        )
        // Quality sheet open: live host + affinity seeds fill the first Race wave
        // even when the short HOLD window has already dropped every remembered CDN.
        assertEquals(
            listOf("cdn.live", "play.anien.top", "cdn.affinity"),
            hostsForProbeWave(
                healthyHostsNewestFirst = emptyList(),
                preferredHost = "cdn.live",
                seedHosts = listOf("play.anien.top", "cdn.affinity"),
                limit = 4,
            ),
        )
        // Six affinity seeds must not starve two healthy playlist CDNs.
        assertEquals(
            listOf("cdn.live", "cdn.hold", "cdn.tail", "seed.a", "seed.b", "seed.c"),
            hostsForProbeWave(
                healthy,
                preferredHost = "cdn.live",
                seedHosts = listOf("seed.a", "seed.b", "seed.c", "seed.d", "seed.e", "seed.f"),
                limit = 6,
            ),
        )
        // Invalid hostnames never steal a slot.
        assertEquals(
            listOf("cdn.hold"),
            hostsForProbeWave(
                healthy,
                preferredHost = "localhost",
                seedHosts = listOf("", "cdn.example/path"),
                limit = 1,
            ),
        )
    }

    @Test
    fun concurrentRefreshJoinsTheActiveFlight() {
        assertTrue(shouldReuseProbeFlight(flightActive = true))
        assertFalse(shouldReuseProbeFlight(flightActive = false))
    }

    @Test
    fun ledgerAdvanceInvalidatesAnActiveFlight() {
        assertTrue(shouldInvalidateProbeFlight(true, flightGeneration = 1L, ledgerGeneration = 2L))
        assertFalse(shouldInvalidateProbeFlight(true, flightGeneration = 2L, ledgerGeneration = 2L))
        assertFalse(shouldInvalidateProbeFlight(false, flightGeneration = 1L, ledgerGeneration = 2L))
        assertTrue(shouldStartProbeFlight(false, flightGeneration = -1L, ledgerGeneration = 0L))
        assertTrue(shouldStartProbeFlight(true, flightGeneration = 1L, ledgerGeneration = 3L))
        assertFalse(shouldStartProbeFlight(true, flightGeneration = 3L, ledgerGeneration = 3L))
    }

    @Test
    fun preferredKickDoesNotJoinABackgroundWave() {
        // Background store refresh (no preferred) must restart for a Race-dock lead.
        assertTrue(
            shouldInvalidateProbeFlightForPreferred(
                flightActive = true,
                flightPreferred = null,
                requestedPreferred = "cdn.lead",
            ),
        )
        assertTrue(
            shouldInvalidateProbeFlightForPreferred(
                flightActive = true,
                flightPreferred = "cdn.other",
                requestedPreferred = "cdn.lead",
            ),
        )
        // Same preferred can coalesce; null request joins any active flight.
        assertFalse(
            shouldInvalidateProbeFlightForPreferred(
                flightActive = true,
                flightPreferred = "cdn.lead",
                requestedPreferred = "cdn.lead",
            ),
        )
        assertFalse(
            shouldInvalidateProbeFlightForPreferred(
                flightActive = true,
                flightPreferred = "cdn.lead",
                requestedPreferred = null,
            ),
        )
    }

    @Test
    fun probeWaveRotateCyclesOverflowPlaylist() {
        val healthy = listOf("cdn.a", "cdn.b", "cdn.c", "cdn.d")
        val playlist = listOf("cdn.sib1", "cdn.sib2", "cdn.sib3", "cdn.sib4")
        // Reserve 2 rotating slots so healthy stamps cannot fill all six.
        // Pin: live + a,b,c. Pool: sib1..sib4,d. Offset 0 takes sib1,sib2.
        val offset0 = hostsForProbeWave(
            healthyHostsNewestFirst = healthy,
            preferredHost = "cdn.live",
            playlistHosts = playlist,
            seedHosts = emptyList(),
            limit = 6,
            rotateOffset = 0,
        )
        assertEquals(
            listOf("cdn.live", "cdn.a", "cdn.b", "cdn.c", "cdn.sib1", "cdn.sib2"),
            offset0,
        )
        val offset1 = hostsForProbeWave(
            healthyHostsNewestFirst = healthy,
            preferredHost = "cdn.live",
            playlistHosts = playlist,
            seedHosts = emptyList(),
            limit = 6,
            rotateOffset = 1,
        )
        assertEquals(
            listOf("cdn.live", "cdn.a", "cdn.b", "cdn.c", "cdn.sib2", "cdn.sib3"),
            offset1,
        )
        val plan = planProbeWave(
            healthyHostsNewestFirst = healthy,
            preferredHost = "cdn.live",
            playlistHosts = playlist,
            limit = 6,
            rotateOffset = 0,
        )
        assertEquals(2, plan.rotateAdvance)
        assertEquals(2, probeWaveNextRotateOffset(0, plan.rotateAdvance))
    }

    @Test
    fun probeWaveSeedsNeverRotateAheadOfHealthy() {
        val healthy = listOf("cdn.hold", "cdn.tail")
        // Even at a high rotate offset, affinity seeds stay behind healthy pins
        // and only fill leftover slots — never eject LEAD marks.
        val wave = hostsForProbeWave(
            healthyHostsNewestFirst = healthy,
            preferredHost = "cdn.lead",
            playlistHosts = emptyList(),
            seedHosts = listOf("seed.a", "seed.b", "seed.c", "seed.d"),
            limit = 4,
            rotateOffset = 99,
        )
        assertEquals(
            listOf("cdn.lead", "cdn.hold", "cdn.tail", "seed.a"),
            wave,
        )
        // Playlist already in healthy must not reserve pins away from LEAD.
        val plan = planProbeWave(
            healthyHostsNewestFirst = listOf("cdn.sib", "cdn.hold"),
            preferredHost = "cdn.live",
            playlistHosts = listOf("cdn.sib", "cdn.hold"),
            seedHosts = listOf("seed.a", "seed.b"),
            limit = 4,
            rotateOffset = 0,
        )
        assertEquals(0, plan.rotateAdvance)
        assertTrue(plan.hosts.contains("cdn.sib"))
        assertTrue(plan.hosts.contains("cdn.hold"))
        assertFalse(plan.hosts.contains("seed.b"))
        // Seed already pinned via healthy must not duplicate when rotatePool empty.
        val deduped = hostsForProbeWave(
            healthyHostsNewestFirst = listOf("cdn.affinity"),
            preferredHost = "cdn.live",
            playlistHosts = emptyList(),
            seedHosts = listOf("cdn.affinity", "seed.fresh"),
            limit = 3,
            rotateOffset = 0,
        )
        assertEquals(listOf("cdn.live", "cdn.affinity", "seed.fresh"), deduped)
        assertEquals(1, deduped.count { it == "cdn.affinity" })
    }

    @Test
    fun probeWaveReservesRotationWhenHealthyWouldFillCap() {
        // Six healthy stamps used to pin the whole wave forever — overflow
        // playlist CDNs must still rotate in after the first kick.
        val healthy = listOf(
            "cdn.h1", "cdn.h2", "cdn.h3", "cdn.h4", "cdn.h5", "cdn.h6",
        )
        val playlist = listOf("cdn.sib1", "cdn.sib2", "cdn.sib3")
        assertEquals(2, probeWaveOverflowReserve(cap = 6, overflowCount = 3))
        assertEquals(0, probeWaveOverflowReserve(cap = 6, overflowCount = 0))
        val offset0 = planProbeWave(
            healthyHostsNewestFirst = healthy,
            preferredHost = "cdn.live",
            playlistHosts = playlist,
            limit = 6,
            rotateOffset = 0,
        )
        assertEquals("cdn.live", offset0.hosts.first())
        assertTrue(offset0.hosts.contains("cdn.sib1"))
        assertEquals(2, offset0.rotateAdvance)
        val offset2 = hostsForProbeWave(
            healthyHostsNewestFirst = healthy,
            preferredHost = "cdn.live",
            playlistHosts = playlist,
            limit = 6,
            rotateOffset = 2,
        )
        assertTrue(offset2.contains("cdn.sib2") || offset2.contains("cdn.sib3"))
        assertFalse(offset2.containsAll(listOf("cdn.h1", "cdn.h2", "cdn.h3", "cdn.h4", "cdn.h5", "cdn.h6")))
    }

    @Test
    fun probeWavePinnedPreferredNeverRotatedOut() {
        val wave = hostsForProbeWave(
            healthyHostsNewestFirst = listOf("cdn.hold"),
            preferredHost = "cdn.live",
            playlistHosts = listOf("cdn.sib1", "cdn.sib2", "cdn.sib3"),
            seedHosts = listOf("seed.a", "seed.b"),
            limit = 3,
            rotateOffset = 99,
        )
        assertEquals("cdn.live", wave.first())
        assertTrue(wave.contains("cdn.hold"))
        // Room for one rotating host — offset 99 wraps into the pool.
        assertEquals(3, wave.size)
    }

    @Test
    fun probeWaveRotateIgnoredWhenUnderLimit() {
        val plan = planProbeWave(
            healthyHostsNewestFirst = listOf("cdn.hold"),
            preferredHost = "cdn.live",
            playlistHosts = listOf("cdn.sib"),
            seedHosts = listOf("seed.a"),
            limit = 6,
            rotateOffset = 3,
        )
        assertEquals(
            listOf("cdn.live", "cdn.hold", "cdn.sib", "seed.a"),
            plan.hosts,
        )
        assertEquals(0, plan.rotateAdvance)
        assertEquals(7, probeWaveNextRotateOffset(7, 0))
    }

    @Test
    fun playlistKickDoesNotJoinAWaveMissingOnSheetHosts() {
        // Post-resolve wave (preferred only) must restart for Quality siblings
        // that fit the capped six.
        assertTrue(
            shouldInvalidateProbeFlightForPlaylist(
                flightActive = true,
                flightHosts = listOf("cdn.live"),
                requestedPlaylistHosts = listOf("cdn.live", "cdn.sib"),
                scheduledWaveHosts = listOf("cdn.live", "cdn.sib"),
            ),
        )
        // Already scheduled via preferred/healthy — join is fine.
        assertFalse(
            shouldInvalidateProbeFlightForPlaylist(
                flightActive = true,
                flightHosts = listOf("cdn.live", "cdn.sib"),
                requestedPlaylistHosts = listOf("cdn.sib"),
                scheduledWaveHosts = listOf("cdn.live", "cdn.sib"),
            ),
        )
        // Overflow playlist host never fit the six — do not thrash cancel/restart.
        assertFalse(
            shouldInvalidateProbeFlightForPlaylist(
                flightActive = true,
                flightHosts = listOf(
                    "cdn.a", "cdn.b", "cdn.c", "cdn.d", "cdn.e", "cdn.f",
                ),
                requestedPlaylistHosts = listOf("cdn.sib", "cdn.overflow"),
                scheduledWaveHosts = listOf(
                    "cdn.a", "cdn.b", "cdn.c", "cdn.d", "cdn.e", "cdn.f",
                ),
            ),
        )
        // Sibling fits the scheduled six but is missing from flight — restart.
        assertTrue(
            shouldInvalidateProbeFlightForPlaylist(
                flightActive = true,
                flightHosts = listOf("cdn.a", "cdn.b", "cdn.c"),
                requestedPlaylistHosts = listOf("cdn.sib"),
                scheduledWaveHosts = listOf("cdn.a", "cdn.b", "cdn.c", "cdn.sib"),
            ),
        )
        // Empty playlist request never invalidates.
        assertFalse(
            shouldInvalidateProbeFlightForPlaylist(
                flightActive = true,
                flightHosts = listOf("cdn.live"),
                requestedPlaylistHosts = emptyList(),
                scheduledWaveHosts = listOf("cdn.live"),
            ),
        )
        assertFalse(
            shouldInvalidateProbeFlightForPlaylist(
                flightActive = false,
                flightHosts = emptyList(),
                requestedPlaylistHosts = listOf("cdn.sib"),
                scheduledWaveHosts = listOf("cdn.sib"),
            ),
        )
    }

    @Test
    fun homeProbePreferredHostMappedThenSelectedAffinity() {
        assertEquals(
            "cdn.mapped",
            homeProbePreferredHost(
                mappedCdn = "CDN.mapped",
                selectedProviderId = "anipm",
                seedProviders = mapOf("cdn.affinity" to "anipm"),
                affinityHosts = listOf("cdn.affinity", "cdn.other"),
            ),
        )
        assertEquals(
            "cdn.affinity",
            homeProbePreferredHost(
                mappedCdn = null,
                selectedProviderId = "anipm",
                seedProviders = mapOf(
                    "cdn.other" to "mmani",
                    "cdn.affinity" to "anipm",
                ),
                affinityHosts = listOf("cdn.other", "cdn.affinity"),
            ),
        )
        assertEquals(
            "cdn.other",
            homeProbePreferredHost(
                mappedCdn = "  ",
                selectedProviderId = "missing",
                seedProviders = mapOf("cdn.affinity" to "anipm"),
                affinityHosts = listOf("cdn.other", "cdn.affinity"),
            ),
        )
        assertNull(
            homeProbePreferredHost(
                mappedCdn = null,
                selectedProviderId = "anipm",
                seedProviders = emptyMap(),
                affinityHosts = emptyList(),
            ),
        )
    }
}
