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

class AnnouncementsTest {
    @Test
    fun parsesPostsPollAndUnread() {
        val poll = JSONObject().put("question", "Best part?").put("total", 4).put("my_vote", 12)
            .put(
                "options",
                JSONArray()
                    .put(JSONObject().put("id", 11).put("text", "Levels").put("votes", 1))
                    .put(JSONObject().put("id", 12).put("text", "Leaderboard").put("votes", 3))
                    .put(JSONObject().put("id", 0).put("text", "bad")),
            )
        val json = JSONObject().put("unread", 2).put(
            "announcements",
            JSONArray()
                .put(
                    JSONObject().put("id", 5).put("title", "Update").put("body", "Text").put("pinned", true)
                        .put("author", "fampep").put("author_role", "admin").put("created_at", "2026-12-05T08:00:00Z")
                        .put("likes", 3).put("liked", true).put("unread", true).put("poll", poll),
                )
                .put(JSONObject().put("id", 6).put("title", "Plain").put("author_role", "root"))
                .put(JSONObject().put("id", 0).put("title", "skip")),
        )
        val d = parseAnnouncements(json)
        assertEquals(2, d.unread)
        assertEquals(listOf(5L, 6L), d.items.map { it.id })
        val a = d.items[0]
        assertTrue(a.pinned && a.liked && a.unread)
        assertEquals("admin", a.authorRole)
        val p = a.poll!!
        assertEquals(2, p.options.size)
        assertEquals(12L, p.myVote)
        assertEquals(0.75f, p.share(p.options[1]), 0.001f)
        assertNull(d.items[1].authorRole)
        assertNull(d.items[1].poll)
        assertEquals("AniFuse", d.items[1].author)
    }

    @Test
    fun foreignVoteIgnoredAndEmptyPollDropped() {
        val p = parseAnnPoll(JSONObject().put("question", "Q").put("my_vote", 99).put("options", JSONArray().put(JSONObject().put("id", 1).put("text", "a"))))
        assertNull(p!!.myVote)
        assertEquals(0f, p.share(p.options[0]), 0f)
        assertNull(parseAnnPoll(JSONObject().put("question", " ")))
        assertNull(parseAnnPoll(null))
    }

    @Test
    fun postBodyKeepsPollOnlyWhenComplete() {
        val withPoll = announcementBody(" T ", " B ", true, "Q?", listOf("a", " ", "b"))
        assertEquals("T", withPoll.getString("title"))
        assertEquals(2, withPoll.getJSONObject("poll").getJSONArray("options").length())
        assertFalse(announcementBody("T", "B", false, "Q?", listOf("a", "")).has("poll"))
        assertFalse(announcementBody("T", "B", false, "", listOf("a", "b")).has("poll"))
    }

    @Test
    fun xpHistoryAndLabels() {
        val rows = parseXpHistory(
            JSONObject().put(
                "events",
                JSONArray()
                    .put(JSONObject().put("kind", "episode").put("xp", 50).put("episode", 3).put("media_id", 21).put("at", "x"))
                    .put(JSONObject().put("kind", "daily").put("xp", 20))
                    .put(JSONObject().put("kind", "admin").put("xp", -40))
                    .put(JSONObject().put("kind", "episode").put("xp", 0)),
            ),
        )
        assertEquals(3, rows.size)
        assertEquals("Episode 3", xpKindLabel(rows[0]))
        assertEquals("Daily bonus", xpKindLabel(rows[1]))
        assertEquals("Staff adjustment", xpKindLabel(rows[2]))
        assertEquals("Badge bonus", xpKindLabel(XpHistoryDto("badge_bonus", 5, null, null, "")))
        assertTrue(parseXpHistory(JSONObject()).isEmpty())
    }

    @Test
    fun shortAgeSteps() {
        val now = java.time.OffsetDateTime.parse("2026-12-05T12:00:00Z").toInstant().toEpochMilli()
        assertEquals("now", shortAge("2026-12-05T11:59:30Z", now))
        assertEquals("5m", shortAge("2026-12-05T11:55:00Z", now))
        assertEquals("3h", shortAge("2026-12-05T09:00:00Z", now))
        assertEquals("2d", shortAge("2026-12-03T12:00:00Z", now))
        assertTrue(shortAge("2026-11-01T12:00:00Z", now).startsWith("Nov"))
        assertEquals("", shortAge("nope", now))
    }

    @Test
    fun xpToPassNeedsThePersonAbove() {
        val users = listOf(
            LeaderRowDto(1, "a", "", 10, 900, null),
            LeaderRowDto(2, "b", "", 9, 700, null),
        )
        assertEquals(201L, xpToPass(LeaderboardDto("week", users, 3, 500)))
        assertNull(xpToPass(LeaderboardDto("week", users, 1, 900)))
        assertNull(xpToPass(LeaderboardDto("week", users, 9, 10)))
        assertNull(xpToPass(LeaderboardDto("week", users, null, null)))
        assertEquals(1L, xpToPass(LeaderboardDto("week", users, 2, 900)))
    }
}
