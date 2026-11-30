// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGlassSubsTest {
    @Test
    fun audioModeChipsStayBinary() {
        assertEquals("sub", glassAudioModeSelectedId("sub"))
        assertEquals("sub", glassAudioModeSelectedId("SUB"))
        assertEquals("dub", glassAudioModeSelectedId("dub"))
        assertEquals("Sub", glassAudioModeChipLabel("Subtitled"))
        assertEquals("Dub", glassAudioModeChipLabel("Dubbed"))
        assertEquals("Audio", glassAudioModeChipLabel("   "))
    }

    @Test
    fun captionChipsTrackOffAutoAndLanguage() {
        assertEquals("off", glassSubsSelectedCaptionId(subsEnabled = false, selectedTextId = "en"))
        assertEquals("off", glassSubsSelectedCaptionId(subsEnabled = true, selectedTextId = "off"))
        assertEquals("auto", glassSubsSelectedCaptionId(subsEnabled = true, selectedTextId = "auto"))
        assertEquals("en", glassSubsSelectedCaptionId(subsEnabled = true, selectedTextId = "en"))
        assertEquals(
            listOf("off" to "Off", "auto" to "Auto", "en" to "English"),
            glassCaptionChipOptions(listOf("en" to "English")),
        )
        assertEquals(false to "off", glassCaptionSelectionAfterTap("off"))
        assertEquals(true to "auto", glassCaptionSelectionAfterTap("auto"))
        assertEquals(true to "ja", glassCaptionSelectionAfterTap("ja"))
        assertEquals("Off", glassCaptionChipLabel("off"))
        assertEquals("English, selected", glassSubsChipDescription("English", selected = true))
    }

    @Test
    fun captionsLoadingUsesGlassWarmChips() {
        assertEquals("Warming captions", glassCaptionsLoadingLabel())
        val chips = glassCaptionsLoadingChipOptions()
        assertEquals("cc-warm", chips.first().first)
        assertEquals("CC · WARM", chips.first().second)
        assertTrue(chips.size >= 3)
        assertEquals("warm", glassSubtitleAutoAgeLabel(loading = true, entryAgeLabels = emptyList()))
        assertEquals("live", glassSubtitleAutoAgeLabel(loading = false, entryAgeLabels = listOf("live")))
        assertEquals("cached", glassSubtitleAutoAgeLabel(loading = false, entryAgeLabels = listOf("2m ago")))
        assertEquals(
            mapOf("auto" to "warm", "cc-warm" to "warm", "en" to "2m ago"),
            glassCaptionChipAgeById(
                loading = true,
                languageAges = listOf("en" to "2m ago"),
            ),
        )
        assertEquals(
            mapOf("auto" to "live", "ja" to "live"),
            glassCaptionChipAgeById(
                loading = false,
                languageAges = listOf("ja" to "live"),
            ),
        )
        assertEquals(
            mapOf("auto" to "cached", "en" to "2m ago"),
            glassCaptionChipAgeById(
                loading = false,
                languageAges = listOf("en" to "2m ago"),
            ),
        )
    }

    @Test
    fun subsActionPillAgeHintStaysCompact() {
        assertEquals(
            null,
            glassSubsActionPillAgeHint(
                subsEnabled = true,
                selectedTextId = "auto",
                loading = false,
                languageAges = emptyList(),
            ),
        )
        assertEquals(
            "warm",
            glassSubsActionPillAgeHint(
                subsEnabled = true,
                selectedTextId = "auto",
                loading = true,
                languageAges = emptyList(),
            ),
        )
        assertEquals(
            "live",
            glassSubsActionPillAgeHint(
                subsEnabled = false,
                selectedTextId = "off",
                loading = false,
                languageAges = listOf("en" to "live"),
            ),
        )
        assertEquals(
            "cached",
            glassSubsActionPillAgeHint(
                subsEnabled = true,
                selectedTextId = "auto",
                loading = false,
                languageAges = listOf("en" to "2m ago"),
            ),
        )
        assertEquals(
            "2m ago",
            glassSubsActionPillAgeHint(
                subsEnabled = true,
                selectedTextId = "en",
                loading = false,
                languageAges = listOf("en" to "2m ago"),
            ),
        )
    }

    @Test
    fun rematchTextSticksLanguageAcrossIdRewriteAndEmptyPulse() {
        val rewritten = listOf(
            TextOption(id = "off", label = "Off"),
            TextOption(id = "auto", label = "Auto"),
            TextOption(id = "lang:en|english", label = "English"),
        )
        assertEquals(
            rewritten[2].id,
            rematchTextId("lang:en|en", rewritten),
        )
        assertEquals("off", rematchTextId("off", rewritten))
        assertEquals("auto", rematchTextId("auto", rewritten))
        val previous = listOf(
            TextOption(id = "off", label = "Off"),
            TextOption(id = "auto", label = "Auto"),
            TextOption(id = "lang:en|en", label = "EN"),
        )
        val pulse = listOf(
            TextOption(id = "off", label = "Off"),
            TextOption(id = "auto", label = "Auto"),
        )
        val kept = stickyTextLadder(fresh = pulse, previous = previous)
        assertEquals(previous, kept)
        assertEquals(previous[2].id, rematchTextId(previous[2].id, kept))
        assertEquals(pulse, stickyTextLadder(fresh = pulse, previous = pulse))
        assertEquals(rewritten, stickyTextLadder(fresh = rewritten, previous = previous))
    }
}
