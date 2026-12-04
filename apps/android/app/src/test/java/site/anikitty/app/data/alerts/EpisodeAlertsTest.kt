// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryEntity

class EpisodeAlertsTest {
    @Test
    fun parsesServerPushData() {
        val alert = EpisodeAlert.fromPushData(
            mapOf(
                "type" to "episode",
                "anilist_id" to "154587",
                "episode" to "8",
                "title" to "Frieren",
                "cover_url" to "https://s4.anilist.co/x.jpg",
            ),
        )
        assertEquals(EpisodeAlert(154587, 8, "Frieren", "https://s4.anilist.co/x.jpg"), alert)
        assertEquals("154587:8", alert!!.key)
    }

    @Test
    fun rejectsOtherOrBrokenPushes() {
        assertNull(EpisodeAlert.fromPushData(mapOf("type" to "chat")))
        assertNull(EpisodeAlert.fromPushData(mapOf("type" to "episode", "anilist_id" to "x", "episode" to "1", "title" to "a")))
        assertNull(EpisodeAlert.fromPushData(mapOf("type" to "episode", "anilist_id" to "1", "episode" to "0", "title" to "a")))
        assertNull(EpisodeAlert.fromPushData(mapOf("type" to "episode", "anilist_id" to "1", "episode" to "2", "title" to " ")))
        val plainCover = EpisodeAlert.fromPushData(
            mapOf("type" to "episode", "anilist_id" to "1", "episode" to "2", "title" to "a", "cover_url" to "http://x"),
        )
        assertNull(plainCover!!.coverUrl)
    }

    @Test
    fun soonLabels() {
        assertEquals("45 min", soonLabel(45))
        assertEquals("2h", soonLabel(120))
        assertEquals("1h 30m", soonLabel(90))
    }

    private fun entry(id: Int, episode: Int, status: String?, updated: Long = 0L) = WatchHistoryEntity(
        anilistId = id, title = "t$id", coverImageUrl = null, episode = episode,
        positionMs = 0L, durationMs = 0L, updatedAtEpochMs = updated, listStatus = status,
    )

    private fun slot(id: Int, episode: Int, at: Long) = AiringSlot(
        AnimeSummary(id = id, title = "t$id", coverImageUrl = null, episodes = null, format = null, averageScore = null),
        episode,
        at,
    )

    @Test
    fun followsUnfinishedShowsNewestFirst() {
        val got = followedForAlerts(
            listOf(
                entry(1, 3, "CURRENT", 10), entry(2, 12, "COMPLETED", 20), entry(3, 4, null, 30),
                entry(4, 5, "DROPPED", 40), entry(5, 1, null, 50), entry(6, 2, "PLANNING", 60),
            ),
        )
        assertEquals(listOf(3, 1), got.map { it.anilistId })
    }

    @Test
    fun freshEpisodesArePastProgressAndInWindow() {
        val now = 1_000_000L
        val followed = mapOf(1 to entry(1, 7, "CURRENT"), 2 to entry(2, 8, "CURRENT"))
        val got = freshEpisodes(
            listOf(slot(1, 8, now - 60), slot(2, 8, now - 60), slot(1, 9, now + 60), slot(3, 1, now - 60), slot(1, 8, now - 50_000)),
            followed,
            now,
        )
        assertEquals(listOf(1 to 8), got.map { it.anime.id to it.episode })
    }

    @Test
    fun plansOutAndSoonAlarmsInsideTheHorizon() {
        val now = 1_000_000L
        val followed = mapOf(1 to entry(1, 7, "CURRENT"), 2 to entry(2, 3, "CURRENT"))
        val plan = planAlarms(
            listOf(
                slot(1, 8, now + 3 * 3600), // next episode in 3h: out + soon
                slot(1, 9, now + 30 * 3600), // later one: out only (not the next)
                slot(2, 3, now + 3600), // already watched
                slot(1, 10, now + 72 * 3600), // beyond 48h
                slot(3, 1, now + 3600), // not followed
                slot(1, 8, now + 3 * 3600), // duplicate
            ),
            followed,
            now,
        )
        assertEquals(
            listOf("out:8:${now + 3 * 3600}", "soon:8:${now + 3600}", "out:9:${now + 30 * 3600}"),
            plan.map { "${it.kind}:${it.episode}:${it.fireAtSec}" },
        )
        assertEquals(plan[0].requestCode + 500, plan[1].requestCode)
    }

    @Test
    fun parsesUnifiedPushJsonPayload() {
        val body = """{"type":"episode","anilist_id":"154587","episode":"8","airing_at":"1","title":"Frieren","cover_url":"https://s4.anilist.co/x.jpg"}"""
        val alert = parsePushMessage(body.toByteArray())
        assertEquals(EpisodeAlert(154587, 8, "Frieren", "https://s4.anilist.co/x.jpg"), alert)
        assertEquals(null, parsePushMessage("not json".toByteArray()))
        assertEquals(null, parsePushMessage("""{"type":"other"}""".toByteArray()))
    }
}
