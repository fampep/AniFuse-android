// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

/** List statuses the select bar can move titles into (AniList enum, label). */
internal val LibraryMoveTargets: List<Pair<String, String>> = listOf(
    "CURRENT" to "Watching",
    "PLANNING" to "Planning",
    "PAUSED" to "Paused",
    "DROPPED" to "Dropped",
)

/**
 * Progress to send with a status move: never lower than what either the list
 * or local history already counts, so moving a title never rewinds it.
 */
internal fun libraryMoveProgress(listProgress: Int?, historyEpisode: Int?): Int =
    maxOf(listProgress ?: 0, historyEpisode ?: 0).coerceAtLeast(0)

/** "Moved 3 to Paused". */
internal fun libraryMoveNote(count: Int, status: String): String {
    val label = LibraryMoveTargets.firstOrNull { it.first == status }?.second ?: status.lowercase()
    return if (count == 1) "Moved 1 to $label" else "Moved $count to $label"
}
