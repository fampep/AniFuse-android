// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * "This series has chapters you have not seen."
 *
 * The library only knows what the reader has read; it has no idea what the
 * source has published since. This store asks the source for the chapter list
 * of every series being read and compares it with the list it saw last time.
 * Whatever appeared in between is a new chapter, and the library row says so
 * until the reader opens the series and looks at the list.
 *
 * The first look at a series is only a baseline: everything the source lists
 * today counts as seen, so a series that has been sitting in the library for a
 * year never opens with hundreds of "new" chapters.
 *
 * Every fetch goes through [runCatchingCancellable], so closing the manga tab
 * cancels the check instead of letting it write stale counts afterwards.
 */
class MangaUpdates(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _newChapters = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Chapters that appeared since the last look, by `<sourceId>:<mangaId>`. */
    val newChapters: StateFlow<Map<String, Int>> = _newChapters.asStateFlow()

    private val _checking = MutableStateFlow(false)

    /** True while a check is running, so a second tab open never doubles it. */
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    /** How many unseen chapters [sourceId]/[mangaId] has right now. */
    fun newFor(sourceId: String, mangaId: String): Int = _newChapters.value[key(sourceId, mangaId)] ?: 0

    /**
     * Asks every source behind [rows] for its chapter list and counts what is
     * new. [sourceOf] hands back the source to ask, or null when it is off.
     *
     * [rows] must already have 18+ series taken out: read them from
     * `MangaCatalog.visibleProgress`, never from the raw progress rows.
     */
    suspend fun check(rows: List<MangaProgress>, sourceOf: (String) -> MangaSource?) {
        if (_checking.value) return
        _checking.value = true
        try {
            val counts = _newChapters.value.toMutableMap()
            // A series that left the library takes its marker with it.
            val live = rows.map { key(it.sourceId, it.mangaId) }.toSet()
            if (counts.keys.retainAll(live)) _newChapters.value = counts.toMap()

            for (row in rows.take(MAX_SERIES)) {
                val source = sourceOf(row.sourceId) ?: continue
                val chapters = runCatchingCancellable { source.chapters(row.mangaId) }.getOrNull()
                    ?: continue
                val id = key(row.sourceId, row.mangaId)
                val known = knownIds(id)
                if (known == null) {
                    // First look: this list is the baseline, nothing is new yet.
                    rememberIds(id, chapters)
                    counts.remove(id)
                } else {
                    // A chapter the reader has already finished is not news,
                    // even when the snapshot predates it.
                    val fresh = chapters.count { it.id !in known && it.id !in row.readChapters }
                    if (fresh > 0) counts[id] = fresh else counts.remove(id)
                }
                _newChapters.value = counts.toMap()
            }
        } finally {
            _checking.value = false
        }
    }

    /**
     * The reader has looked at this series' chapter list: everything the source
     * lists now counts as seen and the marker goes away.
     */
    fun markSeen(sourceId: String, mangaId: String, chapters: List<MangaChapter>) {
        val id = key(sourceId, mangaId)
        rememberIds(id, chapters)
        if (id in _newChapters.value) _newChapters.value = _newChapters.value - id
    }

    /** Drops what is remembered about a series that left the library. */
    fun forget(sourceId: String, mangaId: String) {
        val id = key(sourceId, mangaId)
        prefs.edit().remove(SEEN_PREFIX + id).apply()
        if (id in _newChapters.value) _newChapters.value = _newChapters.value - id
    }

    private fun knownIds(id: String): Set<String>? {
        val raw = prefs.getString(SEEN_PREFIX + id, null) ?: return null
        return raw.split(',').filter { it.isNotBlank() }.toSet()
    }

    private fun rememberIds(id: String, chapters: List<MangaChapter>) {
        val ids = chapters.map { it.id }.filter { it.isNotBlank() }.distinct()
        prefs.edit().putString(SEEN_PREFIX + id, ids.joinToString(",")).apply()
    }

    private fun key(sourceId: String, mangaId: String) = "$sourceId:$mangaId"

    private companion object {
        const val PREFS = "anikitty_manga_updates"
        const val SEEN_PREFIX = "seen_"

        /**
         * How many series one check asks about, newest first. A library far
         * larger than this would otherwise fire a request per series every
         * time the manga tab opens.
         */
        const val MAX_SERIES = 24
    }
}
