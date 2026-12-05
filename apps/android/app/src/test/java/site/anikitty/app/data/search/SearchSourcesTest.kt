// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeSummary

class SearchSourcesTest {
    private fun anime(id: Int, mal: Int) =
        AnimeSummary(id = id, title = "T$id", coverImageUrl = null, episodes = null, format = "TV", averageScore = null, malId = mal)

    @Test
    fun aSlowSourceFailsOnItsOwnClockAndTheFastOneIsNotHeldBack() = runBlocking {
        val started = System.currentTimeMillis()
        val slow = async { guardedSource(150) { delay(5_000); 1 } }
        val fast = async { guardedSource(150) { 2 } }
        assertEquals(2, fast.await().getOrNull())
        assertTrue(System.currentTimeMillis() - started < 120)
        val failure = slow.await().exceptionOrNull()
        assertTrue(failure is SlowSourceException)
        assertTrue(System.currentTimeMillis() - started < 1_500)
    }

    @Test
    fun anErrorBecomesAFailureButCancellationStillPropagates() = runBlocking {
        val failed = guardedSource(1_000) { throw java.io.IOException("down") }
        assertTrue(failed.exceptionOrNull() is java.io.IOException)
        var propagated = false
        try {
            guardedSource(1_000) { throw CancellationException("stop") }
        } catch (_: CancellationException) {
            propagated = true
        }
        assertTrue(propagated)
    }

    @Test
    fun aFullAniListPageOnlyResolvesTheTopMalMatches() {
        val ani = (1..24).map { anime(it, mal = it * 10) }
        assertEquals(listOf(999), idsToResolve(ani, listOf(10, 999, 20, 888)))
        assertEquals(emptyList<Int>(), idsToResolve(ani, listOf(10, 20, 30, 888)))
    }

    @Test
    fun aThinOrMissingAniListAnswerResolvesMore() {
        val ani = listOf(anime(1, 10), anime(2, 20))
        assertEquals(listOf(30, 40, 50), idsToResolve(ani, listOf(10, 30, 20, 40, 50)))
        assertEquals((1..8).toList(), idsToResolve(null, (1..12).toList()))
    }
}
