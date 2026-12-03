// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AniRexPlaybackTest {
    @Test
    fun watchApiListsFlixCloudEmbeds() {
        val players = anirexPlayers(
            """
            {"anime_id":210482,"episode":1,"audio":"dual","servers":[
              {"id":1,"player_url":"https://flixcloud.cc/e/vievo22zsv4w?v=2","audio":"dual"}
            ],"duration_seconds":1516}
            """.trimIndent(),
        )
        assertEquals(1, players.size)
        assertEquals("https://flixcloud.cc/e/vievo22zsv4w?v=2", players.single().url)
        assertEquals("dual", players.single().audio)
        assertEquals(
            listOf("https://flixcloud.cc/e/vievo22zsv4w?v=2"),
            anirexPlayerUrls(
                """{"servers":[{"player_url":"https://flixcloud.cc/e/vievo22zsv4w?v=2"}]}""",
            ),
        )
        assertTrue(anirexPlayerUrls("""{"servers":[]}""").isEmpty())
        assertTrue(anirexPlayerUrls("not-json").isEmpty())
        assertEquals(
            listOf("https://flixcloud.cc/e/dual"),
            anirexPlayersForAudio(
                listOf(
                    AniRexPlayer("https://flixcloud.cc/e/dual", "dual"),
                    AniRexPlayer("https://flixcloud.cc/e/sub", "sub"),
                ),
                "dub",
            ).map { it.url },
        )
        // Opposite-audio-only lists stay empty — do not burn the race on wrong audio.
        assertTrue(
            anirexPlayersForAudio(
                listOf(AniRexPlayer("https://flixcloud.cc/e/sub", "sub")),
                "dub",
            ).isEmpty(),
        )
        assertTrue(AniRexServer.MISSING.contains("AniRex"))
        assertTrue(AniRexServer.MISSING.contains("does not have"))
        assertTrue(AniRexServer.BLOCKED.contains("could not be reached"))
        assertTrue(AniRexServer.TIMEOUT.contains("timed out"))
        assertFalse(isHardProviderFailure(AniRexServer.PLAYLIST_MISS))
        assertTrue(isHardProviderFailure(AniRexServer.TIMEOUT))
        assertEquals(AniRexServer.BLOCKED, anirexHttpFailure(403, "Just a moment..."))
        assertEquals(AniRexServer.MISSING, anirexHttpFailure(404, """{"message":"No stream available for this episode"}"""))
        assertEquals(AniRexServer.BLOCKED, anirexHttpFailure(0, ""))
        assertEquals(AniRexServer.BLOCKED, anirexHttpFailure(500, "<html>Server Error</html>"))
        assertTrue(isHardProviderFailure(anirexHttpFailure(502, "bad gateway")))
        assertFalse(isHardProviderFailure(AniRexServer.MISSING))
    }

    @Test
    fun deadFlixHostBypassesPlayCache() {
        AniRexServer.clearPlayCache()
        PlaybackHostHealth.clear()
        val source = PlayableSource(
            url = "https://dead-cdn.example/play.m3u8",
            headers = emptyMap(),
        )
        AniRexServer.playCachePut(1, 2, "sub", listOf(source))
        assertEquals(1, AniRexServer.playCacheHit(1, 2, "sub")?.size)
        PlaybackHostHealth.note("dead-cdn.example", ok = false)
        // A failed CDN must force a fresh Flix token, not replay the dead source.
        assertNull(AniRexServer.playCacheHit(1, 2, "sub"))
        PlaybackHostHealth.clear()
        AniRexServer.clearPlayCache()
    }
}
