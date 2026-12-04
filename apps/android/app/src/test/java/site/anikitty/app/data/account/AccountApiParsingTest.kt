// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.ui.app.activityLabel
import site.anikitty.app.ui.app.threadComments

/**
 * Parsers against responses captured from account.anikitty.moe on
 * 2026-12-04 (anonymous GETs) and, for signed-in shapes, from the same
 * backend build (eb489d1) running locally with a test account.
 */
class AccountApiParsingTest {
    // Live: GET /v1/rooms (signed out).
    private val roomsLive = """{"rooms":[{"id":"global","name":"AniFuse Community","kind":"global","anilist_id":null,"cover_url":"","created_at":"2026-12-04T09:10:17.029796Z","last_message":{"id":5,"username":"fampep","body":"","gif_url":"https://static.klipy.com/ii/39f2394ae36df6e199be9eb7c9fa1012/aa/dc/GwDq5EZP.gif","created_at":"2026-12-03T00:13:47.514255Z"},"message_count":5,"member_count":0,"joined":false,"unread":null,"last_read_id":0,"online":0}]}"""

    // Same build, signed in: GET /v1/rooms with Bearer token.
    private val roomsAuthed = """{"rooms":[{"id":"global","name":"AniFuse Community","kind":"global","anilist_id":null,"cover_url":"","created_at":"2026-12-04T10:05:14.580473+01:00","last_message":{"id":3,"username":"alice_t","body":"hello global","created_at":"2026-12-04T10:05:18.80332+01:00"},"message_count":2,"member_count":1,"joined":true,"unread":0,"last_read_id":3,"online":0},{"id":"anime-21","name":"One Piece","kind":"anime","anilist_id":21,"cover_url":"https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx21.jpg","created_at":"2026-12-04T10:05:16.668748+01:00","last_message":{"id":2,"username":"alice_t","body":"hello room","created_at":"2026-12-04T10:05:17.497931+01:00"},"message_count":1,"member_count":2,"joined":true,"unread":0,"last_read_id":2,"online":0},{"id":"anime-20474","name":"Death Parade","kind":"anime","anilist_id":20474,"cover_url":"https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx20474.jpg","created_at":"2026-12-04T10:29:24.880528+01:00","last_message":null,"message_count":0,"member_count":1,"joined":true,"unread":0,"last_read_id":0,"online":0}]}"""

    // Same build: POST /v1/rooms {anilist_id, name, cover_url}.
    private val roomCreated = """{"room":{"id":"anime-20474","name":"Death Parade","kind":"anime","anilist_id":20474,"cover_url":"https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx20474.jpg","created_at":"2026-12-04T10:29:24.880528+01:00","last_message":null,"message_count":0,"member_count":1,"joined":true,"unread":0,"last_read_id":0,"online":0}}"""

    // Live: GET /v1/users/fampep.
    private val userLive = """{"user":{"id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","banner_url":"https://static.klipy.com/ii/935d7ab9d8c6202580a668421940ec81/48/e0/S7Teue65.gif","bio":"","created":"2026-11-30T15:54:43.848808Z","top_genres":[],"genres_updated_at":null,"activity_public":true,"comment_count":3,"forum_post_count":0,"room_message_count":5,"likes_received":0}}"""

    // Live: GET /v1/users/fampep/activity?limit=8.
    private val activityLive = """{"activity":[{"type":"comment","id":3,"created_at":"2026-12-04T08:23:38.158428Z","body":"interesting","anilist_id":20474,"episode":2},{"type":"comment","id":2,"created_at":"2026-12-03T22:44:32.185159Z","body":"good episode 👏 👌","anilist_id":16498,"episode":15},{"type":"room_message","id":5,"created_at":"2026-12-03T00:13:47.514255Z","body":"GIF","room_id":"global","room_name":"AniFuse Community"},{"type":"room_message","id":4,"created_at":"2026-12-02T22:35:13.180209Z","body":"nice","room_id":"global","room_name":"AniFuse Community"},{"type":"room_message","id":3,"created_at":"2026-12-02T22:02:33.169478Z","body":"nice this works well","room_id":"global","room_name":"AniFuse Community"},{"type":"room_message","id":2,"created_at":"2026-12-02T22:02:27.16834Z","body":"hello","room_id":"global","room_name":"AniFuse Community"},{"type":"comment","id":1,"created_at":"2026-12-01T21:45:08.77389Z","body":"nice show","anilist_id":5682,"episode":2},{"type":"room_message","id":1,"created_at":"2026-11-30T15:54:47.950247Z","body":"b","room_id":"global","room_name":"AniFuse Community"}],"hidden":false}"""

    // Live: GET /v1/comments?anilist_id=20474.
    private val commentsLive = """{"comments":[{"id":3,"user_id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","anilist_id":20474,"episode":2,"body":"interesting","likes":0,"spoiler":false,"created_at":"2026-12-04T08:23:38.158428Z","parent_id":null,"reply_count":0}]}"""

    // Same build: root + reply posted with parent_id.
    private val commentsThreaded = """{"comments":[{"id":5,"user_id":1,"username":"alice_t","anilist_id":20474,"episode":2,"body":"root for fixture","likes":0,"spoiler":false,"created_at":"2026-12-04T10:29:24.899654+01:00","parent_id":null,"reply_count":1},{"id":6,"user_id":1,"username":"alice_t","anilist_id":20474,"episode":2,"body":"@someone reply fixture","likes":0,"spoiler":false,"created_at":"2026-12-04T10:29:24.925139+01:00","parent_id":5,"reply_count":0}]}"""

