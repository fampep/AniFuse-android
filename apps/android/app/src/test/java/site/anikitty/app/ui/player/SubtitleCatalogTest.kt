// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.servers.SubtitleTrack

class SubtitleCatalogTest {
    @Test
    fun dedupeKeepsOneRowPerSourceLanguageAndCollapsesFileIds() {
        val now = 1_000_000L
        val out = dedupeSubtitleCatalog(
            listOf(
                SubtitleCatalogCandidate(
                    track = SubtitleTrack(
                        url = "https://sub.anikitty.moe/v1/file?id=${"a".repeat(64)}",
                        label = "English",
                        language = "en",
                    ),
                    sourceId = "AniGato",
                    sourceLabel = "AniGato",
                    resolvedAtMs = now - 60_000,
                    qualityRank = 10,
                ),
                SubtitleCatalogCandidate(
                    track = SubtitleTrack(
                        url = "https://sub.anikitty.moe/v1/file?id=${"b".repeat(64)}",
                        label = "English SDH",
                        language = "en",
                    ),
                    sourceId = "anigato",
                    sourceLabel = "AniGato",
                    resolvedAtMs = now - 5_000,
                    qualityRank = 25,
                ),
                SubtitleCatalogCandidate(
                    track = SubtitleTrack(
                        url = "https://sub.anikitty.moe/v1/file?id=${"c".repeat(64)}",
                        label = "English",
                        language = "en",
                    ),
                    sourceId = "Anikoto",
                    sourceLabel = "Anikoto",
                    resolvedAtMs = now,
                ),
                SubtitleCatalogCandidate(
                    track = SubtitleTrack(
                        url = "https://other/api/file?id=${"c".repeat(64)}",
                        label = "dup",
                        language = "en",
                    ),
                    sourceId = "other",
                    sourceLabel = "Other",
                    resolvedAtMs = now - 1,
                ),
            ),
            nowMs = now,
        )
        assertEquals(2, out.size)
        assertEquals("anigato", out[0].sourceId)
        assertEquals("anikoto", out[1].sourceId)
        assertTrue(out[0].ageLabel.contains("ago") || out[0].ageLabel == "live")
    }

    @Test
    fun sessionContactsEachSourceOnce() {
        val session = SubtitleCatalogSession("21/1")
        assertTrue(session.mayContact("Anikoto"))
        assertFalse(session.mayContact("anikoto"))
        assertTrue(session.mayContact("Gotaku"))
        assertTrue(session.wasContacted("GOTAKU"))
    }

    @Test
    fun ageLabelCoversLiveAndMinutes() {
        val now = 1_000_000L
        assertEquals("live", subtitleAgeLabel(0L, now))
        assertEquals("live", subtitleAgeLabel(now - 5_000L, now))
        assertEquals("2m ago", subtitleAgeLabel(now - 120_000L, now))
        assertEquals("2m ago", subtitleCatalogAgeLabel(now - 120_000L, "live", now))
        assertEquals("stamped", subtitleCatalogAgeLabel(0L, "stamped", now))
        assertEquals("live", subtitleCatalogAgeLabel(0L, null, now))
        assertTrue(subtitleAgeChipLive("cached"))
        assertTrue(subtitleAgeChipLive("warm"))
        assertFalse(subtitleAgeChipLive("2m ago"))
    }

    @Test
    fun libraryTracksKeepPerSourceAgeFromV1Fields() {
        val now = 1_000_000L
        val out = dedupeSubtitleCatalog(
            aggregateSubtitleCandidates(
                providerBySource = emptyList(),
                library = listOf(
                    SubtitleTrack(
                        url = "https://sub.anikitty.moe/v1/file?id=${"d".repeat(64)}",
                        label = "English",
                        language = "en",
                        sourceId = "anikoto",
                        source = "Anikoto",
                        ageLabel = "2m ago",
                        resolvedAtMs = now - 120_000L,
                    ),
                ),
            ),
            nowMs = now,
        )
        assertEquals(1, out.size)
        assertEquals("anikoto", out[0].sourceId)
        assertEquals("Anikoto", out[0].sourceLabel)
        assertEquals("2m ago", out[0].ageLabel)
    }
}
