// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

/**
 * Paging state for an endless list (search results, the empty-state browse feed).
 * Immutable and pure: the screen owns one per query+filter, replaces it on a new
 * query or filter, and feeds every fetched page through [append].
 *
 * A failed page never ends the list: it sets [error], which stops automatic
 * loading (no request spam) until the user taps retry and [retry] clears it.
 */
internal data class PagedFeed<T>(
    val items: List<T> = emptyList(),
    /** Last page that was appended (0 = nothing loaded yet). */
    val page: Int = 0,
    /** An empty page came back: every page has been drained. */
    val end: Boolean = false,
    /** The last page request failed. */
    val error: String? = null,
) {
    /** The page number to request next. */
    val nextPage: Int get() = page + 1

    /**
     * Whether a scroll that is [itemsFromEnd] items from the bottom should request
     * the next page. Single-flight: never while [loading], after the end, or while
     * an error is waiting for the user's retry.
     */
    fun shouldLoadMore(loading: Boolean, itemsFromEnd: Int, threshold: Int = LOAD_AHEAD): Boolean =
        !loading && !end && error == null && items.isNotEmpty() && itemsFromEnd <= threshold

    /** Appends [more] (page [pageNumber]) with de-dup by [id]; an empty page ends the feed. */
    fun append(more: List<T>, pageNumber: Int, id: (T) -> Any): PagedFeed<T> {
        val seen = items.mapTo(HashSet()) { id(it) }
        val fresh = more.filter { seen.add(id(it)) }
        return copy(items = items + fresh, page = pageNumber, end = more.isEmpty(), error = null)
    }

    fun failed(message: String): PagedFeed<T> = copy(error = message)

    fun retry(): PagedFeed<T> = copy(error = null)

    companion object {
        const val LOAD_AHEAD = 10
    }
}
