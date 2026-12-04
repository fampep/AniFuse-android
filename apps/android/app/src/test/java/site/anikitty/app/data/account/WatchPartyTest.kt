// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchPartyTest {
    @Test
    fun parsesSyncAndEstimatesLivePosition() {
        val frame = JSONObject(
            """{"type":"sync","room_id":"party-abcdefghij","action":"seek","position_ms":754000,"episode":8,"playing":true,"host":"lukas","server_ms":1}""",
        )
        val sync = PartySync.parse(frame, nowMs = 10_000L)!!
        assertEquals(8, sync.episode)
        assertEquals(759_000L, sync.positionAt(15_000L))
        val paused = sync.copy(playing = false)
        assertEquals(754_000L, paused.positionAt(99_000L))
    }

    @Test
    fun ignoresOtherFrames() {
        assertNull(PartySync.parse(JSONObject("""{"type":"presence"}"""), 0L))
        assertNull(PartySync.parse(JSONObject("""{"type":"sync","action":"explode"}"""), 0L))
    }

    @Test
    fun hostFrameShape() {
        val f = JSONObject(partySyncFrame("seek", -5, 3, playing = true))
        assertEquals("sync", f.getString("type"))
        assertEquals(0L, f.getLong("position_ms"))
        assertEquals(true, f.getBoolean("playing"))
        assertEquals(false, JSONObject(partySyncFrame("pause", 1, 3)).has("playing"))
    }

    @Test
    fun inviteCodesRoundTrip() {
        assertEquals("abcde-fghij", partyInviteCode("party-abcdefghij"))
        assertEquals("party-abcdefghij", partyRoomIdFromCode("ABCDE-FGHIJ"))
        assertEquals("party-abcdefghij", partyRoomIdFromCode("Join my party › code abcde-fghij"))
        assertEquals("party-abcdefghij", partyRoomIdFromCode("party-abcdefghij"))
        assertNull(partyRoomIdFromCode("hello"))
    }

    @Test
    fun clock() {
        assertEquals("12:34", partyClock(754_000L))
        assertEquals("1:02:03", partyClock(3_723_000L))
    }
}
