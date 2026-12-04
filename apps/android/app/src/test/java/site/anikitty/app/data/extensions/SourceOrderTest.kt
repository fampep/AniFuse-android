// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SourceOrderTest {
    @Test
    fun noSavedOrderKeepsCurrentImplicitOrder() {
        assertEquals(listOf("a", "b", "c"), mergeSourceOrder(emptyList(), listOf("a", "b", "c")))
    }

    @Test
    fun savedRankWinsAndNewSourcesGoToTheEnd() {
        val merged = mergeSourceOrder(listOf("c", "a"), listOf("a", "b", "c", "d"))
        assertEquals(listOf("c", "a", "b", "d"), merged)
    }

    @Test
    fun removedSourcesAreDropped() {
        assertEquals(listOf("b", "a"), mergeSourceOrder(listOf("b", "gone", "a"), listOf("a", "b")))
    }

    @Test
    fun duplicatesCollapse() {
        assertEquals(listOf("a", "b"), mergeSourceOrder(listOf("a", "a", "b"), listOf("a", "b", "b")))
    }

    @Test
    fun applyOrderIsStableAndUnrankedTrail() {
        val items = listOf("a", "b", "c", "d", "e")
        val out = applySourceOrder(items, listOf("d", "b")) { it }
        assertEquals(listOf("d", "b", "a", "c", "e"), out)
    }

    @Test
    fun applyOrderWithEmptyOrderReturnsSameList() {
        val items = listOf("a", "b")
        assertSame(items, applySourceOrder(items, emptyList()) { it })
    }

    @Test
    fun moveDownAndUp() {
        val list = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), moveSource(list, 0, 2))
        assertEquals(listOf("a", "d", "b", "c"), moveSource(list, 3, 1))
    }

    @Test
    fun moveClampsAndNoOpKeepsInstance() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "c", "a"), moveSource(list, 0, 99))
        assertSame(list, moveSource(list, 1, 1))
        assertSame(list, moveSource(list, 7, 0))
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val order = listOf("x", "y z", "q")
        assertEquals(order, decodeSourceOrder(encodeSourceOrder(order)))
        assertEquals(emptyList<String>(), decodeSourceOrder(null))
        assertEquals(listOf("a", "b"), decodeSourceOrder("a\n\n b \na"))
    }
}
