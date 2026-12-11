// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class VoePlaybackTest {
    @Test
    fun identityAndHardFailures() {
        assertEquals("voe", VoeServer.ID)
        assertEquals("VOE", VoeServer(cache = null).server.name)
        assertEquals(VoeServer.SITE, VoeServer(cache = null).server.siteUrl)
        assertTrue(VoeServer.MISSING.contains("VOE"))
        assertTrue(isHardProviderFailure(VoeServer.BLOCKED))
        assertFalse(isHardProviderFailure(VoeServer.MISSING))
        assertFalse(isHardProviderFailure(VoeServer.DUB))
        assertFalse(isHardProviderFailure("VOE rate limit."))
    }

    @Test
    fun searchDropsTheMalHintAndKeepsTheShowSlug() {
        assertEquals(listOf("Blue Period"), voeSearchQueries("Blue Period || mal:128705"))
        assertEquals("abc123", voeSearchNonce("""{"search_actions":"abc123"}"""))
        val hits = voeSearchHits(
            """
            {"success":true,"data":{"html":"<a href=\"https://anihq.cc/anime-show/blue-period/\" title=\"Blue Period\"></a><a href=\"https://anihq.cc/anime-show/../evil/\" title=\"Nope\"></a>"}}
            """.trimIndent(),
        )
        assertEquals("blue-period", hits.single().slug)
        assertEquals(2, voeTitleRank(hits.single().title, "Blue Period"))
        assertEquals(0, voeTitleRank(hits.single().title, "One Piece"))
    }

    @Test
    fun bannerIdConfirmsTheSeasonAndAMissingBannerNeedsTheSameTitle() {
        val banner = """<img src="https://anihq.cc/wp-content/uploads/128705-x78UTJPCbqbd.webp" alt="Blue Period Background">"""
        assertEquals(128705, voeBannerId(banner))
        assertTrue(voeShowMatches(banner, 128705, emptyList()))
        assertFalse(voeShowMatches(banner, 21, listOf("Blue Period")))
        val titled = """<span class="anime">ONE PIECE</span>"""
        assertNull(voeBannerId(titled))
        assertTrue(voeShowMatches(titled, 21, listOf("ONE PIECE")))
        assertFalse(voeShowMatches(titled, 21, listOf("One Piece Film Red")))
        assertEquals(
            "https://anihq.cc/watch/blue-period-episode-1/",
            voeWatchUrl("blue-period", 1),
        )
    }

    @Test
    fun episodeButtonsKeepVoeAndTheRequestedAudio() {
        val html = """
            <div class="player-selection player-sub">
              <span data-embed-id="U3RyZWFtLTFzdWI=:aHR0cHM6Ly92b2Uuc3gvZS9yOHJweXZjaHRkYm0=">Stream-1</span>
              <span data-embed-id="U3RyZWFtLTJzdWI=:aHR0cHM6Ly9taXhkcm9wLmFnL2UvZGtrNjNlZ3hpdjgxcHA=">Stream-2</span>
            </div>
            <div class="player-selection player-dub">
              <span data-embed-id="U3RyZWFtLTFkdWI=:aHR0cHM6Ly92b2Uuc3gvZS92bGcwZnVqdnZhNzM=">Stream-1</span>
            </div>
        """.trimIndent()
        val embeds = voePageEmbeds(html)
        assertEquals("r8rpyvchtdbm", voeChoose(embeds, dub = false)?.code)
        assertEquals("vlg0fujvva73", voeChoose(embeds, dub = true)?.code)
        assertEquals(1, voeEpisodeNumber("""{"episodeNumber":1}"""))
        assertEquals(
            "https://player.example/e/abc12345",
            voeJump(
                """<script>window.location.href = 'https://player.example/e/abc12345';</script>""",
                "https://voe.sx/e/abc12345",
            ),
        )
        assertNull(voeJump("""<script>window.location.href = 'https://ads.example/out';</script>""", "https://voe.sx/e/abc"))
    }

    @Test
    fun unpackDropsTheDecoyAndKeepsTheMaster() {
        val json = """{"source":"https://cdn.example/master.m3u8","direct_access_url":"https://cdn.example/a.mp4"}"""
        val opened = voeOpened(voeUnpack(pack(json))!!)
        assertEquals("https://cdn.example/master.m3u8", opened?.playlist)
        assertEquals("https://cdn.example/a.mp4", opened?.files?.single()?.url)
        val listed = voeOpened(
            """
            {
              "source":"https://cdn.example/master.m3u8",
              "direct_access_url":"https://cdn.example/other/a_l.mp4",
              "fallback":[
                {"file":"https://cdn.example/a_l.mp4","type":"mp4","label":"480"},
                {"file":"https://cdn.example/a_h.mp4","type":"mp4","label":"1080"},
                {"file":"https://cdn.example/a_n.mp4","type":"mp4","label":"720"},
                {"file":"https://test-videos.co.uk/a.mp4","type":"mp4","label":"1080"}
              ]
            }
            """.trimIndent(),
        )
        assertEquals(listOf("1080p", "720p", "480p"), listed?.files?.map { it.label })
        assertEquals("a_h.mp4", voeFileKey(listed!!.files.first().url))
        assertNull(voeOpened("""{"source":"https://test-videos.co.uk/vids/a.mp4"}"""))
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1,RESOLUTION=1280x720
            low.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
            high.m3u8
        """.trimIndent()
        assertTrue(voeIsMaster(master))
        assertTrue(voeBestVariant(master).contains("1920x1080"))
        assertEquals("https://cdn.example/high.m3u8", voeMediaUrl(master, "https://cdn.example/master.m3u8"))
        assertEquals("https://cdn.example/seg-1.m4s", voeSegmentUrl("#EXTM3U\nseg-1.m4s\n", "https://cdn.example/high.m3u8"))
        assertEquals("https://player.example/", voePlaybackHeaders("agent", "https://player.example")["Referer"])
    }

    private fun pack(json: String): String {
        val inner = Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
        val shifted = inner.reversed().map { ch -> (ch.code + 3).toChar() }.joinToString("")
        val outer = Base64.getEncoder().encodeToString(shifted.toByteArray(Charsets.ISO_8859_1))
        return voeRot13(outer)
    }
}
