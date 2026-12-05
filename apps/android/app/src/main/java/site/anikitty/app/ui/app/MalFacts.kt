// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.tenrai.TenraiAnime
import java.util.Locale

/*
 * MAL-first display facts for the title page. MAL values (via Tenrai) win
 * where both sources know a field; AniList fills whatever MAL left empty.
 * Display only: list sync and tracking keep reading AniList as before.
 */

/** "PG-13 - Teens 13 or older" -> "PG-13"; "R - 17+ (violence & profanity)" -> "R 17+". */
internal fun malRatingShort(rating: String?): String? {
    val code = rating?.substringBefore(" - ")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (code.equals("none", true)) return null
    return if (code == "R") "R 17+" else code
}

/** "spring" + 2024 -> "Spring 2024". */
internal fun malSeasonLabel(mal: TenraiAnime?): String? {
    mal ?: return null
    val season = mal.season?.lowercase(Locale.US)?.replaceFirstChar { it.titlecase(Locale.US) }
    return when {
        season != null && mal.year != null -> "$season ${mal.year}"
        season != null -> season
        else -> mal.year?.toString()
    }
}

internal fun malScoreText(score: Double): String = String.format(Locale.US, "%.2f", score)

/** Big numbers on the Details tab, MAL first, AniList's own score last. */
internal fun malStatCallouts(detail: AnimeSummary, mal: TenraiAnime?): List<SpineFact> {
    val malScore = mal?.score ?: detail.malScore
    return listOfNotNull(
        malScore?.let { score ->
            SpineFact(mal?.scoredBy?.let { "MAL · ${infoCount(it)} votes" } ?: "MAL score", malScoreText(score))
        },
        (mal?.rank ?: detail.malRank)?.let { SpineFact("Ranked", "#$it") },
        mal?.popularity?.let { SpineFact("Popularity", "#$it") },
        (mal?.members ?: detail.popularity?.takeIf { it > 0 })?.let { SpineFact("Members", infoCount(it)) },
        (mal?.favorites ?: detail.favourites?.takeIf { it > 0 })?.let { SpineFact("Favourites", infoCount(it)) },
        detail.averageScore?.takeIf { it > 0 }?.let { SpineFact("AniList", "$it%") },
    ).take(6)
}

/** The two-column Details grid, MAL first. */
internal fun malDetailFacts(
    detail: AnimeSummary,
    mal: TenraiAnime?,
    episodeCount: Int,
    runtimeMinutes: Int?,
): List<SpineFact> {
    val movie = detail.format.equals("MOVIE", true)
    val runtime = mal?.durationMinutes ?: runtimeMinutes
    val episodes = (mal?.episodes ?: episodeCount.takeIf { it > 0 })
    fun names(list: List<String>, max: Int = 4): String? =
        list.filter { it.isNotBlank() }.distinct().take(max).joinToString(", ").takeIf { it.isNotBlank() }
    return listOfNotNull(
        infoFormatLabel(detail.format)?.let { SpineFact("Type", it) },
        if (movie) null else SpineFact("Episodes", episodes?.toString() ?: "Ongoing"),
        runtime?.takeIf { it > 0 }?.let { SpineFact(if (movie) "Runtime" else "Duration", if (movie) "$it min" else "$it min / ep") },
        (mal?.status ?: detail.statusLabel())?.let { SpineFact("Status", it) },
        (malSeasonLabel(mal) ?: detail.seasonLabel())?.let { SpineFact("Season", it) },
        (mal?.aired ?: detail.airedRangeLabel())?.let { SpineFact("Aired", it) },
        (
            mal?.broadcastSlot?.line(java.time.ZonedDateTime.now())
                ?: mal?.broadcast?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
            )?.let { SpineFact("Broadcast", it) },
        mal?.source?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }?.let { SpineFact("Source", it.replace('_', ' ')) },
        mal?.rating?.takeIf { it.isNotBlank() }?.let { SpineFact("Rating", it) },
        names(mal?.demographics.orEmpty())?.let { SpineFact("Demographic", it) },
        names(mal?.studios.orEmpty().ifEmpty { detail.studios })?.let { SpineFact("Studios", it) },
        names(mal?.producers.orEmpty())?.let { SpineFact("Producers", it) },
        names(mal?.licensors.orEmpty())?.let { SpineFact("Licensors", it) },
    )
}
