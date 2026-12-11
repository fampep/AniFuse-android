// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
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

    @Test
    fun aShortImageHeaderIsNotTheMegaPlayStrip() {
        val playlist = byteArrayOf(
            0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
            0x0D, 0x0A, 0x1A, 0x0A,
            '#'.code.toByte(), 'E'.code.toByte(), 'X'.code.toByte(), 'T'.code.toByte(),
            'M'.code.toByte(), '3'.code.toByte(), 'U'.code.toByte(), '\n'.code.toByte(),
        )
        assertEquals(8, imageDisguiseCut(playlist, playlist.size))
        val segment = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10,
            'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(),
            0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x18,
            's'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
        )
        assertEquals(20, imageDisguiseCut(segment, segment.size))
        val megaPlay = byteArrayOf(
            0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
            0x0D, 0x0A, 0x1A, 0x0A,
            'I'.code.toByte(), 'H'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte(),
        )
        assertEquals(0, imageDisguiseCut(megaPlay, megaPlay.size))
    }
}
