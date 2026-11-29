// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGlassQualityTest {
    @Test
    fun chipRowStickyScrollAndFocusPreferSelected() {
        val ids = listOf("auto", "1080p", "720p", "480p", "360p")
        assertEquals(0, glassChipRowSelectedIndex(ids, "auto"))
        assertEquals(3, glassChipRowSelectedIndex(ids, "480p"))
        assertEquals(4, glassChipRowSelectedIndex(ids, "360P"))
        assertEquals(0, glassChipRowSelectedIndex(ids, "missing"))
        assertTrue(glassChipRowClaimsInitialFocus(selected = true))
        assertFalse(glassChipRowClaimsInitialFocus(selected = false))
        // Miss → selectedIndex 0; first chip still claims TV focus.
        assertTrue(glassChipRowClaimsInitialFocusAt(index = 0, selectedIndex = 0))
        assertFalse(glassChipRowClaimsInitialFocusAt(index = 1, selectedIndex = 0))
        assertTrue(glassChipRowClaimsInitialFocusAt(index = 3, selectedIndex = 3))
        assertFalse(glassChipRowClaimsInitialFocusAt(index = -1, selectedIndex = 0))
        // Duplicate ids stay distinct under key(id+index).
        assertTrue(
            glassChipRowItemKey("lang:en|english", 0) !=
                glassChipRowItemKey("lang:en|english", 1),
        )
        assertEquals("0\u0000auto", glassChipRowItemKey("auto", 0))
        val widths = listOf(80f, 90f, 90f, 90f, 90f)
        // Selected already fully visible → 0.
        assertEquals(
            0,
            glassChipRowScrollOffsetPx(
                selectedIndex = 0,
                chipWidthsPx = widths,
                spacingPx = 8f,
                viewportPx = 360f,
            ),
        )
        // Last chip past a narrow viewport → scroll so it stays visible.
        val last = glassChipRowScrollOffsetPx(
            selectedIndex = 4,
            chipWidthsPx = widths,
            spacingPx = 8f,
            viewportPx = 200f,
        )
        assertTrue(last > 0)
        // Empty widths / zero viewport → 0.
        assertEquals(
            0,
            glassChipRowScrollOffsetPx(
                selectedIndex = 1,
                chipWidthsPx = emptyList(),
                spacingPx = 8f,
                viewportPx = 200f,
            ),
        )
        assertEquals(
            0,
            glassChipRowScrollOffsetPx(
                selectedIndex = 1,
                chipWidthsPx = widths,
                spacingPx = 8f,
                viewportPx = 0f,
            ),
        )
    }

    @Test
    fun resolutionChipLabelsStayCompact() {
        assertEquals("Auto", glassResolutionChipLabel("Auto (best available)"))
        assertEquals("Auto · 1080p", glassResolutionChipLabel("Auto · 1080p"))
        assertEquals("1080p", glassResolutionChipLabel("Full HD 1080p"))
        assertEquals("720p", glassResolutionChipLabel("720P"))
        assertEquals("1080p, selected", glassResolutionChipDescription("1080p", selected = true))
        assertEquals("720p", glassResolutionChipDescription("720p", selected = false))
    }

    @Test
    fun autoLabelUsesLiveRenderedHeight() {
        assertEquals("Auto", glassAutoResolutionLabel(0))
        assertEquals("Auto · 720p", glassAutoResolutionLabel(720))
        assertEquals("Auto · 1080p", glassAutoResolutionLabel(1080))
        assertEquals("Auto · 1440p", glassAutoResolutionLabel(1440))
        assertEquals("Auto · 2160p", glassAutoResolutionLabel(2160))
        assertEquals("Auto · 480p", glassAutoResolutionLabel(480))
        // Only selected Auto rewrites; locked chips ignore live height.
        assertEquals(
            "Auto · 1080p",
            glassResolutionOptionLabel(
                id = "auto",
                rawLabel = "Auto (best available)",
                selectedId = "auto",
                renderedHeight = 1080,
            ),
        )
        assertEquals(
            "Auto (best available)",
            glassResolutionOptionLabel(
                id = "auto",
                rawLabel = "Auto (best available)",
                selectedId = "720p",
                renderedHeight = 1080,
            ),
        )
        assertEquals(
            "720p · Cast",
            glassResolutionOptionLabel(
                id = "720p",
                rawLabel = "720p · Cast",
                selectedId = "auto",
                renderedHeight = 1080,
            ),
        )
        assertEquals(
            "1080p",
            glassResolutionOptionLabel(
                id = "1080p",
                rawLabel = "1080p",
                selectedId = "1080p",
                renderedHeight = 720,
            ),
        )
    }

    @Test
    fun sourceMetaAndRttStayReadable() {
        assertEquals(
            "AniPM · 1080p · SUB",
            glassSourceMetaLine("AniPM", "1080p", "SUB"),
        )
        assertEquals(
            "English",
            glassSourceMetaLine(null, null, null, subtitleFallback = "English"),
        )
        assertEquals("120ms", glassSourceRttLabel(120L))
        assertEquals("1.2s", glassSourceRttLabel(1200L))
        assertNull(glassSourceRttLabel(null))
        assertNull(glassSourceRttLabel(0L))
    }

    @Test
    fun standbyResumeNeverRegressesBelowSeekIntent() {
        // Live player wins when it is ahead of a lagging playhead stamp.
        assertEquals(1_200_000L, glassStandbyResumeMs(1_200_000L, playheadMs = 30_000L))
        // Forward scrub intent wins when ExoPlayer has not landed yet.
        assertEquals(900_000L, glassStandbyResumeMs(120_000L, playheadMs = 900_000L))
        // Null / negative player falls back to playhead.
        assertEquals(45_000L, glassStandbyResumeMs(null, playheadMs = 45_000L))
        assertEquals(45_000L, glassStandbyResumeMs(-1L, playheadMs = 45_000L))
        // Both unusable → 0 (never rewind to a negative stamp).
        assertEquals(0L, glassStandbyResumeMs(null, playheadMs = -5L))
        assertEquals(0L, glassStandbyResumeMs(-1L, playheadMs = -5L))
    }

    @Test
    fun sourcePulseAndShadowStandbyMatchRaceDock() {
        assertEquals(
            "LEAD · 40ms",
            glassSourcePulseLabel(selected = true, latencyMs = 40L, score = 900),
        )
        assertEquals(
            "42ms",
            glassSourcePulseLabel(selected = false, latencyMs = 42L, score = 900),
        )
        assertEquals(
            "HOT",
            glassSourcePulseLabel(selected = false, latencyMs = null, score = 900),
        )
        assertEquals(
            "DOWN",
            glassSourcePulseLabel(selected = false, latencyMs = null, score = -1, cold = true),
        )
        assertEquals("STANDBY", glassShadowStandbyLabel(null))
        assertEquals("Looking for a fresh stream…", glassRefreshOverlayTitle(null))
        assertEquals("Looking for a fresh stream…", glassRefreshOverlayTitle("  "))
        assertEquals("Switching source · cdn-dead", glassRefreshOverlayTitle("cdn-dead"))
        assertEquals("Handing off to standby", glassRefreshOverlayMeta(shadowReady = true))
        assertEquals("Probing the next healthy CDN", glassRefreshOverlayMeta(shadowReady = false))
        assertEquals("STANDBY · 55ms", glassShadowStandbyLabel(55L))
        assertEquals(
            "AniPM · 1080p · SUB · failover",
            glassShadowStandbyMeta("AniPM", "1080p", "SUB"),
        )
        assertEquals(
            "AniPM · 1080p · SUB · failover · buffered",
            glassShadowStandbyMeta("AniPM", "1080p", "SUB", prefetchHot = true),
        )
        assertEquals("Failover standby", glassShadowStandbyMeta(null, null, null))
        assertEquals(
            "ani.pm · 1080p · SUB · STANDBY · 55ms",
            glassTheaterStatusWithShadow(
                baseParts = listOf("ani.pm", "1080p · SUB"),
                shadowReady = true,
                standbyLatencyMs = 55L,
            ),
        )
        assertEquals(
            "ani.pm · 1080p · SUB · STANDBY · 55ms · BUF",
            glassTheaterStatusWithShadow(
                baseParts = listOf("ani.pm", "1080p · SUB"),
                shadowReady = true,
                standbyLatencyMs = 55L,
                prefetchHot = true,
            ),
        )
        assertEquals(
            "ani.pm · 1080p · SUB",
            glassTheaterStatusWithShadow(
                baseParts = listOf("ani.pm", "1080p · SUB"),
                shadowReady = false,
                standbyLatencyMs = 55L,
            ),
        )
    }

    @Test
    fun glassSourceProbeHostsExtractsValidCdns() {
        assertEquals(
            listOf("cdn.a.example", "cdn.b.example", "cdn.shadow.example"),
            glassSourceProbeHosts(
                urls = listOf(
                    "https://CDN.a.example/master.m3u8",
                    "https://cdn.b.example/v.mp4",
                    "https://cdn.a.example/again.m3u8",
                    "",
                    "not-a-url",
                ),
                extraHost = "cdn.shadow.example",
            ),
        )
        assertEquals(
            emptyList<String>(),
            glassSourceProbeHosts(urls = listOf("", "localhost"), extraHost = "localhost"),
        )
    }

    @Test
    fun glassSourcesPreferredHostSkipsColdSiteHostname() {
        assertEquals(
            listOf("ani.pm", "anipm"),
            glassSourcesProviderKeys("ani.pm"),
        )
        assertEquals(
            "cdn.anipm.example",
            glassSourcesMappedCdn("AniPM") { id ->
                if (id == "anipm") "cdn.anipm.example" else null
            },
        )
        // Mapped CDN with live RTT wins over a cold brand-page host.
        assertEquals(
            "cdn.mapped",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                mappedCdn = "cdn.mapped",
                mappedLatencyMs = 55L,
                playlistHosts = listOf("cdn.playlist"),
                affinityHosts = listOf("cdn.affinity"),
                shadowHost = "cdn.shadow",
            ),
        )
        // Brand-page mapped binding (no RTT) must not beat STANDBY / playlist.
        assertEquals(
            "cdn.shadow",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                mappedCdn = "ani.pm",
                mappedLatencyMs = null,
                playlistHosts = listOf("ani.pm", "cdn.playlist"),
                affinityHosts = listOf("cdn.affinity"),
                shadowHost = "cdn.shadow",
                shadowStandbyAgeMs = 1_000L,
            ),
        )
        // Live RTT on the playing host beats shadow / playlist.
        assertEquals(
            "cdn.live",
            glassSourcesPreferredHost(
                playingHost = "cdn.live",
                playingLatencyMs = 42L,
                mappedCdn = null,
                playlistHosts = listOf("cdn.playlist"),
                shadowHost = "cdn.shadow",
            ),
        )
        // Cold brand page → fresh shadow, then sibling playlist, then affinity.
        assertEquals(
            "cdn.shadow",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                playlistHosts = listOf("ani.pm", "cdn.playlist"),
                affinityHosts = listOf("cdn.affinity"),
                shadowHost = "cdn.shadow",
                shadowStandbyAgeMs = 1_000L,
            ),
        )
        assertEquals(
            "cdn.playlist",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                playlistHosts = listOf("ani.pm", "cdn.playlist"),
                affinityHosts = listOf("cdn.affinity"),
                shadowHost = null,
            ),
        )
        assertEquals(
            "cdn.affinity",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                playlistHosts = listOf("ani.pm"),
                affinityHosts = listOf("cdn.affinity"),
                shadowHost = null,
            ),
        )
        // Cold mapped that differs from playing still beats cold site last.
        assertEquals(
            "cdn.mapped",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                mappedCdn = "cdn.mapped",
                mappedLatencyMs = null,
                playlistHosts = emptyList(),
                affinityHosts = emptyList(),
                shadowHost = null,
            ),
        )
        assertEquals(
            "ani.pm",
            glassSourcesPreferredHost(
                playingHost = "ani.pm",
                playingLatencyMs = null,
                playlistHosts = emptyList(),
                affinityHosts = emptyList(),
                shadowHost = null,
            ),
        )
        assertNull(
            glassSourcesPreferredHost(
                playingHost = null,
                playingLatencyMs = null,
            ),
        )
    }

    @Test
    fun playlistPreferredHostPicksHighestRaceScore() {
        val hosts = listOf("cdn-cold.example", "cdn-hot.example", "cdn-mid.example")
        assertEquals(
            "cdn-hot.example",
            glassSourcesPlaylistPreferredHost(
                playlistHosts = hosts,
                playing = "cdn-a.example",
                mapped = "",
                scoreOf = {
                    when (it) {
                        "cdn-hot.example" -> 900
                        "cdn-mid.example" -> 400
                        else -> -1
                    }
                },
            ),
        )
        // Equal scores → earlier playlist index.
        assertEquals(
            "cdn-cold.example",
            glassSourcesPlaylistPreferredHost(
                playlistHosts = hosts,
                playing = "cdn-a.example",
                mapped = "",
                scoreOf = { 10 },
            ),
        )
        // PreferredHost path uses Race score, not forward resolve order.
        assertEquals(
            "cdn-hot.example",
            glassSourcesPreferredHost(
                playingHost = "cdn-a.example",
                playingLatencyMs = null,
                playlistHosts = listOf("cdn-cold.example", "cdn-hot.example"),
                shadowHost = null,
                scoreOf = { if (it == "cdn-hot.example") 500 else 0 },
            ),
        )
    }

    @Test
    fun glassSourcesPreferredHostKickGatesShadowOnStandbyFreshness() {
        val freshMs = 1_000L
        // Fresh, different-host shadow wins over playlist.
        assertEquals(
            "cdn-shadow.example",
            glassSourcesPreferredHost(
                playingHost = "cdn-play.example",
                playingLatencyMs = null,
                playlistHosts = listOf("cdn-sibling.example"),
                shadowHost = "cdn-shadow.example",
                shadowStandbyAgeMs = freshMs,
            ),
        )
        // Stale shadow falls through to playlist sibling.
        assertEquals(
            "cdn-sibling.example",
            glassSourcesPreferredHost(
                playingHost = "cdn-play.example",
                playingLatencyMs = null,
                playlistHosts = listOf("cdn-sibling.example"),
                shadowHost = "cdn-shadow.example",
                shadowStandbyAgeMs = SHADOW_FRESH_MS + 1,
            ),
        )
        // Same-host shadow is skipped.
        assertEquals(
            "cdn-sibling.example",
            glassSourcesPreferredHost(
                playingHost = "cdn-play.example",
                playingLatencyMs = null,
                playlistHosts = listOf("cdn-sibling.example"),
                shadowHost = "cdn-play.example",
                shadowStandbyAgeMs = freshMs,
            ),
        )
        // Live RTT on playing host still beats a fresh shadow.
        assertEquals(
            "cdn-play.example",
            glassSourcesPreferredHost(
                playingHost = "cdn-play.example",
                playingLatencyMs = 42L,
                playlistHosts = listOf("cdn-sibling.example"),
                shadowHost = "cdn-shadow.example",
                shadowStandbyAgeMs = freshMs,
            ),
        )
        // Null shadow unchanged — playlist wins.
        assertEquals(
            "cdn-sibling.example",
            glassSourcesPreferredHost(
                playingHost = "cdn-play.example",
                playingLatencyMs = null,
                playlistHosts = listOf("cdn-sibling.example"),
                shadowHost = null,
                shadowStandbyAgeMs = -1L,
            ),
        )
        assertNull(
            glassSourcesShadowPreferredForKick(
                playingHost = "cdn-play.example",
                shadowHost = "cdn-shadow.example",
                standbyAgeMs = SHADOW_FRESH_MS + 1,
            ),
        )
        assertEquals(
            "cdn-shadow.example",
            glassSourcesShadowPreferredForKick(
                playingHost = "cdn-play.example",
                shadowHost = "cdn-shadow.example",
                standbyAgeMs = freshMs,
            ),
        )
    }

    @Test
    fun glassSourcesSectionLabelPrefersLiveOverAffinity() {
        assertEquals(
            "Sources · Live race",
            glassSourcesSectionLabel(playlistHostCount = 2, affinityWarm = true),
        )
        assertEquals(
            "Sources · Affinity race",
            glassSourcesSectionLabel(playlistHostCount = 0, affinityWarm = true),
        )
        assertEquals(
            "Sources",
            glassSourcesSectionLabel(playlistHostCount = 0, affinityWarm = false),
        )
    }

    @Test
    fun sourceRowsPinPlayingThenRaceByScore() {
        assertEquals(emptyList<Int>(), glassSourceRowsOrdered(0, playingIndex = 0) { 0 })
        // Playing index 2 stays first even when its score is cold.
        assertEquals(
            listOf(2, 1, 0, 3),
            glassSourceRowsOrdered(4, playingIndex = 2) { index ->
                when (index) {
                    0 -> 10
                    1 -> 900
                    2 -> -1
                    3 -> 0
                    else -> 0
                }
            },
        )
        // Out-of-range playing → pure score order (higher rises).
        assertEquals(
            listOf(1, 0, 2),
            glassSourceRowsOrdered(3, playingIndex = -1) { index ->
                when (index) {
                    0 -> 50
                    1 -> 200
                    else -> 10
                }
            },
        )
        // Compose key tracks playlist identity, not visual position after reorder.
        assertEquals(2, glassSourceRowKey(2))
        assertEquals(0, glassSourceRowKey(0))
    }

    @Test
    fun qualityLockSurvivesTransientAutoOnlyLadder() {
        val autoOnly = listOf(VideoOption(id = "auto", label = "Auto (best available)"))
        val ladder = listOf(
            VideoOption(id = "auto", label = "Auto (best available)"),
            VideoOption(id = "1080p", label = "1080p · Full HD", height = 1080),
            VideoOption(id = "720p", label = "720p · HD", height = 720),
            VideoOption(id = "480p", label = "480p", height = 480),
        )
        // Phone: empty heights keep previous ladder.
        assertEquals(
            ladder,
            stickyVideoLadder(fresh = autoOnly, previous = ladder, casting = false),
        )
        // Fresh real ladder wins.
        assertEquals(
            ladder,
            stickyVideoLadder(
                fresh = ladder,
                previous = autoOnly,
                casting = false,
            ),
        )
        // Cast theater seed when both empty of heights.
        val theater = listOf(
            VideoOption(id = "auto", label = "Auto (best available)"),
            VideoOption(id = "720p", label = "720p · HD", height = 720),
        )
        assertEquals(
            theater,
            stickyVideoLadder(
                fresh = autoOnly,
                previous = autoOnly,
                casting = true,
                theaterFallback = theater,
            ),
        )
        // Rematch: Auto-only must not unlock 720p.
        assertEquals("720p", rematchVideoId("720p", autoOnly))
        assertEquals("auto", rematchVideoId("auto", autoOnly))
        // Real ladder without 720 → closest ≤720.
        val highOnly = listOf(
            VideoOption(id = "auto", label = "Auto (best available)"),
            VideoOption(id = "1080p", label = "1080p · Full HD", height = 1080),
            VideoOption(id = "480p", label = "480p", height = 480),
        )
        assertEquals("480p", rematchVideoId("720p", highOnly))
        // Only higher rungs → climb so emergency low rematch recovers.
        val only1080 = listOf(
            VideoOption(id = "auto", label = "Auto (best available)"),
            VideoOption(id = "1080p", label = "1080p · Full HD", height = 1080),
        )
        assertEquals("1080p", rematchVideoId("720p", only1080))
        // Rematch-down then climb: 1080 → 480-only → 480; then 720+1080 → 720.
        val only480 = listOf(
            VideoOption(id = "auto", label = "Auto (best available)"),
            VideoOption(id = "480p", label = "480p", height = 480),
        )
        assertEquals("480p", rematchVideoId("1080p", only480))
        val recovered = listOf(
            VideoOption(id = "auto", label = "Auto (best available)"),
            VideoOption(id = "1080p", label = "1080p · Full HD", height = 1080),
            VideoOption(id = "720p", label = "720p · HD", height = 720),
        )
        assertEquals("720p", rematchVideoId("480p", recovered))
        // Sheet synthesizes a locked chip when the ladder lacks the selection.
        val sheet = stickyGlassResolutions(
            options = only1080,
            selectedId = "720p",
            casting = false,
        )
        assertEquals(listOf("auto", "720p", "1080p"), sheet.map { it.id })
    }
}
