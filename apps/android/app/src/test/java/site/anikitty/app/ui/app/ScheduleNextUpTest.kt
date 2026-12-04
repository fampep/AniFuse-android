package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary

class ScheduleNextUpTest {
    private fun slot(id: Int, at: Long) = AiringSlot(
        anime = AnimeSummary(id = id, title = "T$id", coverImageUrl = null, episodes = null, format = null, averageScore = null),
        episode = 3,
        airingAtEpochSec = at,
    )

    @Test
    fun prefersFollowedWithinWindow() {
        val slots = listOf(slot(1, 100), slot(2, 200), slot(3, 50))
        assertEquals(2, nextUpSlot(slots, nowSec = 60, followed = setOf(2))?.anime?.id)
        assertEquals(1, nextUpSlot(slots, nowSec = 60, followed = emptySet())?.anime?.id)
        assertNull(nextUpSlot(slots, nowSec = 500, followed = setOf(2)))
    }

    @Test
    fun countdownReads() {
        assertEquals("any second", nextUpCountdown(10))
        assertEquals("in 4m", nextUpCountdown(240))
        assertEquals("in 2h 05m", nextUpCountdown(2 * 3600 + 300))
        assertEquals("in 1d 2h", nextUpCountdown(26 * 3600))
    }
}
