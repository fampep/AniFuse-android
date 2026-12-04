// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminModelsTest {
    @Test
    fun formatsBytesAndUptime() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 MB", formatBytes(1024L * 1024 * 3 / 2))
        assertEquals("200 GB", formatBytes(200L * 1024 * 1024 * 1024))
        assertEquals("40s", formatUptime(40))
        assertEquals("2m", formatUptime(125))
        assertEquals("2h 5m", formatUptime(2 * 3600 + 300))
        assertEquals("3d 4h", formatUptime(3 * 86_400 + 4 * 3600))
    }

    @Test
    fun standingReadsBanAndTimeout() {
        val s = parseStanding(
            JSONObject().put("staff_role", "moderator").put(
                "standing",
                JSONObject().put("banned", false).put("timeout_until", "2026-12-05T10:00:00Z")
                    .put("warnings", JSONArray().put(JSONObject().put("id", 3).put("kind", "warn").put("reason", "spam"))),
            ),
        )
        assertFalse(s.banned)
        assertEquals("2026-12-05T10:00:00Z", s.timeoutUntil)
        assertEquals("spam", s.warnings.single().reason)
        assertEquals("moderator", s.staffRole)
        val clear = parseStanding(JSONObject())
        assertFalse(clear.banned)
        assertNull(clear.timeoutUntil)
        assertTrue(clear.warnings.isEmpty())
    }

    @Test
    fun adminUserKeepsOnlyMaskedEmail() {
        val u = parseAdminUser(
            JSONObject().put("id", 7).put("username", "neo").put("email_masked", "n***@e***.com")
                .put("email", "neo@example.com").put("level", 12).put("staff_role", "admin"),
        )
        assertEquals("n***@e***.com", u.emailMasked)
        assertEquals(12, u.level)
        assertEquals("admin", u.staffRole)
        assertEquals("***", parseAdminUser(JSONObject().put("id", 1)).emailMasked)
    }

    @Test
    fun parsesOverviewAndAudit() {
        val o = parseAdminOverview(
            JSONObject()
                .put("db", JSONObject().put("users_total", 5).put("tables", JSONArray().put(JSONObject().put("name", "users").put("rows", 5).put("bytes", 8192))))
                .put("api", JSONObject().put("per_minute", JSONArray().put(JSONObject().put("requests", 9).put("errors", 1))))
                .put("system", JSONObject().put("goroutines", 12)),
        )
        assertEquals("users", o.tables.single().name)
        assertEquals(9L to 1L, o.perMinute.single())
        assertTrue(o.errors.isEmpty())
        val audit = parseAuditList(
            JSONObject().put("entries", JSONArray().put(JSONObject().put("id", 1).put("actor", "fampep").put("action", "ban").put("detail", JSONObject().put("reason", "spam")))),
        )
        assertEquals("reason: spam", audit.single().detail)
    }
}
