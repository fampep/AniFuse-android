// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DidYouMeanTest {
    private val titles = listOf("Lanterns of the Pale Tide", "Lantern Street", "Paper Lantern", "Kite Run")

    @Test
    fun fixesASmallTypo() {
        assertEquals("lantern", didYouMean("lantrn", titles))
        assertEquals("lantern", didYouMean("latnern", titles))
    }

    @Test
    fun noSuggestionForCorrectOrFarOffWords() {
        assertNull(didYouMean("lantern", titles))
        assertNull(didYouMean("zzzzzz", titles))
        assertNull(didYouMean("ab", titles))
    }

    @Test
    fun fixesEachWordOfAPhrase() {
        assertEquals("paper lantern", didYouMean("papr lantern", titles))
        assertNull(didYouMean("paper lantern", titles))
    }

    @Test
    fun editDistanceCountsSwapsOnce() {
        assertEquals(1, editDistance("ab", "ba"))
        assertEquals(2, editDistance("kitten", "sittin"))
        assertEquals(3, editDistance("abc", "xyzabc", cap = 2))
    }
}
