// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import site.anikitty.app.ui.app.crashReportTime
import java.time.ZoneId

class CrashReportSummaryTest {
    @Test
    fun roundTripsWithoutDeviceModel() {
        val s = CrashReportSummary(1_733_300_000_000, "IllegalStateException", "boom", "site.anikitty.app.Foo.bar", "1.2.20b10+1", null)
        val back = CrashReportSummary.fromJson(s.toJson())
        assertEquals(s, back)
        assertNull(back!!.deviceModel)
    }

    @Test
    fun brokenJsonIsIgnored() {
        assertNull(CrashReportSummary.fromJson("{not json"))
    }

    @Test
    fun timeIsLocal() {
        assertEquals("4 Dec, 09:13", crashReportTime(1_733_300_000_000, ZoneId.of("Europe/Copenhagen"), java.util.Locale.ENGLISH))
    }
}
