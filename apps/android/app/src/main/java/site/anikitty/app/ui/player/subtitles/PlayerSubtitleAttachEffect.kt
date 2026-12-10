// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.delay
import site.anikitty.app.cast.castPhoneCaptionAttachAllowed
import site.anikitty.app.cast.castPhoneShouldApplyMedia
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.SubtitleLibrary
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.libraryCaptionsOrEmpty

/**
 * Library caption fetch + late SoftReplace / HardReload attach. Keeps the
 * PlayerScreen monolith from owning another 150 lines of Media3 side effects.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun PlayerSubtitleAttachEffects(
    anilistId: Int,
    episode: Int,
    providerSubtitles: List<SubtitleTrack>,
    sourceUrl: String?,
    librarySubtitles: MutableState<List<SubtitleTrack>>,
    captionsLoading: MutableState<Boolean>,
    ccPhase: MutableState<SubtitleAttachPhase>,
    player: ExoPlayer?,
    trackSelector: DefaultTrackSelector?,
    pipeline: PlaybackPipeline?,
    playbackSource: PlayableSource?,
    isCasting: Boolean,
    castAttachStarted: Boolean,
    castPending: Boolean,
    castClientGaveUp: Boolean,
    castMediaCommitted: Boolean,
    selectedTextId: String,
    textOptions: List<TextOption>,
    subsEnabled: Boolean,
    subShiftMs: Int,
    onApplyTextSelection: (DefaultTrackSelector, String, List<TextOption>, Boolean) -> Unit,
) {
    LaunchedEffect(anilistId, episode, sourceUrl) {
        val provider = providerSubtitles
        val peeked = SubtitleLibrary.peek(anilistId, episode)
        librarySubtitles.value = captionsAfterPeek(provider, peeked)
        if (shouldFetchLibraryCaptions(peeked, anilistId, episode)) {
            captionsLoading.value = true
            ccPhase.value = SubtitleAttachPhase.Fetch
            val beforeUrls = librarySubtitles.value.map { it.url }
            val fetched = libraryCaptionsOrEmpty(anilistId, episode)
            val merged = mergeSubtitleTracks(provider, fetched)
            librarySubtitles.value = merged
            captionsLoading.value = false
            ccPhase.value = subtitleAttachPhaseAfterFetch(beforeUrls, merged)
        } else {
            captionsLoading.value = false
            if (librarySubtitles.value.isEmpty()) {
                ccPhase.value = SubtitleAttachPhase.Idle
            }
        }
    }

    // Do NOT key quiet inputs — cast-end would SoftReplace the pre-cast READY
    // item before playlist setMediaItem. Gate only; bake captions on apply.
    // subShiftMs IS keyed: moving the subtitle timing re-times the sidecar, so
    // the configs have to be rebuilt and swapped in without a reload.
    LaunchedEffect(player, librarySubtitles.value, playbackSource?.url, subShiftMs) {
        val applyMedia = castPhoneShouldApplyMedia(
            casting = isCasting,
            handoff = castAttachStarted && !isCasting && !castClientGaveUp,
            pending = castPending && !castClientGaveUp,
            receiverReady = castMediaCommitted,
        )
        val exo = player ?: return@LaunchedEffect
        val tracks = librarySubtitles.value
        if (tracks.isEmpty()) {
            if (ccPhase.value != SubtitleAttachPhase.Fetch) {
                ccPhase.value = SubtitleAttachPhase.Idle
            }
            return@LaunchedEffect
        }
        var expectedUri = playbackSource?.url ?: return@LaunchedEffect
        if (
            !castPhoneCaptionAttachAllowed(
                applyMedia = applyMedia,
                liveUri = exo.currentMediaItem?.localConfiguration?.uri?.toString(),
                wantUrl = expectedUri,
            )
        ) {
            ccPhase.value = subtitleAttachPhaseAfterSkip(
                hadTracks = true,
                current = ccPhase.value,
            )
            return@LaunchedEffect
        }
        val configs = tracks.mapIndexedNotNull { index, track ->
            subtitleConfiguration(track, default = index == 0, shiftMs = subShiftMs)
        }
        if (configs.isEmpty()) {
            if (ccPhase.value != SubtitleAttachPhase.Fetch) {
                ccPhase.value = SubtitleAttachPhase.Idle
            }
            return@LaunchedEffect
        }
        val nextUris = configs.map { it.uri.toString() }
        var guard = 0
        while (guard < SUBTITLE_ATTACH_MAX_POLLS && !subtitleAttachMayProceed(exo.playbackState)) {
            delay(SUBTITLE_ATTACH_POLL_MS)
            guard++
        }
        var rearms = 0
        while (true) {
            val live = exo.currentMediaItem ?: run {
                ccPhase.value = SubtitleAttachPhase.Idle
                return@LaunchedEffect
            }
            val liveUri = live.localConfiguration?.uri?.toString()
            val already = live.localConfiguration?.subtitleConfigurations.orEmpty()
                .map { it.uri.toString() }
            val action = subtitleAttachAction(
                expectedUri = expectedUri,
                liveUri = liveUri,
                liveItemPresent = true,
                existingUris = already,
                nextUris = nextUris,
                playbackState = exo.playbackState,
                itemIndex = exo.currentMediaItemIndex,
                mediaItemCount = exo.mediaItemCount,
            )
            when (action) {
                SubtitleAttachAction.None -> {
                    subtitleAttachPhaseAfterAction(action, ccPhase.value)?.let {
                        ccPhase.value = it
                    }
                    return@LaunchedEffect
                }
                SubtitleAttachAction.ReArm -> {
                    if (rearms >= SUBTITLE_ATTACH_MAX_REARMS) {
                        ccPhase.value = SubtitleAttachPhase.Idle
                        return@LaunchedEffect
                    }
                    val nextExpected = subtitleAttachUriKey(liveUri)
                    if (nextExpected.isEmpty()) {
                        ccPhase.value = SubtitleAttachPhase.Idle
                        return@LaunchedEffect
                    }
                    ccPhase.value = subtitleAttachPhaseDuringRearm(ccPhase.value)
                    expectedUri = nextExpected
                    rearms++
                    continue
                }
                SubtitleAttachAction.SoftReplace,
                SubtitleAttachAction.HardReload,
                -> {
                    subtitleAttachPhaseAfterAction(action, ccPhase.value)?.let {
                        ccPhase.value = it
                    }
                    val resume = exo.playWhenReady
                    playbackSource?.let { pipeline?.apply(it) }
                    val updated = live.buildUpon().setSubtitleConfigurations(configs).build()
                    when (action) {
                        SubtitleAttachAction.SoftReplace ->
                            exo.replaceMediaItem(exo.currentMediaItemIndex, updated)
                        SubtitleAttachAction.HardReload -> {
                            exo.setMediaItem(updated, false)
                            exo.prepare()
                            exo.playWhenReady = resume
                        }
                        else -> Unit
                    }
                    trackSelector?.let { selector ->
                        onApplyTextSelection(selector, selectedTextId, textOptions, subsEnabled)
                    }
                    ccPhase.value = SubtitleAttachPhase.Ready
                    return@LaunchedEffect
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
internal fun subtitleConfiguration(
    track: SubtitleTrack,
    default: Boolean = false,
    shiftMs: Int = 0,
): MediaItem.SubtitleConfiguration? {
    val uri = track.playableUri() ?: return null
    val mime = track.resolvedMime()
    return MediaItem.SubtitleConfiguration.Builder(subShiftUri(uri, shiftMs))
        .setMimeType(mime)
        .setLanguage(track.language ?: "en")
        .setLabel(track.label)
        .setSelectionFlags(if (default) C.SELECTION_FLAG_DEFAULT else 0)
        .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
        .build()
}
