// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

/**
 * "Did you mean" for a search with no results: the closest word from titles
 * the app knows (library, shelves, recent searches). Only offered when the
 * typo is small (edit distance 1 for short words, 2 for 6+ letters).
 * Pure, unit-tested.
 */
internal fun didYouMean(query: String, candidates: List<String>): String? {
    val q = SearchText.normalize(query)
    if (q.length < 3 || q.contains(' ')) return didYouMeanPhrase(q, candidates)
    val limit = if (q.length >= 6) 2 else 1
    var best: String? = null
    var bestDistance = Int.MAX_VALUE
    var bestCount = 0
    val counts = HashMap<String, Int>()
    for (candidate in candidates) {
        for (word in SearchText.normalize(candidate).split(' ')) {
            if (word.length < 3) continue
            counts[word] = (counts[word] ?: 0) + 1
        }
    }
    for ((word, count) in counts) {
        if (word == q) return null
        if (kotlin.math.abs(word.length - q.length) > limit) continue
        val d = editDistance(q, word, limit)
        if (d > limit) continue
        if (d < bestDistance || (d == bestDistance && count > bestCount)) {
            best = word
            bestDistance = d
            bestCount = count
        }
    }
    return best
}

/** Multi-word queries: fix each word on its own; null unless at least one word changed. */
private fun didYouMeanPhrase(q: String, candidates: List<String>): String? {
    val words = q.split(' ').filter { it.isNotEmpty() }
    if (words.size < 2) return null
    var changed = false
    val fixed = words.map { word ->
        if (word.length < 3) word else didYouMean(word, candidates)?.also { changed = true } ?: word
    }
    return if (changed) fixed.joinToString(" ") else null
}

/** Damerau-Levenshtein (adjacent swaps count 1), stopping early past [cap]. */
internal fun editDistance(a: String, b: String, cap: Int = Int.MAX_VALUE): Int {
    val n = a.length
    val m = b.length
    if (kotlin.math.abs(n - m) > cap) return cap + 1
    val d = Array(n + 1) { IntArray(m + 1) }
    for (i in 0..n) d[i][0] = i
    for (j in 0..m) d[0][j] = j
    for (i in 1..n) {
        var rowMin = Int.MAX_VALUE
        for (j in 1..m) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var v = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, d[i - 2][j - 2] + 1)
            d[i][j] = v
            if (v < rowMin) rowMin = v
        }
        if (rowMin > cap) return cap + 1
    }
    return d[n][m]
}
