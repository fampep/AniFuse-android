// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentStripDecisionTest {
    @Test
    fun mpegTsIsNeverStrippedEvenWhenTheHostMatches() {
        // anigato serves real TS packets labelled image/png; stripping would
        // corrupt every segment and the player would never decode a frame.
        assertFalse(segmentNeedsStrip(urlSaysStrip = true, looksPng = false, looksTs = true))
        assertFalse(segmentNeedsStrip(urlSaysStrip = false, looksPng = false, looksTs = true))
    }

    @Test
    fun aPngDisguiseIsStillUnwrapped() {
        assertTrue(segmentNeedsStrip(urlSaysStrip = false, looksPng = true, looksTs = false))
        assertTrue(segmentNeedsStrip(urlSaysStrip = true, looksPng = true, looksTs = false))
    }

    @Test
    fun knownStripHostsStillWorkForOpaqueBodies() {
        assertTrue(segmentNeedsStrip(urlSaysStrip = true, looksPng = false, looksTs = false))
    }

    @Test
    fun plainSegmentsOnUnknownHostsAreLeftAlone() {
        assertFalse(segmentNeedsStrip(urlSaysStrip = false, looksPng = false, looksTs = false))
    }
}
