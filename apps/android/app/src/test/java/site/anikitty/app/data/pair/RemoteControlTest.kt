// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.pair

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteControlTest {
    @Test
    fun commandRoundTripKeepsSeek() {
        val command = RemoteCommand("seekBy", -10_000L, "Pixel")
        assertEquals(command, parseRemoteCommand(remoteCommandJson(command)))
        assertNull(parseRemoteCommand("""{"action":"volume"}"""))
    }

    @Test
    fun playRejectsABlankTitleId() {
        assertNull(parseRemotePlay("""{"anilistId":0,"episode":1}"""))
        val play = parseRemotePlay(
            """{"anilistId":16498,"episode":15,"title":"Attack on Titan","deviceName":"Phone"}""",
        )
        assertEquals(16498, play?.anilistId)
        assertEquals(15, play?.episode)
    }

    @Test
    fun nowPlayingRoundTrip() {
        val now = RemoteNow(true, "Attack on Titan", 15, 90_000L, 1_440_000L, 16498, null)
        val reply = parseRemoteReply(remoteReplyJson(RemoteReply(true, null, now)))
        assertEquals(now, reply?.now)
        assertEquals("1:30", remoteClock(90_000L))
    }
}
