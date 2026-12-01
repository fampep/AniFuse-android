// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerChromeBitsTest {

    @Test
    fun encodesSpacesAndPunctuation() {
        assertEquals("Frieren%20%E2%80%94%20E3", encodeQueryComponent("Frieren — E3"))
        assertEquals("A%26B%3FC", encodeQueryComponent("A&B?C"))
    }

    @Test
    fun keepsUnreservedCharacters() {
        assertEquals("Sousou-no_Frieren.2~", encodeQueryComponent("Sousou-no_Frieren.2~"))
    }

    @Test
    fun reportUrlCarriesTitleAndEpisode() {
        assertEquals(
            "https://anikitty.moe/forum.html?ref=player&title=Frieren&episode=12",
            playerReportUrl("Frieren", 12),
        )
        assertEquals(
            "https://anikitty.moe/forum.html?ref=player&title=Odd%20Taxi&episode=1",
            playerReportUrl("Odd Taxi", 1),
        )
    }
}
