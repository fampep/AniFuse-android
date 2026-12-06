// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.fanart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.tmdb.TitleArt

class FanartMapTest {
    @Test
    fun prefersEnglishLogoWithMoreLikes() {
        val set = parseFanart(
            """
            {
              "clearlogo": [
                {"url":"https://assets.fanart.tv/jp.png","lang":"ja","likes":"20"},
                {"url":"https://assets.fanart.tv/en.png","lang":"en","likes":"4"}
              ],
              "hdtvlogo": [
                {"url":"https://assets.fanart.tv/en-hi.png","lang":"en","likes":"9"}
              ]
            }
            """.trimIndent(),
            movie = false,
        )
        assertEquals("https://assets.fanart.tv/en-hi.png", set.logoUrl)
        assertEquals(
            listOf(
                "https://assets.fanart.tv/en-hi.png",
                "https://assets.fanart.tv/en.png",
                "https://assets.fanart.tv/jp.png",
            ),
            set.logos,
        )
    }

    @Test
    fun backgroundsBannersPostersAndThumbsAreRanked() {
        val set = parseFanart(
            """
            {
              "show4kbackground": [{"url":"https://assets.fanart.tv/4k.jpg","lang":"","likes":"2"}],
              "showbackground": [{"url":"https://assets.fanart.tv/bg.jpg","lang":"en","likes":"8"}],
              "tvbanner": [{"url":"https://assets.fanart.tv/banner.jpg","lang":"en","likes":"3"}],
              "tvposter": [{"url":"https://assets.fanart.tv/poster.jpg","lang":"en","likes":"1"}],
              "tvthumb": [{"url":"https://assets.fanart.tv/thumb.jpg","lang":"en","likes":"5"}]
            }
            """.trimIndent(),
            movie = false,
        )
        assertEquals("https://assets.fanart.tv/bg.jpg", set.backgrounds.first())
        assertEquals("https://assets.fanart.tv/4k.jpg", set.backgrounds[1])
        assertEquals("https://assets.fanart.tv/banner.jpg", set.bannerUrl)
        assertEquals("https://assets.fanart.tv/poster.jpg", set.posterUrl)
        assertEquals("https://assets.fanart.tv/thumb.jpg", set.thumbUrl)
    }

    @Test
    fun seasonArtPicksTheBestPerSeason() {
        val set = parseFanart(
            """
            {
              "seasonposter": [
                {"url":"https://assets.fanart.tv/s1-ja.jpg","lang":"ja","likes":"9","season":"1"},
                {"url":"https://assets.fanart.tv/s1-en.jpg","lang":"en","likes":"2","season":"1"}
              ],
              "seasonthumb": [
                {"url":"https://assets.fanart.tv/s2.jpg","lang":"en","likes":"1","season":"2"}
              ]
            }
            """.trimIndent(),
            movie = false,
        )
        assertEquals("https://assets.fanart.tv/s1-en.jpg", set.seasonPosters[1])
        assertEquals("https://assets.fanart.tv/s2.jpg", set.seasonThumbs[2])
    }

    @Test
    fun mergeKeepsTmdbFirstAndFillsGaps() {
        val art = TitleArt(
            logoUrl = "https://image.tmdb.org/logo.png",
            backdrops = listOf("https://image.tmdb.org/back.jpg"),
            posters = emptyList(),
        )
        val merged = art.withFanart(
            FanartSet(
                logoUrl = "https://assets.fanart.tv/logo.png",
                logos = listOf("https://assets.fanart.tv/logo.png"),
                backgrounds = listOf("https://assets.fanart.tv/bg.jpg"),
                posters = listOf("https://assets.fanart.tv/poster.jpg"),
                banners = listOf("https://assets.fanart.tv/banner.jpg"),
                thumbs = listOf("https://assets.fanart.tv/thumb.jpg"),
            ),
        )
        assertEquals("https://image.tmdb.org/logo.png", merged.logoUrl)
        assertEquals(
            listOf("https://image.tmdb.org/back.jpg", "https://assets.fanart.tv/bg.jpg"),
            merged.backdrops,
        )
        assertEquals("https://assets.fanart.tv/poster.jpg", merged.posters.single())
        assertEquals("https://assets.fanart.tv/banner.jpg", merged.banners.single())
        assertEquals("https://assets.fanart.tv/thumb.jpg", merged.thumbUrl)
        assertTrue(merged.logoGallery.contains("https://assets.fanart.tv/logo.png"))
    }

    @Test
    fun characterArtMatchesAReliableFilename() {
        val arts = listOf(
            FanartImage("https://assets.fanart.tv/fanart/tv/1/characterart/other-aaaa.png", "en", 1),
            FanartImage("https://assets.fanart.tv/fanart/tv/1/characterart/spike-spiegel-bb12.png", "en", 4),
        )
        assertEquals(
            "https://assets.fanart.tv/fanart/tv/1/characterart/spike-spiegel-bb12.png",
            matchCharacterArt(arts, "Spike Spiegel"),
        )
        assertNull(matchCharacterArt(arts, "Ed"))
        assertNull(matchCharacterArt(arts, "Someone Else"))
    }
}
