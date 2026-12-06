// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZanixPlaybackTest {
    private val search = """
        <div class="film-poster item-qtip" data-id="black-clover-season-2-19706">
          <a class="film-poster-ahref" href="/black-clover-season-2-19706"
             title="Black Clover Season 2"><i class="fas fa-play"></i><span class="sr-only">Watch Black Clover Season 2</span></a>
        </div>
        <div class="film-poster item-qtip" data-id="black-clover-19700">
          <a class="film-poster-ahref" href="/black-clover-19700"
             title="Black Clover"><i class="fas fa-play"></i></a>
        </div>
        <div class="film-poster item-qtip" data-id="black-clover-season-2-19706">
          <a class="film-poster-ahref" href="/black-clover-season-2-19706"
             title="Black Clover Season 2 (duplicate)"></a>
        </div>
        <a class="film-poster-ahref" href="/home" title="Home"></a>
    """.trimIndent()

    @Test
    fun seriesLinksComeFromTheSearchPage() {
        val shows = zanixShows(search)
        assertEquals(2, shows.size)
        assertEquals("black-clover-season-2-19706", shows[0].slug)
        assertEquals("Black Clover Season 2", shows[0].title)
        assertEquals("black-clover-19700", shows[1].slug)
        assertTrue(zanixShows("<html></html>").isEmpty())
        // /home is not a series link and is dropped.
        assertTrue(zanixShows("""<a class="film-poster-ahref" href="/home" title="Home"></a>""").isEmpty())
    }

    @Test
    fun theClosestSearchHitWins() {
        val shows = zanixShows(search)
        assertEquals("black-clover-season-2-19706", zanixPickShow(shows, "Black Clover Season 2")?.slug)
        assertEquals("black-clover-season-2-19706", zanixPickShow(shows, "black clover season 2")?.slug)
        assertEquals("black-clover-19700", zanixPickShow(shows, "Black Clover")?.slug)
        assertNull(zanixPickShow(shows, "Naruto"))
    }

    @Test
    fun titlesComeFromTheAniListHintAndSkipMal() {
        assertEquals(
            listOf("Black Clover", "Black Clover Season 2"),
            zanixTitles("Black Clover || Black Clover Season 2 || mal:34572"),
        )
        assertTrue(zanixTitles(null).isEmpty())
        assertTrue(zanixTitles("mal:1").isEmpty())
    }

    @Test
    fun theSearchUrlIsEncoded() {
        assertEquals(
            "https://zanix.tr/search?keyword=Black+Clover+Season+2",
            ZanixServer.zanixSearchUrl("Black Clover Season 2"),
        )
    }

    @Test
    fun playbackCarriesTheirOwnReferer() {
        val headers = ZanixServer.playbackHeaders()
        assertEquals("https://zanix.tr", headers["Origin"])
        assertEquals("https://zanix.tr/", headers["Referer"])
        assertEquals(ZanixServer.USER_AGENT, headers["User-Agent"])
    }
}
