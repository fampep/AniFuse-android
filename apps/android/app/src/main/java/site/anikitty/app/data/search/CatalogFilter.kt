// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import site.anikitty.app.data.tenrai.TENRAI_DUBS
import site.anikitty.app.data.tenrai.TENRAI_RATINGS
import site.anikitty.app.data.tenrai.TENRAI_SOURCES
import site.anikitty.app.data.tenrai.TENRAI_STUDIOS
import site.anikitty.app.data.tenrai.TenraiCatalogQuery

/** One removable pill for an active filter. */
internal data class FilterPill(val key: String, val label: String)

/**
 * The one catalogue filter, shared by Search and Discover.
 *
 * AniList answers everything except [studioId], [rating], [source] and [dub];
 * when any of those is on ([malOnly]), the query runs on MAL data (public
 * Tenrai `/anime`) and the AniList-only fields ([pausedByMal]) are ignored.
 * Pure, unit-tested.
 */
internal data class CatalogFilter(
    val format: String? = null,
    val status: String? = null,
    val country: String? = null,
    val season: String? = null,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val episodesFrom: Int? = null,
    val episodesTo: Int? = null,
    val durationFrom: Int? = null,
    val durationTo: Int? = null,
    val minScore: Int? = null,
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val sort: String = DEFAULT_SORT,
    val studioId: Int? = null,
    /** Shown on the pill; studios picked from search results are not in [TENRAI_STUDIOS]. */
    val studioName: String? = null,
    val rating: String? = null,
    val source: String? = null,
    val dub: String? = null,
) {
    /** Flat list of plain values, so a filter can ride through saved instance state. */
    fun toSavedList(): ArrayList<Any?> = arrayListOf(
        format, status, country, season,
        yearFrom, yearTo, episodesFrom, episodesTo, durationFrom, durationTo,
        minScore, ArrayList(genres), ArrayList(tags), sort, studioId, studioName,
        rating, source, dub,
    )

    fun malOnly(): Boolean = studioId != null || rating != null || source != null || dub != null

    /** AniList-only fields that are on but ignored while a MAL filter is on. */
    fun pausedByMal(): Boolean =
        malOnly() && (tags.isNotEmpty() || country != null || episodesFrom != null || episodesTo != null ||
            durationFrom != null || durationTo != null)

    fun active(): Boolean = pills().isNotEmpty()

    fun activeCount(): Int = pills().size

    /** Pills in a stable order. Sort counts only when it is not the default. */
    fun pills(): List<FilterPill> = buildList {
        genres.sorted().forEach { add(FilterPill("genre:$it", it)) }
        format?.let { add(FilterPill("format", formatName(it))) }
        status?.let { add(FilterPill("status", statusName(it))) }
        season?.let { add(FilterPill("season", titleCase(it))) }
        if (yearFrom != null || yearTo != null) {
            val label = when {
                yearFrom != null && yearTo != null && yearFrom == yearTo -> "$yearFrom"
                yearFrom != null && yearTo != null -> "$yearFrom–$yearTo"
                yearFrom != null -> "$yearFrom+"
                else -> "Until $yearTo"
            }
            add(FilterPill("years", label))
        }
        minScore?.let { add(FilterPill("score", "$it+ score")) }
        studioId?.let { id ->
            add(FilterPill("studio", studioName ?: TENRAI_STUDIOS.firstOrNull { it.second == id }?.first ?: "Studio"))
        }
        rating?.let { v -> add(FilterPill("rating", TENRAI_RATINGS.firstOrNull { it.second == v }?.first ?: v)) }
        source?.let { v -> add(FilterPill("source", TENRAI_SOURCES.firstOrNull { it.second == v }?.first ?: v)) }
        dub?.let { v -> add(FilterPill("dub", (TENRAI_DUBS.firstOrNull { it.second == v }?.first ?: v) + " dub")) }
        tags.sorted().forEach { add(FilterPill("tag:$it", it)) }
        country?.let { add(FilterPill("country", COUNTRIES[it] ?: it)) }
        if (episodesFrom != null || episodesTo != null) add(FilterPill("episodes", "${episodesFrom ?: 1}–${episodesTo ?: "100+"} eps"))
        if (durationFrom != null || durationTo != null) add(FilterPill("duration", "${durationFrom ?: 1}–${durationTo ?: "180+"} min"))
        if (sort != DEFAULT_SORT) add(FilterPill("sort", sortName(sort)))
    }

    /** This filter without the pill [key]. */
    fun without(key: String): CatalogFilter = when {
        key.startsWith("genre:") -> copy(genres = genres - key.removePrefix("genre:"))
        key.startsWith("tag:") -> copy(tags = tags - key.removePrefix("tag:"))
        key == "format" -> copy(format = null)
        key == "status" -> copy(status = null)
        key == "season" -> copy(season = null)
        key == "years" -> copy(yearFrom = null, yearTo = null)
        key == "score" -> copy(minScore = null)
        key == "studio" -> copy(studioId = null, studioName = null)
        key == "rating" -> copy(rating = null)
        key == "source" -> copy(source = null)
        key == "dub" -> copy(dub = null)
        key == "country" -> copy(country = null)
        key == "episodes" -> copy(episodesFrom = null, episodesTo = null)
        key == "duration" -> copy(durationFrom = null, durationTo = null)
        key == "sort" -> copy(sort = DEFAULT_SORT)
        else -> this
    }

    /** Stable cache key: two equal filters always give the same string. */
    fun key(): String = listOf(
        format, status, country, season, yearFrom, yearTo, episodesFrom, episodesTo, durationFrom, durationTo,
        minScore, genres.sorted().joinToString(","), tags.sorted().joinToString(","), sort, studioId, rating, source, dub,
    ).joinToString("|")

    /** The MAL (Tenrai `/anime`) form of this filter, with optional typed text. */
    fun toTenraiQuery(text: String? = null): TenraiCatalogQuery {
        val sortedGenres = genres.sorted()
        val singleYear = if (yearFrom != null && yearFrom == yearTo) yearFrom else null
        return TenraiCatalogQuery(
            q = text?.trim()?.takeIf { it.length >= 2 },
            genre = sortedGenres.firstOrNull(),
            extraGenres = sortedGenres.drop(1),
            year = singleYear ?: if (season != null) (yearTo ?: yearFrom) else null,
            yearFrom = if (singleYear == null && season == null) yearFrom else null,
            yearTo = if (singleYear == null && season == null) yearTo else null,
            season = season,
            format = format,
            status = status,
            minScore = minScore,
            studioId = studioId,
            rating = rating,
            source = source,
            dub = dub,
            sort = if (sort == "SEARCH_MATCH") DEFAULT_SORT else sort,
        )
    }

    companion object {
        const val DEFAULT_SORT = "POPULARITY_DESC"

        /** Inverse of [toSavedList]. A list from another shape returns null, never throws. */
        @Suppress("UNCHECKED_CAST")
        fun fromSavedList(raw: Any?): CatalogFilter? = try {
            val v = raw as List<Any?>
            CatalogFilter(
                format = v[0] as String?,
                status = v[1] as String?,
                country = v[2] as String?,
                season = v[3] as String?,
                yearFrom = v[4] as Int?,
                yearTo = v[5] as Int?,
                episodesFrom = v[6] as Int?,
                episodesTo = v[7] as Int?,
                durationFrom = v[8] as Int?,
                durationTo = v[9] as Int?,
                minScore = v[10] as Int?,
                genres = (v[11] as List<String>).toSet(),
                tags = (v[12] as List<String>).toSet(),
                sort = v[13] as String,
                studioId = v[14] as Int?,
                studioName = v[15] as String?,
                rating = v[16] as String?,
                source = v[17] as String?,
                dub = v[18] as String?,
            )
        } catch (_: Exception) {
            null
        }

        val COUNTRIES = linkedMapOf("JP" to "Japan", "KR" to "S. Korea", "CN" to "China", "TW" to "Taiwan")

        fun formatName(id: String): String = when (id) {
            "TV" -> "TV"
            "TV_SHORT" -> "TV short"
            "MOVIE" -> "Movie"
            "SPECIAL" -> "Special"
            "OVA" -> "OVA"
            "ONA" -> "ONA"
            "MUSIC" -> "Music"
            else -> titleCase(id)
        }

        fun statusName(id: String): String = when (id) {
            "RELEASING" -> "Airing"
            "FINISHED" -> "Finished"
            "NOT_YET_RELEASED" -> "Upcoming"
            "CANCELLED" -> "Cancelled"
            else -> titleCase(id)
        }

        fun sortName(id: String): String = when (id) {
            "SCORE_DESC" -> "Top score"
            "TRENDING_DESC" -> "Trending"
            "START_DATE_DESC" -> "Newest"
            "ID_DESC" -> "Recently added"
            "EPISODES_DESC" -> "Episodes"
            else -> "Popular"
        }

        private fun titleCase(raw: String): String =
            raw.replace('_', ' ').lowercase().replaceFirstChar { it.titlecase() }
    }
}
