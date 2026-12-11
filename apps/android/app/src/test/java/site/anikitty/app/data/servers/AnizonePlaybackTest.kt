// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnizonePlaybackTest {
    @Test
    fun searchReadsTheSlugAndMainTitle() {
        val arr = JSONArray()
            .put(show("siuvpqmq", "One Piece", listOf("One Piece")))
            .put(show("filmred1", "One Piece Film Red", emptyList()))
        val hits = anizoneSearchHits(itemsPage(arr))
        assertEquals(listOf("siuvpqmq", "filmred1"), hits.map { it.slug })
        assertEquals("siuvpqmq", anizonePickShow(hits, "One Piece")?.slug)
        assertEquals("filmred1", anizonePickShow(hits, "One Piece Film Red")?.slug)
        assertNull(anizonePickShow(hits, "Naruto"))
    }

    @Test
    fun searchKeepsATranslatedNameOnTheSameCard() {
        val arr = JSONArray().put(
            JSONObject()
                .put("slug", "fri12345")
                .put("main_title", "Frieren")
                .put("title_list", JSONObject().put("en", "Frieren").put("ja", "葬送のフリーレン")),
        )
        val hits = anizoneSearchHits(itemsPage(arr))
        val show = anizonePickShow(hits, "葬送のフリーレン")
        assertEquals("fri12345", show?.slug)
        assertTrue(show?.title == "Frieren" || show?.aliases?.contains("Frieren") == true)
        assertEquals("fri12345", anizonePickShow(hits, "Frieren")?.slug)
    }

    @Test
    fun episodePageUsesTheVidstackMasterAndSubtitles() {
        val player = JSONObject()
            .put("src", "https://files.example/hls/siuvpqmq/1/master.m3u8")
            .put(
                "subtitles",
                JSONArray().put(
                    JSONObject()
                        .put("title", "English")
                        .put("language", "en")
                        .put("format", "ass")
                        .put("file", "https://files.example/sub/en.ass"),
                ),
            )
        val offers = anizoneOffers("x-data=\"vidstackPlayer(JSON.parse('${jsEscape(player.toString())}'))\"")
        val sub = anizoneChoose(offers, dub = false)
        assertEquals("https://files.example/hls/siuvpqmq/1/master.m3u8", sub?.url)
        assertEquals(false, sub?.english)
        assertEquals("https://files.example/sub/en.ass", sub?.tracks?.single()?.url)
        assertEquals("en", sub?.tracks?.single()?.language)
        assertEquals("text/x-ssa", sub?.tracks?.single()?.mimeType)
        assertNull(anizoneChoose(offers, dub = true))
    }

    @Test
    fun aDubResolveMissesBecauseAnizoneServesTheJapaneseMaster() {
        val player = JSONObject().put("src", "https://files.example/master.m3u8")
        val offers = anizoneOffers("vidstackPlayer(JSON.parse('${jsEscape(player.toString())}'))")
        assertEquals("https://files.example/master.m3u8", anizoneChoose(offers, dub = false)?.url)
        assertNull(anizoneChoose(offers, dub = true))
    }

    @Test
    fun playlistKeepsTheTallestRungAndTheSiteHeaders() {
        val playlist = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720,CODECS="avc1.4d401f,mp4a.40.2"
            low.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
            high.m3u8
        """.trimIndent()
        val source = anizonePlayable(
            url = "https://files.example/master.m3u8",
            playlist = playlist,
            dub = false,
            tracks = emptyList(),
            userAgent = AnizoneServer.USER_AGENT,
        )
        assertEquals("1080p", source?.quality)
        assertEquals("AAC · SUB", source?.audio)
        assertEquals("ja", source?.audioLanguage)
        assertEquals(AnizoneServer.ORIGIN, source?.headers?.get("Origin"))
        assertEquals("${AnizoneServer.ORIGIN}/", source?.headers?.get("Referer"))
        assertEquals(false, source?.hls)
        assertNull(
            anizonePlayable(
                url = "http://files.example/master.m3u8",
                playlist = playlist,
                dub = false,
                tracks = emptyList(),
                userAgent = AnizoneServer.USER_AGENT,
            ),
        )
    }

    @Test
    fun pathsStayOnTheShowTheSearchFound() {
        assertEquals(
            listOf(
                "https://anizone.to/anime?search=One%20Piece",
                "https://anizone.to/index.php/anime?search=One%20Piece",
            ),
            anizoneSearchUrls("One Piece"),
        )
        assertEquals(
            listOf(
                "https://anizone.to/anime/siuvpqmq/3",
                "https://anizone.to/index.php/anime/siuvpqmq/3",
            ),
            anizoneEpisodeUrls("siuvpqmq", 3),
        )
        assertEquals(
            listOf(
                "Frieren: Beyond Journey`s End",
                "Frieren: Beyond Journey's End",
                "Frieren",
            ),
            anizoneQueries("Frieren: Beyond Journey's End"),
        )
        assertEquals(listOf("One Piece"), anizoneQueries("One Piece"))
    }

    @Test
    fun aBacktickTitleIsTheSameShow() {
        // The site stores apostrophes as backticks, so its card never matches a
        // plain AniList title unless both spellings normalize the same way.
        val arr = JSONArray().put(
            JSONObject()
                .put("slug", "mdkytdqp")
                .put("main_title", "Sousou no Frieren")
                .put(
                    "title_list",
                    JSONObject().put("1", "Frieren: Beyond Journey`s End").put("2", "Frieren"),
                ),
        )
        val hits = anizoneSearchHits(itemsPage(arr))
        assertEquals("mdkytdqp", anizonePickShow(hits, "Frieren: Beyond Journey's End")?.slug)
        assertEquals("mdkytdqp", anizonePickShow(hits, "Frieren")?.slug)
    }

    @Test
    fun aChallengePageIsBlockedWithoutTheStatusCode() {
        assertTrue(anizoneBlocked(403, ""))
        assertTrue(anizoneBlocked(200, "<title>Just a moment...</title> challenge-platform"))
        assertFalse(anizoneBlocked(200, "vidstackPlayer(JSON.parse('{\"src\":\"https://files.example/master.m3u8\"}'))"))
        assertFalse(AnizoneServer.MISSING.contains("404"))
        assertFalse(AnizoneServer.BLOCKED.contains("403"))
    }

    private fun show(slug: String, title: String, aliases: List<String>): JSONObject {
        val o = JSONObject().put("slug", slug).put("main_title", title)
        if (aliases.isNotEmpty()) {
            val list = JSONObject()
            aliases.forEachIndexed { i, a -> list.put(i.toString(), a) }
            o.put("title_list", list)
        }
        return o
    }

    private fun itemsPage(arr: JSONArray): String =
        "<div x-data=\"{ items: JSON.parse('${jsEscape(arr.toString())}') }\"></div>"

    /** The site embeds JSON inside a JavaScript string: every quote becomes `\u0022`. */
    private fun jsEscape(json: String): String = json.replace("\"", "\\u0022")
}
