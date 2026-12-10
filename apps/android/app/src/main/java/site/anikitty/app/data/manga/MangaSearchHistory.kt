// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * The last few manga searches, newest first.
 *
 * A search the reader runs again and again should not have to be typed again:
 * the manga page lists these under the search field while it is empty, a tap
 * runs the same search, and one control clears the lot.
 *
 * Only the typed text is kept — never a title and never a result — so nothing
 * here can show a series the 18+ switch is hiding.
 */
class MangaSearchHistory(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _queries = MutableStateFlow(decode(prefs.getString(KEY_QUERIES, null)))

    /** Recent searches, newest first, never longer than [MAX_QUERIES]. */
    val queries: StateFlow<List<String>> = _queries.asStateFlow()

    /**
     * Moves [query] to the top of the list. A blank query is ignored, and the
     * same search typed with different capitals is the same search, so it is
     * moved rather than added twice.
     */
    fun record(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val current = _queries.value
        if (current.firstOrNull()?.equals(clean, ignoreCase = true) == true) return
        val next = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) })
            .take(MAX_QUERIES)
        _queries.value = next
        prefs.edit().putString(KEY_QUERIES, encode(next)).apply()
    }

    /** Drops every remembered search. */
    fun clear() {
        if (_queries.value.isEmpty()) return
        _queries.value = emptyList()
        prefs.edit().remove(KEY_QUERIES).apply()
    }

    private fun encode(queries: List<String>): String = JSONArray(queries).toString()

    private fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length())
                .mapNotNull { array.opt(it) as? String }
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_QUERIES)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFS = "anikitty_manga_searches"
        const val KEY_QUERIES = "queries"

        /** How many searches are kept; the oldest fall off the end. */
        const val MAX_QUERIES = 8
    }
}
