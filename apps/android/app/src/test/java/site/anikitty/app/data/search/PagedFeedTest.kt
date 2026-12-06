// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PagedFeedTest {
    private val id: (Int) -> Any = { it }

    @Test fun appendKeepsOrderAndDropsDuplicates() {
        val feed = PagedFeed<Int>().append(listOf(1, 2, 3), 1, id).append(listOf(3, 4, 2, 5), 2, id)
        assertEquals(listOf(1, 2, 3, 4, 5), feed.items)
        assertEquals(2, feed.page)
        assertEquals(3, feed.nextPage)
        assertFalse(feed.end)
    }

    @Test fun anEmptyPageEndsTheFeedButAShortOneDoesNot() {
        val short = PagedFeed<Int>().append(listOf(1), 1, id)
        assertFalse(short.end)
        assertTrue(short.append(emptyList(), 2, id).end)
    }

    @Test fun aPageOfOnlyDuplicatesDoesNotEndTheFeed() {
        val feed = PagedFeed<Int>().append(listOf(1, 2), 1, id).append(listOf(2, 1), 2, id)
        assertFalse(feed.end)
        assertEquals(listOf(1, 2), feed.items)
        assertEquals(3, feed.nextPage)
    }

    @Test fun loadsMoreOnlyNearTheEnd() {
        val feed = PagedFeed<Int>().append((1..20).toList(), 1, id)
        assertFalse(feed.shouldLoadMore(loading = false, itemsFromEnd = 12))
        assertTrue(feed.shouldLoadMore(loading = false, itemsFromEnd = 6))
        assertTrue(feed.shouldLoadMore(loading = false, itemsFromEnd = 0))
    }

    @Test fun singleFlightAndNothingToLoadYet() {
        val feed = PagedFeed<Int>().append((1..20).toList(), 1, id)
        assertFalse(feed.shouldLoadMore(loading = true, itemsFromEnd = 0))
        assertFalse(PagedFeed<Int>().shouldLoadMore(loading = false, itemsFromEnd = 0))
    }

    @Test fun errorPausesPagingUntilRetry() {
        val feed = PagedFeed<Int>().append((1..20).toList(), 1, id).failed("offline")
        assertEquals("offline", feed.error)
        assertFalse(feed.shouldLoadMore(loading = false, itemsFromEnd = 0))
        assertEquals(20, feed.items.size)
        val retried = feed.retry()
        assertNull(retried.error)
        assertTrue(retried.shouldLoadMore(loading = false, itemsFromEnd = 0))
        assertEquals(2, retried.nextPage)
    }

    @Test fun endedFeedNeverLoadsAgain() {
        val feed = PagedFeed<Int>().append(listOf(1, 2), 1, id).append(emptyList(), 2, id)
        assertFalse(feed.shouldLoadMore(loading = false, itemsFromEnd = 0))
    }
}