    // Live: GET /v1/chat/history (legacy endpoint, maps to "global").
    private val chatHistoryLive = """{"messages":[{"id":1,"room_id":"global","user_id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","body":"b","created_at":"2026-11-30T15:54:47.950247Z"},{"id":2,"room_id":"global","user_id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","body":"hello","created_at":"2026-12-02T22:02:27.16834Z"},{"id":3,"room_id":"global","user_id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","body":"nice this works well","created_at":"2026-12-02T22:02:33.169478Z"},{"id":4,"room_id":"global","user_id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","body":"nice","created_at":"2026-12-02T22:35:13.180209Z"},{"id":5,"room_id":"global","user_id":1,"username":"fampep","avatar_url":"https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/36/ac/NiSLS3AF.gif","body":"","gif_url":"https://static.klipy.com/ii/39f2394ae36df6e199be9eb7c9fa1012/aa/dc/GwDq5EZP.gif","created_at":"2026-12-03T00:13:47.514255Z"}],"room_id":"global"}"""

    @Test
    fun signedOutRoomsHaveNoUnread() {
        val rooms = parseRooms(JSONObject(roomsLive))
        assertEquals(1, rooms.size)
        val g = rooms.single()
        assertEquals(GLOBAL_ROOM_ID, g.id)
        assertEquals("AniFuse Community", g.name)
        assertNull(g.anilistId)
        assertNull(g.unread)
        assertFalse(g.joined)
        assertEquals("fampep", g.lastAuthor)
        // GIF-only message shows as "GIF", not an empty preview.
        assertEquals("GIF", g.lastBody)
        assertEquals(5L, g.messageCount)
    }

    @Test
    fun signedInRoomsCarryJoinedAndUnread() {
        val rooms = parseRooms(JSONObject(roomsAuthed))
        assertEquals(listOf("global", "anime-21", "anime-20474"), rooms.map { it.id })
        assertTrue(rooms.all { it.joined })
        assertEquals(listOf(0L, 0L, 0L), rooms.map { it.unread })
        val op = rooms[1]
        assertEquals(21L, op.anilistId)
        assertEquals("anime", op.kind)
        assertEquals("hello room", op.lastBody)
        assertNull(rooms[2].lastBody)
        assertNull(rooms[2].lastMessageId)
    }

    @Test
    fun createdRoomParses() {
        val room = parseRoom(JSONObject(roomCreated).getJSONObject("room"))
        assertEquals("anime-20474", room.id)
        assertEquals(20474L, room.anilistId)
        assertTrue(room.joined)
        assertEquals(1L, room.memberCount)
    }

    @Test
    fun publicProfileHasNoEmailAndDefaultsPublic() {
        assertFalse(userLive.contains("email"))
        val p = parsePublicProfile(JSONObject(userLive))
        assertEquals("fampep", p.username)
        assertTrue(p.activityPublic)
        assertEquals(emptyList<GenreCountDto>(), p.topGenres)
        assertEquals(5L, p.roomMessageCount)
    }

    @Test
    fun activityFeedParses() {
        val items = parseActivity(JSONObject(activityLive))
        assertTrue(items.isNotEmpty())
        val first = items.first()
        assertEquals("comment", first.type)
        assertEquals(20474L, first.anilistId)
        assertEquals(2, first.episode)
        val msg = items.first { it.type == "room_message" }
        assertEquals("global", msg.roomId)
        assertEquals("AniFuse Community", msg.roomName)
        assertNull(msg.anilistId)
        assertEquals("Room · AniFuse Community", activityLabel(msg))
    }

    @Test
    fun liveCommentsAreRootsWithNullParent() {
        val c = parseCommentJson(JSONObject(commentsLive).getJSONArray("comments").getJSONObject(0))
        assertNull(c.parentId)
        assertEquals(0L, c.replyCount)
        assertEquals(2, c.episode)
    }

    @Test
    fun parentIdThreadsEvenWhenMentionPointsElsewhere() {
        val arr = JSONObject(commentsThreaded).getJSONArray("comments")
        val list = (0 until arr.length()).map { parseCommentJson(arr.getJSONObject(it)) }
        assertEquals(5L, list[1].parentId)
        assertEquals(1L, list[0].replyCount)
        // "@someone" matches nobody; parent_id still threads it.
        val threads = threadComments(list)
        assertEquals(1, threads.size)
        assertEquals(5L, threads[0].first.id)
        assertEquals(listOf(6L), threads[0].second.map { it.id })
    }

    @Test
    fun legacyChatHistoryParses() {
        val arr = JSONObject(chatHistoryLive).getJSONArray("messages")
        val msgs = (0 until arr.length()).map { parseChatMessage(arr.getJSONObject(it)) }
        assertTrue(msgs.isNotEmpty())
        assertTrue(msgs.all { it.username.isNotBlank() })
    }

    @Test
    fun socketUrlKeepsLegacyPathForGlobal() {
        val o = "https://account.anikitty.moe"
        assertEquals("wss://account.anikitty.moe/v1/chat/ws?token=a%2Bb", roomSocketUrl(o, "global", "a+b"))
        assertEquals("wss://account.anikitty.moe/v1/rooms/anime-21/ws?token=t", roomSocketUrl(o, "anime-21", "t"))
    }

    @Test
    fun coverUrlMatchesServerWhitelist() {
        val ok = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx20474.jpg"
        assertEquals(ok, roomCoverUrlOrEmpty(ok))
        assertEquals("", roomCoverUrlOrEmpty("http://s4.anilist.co/x.jpg"))
        assertEquals("", roomCoverUrlOrEmpty("https://example.com/x.jpg"))
        assertEquals("", roomCoverUrlOrEmpty(null))
    }

    @Test
    fun rotatedTokenComesFromPasswordReply() {
        assertEquals("new", parseRotatedToken(JSONObject().put("token", "new").put("signed_out_other", true)))
        assertNull(parseRotatedToken(JSONObject()))
    }
}
