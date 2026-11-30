// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.servers.SubtitleTrack

class CastSubtitlesTest {
    @Test
    fun activeIdsEmptyWhenCaptionsOff() {
        assertTrue(
            castActiveTextTrackIds(
                configs = emptyList(),
                tracks = emptyList(),
                enabled = false,
            ).isEmpty(),
        )
    }

    @Test
    fun pickTextTrackIdEmptyWhenOffOrMissing() {
        assertTrue(castPickTextTrackId(emptyList(), enabled = true).isEmpty())
        assertTrue(castPickTextTrackId(emptyList(), enabled = false).isEmpty())
    }

    @Test
    fun finishedIdleIsEpisodeEnd() {
        // MediaStatus.PLAYER_STATE_IDLE == 1, IDLE_REASON_FINISHED == 1.
        assertTrue(castPlaybackFinished(playerState = 1, idleReason = 1))
        assertTrue(!castPlaybackFinished(playerState = 1, idleReason = 2))
        assertTrue(!castPlaybackFinished(playerState = 2, idleReason = 1))
        assertTrue(!castPlaybackFinished(playerState = 1, idleReason = 4))
    }

    @Test
    fun leftoverFinishDoesNotEndTheNextLoad() {
        assertTrue(!castItemEndedAfterStart(sawPlayback = false, playerState = 1, idleReason = 1))
        assertTrue(castItemEndedAfterStart(sawPlayback = true, playerState = 1, idleReason = 1))
        assertTrue(!castItemEndedAfterStart(sawPlayback = true, playerState = 2, idleReason = 1))
    }

    @Test
    fun volumeNudgeStepsSixPercent() {
        assertEquals(0.56f, castVolumeAfterNudge(0.50f, 0.02f), 0.001f)
        assertEquals(0.44f, castVolumeAfterNudge(0.50f, -0.02f), 0.001f)
        assertEquals(0.50f, castVolumeAfterNudge(0.50f, 0.001f), 0.001f)
        assertEquals(1f, castVolumeAfterNudge(0.98f, 0.2f), 0.001f)
        assertEquals(0f, castVolumeAfterNudge(0.02f, -0.2f), 0.001f)
        assertEquals(0.06f, CAST_VOLUME_STEP, 0.0001f)
    }

    @Test
    fun continuousGestureMapsFromStartLevel() {
        assertEquals(0.70f, castVolumeFromGesture(0.50f, 0.20f), 0.001f)
        assertEquals(0.30f, castVolumeFromGesture(0.50f, -0.20f), 0.001f)
        assertEquals(1f, castVolumeFromGesture(0.90f, 0.50f), 0.001f)
        assertEquals(0f, castVolumeFromGesture(0.10f, -0.50f), 0.001f)
        // Same finger delta twice must not stair-step like nudge does.
        assertEquals(
            castVolumeFromGesture(0.40f, 0.25f),
            castVolumeFromGesture(0.40f, 0.25f),
            0.001f,
        )
    }

    @Test
    fun staleHoldStillWritesWhenLiveLevelDiffers() {
        // Default hold 1f vs live session 0.94 — nudge to 1f must still write.
        assertTrue(castVolumeNeedsWrite(previous = 0.94f, next = 1f))
        assertFalse(castVolumeNeedsWrite(previous = 1f, next = 1f))
        assertFalse(castVolumeNeedsWrite(previous = 0.50f, next = 0.5002f))
    }

    @Test
    fun sessionSnapshotSyncsStaleHoldAfterWriteHold() {
        val live = castDeviceVolumeSnapshot(
            sessionLevel = 0.72f,
            heldLevel = 1f,
            nowMs = 1_000L,
            lastWriteMs = 100L,
        )
        assertTrue(live.fromSession)
        assertEquals(0.72f, live.level, 0.001f)
        assertEquals(0.72f, castHeldAfterRead(held = 1f, snap = live), 0.001f)
        val held = castDeviceVolumeSnapshot(
            sessionLevel = 0.72f,
            heldLevel = 0.55f,
            nowMs = 200L,
            lastWriteMs = 100L,
        )
        assertFalse(held.fromSession)
        assertEquals(0.55f, held.level, 0.001f)
        assertEquals(0.55f, castHeldAfterRead(held = 0.55f, snap = held), 0.001f)
    }

