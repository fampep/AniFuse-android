// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerAudioTest {
    @Test
    fun labelUsesLanguageAndChannels() {
        assertEquals("JA · Stereo", audioTrackLabel("ja", null, 2, 1))
        assertEquals("Commentary · EN · Stereo", audioTrackLabel("en", "Commentary", 2, 1))
        assertEquals("EN · Surround", audioTrackLabel("en", null, 6, 2))
    }

    @Test
    fun labelFallsBackToTrackNumber() {
        assertEquals("Track 3", audioTrackLabel(null, "  ", 0, 3))
        assertEquals("Track 1", audioTrackLabel("und", null, 0, 1))
    }

    @Test
    fun rematchKeepsAKnownTrackAndDropsAMissingOne() {
        val options = listOf(
            AudioOption(id = "lang:ja|ja · stereo", label = "JA · Stereo"),
        )
        assertEquals("auto", rematchAudioId("auto", options))
        assertEquals(options[0].id, rematchAudioId(options[0].id, options))
        assertEquals("auto", rematchAudioId("lang:en|en", options))
    }

    @Test
    fun rematchSticksLanguageAcrossIdRewriteAndEmptyPulse() {
        val rewritten = listOf(
            AudioOption(id = "lang:ja|japanese · stereo", label = "Japanese · Stereo"),
        )
        assertEquals(
            rewritten[0].id,
            rematchAudioId("lang:ja|ja · stereo", rewritten),
        )
        val byLabel = listOf(
            AudioOption(id = "label:commentary", label = "Commentary"),
        )
        assertEquals(
            byLabel[0].id,
            rematchAudioId("label:commentary", byLabel),
        )
        val previous = listOf(
            AudioOption(id = "lang:ja|ja · stereo", label = "JA · Stereo"),
        )
        val kept = stickyAudioLadder(fresh = emptyList(), previous = previous)
        assertEquals(previous, kept)
        assertEquals(previous[0].id, rematchAudioId(previous[0].id, kept))
        assertEquals(
            emptyList<AudioOption>(),
            stickyAudioLadder(fresh = emptyList(), previous = emptyList()),
        )
        assertEquals(
            rewritten,
            stickyAudioLadder(fresh = rewritten, previous = previous),
        )
    }
}
