// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeEndScreenTest {
    @Test
    fun countdownFraction() {
        assertEquals(1f, endCountdownFraction(10, 10), 0.0001f)
        assertEquals(0.5f, endCountdownFraction(5, 10), 0.0001f)
        assertEquals(0f, endCountdownFraction(0, 10), 0.0001f)
        assertEquals(0f, endCountdownFraction(4, 0), 0.0001f)
        assertEquals(1f, endCountdownFraction(14, 10), 0.0001f)
    }
}
