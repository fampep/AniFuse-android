// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZanixPlaybackTest {
    @Test
    fun bothEmbedsAreKeyedByAnilistId() {
        assertEquals(
            "https://zanixcloud.blog/e/ani/154587/3/sub",
            zanixCloudEmbedUrl(154587, 3, "sub"),
        )
        assertEquals(
            "https://zanixcloud.blog/e/ani/21/1/dub",
            zanixCloudEmbedUrl(21, 1, "dub"),
        )
        assertEquals(
            "https://novuscloud.buzz/embed/hd-1/ani/154587/3/sub",
            zanixEmbedUrl(154587, 3, "sub"),
        )
    }

    @Test
    fun cloudFileIdComesFromTheEmbedPage() {
        val html = "<script>window.__ZX_FILE_ID = 4239;" +
            "window.settings = { type: \"sub\", cid: \"4239\" };</script>"
        assertEquals("4239", zanixCloudFileId(html))
        assertNull(zanixCloudFileId("<html><body>ZanixCloud</body></html>"))
    }

    @Test
    fun nonceComesFromTheNonceEndpoint() {
        val payload = """{"status":200,"result":{"nonce":"abc.def","expiresIn":600}}"""
        assertEquals("abc.def", zanixCloudNonce(payload))
        assertEquals("", zanixCloudNonce("not json"))
        assertEquals("", zanixCloudNonce("""{"status":403,"msg":"Playback session required"}"""))
    }

    @Test
    fun cloudLinkReadsTheMasterSubtitlesAndMarks() {
        val payload = """
            {"status":200,"result":{
              "file":"https://cdn.zanix.cyou/anime/key/master.m3u8?r=5&v=1",
              "tracks":[
                {"file":"https://ncdn.novuscloud.buzz/a/english-full-1.vtt?v=1","label":"English (Full) (1)","kind":"captions","default":true},
                {"file":"https://ncdn.novuscloud.buzz/a/english-full-2.ass?v=1","label":"English (Full) (2)","kind":"captions","format":"ass"},
                {"file":"https://ncdn.novuscloud.buzz/a/thumbs.vtt","kind":"thumbnails"},
                {"file":"","label":"broken"}
              ],
              "intro":{"start":31,"end":111},
              "outro":{"start":1376,"end":1447}
            }}
        """.trimIndent()
        val link = zanixCloudLink(payload, "ua")
        assertEquals("https://cdn.zanix.cyou/anime/key/master.m3u8?r=5&v=1", link?.url)
        // cdn.zanix.cyou answers 403 without the embed Referer.
        assertEquals("https://zanixcloud.blog/", link?.headers?.get("Referer"))
        assertEquals("ua", link?.headers?.get("User-Agent"))
        assertEquals(2, link?.subtitles?.size)
        assertEquals("English (Full) (1)", link?.subtitles?.get(0)?.label)
        assertEquals("text/vtt", link?.subtitles?.get(0)?.mimeType)
        assertEquals("text/x-ssa", link?.subtitles?.get(1)?.mimeType)
        assertEquals(31.0, link?.skip?.intro?.startSec ?: -1.0, 0.001)
        assertEquals(111.0, link?.skip?.intro?.endSec ?: -1.0, 0.001)
        assertEquals(1376.0, link?.skip?.outro?.startSec ?: -1.0, 0.001)
    }

    @Test
    fun cloudPlayerWithoutAFileIsAMiss() {
        assertNull(zanixCloudLink("""{"status":200,"result":{"tracks":[]}}""", "ua"))
        assertNull(zanixCloudLink("""{"status":403,"msg":"Playback session required"}""", "ua"))
        assertNull(zanixCloudLink("not json", "ua"))
    }

    @Test
    fun rCloudSourcesPathComesFromTheEmbedPage() {
        val html = "<script>var playerServer = \"hd-1\";" +
            "var sourcesUrl = '/stream/getSources?t=abc.def';</script>"
        assertEquals("/stream/getSources?t=abc.def", zanixSourcesPath(html))
        assertNull(zanixSourcesPath("<html><body>NovusCloud Player</body></html>"))
    }

    @Test
    fun rCloudLinkReadsTheMasterAndTheMarks() {
        val payload = """
            {"sources":[{"file":"/p?t=master-token"}],
             "tracks":[{"file":"/p/track.ass?t=track-token","label":"English (Full)","kind":"captions"}],
             "intro":{"start":0,"end":90,"title":"Opening"},
             "outro":{"start":1459,"end":1549,"title":"Ending"}}
        """.trimIndent()
        val embed = zanixEmbedUrl(154587, 1, "sub")
        val link = zanixLink(payload, embed, "ua")
        assertEquals("https://novuscloud.buzz/p?t=master-token", link?.url)
        assertEquals(embed, link?.headers?.get("Referer"))
        assertEquals("https://novuscloud.buzz", link?.headers?.get("Origin"))
        assertEquals("ua", link?.headers?.get("User-Agent"))
        // The R-Cloud track endpoint answers 404, so no sidecar list is attached.
        assertEquals(emptyList<SubtitleTrack>(), link?.subtitles)
        assertEquals(0.0, link?.skip?.intro?.startSec ?: -1.0, 0.001)
        assertEquals(90.0, link?.skip?.intro?.endSec ?: -1.0, 0.001)
        assertEquals(1459.0, link?.skip?.outro?.startSec ?: -1.0, 0.001)
    }

    @Test
    fun rCloudPlayerWithoutAFileIsAMiss() {
        val embed = zanixEmbedUrl(1, 1, "sub")
        assertNull(zanixLink("""{"sources":[],"intro":{"start":0,"end":0}}""", embed, "ua"))
        assertNull(zanixLink("not json", embed, "ua"))
    }

    @Test
    fun playlistKeepsTheTallestRung() {
        val playlist = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2853820,RESOLUTION=1920x1080,CODECS="avc1.64001f",AUDIO="audio"
            /1080p/key/video.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=1200,RESOLUTION=640x360,CODECS="avc1.42e01e,mp4a.40.2"
            /360p/key/video.m3u8
        """.trimIndent()
        val cloud = ZanixLink("https://cdn.zanix.cyou/anime/key/master.m3u8", mapOf("Referer" to "https://zanixcloud.blog/"))
        val source = zanixPlayable(cloud, playlist, dub = false)
        assertEquals("1080p", source?.quality)
        // A real .m3u8 path needs no hint; the R-Cloud /p?t=… path does.
        assertEquals(false, source?.hls)
        assertEquals("ja", source?.audioLanguage)

        val rCloud = ZanixLink("https://novuscloud.buzz/p?t=master", emptyMap())
        assertEquals(true, zanixPlayable(rCloud, playlist, dub = true)?.hls)
        assertNull(zanixPlayable(cloud, "not a playlist", dub = false))
    }

    @Test
    fun aChallengePageIsBlocked() {
        assertTrue(zanixBlocked(403, ""))
        assertTrue(zanixBlocked(200, "<title>Just a moment...</title> challenge-platform"))
        assertTrue(zanixBlocked(200, "cf-browser-verification"))
        assertFalse(zanixBlocked(200, "var sourcesUrl = '/stream/getSources?t=abc';"))
    }
}
