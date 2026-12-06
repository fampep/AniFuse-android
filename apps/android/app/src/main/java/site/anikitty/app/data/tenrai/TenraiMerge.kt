// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import site.anikitty.app.data.anilist.AnimeSummary
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import site.anikitty.app.data.net.runCatchingCancellable

private fun norm(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }

/**
 * Folds MAL metadata into an AniList [AnimeSummary]. AniList stays primary:
 * a field Tenrai knows is only used when AniList left it empty, except the
 * display-only extras (alternate titles, MAL themes/demographics, MAL score
 * and rank) which live in their own fields and never feed stream matching —
 * [AnimeSummary.synonyms] and [AnimeSummary.searchTitles] are left untouched.
 */
internal fun AnimeSummary.withTenrai(meta: TenraiAnime, card: Boolean = false): AnimeSummary {
    val known = (listOfNotNull(title, romajiTitle, nativeTitle) + synonyms).map(::norm).toSet()
    val alt = (listOfNotNull(meta.titleEnglish, meta.titleJapanese) + meta.titleSynonyms)
        .filter { norm(it).isNotEmpty() && norm(it) !in known }
        .distinctBy(::norm)
        .take(4)
    val genreKeys = (genres.ifEmpty { meta.genres }).map(::norm).toSet()
    val themes = (meta.themes + meta.demographics)
        .filter { norm(it) !in genreKeys }
        .distinctBy(::norm)
    if (card) {
        // Poster cards and library rows: only fill visible gaps. The title page does the full merge.
        return copy(
            coverImageUrl = coverImageUrl?.takeIf { it.isNotBlank() } ?: meta.coverUrl,
            episodes = episodes ?: meta.episodes,
            averageScore = averageScore ?: meta.score?.let { (it * 10).roundToInt() },
            genres = genres.ifEmpty { meta.genres },
            malScore = meta.score,
            malRank = meta.rank,
        )
    }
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

/** Whether Tenrai could add anything visible to this card (a missing score alone is not worth a request). */
internal fun AnimeSummary.hasGaps(): Boolean =
    coverImageUrl.isNullOrBlank() || genres.isEmpty()

/**
 * Where lists get their MAL metadata.
 *
 * - [cachedMeta]: reads only what memory and the disk cache already hold, so
 *   scrolling a shelf never costs a request.
 * - [warm]: one public `/anime?ids=` batch (up to 25 ids) for the cards that
 *   have no MAL data yet, so every card can show its MAL score. At most
 *   [WARM_BATCHES_PER_HOUR] batches an hour; the shared limiter paces them and
 *   any failure is swallowed.
 *
 * Detail pages call [TenraiAnimeStore.load] directly (one paced request, cached).
 */
internal object TenraiEnricher {
    private const val WARM_BATCHES_PER_HOUR = 12
    private val warmed = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val warmBudget = AtomicInteger(WARM_BATCHES_PER_HOUR)
    @Volatile private var budgetResetAt = 0L

    suspend fun cachedMeta(malIds: Collection<Int>): Map<Int, TenraiAnime> {
        val out = HashMap<Int, TenraiAnime>()
        for (id in malIds) {
            if (id <= 0) continue
            val hit = TenraiBatch.cached(id) ?: runCatching { TenraiAnimeStore.cached(id) }.getOrNull()
            if (hit != null) out[id] = hit
        }
        return out
    }

    /** Fetches MAL card data for up to 25 cards in one request. Returns how many ids were asked for. */
    suspend fun warm(items: List<AnimeSummary>): Int {
        val now = System.currentTimeMillis()
        if (now >= budgetResetAt) {
            budgetResetAt = now + 60 * 60 * 1000L
            warmBudget.set(WARM_BATCHES_PER_HOUR)
        }
        val targets = items.asSequence()
            .mapNotNull { it.malId?.takeIf { id -> id > 0 } }
            .filter { it !in warmed && TenraiBatch.cached(it) == null }
            .distinct()
            .take(TenraiBatch.MAX_IDS)
            .toList()
        if (targets.isEmpty()) return 0
        if (warmBudget.decrementAndGet() < 0) return 0
        warmed += targets
        runCatchingCancellable { TenraiBatch.load(targets) }
        return targets.size
    }
}
