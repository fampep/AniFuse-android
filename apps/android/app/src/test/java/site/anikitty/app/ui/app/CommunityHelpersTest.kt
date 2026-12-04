// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.account.SanctionDto
import site.anikitty.app.data.account.StandingDto

class CommunityHelpersTest {
    private fun standing(banned: Boolean = false, until: String? = null, warnings: List<SanctionDto> = emptyList()) =
        StandingDto(banned, if (banned) "spam" else null, until, if (until != null) "flood" else null, warnings, null)

    private fun warn(id: Long, seen: Boolean) = SanctionDto(id, "warn", "be kind", null, "", null, null, seen)

    @Test
    fun goodStandingSaysNothing() {
        assertTrue(standingLines(standing()).isEmpty())
        assertTrue(standingLines(standing(warnings = listOf(warn(1, seen = true)))).isEmpty())
    }

    @Test
    fun banWinsOverTimeoutAndUnseenWarningsShow() {
        val lines = standingLines(standing(banned = true, until = "2026-12-05T10:00:00Z", warnings = listOf(warn(1, false), warn(2, true))))
        assertEquals(2, lines.size)
        assertEquals("Reason: spam", lines[0].second)
        assertEquals("be kind", lines[1].second)
        val timeout = standingLines(standing(until = "2026-12-05T10:00:00Z"))
        assertEquals("Timed out until 2026-12-05 10:00 UTC", timeout.single().first)
    }

    @Test
    fun mentionsMatchPrefixCaseInsensitively() {
        val names = listOf("Parsley", "parker", "Neo", "PARSLEY", "me")
        assertEquals(listOf("Parsley", "parker"), mentionCandidates("hi @par", names, self = "me"))
        assertEquals(emptyList<String>(), mentionCandidates("hi par", names, self = null))
        assertEquals(emptyList<String>(), mentionCandidates("@neo", names, self = null))
        assertEquals(listOf("Neo"), mentionCandidates("@", names, self = "me").filter { it == "Neo" })
        assertEquals("hi @parker ", applyMention("hi @par", "parker"))
    }
}
