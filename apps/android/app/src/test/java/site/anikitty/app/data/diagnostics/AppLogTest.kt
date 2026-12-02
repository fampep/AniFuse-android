// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AppLogTest {
    @Before
    fun clearLog() {
        AppLog.clear()
    }

    @Test
    fun secretsAndEmailsNeverReachTheLog() {
        val text = redactLogText(
            "login alex@example.com token=abc123 Authorization: Bearer sk_live_EXAMPLEKEY",
        )
        assertFalse(text.contains("alex@example.com"))
        assertFalse(text.contains("abc123"))
        assertTrue(text.contains("<email>"))
        assertTrue(text.contains("<redacted>"))
    }

    @Test
    fun longOpaqueValuesAreReplaced() {
        val token = "A".repeat(48)
        assertEquals("cookie <token>", redactLogText("cookie $token"))
    }

    @Test
    fun snapshotKeepsTheNewestEntries() {
        AppLog.info(LogCategory.SOURCES, "first")
        AppLog.warn(LogCategory.UPDATES, "second")
        AppLog.error(LogCategory.CRASH, "third")

        val entries = AppLog.snapshot()
        assertEquals(3, entries.size)
        assertEquals("first", entries.first().message)
        assertEquals(LogLevel.Error, entries.last().level)
        assertEquals(LogCategory.CRASH, entries.last().category)
    }

    @Test
    fun theBufferIsBounded() {
        repeat(AppLog.MAX + 25) { index ->
            AppLog.info(LogCategory.APP, "event $index")
        }
        val entries = AppLog.snapshot()
        assertEquals(AppLog.MAX, entries.size)
        assertEquals("event 25", entries.first().message)
    }
}
