// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class TenraiMetaParsersTest {
    @Test
    fun fullSplitsSourceWorksFromAnimeRelations() {
        val data = JSONObject(
            """
            {"mal_id":9,"title":"Shiro Nami no Tomoshibi","title_english":"Lanterns of the Pale Tide",
             "titles":[{"type":"Default","title":"Shiro Nami no Tomoshibi"},{"type":"Japanese","title":"白波の灯火"}],
             "broadcast":{"day":"Fridays","time":"23:00","timezone":"Asia/Tokyo","string":"Fridays at 23:00 (JST)"},
             "relations":[
               {"relation":"Sequel","entry":[{"mal_id":10,"type":"anime","name":"Season 2","media_type":"TV"}]},
               {"relation":"Adaptation","entry":[{"mal_id":77,"type":"manga","name":"Lantern Tide","media_type":"Manga",
                 "url":"https://myanimelist.net/manga/77/Lantern_Tide"}]}
             ],
             "streaming":[{"name":"Crunchyroll","url":"https://click.example/a"},{"name":"Netflix","url":"https://x"}]}
            """.trimIndent(),
        )
        val anime = parseTenraiAnime(data, 9)
        assertEquals("Shiro Nami no Tomoshibi", anime.titleRomaji)
        assertEquals(listOf(10), anime.relations.map { it.malId })
        assertEquals("TV", anime.relations.single().mediaType)
        val work = anime.sourceWorks.single()
        assertEquals("manga", work.kind)
        assertEquals("Adaptation", work.relation)
        assertEquals("https://myanimelist.net/manga/77/Lantern_Tide", work.url)
        assertEquals(listOf("Crunchyroll", "Netflix"), anime.officialServices)
        assertEquals(DayOfWeek.FRIDAY, anime.broadcastSlot?.day)
        assertEquals("Fridays at 23:00 (JST)", anime.broadcast)
    }

    @Test
    fun charactersKeepEveryDubLanguage() {
        val rows = JSONArray(
            """
            [{"character":{"mal_id":1,"name":"Okada, Mira","images":{"jpg":{"image_url":"https://cdn.myanimelist.net/images/characters/1.jpg"}}},
              "role":"Main","favorites":120,
              "voice_actors":[
                {"language":"Japanese","person":{"mal_id":5,"name":"Minato, Sora","images":{"jpg":{"image_url":"https://cdn.myanimelist.net/images/voiceactors/5.jpg"}}}},
                {"language":"English","person":{"mal_id":6,"name":"Whitlow, Dana","images":{"jpg":{"image_url":"https://cdn.myanimelist.net/images/voiceactors/6.jpg"}}}},
                {"language":"English","person":{"mal_id":7,"name":"Second, English","images":{}}}
              ]},
             {"character":{"mal_id":2,"name":"Haro"},"role":"Supporting",
              "voice_actors":[{"language":"French","person":{"mal_id":8,"name":"Aster, Nell"}}]}]
            """.trimIndent(),
        )
        val cast = parseTenraiCharacters(rows)
        assertEquals(2, cast.size)
        val mira = cast[0]
        assertEquals("Minato, Sora", mira.japaneseVoiceActor?.name)
        assertEquals("Whitlow, Dana", mira.voiceIn("english")?.name)
        assertEquals(2, mira.voices.size)
        assertEquals(120, mira.favorites)
        assertEquals("https://cdn.myanimelist.net/images/characters/1.jpg", mira.imageUrl)
        assertNull(cast[1].japaneseVoiceActor)
        assertEquals(listOf("Japanese", "English", "French"), tenraiDubLanguages(cast))
    }

    @Test
    fun videosReadPromosThenMusicVideos() {
        val data = JSONObject(
            """
            {"promo":[{"title":"PV 1","trailer":{"youtube_id":"abcdefgh","url":null}},
                      {"title":"Broken","trailer":{"youtube_id":null,"url":null}}],
             "music_videos":[{"title":"","video":{"youtube_id":"mvmvmvmv"},"meta":{"title":"Tidebreaker","author":"Marlow Vey"}}],
             "episodes":[{"title":"Episode 1","images":{"jpg":{"image_url":"https://img1.ak.crunchyroll.com/x.jpg"}}}]}
            """.trimIndent(),
        )
        val videos = parseTenraiVideos(data)
        assertEquals(2, videos.size)
        assertEquals("PV", videos[0].kind)
        assertEquals("https://www.youtube.com/watch?v=abcdefgh", videos[0].url)
        assertEquals("MV", videos[1].kind)
        assertEquals("Tidebreaker · Marlow Vey", videos[1].title)
    }

    @Test
    fun keyStaffGroupsCreativeLeadsInOrder() {
        fun entry(id: Int, name: String, positions: String) = TenraiStaffEntry(id, name, null, positions)
        val groups = tenraiKeyStaff(
            listOf(
                entry(1, "Producer A", "Producer"),
                entry(2, "Ando, Kaito", "Music"),
                entry(3, "Ibuki, Hana", "Director, Storyboard"),
                entry(4, "Seki, Taro", "Series Composition, Script"),
            ),
        )
        assertEquals(listOf("Director", "Series composition", "Script", "Music"), groups.map { it.role })
        assertEquals("Ibuki, Hana", groups[0].people.single().name)
    }

    @Test
    fun trendDeltasCompareFirstAndLastDay() {
        val rows = JSONArray(
            """
            [{"date":"2025-12-03","score":8.74,"rank":41,"members":1210000},
             {"date":"2025-11-03","score":8.71,"rank":47,"members":1172000},
             {"date":"2025-11-20","score":null,"rank":44,"members":1190000}]
            """.trimIndent(),
        )
        val trend = parseTenraiTrend(rows)
        assertEquals("2025-11-03", trend.points.first().date)
        assertEquals(0.03, trend.scoreDelta!!, 0.0001)
        assertEquals(6, trend.rankDelta)
        assertEquals(38000, trend.membersDelta)
        assertTrue(trend.usable)
        assertFalse(parseTenraiTrend(JSONArray()).usable)
    }

    @Test
    fun stacksAndNewsKeepMalLinksOnly() {
        val stacks = parseTenraiStacks(
            JSONArray(
                """
                [{"title":"Cosy seaside shows","url":"https://myanimelist.net/stacks/1","author_username":"tide","entry_count":42,"is_spoiler":false},
                 {"title":"Spoilers","url":"https://myanimelist.net/stacks/2","is_spoiler":true},
                 {"title":"Elsewhere","url":"https://example.com/3"}]
                """.trimIndent(),
            ),
        )
        assertEquals(1, stacks.size)
        assertEquals(42, stacks[0].entries)
        val news = parseTenraiNews(
            JSONArray(
                """
                [{"title":"Old","url":"https://myanimelist.net/news/1","date":"2025-01-01T00:00:00+00:00"},
                 {"title":"New","url":"https://myanimelist.net/news/2","date":"2025-11-01T00:00:00+00:00","comments":3}]
                """.trimIndent(),
            ),
        )
        assertEquals(listOf("New", "Old"), news.map { it.title })
        assertEquals("2025-11-01", news[0].date)
    }

    @Test
    fun scheduleLandsOnTheViewersDay() {
        val rows = JSONArray(
            """
            [{"mal_id":1,"title":"Late","broadcast":{"day":"Saturdays","time":"01:30","timezone":"Asia/Tokyo"}},
             {"mal_id":2,"title":"Prime","title_english":"Prime Time","broadcast":{"day":"Fridays","time":"23:00","timezone":"Asia/Tokyo"},
              "studios":[{"name":"Studio Kitefall"}]},
             {"mal_id":3,"title":"Unknown","broadcast":{"day":null,"time":null,"timezone":null}}]
            """.trimIndent(),
        )
        val items = parseTenraiSchedule(rows)
        assertEquals(3, items.size)
        assertNull(items[2].slot)
        val now = ZonedDateTime.of(2025, 12, 3, 12, 0, 0, 0, ZoneId.of("Europe/Copenhagen"))
        val friday = tenraiLocalDay(items, DayOfWeek.FRIDAY, now)
        assertEquals(listOf("Prime Time", "Late"), friday.map { it.item.title })
        assertEquals(15, friday[0].localAt.hour)
        assertEquals(listOf("Studio Kitefall"), friday[0].item.studios)
        assertTrue(tenraiLocalDay(items, DayOfWeek.SATURDAY, now).isEmpty())
    }

    @Test
    fun batchKeepsOnlyAskedIds() {
        val body = """{"data":[{"mal_id":1,"score":8.1,"rank":90},{"mal_id":2,"score":7.0},{"mal_id":99,"score":9.9}]}"""
        val found = parseTenraiBatch(body, setOf(1, 2))
        assertEquals(setOf(1, 2), found.keys)
        assertEquals(90, found[1]?.rank)
        assertTrue(parseTenraiBatch("not json", setOf(1)).isEmpty())
    }

    @Test
    fun catalogQueryMapsAniListFilters() {
        val query = TenraiCatalogQuery(
            minScore = 75,
            studioId = 569,
            rating = "pg13",
            source = "manga",
            dub = "english",
            format = "TV",
            status = "RELEASING",
            season = "FALL",
            year = 2025,
            sort = "SCORE_DESC",
        )
        val q = tenraiCatalogQueryString(query, genreId = 2)
        assertTrue(q.contains("genres=2"))
        assertTrue(q.contains("producers=569"))
        assertTrue(q.contains("rating=pg13"))
        assertTrue(q.contains("source=manga"))
        assertTrue(q.contains("voice_language=english"))
        assertTrue(q.contains("min_score=7.5"))
        assertTrue(q.contains("type=tv"))
        assertTrue(q.contains("status=airing"))
        assertTrue(q.contains("season=fall"))
        assertTrue(q.contains("season_year=2025"))
        assertTrue(q.contains("order_by=score&sort=desc"))
        // Never an adult rating, never an unknown value.
        val bad = tenraiCatalogQueryString(TenraiCatalogQuery(rating = "rx", source = "??"), null)
        assertFalse(bad.contains("rating="))
        assertFalse(bad.contains("source="))
        assertTrue(bad.contains("order_by=members"))
    }

    @Test
    fun genresMapByLowerCaseName() {
        val map = parseTenraiGenres("""{"data":[{"mal_id":1,"name":"Action"},{"mal_id":24,"name":"Sci-Fi"}]}""")
        assertEquals(1, map["action"])
        assertEquals(24, map["sci-fi"])
    }

    @Test
    fun onlyMalHostedImagesSurvive() {
        assertEquals(
            "https://cdn.myanimelist.net/images/anime/1/1.jpg",
            malHostedImage("https://cdn.myanimelist.net/images/anime/1/1.jpg"),
        )
        assertNull(malHostedImage("https://img1.ak.crunchyroll.com/i/spire1-tmb/x.jpg"))
        assertNull(malHostedImage("https://myanimelist.net.evil.example/x.jpg"))
        assertNull(malHostedImage(null))
    }

    @Test
    fun streamingCdnStillsAreRecognised() {
        assertTrue(isStreamingCdnImage("https://img1.ak.crunchyroll.com/i/spire1-tmb/x.jpg"))
        assertFalse(isStreamingCdnImage("https://image.tmdb.org/t/p/w300/x.jpg"))
        assertFalse(isStreamingCdnImage("https://s4.anilist.co/file/anilistcdn/media/anime/cover/x.jpg"))
        assertFalse(isStreamingCdnImage(null))
    }

    @Test
    fun ttlFollowsTheProposal() {
        assertEquals(24 * 3600L, tenraiTtlSeconds("/v1/anime/1/statistics/history", "start_date=2025-11-03&sort=asc"))
        assertEquals(6 * 3600L, tenraiTtlSeconds("/v1/anime/1/statistics", null))
        assertEquals(3600L, tenraiTtlSeconds("/v1/anime/1/episodes", "page=1"))
        assertEquals(7 * 86400L, tenraiTtlSeconds("/v1/anime/1/characters", null))
        assertEquals(7 * 86400L, tenraiTtlSeconds("/v1/anime/1/staff", null))
        assertEquals(3 * 86400L, tenraiTtlSeconds("/v1/anime/1/recommendations", null))
        assertEquals(86400L, tenraiTtlSeconds("/v1/anime/1/reviews", null))
        assertEquals(12 * 3600L, tenraiTtlSeconds("/v1/anime/1/stacks", null))
        assertEquals(12 * 3600L, tenraiTtlSeconds("/v1/anime/1/news", null))
        assertEquals(3 * 3600L, tenraiTtlSeconds("/v1/schedules", "filter=friday"))
        assertEquals(6 * 3600L, tenraiTtlSeconds("/v1/anime", "ids=1,2&limit=25"))
        assertEquals(7 * 86400L, tenraiTtlSeconds("/v1/anime/1/full", null, finished = true))
        assertEquals(7 * 86400L, tenraiTtlSeconds("/v1/genres/anime", null))
    }

    @Test
    fun finishedDetection() {
        assertTrue(tenraiLooksFinished("""{"data":{"status":"Finished Airing","airing":false}}"""))
        assertFalse(tenraiLooksFinished("""{"data":{"status":"Currently Airing","airing":true}}"""))
        assertFalse(tenraiLooksFinished(null))
    }
}
