// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnigatoPlaybackTest {
    @Test
    fun watchUsesTheAnilistIdAndTheRequestedLanguage() {
        assertEquals(
            "https://anigato.lol/api/watch/116674/sub/1",
            anigatoWatchUrl(116674, 1, dub = false),
        )
        assertEquals(
            "https://anigato.lol/api/watch/20/dub/1",
            anigatoWatchUrl(20, 1, dub = true),
        )
        assertEquals("", anigatoWatchUrl(0, 1, dub = false))
        assertEquals("", anigatoWatchUrl(20, 0, dub = false))
        assertEquals("https://anigato.lol/api/episodes/116674", anigatoEpisodesUrl(116674))
        assertEquals("", anigatoEpisodesUrl(-1))
    }

    @Test
    fun episodeListKeepsNumbersAndAMissingShowIsEmpty() {
        val numbers = anigatoEpisodeNumbers(
            """{"success":true,"episodes":[{"number":1},{"number":220},{"number":0}]}""",
        )
        assertEquals(listOf(1, 220), numbers)
        assertEquals(emptyList<Int>(), anigatoEpisodeNumbers("""{"success":false,"episodes":[]}"""))
        assertNull(anigatoEpisodeNumbers("<html></html>"))
    }

    @Test
    fun keepsSelfHostAndProxyPlaylistsAndDropsForeignHosts() {
        val json = """
            {
              "success": true,
              "streams": [
                {"name":"Self","type":"sub","url":"https://anigato.lol/20/1/sub/master.m3u8?t=1"},
                {
                  "name":"Main",
                  "type":"sub",
                  "url":"/api/stream/proxy?url=token",
                  "subtitles":[{"url":"/api/sub.vtt?url=caption","lang":"English","label":"English"}]
                },
                {"name":"Other","type":"sub","url":"https://evil.example/api/stream/proxy?url=1"},
                {"name":"Dub","type":"dub","url":"/api/stream/main2.m3u8?url=token"}
              ]
            }
        """.trimIndent()
        val sub = anigatoStreams(json, dub = false)
        assertEquals(2, sub?.size)
        assertEquals("https://anigato.lol/20/1/sub/master.m3u8?t=1", sub!![0].url)
        assertEquals("https://anigato.lol/api/stream/proxy?url=token", sub[1].url)
        assertEquals("https://anigato.lol/api/sub.vtt?url=caption", sub[1].subtitles.single().url)
        assertEquals("en", sub[1].subtitles.single().language)
        assertEquals(
            "https://anigato.lol/api/stream/main2.m3u8?url=token",
            anigatoStreams(json, dub = true)!!.single().url,
        )
    }

    @Test
    fun dubRequestDropsAResponseTheSiteMarksUnavailable() {
        val json = """
            {"success":true,"dubUnavailable":true,"streams":[
              {"type":"dub","url":"/api/stream/proxy?url=token"}
            ]}
        """.trimIndent()
        assertTrue(anigatoStreams(json, dub = true)!!.isEmpty())
        assertTrue(anigatoStillLoading("""{"success":true,"loadingMore":true,"streams":[]}"""))
        assertFalse(anigatoStillLoading("""{"success":false,"loadingMore":true}"""))
    }

    @Test
    fun playlistUrlStaysOnTheSiteStreamPaths() {
        assertEquals(
            "https://anigato.lol/api/stream/proxy?url=token",
            anigatoPlaylistUrl("/api/stream/proxy?url=token"),
        )
        // The fast servers moved to /<id>/<ep>/<audio>/ and /m3/ playlists.
        assertEquals(
            "https://anigato.lol/20/1/sub/master.m3u8?t=1",
            anigatoPlaylistUrl("https://anigato.lol/20/1/sub/master.m3u8?t=1"),
        )
        assertEquals(
            "https://anigato.lol/20/1/sub/vault/index.m3u8",
            anigatoPlaylistUrl("/20/1/sub/vault/index.m3u8"),
        )
        assertEquals(
            "https://anigato.lol/m3/20/1/sub/master.m3u8",
            anigatoPlaylistUrl("/m3/20/1/sub/master.m3u8"),
        )
        assertNull(anigatoPlaylistUrl("https://anigato.lol/watch/20"))
        assertNull(anigatoPlaylistUrl("https://anigato.lol/20/1/sub/master.mp4"))
        assertNull(anigatoPlaylistUrl("https://evil.example/20/1/sub/master.m3u8"))
        assertNull(anigatoPlaylistUrl("https://evil.example/api/stream/proxy?url=1"))
        assertNull(anigatoPlaylistUrl("http://anigato.lol/api/stream/proxy?url=1"))
        assertNull(anigatoPlaylistUrl("https://user:pass@anigato.lol/api/stream/proxy?url=1"))
        assertNull(anigatoPlaylistUrl("/api/stream/../watch/1"))
        assertEquals(
            "https://totallynotsegments.site/v/1.abc.2.def/lib/20/1/sub/master.m3u8",
            anigatoPlaylistUrl("https://totallynotsegments.site/v/1.abc.2.def/lib/20/1/sub/master.m3u8"),
        )
        assertNull(anigatoPlaylistUrl("https://totallynotsegments.site/watch/20"))
        assertNull(anigatoPlaylistUrl("https://totallynotsegments.site/v/1.abc/lib/20/1/sub/master.mp4"))
        assertNull(anigatoPlaylistUrl("https://evil.totallynotsegments.site/v/1.abc/lib/20/1/sub/master.m3u8"))
        assertNull(anigatoPlaylistUrl("http://totallynotsegments.site/v/1.abc/lib/20/1/sub/master.m3u8"))
        assertNull(anigatoPlaylistUrl("https://user:pass@totallynotsegments.site/v/1.abc/lib/20/1/sub/master.m3u8"))
        assertTrue(anigatoPlaylistBody("\n#EXTM3U\n"))
        assertFalse(anigatoPlaylistBody("SELFP1.token"))
        assertEquals(1080, anigatoHeight("#EXT-X-STREAM-INF:RESOLUTION=1920x1080"))
        assertEquals(0, anigatoHeight("#EXTM3U"))
    }

    @Test
    fun keepsTheSegmentCdnPlaylistAndTranslatedCaptions() {
        val json = """
            {
              "success": true,
              "streams": [
                {
                  "name": "1",
                  "type": "sub",
                  "url": "https://totallynotsegments.site/v/1.abc.2.def/lib/20/1/sub/master.m3u8",
                  "subtitles": [
                    {"url": "/api/sub.vtt?url=caption", "lang": "English", "label": "English"},
                    {"url": "/api/sub-translate.vtt?url=caption&lang=es", "lang": "es", "label": "Español"}
                  ]
                },
                {"name": "Evil", "type": "sub", "url": "https://evil.example/v/1.abc/lib/20/1/sub/master.m3u8"}
              ]
            }
        """.trimIndent()
        val sub = anigatoStreams(json, dub = false)
        assertEquals(1, sub?.size)
        assertEquals(
            "https://totallynotsegments.site/v/1.abc.2.def/lib/20/1/sub/master.m3u8",
            sub!![0].url,
        )
        assertEquals("https://anigato.lol/api/sub.vtt?url=caption", sub[0].subtitles[0].url)
        assertEquals(
            "https://anigato.lol/api/sub-translate.vtt?url=caption&lang=es",
            sub[0].subtitles[1].url,
        )
        assertEquals("es", sub[0].subtitles[1].language)
        val playlist = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=864463,RESOLUTION=1056x800\nvideo.m3u8\n"
        val source = anigatoPlayable(
            url = sub[0].url,
            playlist = playlist,
            dub = false,
            tracks = sub[0].subtitles,
            userAgent = AnigatoServer.USER_AGENT,
        )
        assertEquals(sub[0].url, source?.url)
        assertEquals("https://anigato.lol/", source?.headers?.get("Referer"))
        assertEquals("800p", source?.quality)
    }

    @Test
    fun playableCarriesTheMasterAndTheSiteHeaders() {
        val playlist = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=2320106,RESOLUTION=1920x1080\nvideo.m3u8\n"
        val source = anigatoPlayable(
            url = "/api/stream/proxy?url=token",
            playlist = playlist,
            dub = false,
            tracks = emptyList(),
            userAgent = AnigatoServer.USER_AGENT,
        )
        assertEquals("https://anigato.lol/api/stream/proxy?url=token", source?.url)
        assertEquals("https://anigato.lol/", source?.headers?.get("Referer"))
        assertEquals("https://anigato.lol", source?.headers?.get("Origin"))
        assertEquals("1080p", source?.quality)
        assertEquals("SUB", source?.audio)
        assertEquals("ja", source?.audioLanguage)
        assertTrue(source?.hls == true)
        assertNull(
            anigatoPlayable(
                url = "https://anigato.lol/20/1/sub/master.mp4",
                playlist = playlist,
                dub = false,
                tracks = emptyList(),
                userAgent = AnigatoServer.USER_AGENT,
            ),
        )
        assertEquals(
            "https://anigato.lol/20/1/sub/master.m3u8?t=1",
            anigatoPlayable(
                url = "https://anigato.lol/20/1/sub/master.m3u8?t=1",
                playlist = playlist,
                dub = false,
                tracks = emptyList(),
                userAgent = AnigatoServer.USER_AGENT,
            )?.url,
        )
        assertNull(
            anigatoPlayable(
                url = "/api/stream/proxy?url=token",
                playlist = "SELFP1.token",
                dub = true,
                tracks = emptyList(),
                userAgent = AnigatoServer.USER_AGENT,
            ),
        )
    }

    @Test
    fun challengePageIsAMiss() {
        assertTrue(anigatoChallenge(403, ""))
        assertTrue(anigatoChallenge(200, "<title>Just a moment...</title> challenge-platform"))
        assertFalse(anigatoChallenge(404, """{"success":false}"""))
        assertFalse(AnigatoServer.MISSING.contains("403"))
        assertFalse(AnigatoServer.BLOCKED.contains("404"))
        assertFalse(AnigatoServer.UNPLAYABLE.contains("403"))
    }
}
