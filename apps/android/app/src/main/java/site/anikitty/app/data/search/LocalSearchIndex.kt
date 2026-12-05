// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import site.anikitty.app.data.anilist.AnimeSummary

/** Where a local hit came from. Lower ordinal ranks first on equal match quality. */
internal enum class LocalOrigin { LIBRARY, HISTORY, SEEN }

internal data class LocalSearchEntry(
    val anime: AnimeSummary,
    val origin: LocalOrigin,
)

internal data class LocalSearchHit(
    val anime: AnimeSummary,
    val origin: LocalOrigin,
    val tier: Int,
)

/**
 * In-memory title index for instant results while typing: no network, a few
 * thousand titles in well under 5 ms. Every title is normalized once (English,
 * romaji, native and synonyms). Pure, unit-tested.
 */
internal class LocalSearchIndex private constructor(
    private val rows: List<Row>,
) {
    private class Row(val entry: LocalSearchEntry, val keys: List<String>)

    val size: Int get() = rows.size

    fun search(query: String, limit: Int = 6): List<LocalSearchHit> {
        val q = SearchText.normalize(query)
        if (q.isEmpty()) return emptyList()
        val hits = ArrayList<LocalSearchHit>()
        for (row in rows) {
            val tier = SearchText.bestTier(row.keys, q) ?: continue
            hits += LocalSearchHit(row.entry.anime, row.entry.origin, tier)
        }
        return hits
            .sortedWith(
                compareBy<LocalSearchHit> { it.tier }
                    .thenBy { it.origin.ordinal }
                    .thenByDescending { it.anime.popularity ?: 0 }
                    .thenBy { it.anime.title.length },
            )
            .take(limit)
    }

    companion object {
        val EMPTY = LocalSearchIndex(emptyList())

        /** Builds the index. The same title from two sources keeps the stronger origin. */
        fun build(entries: List<LocalSearchEntry>): LocalSearchIndex {
            val best = LinkedHashMap<Int, LocalSearchEntry>()
            for (entry in entries) {
                val id = entry.anime.id
                if (id <= 0) continue
                val prior = best[id]
                if (prior == null || entry.origin.ordinal < prior.origin.ordinal) {
                    // Keep the richer catalog object when the stronger origin is a thin history row.
                    val anime = if (prior != null && entry.anime.coverImageUrl == null) prior.anime else entry.anime
                    best[id] = LocalSearchEntry(anime, entry.origin)
                }
            }
            val rows = best.values.map { entry ->
                val a = entry.anime
                val keys = (listOf(a.title) + listOfNotNull(a.romajiTitle, a.nativeTitle) + a.synonyms + a.altTitles)
                    .map(SearchText::normalize)
                    .filter { it.isNotEmpty() }
                    .distinct()
                Row(entry, keys)
            }
            return LocalSearchIndex(rows)
        }
    }
}

/**
 * Titles the app has already shown this session (shelves, search pages), so
 * the local index knows more than the library. Bounded, newest wins.
 */
internal object LocalSearchMemory {
    private const val MAX = 3_000
    private val seen = LinkedHashMap<Int, AnimeSummary>(256, 0.75f, true)

    @Synchronized fun remember(items: List<AnimeSummary>) {
        for (anime in items) {
            if (anime.id <= 0 || anime.title.isBlank()) continue
            seen[anime.id] = anime
        }
        while (seen.size > MAX) seen.remove(seen.keys.first())
    }

    @Synchronized fun snapshot(): List<AnimeSummary> = seen.values.toList()
}
