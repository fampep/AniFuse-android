// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaderboardTest {
    private fun lvl(
        level: Int = 3,
        episodes: Int = 0,
        completed: Int = 0,
        ratings: Int = 0,
        comments: Int = 0,
        streak: Int = 0,
        best: Int = 0,
        badges: List<String> = emptyList(),
    ) = LevelDto(
        xp = 300, level = level, title = "Newcomer", levelStartXp = 206, nextLevelXp = 318,
        nextTitle = "Wanderer", nextTitleLevel = 10, episodes = episodes, completed = completed,
        ratings = ratings, comments = comments, streakDays = streak, bestStreak = best,
        todayEpisodes = 0, todayXp = 0, badges = badges.map { EarnedBadgeDto(it, it, "", "") },
    )

    @Test
    fun parsesRowsAndMe() {
        val json = JSONObject()
            .put("period", "week")
            .put(
                "users",
                JSONArray()
                    .put(JSONObject().put("rank", 1).put("username", "a").put("avatar_url", "").put("level", 12).put("xp", 900).put("staff_role", "admin"))
                    .put(JSONObject().put("rank", 2).put("username", "").put("level", 3))
                    .put(JSONObject().put("rank", 3).put("username", "c").put("level", 5000).put("xp", 10).put("staff_role", "root")),
            )
            .put("me", JSONObject().put("rank", 7).put("xp", 120))
        val b = parseLeaderboard(json)
        assertEquals("week", b.period)
        assertEquals(listOf("a", "c"), b.users.map { it.username })
        assertEquals("admin", b.users[0].staffRole)
        assertNull(b.users[1].staffRole)
        assertEquals(LevelRules.MAX_LEVEL, b.users[1].level)
        assertEquals(7, b.myRank)
        assertEquals(120L, b.myXp)
        val anon = parseLeaderboard(JSONObject())
        assertEquals("all", anon.period)
        assertTrue(anon.users.isEmpty())
        assertNull(anon.myRank)
    }

    @Test
    fun badgeProgressFromCounters() {
        val l = lvl(level = 30, episodes = 140, completed = 4, ratings = 30, comments = 3, streak = 5, best = 4)
        assertEquals(100L to 100L, badgeProgress("episodes_100", l))
        assertEquals(140L to 500L, badgeProgress("episodes_500", l))
        assertEquals(4L to 10L, badgeProgress("completionist", l))
        assertEquals(5L to 7L, badgeProgress("streak_7", l))
        assertEquals(25L to 25L, badgeProgress("critic", l))
        assertEquals(30L to 50L, badgeProgress("level_50", l))
        assertNull(badgeProgress("marathon", l))
        assertNull(badgeProgress("level_x", l))
        assertNull(badgeProgress("unknown", l))
    }

    @Test
    fun nextBadgesSkipsHeldAndDone() {
        val l = lvl(level = 8, episodes = 90, completed = 0, streak = 6, badges = listOf("first_episode"))
        val next = nextBadges(l)
        assertEquals(3, next.size)
        // 90/100 episodes, 6/7 streak, 8/10 level: closest first.
        assertEquals(listOf("episodes_100", "streak_7", "level_10"), next.map { it.first.id })
        assertFalse(next.any { it.first.id == "first_episode" })
        assertTrue(next.all { it.second < it.third })
    }

    @Test
    fun shareTexts() {
        assertEquals("@kit on AniFuse · Level 12 Wanderer · Admin", profileShareText("kit", 12, "admin"))
        assertEquals("@kit on AniFuse · Level 1 Newcomer", profileShareText("kit", 0, null))
        val t = levelShareText(lvl(level = 3, episodes = 12, best = 4, badges = listOf("first_episode")))
        assertTrue(t.startsWith("I'm level 3 Newcomer on AniFuse · 12 episodes · best streak 4 days · 1/"))
    }
}
