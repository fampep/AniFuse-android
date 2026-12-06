// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimePahePlaybackTest {
    private val search = """
        {"total":2,"data":[
          {"id":5319,"title":"Frieren: Beyond Journey's End","type":"TV","episodes":28,
           "year":2023,"score":9.24,"session":"18509eb4-91c1-8c91-7d14-21d801f2c732"},
          {"id":5802,"title":"Frieren: Beyond Journey's End Mini Anime","type":"ONA","episodes":24,
           "year":2023,"score":7.36,"session":"e79b4f57-e411-3a6c-3916-e3c5c3bf2c5d"}
        ]}
    """.trimIndent()

    private val release = """
        {"total":3,"per_page":30,"last_page":1,"data":[
          {"episode":1,"disc":"BD","audio":"eng","session":"eng-ep-one"},
          {"episode":1,"disc":"BD","audio":"jpn","session":"jpn-ep-one"},
          {"episode":2,"disc":"BD","audio":"jpn","session":"jpn-ep-two"}
        ]}
    """.trimIndent()

    private val play = """
        <div class="click-to-load" data-url="https://kwik.cx/e/default">
        <button type="button" data-src="https://kwik.cx/e/a360" data-url="https://kwik.cx/e/a360"
          data-fansub="SEV" data-resolution="360" data-audio="jpn" data-av1="0" class="dropdown-item">SEV · 360p</button>
        <button type="button" data-src="https://kwik.cx/e/a720" data-resolution="720" data-audio="jpn"
          class="dropdown-item">SEV · 720p</button>
        <button type="button" data-src="https://kwik.cx/e/a1080" data-resolution="1080" data-audio="jpn"
          class="dropdown-item active">SEV · 1080p</button>
        <button type="button" data-src="https://kwik.cx/e/e360" data-resolution="360" data-audio="eng"
          class="dropdown-item">SEV · 360p eng</button>
    """.trimIndent()

    @Test
    fun titlesComeFromTheAniListHintAndSkipMal() {
        assertEquals(
            listOf("Frieren", "Sousou no Frieren"),
            animePaheTitles("Frieren || Sousou no Frieren || mal:52991"),
        )
        assertTrue(animePaheTitles(null).isEmpty())
        assertTrue(animePaheTitles("mal:1").isEmpty())
    }

    @Test
    fun theClosestSearchHitWins() {
        val shows = animePaheShows(search)
        assertEquals(2, shows.size)
        assertEquals(
            "18509eb4-91c1-8c91-7d14-21d801f2c732",
            animePahePickShow(shows, "Frieren: Beyond Journey's End")?.session,
        )
        assertEquals(
            "18509eb4-91c1-8c91-7d14-21d801f2c732",
            animePahePickShow(shows, "frieren beyond journeys end")?.session,
        )
        assertEquals(
            "e79b4f57-e411-3a6c-3916-e3c5c3bf2c5d",
            animePahePickShow(shows, "Frieren Beyond Journeys End Mini Anime")?.session,
        )
        assertNull(animePahePickShow(shows, "Naruto"))
        assertTrue(animePaheShows("not json").isEmpty())
    }

    @Test
    fun theReleaseRowFollowsTheRequestedAudio() {
        assertEquals("jpn-ep-one", animePaheEpisode(release, 1, dub = false)?.session)
        assertEquals("eng-ep-one", animePaheEpisode(release, 1, dub = true)?.session)
        assertEquals("jpn-ep-two", animePaheEpisode(release, 2, dub = false)?.session)
        // No English track on episode two: dub must fail instead of crossing audio.
        assertNull(animePaheEpisode(release, 2, dub = true))
        assertNull(animePaheEpisode(release, 9, dub = false))
        assertNull(animePaheEpisode("{}", 1, dub = false))
    }

    @Test
    fun mirrorsAreReadFromThePlayPagePerAudio() {
        val mirrors = animePaheMirrors(play)
        assertEquals(4, mirrors.size)
        assertTrue(animePaheMirrors("<div></div>").isEmpty())

        val sub = animePahePickMirror(mirrors, dub = false)
        assertEquals(listOf(1080, 720, 360), sub?.map { it.resolution })
        assertEquals("https://kwik.cx/e/a1080", sub?.first()?.url)

        val dub = animePahePickMirror(mirrors, dub = true)
        assertEquals(listOf(360), dub?.map { it.resolution })
        assertEquals("eng", dub?.first()?.audio)
    }

    @Test
    fun theClickToLoadEmbedIsTheFallbackWhenButtonsAreMissing() {
        val html = """
            <div class="click-to-load" data-url="https://kwik.cx/e/only">
        """.trimIndent()
        val mirrors = animePaheMirrors(html)
        assertEquals(1, mirrors.size)
        assertEquals("https://kwik.cx/e/only", mirrors.first().url)
        assertEquals(1080, mirrors.first().resolution)
        assertEquals(listOf(1080), animePahePickMirror(mirrors, dub = false)?.map { it.resolution })
        // Unknown audio never plays for a dub request.
        assertNull(animePahePickMirror(mirrors, dub = true))
    }

    @Test
    fun aPlainKwikPageNamesItsHlsMaster() {
        val html = """
            <script>const source='https://vault-08.uwucdn.top/stream/08/13/abc/uwu.m3u8';</script>
        """.trimIndent()
        assertEquals(
            "https://vault-08.uwucdn.top/stream/08/13/abc/uwu.m3u8",
            animePaheStreamUrl(html),
        )
    }

    @Test
    fun aPackedKwikPageIsUnpackedToItsHlsMaster() {
        val packed = javaClass.getResourceAsStream("/animepahe/kwik_packed.html")
            ?.bufferedReader()?.use { it.readText() }
        assertNotNull(packed)
        val unpacked = animePaheUnpack(packed!!)
        assertNotNull(unpacked)
        assertTrue(unpacked!!.contains("const source="))
        assertEquals(
            "https://vault-08.uwucdn.top/stream/08/13/2c42dca1bbf0c061e3add6d1874a1d01498fb3e29c62e17071b0b2802b4e8b06/uwu.m3u8",
            animePaheStreamUrl(packed),
        )
    }

    @Test
    fun aCloudflareGateIsNotMistakenForAPage() {
        assertTrue(animePaheChallenged("<html><title>Just a moment...</title>"))
        assertTrue(animePaheChallenged("<html><title>Attention Required! | Cloudflare</title>"))
        assertFalse(animePaheChallenged("""{"total":1,"data":[]}"""))
        assertFalse(animePaheChallenged("<html><body>play</body></html>"))
        assertNull(animePaheStreamUrl("<html>Attention Required! | Cloudflare</html>"))
    }
}
