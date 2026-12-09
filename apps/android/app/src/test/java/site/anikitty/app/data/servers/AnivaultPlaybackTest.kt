// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnivaultPlaybackTest {
    private val search = """
        [
          {"id":"382jg0zkac","watchCode":"4cmv4nw","name":"Frieren: Beyond Journey\u2019s End","romanizedName":"Sousou no Frieren","year":2023,"format":"Series"},
          {"id":"v7oxm7r0ds","watchCode":"43ej5dh","name":"Frieren Mini","romanizedName":"Frieren Mini","year":2024,"format":"ONA"}
        ]
    """.trimIndent()

    private val episode = """
        {"tracks":[
          {"track":"ssub","streams":[{"url":"https://drift-72.fernecho.top/m/abc.m3u8","expires_at":"2026-12-08T19:50:47.000Z","captions":[
            {"src":"https://drift-72.fernecho.top/a/ja.jpg","label":"Japanese","language":"ja","kind":"subtitles"},
            {"src":"https://drift-72.fernecho.top/a/en.jpg","label":"English","language":"en-US","kind":"subtitles"}
          ]}]},
          {"track":"dub","streams":[{"url":"https://drift-72.fernecho.top/m/dub.m3u8"}]},
          {"track":"sub","streams":[{"url":"https://drift-72.fernecho.top/m/sub.m3u8"}]}
        ]}
    """.trimIndent()

    @Test
    fun searchPicksByEnglishOrRomajiName() {
        assertEquals("4cmv4nw", anivaultPickShow(search, "Frieren: Beyond Journey's End")?.watchCode)
        assertEquals("382jg0zkac", anivaultPickShow(search, "Sousou no Frieren")?.id)
        // A hint list still matches its usable part.
        assertEquals("4cmv4nw", anivaultPickShow(search, "Frieren: Beyond Journey's End || mal:154587")?.watchCode)
        assertNull(anivaultPickShow(search, "Bleach"))
    }

    @Test
    fun episodePageHandsOutTheGrant() {
        val html = """<script>{"data":{"playbackGrant":"fPy0SukR3LRGINqQ7LScqPNa_1MPivXeTl8PmeVleJa79Aj3SxVXwOHtIQ"}}</script>"""
        val page = anivaultReadPage(html, "playback=abc123")
        assertNotNull(page)
        assertEquals("fPy0SukR3LRGINqQ7LScqPNa_1MPivXeTl8PmeVleJa79Aj3SxVXwOHtIQ", page?.grant)
        assertEquals("playback=abc123", page?.cookie)
        // A page without a grant is not usable.
        assertNull(anivaultReadPage("<html>no grant here</html>", ""))
    }

    @Test
    fun subPlaysTheSoftSubMasterAndKeepsCaptions() {
        val sources = anivaultSources(tracks(), "sub")
        assertEquals(1, sources.size)
        val source = sources.first()
        assertEquals("https://drift-72.fernecho.top/m/abc.m3u8", source.url)
        assertTrue(source.hls)
        assertEquals("SUB", source.audio)
        assertEquals("ja", source.audioLanguage)
        assertEquals(2, source.subtitles.size)
        // English leads.
        assertEquals("en", source.subtitles.first().language)
        assertEquals(0, source.stripBytes)
    }

    @Test
    fun dubNeverFallsBackToASubTrack() {
        val dub = anivaultSources(tracks(), "dub")
        assertEquals(listOf("https://drift-72.fernecho.top/m/dub.m3u8"), dub.map { it.url })
        assertEquals("DUB", dub.single().audio)
        // A payload without a dub track returns nothing rather than a sub row.
        val subOnly = """{"tracks":[{"track":"ssub","streams":[{"url":"https://x/y.m3u8"}]}]}"""
        assertTrue(anivaultSources(tracksJson(subOnly), "dub").isEmpty())
    }

    @Test
    fun rawDoesNotBorrowASubStream() {
        assertTrue(anivaultSources(tracks(), "raw").isEmpty())
    }

    private fun tracksJson(payload: String) = org.json.JSONObject(payload).optJSONArray("tracks")!!

    private fun tracks(): JSONArray = org.json.JSONObject(episode).optJSONArray("tracks")!!

    @Test
    fun officialSessionGivesTheMasterAndItsCaptions() {
        val html = """<html><body><script type="application/json" id="strmcx-stream">{"src":"https://vaultglow.example/m/abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789.m3u8","src_type":"application/x-mpegurl","tracks":[{"file":"https://vaultglow.example/a/ja.jpeg","label":"Japanese","lang":"ja","kind":"subtitles"},{"file":"https://vaultglow.example/a/en.jpeg","label":"English","lang":"en","kind":"subtitles","default":true}],"thumbnails":"https://vaultglow.example/a/t.jpeg"}</script></body></html>"""
        val session = strmcxRead(html)
        assertNotNull(session)
        val sources = strmcxSources(session!!, "sub")
        assertEquals(1, sources.size)
        val source = sources.single()
        assertTrue(source.url.endsWith(".m3u8"))
        assertTrue(source.hls)
        assertEquals("SUB", source.audio)
        assertEquals("https://strm.cx", source.headers["Origin"])
        assertEquals(2, source.subtitles.size)
        assertEquals("en", source.subtitles.first().language)
        // The page without the JSON is not a session.
        assertNull(strmcxRead("<html>nothing here</html>"))
    }

    @Test
    fun dubSessionKeepsTheDubTrackName() {
        val session = strmcxRead(
            """<script type="application/json" id="strmcx-stream">{"src":"https://v.example/m/x.m3u8","src_type":"application/x-mpegurl","tracks":[]}</script>""",
        )
        assertNotNull(session)
        assertEquals("DUB", strmcxSources(session!!, "dub").single().audio)
    }

    @Test
    fun captionsAreAssBehindTheirImageNames() {
        // strm.cx serves SubStation Alpha from paths that end in .jpeg; the
        // player must be told, or it parses ASS as WebVTT and fails the source.
        assertEquals("text/x-ssa", strmcxCaptionMime("https://cdn.example/a/3596.jpeg"))
        assertEquals("text/x-ssa", strmcxCaptionMime("https://cdn.example/a/ep.ass"))
        assertEquals("text/vtt", strmcxCaptionMime("https://cdn.example/a/ep.vtt"))
        assertEquals("application/x-subrip", strmcxCaptionMime("https://cdn.example/a/ep.srt"))
        val session = strmcxRead(
            """<script type="application/json" id="strmcx-stream">{"src":"https://v.example/m/x.m3u8","src_type":"application/x-mpegurl","tracks":[{"file":"https://v.example/a/en.jpeg","label":"English","lang":"en","kind":"subtitles"}]}</script>""",
        )
        assertNotNull(session)
        assertEquals("text/x-ssa", strmcxSources(session!!, "sub").single().subtitles.single().mimeType)
    }
}
