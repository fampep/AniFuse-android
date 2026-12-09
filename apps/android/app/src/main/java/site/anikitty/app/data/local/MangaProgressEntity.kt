// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Where the reader stopped on one manga.
 *
 * One row per series, not per chapter: reopening a series should land on the
 * chapter it was on, and only that chapter remembers which page it stopped on.
 */
@Immutable
@Entity(
    tableName = "manga_progress",
    indices = [Index(value = ["updatedAtEpochMs"])],
)
data class MangaProgressEntity(
    /** `<sourceId>:<mangaId>` — the same key the reader uses in memory. */
    @PrimaryKey val key: String,
    val sourceId: String,
    val mangaId: String,
    val chapterId: String,
    /** Source-side reader key, e.g. MangaDot's `user`. */
    val readerSource: String,
    val chapterNumber: Double,
    val page: Int,
    val pageCount: Int,
    /** Cached so the continue list renders without refetching the series. */
    val title: String,
    val coverUrl: String?,
    /** Comma separated chapter ids the reader has finished. */
    val readChapters: String = "",
    /** True when the series is rated 16+ or older, so the library can hide it. */
    val isAdult: Boolean = false,
    val updatedAtEpochMs: Long,
)
