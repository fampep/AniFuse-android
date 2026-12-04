// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CastStatusCardTest {
    @Test
    fun headlineNamesTheReceiver() {
        assertEquals(
            "Casting to Living Room TV",
            castStatusHeadline(connecting = false, warmReady = false, buffering = false, deviceName = " Living Room TV "),
        )
        assertEquals(
            "Buffering on Living Room TV",
            castStatusHeadline(connecting = false, warmReady = false, buffering = true, deviceName = "Living Room TV"),
        )
        assertEquals(
            "Starting on Living Room TV…",
            castStatusHeadline(connecting = true, warmReady = true, buffering = false, deviceName = "Living Room TV"),
        )
    }

    @Test
    fun headlineFallsBackWithoutAName() {
        assertEquals(
            "Casting to your TV",
            castStatusHeadline(connecting = false, warmReady = false, buffering = false, deviceName = null),
        )
        assertEquals(
            "Casting to your TV",
            castStatusHeadline(connecting = false, warmReady = false, buffering = false, deviceName = "  "),
        )
    }

    @Test
    fun talkBackCarriesTheReceiverName() {
        assertEquals(
            "Casting to Bedroom. Episode 2, Title",
            castStatusDescription(
                buffering = false,
                isMovie = false,
                episode = 2,
                title = "Title",
                deviceName = "Bedroom",
            ),
        )
    }

    @Test
    fun cardCentresOnScreenInTheaterAndOnTheVideoSlotOtherwise() {
        assertTrue(castStatusFillsScreen(theater = true, television = false))
        assertTrue(castStatusFillsScreen(theater = true, television = true))
        assertFalse(castStatusFillsScreen(theater = false, television = false))
    }
}
