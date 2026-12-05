// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tmdb

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbPeopleTest {
    private val body = JSONObject(
        """
        {"id":501,"name":"Mika Arden","biography":"An actor.","birthday":"1980-02-03","deathday":null,
         "place_of_birth":"Oslo, Norway","known_for_department":"Acting","profile_path":"/p.jpg",
         "homepage":null,"also_known_as":["ミカ・アーデン","Mika Arden"],
         "external_ids":{"imdb_id":"nm0001","instagram_id":"mika.a","twitter_id":"","wikidata_id":"Q1","facebook_id":"x y"},
         "images":{"profiles":[{"file_path":"/a.jpg"},{"file_path":"/a.jpg"},{"file_path":"/b.jpg"}]},
         "combined_credits":{
           "cast":[
             {"id":1,"media_type":"tv","name":"Show","character":"Lead","first_air_date":"2019-01-01","episode_count":10,"popularity":5.0,"genre_ids":[18],"origin_country":["US"]},
             {"id":1,"media_type":"tv","name":"Show","character":"Lead (voice)","first_air_date":"2019-01-01","episode_count":2,"popularity":5.0},
             {"id":2,"media_type":"movie","title":"Film","character":"Hero","release_date":"2021-05-01","popularity":9.0,"genre_ids":[16],"original_language":"ja"},
             {"id":3,"media_type":"person","name":"skip"}
           ],
           "crew":[{"id":4,"media_type":"movie","title":"Doc","job":"Producer","department":"Production","release_date":"","popularity":1.0}]}}
        """.trimIndent(),
    )

    @Test
    fun parsesFactsPhotosLinksAndCredits() {
        val p = parseTmdbPerson(body) { id, movie -> if (id == 2 && movie) 9001 else null }!!
        assertEquals("Mika Arden", p.name)
        assertEquals(listOf("ミカ・アーデン"), p.alsoKnownAs)
        assertNull(p.deathday)
        assertEquals("https://image.tmdb.org/t/p/w342/p.jpg", p.photoUrl)
        assertEquals(2, p.photos.size)
        assertEquals(listOf("Instagram", "IMDb", "Wikidata", "TMDB"), p.links.map { it.label })
        assertTrue(p.links.all { it.url.startsWith("https://") })
        assertEquals(3, p.credits.size)
        val film = p.credits.first()
        assertEquals("Film", film.title)
        assertTrue(film.anime)
        assertEquals(9001, film.anilistId)
        val show = p.credits.first { it.tmdbId == 1 }
        assertEquals("Lead / Lead (voice)", show.role)
        assertEquals(12, show.episodeCount)
        assertFalse(show.anime)
        val doc = p.credits.last()
        assertEquals("Production", doc.department)
        assertNull(doc.year)
        assertEquals(listOf("Acting", "Production"), tmdbDepartments(p.credits))
        assertEquals(listOf(2, 1, 4), tmdbKnownFor(p.credits).map { it.tmdbId })
    }

    @Test
    fun rejectsEmptyAndParsesSearch() {
        assertNull(parseTmdbPerson(JSONObject("{}")) { _, _ -> null })
        val rows = parseTmdbPersonSearch("""{"results":[{"id":1,"name":"A","known_for_department":"Acting"},{"id":0,"name":"B"},{"id":2,"name":""},{"id":3,"name":"C"}]}""")
        assertEquals(listOf(1, 3), rows.map { it.first })
        assertTrue(parseTmdbPersonSearch(null).isEmpty())
    }

    @Test
    fun slimBodyParsesTheSame() {
        val map = { id: Int, movie: Boolean -> if (id == 2 && movie) 9001 else null }
        val full = parseTmdbPerson(body, map)
        val slim = parseTmdbPerson(JSONObject(slimTmdbPersonBody(body).toString()), map)
        assertEquals(full, slim)
    }
}