    @Test
    fun pushWhenCastingAndCaptionKeyDiffers() {
        val tracks = listOf(
            SubtitleTrack(url = "https://sub.anikitty.moe/v1/file?id=${"a".repeat(64)}", label = "en"),
        )
        assertTrue(castShouldPushCaptions(casting = true, sentKey = "", tracks = tracks))
        assertFalse(
            castShouldPushCaptions(
                casting = true,
                sentKey = castCaptionKey(tracks),
                tracks = tracks,
            ),
        )
        assertFalse(castShouldPushCaptions(casting = false, sentKey = "", tracks = tracks))
        assertFalse(castShouldPushCaptions(casting = true, sentKey = "", tracks = emptyList()))
    }

    @Test
    fun lateCaptionsPreferReplaceOverHardReload() {
        // Player.STATE_READY == 3, STATE_IDLE == 1.
        assertTrue(castCanReplaceMediaItem(playbackState = 3, itemIndex = 0, mediaItemCount = 1))
        assertTrue(castCanReplaceMediaItem(playbackState = 2, itemIndex = 0, mediaItemCount = 2))
        assertFalse(castCanReplaceMediaItem(playbackState = 1, itemIndex = 0, mediaItemCount = 1))
        assertFalse(castCanReplaceMediaItem(playbackState = 3, itemIndex = -1, mediaItemCount = 1))
        assertFalse(castCanReplaceMediaItem(playbackState = 3, itemIndex = 1, mediaItemCount = 1))
        // CastPlayer drops the playhead on replace — seek stamp must stay non-negative.
        assertEquals(0L, castLateCaptionSeekMs(-12L))
        assertEquals(90_000L, castLateCaptionSeekMs(90_000L))
        // Sidecar attach alone leaves the TV caption-dark — must re-select.
        assertTrue(castLateCaptionShouldActivateTracks(attached = true))
        assertFalse(castLateCaptionShouldActivateTracks(attached = false))
    }

    @Test
    fun theLoadLeavesThePictureTrackOn() {
        assertTrue(castLoadActiveTrackIds(longArrayOf()) == null)
        assertTrue(castLoadActiveTrackIds(longArrayOf(1L)) == null)
        assertEquals(CAST_HLS_CONTENT_TYPE, "application/vnd.apple.mpegurl")
    }

    @Test
    fun lateLibraryCaptionsArePushedOnce() {
        val english = SubtitleTrack(url = "https://sub.anikitty.moe/v1/file?id=" + "a".repeat(64), label = "English")
        assertFalse(castShouldPushCaptions(casting = false, sentKey = "", tracks = listOf(english)))
        assertFalse(castShouldPushCaptions(casting = true, sentKey = "", tracks = emptyList()))
        assertTrue(castShouldPushCaptions(casting = true, sentKey = "", tracks = listOf(english)))
        assertFalse(castShouldPushCaptions(casting = true, sentKey = castCaptionKey(listOf(english)), tracks = listOf(english)))
    }

    @Test
    fun lateCaptionPushBudgetIsTwoSeconds() {
        assertEquals(2_000L, castCaptionPushBudgetMs())
        assertEquals(50L, CAST_CAPTION_PUSH_POLL_MS)
        assertEquals(40, CAST_CAPTION_PUSH_MAX_POLLS)
    }

    @Test
    fun librarySubripWithoutExtensionStillRelays() {
        val library = "https://sub.anikitty.moe/v1/file?id=" + "b".repeat(64)
        assertTrue(castRelaySubtitleEligible(library, "application/x-subrip"))
        assertTrue(castRelaySubtitleEligible("file:///data/captions/en.srt", "text/vtt"))
        assertFalse(castRelaySubtitleEligible("ftp://cdn/en.vtt", "text/vtt"))
        assertFalse(castRelaySubtitleEligible(library, "application/json"))
    }

    @Test
    fun corsStillAllowsSubtitleFetches() {
        // /sub responses reuse the same CORS lines as the playlist.
        val lines = castRelayCorsLines()
        assertTrue(lines.any { it.contains("Access-Control-Allow-Origin") })
        assertEquals(
            true,
            lines.any { it == "Access-Control-Allow-Private-Network: true" },
        )
    }

    @Test
    fun captionRemoteIntentMergesTrackAndStyleFlags() {
        val empty = CastCaptionRemoteIntent()
        assertTrue(empty.isEmpty)
        val tracks = castCaptionIntentMerge(empty, selectTracks = true)
        assertTrue(tracks.selectTracks)
        assertFalse(tracks.applyStyle)
        assertFalse(tracks.isEmpty)
        val both = castCaptionIntentMerge(tracks, applyStyle = true)
        assertTrue(both.selectTracks)
        assertTrue(both.applyStyle)
        // Later style-only tap keeps the pending track select.
        val kept = castCaptionIntentMerge(
            CastCaptionRemoteIntent(selectTracks = true),
            selectTracks = false,
            applyStyle = true,
        )
        assertTrue(kept.selectTracks)
        assertTrue(kept.applyStyle)
    }

