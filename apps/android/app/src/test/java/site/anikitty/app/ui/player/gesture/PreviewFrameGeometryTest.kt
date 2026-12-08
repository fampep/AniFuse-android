// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The guard that keeps a scrub preview from segfaulting the process: a plane
 * whose padded frame does not fit must never reach the bitmap copy.
 */
class PreviewFrameGeometryTest {
    @Test
    fun tightPlaneIsOneFrame() {
        val geometry = PreviewFrameGeometry.of(width = 1920, height = 1080, rowStride = 7680, pixelStride = 4)
        assertEquals(1920, geometry?.first)
        assertEquals(1920 * 1080 * 4, geometry?.second)
    }

    @Test
    fun paddedRowsWidenTheFrame() {
        // 64 bytes of row padding with a 4-byte pixel: 16 extra pixels per row.
        val geometry = PreviewFrameGeometry.of(width = 1920, height = 1080, rowStride = 7744, pixelStride = 4)
        assertEquals(1936, geometry?.first)
        assertEquals(1936 * 1080 * 4, geometry?.second)
    }

    @Test
    fun impossibleGeometryIsRejected() {
        assertNull(PreviewFrameGeometry.of(0, 1080, 7680, 4))
        assertNull(PreviewFrameGeometry.of(1920, 1080, 0, 4))
        assertNull(PreviewFrameGeometry.of(1920, 1080, 7680, 0))
        // A stride narrower than the row itself cannot be padded into one.
        assertNull(PreviewFrameGeometry.of(1920, 1080, 1000, 4))
    }

    @Test
    fun shortPlaneIsRejected() {
        val needed = 1920 * 1080 * 4
        assertTrue(PreviewFrameGeometry.fits(needed, needed, needed))
        assertFalse(PreviewFrameGeometry.fits(needed - 1, needed, needed))
        assertFalse(PreviewFrameGeometry.fits(needed, needed - 1, needed))
        assertFalse(PreviewFrameGeometry.fits(needed, needed, 0))
    }

    @Test
    fun tightPlaneGivesItsExactByteCount() {
        assertEquals(1920 * 1080 * 4, PreviewFrameGeometry.tightFrameBytes(1920, 1080, 7680, 4))
    }

    @Test
    fun paddedPlaneIsNotCopied() {
        // 64 bytes of row padding: the engine refuses rather than guess a mapping.
        assertNull(PreviewFrameGeometry.tightFrameBytes(1920, 1080, 7744, 4))
        assertNull(PreviewFrameGeometry.tightFrameBytes(1920, 1080, 1000, 4))
    }
}
