// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test
import site.anikitty.app.data.local.WatchHistoryEntity

class Round7SettingsTest {
    @Test
    fun rootIsProfileOnPhoneAndHubElsewhere() {
        assertEquals("profile", settingsRoot(splitProfile = true))
        assertEquals("hub", settingsRoot(splitProfile = false))
    }

    @Test
    fun backRetracesTheWayIn() {
        var trail = ""
        trail = settingsPush(trail, "profile")
        trail = settingsPush(trail, "hub")
        trail = settingsPush(trail, "anifuseaccount")
        // Now on "security", opened from the account page.
        val (first, afterFirst) = settingsPop(trail, "profile")
        assertEquals("anifuseaccount", first)
        val (second, afterSecond) = settingsPop(afterFirst, "profile")
        assertEquals("hub", second)
        val (third, afterThird) = settingsPop(afterSecond, "profile")
        assertEquals("profile", third)
        assertEquals("", afterThird)
    }

    @Test
    fun emptyTrailFallsBackToRoot() {
        assertEquals("hub" to "", settingsPop("", "hub"))
        assertEquals("profile" to "", settingsPop("||", "profile"))
    }

    @Test
    fun trailIsCapped() {
        var trail = ""
        repeat(40) { trail = settingsPush(trail, "p$it") }
        val parts = settingsTrailParts(trail)
        assertEquals(12, parts.size)
        assertEquals("p39", parts.last())
    }

    private fun show(id: Int, status: String?) = WatchHistoryEntity(
        anilistId = id,
        title = "Show $id",
        coverImageUrl = null,
        episode = 1,
        positionMs = 0,
        durationMs = 0,
        updatedAtEpochMs = 0,
        listStatus = status,
    )

    @Test
    fun profileListsCountByStatus() {
        val counts = profileListCounts(
            listOf(
                show(1, "CURRENT"),
                show(2, null),
                show(3, "REPEATING"),
                show(4, "PLANNING"),
                show(5, "COMPLETED"),
                show(6, "completed"),
                show(7, "DROPPED"),
                show(8, "PAUSED"),
            ),
        )
        assertEquals(listOf("watching", "plan", "done"), counts.map { it.key })
        assertEquals(listOf(3, 1, 2), counts.map { it.count })
    }
}
