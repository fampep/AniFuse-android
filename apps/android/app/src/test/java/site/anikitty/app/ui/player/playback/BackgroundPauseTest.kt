// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPauseTest {
    @Test
    fun pausesOnlyWhenLeavingWithoutPipOrCast() {
        assertTrue(shouldPauseWhenAppBackgrounded(inPictureInPicture = false, casting = false))
        assertFalse(shouldPauseWhenAppBackgrounded(inPictureInPicture = true, casting = false))
        assertFalse(shouldPauseWhenAppBackgrounded(inPictureInPicture = false, casting = true))
        assertFalse(shouldPauseWhenAppBackgrounded(inPictureInPicture = true, casting = true))
    }
}
