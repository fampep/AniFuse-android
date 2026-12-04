// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class BackupStatusTest {
    @Test
    fun parsesServerSummary() {
        val json = JSONObject(
            """{"health":"healthy","last_backup_at":"2026-12-04T03:30:00Z","last_backup_bytes":1162804,
            "last_run_at":"2026-12-04T03:30:01Z","last_run_ok":true,"retention_days":14,"kept":7,
            "storage":"server","storage_label":"Stored on server",
            "offsite":{"provider":"proton_drive","state":"ok","last_sync":"2026-12-04T04:00:00Z"},
            "daily":[{"date":"2026-12-03","bytes":1100000},{"date":"2026-12-04","bytes":1162804}],
            "disk_free_percent":79,"checked_at":"2026-12-04T12:00:00Z"}""",
        )
        val s = parseBackupStatus(json)
        assertEquals("healthy", s.health)
        assertEquals(Instant.parse("2026-12-04T03:30:00Z"), s.lastBackupAt)
        assertEquals(true, s.lastRunOk)
        assertEquals(14, s.retentionDays)
        assertEquals(7, s.kept)
        assertEquals("Stored on server", s.storageLabel)
        assertEquals(listOf("2026-12-03" to 1_100_000L, "2026-12-04" to 1_162_804L), s.daily)
        assertEquals(79, s.diskFreePercent)
        assertEquals("ok", s.offsiteState)
        assertEquals(Instant.parse("2026-12-04T04:00:00Z"), s.offsiteLastSync)
    }

    @Test
    fun legacyOffsiteFlagMeansNotSetUp() {
        val s = parseBackupStatus(JSONObject("""{"health":"healthy","offsite":false}"""))
        assertEquals("not_configured", s.offsiteState)
        assertNull(s.offsiteLastSync)
    }

    @Test
    fun unknownWhenEmpty() {
        val s = parseBackupStatus(JSONObject("""{"health":"unknown","last_backup_at":null,"last_run_ok":null,"daily":[],"disk_free_percent":null}"""))
        assertEquals("unknown", s.health)
        assertNull(s.lastBackupAt)
        assertNull(s.lastRunOk)
        assertNull(s.diskFreePercent)
    }

    @Test
    fun formatsBytes() {
        assertEquals("1.2 MB", formatBytes(1_162_804))
        assertEquals("880 KB", formatBytes(880_400))
        assertEquals("12 B", formatBytes(12))
    }
}
