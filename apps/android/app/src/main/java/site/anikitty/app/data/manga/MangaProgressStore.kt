// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Where the reader stopped on one manga. */
data class MangaProgress(
    val sourceId: String,
    val mangaId: String,
    val chapterId: String,
    val readerSource: String,
    val chapterNumber: Double,
    val page: Int,
    val pageCount: Int,
    val updatedAtMs: Long,
)

/**
 * Last chapter and page per manga.
 *
 * Kept per manga rather than per chapter on purpose: reopening a series should
 * land on the chapter the reader was on, and only that chapter remembers which
 * page it stopped on.
 */
class MangaProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _changes = MutableStateFlow(0L)

    /** Bumps on every save so an open page can re-read progress. */
    val changes: StateFlow<Long> = _changes.asStateFlow()

    fun save(chapter: MangaChapter, page: Int, pageCount: Int) {
        val progress = MangaProgress(
            sourceId = chapter.sourceId,
            mangaId = chapter.mangaId,
            chapterId = chapter.id,
            readerSource = chapter.readerSource,
            chapterNumber = chapter.number,
            page = page,
            pageCount = pageCount,
            updatedAtMs = System.currentTimeMillis(),
        )
        prefs.edit()
            .putString(key(chapter.sourceId, chapter.mangaId), encode(progress))
            .apply()
        _changes.value = progress.updatedAtMs
    }

    fun last(sourceId: String, mangaId: String): MangaProgress? =
        decode(prefs.getString(key(sourceId, mangaId), null))

    /** Page to resume [chapter] on, or 0 when it is not the chapter last read. */
    fun pageFor(chapter: MangaChapter): Int =
        last(chapter.sourceId, chapter.mangaId)
            ?.takeIf { it.chapterId == chapter.id && it.readerSource == chapter.readerSource }
            ?.page
            ?.coerceAtLeast(0)
            ?: 0

    fun clear(sourceId: String, mangaId: String) {
        prefs.edit().remove(key(sourceId, mangaId)).apply()
        _changes.value = System.currentTimeMillis()
    }

    private fun key(sourceId: String, mangaId: String) = "$sourceId:$mangaId"

    private fun encode(progress: MangaProgress): String = JSONObject()
        .put("sourceId", progress.sourceId)
        .put("mangaId", progress.mangaId)
        .put("chapterId", progress.chapterId)
        .put("readerSource", progress.readerSource)
        .put("chapterNumber", progress.chapterNumber)
        .put("page", progress.page)
        .put("pageCount", progress.pageCount)
        .put("updatedAtMs", progress.updatedAtMs)
        .toString()

    private fun decode(raw: String?): MangaProgress? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            MangaProgress(
                sourceId = json.optString("sourceId"),
                mangaId = json.optString("mangaId"),
                chapterId = json.optString("chapterId"),
                readerSource = json.optString("readerSource"),
                chapterNumber = json.optDouble("chapterNumber", 0.0),
                page = json.optInt("page", 0),
                pageCount = json.optInt("pageCount", 0),
                updatedAtMs = json.optLong("updatedAtMs", 0L),
            )
        }.getOrNull()
    }

    private companion object {
        const val PREFS = "anikitty_manga_progress"
    }
}
