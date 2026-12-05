// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomToolsTest {
    private fun msg(id: Long, user: Long, name: String, at: String, reply: ChatReplyDto? = null, gif: String = "") =
        ChatMessageDto(id = id, userId = user, username = name, body = "m$id", createdAt = at, gifUrl = gif, replyTo = reply)

    @Test
    fun presenceReadsOldAndNewShapes() {
        val root = JSONObject(
            """{"type":"presence","users":[
              {"username":"nora","avatar_url":"a","level":12,"role":"","watching":{"anilist_id":5,"title":"Harbor Lights","episode":8,"position_ms":724000}},
              {"username":"rowan","level":40,"role":"admin"},
              {"username":"old","avatar_url":"b"},
              {"username":"NORA"},
              {"username":"  "},
              {"username":"x","role":"superuser","watching":{"title":"  "}}
            ]}""",
        )
        val users = parsePresence(root)
        assertEquals(listOf("nora", "rowan", "old", "x"), users.map { it.username })
        assertEquals(SharedWatch("Harbor Lights", 5, 8, 724000), users[0].watching)
        assertEquals(12, users[0].level)
        assertNull(users[0].role)
        assertTrue(users[1].isStaff)
        assertEquals(0, users[2].level)
        assertNull(users[3].role)
        assertNull(users[3].watching)
    }

    @Test
    fun presenceFrameSharesOnlyWhatIsGiven() {
        val on = JSONObject(presenceFrame(SharedWatch("Harbor Lights", 5, 8, 1000)))
        assertEquals("presence", on.getString("type"))
        assertTrue(on.getBoolean("share"))
        assertEquals(8, on.getInt("episode"))
        assertEquals(5L, on.getLong("anilist_id"))
        val off = JSONObject(presenceFrame(null))
        assertFalse(off.getBoolean("share"))
        assertFalse(off.has("title"))
    }

    @Test
    fun replyFrameUsesIdOrMentionFallback() {
        val quote = ChatReplyDto(42, "nora", "hi")
        val linked = JSONObject(chatSendFrame(" yes ", quote, mentionFallback = false))
        assertEquals("yes", linked.getString("body"))
        assertEquals(42L, linked.getLong("reply_to_id"))
        val old = JSONObject(chatSendFrame("yes", quote, mentionFallback = true))
        assertEquals("@nora yes", old.getString("body"))
        assertFalse(old.has("reply_to_id"))
        val plain = JSONObject(chatSendFrame("yes", null, mentionFallback = false))
        assertFalse(plain.has("reply_to_id"))
    }

    @Test
    fun replyPreviewIsShort() {
        val long = ChatMessageDto(1, 2, "kai", "a".repeat(300), "t")
        assertEquals(140, long.asReply().body.length)
        assertTrue(ChatMessageDto(1, 2, "kai", "", "t", gifUrl = "g").asReply().gif)
    }

    @Test
    fun slowModeRefusal() {
        val r = parseSlowModeRefusal(JSONObject("""{"type":"error","code":"slow_mode","retry_after":7,"slow_mode_seconds":10}"""))
        assertEquals(SlowModeRefusal(7, 10), r)
        assertNull(parseSlowModeRefusal(JSONObject("""{"type":"error","error":"You are timed out"}""")))
        assertNull(parseSlowModeRefusal(JSONObject("""{"type":"error","code":"slow_mode","retry_after":0}""")))
        assertEquals("Off", slowModeLabel(0))
        assertEquals("10 seconds", slowModeLabel(10))
        assertEquals("1 minute", slowModeLabel(60))
        assertEquals("5 minutes", slowModeLabel(300))
    }

    @Test
    fun groupingJoinsSamePersonWithinFiveMinutes() {
        val rows = groupChat(
            listOf(
                msg(1, 7, "mira", "2026-12-05T18:03:00Z"),
                msg(2, 7, "mira", "2026-12-05T18:03:40.123456Z"),
                msg(3, 7, "mira", "2026-12-05T18:10:00Z"),
                msg(4, 8, "kai", "2026-12-05T18:10:10Z"),
                msg(5, 8, "kai", "2026-12-05T18:10:20Z", reply = ChatReplyDto(3, "mira", "m3")),
                msg(6, 8, "kai", "2026-12-05T18:10:30Z", gif = "g"),
                msg(7, 8, "kai", "not a time"),
            ),
        )
        assertEquals(listOf(false, true, false, false, false, false, false), rows.map { it.continued })
    }

    @Test
    fun memberSectionsSplitAndSearch() {
        val people = listOf(
            RoomMember("soot", level = 101),
            RoomMember("rowan", role = "admin"),
            RoomMember("nora", watching = SharedWatch("Harbor Lights", episode = 8)),
            RoomMember("mod", role = "moderator", watching = SharedWatch("Ash Crown")),
            RoomMember("jun"),
        )
        val all = memberSections(people, "")
        assertEquals(listOf("mod", "nora"), all.watching.map { it.username })
        assertEquals(listOf("rowan"), all.staff.map { it.username })
        assertEquals(listOf("jun", "soot"), all.inChat.map { it.username })
        assertEquals(5, all.total)
        assertEquals(listOf("soot"), memberSections(people, "SO").inChat.map { it.username })
        assertEquals(0, memberSections(people, "zzz").total)
        assertEquals("Harbor Lights · EP 8 · 12:04", watchLine(SharedWatch("Harbor Lights", episode = 8, positionMs = 724_000)))
    }

    @Test
    fun roomToolsOnlyWhenServerSendsThem() {
        val old = parseRoom(JSONObject("""{"id":"global","name":"AniFuse Community","kind":"global"}"""))
        assertFalse(old.roomTools)
        assertNull(old.pinned)
        assertEquals(0, old.slowModeSeconds)
        val fresh = parseRoom(
            JSONObject(
                """{"id":"anime-5","name":"Harbor Lights","kind":"anime","slow_mode_seconds":10,
                "pinned":{"id":9,"username":"nora","body":"Intro ends at 1:42","gif":false,"pinned_by":"rowan"}}""",
            ),
        )
        assertTrue(fresh.roomTools)
        assertEquals(10, fresh.slowModeSeconds)
        assertEquals(PinnedMessageDto(9, "nora", "Intro ends at 1:42", false, "rowan"), fresh.pinned)
        assertNull(parsePinned(JSONObject("""{"id":0}""")))
        assertNull(parsePinned(null))
    }

    @Test
    fun chatMessageReadsQuote() {
        val m = parseChatMessage(
            JSONObject("""{"id":5,"user_id":2,"username":"jun","body":"Hi","created_at":"t","reply_to_id":3,"reply_to":{"id":3,"username":"soot","body":"piano","gif":false}}"""),
        )
        assertEquals(ChatReplyDto(3, "soot", "piano", false), m.replyTo)
        assertNull(parseChatMessage(JSONObject("""{"id":6,"body":"x"}""")).replyTo)
    }
}
