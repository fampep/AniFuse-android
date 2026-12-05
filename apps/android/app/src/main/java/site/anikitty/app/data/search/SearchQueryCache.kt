// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

/**
 * Query results kept in memory, keyed on the normalized text plus a filter key.
 *
 * - Fresh for [ttlMs]; usable as "stale" (shown, then refreshed) up to [staleMs].
 * - LRU, [maxEntries] at most.
 * - [narrow]: a longer query can be answered from a shorter one that came back
 *   complete (fewer hits than a page), and a prefix that matched nothing means
 *   the longer query matches nothing too.
 *
 * Pure, unit-tested. Thread-safe.
 */
internal class SearchQueryCache<T>(
    private val maxEntries: Int = 64,
    private val ttlMs: Long = 10 * 60_000L,
    private val staleMs: Long = 24 * 60 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class Entry<T>(val query: String, val filterKey: String, val items: List<T>, val complete: Boolean, val at: Long)
    data class Hit<T>(val items: List<T>, val stale: Boolean, val ageMs: Long)

    private val map = object : LinkedHashMap<String, Entry<T>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry<T>>?): Boolean = size > maxEntries
    }

    private fun key(query: String, filterKey: String) = SearchText.normalize(query) + "\u0001" + filterKey

    @Synchronized fun get(query: String, filterKey: String = ""): Hit<T>? {
        val entry = map[key(query, filterKey)] ?: return null
        val age = clock() - entry.at
        if (age > staleMs) {
            map.remove(key(query, filterKey))
            return null
        }
        return Hit(entry.items, stale = age > ttlMs, ageMs = age)
    }

    @Synchronized fun put(query: String, filterKey: String = "", items: List<T>, complete: Boolean) {
        val q = SearchText.normalize(query)
        map[key(query, filterKey)] = Entry(q, filterKey, items, complete, clock())
    }

    /**
     * Results for [query] derived from the longest fresh, complete cached prefix
     * with the same [filterKey], filtered by [matches]. Null when no such prefix.
     */
    @Synchronized fun narrow(query: String, filterKey: String = "", matches: (T, String) -> Boolean): List<T>? {
        val q = SearchText.normalize(query)
        if (q.isEmpty()) return null
        val now = clock()
        val base = map.values
            .filter { it.filterKey == filterKey && it.complete && it.query.isNotEmpty() && it.query != q && q.startsWith(it.query) && now - it.at <= ttlMs }
            .maxByOrNull { it.query.length }
            ?: return null
        if (base.items.isEmpty()) return emptyList()
        return base.items.filter { matches(it, q) }
    }

    @Synchronized fun clear() = map.clear()

    @Synchronized fun size(): Int = map.size
}
