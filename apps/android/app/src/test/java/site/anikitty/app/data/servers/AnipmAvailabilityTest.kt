// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnipmAvailabilityTest {
    @Test
    fun parsesPerEpisodeAudioAvailability() {
        val parsed = AnipmAvailability.parse(
            """
            {
              "subCount": 2,
              "dubCount": 1,
              "episodes": [
                {"number": 1, "sub": true, "dub": true},
                {"number": 2, "sub": true, "dub": false}
              ]
            }
            """.trimIndent(),
        )
        assertEquals(1, parsed?.dubCount)
        assertEquals(2, parsed?.subCount)
        assertTrue(parsed!!.hasSub(1))
        assertTrue(parsed.hasDub(1))
        assertTrue(parsed.hasSub(2))
        assertFalse(parsed.hasDub(2))
    }

    @Test
    fun rejectsAnEmptyEpisodeList() {
        assertEquals(null, AnipmAvailability.parse("""{"episodes":[]}"""))
        assertEquals(null, AnipmAvailability.parse("<html></html>"))
    }
}
