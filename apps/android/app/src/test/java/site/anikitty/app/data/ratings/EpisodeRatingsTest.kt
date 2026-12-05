// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.ratings

import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeRatingsTest {
    @Test
    fun keysAndClamp() {
        assertEquals("154587:8", episodeRatingKey(154587, 8))
        assertEquals(0, clampStars(-2))
        assertEquals(3, clampStars(3))
        assertEquals(5, clampStars(9))
    }
}
