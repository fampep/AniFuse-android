// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.stats

import site.anikitty.app.data.local.WatchEventEntity
import site.anikitty.app.data.local.WatchHistoryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One title in the year's top list. */
data class RecapTitle(val anilistId: Int, val title: String, val coverUrl: String?, val episodes: Int)

/**
 * A year on this phone, from the local episode ledger (one row per episode
 * marked watched) joined with the library for names, art and genres.
 */
data class YearRecap(
    val year: Int,
    val episodes: Int,
    val minutes: Long,
    val titles: Int,
    val completed: Int,
    val activeDays: Int,
    val longestStreak: Int,
    /** Episodes per month, January first; always 12 entries. */
    val months: List<Int>,
    val busiestMonth: Int?,
    val busiestDay: LocalDate?,
    val busiestDayEpisodes: Int,
    val top: List<RecapTitle>,
    val genres: List<Pair<String, Int>>,
) {
    val hours: Long get() = minutes / 60
    val isEmpty: Boolean get() = episodes == 0
}

/** Fallback when an event has no minutes and the library has no duration. */
private const val DEFAULT_EPISODE_MINUTES = 24

fun buildYearRecap(
    events: List<WatchEventEntity>,
    history: List<WatchHistoryEntity>,
    year: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): YearRecap {
    val byId = history.associateBy { it.anilistId }
    // A re-marked episode is one watch, not two.
    val seen = HashSet<Triple<Int, Int, LocalDate>>()
    val perTitle = LinkedHashMap<Int, Int>()
    val perDay = HashMap<LocalDate, Int>()
    val months = IntArray(12)
    var minutes = 0L
    var episodes = 0
    for (e in events) {
        if (e.watchedAtEpochMs <= 0L || e.episode <= 0) continue
        val day = Instant.ofEpochMilli(e.watchedAtEpochMs).atZone(zone).toLocalDate()
        if (day.year != year) continue
        if (!seen.add(Triple(e.anilistId, e.episode, day))) continue
        episodes += 1
        perTitle[e.anilistId] = (perTitle[e.anilistId] ?: 0) + 1
        perDay[day] = (perDay[day] ?: 0) + 1
        months[day.monthValue - 1] += 1
        val m = when {
            e.minutes > 0 -> e.minutes
            (byId[e.anilistId]?.durationMinutes ?: 0) > 0 -> byId[e.anilistId]!!.durationMinutes!!
            else -> DEFAULT_EPISODE_MINUTES
        }
        minutes += m
    }
    val days = perDay.keys.sorted()
    var longest = 0
    var run = 0
    var prev: LocalDate? = null
    for (d in days) {
        run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
        if (run > longest) longest = run
        prev = d
    }
    val busiest = perDay.entries.maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
    val top = perTitle.entries
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { byId[it.key]?.title.orEmpty() })
        .take(5)
        .map { (id, n) -> RecapTitle(id, byId[id]?.title ?: "Title $id", byId[id]?.coverImageUrl, n) }
    val genreCounts = LinkedHashMap<String, Int>()
    perTitle.forEach { (id, n) ->
        byId[id]?.genres.orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { g ->
            genreCounts[g] = (genreCounts[g] ?: 0) + n
        }
    }
    val completed = history.count { h ->
        val at = h.completedAtEpochMs ?: return@count false
        at > 0L && Instant.ofEpochMilli(at).atZone(zone).year == year
    }
    val busiestMonth = months.indices.filter { months[it] > 0 }.maxByOrNull { months[it] }
    return YearRecap(
        year = year,
        episodes = episodes,
        minutes = minutes,
        titles = perTitle.size,
        completed = completed,
        activeDays = perDay.size,
        longestStreak = longest,
        months = months.toList(),
        busiestMonth = busiestMonth?.plus(1),
        busiestDay = busiest?.key,
        busiestDayEpisodes = busiest?.value ?: 0,
        top = top,
        genres = genreCounts.entries.sortedByDescending { it.value }.take(3).map { it.key to it.value },
    )
}

/** Big numbers for the shareable recap card: (value, label), only non-zero ones. */
fun recapCardStats(r: YearRecap): List<Pair<String, String>> = buildList {
    if (r.hours > 0) add("%,d".format(r.hours) to "hours watched") else if (r.minutes > 0) add("${r.minutes}" to "minutes watched")
    add("%,d".format(r.episodes) to if (r.episodes == 1) "episode" else "episodes")
    if (r.titles > 0) add("${r.titles}" to if (r.titles == 1) "title" else "titles")
    if (r.completed > 0) add("${r.completed}" to "finished")
    if (r.longestStreak > 1) add("${r.longestStreak}" to "day streak")
    if (r.activeDays > 0) add("${r.activeDays}" to "active days")
}.take(6)
