// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PahenimePlaybackTest {
    @Test
    fun identityAndHardFailures() {
        assertEquals("pahenime", PahenimeServer.ID)
        assertEquals("Pahenime", PahenimeServer(cache = null).server.name)
        assertEquals(PahenimeServer.SITE, PahenimeServer(cache = null).server.siteUrl)
        assertTrue(PahenimeServer.MISSING.contains("Pahenime"))
        assertTrue(isHardProviderFailure(PahenimeServer.BLOCKED))
        assertFalse(isHardProviderFailure(PahenimeServer.MISSING))
        assertFalse(isHardProviderFailure(PahenimeServer.DUB))
    }

    @Test
    fun searchDropsTheMalHintAndConfirmsTheAnilistId() {
        assertEquals(
            listOf("Cowboy Bebop"),
            pahenimeSearchQueries("Cowboy Bebop || mal:1"),
        )
        val hits = pahenimeSearchHits(
            """
            {"data":[
              {"id":"191bb093-4a96-4358-936c-c140321d5eac","name":"Cowboy Bebop","english_title":"Cowboy Bebop"},
              {"id":"not-a-uuid","name":"Skip"}
            ]}
            """.trimIndent(),
        )
        assertEquals(1, hits.size)
        assertEquals(2, pahenimeTitleRank(hits.first(), "Cowboy Bebop"))
        assertEquals(0, pahenimeTitleRank(hits.first(), "One Piece"))
        val show = pahenimeAnime(
            """
            {"series":{"uuid":"191bb093-4a96-4358-936c-c140321d5eac","anilist_id":1},
             "episodes":[{"id":"0f6a9195c18dcbc8b3fc351011e13b556cb7da65db18f1e92523f7e7eddb400d","episode_number":1,"is_dual_audio":true}]}
            """.trimIndent(),
        )
        assertEquals(1, show?.anilistId)
        assertEquals(1, pahenimeEpisode(show!!.episodes, 1)?.number)
        assertTrue(pahenimeEpisode(show.episodes, 1)?.dual == true)
        assertNull(pahenimeEpisode(show.episodes, 9))
    }

    @Test
    fun dubUsesTheEnglishTrackAndStaysOnTheEpisodeFile() {
        val meta = pahenimeMetadata(
            """
            {"resolutions":[{"quality":"720p"},{"quality":"1080p"}],
             "audioTracks":[{"index":0,"lang":"jpn"},{"index":1,"lang":"eng"}]}
            """.trimIndent(),
        )
        assertEquals(listOf("1080p", "720p"), meta?.qualities)
        assertEquals(0, pahenimeAudioIndex(meta!!.tracks, dub = false))
        assertEquals(1, pahenimeAudioIndex(meta.tracks, dub = true))
        assertNull(pahenimeAudioIndex(listOf(PahenimeTrack(0, "jpn")), dub = true))
        assertEquals(1, pahenimeDubIndex(emptyList(), dub = true, dual = true))
        assertNull(pahenimeDubIndex(listOf(PahenimeTrack(0, "jpn")), dub = true, dual = false))
        val id = "0f6a9195c18dcbc8b3fc351011e13b556cb7da65db18f1e92523f7e7eddb400d"
        val url = "https://black-box-2.iloveuwu.top/streams/$id/1080p_a1/index.png"
        assertTrue(pahenimeMatchesAudio(url, 1))
        assertFalse(pahenimeMatchesAudio(url.replace("_a1", "_a0"), 1))
        assertEquals(url, pahenimeStreamUrl("""{"streamUrl":"$url"}""", id))
        assertEquals("1080p", pahenimeQuality(url))
        assertNull(pahenimePlayUrl("https://evil.example/steal.m3u8", id))
        assertNull(pahenimePlayUrl("http://black-box-2.iloveuwu.top/streams/$id/1080p_a1/index.png", id))
        val details = pahenimeEpisodeDetails(
            """{"current":{"intro_start":48.9,"intro_end":139.1,"outro_start":48.9,"outro_end":139.1}}""",
        )
        assertEquals(48.9, details?.skip?.intro?.startSec)
        assertNull(details?.skip?.outro)
    }
}
