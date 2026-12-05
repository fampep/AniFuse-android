// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import site.anikitty.app.data.anilist.AnimeSummary

/** A source answered too slowly; other sources are not held for it. */
internal class SlowSourceException(message: String = "Search is taking too long. Try again.") : Exception(message)

/** Runs [block] with its own time limit. Cancellation of the caller still propagates. */
internal suspend fun <T> guardedSource(timeoutMs: Long, block: suspend () -> T): Result<T> =
    try {
        Result.success(withTimeout(timeoutMs) { block() })
    } catch (e: TimeoutCancellationException) {
        Result.failure(SlowSourceException())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

/**
 * Which Tenrai-only MAL ids are worth a `mediaByMalIds` lookup. AniList's own
 * text search is usually complete, so a full page of AniList hits only needs the
 * very top MAL matches resolved; a thin or missing AniList answer resolves more.
 * Pure, unit-tested.
 */
internal fun idsToResolve(aniList: List<AnimeSummary>?, tenraiMalIds: List<Int>): List<Int> {
    val missing = missingMalIds(aniList.orEmpty(), tenraiMalIds)
    return if (aniList == null || aniList.size < THIN_ANILIST_PAGE) {
        missing.take(RESOLVE_LIMIT)
    } else {
        val top = tenraiMalIds.take(TOP_MAL_MATCHES).toSet()
        missing.filter { it in top }
    }
}

private const val THIN_ANILIST_PAGE = 8
private const val RESOLVE_LIMIT = 8
private const val TOP_MAL_MATCHES = 3

