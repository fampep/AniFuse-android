// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player.gesture

/**
 * Geometry of an ImageReader plane, with no Android types so the guard can be
 * tested off-device.
 *
 * A YUV/ARGB plane is memory-mapped and its bytes are copied by a native
 * `memcpy` inside `Bitmap.copyPixelsFromBuffer`. That copy checks nothing, so
 * the sizes have to be right here: a short plane reads past the mapping and
 * the process dies with SIGSEGV inside `Bitmap_copyPixelsFromBuffer`.
 */
internal object PreviewFrameGeometry {
    /**
     * Padded width and byte count for an ARGB_8888 plane, or null when the
     * plane cannot describe a bitmap.
     */
    fun of(width: Int, height: Int, rowStride: Int, pixelStride: Int): Pair<Int, Int>? {
        if (width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0) return null
        val rowPadding = rowStride - pixelStride * width
        if (rowPadding < 0) return null
        val paddedWidth = width + rowPadding / pixelStride
        val needed = paddedWidth.toLong() * height * 4L
        if (needed <= 0L || needed > Int.MAX_VALUE.toLong()) return null
        return paddedWidth to needed.toInt()
    }

    /** True when the whole padded frame fits inside the plane. */
    fun fits(capacity: Int, remaining: Int, needed: Int): Boolean =
        needed > 0 && capacity >= needed && remaining >= needed
}
