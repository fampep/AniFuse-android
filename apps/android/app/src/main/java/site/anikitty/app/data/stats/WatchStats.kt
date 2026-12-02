// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.stats

import site.anikitty.app.data.local.WatchHistoryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class WatchStats(
    val shows: Int,
    val episodes: Int,
    val minutes: Long,
    val watching: Int,
    val completed: Int,
    val planned: Int,
    val paused: Int,
    val dropped: Int,
    /** Oldest → newest, one bucket per day for the last [ACTIVITY_DAYS]. */
    val activity: List<Int>,
    val streakDays: Int,
    val topShows: List<TopShow>,
    val topGenres: List<Pair<String, Int>>,
    val recent: List<WatchHistoryEntity>,
) {
    val hours: Long get() = minutes / 60
    val remainingMinutes: Long get() = minutes % 60
}

data class TopShow(val title: String, val episodes: Int, val coverUrl: String?)

const val ACTIVITY_DAYS = 84

/**
 * Everything the Stats screen shows, derived only from the local watch history.
 * No network: the numbers stay correct offline and cannot disagree with Library.
 */
fun computeWatchStats(
    history: List<WatchHistoryEntity>,
    nowMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): WatchStats {
    val shows = history.size
    var episodes = 0
    var minutes = 0L
    var watching = 0
    var completed = 0
    var planned = 0
    var paused = 0
    var dropped = 0

    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val start = today.minusDays((ACTIVITY_DAYS - 1).toLong())
    val buckets = IntArray(ACTIVITY_DAYS)
    val activeDays = HashSet<LocalDate>()

    for (entry in history) {
        val counted = entry.episode.coerceAtLeast(0)
        episodes += counted
        val perEpisode = when {
            entry.durationMs > 0L -> entry.durationMs
            entry.positionMs > 0L -> entry.positionMs
            else -> 0L
        }
        minutes += (perEpisode * counted.coerceAtLeast(1)) / 60_000L
        when (entry.listStatus?.uppercase()) {
            "CURRENT", "REPEATING" -> watching += 1
            "COMPLETED" -> completed += 1
            "PLANNING" -> planned += 1
            "PAUSED" -> paused += 1
            "DROPPED" -> dropped += 1
            else -> watching += 1
        }
        if (entry.updatedAtEpochMs > 0L) {
            val day = Instant.ofEpochMilli(entry.updatedAtEpochMs).atZone(zone).toLocalDate()
            activeDays += day
            val index = ChronoUnit.DAYS.between(start, day).toInt()
            if (index in 0 until ACTIVITY_DAYS) buckets[index] += 1
        }
    }

    // Streak: consecutive active days ending today (or yesterday, so opening the
    // app the next morning does not reset a run).
    var streak = 0
    var cursor = if (today in activeDays) today else today.minusDays(1)
    while (cursor in activeDays) {
        streak += 1
        cursor = cursor.minusDays(1)
    }

    val topShows = history
        .sortedWith(compareByDescending<WatchHistoryEntity> { it.episode }.thenBy { it.title })
        .take(5)
        .map { TopShow(it.title, it.episode, it.coverImageUrl) }

    val genreCounts = LinkedHashMap<String, Int>()
    for (entry in history) {
        val episodesForShow = entry.episode.coerceAtLeast(1)
        entry.genres
            .orEmpty()
            .split('|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { genre ->
                genreCounts[genre] = (genreCounts[genre] ?: 0) + episodesForShow
            }
    }
    val topGenres = genreCounts.entries
        .sortedByDescending { it.value }
        .take(6)
        .map { it.key to it.value }

    val recent = history
        .sortedByDescending { it.updatedAtEpochMs }
        .take(5)

    return WatchStats(
        shows = shows,
        episodes = episodes,
        minutes = minutes,
        watching = watching,
        completed = completed,
        planned = planned,
        paused = paused,
        dropped = dropped,
        activity = buckets.toList(),
        streakDays = streak,
        topShows = topShows,
        topGenres = topGenres,
        recent = recent,
    )
}
