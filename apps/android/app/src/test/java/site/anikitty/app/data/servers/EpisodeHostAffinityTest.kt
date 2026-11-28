// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeHostAffinityTest {
    @Test
    fun boostPutsAffinitySecondAndKeyNamesAudio() {
        val ordered = listOf("pick", "a", "anipm", "b")
        assertEquals(
            listOf("pick", "anipm", "a", "b"),
            boostAffinityProvider(ordered, "anipm") { it },
        )
        assertEquals(ordered, boostAffinityProvider(ordered, null) { it })
        assertEquals(ordered, boostAffinityProvider(ordered, "missing") { it })
        assertEquals("154587:1:sub", EpisodeHostAffinity.key(154587, 1, "sub"))
        assertTrue(EpisodeHostAffinity.key(1, 2, "DUB").endsWith(":dub"))
    }

    @Test
    fun recentHostsAreNewestFirstAndDistinct() {
        val hits = listOf(
            EpisodeHostAffinity.Hit("anipm", "cdn.old", atMs = 100L),
            EpisodeHostAffinity.Hit("mmani", "play.anien.top", atMs = 300L),
            EpisodeHostAffinity.Hit("kaa", "play.anien.top", atMs = 200L),
            EpisodeHostAffinity.Hit("gotaku", "cdn.mid", atMs = 250L),
        )
        assertEquals(
            listOf("play.anien.top", "cdn.mid", "cdn.old"),
            affinityRecentHosts(hits, limit = 6),
        )
        assertEquals(
            listOf("play.anien.top"),
            affinityRecentHosts(hits, limit = 1),
        )
        assertEquals(emptyList<String>(), affinityRecentHosts(hits, limit = 0))
        assertEquals(emptyList<String>(), affinityRecentHosts(emptyList(), limit = 3))
    }

    @Test
    fun seedProviderMapKeepsNewestProviderPerHost() {
        val hits = listOf(
            EpisodeHostAffinity.Hit("anipm", "cdn.old", atMs = 100L),
            EpisodeHostAffinity.Hit("mmani", "play.anien.top", atMs = 300L),
            EpisodeHostAffinity.Hit("kaa", "play.anien.top", atMs = 200L),
            EpisodeHostAffinity.Hit("gotaku", "cdn.mid", atMs = 250L),
            EpisodeHostAffinity.Hit("", "cdn.blank", atMs = 400L),
        )
        val seeds = affinityRecentSeeds(hits, limit = 6)
        assertEquals("play.anien.top", seeds.first { it.providerId == "mmani" }.host)
        // Blank provider hosts stay in the seed wave but never rebind LEAD.
        assertEquals(
            mapOf(
                "play.anien.top" to "mmani",
                "cdn.mid" to "gotaku",
                "cdn.old" to "anipm",
            ),
            affinitySeedProviderMap(seeds),
        )
    }

    @Test
    fun preferredHostForProviderPicksNewestAffinityCdn() {
        val hits = listOf(
            EpisodeHostAffinity.Hit("anipm", "cdn.old", atMs = 100L),
            EpisodeHostAffinity.Hit("anipm", "cdn.fresh", atMs = 400L),
            EpisodeHostAffinity.Hit("mmani", "play.anien.top", atMs = 300L),
            EpisodeHostAffinity.Hit("ANIPM", "cdn.mid", atMs = 250L),
        )
        val seeds = affinityRecentSeeds(hits, limit = 6)
        assertEquals("cdn.fresh", affinityPreferredHostForProvider(seeds, "anipm"))
        assertEquals("play.anien.top", affinityPreferredHostForProvider(seeds, "MMANI"))
        assertEquals(null, affinityPreferredHostForProvider(seeds, "missing"))
        assertEquals(null, affinityPreferredHostForProvider(emptyList(), "anipm"))
        assertEquals(null, affinityPreferredHostForProvider(seeds, "  "))
    }

    @Test
    fun raceDockPreferredHostMappedBeatsAffinity() {
        assertEquals(
            "live.cdn",
            raceDockPreferredHost(mappedCdn = "Live.CDN", affinityHost = "affinity.cdn"),
        )
        assertEquals(
            "affinity.cdn",
            raceDockPreferredHost(mappedCdn = null, affinityHost = "Affinity.CDN"),
        )
        assertEquals(
            "affinity.cdn",
            raceDockPreferredHost(mappedCdn = "  ", affinityHost = "affinity.cdn"),
        )
        assertEquals(null, raceDockPreferredHost(mappedCdn = null, affinityHost = null))
        assertEquals(null, raceDockPreferredHost(mappedCdn = "", affinityHost = "  "))
    }

    @Test
    fun dockPreferredHostStaysInsideSeedProviderMap() {
        // Prefer a provider whose CDN is only inside the wider dock seed window
        // (rank 5 of 12) — outside the default probe-wave limit of 6.
        val hits = (1..12).map { i ->
            EpisodeHostAffinity.Hit(
                providerId = if (i == 5) "anipm" else "other$i",
                host = "cdn.$i.example",
                atMs = i * 100L,
            )
        }
        val limit = ServerCatalog.RACE_DOCK_AFFINITY_SEED_LIMIT
        val preferred = affinityPreferredHostForProvider(
            seeds = affinityRecentSeeds(hits, limit = limit),
            providerId = "anipm",
        )
        assertEquals("cdn.5.example", preferred)
        val providers = affinitySeedProviderMap(affinityRecentSeeds(hits, limit = limit))
        assertEquals("anipm", providers[preferred])
        // Default probe-wave limit of 6 would drop that host — dock kicks must not.
        assertEquals(
            null,
            affinitySeedProviderMap(affinityRecentSeeds(hits, limit = 6))[preferred],
        )
    }
}
