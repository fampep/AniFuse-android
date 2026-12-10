// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import site.anikitty.app.data.local.WatchEventEntity
import site.anikitty.app.data.local.WatchHistoryEntity

/**
 * One library: the anime half and the manga half read as the same row.
 *
 * Both halves already come out of a local store, so a row never has to be
 * fetched again just to be drawn. The library screen, its Continue shelf and
 * its history log all read the shapes in this file.
 */

/** Which half of the library a row came from. */
enum class LibraryKind { ANIME, MANGA }

/**
 * One library entry: an anime watch row or a manga progress row.
 *
 * [updatedAtMs] is what "Newest" orders by on both sides — the watch row's last
 * touch and the progress row's last read are the same kind of stamp.
 */
sealed interface LibraryEntry {
    /** Stable key for lazy lists: `anime-<anilistId>` or `manga-<sourceId>:<mangaId>`. */
    val key: String
    val kind: LibraryKind
    val title: String
    val coverUrl: String?
    /** When the row was last touched. */
    val updatedAtMs: Long
    /** One fact line under the title: "EP 7" or "Ch.12 · 5/30". */
    val factLine: String
    /** 0..1 for the bar under the row; 0 when there is nothing to show. */
    val progress: Float
    /** Episodes or chapters finished — what "Most progress" orders by. */
    val finishedCount: Int

    data class Anime(val entry: WatchHistoryEntity) : LibraryEntry {
        override val key: String get() = "anime-${entry.anilistId}"
        override val kind: LibraryKind get() = LibraryKind.ANIME
        override val title: String get() = entry.title
        override val coverUrl: String? get() = entry.coverImageUrl
        override val updatedAtMs: Long get() = entry.updatedAtEpochMs
        override val factLine: String get() = "EP ${entry.episode.coerceAtLeast(1)}"
        override val progress: Float
            get() = if (entry.durationMs > 0L) {
                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        override val finishedCount: Int get() = entry.episodesFinished()
    }

    data class Manga(val row: MangaProgress) : LibraryEntry {
        override val key: String get() = "manga-${row.sourceId}:${row.mangaId}"
        override val kind: LibraryKind get() = LibraryKind.MANGA
        override val title: String get() = row.title
        override val coverUrl: String? get() = row.coverUrl
        override val updatedAtMs: Long get() = row.updatedAtMs
        override val factLine: String get() = mangaProgressLabel(row) + mangaNewChaptersLabel(row)
        override val progress: Float
            get() = if (row.pageCount > 0) {
                ((row.page + 1).toFloat() / row.pageCount.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        override val finishedCount: Int get() = row.readChapters.size
    }
}

/**
 * Both halves of the library in one list, newest first.
 *
 * [manga] must already have 18+ rows taken out: read it from
 * `MangaCatalog.visibleProgress`, never from the raw progress rows.
 */
fun mergedLibrary(
    history: List<WatchHistoryEntity>,
    manga: List<MangaProgress>,
): List<LibraryEntry> =
    (history.map { LibraryEntry.Anime(it) } + manga.map { LibraryEntry.Manga(it) })
        .sortedByDescending { it.updatedAtMs }

/** "Ch.12 · 5/30" — the chapter that is open and the page it stopped on. */
fun mangaProgressLabel(progress: MangaProgress): String {
    val number = progress.chapterNumber
    val chapter = when {
        number <= 0.0 -> "Ch."
        number % 1.0 == 0.0 -> "Ch.${number.toInt()}"
        else -> "Ch.$number"
    }
    return if (progress.pageCount > 0) {
        "$chapter · ${progress.page + 1}/${progress.pageCount}"
    } else {
        chapter
    }
}

/**
 * " · 3 new" when the source has published chapters the reader has not seen,
 * and nothing at all when it has not. The marker is what tells the reader to
 * go back to a series; the log keeps the plain progress line.
 */
fun mangaNewChaptersLabel(progress: MangaProgress): String =
    if (progress.newChapters > 0) " · ${progress.newChapters} new" else ""

/**
 * One line of the unified log: an episode that was finished, or a series that
 * was last read.
 */
data class LibraryHistoryEntry(
    val key: String,
    val kind: LibraryKind,
    val title: String,
    val coverUrl: String?,
    /** When it happened — what the log is ordered and grouped by. */
    val atEpochMs: Long,
    /** "Episode 7" or "Ch.12 · 5/30". */
    val label: String,
    val minutes: Int = 0,
    val anime: WatchHistoryEntity? = null,
    val episode: Int = 0,
    val manga: MangaProgress? = null,
)

/**
 * The watch log and the reading log in one newest-first list.
 *
 * Anime comes from the append-only `watch_event` ledger, so every finished
 * episode is its own line. Manga has no ledger yet: each series contributes one
 * line, stamped with when it was last read.
 */
fun mergedHistory(
    events: List<WatchEventEntity>,
    historyById: Map<Int, WatchHistoryEntity>,
    manga: List<MangaProgress>,
): List<LibraryHistoryEntry> {
    val animeRows = events.mapNotNull { event ->
        historyById[event.anilistId]?.let { entry ->
            LibraryHistoryEntry(
                key = "event-${event.id}",
                kind = LibraryKind.ANIME,
                title = entry.title,
                coverUrl = entry.coverImageUrl,
                atEpochMs = event.watchedAtEpochMs,
                label = "Episode ${event.episode}",
                minutes = event.minutes,
                anime = entry,
                episode = event.episode,
            )
        }
    }.distinctBy { it.anime?.anilistId to it.episode }

    val mangaRows = manga.map { row ->
        LibraryHistoryEntry(
            key = "read-${row.sourceId}:${row.mangaId}",
            kind = LibraryKind.MANGA,
            title = row.title,
            coverUrl = row.coverUrl,
            atEpochMs = row.updatedAtMs,
            label = mangaProgressLabel(row),
            manga = row,
        )
    }

    return (animeRows + mangaRows).sortedByDescending { it.atEpochMs }
}
