// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnilightPlaybackTest {
    @Test
    fun identityAndHardFailures() {
        assertEquals("anilight", AnilightServer.ID)
        assertEquals("AniLight", AnilightServer(cache = null).server.name)
        assertEquals(AnilightServer.SITE, AnilightServer(cache = null).server.siteUrl)
        assertTrue(AnilightServer.MISSING.contains("AniLight"))
        assertTrue(isHardProviderFailure(AnilightServer.BLOCKED))
        assertFalse(isHardProviderFailure(AnilightServer.MISSING))
        assertFalse(isHardProviderFailure(AnilightServer.DUB))
    }

    @Test
    fun searchKeepsTheAnilistIdOnTheSlug() {
        val hits = anilightSearchHits(
            """
            [
              {"slug":"kusuriya-no-hitorigoto","anilistId":161645,"title":{"english":"The Apothecary Diaries"}},
              {"slug":"kusuriya-no-hitorigoto-3rd-season-bruw","anilistId":195516}
            ]
            """.trimIndent(),
        )
        assertEquals("kusuriya-no-hitorigoto-3rd-season-bruw", hits.first { it.anilistId == 195516 }.slug)
        assertEquals(195516, anilightAnime("""{"slug":"kusuriya-no-hitorigoto-3rd-season-bruw","anilistId":195516}""")?.anilistId)
        assertNull(anilightAnime("""{"slug":"missing"}"""))
    }

    @Test
    fun sessionAndFileStayOnTheNamedProxy() {
        val session = anilightSession(
            """{"sessionToken":"s1.token","expiresAt":1796513038332}""",
        )
        assertEquals("s1.token", session?.first)
        assertNull(anilightSession("""{"expiresAt":1}"""))
        val json = """
            {
              "streamProxies":["https://media.satella.buzz"],
              "sources":[
                {"url":"file.token","quality":"480p","type":"mp4"},
                {"url":"best.token","quality":"1080p","type":"mp4"},
                {"url":"https://evil.example/steal.mp4","quality":"720p","type":"mp4"}
              ],
              "tracks":[
                {"kind":"captions","lang":"de","url":"de.token"},
                {"kind":"captions","lang":"en","url":"en.token"}
              ]
            }
        """.trimIndent()
        val files = anilightSources(json)
        assertEquals("1080p", files.first().quality)
        assertEquals("https://media.satella.buzz/e/best.token", files.first().url)
        assertTrue(files.none { it.url.contains("evil.example") })
        assertEquals(
            "https://api.anilight.live/api/proxy/captions?token=en.token",
            anilightCaptions(json).first().url,
        )
        assertEquals("en", anilightCaptions(json).first().language)
        val playable = anilightPlayables(json, dub = false, userAgent = AnilightServer.USER_AGENT).first()
        assertEquals("https://anilight.live/", playable.headers["Referer"])
        assertEquals("1080p", playable.quality)
        assertEquals("SUB", playable.audio)
        assertFalse(playable.hls)
        assertNull(anilightFileUrl("file.token", emptyList()))
        assertNull(anilightFileUrl("../secret", listOf("https://media.satella.buzz")))
        assertNull(anilightFileUrl("file.token", listOf("http://media.satella.buzz")))
    }
}
