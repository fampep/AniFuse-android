// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeRelation
import site.anikitty.app.data.anilist.AnimeSummary

class TenraiMergeTest {
    private val fixture = """
        {"mal_id":1,"title":"Cowboy Bebop","title_english":"Cowboy Bebop","title_japanese":"カウボーイビバップ",
         "title_synonyms":["CB"],"score":8.75,"rank":51,"episodes":26,"members":2000000,
         "titles":[{"type":"Default","title":"Cowboy Bebop"},{"type":"Synonym","title":"Bebop"},
                   {"type":"Japanese","title":"カウボーイビバップ"},{"type":"English","title":"Cowboy Bebop"}],
         "images":{"jpg":{"image_url":"i.jpg","large_image_url":"l.jpg"}},
         "genres":[{"name":"Action"},{"name":"Sci-Fi"}],"explicit_genres":[],
         "themes":[{"name":"Adult Cast"},{"name":"Space"}],"demographics":[{"name":"Seinen"}],
         "studios":[{"name":"Sunrise"}],
         "relations":[{"relation":"Adaptation","entry":[{"mal_id":173,"type":"manga","name":"Cowboy Bebop"}]},
                      {"relation":"Sequel","entry":[{"mal_id":5,"type":"anime","name":"Cowboy Bebop: Tengoku no Tobira"},
                                                    {"mal_id":5,"type":"anime","name":"dup"}]}],
         "broadcast":{"string":"Saturdays at 01:00 (JST)"},"source":"Original","background":null}
    """.trimIndent()

    private fun meta() = parseTenraiAnime(JSONObject(fixture), 1)

    private fun anime(
        cover: String? = "c.jpg",
        score: Int? = 86,
        genres: List<String> = listOf("Action"),
        relations: List<AnimeRelation> = emptyList(),
    ) = AnimeSummary(
        id = 1, title = "Cowboy Bebop", coverImageUrl = cover, episodes = null, format = "TV",
        averageScore = score, nativeTitle = "カウボーイビバップ", genres = genres, malId = 1, relations = relations,
    )

    @Test
    fun parsesTheJikanShape() {
        val m = meta()
        assertEquals(8.75, m.score!!, 0.0)
        assertEquals(51, m.rank)
        assertEquals("l.jpg", m.coverUrl)
        assertEquals(listOf("Action", "Sci-Fi"), m.genres)
        assertEquals(listOf("Adult Cast", "Space"), m.themes)
        assertEquals(listOf("Seinen"), m.demographics)
        assertEquals(listOf("CB", "Bebop"), m.titleSynonyms)
        assertEquals("Saturdays at 01:00 (JST)", m.broadcast)
        assertNull(m.background)
        // Manga adaptations and duplicate ids are dropped.
        assertEquals(listOf(5), m.relations.map { it.malId })
    }

    @Test
    fun aniListStaysPrimary() {
        val merged = anime().withTenrai(meta())
        assertEquals("c.jpg", merged.coverImageUrl)
        assertEquals(86, merged.averageScore)
        assertEquals(listOf("Action"), merged.genres)
        assertEquals(26, merged.episodes) // gap filled
        assertTrue(merged.tenraiMerged)
        assertEquals(8.75, merged.malScore!!, 0.0)
    }

    @Test
    fun gapsAreFilledFromMal() {
        val merged = anime(cover = null, score = null, genres = emptyList()).withTenrai(meta())
        assertEquals("l.jpg", merged.coverImageUrl)
        assertEquals(88, merged.averageScore)
        assertEquals(listOf("Action", "Sci-Fi"), merged.genres)
        assertEquals(listOf("Sunrise"), merged.studios)
    }

    @Test
    fun altTitlesSkipKnownOnesAndNeverTouchStreamMatching() {
        val a = anime()
        val merged = a.withTenrai(meta())
        assertEquals(listOf("CB", "Bebop"), merged.altTitles)
        assertEquals(a.searchTitles(), merged.searchTitles())
        assertEquals(a.synonyms, merged.synonyms)
    }

    @Test
    fun themesExcludeGenresAndIncludeDemographics() {
        val merged = anime().withTenrai(meta())
        assertEquals(listOf("Adult Cast", "Space", "Seinen"), merged.malThemes)
    }

    @Test
    fun malRelationsOnlyWhenAniListHasNone() {
        assertEquals(1, anime().withTenrai(meta()).malRelations.size)
        val rel = AnimeRelation(2, "Movie", null, "SEQUEL")
        assertTrue(anime(relations = listOf(rel)).withTenrai(meta()).malRelations.isEmpty())
    }

    @Test
    fun gapDetection() {
        assertFalse(anime().hasGaps())
        assertTrue(anime(cover = null).hasGaps())
        // A missing score alone is not worth a Tenrai request (see hasGaps).
        assertFalse(anime(score = null).hasGaps())
        assertTrue(anime(genres = emptyList()).hasGaps())
    }

    @Test
    fun cardMergeOnlyFillsGapsAndSkipsDetailExtras() {
        val merged = anime(cover = null, score = null, genres = emptyList()).withTenrai(meta(), card = true)
        assertEquals("l.jpg", merged.coverImageUrl)
        assertEquals(88, merged.averageScore)
        assertEquals(listOf("Action", "Sci-Fi"), merged.genres)
        assertTrue(merged.altTitles.isEmpty())
        assertTrue(merged.malRelations.isEmpty())
        // Not flagged as fully merged, so opening the title still does the full merge.
        assertFalse(merged.tenraiMerged)
    }

    @Test
    fun searchIdsKeepMalOrderAndDropDuplicates() {
        val body = """{"data":[{"mal_id":20},{"mal_id":1},{"mal_id":20},{"title":"x"}]}"""
        assertEquals(listOf(20, 1), TenraiSearchStore.parseSearchIds(body))
        assertTrue(TenraiSearchStore.parseSearchIds("not json").isEmpty())
    }
}
