// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimePahePlaybackTest {
    @Test
    fun searchReadsTheShowAndSession() {
        val payload = """
            {"total":2,"data":[
              {"id":6673,"title":"Hokuto no Ken: Fist of the North Star","type":"TV","episodes":152,
               "status":"Completed","session":"0ea38bc6-390a-ec84-3b78-6bf631695e72"},
              {"id":12,"title":"One Piece","type":"TV","episodes":1000,"session":"274e9ed7-ed49-fbf9-0354-e21fb942a293"}
            ]}
        """.trimIndent()
        val shows = animepaheSearch(payload)
        assertEquals(listOf(6673, 12), shows.map { it.id })
        assertEquals("0ea38bc6-390a-ec84-3b78-6bf631695e72", shows.first().session)
        assertEquals(emptyList<AnimePaheShow>(), animepaheSearch("not json"))
    }

    @Test
    fun pickShowPrefersAnExactTitle() {
        val shows = listOf(
            AnimePaheShow(1, "a", "One Piece Film: Red"),
            AnimePaheShow(2, "b", "One Piece"),
        )
        assertEquals(2, animepahePickShow(shows, listOf("One Piece"))?.id)
        assertEquals(1, animepahePickShow(shows, listOf("One Piece Film: Red"))?.id)
        assertNull(animepahePickShow(shows, listOf("Naruto")))
    }

    @Test
    fun cachedShowKeepsTheIdAndSession() {
        val show = animepaheCachedShow("6673:0ea38bc6-390a-ec84-3b78-6bf631695e72")
        assertEquals(6673, show?.id)
        assertEquals("0ea38bc6-390a-ec84-3b78-6bf631695e72", show?.session)
        assertNull(animepaheCachedShow("broken"))
    }

    @Test
    fun releaseReadsEpisodesAndPages() {
        val payload = """
            {"total":152,"per_page":30,"current_page":1,"last_page":6,"data":[
              {"id":1,"episode":1,"session":"6a7d54f33c4419eb0a7ba4c934f47c343fda1c9ac68cf200971783865e106b05"},
              {"id":2,"episode":2,"session":"6df42f1c78d3f965a51d55115439e2702bc980d97705b1c11f938a6eb7592846"}
            ]}
        """.trimIndent()
        val release = animepaheRelease(payload)
        assertEquals(30, release.perPage)
        assertEquals(6, release.lastPage)
        assertEquals(2, release.rows.size)
        assertEquals(2, animepaheEpisode(release.rows, 2)?.number)
        assertNull(animepaheEpisode(release.rows, 9))
        assertEquals(emptyList<AnimePaheEpisode>(), animepaheRelease("not json").rows)
    }

    @Test
    fun playPageStatesTheAnilistId() {
        val html = "<meta name=\"id\" content=\"6673\">" +
            "<meta name=\"anilist\" content=\"169228\">" +
            "<meta name=\"mal\" content=\"56646\">"
        assertEquals(169228, animepaheAnilistId(html))
        assertNull(animepaheAnilistId("<html><body>animepahe</body></html>"))
    }

    @Test
    fun embedsPickTheTallestMatchingAudio() {
        val html = """
            <button type="button" data-src="https://kwik.cx/e/0Ic3pKCiptXO" data-fansub="Amazon" data-resolution="360" data-audio="jpn" data-av1="0" class="dropdown-item">Amazon · 360p</button>
            <button type="button" data-src="https://kwik.cx/e/cDjJRjMifWUY" data-fansub="Amazon" data-resolution="1080" data-audio="jpn" data-av1="0" class="dropdown-item active">Amazon · 1080p</button>
            <button type="button" data-src="https://kwik.cx/e/WxGRkuSbMSmG" data-fansub="Amazon" data-resolution="720" data-audio="Eng" data-av1="0" class="dropdown-item">Amazon · 720p</button>
        """.trimIndent()
        val embeds = animepaheEmbeds(html)
        assertEquals(3, embeds.size)
        assertEquals("https://kwik.cx/e/cDjJRjMifWUY", animepahePickEmbed(embeds, dub = false)?.url)
        assertEquals("https://kwik.cx/e/WxGRkuSbMSmG", animepahePickEmbed(embeds, dub = true)?.url)
        assertNull(animepahePickEmbed(animepaheEmbeds("<html></html>"), dub = false))
    }

    @Test
    fun kwikSourceComesFromAPackedScript() {
        val packed = "eval(function(p,a,c,k,e,d){e=function(c){return(c<a?'':e(parseInt(c/a)))+" +
            "((c=c%a)>35?String.fromCharCode(c+29):c.toString(36))};if(!''.replace(/^/,String)){" +
            "while(c--){d[e(c)]=k[c]||e(c)}k=[function(e){return d[e]}];e=function(){return'\\\\w+'};" +
            "c=1};while(c--){if(k[c]){p=p.replace(new RegExp('\\\\b'+e(c)+'\\\\b','g'),k[c])}}return p}" +
            "('const source=\\'0\\';',62,1," +
            "'https://vault-03.uwucdn.top/stream/03/06/abce0fdb/uwu.m3u8'.split('|'),0,{}))"
        assertEquals(
            "https://vault-03.uwucdn.top/stream/03/06/abce0fdb/uwu.m3u8",
            kwikSource("<html><script>$packed</script></html>"),
        )
    }

    @Test
    fun kwikUnpackSubstitutesEveryWord() {
        // index 1 is the URL, index 0 the filler; the packer replaces high to low.
        val unpacked = kwikUnpack(
            "const source='1';const other='0';",
            radix = 62,
            count = 2,
            words = listOf("filler", "https://vault.example/uwu.m3u8"),
        )
        assertEquals("const source='https://vault.example/uwu.m3u8';const other='filler';", unpacked)
        assertNull(kwikUnpack("x", radix = 0, count = 1, words = listOf("a")))
    }

    @Test
    fun kwikSourceReadsAPlainPage() {
        assertEquals(
            "https://vault.example/uwu.m3u8",
            kwikSource("<script>const source='https://vault.example/uwu.m3u8';</script>"),
        )
        assertNull(kwikSource("<html><body>kwik</body></html>"))
    }

    @Test
    fun kwikOriginComesFromTheEmbed() {
        assertEquals("https://kwik.cx", kwikOrigin("https://kwik.cx/e/cDjJRjMifWUY"))
        assertNull(kwikOrigin("not a url"))
    }

    @Test
    fun playableUsesTheListedResolution() {
        val embed = AnimePaheEmbed("https://kwik.cx/e/abc", 1080, "jpn", "Amazon")
        val headers = mapOf("Referer" to "https://kwik.cx/")
        val source = animepahePlayable(
            "https://vault.example/uwu.m3u8",
            headers,
            "#EXTM3U\n#EXT-X-VERSION:3\n",
            embed,
            dub = false,
        )
        assertEquals("1080p", source?.quality)
        assertEquals("SUB", source?.audio)
        assertEquals(false, source?.hls)
        assertEquals("ja", source?.audioLanguage)
        assertNull(
            animepahePlayable("https://vault.example/uwu.m3u8", headers, "not a playlist", embed, false),
        )
    }

    @Test
    fun aChallengePageIsBlocked() {
        assertTrue(animepaheChallenged(403, ""))
        assertTrue(animepaheChallenged(200, "<title>Just a moment...</title> challenge-platform"))
        assertTrue(animepaheChallenged(200, "<title>Attention Required! | Cloudflare</title>"))
        assertTrue(animepaheChallenged(200, "Sorry, you have been blocked"))
        assertFalse(animepaheChallenged(200, """{"total":1,"data":[]}"""))
    }
}
