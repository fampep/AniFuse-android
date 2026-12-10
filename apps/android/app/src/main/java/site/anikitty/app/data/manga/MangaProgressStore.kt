// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import site.anikitty.app.data.local.MangaProgressDao
import site.anikitty.app.data.local.MangaProgressEntity

/** Where the reader stopped on one manga, with enough cached to draw a row. */
data class MangaProgress(
    val sourceId: String,
    val mangaId: String,
    val chapterId: String,
    val readerSource: String,
    val chapterNumber: Double,
    val page: Int,
    val pageCount: Int,
    val title: String,
    val coverUrl: String?,
    /** Chapters the reader has finished, by chapter id. */
    val readChapters: Set<String> = emptySet(),
    /** True when the series is rated 18+, so the library can hide it. */
    val isAdult: Boolean = false,
    /**
     * Chapters the source has published since the reader last looked at the
     * list. Never stored: it is filled in from [MangaUpdates] when the row is
     * handed to a page, so the database stays the record of what was read.
     */
    val newChapters: Int = 0,
    val updatedAtMs: Long,
) {
    /** The series this row belongs to, ready for the detail page. */
    fun toSummary(): MangaSummary = MangaSummary(
        sourceId = sourceId,
        id = mangaId,
        title = title,
        coverUrl = coverUrl,
        isAdult = isAdult,
    )

    /** Hidden in the library while the 18+ switch is off. */
    val isMature: Boolean get() = isMatureRating(null, isAdult)

    /** The chapter that was open, for a direct resume. */
    fun toChapter(): MangaChapter = MangaChapter(
        sourceId = sourceId,
        mangaId = mangaId,
        id = chapterId,
        readerSource = readerSource,
        number = chapterNumber,
    )
}

/**
 * Reading progress, stored in the app database.
 *
 * One row per series: reopening a series lands on the chapter the reader was
 * on, and only that chapter remembers which page it stopped on. Rows come back
 * newest first so the continue list and the manga library can both read the
 * same flow.
 */
class MangaProgressStore(
    private val dao: MangaProgressDao,
    /** Called after a save so a sync can mirror the row. */
    private val onSaved: () -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _rows = MutableStateFlow<List<MangaProgress>>(emptyList())
    val rows: StateFlow<List<MangaProgress>> = _rows.asStateFlow()

    init {
        scope.launch {
            dao.observeAll().collect { entities -> _rows.value = entities.map { it.toModel() } }
        }
    }

    fun save(
        chapter: MangaChapter,
        page: Int,
        pageCount: Int,
        title: String,
        coverUrl: String?,
        isAdult: Boolean = false,
        /**
         * True once the reader has reached the last page, which is what makes
         * a chapter read. Saving a page on its own never marks it: opening a
         * chapter is not finishing it.
         */
        read: Boolean = false,
    ) {
        val known = last(chapter.sourceId, chapter.mangaId)?.readChapters.orEmpty()
        val entity = MangaProgressEntity(
            key = key(chapter.sourceId, chapter.mangaId),
            sourceId = chapter.sourceId,
            mangaId = chapter.mangaId,
            chapterId = chapter.id,
            readerSource = chapter.readerSource,
            chapterNumber = chapter.number,
            page = page,
            pageCount = pageCount,
            title = title,
            coverUrl = coverUrl,
            readChapters = (if (read) known + chapter.id else known).joinToString(","),
            isAdult = isAdult,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        scope.launch { dao.upsert(entity) }
        onSaved()
    }

    fun last(sourceId: String, mangaId: String): MangaProgress? =
        _rows.value.firstOrNull { it.sourceId == sourceId && it.mangaId == mangaId }

    /** Page to resume [chapter] on, or 0 when it is not the chapter last read. */
    fun pageFor(chapter: MangaChapter): Int =
        last(chapter.sourceId, chapter.mangaId)
            ?.takeIf { it.chapterId == chapter.id && it.readerSource == chapter.readerSource }
            ?.page
            ?.coerceAtLeast(0)
            ?: 0

    /** Mark one chapter read or unread without touching where the reader is. */
    fun setRead(
        chapter: MangaChapter,
        read: Boolean,
        title: String,
        coverUrl: String?,
        isAdult: Boolean = false,
    ) {
        val current = last(chapter.sourceId, chapter.mangaId)
        val ids = current?.readChapters.orEmpty().toMutableSet()
        if (read) ids += chapter.id else ids -= chapter.id
        scope.launch {
            dao.upsert(
                MangaProgressEntity(
                    key = key(chapter.sourceId, chapter.mangaId),
                    sourceId = chapter.sourceId,
                    mangaId = chapter.mangaId,
                    chapterId = current?.chapterId ?: chapter.id,
                    readerSource = current?.readerSource ?: chapter.readerSource,
                    chapterNumber = current?.chapterNumber ?: chapter.number,
                    page = current?.page ?: 0,
                    pageCount = current?.pageCount ?: 0,
                    title = title,
                    coverUrl = coverUrl,
                    readChapters = ids.joinToString(","),
                    isAdult = isAdult,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
        onSaved()
    }
    /**
     * Marks every chapter up to and including [chapter] read, without moving
     * where the reader is. Chapters with the same or a lower number count.
     */
    fun markReadUpTo(
        chapter: MangaChapter,
        chapters: List<MangaChapter>,
        title: String,
        coverUrl: String?,
        isAdult: Boolean = false,
    ) {
        val current = last(chapter.sourceId, chapter.mangaId)
        val ids = current?.readChapters.orEmpty().toMutableSet()
        chapters.filter { it.number <= chapter.number }.forEach { ids += it.id }
        scope.launch {
            dao.upsert(
                MangaProgressEntity(
                    key = key(chapter.sourceId, chapter.mangaId),
                    sourceId = chapter.sourceId,
                    mangaId = chapter.mangaId,
                    chapterId = current?.chapterId ?: chapter.id,
                    readerSource = current?.readerSource ?: chapter.readerSource,
                    chapterNumber = current?.chapterNumber ?: chapter.number,
                    page = current?.page ?: 0,
                    pageCount = current?.pageCount ?: 0,
                    title = title,
                    coverUrl = coverUrl,
                    readChapters = ids.joinToString(","),
                    isAdult = isAdult,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
        onSaved()
    }

    fun clear(sourceId: String, mangaId: String) {
        scope.launch { dao.delete(key(sourceId, mangaId)) }
    }

    private fun key(sourceId: String, mangaId: String) = "$sourceId:$mangaId"

    private fun MangaProgressEntity.toModel() = MangaProgress(
        sourceId = sourceId,
        mangaId = mangaId,
        chapterId = chapterId,
        readerSource = readerSource,
        chapterNumber = chapterNumber,
        page = page,
        pageCount = pageCount,
        title = title,
        coverUrl = coverUrl,
        readChapters = readChapters.split(',').filter { it.isNotBlank() }.toSet(),
        isAdult = isAdult,
        updatedAtMs = updatedAtEpochMs,
    )
}
