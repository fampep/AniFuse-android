// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestAudioInferenceTest {
    @Test
    fun explicitLatestSubAndDubWin() {
        val (sub, dub) = LatestAudioInference.counts(
            item(
                episode = 99,
                latestSub = 12,
                latestDub = 7,
                audio = "dub",
                siteUrl = "https://host.example/dub/show",
            ),
        )
        assertEquals(12, sub)
        assertEquals(7, dub)
    }

    @Test
    fun audioDubTagTreatsEpisodeAsDub() {
        val (sub, dub) = LatestAudioInference.counts(
            item(episode = 5, audio = "dub"),
        )
        assertNull(sub)
        assertEquals(5, dub)
    }

    @Test
    fun dubPathInSiteUrlTreatsEpisodeAsDub() {
        val (sub, dub) = LatestAudioInference.counts(
            item(
                episode = 8,
                siteUrl = "https://www.animegg.org/series/one-piece-dub/latest-episode",
            ),
        )
        assertNull(sub)
        assertEquals(8, dub)
    }

    @Test
    fun dubMarkerInTitleTreatsEpisodeAsDub() {
        assertTrue(LatestAudioInference.looksLikeDub(null, "Frieren (Dub)"))
        val (sub, dub) = LatestAudioInference.counts(
            item(episode = 3, title = "Frieren (Dub)"),
        )
        assertNull(sub)
        assertEquals(3, dub)
    }

    @Test
    fun plainEpisodeDefaultsToSub() {
        assertFalse(LatestAudioInference.looksLikeDub("https://anikoto.cz/watch/foo/ep-4", "Foo"))
        val (sub, dub) = LatestAudioInference.counts(
            item(episode = 14, siteUrl = "https://anikoto.cz/watch/foo/ep-14"),
        )
        assertEquals(14, sub)
        assertNull(dub)
    }

    private fun item(
        episode: Int,
        title: String = "Show",
        siteUrl: String? = null,
        latestSub: Int? = null,
        latestDub: Int? = null,
        audio: String? = null,
    ) = AnifuseLatestItem(
        provider = "test",
        title = title,
        episode = episode,
        imageUrl = null,
        siteUrl = siteUrl,
        updatedAt = null,
        latestSub = latestSub,
        latestDub = latestDub,
        audio = audio,
    )
}
