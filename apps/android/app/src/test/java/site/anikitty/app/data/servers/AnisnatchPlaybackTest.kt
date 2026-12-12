// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnisnatchPlaybackTest {
    @Test
    fun watchUrlKeepsTheMalIdAndEpisode() {
        assertEquals(
            "https://anisnatch.to/watch/21?ep=1",
            anisnatchWatchUrl(21, 1),
        )
    }

    @Test
    fun theWatchPageNamesThePlayerIframeAndNotAnAd() {
        val html = """
            <iframe id="ad-slot" src="https://ads.example/banner"></iframe>
            <iframe id="video-player"
                src="https://anisnatch.to/video/snatch/token/21-1-1~2~3~4~5-bn"
                frameborder="0"></iframe>
        """.trimIndent()
        assertEquals(
            "https://anisnatch.to/video/snatch/token/21-1-1~2~3~4~5-bn",
            anisnatchIframeSrc(html, "video-player"),
        )
    }

    @Test
    fun thePlayerPageNamesTheMasterPlaylist() {
        val html = """
            <script>
              var file = "https:\/\/c1.z0r0.top\/0d81fb1e6f19e45e6010400bb9a77c0d\/master.m3u8";
            </script>
        """.trimIndent()
        assertEquals(
            "https://c1.z0r0.top/0d81fb1e6f19e45e6010400bb9a77c0d/master.m3u8",
            anisnatchPlaylist(html),
        )
    }

    @Test
    fun thePlayableUsesThePlayerOriginAsItsReferer() {
        val sub = anisnatchPlayable(
            url = "https://c1.z0r0.top/abc/master.m3u8",
            dub = false,
            referer = "https://as.z0r0.top/",
            origin = "https://as.z0r0.top",
            userAgent = TEST_UA,
        )
        assertEquals("https://c1.z0r0.top/abc/master.m3u8", sub.url)
        assertEquals("SUB", sub.label)
        assertEquals("SUB", sub.audio)
        assertEquals("ja", sub.audioLanguage)
        assertTrue(sub.hls)
        assertNull(sub.quality)
        assertEquals("https://as.z0r0.top/", sub.headers["Referer"])
        assertEquals("https://as.z0r0.top", sub.headers["Origin"])

        val dub = anisnatchPlayable(
            url = "https://c1.z0r0.top/def/master.m3u8",
            dub = true,
            referer = "https://as.z0r0.top/",
            origin = "https://as.z0r0.top",
            userAgent = TEST_UA,
        )
        assertEquals("DUB", dub.label)
        assertEquals("DUB", dub.audio)
        assertEquals("en", dub.audioLanguage)
    }

    @Test
    fun pathsStayOnThePublicSite() {
        assertEquals(
            "https://anisnatch.to/video/snatch/token/21-1",
            anisnatchAbsolute("/video/snatch/token/21-1", "https://anisnatch.to/watch/21"),
        )
        assertEquals("https://as.z0r0.top", anisnatchPlayerOrigin("https://as.z0r0.top/token"))
        assertNull(anisnatchPlayerOrigin("not a url"))
        assertNull(anisnatchPlaylist("<html>no playlist</html>"))
    }

    @Test
    fun aChallengePageIsBlocked() {
        assertTrue(anisnatchBlocked("<title>Just a moment...</title> challenge-platform"))
        assertTrue(anisnatchBlocked("<title>Attention Required! | Cloudflare</title>"))
        assertFalse(anisnatchBlocked("<iframe id=\"player\" src=\"/video/snatch/x\">"))
    }
}

private const val TEST_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/131.0.0.0 Mobile Safari/537.36"
