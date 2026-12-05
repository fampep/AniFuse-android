// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.account.LevelDto
import site.anikitty.app.data.account.XpHistoryDto
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.download.EpisodeDownloadEntity
import site.anikitty.app.data.local.WatchHistoryEntity
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class Round6PagesTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0): Long =
        LocalDateTime.of(y, mo, d, h, mi).toEpochSecond(ZoneOffset.UTC)

    // Title page episode list

    @Test
    fun upcomingRowsStepWeeklyUpToTotal() {
        val first = at(2026, 12, 7, 18)
        val rows = upcomingEpisodeRows(nextEpisode = 9, nextAiringAtSec = first, total = 10, releasedThrough = 8)
        assertEquals(listOf(9, 10), rows.map { it.episode })
        assertEquals(first + 7L * 86_400L, rows[1].airingAtSec)
    }

    @Test
    fun upcomingRowsWithoutTotalShowOnlyTheNext() {
        val rows = upcomingEpisodeRows(9, 1_000L, total = null, releasedThrough = 8)
        assertEquals(listOf(9), rows.map { it.episode })
    }

    @Test
    fun upcomingRowsEmptyWhenNothingAhead() {
        assertTrue(upcomingEpisodeRows(null, null, 12, 12).isEmpty())
        assertTrue(upcomingEpisodeRows(9, 1_000L, 12, releasedThrough = 9).isEmpty())
        assertTrue(upcomingEpisodeRows(13, 1_000L, 12, releasedThrough = 12).isEmpty())
        assertEquals(3, upcomingEpisodeRows(5, 1_000L, 24, 4).size)
    }

    @Test
    fun episodeLabels() {
        assertEquals("24 EPISODES · 7 WATCHED", episodeListLabel(24, 7))
        assertEquals("24 EPISODES", episodeListLabel(24, 0))
        assertEquals("1 EPISODE · 1 WATCHED", episodeListLabel(1, 3))
        assertEquals("EP 6 · 24m · Watched", episodeRowMeta(6, 24, "Watched"))
        assertEquals("EP 9", episodeRowMeta(9, null, " "))
        assertEquals("14 min left", minutesLeftLabel(24, 0.42f))
        assertEquals("1 min left", minutesLeftLabel(24, 0.999f))
        assertEquals("In progress · 50%", minutesLeftLabel(null, 0.5f))
    }

    @Test
    fun countdownAndDates() {
        assertEquals("2d 4h", airingCountdownLabel(2 * 86_400L + 4 * 3_600L + 59))
        assertEquals("5h 12m", airingCountdownLabel(5 * 3_600L + 12 * 60L))
        assertEquals("1m", airingCountdownLabel(20))
        assertEquals("now", airingCountdownLabel(0))
        assertEquals("12 Dec", airDateLabel(at(2026, 12, 12, 9), utc))
    }

    // Reminders

    private fun slot(id: Int, episode: Int, airing: Long, title: String = "Show $id") = AiringSlot(
        AnimeSummary(id = id, title = title, coverImageUrl = null, episodes = null, format = null, averageScore = null),
        episode,
        airing,
    )

    @Test
    fun weekRowsAreFutureSortedAndDeduped() {
        val now = at(2026, 12, 5, 12)
        val rows = weekReminderRows(
            listOf(
                slot(2, 4, now + 3 * 3_600),
                slot(1, 9, now + 3_600),
                slot(1, 9, now + 3_600),
                slot(3, 1, now - 60),
                slot(4, 2, now + 8L * 86_400L),
            ),
            now,
        )
        assertEquals(listOf(1 to 9, 2 to 4), rows.map { it.anilistId to it.episode })
    }

    @Test
    fun reminderWhenLabels() {
        val now = at(2026, 12, 5, 12) // a Saturday
        assertEquals("Today · in 3h 10m", reminderWhenLabel(now + 3 * 3_600 + 600, now, utc))
        assertEquals("Tomorrow · 19:30", reminderWhenLabel(at(2026, 12, 6, 19, 30), now, utc))
        assertEquals("Wed · 21:00", reminderWhenLabel(at(2026, 12, 9, 21), now, utc))
    }

    @Test
    fun tonightSummaryCountsUntilFourAm() {
        val now = at(2026, 12, 5, 18)
        val rows = listOf(
            WeekReminder(1, 9, "A", null, now + 3 * 3_600 + 600),
            WeekReminder(2, 4, "B", null, at(2026, 12, 6, 2)),
            WeekReminder(3, 1, "C", null, at(2026, 12, 6, 19)),
        )
        assertEquals("2 episodes · first one in 3h 10m", tonightSummary(rows, now, utc))
        assertEquals("Nothing airs tonight", tonightSummary(rows.drop(2), now, utc))
    }

    // Downloads

    private fun dl(id: Int, episode: Int, phase: String) = EpisodeDownloadEntity(
        anilistId = id, episode = episode, title = "t", sourceKey = "k", url = "https://x/y.mp4",
        headersJson = "{}", hls = false, stripBytes = 0, phase = phase, progressPercent = 0,
        localPath = null, error = null, updatedAtEpochMs = 0L,
    )

    @Test
    fun watchedDownloadsOnlyCountsReadyAndWatched() {
        val rows = listOf(dl(1, 3, "READY"), dl(1, 5, "READY"), dl(1, 2, "FAILED"), dl(2, 1, "READY"))
        val got = watchedDownloads(rows, mapOf(1 to 4))
        assertEquals(listOf(1 to 3), got.map { it.anilistId to it.episode })
    }

    @Test
    fun storageSplitAddsUp() {
        val (a, b, c) = downloadStorageSplit(downloadBytes = 300, watchedBytes = 100, freeBytes = 700)
        assertEquals(0.2f, a, 0.0001f)
        assertEquals(0.1f, b, 0.0001f)
        assertEquals(0.7f, c, 0.0001f)
        assertEquals(Triple(0f, 0f, 1f), downloadStorageSplit(0, 0, 0))
        val (x, y, _) = downloadStorageSplit(100, 500, 0)
        assertEquals(0f, x, 0.0001f)
        assertEquals(1f, y, 0.0001f)
    }

    // Profile

    private fun entry(id: Int, episode: Int, pos: Long, dur: Long, status: String?, updated: Long) = WatchHistoryEntity(
        anilistId = id, title = "Show $id", coverImageUrl = null, episode = episode,
        positionMs = pos, durationMs = dur, updatedAtEpochMs = updated, listStatus = status,
    )

    @Test
    fun watchingNowPrefersPartPlayed() {
        val history = listOf(
            entry(1, 3, 0L, 0L, "CURRENT", 50),
            entry(2, 8, 600_000L, 1_440_000L, null, 40),
            entry(3, 12, 600_000L, 1_440_000L, "COMPLETED", 60),
        )
        val got = watchingNow(history)
        assertEquals(2, got?.anilistId)
        assertEquals("EP 8 · 14 min left", watchingLine(got!!))
        assertEquals(600f / 1440f, watchingFraction(got), 0.0001f)
        assertEquals(1, watchingNow(history.take(1))?.anilistId)
        assertNull(watchingNow(emptyList()))
    }

    @Test
    fun shareTextAndLevelLine() {
        assertEquals("lukas · Lv 37 Adept on AniFuse\nhttps://anikitty.moe", profileShareText("lukas", 37, "Adept"))
        assertEquals("lukas on AniFuse\nhttps://anikitty.moe", profileShareText("lukas", null, null))
        val level = LevelDto(
            xp = 10_000, level = 37, title = "Adept", levelStartXp = 9_000, nextLevelXp = 10_910,
            nextTitle = null, nextTitleLevel = null, episodes = 412, completed = 17, ratings = 0,
            comments = 0, streakDays = 6, bestStreak = 9, todayEpisodes = 2, todayXp = 120,
            badges = emptyList(),
        )
        assertEquals("Lv 37 · 910 to 38", levelLine(level))
    }

    @Test
    fun recentXpTitles() {
        val history = listOf(entry(7, 7, 0L, 0L, "CURRENT", 1))
        assertEquals("Finished Show 7 EP 7", recentXpTitle(XpHistoryDto("episode", 50, 7L, 7, ""), history))
        assertEquals("Episode 3", recentXpTitle(XpHistoryDto("episode", 50, 99L, 3, ""), history))
        assertEquals("Rated Show 7", recentXpTitle(XpHistoryDto("rating", 10, 7L, null, ""), history))
    }
}