    @Test
    fun volumeRemoteIntentMergesLatestLevelAndMute() {
        val empty = CastVolumeRemoteIntent()
        assertTrue(empty.isEmpty)
        val vol = castVolumeIntentMerge(empty, applyVolume = true, level = 0.42f)
        assertTrue(vol.applyVolume)
        assertFalse(vol.applyMute)
        assertEquals(0.42f, vol.level, 0.0001f)
        assertFalse(vol.isEmpty)
        // Rapid gesture keeps latest level; mute OR-merges.
        val raised = castVolumeIntentMerge(vol, applyVolume = true, level = 0.88f)
        assertEquals(0.88f, raised.level, 0.0001f)
        val withMute = castVolumeIntentMerge(
            raised,
            applyVolume = false,
            applyMute = true,
            muted = false,
        )
        assertTrue(withMute.applyVolume)
        assertEquals(0.88f, withMute.level, 0.0001f)
        assertTrue(withMute.applyMute)
        assertFalse(withMute.muted)
        // Level clamps to 0..1.
        val clamped = castVolumeIntentMerge(empty, applyVolume = true, level = 3f)
        assertEquals(1f, clamped.level, 0.0001f)
    }

    @Test
    fun textTrackStyleMapsCaptionStudio() {
        assertEquals(1.0f, castFontScaleFromSp(18f), 0.001f)
        assertEquals(0.5f, castFontScaleFromSp(9f), 0.001f)
        assertEquals(2.5f, castFontScaleFromSp(80f), 0.001f)
        assertEquals(
            com.google.android.gms.cast.TextTrackStyle.EDGE_TYPE_OUTLINE,
            castMapEdgeType(1),
        )
        assertEquals(
            com.google.android.gms.cast.TextTrackStyle.FONT_FAMILY_SERIF,
            castMapFontFamily("Serif"),
        )
        val style = castTextTrackStyle(
            foregroundColor = 0xFFF2F2F2.toInt(),
            backgroundColor = 0,
            windowColor = 0x8C000000.toInt(),
            edgeType = 1,
            sizeSp = 18f,
            bold = true,
            italic = true,
            typeface = "Sans",
        )
        assertEquals(1.0f, style.fontScale, 0.001f)
        assertEquals(
            com.google.android.gms.cast.TextTrackStyle.FONT_STYLE_BOLD_ITALIC,
            style.fontStyle,
        )
        assertEquals(
            com.google.android.gms.cast.TextTrackStyle.WINDOW_TYPE_NORMAL,
            style.windowType,
        )
    }

    @Test
    fun mediaInfoWithoutCustomDataRebuildsMediaItem() {
        assertTrue(castCanUseStockMediaItemRoundTrip(customDataPresent = true))
        assertFalse(castCanUseStockMediaItemRoundTrip(customDataPresent = false))
        val spec = castRebuiltMediaSpec(
            contentUrl = "http://192.168.1.10:8765/play.m3u8",
            contentId = "http://192.168.1.10:8765/play.m3u8",
            contentType = CAST_HLS_CONTENT_TYPE,
            title = "Spy x Family",
            subtitle = "Episode 7",
        )
        requireNotNull(spec)
        assertEquals("http://192.168.1.10:8765/play.m3u8", spec.uri)
        assertEquals(CAST_HLS_CONTENT_TYPE, spec.mimeType)
        assertEquals("Spy x Family", spec.title)
        assertEquals("Episode 7", spec.subtitle)
    }

    @Test
    fun mediaInfoRoundTripFallsBackToContentIdAndInfersHlsMime() {
        val spec = castRebuiltMediaSpec(
            contentUrl = null,
            contentId = "http://phone.local/cast/master.m3u8",
            contentType = null,
            title = null,
            subtitle = null,
        )
        requireNotNull(spec)
        assertEquals("http://phone.local/cast/master.m3u8", spec.uri)
        assertEquals(
            androidx.media3.common.MimeTypes.APPLICATION_M3U8,
            spec.mimeType,
        )
        assertNull(castRebuiltMediaSpec(null, null, null, null, null))
    }
}
