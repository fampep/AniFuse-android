// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TenraiEntitySearchTest {
    @Test
    fun parsesCharactersAndFlipsMalNames() {
        val body = """{"data":[{"mal_id":7,"name":"Hayashiba, Ren","name_kanji":"蓮","favorites":215,"nicknames":["Kyuu"],
            "images":{"jpg":{"image_url":"https://img/c.jpg"}}},{"mal_id":0,"name":"bad"},{"mal_id":8,"name":"Pike"}]}"""
        val hits = parseTenraiCharacterHits(body)
        assertEquals(listOf(7, 8), hits.map { it.malId })
        assertEquals("Ren Hayashiba", hits[0].name)
        assertEquals("蓮", hits[0].nameKanji)
        assertEquals(215, hits[0].favorites)
        assertEquals(listOf("Kyuu"), hits[0].nicknames)
        assertEquals("https://img/c.jpg", hits[0].imageUrl)
        assertNull(hits[1].favorites)
    }

    @Test
    fun parsesPeopleWithNativeNameAndBirthYear() {
        val body = """{"data":[{"mal_id":185,"name":"Aokawa, Renji","family_name":"青川","given_name":"蓮司",
            "birthday":"1991-02-25T00:00:00+00:00","favorites":100,"images":{"jpg":{"image_url":"https://img/p.jpg"}}}]}"""
        val p = parseTenraiPersonHits(body).single()
        assertEquals("Renji Aokawa", p.name)
        assertEquals("青川蓮司", p.nativeName)
        assertEquals(1991, p.birthYear)
    }

    @Test
    fun parsesStudiosWithDefaultTitle() {
        val body = """{"data":[{"mal_id":569,"titles":[{"type":"Japanese","title":"マッパ"},{"type":"Default","title":"Renbrook"}],
            "favorites":40154,"established":"2011-06-14T00:00:00+00:00","count":125,"images":{"jpg":{"image_url":"https://img/s"}}}]}"""
        val s = parseTenraiStudioHits(body).single()
        assertEquals("Renbrook", s.name)
        assertEquals(2011, s.established)
        assertEquals(125, s.titles)
    }

    @Test
    fun parsesTitleHitsAndSkipsDuplicates() {
        val body = """{"data":[{"mal_id":1,"title":"Shiro Nami","title_english":"Lanterns","score":8.74,"type":"TV","year":2025,
            "episodes":24,"images":{"jpg":{"image_url":"a","large_image_url":"b"}}},{"mal_id":1,"title":"dup"},{"mal_id":2,"title":"X","score":null}]}"""
        val hits = parseTenraiTitleHits(body)
        assertEquals(listOf(1, 2), hits.map { it.malId })
        assertEquals("b", hits[0].imageUrl)
        assertEquals(8.74, hits[0].score!!, 0.001)
        assertNull(hits[1].score)
    }

    @Test
    fun badBodiesGiveEmptyLists() {
        assertTrue(parseTenraiCharacterHits("nope").isEmpty())
        assertTrue(parseTenraiStudioHits("{}").isEmpty())
        assertEquals("Single", malDisplayName("Single"))
    }

    @Test
    fun cancelledWaitNeverTakesASlot() {
        var now = 0L
        var cancelled = false
        val limiter = TenraiRateLimiter(perSecond = 1, perMinute = 110, clock = { now }, sleep = { now += it; cancelled = true })
        limiter.acquire()
        val error = runCatching { limiter.acquire { cancelled } }.exceptionOrNull()
        assertTrue(error is IOException)
        // The cancelled call did not spend the slot: the next caller gets it right away after the second passes.
        now = 1_000L
        cancelled = false
        val before = now
        limiter.acquire()
        assertEquals(before, now)
    }

    @Test
    fun waitsSleepInShortSlices() {
        var now = 0L
        val sleeps = mutableListOf<Long>()
        val limiter = TenraiRateLimiter(perSecond = 1, perMinute = 110, clock = { now }, sleep = { sleeps += it; now += it })
        limiter.acquire()
        limiter.acquire()
        assertTrue(sleeps.isNotEmpty())
        assertTrue(sleeps.all { it <= 100L })
        assertEquals(1_000L, sleeps.sum())
    }
}
