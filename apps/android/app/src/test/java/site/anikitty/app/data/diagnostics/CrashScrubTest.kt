// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashScrubTest {
    @Test
    fun streamUrlsCollapseToTheirHost() {
        val out = CrashScrub.text("Source error https://cdn.example.net/hls/abc/master.m3u8?token=s3cr3t")!!
        assertEquals("Source error https://cdn.example.net/…", out)
    }

    @Test
    fun tokensBearerAndEmailAreMasked() {
        val out = CrashScrub.text("auth=xyz123 Bearer abcdefghijklmnop lukas@example.com")!!
        assertFalse(out.contains("xyz123"))
        assertFalse(out.contains("abcdefghijklmnop"))
        assertFalse(out.contains("lukas@example.com"))
        assertNull(CrashScrub.text(null))
    }

    @Test
    fun httpAndMediaBreadcrumbsAreDropped() {
        assertTrue(CrashScrub.dropsBreadcrumb("http", null))
        assertTrue(CrashScrub.dropsBreadcrumb(null, "http"))
        assertTrue(CrashScrub.dropsBreadcrumb("media.player", null))
        assertFalse(CrashScrub.dropsBreadcrumb("ui.click", "user"))
    }
}
