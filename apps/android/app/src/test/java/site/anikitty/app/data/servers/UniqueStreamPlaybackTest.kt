// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniqueStreamPlaybackTest {

    @Test
    fun titleMatchesExactly() {
        assertTrue(uniqueTitleEquals("Monster", "Monster"))
        assertTrue(uniqueTitleEquals("One Piece", "One Piece || mal:21"))
        assertTrue(!uniqueTitleEquals("Monster Musume", "Monster"))
    }

    @Test
    fun searchHitsParseTheSeries() {
        val json = """{"series":[{"content_id":"nf_81409869","title":"Monster"}]}"""
        val hits = uniqueSearchHits(json)
        assertEquals(1, hits.size)
        assertEquals("nf_81409869", hits[0].seriesId)
        assertEquals("Monster", hits[0].title)
    }

    @Test
    fun seriesDetailParsesSeasons() {
        val json = """{"content_id":"nf_81409869","title":"Monster",
            "seasons":[{"content_id":"nf_81409870","season_number":1,"episode_count":74,"mal_id":"61629"}]}"""
        val detail = uniqueSeriesDetail(json)
        assertEquals(1, detail?.seasons?.size)
        assertEquals("nf_81409870", detail?.seasons?.first()?.seasonId)
        assertEquals(74, detail?.seasons?.first()?.episodeCount)
    }

    @Test
    fun episodesParseContentIds() {
        val json = """[
            {"title":"CHAPTER 1","episode":"1","content_id":"nf_81409871","episode_number":1.0},
            {"title":"CHAPTER 2","episode":"2","content_id":"nf_81409872","episode_number":2.0}
        ]"""
        val episodes = uniqueEpisodes(json)
        assertEquals(2, episodes.size)
        assertEquals("nf_81409871", uniqueEpisodeContent(episodes, 1))
        assertEquals("nf_81409872", uniqueEpisodeContent(episodes, 2))
        assertNull(uniqueEpisodeContent(episodes, 3))
    }

    @Test
    fun mediaPicksOriginalForSubAndEnglishForDub() {
        val json = """
            {"hls":{"locale":"ja-JP","playlist":"https://get4.mediacache.cc/master_ja-JP.m3u8?sign=x","subtitles":[
                {"language":"en-US","url":"https://media.uniquestream.net/en-US.vtt","mimeType":"text/vtt"}]},
             "versions":{"hls":[{"locale":"fr-FR","playlist":"https://get4.mediacache.cc/master_fr-FR.m3u8?sign=y","subtitles":[]}]}}
        """.trimIndent()
        val media = uniqueMediaJson(json)
        assertEquals("ja-JP", uniquePickMedia(media, dub = false)?.locale)
        assertEquals("https://get4.mediacache.cc/master_ja-JP.m3u8?sign=x", uniquePickMedia(media, dub = false)?.playlist)
        // No English dub → dub picks nothing.
        assertNull(uniquePickMedia(media, dub = true))
    }

    @Test
    fun captionsPutEnglishFirst() {
        val json = org.json.JSONArray(
            """[
                {"language":"ja-JP","url":"https://media.uniquestream.net/ja-JP.vtt","mimeType":"text/vtt"},
                {"language":"en-US","url":"https://media.uniquestream.net/en-US.vtt","mimeType":"text/vtt"}
            ]""",
        )
        val captions = uniqueSubtitles(json)
        assertEquals("en", captions.first().language)
        assertEquals("en-US.vtt", captions.first().url.substringAfterLast('/'))
    }
}
