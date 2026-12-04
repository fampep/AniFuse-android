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

    @Test
    fun singleLatestOffsiteCopyIsDescribed() {
        val s = site.anikitty.app.data.account.parseBackupStatus(
            org.json.JSONObject(
                """{"health":"healthy","offsite":{"provider":"proton_drive_cli","state":"ok","last_sync":"2026-12-04T04:00:00Z",
                "retention_policy":"single_latest","remote_count":1,"remote_name":"anifuse-20261204.tar.age","remote_bytes":1200000}}""",
            ),
        )
        assertEquals("single_latest", s.offsiteRetentionPolicy)
        assertEquals("anifuse-20261204.tar.age · 1.2 MB", offsiteCopyLabel(s))
        val none = site.anikitty.app.data.account.parseBackupStatus(org.json.JSONObject("""{"offsite":{"state":"not_configured"}}"""))
        assertEquals(null, offsiteCopyLabel(none))
    }
}
