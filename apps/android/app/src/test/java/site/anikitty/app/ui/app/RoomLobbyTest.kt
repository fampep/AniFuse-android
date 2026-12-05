// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import site.anikitty.app.data.account.PartySync
import site.anikitty.app.data.account.RoomDto
import java.time.LocalDate

class RoomLobbyTest {
    private fun r(id: String, joined: Boolean, online: Int?, live: Boolean = false) =
        RoomSummary(name = id, lastAuthor = null, lastMessage = null, lastTime = null, online = online, live = live, id = id, joined = joined)

    @Test
    fun chipsPickTheRightRooms() {
        val rooms = listOf(r("global", true, 41), r("anime-1", true, null), r("anime-2", false, 7), r("anime-3", false, 0))
        assertEquals(listOf("global", "anime-1"), lobbyRooms(rooms, RoomsTab.Yours).map { it.id })
        assertEquals(listOf("global", "anime-2"), lobbyRooms(rooms, RoomsTab.Live).map { it.id })
        assertEquals(emptyList<RoomSummary>(), lobbyRooms(rooms, RoomsTab.Seasonal))
    }

    @Test
    fun heroPrefersPartiesThenBusiest() {
        assertEquals("global", liveHero(listOf(r("global", true, 41), r("anime-2", false, 7)))?.id)
        assertEquals("party-abcdefghij", liveHero(listOf(r("global", true, 41), r("party-abcdefghij", true, 3)))?.id)
        assertNull(liveHero(listOf(r("anime-1", true, null))))
    }

    @Test
    fun typingLine() {
        assertNull(typingText(emptySet()))
        assertEquals("mira is typing…", typingText(setOf("mira")))
        assertEquals("kai and mira are typing…", typingText(setOf("mira", "kai")))
        assertEquals("3 people are typing…", typingText(setOf("a", "b", "c")))
    }

    @Test
    fun dayLabelsOnlyWhenTheDayChanges() {
        val today = java.time.OffsetDateTime.parse("2026-12-05T12:00:00Z")
            .atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDate()
        val at = "2026-12-05T12:00:00Z"
        assertEquals("TODAY", roomDayLabel(at, null, today))
        assertNull(roomDayLabel(at, "2026-12-05T12:01:00Z", today))
        assertEquals("YESTERDAY", roomDayLabel(at, null, today.plusDays(1)))
        assertNull(roomDayLabel("junk", null, LocalDate.of(2026, 12, 5)))
    }

    @Test
    fun partyStatus() {
        val sync = PartySync("play", 0, 8, true, "nora", 0, 0)
        assertEquals("8 here · nora is hosting", partyStatusLine(8, sync, isHost = false))
        assertEquals("2 here · you're hosting", partyStatusLine(2, sync, isHost = true))
        assertEquals("1 here · waiting for the host", partyStatusLine(1, null, isHost = false))
    }

    @Test
    fun partyRowsCarryTheEpisode() {
        val party = RoomDto(
            id = "party-abcdefghij", name = "Harbor Lights", kind = "party", anilistId = null,
            coverUrl = "", lastMessageId = null, lastAuthor = null, lastBody = null, lastAt = null,
            messageCount = 0, memberCount = 2, joined = true, unread = null, online = 2,
            hostId = 1, partyAnilistId = 5, partyEpisode = 8,
        )
        val rows = roomSummaries(listOf(party), "global", null, null, false)
        assertEquals(8, rows.single().partyEpisode)
        assertEquals("Harbor Lights", party.partyTitle())
        assertEquals("Harbor Lights", party.copy(name = "Harbor Lights · EP 8").partyTitle())
    }
}
