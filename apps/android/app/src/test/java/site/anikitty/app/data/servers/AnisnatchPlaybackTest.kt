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
    fun embedUrlUsesTheMalIdAndTheRequestedLanguage() {
        assertEquals(
            "https://anisnatch.to/embed/server-1/mal/21/1/sub",
            anisnatchEmbedUrl(21, 1, dub = false),
        )
        assertEquals(
            "https://anisnatch.to/embed/server-1/mal/21/3/dub",
            anisnatchEmbedUrl(21, 3, dub = true),
        )
    }

    @Test
    fun theEmbedPageNamesThePlayerIframeAndNotAnAd() {
        val html = """
            <iframe id="ad-slot" src="https://ads.example/banner"></iframe>
            <iframe id="player"
                src="/video/embed-1/token/21-1-1~2~3~4~5-ja"
                frameborder="0"></iframe>
        """.trimIndent()
        assertEquals(
            "/video/embed-1/token/21-1-1~2~3~4~5-ja",
            anisnatchIframeSrc(html, "player"),
        )
        assertEquals(
            "https://anisnatch.to/video/embed-1/token/21-1-1~2~3~4~5-ja",
            anisnatchAbsolute(
                "/video/embed-1/token/21-1-1~2~3~4~5-ja",
                "https://anisnatch.to/embed/server-1/mal/21/1/sub",
            ),
        )
    }

    @Test
    fun thePlayerPageNamesTheMasterPlaylist() {
        val html = """
            <iframe id="player" src="https://as.z0r0.top/token"></iframe>
            <script>
              var file = "https:\/\/c1.z0r0.top\/abc\/master.m3u8";
            </script>
        """.trimIndent()
        assertEquals("https://as.z0r0.top/token", anisnatchIframeSrc(html, "player"))
        assertEquals(
            "https://c1.z0r0.top/abc/master.m3u8",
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
        assertEquals("https://as.z0r0.top", anisnatchPlayerOrigin("https://as.z0r0.top/token"))
        assertNull(anisnatchPlayerOrigin("not a url"))
        assertNull(anisnatchPlaylist("<html>no playlist</html>"))
        assertNull(anisnatchIframeSrc("<iframe src=\"/ad\"></iframe>", "player"))
    }

    @Test
    fun aChallengePageIsBlocked() {
        assertTrue(anisnatchBlocked("<title>Just a moment...</title> challenge-platform"))
        assertTrue(anisnatchBlocked("<title>Wait a second...</title>"))
        assertTrue(anisnatchBlocked("<title>Attention Required! | Cloudflare</title>"))
        assertFalse(anisnatchBlocked("<iframe id=\"player\" src=\"/video/embed-1/x\">"))
    }
}

private const val TEST_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/131.0.0.0 Mobile Safari/537.36"
