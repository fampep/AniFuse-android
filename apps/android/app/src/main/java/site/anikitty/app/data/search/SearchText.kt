// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import java.text.Normalizer
import java.util.Locale

/**
 * Text helpers shared by the local index, the merge and the query cache.
 * Pure, unit-tested.
 */
internal object SearchText {
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** Lower case, accents stripped, punctuation folded to single spaces. */
    fun normalize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val folded = Normalizer.normalize(raw, Normalizer.Form.NFD).replace(marks, "")
        return folded.lowercase(Locale.ROOT).replace(separators, " ").trim()
    }

    /** How well [query] matches one already-normalized [candidate]; lower is better, null = no match. */
    fun tier(candidate: String, query: String): Int? {
        if (query.isEmpty() || candidate.isEmpty()) return null
        if (candidate == query) return EXACT
        if (candidate.startsWith(query)) return PREFIX
        val words = query.split(' ').filter { it.isNotEmpty() }
        val tokens = candidate.split(' ')
        if (words.all { w -> tokens.any { it.startsWith(w) } }) return WORD_START
        if (candidate.contains(query)) return CONTAINS
        return null
    }

    /** Best tier over several normalized candidates. */
    fun bestTier(candidates: List<String>, query: String): Int? =
        candidates.mapNotNull { tier(it, query) }.minOrNull()

    const val EXACT = 0
    const val PREFIX = 1
    const val WORD_START = 2
    const val CONTAINS = 3
    /** Remote hits that do not contain the typed words (alt titles, synonyms we do not have). */
    const val REMOTE_ONLY = 4
}
