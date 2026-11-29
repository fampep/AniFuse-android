// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import java.util.Calendar

/** One AniList MediaSeason + year chip on the Home Seasonal scroller. */
internal data class HomeSeasonPick(
    val season: String,
    val year: Int,
) {
    /** "Fall 2026" */
    fun label(): String {
        val name = season.lowercase().replaceFirstChar { it.titlecase() }
        return "$name $year"
    }
}

/** Current AniList season for [cal] (WINTER/SPRING/SUMMER/FALL). */
internal fun aniListSeasonOf(cal: Calendar = Calendar.getInstance()): String =
    when (cal.get(Calendar.MONTH)) {
        in 0..2 -> "WINTER"
        in 3..5 -> "SPRING"
        in 6..8 -> "SUMMER"
        else -> "FALL"
    }

/**
 * Newest-first season chips for the Home Seasonal header.
 * [count] of 3 → current + two prior (e.g. Fall 2026 · Summer 2026 · Spring 2026).
 */
internal fun recentHomeSeasons(
    count: Int = 3,
    cal: Calendar = Calendar.getInstance(),
): List<HomeSeasonPick> {
    require(count >= 1)
    val order = listOf("WINTER", "SPRING", "SUMMER", "FALL")
    var season = aniListSeasonOf(cal)
    var year = cal.get(Calendar.YEAR)
    val out = ArrayList<HomeSeasonPick>(count)
    repeat(count) {
        out += HomeSeasonPick(season = season, year = year)
        val idx = order.indexOf(season)
        if (idx <= 0) {
            season = "FALL"
            year -= 1
        } else {
            season = order[idx - 1]
        }
    }
    return out
}

/**
 * Aired Sub count for a seasonal card: scrape/API latest wins, else AniList
 * next-airing − 1, else known released map, else full episode count when finished.
 */
internal fun seasonalSubCount(
    animeId: Int,
    nextAiringEpisode: Int?,
    totalEpisodes: Int?,
    status: String?,
    latestSub: Int?,
    released: Int?,
): Int? {
    latestSub?.takeIf { it > 0 }?.let { return it }
    released?.takeIf { it > 0 }?.let { return it }
    nextAiringEpisode?.takeIf { it > 1 }?.let { return it - 1 }
    if (status.equals("FINISHED", ignoreCase = true) ||
        status.equals("CANCELLED", ignoreCase = true)
    ) {
        totalEpisodes?.takeIf { it > 0 }?.let { return it }
    }
    return totalEpisodes?.takeIf { it > 0 }
}

/** Dub count only when a scrape/API feed actually reported one. */
internal fun seasonalDubCount(latestDub: Int?): Int? = latestDub?.takeIf { it > 0 }
