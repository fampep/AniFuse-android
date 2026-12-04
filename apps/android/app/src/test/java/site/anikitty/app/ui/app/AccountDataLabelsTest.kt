// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AccountDataLabelsTest {
    private val cph = ZoneId.of("Europe/Copenhagen")

    @Test
    fun backupTimesAreRelativeDays() {
        val today = LocalDate.of(2026, 12, 4)
        assertEquals("Today 04:30", backupTimeLabel(Instant.parse("2026-12-04T03:30:00Z"), cph, today))
        assertEquals("Yesterday 04:30", backupTimeLabel(Instant.parse("2026-12-03T03:30:00Z"), cph, today))
    }

    @Test
    fun offsiteNotSetUpIsNeutral() {
        assertEquals("Not set up", offsiteLabel("not_configured", null, cph))
        assertEquals("Proton Drive · last sync failed", offsiteLabel("failed", null, cph))
        assertEquals(true, offsiteLabel("ok", Instant.now(), cph).startsWith("Proton Drive · Today"))
    }
}
