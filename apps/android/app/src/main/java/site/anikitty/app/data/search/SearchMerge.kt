// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import site.anikitty.app.data.anilist.AnimeSummary

internal data class MergedSearch(
    val items: List<AnimeSummary>,
    /** Hits dropped because another source already had the same show. */
    val duplicates: Int,
    /** MAL ids no AniList title was found for (yet). */
    val unresolvedMalIds: List<Int>,
)

/**
 * MAL ids from Tenrai that AniList did not already return, in Tenrai order.
 * Only these need a `mediaByMalIds` lookup. Pure, unit-tested.
 */
internal fun missingMalIds(aniList: List<AnimeSummary>, tenraiMalIds: List<Int>): List<Int> {
    val have = aniList.mapNotNull { it.malId?.takeIf { id -> id > 0 } }.toHashSet()
    return tenraiMalIds.filter { it > 0 && it !in have }.distinct()
}

/**
 * One result list from AniList and Tenrai (MAL) title search, deduplicated by
 * MAL id (AniList id when there is no MAL id). AniList wins for display.
 * With a [query], hits are ordered by match quality (exact, prefix, word start,
 * contains, then remote-only) and keep their source order inside a tier.
 * Pure, unit-tested.
 */
internal fun mergeSearchHits(
    query: String,
    aniList: List<AnimeSummary>,
    tenraiMalIds: List<Int>,
    resolved: Map<Int, AnimeSummary>,
): MergedSearch {
    val out = ArrayList<AnimeSummary>(aniList.size + tenraiMalIds.size)
    val ids = HashSet<Int>()
    val mal = HashSet<Int>()
    var duplicates = 0
    fun add(anime: AnimeSummary): Boolean {
        val malId = anime.malId?.takeIf { it > 0 }
        if (anime.id in ids || (malId != null && malId in mal)) return false
        ids += anime.id
        malId?.let { mal += it }
        out += anime
        return true
    }
    for (anime in aniList) if (!add(anime)) duplicates++
    val unresolved = ArrayList<Int>()
    val seenTenrai = HashSet<Int>()
    for (id in tenraiMalIds) {
        if (id <= 0 || !seenTenrai.add(id)) continue
        if (id in mal) {
            duplicates++
            continue
        }
        val anime = resolved[id]
        when {
            anime == null -> unresolved += id
            !add(anime) -> duplicates++
        }
    }
    val q = SearchText.normalize(query)
    val ranked = if (q.isEmpty()) {
        out
    } else {
        out.withIndex()
            .sortedWith(compareBy<IndexedValue<AnimeSummary>> { (_, a) -> matchTier(a, q) }.thenBy { it.index })
            .map { it.value }
    }
    return MergedSearch(ranked, duplicates, unresolved)
}

/** Match tier of one title against an already-normalized query. */
internal fun matchTier(anime: AnimeSummary, normalizedQuery: String): Int {
    val keys = (listOf(anime.title) + listOfNotNull(anime.romajiTitle, anime.nativeTitle) + anime.synonyms + anime.altTitles)
        .map(SearchText::normalize)
    return SearchText.bestTier(keys, normalizedQuery) ?: SearchText.REMOTE_ONLY
}

/** For [SearchQueryCache.narrow]: does a cached title still match the longer query? */
internal fun animeMatches(anime: AnimeSummary, normalizedQuery: String): Boolean =
    matchTier(anime, normalizedQuery) < SearchText.REMOTE_ONLY
