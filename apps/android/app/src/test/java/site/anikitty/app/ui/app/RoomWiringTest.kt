// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.account.CommentDto
import site.anikitty.app.data.account.RoomDto

class RoomWiringTest {
    private fun room(id: String, joined: Boolean, unread: Long?) = RoomDto(
        id = id, name = id, kind = if (id == "global") "global" else "anime", anilistId = null,
        coverUrl = "", lastMessageId = null, lastAuthor = null, lastBody = null, lastAt = null,
        messageCount = 0, memberCount = 0, joined = joined, unread = unread, online = 0,
    )

    @Test
    fun noRoomListFallsBackToGlobal() {
        val rows = roomSummaries(emptyList(), "global", null, null, false)
        assertEquals(listOf("global"), rows.map { it.id })
        assertTrue(rows.single().joined)
    }

    @Test
    fun unreadShownExceptForConnectedRoom() {
        val rows = roomSummaries(
            listOf(room("global", false, null), room("anime-21", true, 4), room("anime-5", false, null)),
            connectedRoomId = "anime-21", connectedLast = null, connectedOnline = 3, connectedLive = true,
        )
        // Global always counts as joined (legacy users never "joined" it).
        assertEquals(listOf(true, true, false), rows.map { it.joined })
        assertNull(rows[1].unread)
        assertEquals(3, rows[1].online)
        assertTrue(rows[1].live)
    }

    private fun c(id: Long, user: String, body: String, parent: Long? = null) = CommentDto(
        id = id, userId = id, username = user, anilistId = 1, episode = null, body = body,
        likes = 0, liked = false, spoiler = false, createdAt = "2026-12-04T10:00:0${id}Z", parentId = parent,
    )

    @Test
    fun mentionThreadingStillWorksWithoutParentIds() {
        val list = listOf(c(1, "maya", "first"), c(2, "kai", "@maya agreed"))
        assertEquals(threadByMention(list), threadComments(list))
    }

    @Test
    fun orphanReplyStaysTopLevel() {
        val list = listOf(c(3, "kai", "reply to a deleted root", parent = 99))
        assertEquals(listOf(3L), threadComments(list).map { it.first.id })
    }
}
