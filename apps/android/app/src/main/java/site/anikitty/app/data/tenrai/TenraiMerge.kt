// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import site.anikitty.app.data.anilist.AnimeSummary
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

private fun norm(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }

/**
 * Folds MAL metadata into an AniList [AnimeSummary]. AniList stays primary:
 * a field Tenrai knows is only used when AniList left it empty, except the
 * display-only extras (alternate titles, MAL themes/demographics, MAL score
 * and rank) which live in their own fields and never feed stream matching —
 * [AnimeSummary.synonyms] and [AnimeSummary.searchTitles] are left untouched.
 */
internal fun AnimeSummary.withTenrai(meta: TenraiAnime): AnimeSummary {
    val known = (listOfNotNull(title, romajiTitle, nativeTitle) + synonyms).map(::norm).toSet()
    val alt = (listOfNotNull(meta.titleEnglish, meta.titleJapanese) + meta.titleSynonyms)
        .filter { norm(it).isNotEmpty() && norm(it) !in known }
        .distinctBy(::norm)
        .take(4)
    val genreKeys = (genres.ifEmpty { meta.genres }).map(::norm).toSet()
    val themes = (meta.themes + meta.demographics)
        .filter { norm(it) !in genreKeys }
        .distinctBy(::norm)
    return copy(
        coverImageUrl = coverImageUrl?.takeIf { it.isNotBlank() } ?: meta.coverUrl,
        episodes = episodes ?: meta.episodes,
        averageScore = averageScore ?: meta.score?.let { (it * 10).roundToInt() },
        genres = genres.ifEmpty { meta.genres },
        studios = studios.ifEmpty { meta.studios },
        malId = malId ?: meta.malId,
        altTitles = alt,
        malThemes = themes,
        malScore = meta.score,
        malRank = meta.rank,
        malRelations = if (relations.isEmpty()) meta.relations.take(8) else emptyList(),
        tenraiMerged = true,
    )
}

/** Whether Tenrai could add anything visible to this card. */
internal fun AnimeSummary.hasGaps(): Boolean =
    coverImageUrl.isNullOrBlank() || averageScore == null || genres.isEmpty()

/**
 * Where lists and detail pages get their MAL metadata.
 *
 * - [forDetail]: one `/anime/{id}/full` (paced, cached 6 h on disk) for the title being opened.
 * - [fromCache]: lists. Reads only what the disk cache already holds, so scrolling a shelf
 *   never costs a request.
 * - [warm]: a tiny, capped top-up for cards that have real gaps (no cover, no score, no genres).
 *   At most [WARM_PER_CALL] ids per call and [WARM_PER_HOUR] per hour; the shared limiter
 *   spaces them out. Any failure is swallowed.
 */
internal object TenraiEnricher {
    private const val WARM_PER_CALL = 6
    private const val WARM_PER_HOUR = 30
    private val warmed = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val warmBudget = AtomicInteger(WARM_PER_HOUR)
    @Volatile private var budgetResetAt = 0L

    suspend fun forDetail(anime: AnimeSummary): AnimeSummary? {
        val malId = anime.malId?.takeIf { it > 0 } ?: return null
        val meta = runCatching { TenraiAnimeStore.load(malId) }.getOrNull() ?: return null
        return anime.withTenrai(meta)
    }

    suspend fun fromCache(items: List<AnimeSummary>): List<AnimeSummary> {
        var changed = false
        val out = items.map { item ->
            val malId = item.malId?.takeIf { it > 0 }
            if (malId == null || item.tenraiMerged) return@map item
            val meta = runCatching { TenraiAnimeStore.cached(malId) }.getOrNull() ?: return@map item
            changed = true
            item.withTenrai(meta)
        }
        return if (changed) out else items
    }

    /** Fetches MAL data for the first few gap cards, then returns [fromCache] of the whole list. */
    suspend fun warm(items: List<AnimeSummary>): List<AnimeSummary> {
        val now = System.currentTimeMillis()
        if (now >= budgetResetAt) {
            budgetResetAt = now + 60 * 60 * 1000L
            warmBudget.set(WARM_PER_HOUR)
        }
        val targets = items.asSequence()
            .filter { it.hasGaps() && !it.tenraiMerged }
            .mapNotNull { it.malId?.takeIf { id -> id > 0 } }
            .filter { it !in warmed }
            .distinct()
            .take(WARM_PER_CALL)
            .toList()
        for (id in targets) {
            if (warmBudget.decrementAndGet() < 0) break
            warmed += id
            runCatching { TenraiAnimeStore.load(id) }
        }
        return fromCache(items)
    }
}
