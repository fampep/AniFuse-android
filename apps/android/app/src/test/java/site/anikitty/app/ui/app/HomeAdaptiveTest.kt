// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAdaptiveTest {
    @Test
    fun phoneStaysCompact() {
        val phone = homeAdaptiveFor(411.dp)
        assertFalse(phone.wide)
        // Spec: just under four posters and three Continue cards across.
        org.junit.Assert.assertTrue(phone.posterWidth in 80.dp..120.dp)
        assertEquals(3, phone.continueColumns)
        assertEquals(12.dp, phone.gutter)
        assertEquals(8, phone.shelfTake)
    }

    @Test
    fun tabletGrowsStageAndRails() {
        val tablet = homeAdaptiveFor(800.dp)
        assertTrue(tablet.wide)
        assertFalse(tablet.expanded)
        assertEquals(148.dp, tablet.posterWidth)
        assertEquals(320.dp, tablet.miruroSideWidth)
        assertEquals(3, tablet.continueColumns)
        assertEquals(14, tablet.shelfTake)
    }

    @Test
    fun largeTabletCapsContentWidth() {
        val large = homeAdaptiveFor(1200.dp)
        assertTrue(large.expanded)
        assertEquals(1280.dp, large.contentMaxWidth)
        assertEquals(168.dp, large.posterWidth)
        assertEquals(4, large.continueColumns)
        assertEquals(24, large.shelfTake)
    }
}
