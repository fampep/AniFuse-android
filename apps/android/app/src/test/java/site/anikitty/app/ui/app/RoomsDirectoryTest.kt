// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomsDirectoryTest {
    private val room = RoomSummary(
        name = "AniFuse Community",
        lastAuthor = "maya",
        lastMessage = "episode 5 was so good",
        lastTime = "21:15",
        online = null,
        live = true,
    )

    @Test
    fun searchMatchesNameOrLastMessage() {
        assertEquals(listOf(room), filterRooms(listOf(room), "community"))
        assertEquals(listOf(room), filterRooms(listOf(room), "EPISODE 5"))
        assertEquals(listOf(room), filterRooms(listOf(room), "  "))
        assertEquals(emptyList<RoomSummary>(), filterRooms(listOf(room), "frieren"))
    }

    @Test
    fun subtitleOnlyShowsOnlineWhenKnown() {
        assertEquals("1 joined", roomsSubtitle(1, null))
        assertEquals("1 joined · 12 online", roomsSubtitle(1, 12))
    }
}
