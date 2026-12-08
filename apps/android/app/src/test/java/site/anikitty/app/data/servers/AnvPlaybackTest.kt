// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnvPlaybackTest {
    @Test
    fun searchKeepsTheMalMatchAndReadsTheBannerAnilistId() {
        val payload = """
            {"data":{"Page":{"media":[
              {"id":9,"slug":"other","idMal":1,"title":{"english":"Other"},"bannerImage":"https://s4.anilist.co/file/anilistcdn/media/anime/banner/1-a.jpg"},
              {"id":1000009038,"slug":"fool-night-faef2","idMal":64459,"title":{"english":"Fool Night","romaji":"フールナイト"},"bannerImage":"https://s4.anilist.co/file/anilistcdn/media/anime/banner/213457-4m8VEkWwzJEq.jpg"}
            ]}}}
        """.trimIndent()
        val hit = anvPickShow(payload, 213457, 64459)
        assertEquals(1000009038, hit?.id)
        assertEquals(64459, hit?.malId)
        assertEquals("fool-night-faef2", hit?.slug)
        // The helper reads one banner URL (that is how anvPickShow calls it);
        // handed the whole search payload it would answer with the first row.
        assertEquals(
            213457,
            anvBannerAnilistId("https://s4.anilist.co/file/anilistcdn/media/anime/banner/213457-4m8VEkWwzJEq.jpg"),
        )
        assertEquals(1, anvBannerAnilistId("https://s4.anilist.co/file/anilistcdn/media/anime/banner/1-a.jpg"))
        assertEquals(0, anvBannerAnilistId("https://s4.anilist.co/file/anilistcdn/media/anime/cover/x.jpg"))
        assertEquals(listOf("Fool Night"), anvSearchQueries("Fool Night || mal:64459"))
    }

    @Test
    fun episodeKeepsSubSourcesAndSkipsAShortFile() {
        val payload = """
            {"status":"ready","variants":[
              {"id":"dub","sources":[{"label":"Orange","url":"/stream/dub.m3u8","tracks":[]}]},
              {"id":"sub","sources":[
                {"label":"Orange","url":"/stream/orange.m3u8?k=1","tracks":[{"src":"/stream/en.vtt?k=1","label":"English","language":"en"}]},
                {"label":"Pear","url":"/stream/pear.m3u8?k=2","tracks":[]}
              ]}
            ]}
        """.trimIndent()
        val sources = anvSources(payload, dub = false)
        assertEquals(listOf("Orange", "Pear"), sources.map { it.label })
        assertEquals("https://anv.to/stream/orange.m3u8?k=1", anvAbsolute(sources[0].url))
        assertEquals("en", sources[0].tracks.single().language)
        assertTrue(anvSources(payload, dub = true).single().url.contains("dub"))
        assertTrue(anvIsStub("#EXTM3U\n#EXTINF:90.0,\nshort.ts\n"))
        assertFalse(anvIsStub("#EXTM3U\n#EXTINF:1579.0,\nfull.ts\n"))
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1000,RESOLUTION=1280x720
            low.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000,RESOLUTION=1920x1080
            /stream/high.m3u8?k=9
        """.trimIndent()
        assertEquals(
            "https://anv.to/stream/low.m3u8",
            anvVariantUrl(master, "https://anv.to/stream/master.m3u8?k=1"),
        )
        assertTrue(anvBestVariant(master).contains("1920x1080"))
        assertNull(anvSources("""{"status":"unavailable"}""", false).firstOrNull())
        assertTrue(isHardProviderFailure(AnvServer.BLOCKED))
        assertFalse(isHardProviderFailure(AnvServer.MISSING))
    }
}
