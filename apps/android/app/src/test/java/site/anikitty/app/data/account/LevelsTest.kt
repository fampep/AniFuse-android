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

class LevelsTest {
    @Test
    fun curveMatchesServer() {
        assertEquals(0L, LevelRules.xpForLevel(1))
        assertEquals(120L, LevelRules.xpForLevel(2))
        assertEquals(270L, LevelRules.xpForLevel(3))
        assertEquals(120L, LevelRules.xpToNext(1))
        assertEquals(150L, LevelRules.xpToNext(2))
        for (lv in 1 until LevelRules.MAX_LEVEL) {
            assertEquals(LevelRules.xpForLevel(lv) + LevelRules.xpToNext(lv), LevelRules.xpForLevel(lv + 1))
        }
        assertEquals(1, LevelRules.levelForXp(0))
        assertEquals(1, LevelRules.levelForXp(119))
        assertEquals(2, LevelRules.levelForXp(120))
        assertEquals(LevelRules.MAX_LEVEL, LevelRules.levelForXp(Long.MAX_VALUE / 4))
    }

    @Test
    fun streakBonusIsCapped() {
        assertEquals(LevelRules.XP_DAILY, LevelRules.streakBonus(1))
        assertEquals(LevelRules.XP_DAILY + LevelRules.XP_STREAK_STEP, LevelRules.streakBonus(2))
        assertEquals(LevelRules.XP_DAILY + LevelRules.XP_STREAK_MAX_BONUS, LevelRules.streakBonus(500))
    }

    @Test
    fun rolesEveryTenLevels() {
        assertEquals("Newcomer", LevelRules.titleFor(1).first.name)
        assertEquals("Newcomer", LevelRules.titleFor(9).first.name)
        assertEquals("Wanderer", LevelRules.titleFor(10).first.name)
        assertEquals("Adept", LevelRules.titleFor(10).second?.name)
        assertEquals("Eternal", LevelRules.titleFor(100).first.name)
        assertNull(LevelRules.titleFor(100).second)
        assertEquals(11, LevelRules.titles.size)
        assertEquals(LevelRules.titles.map { it.color }.toSet().size, LevelRules.titles.size)
    }

    @Test
    fun staffRanks() {
        assertEquals(2, LevelRules.staffRank("admin"))
        assertEquals(1, LevelRules.staffRank("moderator"))
        assertEquals(0, LevelRules.staffRank(null))
        assertEquals(0, LevelRules.staffRank("Admin"))
        assertNull(LevelRules.staffFor("owner"))
    }

    @Test
    fun parseLevelRoundTripsAndDropsUnknownStaff() {
        val json = JSONObject()
            .put("xp", 300).put("level", 3).put("title", "Newcomer")
            .put("level_start_xp", 270).put("next_level_xp", 450)
            .put("streak_days", 4).put("staff_role", "admin")
            .put("badges", JSONArray().put(JSONObject().put("id", "first_episode").put("name", "First steps")))
        val l = parseLevel(json)
        assertEquals(3, l.level)
        assertEquals("admin", l.staffRole)
        assertEquals(30L, l.xpIntoLevel)
        assertEquals(180L, l.xpForThisLevel)
        assertEquals(1, l.badges.size)
        assertEquals(l, parseLevel(levelToJson(l)))
        assertNull(parseLevel(JSONObject().put("xp", 10).put("staff_role", "superuser")).staffRole)
        assertNull(parseLevel(JSONObject()).staffRole)
    }

    @Test
    fun parseXpSyncReadsResults() {
        val o = JSONObject()
            .put("gained_xp", 70).put("previous_level", 1).put("leveled_up", true)
            .put("results", JSONArray().put(JSONObject().put("client_id", "a").put("status", "ok").put("xp", 70)))
            .put("level", JSONObject().put("xp", 130).put("level", 2))
        val s = parseXpSync(o)
        assertTrue(s.leveledUp)
        assertEquals(70, s.gainedXp)
        assertEquals(2, s.level.level)
        assertEquals("a", s.results.single().clientId)
    }

    @Test
    fun publicLevelIgnoresUnknownStaff() {
        val p = parsePublicLevel(JSONObject().put("level", JSONObject().put("level", 12).put("staff_role", "moderator")))
        assertEquals(12, p.level)
        assertEquals("Wanderer", p.title)
        assertEquals("moderator", p.staffRole)
        assertNull(parsePublicLevel(JSONObject().put("level", 3).put("staff_role", "x")).staffRole)
    }

    @Test
    fun watchMeterIgnoresSeeks() {
        val m = WatchMeter()
        m.sample(0, 0)
        m.sample(10_000, 10_000)
        assertEquals(10_000L, m.watchedMs)
        m.sample(1_200_000, 11_000) // seek to the credits
        assertEquals(10_000L, m.watchedMs)
        m.sample(1_220_000, 21_000) // 2× speed is fine
        assertEquals(30_000L, m.watchedMs)
        m.sample(1_000, 22_000) // seek back
        assertEquals(30_000L, m.watchedMs)
    }

    @Test
    fun episodeQualifiesNeedsSixtyPercent() {
        assertTrue(episodeQualifies(15 * 60_000L, 24 * 60_000L))
        assertFalse(episodeQualifies(14 * 60_000L, 24 * 60_000L))
        assertFalse(episodeQualifies(50_000L, 50_000L))
        assertFalse(episodeQualifies(0L, 0L))
        assertFalse(episodeQualifies(5L * 3600_000L, 5L * 3600_000L))
    }

    @Test
    fun pruneClaimsDropsOldFutureAndDuplicates() {
        val now = 10L * 24 * 3600_000L
        val claims = listOf(
            XpClaim("old", "episode", 1, atMs = now - XP_CLAIM_MAX_AGE_MS - 1),
            XpClaim("a", "episode", 1, atMs = now - 1000),
            XpClaim("a", "episode", 1, atMs = now - 500),
            XpClaim("future", "episode", 1, atMs = now + 3600_000L),
            XpClaim("b", "rating", 2, atMs = now),
        )
        assertEquals(listOf("a", "b"), pruneClaims(claims, now).map { it.clientId })
        assertEquals(listOf("b"), pruneClaims(claims, now, cap = 1).map { it.clientId })
    }
}
