// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimetsuPlaybackTest {
    @Test
    fun identityAndHardFailures() {
        assertEquals("animetsu", AnimetsuServer.ID)
        assertEquals("Animetsu", AnimetsuServer(cache = null).server.name)
        assertEquals(AnimetsuServer.SITE, AnimetsuServer(cache = null).server.siteUrl)
        assertTrue(AnimetsuServer.MISSING.contains("Animetsu"))
        assertTrue(isHardProviderFailure(AnimetsuServer.BLOCKED))
        assertFalse(isHardProviderFailure(AnimetsuServer.MISSING))
        assertFalse(isHardProviderFailure(AnimetsuServer.DUB))
    }

    @Test
    fun searchKeepsTheAnilistIdAndDropsTheMalHint() {
        assertEquals(listOf("ONE PIECE"), animetsuSearchQueries("ONE PIECE || mal:21"))
        val hits = animetsuSearchHits(
            """
            {"results":[
              {"id":"69895a7c3e84cf4404e3c004","anilist_id":21,"title":{"english":"ONE PIECE"}},
              {"id":"not-an-id","anilist_id":1}
            ]}
            """.trimIndent(),
        )
        assertEquals("69895a7c3e84cf4404e3c004", hits.first { it.anilistId == 21 }.id)
        assertEquals(21, animetsuAnilistId("""{"anilist_id":21}"""))
        assertEquals(false, animetsuHasDub("""{"sub":true,"dub":false}"""))
        assertEquals(listOf("ree", "bee"), animetsuServers(
            """[{"id":"bee","default":false},{"id":"ree","default":true},{"id":"../x","default":true}]""",
        ))
    }

    @Test
    fun playbackStaysOnTheProxyAndKeepsSkipTimes() {
        val inner = "https://hls.example/1080/index.m3u8"
        val proxy = "https://api.animetsu.site/proxy?url=${java.net.URLEncoder.encode(inner, "UTF-8")}"
        val json = """
            {
              "headers":{"Referer":"https://animetsu.site/"},
              "sources":[{"url":"$proxy","quality":"1080p","type":"video/mpegurl"}],
              "subtitles":[{"url":"$proxy","label":"English","lang":"en"}],
              "intro":{"start":30.2,"end":111.0},
              "outro":{"start":30.2,"end":111.0}
            }
        """.trimIndent()
        val opened = animetsuOpened(json, "sub")
        assertEquals(proxy, opened?.url)
        assertEquals("1080p", opened?.quality)
        assertEquals("SUB", opened?.audio)
        assertTrue(opened?.hls == true)
        assertEquals("https://animetsu.site/", opened?.headers?.get("Referer"))
        assertEquals("en", opened?.subtitles?.first()?.language)
        assertEquals(30.2, opened?.skip?.intro?.startSec ?: 0.0, 0.01)
        assertNull(animetsuOpened("""{"sources":[{"url":"https://flixcloud.cc/embed","type":"iframe"}]}""", "sub"))
        assertNull(animetsuProxyUrl("https://evil.example/proxy?url=https%3A%2F%2Fhls.example%2Fa.m3u8"))
        val flix = "https://api.animetsu.site/proxy?url=" +
            java.net.URLEncoder.encode("https://fetch8.flixcloud.cc/master.m3u8", "UTF-8")
        assertFalse(animetsuProxyCanPlay(flix))
        assertTrue(animetsuProxyCanPlay(proxy))
        val playlist = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1,RESOLUTION=1920x1080
            $proxy
        """.trimIndent()
        assertTrue(animetsuIsMaster(playlist))
        assertEquals(proxy, animetsuStreamUrl(playlist))
        val segment = "https://api.animetsu.site/proxy?url=" +
            java.net.URLEncoder.encode("https://hls.example/1080/seg_00000.ts.jpg", "UTF-8")
        val media = "#EXTM3U\n#EXTINF:4.0,\n$segment\n"
        assertEquals(segment, animetsuSegmentUrl(media))
    }
}
