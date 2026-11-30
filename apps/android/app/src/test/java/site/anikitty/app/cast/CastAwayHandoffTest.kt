// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.SubtitleTrack

class CastAwayHandoffTest {
    @Test
    fun capturePrefsPreferLiveQualityCeiling() {
        val prefs = castAwayCapturePrefs(
            audio = "dub",
            playingHeight = 720,
            heldHeight = 1080,
            captionsOn = true,
            captionLanguage = "en",
            captionLabel = "English",
        )
        assertEquals("dub", prefs.audio)
        assertEquals(720, prefs.maxVideoHeight)
        assertTrue(prefs.captionsOn)
        assertEquals("en", prefs.captionLanguage)
        assertEquals("English", prefs.captionLabel)
    }

    @Test
    fun capturePrefsFallBackToHeldCeilingAndNormalizeAudio() {
        val prefs = castAwayCapturePrefs(
            audio = "SUB",
            playingHeight = 0,
            heldHeight = 1080,
            captionsOn = false,
            captionLanguage = null,
            captionLabel = null,
        )
        assertEquals("sub", prefs.audio)
        assertEquals(1080, prefs.maxVideoHeight)
        assertFalse(prefs.captionsOn)
    }

    @Test
    fun resolveCeilingNullWhenUnlocked() {
        assertNull(castAwayResolveCeiling(null, null))
        assertNull(castAwayResolveCeiling(0, 0))
        assertEquals(480, castAwayResolveCeiling(480, null))
    }

    @Test
    fun prepareSourceBakesAudioLanguageAndLibraryCaptions() {
        val src = PlayableSource(
            url = "https://cdn.example/a.m3u8",
            subtitles = listOf(
                SubtitleTrack(url = "https://cdn.example/a.vtt", label = "Provider", language = "en"),
            ),
        )
        val library = listOf(
            SubtitleTrack(url = "https://lib.example/b.vtt", label = "Library", language = "en"),
            SubtitleTrack(url = "https://cdn.example/a.vtt", label = "Dup", language = "en"),
        )
        val prepared = castAwayPrepareSource(src, audio = "dub", libraryCaptions = library)
        assertEquals("en", prepared.audioLanguage)
        assertEquals(2, prepared.subtitles.size)
        assertEquals("Provider", prepared.subtitles.first().label)
    }

    @Test
    fun queueLoadOrderPrefersHigherRaceScore() {
        val sources = listOf(
            PlayableSource(url = "https://slow.example/a.m3u8"),
            PlayableSource(url = "https://fast.example/b.m3u8"),
            PlayableSource(url = "https://mid.example/c.m3u8"),
        )
        val order = castAwayQueueLoadOrder(
            sources = sources,
            scoreOf = { host ->
                when (host) {
                    "fast.example" -> 90
                    "mid.example" -> 40
                    else -> 10
                }
            },
        )
        assertEquals(listOf(1, 2, 0), order)
    }

    @Test
    fun failoverIndicesPreferStandbyThenHealthy() {
        val sources = listOf(
            PlayableSource(url = "https://dead.example/a.m3u8"),
            PlayableSource(url = "https://spare.example/b.m3u8"),
            PlayableSource(url = "https://standby.example/c.m3u8"),
        )
        val order = castAwayFailoverIndices(
            sources = sources,
            playingIndex = 0,
            deadHosts = setOf("dead.example"),
            standbyHost = "standby.example",
            scoreOf = { host -> if (host == "spare.example") 99 else 1 },
        )
        assertEquals(listOf(2, 1), order)
    }

    @Test
    fun maySoftReplaceOnlyWithoutTheaterScreen() {
        assertTrue(castAwayMaySoftReplace(helperCasting = true, loadInFlight = false, hasScreen = false))
        assertTrue(castAwayMaySoftReplace(helperCasting = false, loadInFlight = true, hasScreen = false))
        assertFalse(castAwayMaySoftReplace(helperCasting = true, loadInFlight = false, hasScreen = true))
        assertFalse(castAwayMaySoftReplace(helperCasting = false, loadInFlight = false, hasScreen = false))
    }

    @Test
    fun mediaStatusErrorIsIdlePlusErrorReason() {
        assertTrue(castAwayMediaStatusIsError(CAST_PLAYER_STATE_IDLE, CAST_IDLE_REASON_ERROR))
        assertFalse(castAwayMediaStatusIsError(CAST_PLAYER_STATE_IDLE, 1))
        assertFalse(castAwayMediaStatusIsError(CAST_PLAYER_STATE_PLAYING, CAST_IDLE_REASON_ERROR))
        assertFalse(castAwayMediaStatusIsError(CAST_PLAYER_STATE_BUFFERING, CAST_IDLE_REASON_ERROR))
    }

    @Test
    fun softReplaceTtfbRequiresPlayingBeforeBudget() {
        assertFalse(castSoftReplaceTtfbTimedOut(sawPlaying = true, elapsedMs = 60_000L))
        assertFalse(castSoftReplaceTtfbTimedOut(sawPlaying = false, elapsedMs = CAST_SOFT_REPLACE_TTFB_MS - 1))
        assertTrue(castSoftReplaceTtfbTimedOut(sawPlaying = false, elapsedMs = CAST_SOFT_REPLACE_TTFB_MS))
    }

    @Test
    fun bufferStallIgnoresInFlightAndRequiresFrozenBuffering() {
        assertFalse(
            castAwayBufferStallTimedOut(
                buffering = true,
                positionFrozen = true,
                stallAgeMs = CAST_AWAY_BUFFER_STALL_MS,
                loadInFlight = true,
                failoverBusy = false,
            ),
        )
        assertFalse(
            castAwayBufferStallTimedOut(
                buffering = true,
                positionFrozen = false,
                stallAgeMs = CAST_AWAY_BUFFER_STALL_MS,
                loadInFlight = false,
                failoverBusy = false,
            ),
        )
        assertTrue(
            castAwayBufferStallTimedOut(
                buffering = true,
                positionFrozen = true,
                stallAgeMs = CAST_AWAY_BUFFER_STALL_MS,
                loadInFlight = false,
                failoverBusy = false,
            ),
        )
    }
}
