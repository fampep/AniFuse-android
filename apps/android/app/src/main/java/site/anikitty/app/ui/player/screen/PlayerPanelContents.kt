// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.ui.components.stageFrosted
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySans

/**
 * Blur-only frost for the Sources & Quality sheet. The plate colour and its
 * hairline are painted by the caller, so the sheet still reads correctly when
 * the stage has no haze source registered behind the menu.
 */
private val SourcesSheetFrost = HazeStyle(
    backgroundColor = Color.Transparent,
    tint = HazeTint(Color.Transparent),
    blurRadius = 18.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.Transparent),
)

/** v3 Sources & Quality sheet geometry: 262dp wide, radius 14dp, 11dp x 12dp. */
private val SourcesSheetWidth = 262.dp
private val SourcesSheetShape = RoundedCornerShape(14.dp)

/** The page the settings sheet shows for the current menu panel. */
@Composable
internal fun PlayerPanelContents(ctx: PlayerScreenContext, menuActions: PlayerMenuActions) {
    val title = ctx.title
    val episode = ctx.episode
    val anilistId = ctx.anilistId
    val onToggleWatched = ctx.onToggleWatched
    val onNextEpisode = ctx.onNextEpisode
    val totalEpisodes = ctx.totalEpisodes
    val watchedThrough = ctx.watchedThrough
    val audio = ctx.audio
    val isMovie = ctx.isMovie
    val onPickEpisode = ctx.onPickEpisode
    val onPickAudio = ctx.onPickAudio
    val fallbackArt = ctx.fallbackArt
    val affinitySeedHosts = ctx.affinitySeedHosts
    val context = ctx.context
    val displaySlides = ctx.displaySlides
    val playerPrefs = ctx.playerPrefs
    val audioManager = ctx.audioManager
    val source = ctx.source
    val downloadScope = ctx.downloadScope
    val player = ctx.player
    val activePlayer = ctx.activePlayer
    val playhead = ctx.playhead
    val qualityLabel = ctx.qualityLabel
    val subLabel = ctx.subLabel
    val castBlocks = ctx.castBlocks
    var controlsVisible by ctx.controlsVisibleState
    var durationMs by ctx.durationMsState
    var playlist by ctx.playlistState
    var sourceIndex by ctx.sourceIndexState
    var shadowList by ctx.shadowListState
    var shadowHost by ctx.shadowHostState
    var panel by ctx.panelState
    var sourcePanelFocus by ctx.sourcePanelFocusState
    var episodeJumpFocus by ctx.episodeJumpFocusState
    var resizeMode by ctx.resizeModeState
    var subStyle by ctx.subStyleState
    var subsEnabled by ctx.subsEnabledState
    var selectedTextId by ctx.selectedTextIdState
    var textOptions by ctx.textOptionsState
    var selectedVideoId by ctx.selectedVideoIdState
    var renderedHeight by ctx.renderedHeightState
    var videoOptions by ctx.videoOptionsState
    var selectedAudioId by ctx.selectedAudioIdState
    var audioOptions by ctx.audioOptionsState
    var autoSkip by ctx.autoSkipState
    var autoSkipCredits by ctx.autoSkipCreditsState
    var playbackSpeed by ctx.playbackSpeedState
    var volumeBoost by ctx.volumeBoostState
    var autoNext by ctx.autoNextState
    var seekStepSeconds by ctx.seekStepSecondsState
    var subShiftMs by ctx.subShiftMsState
    var swipeTravelId by ctx.swipeTravelState
    var isCasting by ctx.isCastingState
    var mediaVolume by ctx.mediaVolumeState
    var mediaVolumeMax by ctx.mediaVolumeMaxState
    var playbackEnded by ctx.playbackEndedState
    var sleepChoice by ctx.sleepChoiceState
    var sleepArmedAt by ctx.sleepArmedAtState
    var sleepRemainingMs by ctx.sleepRemainingMsState
    var sleepNote by ctx.sleepNoteState
    var hostHealthTick by ctx.hostHealthTickState
    var librarySubtitles by ctx.librarySubtitlesState
    var captionsLoading by ctx.captionsLoadingState
    var volumeHintDismissed by ctx.volumeHintDismissedState
    var shadowPrefetchHot by ctx.shadowPrefetchHotState
    var shelfMinutes by ctx.shelfMinutesState
    var pipEnabled by ctx.pipEnabledState
    var nightMode by ctx.nightModeState
    var tvShortcutHint by ctx.tvShortcutHintState
    val television = ctx.television
    fun shadowReadyNow(leaveOffline: Boolean = false): Boolean = ctx.actions.shadowReadyNowLocal(leaveOffline)
    fun swapToShadow(resumeMs: Long, leaveOffline: Boolean = false): Boolean = ctx.actions.swapToShadowLocal(resumeMs, leaveOffline)
    fun pickQuality(index: Int): Unit = ctx.actions.pickQualityLocal(index)
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 840
    when (panel) {
        PlayerMenuPage.None -> Unit
        PlayerMenuPage.Root -> PlayerSettingsRoot(
            compact = compact,
            playbackSpeed = playbackSpeed,
            sourcesValue = source?.serverName?.takeIf { it.isNotBlank() }
                ?: source?.label?.takeIf { it.isNotBlank() }
                ?: if (playlist.isNotEmpty()) {
                    "Source ${sourceIndex + 1} of ${playlist.size}"
                } else {
                    "None"
                },
            qualityLabel = qualityLabel,
            audioValue = audioOptions.firstOrNull { it.id == selectedAudioId }?.label
                ?: audioOptions.firstOrNull { it.selectedByPlayer }?.label
                ?: if (audio == "dub") "Dub" else "Sub",
            volumeBoost = volumeBoost,
            autoSkip = autoSkip,
            autoSkipCredits = autoSkipCredits,
            autoNext = autoNext,
            seekStepSeconds = seekStepSeconds,
            swipeTravelLabel = playerSwipeTravel(swipeTravelId).label,
            subLabel = subLabel,
            showEpisodes = !isMovie && onPickEpisode != null && totalEpisodes > 1,
            episode = episode,
            showNext = onNextEpisode != null && episode < totalEpisodes,
            resizeMode = resizeMode,
            sleepChoice = sleepChoice,
            sleepRemainingMs = sleepRemainingMs,
            playbackEnded = playbackEnded,
            castBlocks = castBlocks,
            pipEnabled = pipEnabled,
            nightMode = nightMode,
            television = television,
            menuActions = menuActions,
            onAutoSkip = { value ->
                autoSkip = value
                playerPrefs.edit().putBoolean("auto_skip", value).apply()
            },
            onAutoSkipCredits = { value ->
                autoSkipCredits = value
                playerPrefs.edit().putBoolean("auto_skip_credits", value).apply()
            },
            onAutoNext = { value ->
                autoNext = value
                playerPrefs.edit().putBoolean("auto_next", value).apply()
            },
            onPipEnabled = { value ->
                pipEnabled = value
                PipPreference.setEnabled(context, value)
            },
            onNightMode = { value ->
                nightMode = value
                playerPrefs.edit().putBoolean(NIGHT_MODE_KEY, value).apply()
            },
            onShowShortcuts = {
                // Close the sheet first so the list is not drawn under it.
                panel = PlayerMenuPage.None
                tvShortcutHint = true
            },
            onOpenSources = {
                sourcePanelFocus = true
                panel = PlayerMenuPage.Quality
            },
            onOpenQuality = {
                sourcePanelFocus = false
                panel = PlayerMenuPage.Quality
            },
        )
        PlayerMenuPage.Seek -> PlayerSeekStepPage(
            seekStepSeconds = seekStepSeconds,
            onSelect = { seconds ->
                seekStepSeconds = seconds
                // Same key Settings → Playback writes, so both surfaces agree.
                playerPrefs.edit().putInt("seek_step_seconds", seconds).apply()
            },
        )
        PlayerMenuPage.Gesture -> PlayerSwipeTravelPage(
            travelId = swipeTravelId,
            onSelect = { id ->
                swipeTravelId = id
                // Remembered in the same prefs file the rest of the player uses.
                playerPrefs.edit().putInt(PLAYER_SWIPE_TRAVEL_KEY, id).apply()
            },
        )
        PlayerMenuPage.Speed -> PlayerSpeedPage(
            playbackSpeed = playbackSpeed,
            resizeMode = resizeMode,
            onSpeed = { playbackSpeed = it },
            onResize = { resizeMode = it },
        )
        PlayerMenuPage.Quality -> {
            val resolutions = stickyGlassResolutions(
                options = videoOptions,
                selectedId = selectedVideoId,
                casting = isCasting,
                theaterFallback = castTheaterVideoOptions(),
            )
            val resolutionBlock = @Composable {
                GlassResolutionChipRow(
                    options = resolutions.map { opt ->
                        val raw = if (isCasting && opt.id != "auto") {
                            "${opt.label} · Cast"
                        } else {
                            opt.label
                        }
                        // Selected Auto shows live ABR rung (Auto · 1080p)
                        // so the sheet matches the theater dock mid-episode.
                        opt.id to glassResolutionOptionLabel(
                            id = opt.id,
                            rawLabel = raw,
                            selectedId = selectedVideoId,
                            renderedHeight = renderedHeight,
                        )
                    },
                    selectedId = selectedVideoId,
                    onSelect = {
                        selectedVideoId = it
                        // Explicit chip tap — remember it for this show.
                        ShowTrackPrefs.rememberVideo(context, anilistId, it)
                    },
                )
            }
            val sourcesBlock = @Composable {
                if (playlist.isNotEmpty()) {
                    // Playing row stays LEAD on top; mirrors race-dock by live score.
                    val sourceRows = remember(playlist, sourceIndex, hostHealthTick) {
                        glassSourceRowsOrdered(
                            count = playlist.size,
                            playingIndex = sourceIndex,
                        ) { index ->
                            PlaybackHostHealth.score(playableHost(playlist[index].url))
                        }
                    }
                    sourceRows.forEach { index ->
                        // Key by playlist index — not visual slot — so live
                        // race-dock reorders keep TV focus on the same mirror.
                        key(glassSourceRowKey(index)) {
                            val src = playlist[index]
                            val host = playableHost(src.url)
                            val rtt = PlaybackHostHealth.latencyMs(host)
                            val score = PlaybackHostHealth.score(host)
                            GlassSourceCard(
                                title = src.label.ifBlank {
                                    src.serverName?.takeIf { it.isNotBlank() } ?: "Source ${index + 1}"
                                },
                                meta = glassSourceMetaLine(
                                    serverName = src.serverName,
                                    quality = src.quality,
                                    audio = src.audio,
                                    subtitleFallback = src.subtitles.joinToString(", ") { it.label }
                                        .takeIf { src.subtitles.isNotEmpty() },
                                ),
                                rttLabel = glassSourcePulseLabel(
                                    selected = index == sourceIndex,
                                    latencyMs = rtt,
                                    score = score,
                                    cold = score < 0,
                                ) ?: glassSourceRttLabel(rtt),
                                selected = index == sourceIndex,
                                onClick = { pickQuality(index) },
                            )
                        }
                    }
                    // Armed shadow — visible failover, not a silent swap.
                    if (shadowReadyNow() && shadowList.isNotEmpty()) {
                        val standby = shadowList.first()
                        val standbyRtt = PlaybackHostHealth.latencyMs(shadowHost.orEmpty())
                        GlassSourceCard(
                            title = standby.label.ifBlank {
                                standby.serverName?.takeIf { it.isNotBlank() } ?: "Standby"
                            },
                            meta = glassShadowStandbyMeta(
                                serverName = standby.serverName,
                                quality = standby.quality,
                                audio = standby.audio,
                                prefetchHot = shadowPrefetchHot,
                            ),
                            rttLabel = glassShadowStandbyPrefetchLabel(
                                standbyRtt,
                                prefetchHot = shadowPrefetchHot,
                            ),
                            selected = false,
                            onClick = {
                                // Same resume policy as pickQuality — not stale positionMs.
                                swapToShadow(
                                    glassStandbyResumeMs(
                                        playerPositionMs = activePlayer?.currentPosition,
                                        playheadMs = playhead.ms,
                                    ),
                                )
                                panel = PlayerMenuPage.None
                            },
                        )
                    }
                }
            }
            // v3 Sources & Quality sheet: one 262dp floating glass panel. The host
            // anchors it bottom-right over the video; a long mirror list scrolls
            // inside the panel instead of growing off the top of the screen.
            Column(
                modifier = Modifier
                    .width(SourcesSheetWidth)
                    .heightIn(max = 320.dp)
                    .stageFrosted(
                        shape = SourcesSheetShape,
                        style = SourcesSheetFrost,
                        stroke = Color.Transparent,
                        strokeWidth = 0.dp,
                    )
                    .background(Color(0xD10E0E0F), SourcesSheetShape)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), SourcesSheetShape)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                Text(
                    text = "SOURCES & QUALITY",
                    color = KittyMono.Silver,
                    fontSize = 11.sp,
                    fontWeight = FontWeight(750),
                    fontFamily = KittySans,
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 9.dp),
                )
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (sourcePanelFocus) {
                        sourcesBlock()
                        resolutionBlock()
                    } else {
                        resolutionBlock()
                        sourcesBlock()
                    }
                }
            }
        }
        PlayerMenuPage.Subs -> {
            if (onPickAudio != null) {
                PlayerMenuSectionLabel("Audio")
                GlassResolutionChipRow(
                    options = listOf("sub" to "Sub", "dub" to "Dub"),
                    selectedId = glassAudioModeSelectedId(audio),
                    onSelect = { id ->
                        selectedAudioId = "auto"
                        ShowTrackPrefs.rememberAudio(context, anilistId, "auto")
                        onPickAudio.invoke(id)
                    },
                )
            }
            PlayerMenuSectionLabel("Subtitles")
            val catalogEntries = remember(librarySubtitles, textOptions, playlist, sourceIndex) {
                val providerPairs = playlist.mapIndexed { index, src ->
                    val name = src.serverName?.takeIf { it.isNotBlank() }
                        ?: src.label.takeIf { it.isNotBlank() }
                        ?: "source-$index"
                    name to src.subtitles
                }
                val fromOptions = textOptions
                    .filter { it.id != "off" && it.id != "auto" }
                    .map { opt ->
                        val matched = librarySubtitles.firstOrNull {
                            stableTextId(it.language, it.label) == opt.id
                        }
                        SubtitleCatalogCandidate(
                            track = SubtitleTrack(
                                url = matched?.url.orEmpty(),
                                label = opt.label,
                                language = languageFromTextOptionId(opt.id) ?: matched?.language,
                                sourceId = matched?.sourceId,
                                source = matched?.source,
                                ageLabel = matched?.ageLabel,
                                resolvedAtMs = matched?.resolvedAtMs ?: 0L,
                                contentHash = matched?.contentHash,
                                mimeType = matched?.mimeType,
                            ),
                            sourceId = matched?.sourceId?.takeIf { it.isNotBlank() } ?: "player",
                            sourceLabel = matched?.source?.takeIf { it.isNotBlank() } ?: "Player",
                            resolvedAtMs = matched?.resolvedAtMs ?: 0L,
                            contentHash = matched?.contentHash,
                        )
                    }
                    .filter { it.track.url.isNotEmpty() || it.track.label.isNotBlank() }
                dedupeSubtitleCatalog(
                    aggregateSubtitleCandidates(
                        providerBySource = providerPairs,
                        library = librarySubtitles,
                        librarySourceId = "sub-anikitty",
                        librarySourceLabel = "sub.anikitty.moe",
                        catalogRows = fromOptions,
                    ),
                )
            }
            PlayerSubtitlePage(
                entries = catalogEntries,
                selectedId = glassSubsSelectedCaptionId(subsEnabled, selectedTextId),
                subsEnabled = subsEnabled,
                loading = captionsLoading,
                onSelect = { on, sel ->
                    subsEnabled = on
                    selectedTextId = sel
                    // Explicit chip tap — remember it for this show.
                    ShowTrackPrefs.rememberText(context, anilistId, sel, on)
                },
            )
            PlayerMenuSectionLabel("Style")
            CaptionPreview(subStyle)
            Spacer(modifier = Modifier.height(10.dp))
            SubtitleSizePanel(style = subStyle, onChange = { subStyle = it }, compact = true)
            SubtitleTimingPanel(style = subStyle, onChange = { subStyle = it }, compact = true)
            SubtitleDelayPanel(
                shiftMs = subShiftMs,
                onChange = { next ->
                    subShiftMs = next
                    // Explicit pick — remember it for this show.
                    ShowTrackPrefs.rememberSubShift(context, anilistId, next)
                },
            )
            CaptionColorSwatches(style = subStyle, onChange = { subStyle = it })
            CaptionEdgeChips(style = subStyle, onChange = { subStyle = it })
            SubtitleBackgroundPanel(style = subStyle, onChange = { subStyle = it }, compact = true)
        }
        PlayerMenuPage.Size -> {
            SubtitleSizePanel(
                style = subStyle,
                onChange = { subStyle = it },
            )
        }
        PlayerMenuPage.Timing -> {
            SubtitleTimingPanel(
                style = subStyle,
                onChange = { subStyle = it },
            )
        }
        PlayerMenuPage.Volume -> PlayerVolumeBoostPage(
            volumeBoost = volumeBoost,
            onSelect = { volumeBoost = it },
        )
        PlayerMenuPage.Audio -> PlayerAudioPage(
            audio = audio,
            selectedAudioId = selectedAudioId,
            audioOptions = audioOptions,
            showOutput = !isCasting && audioManager != null,
            mediaVolume = mediaVolume,
            mediaVolumeMax = mediaVolumeMax,
            onPickAudio = onPickAudio,
            onSelectAudio = {
                selectedAudioId = it
                // Explicit chip tap — remember it for this show.
                ShowTrackPrefs.rememberAudio(context, anilistId, it)
            },
            onVolumePercent = { level ->
                val target = (mediaVolumeMax * level / 100f)
                    .toInt().coerceIn(0, mediaVolumeMax.coerceAtLeast(0))
                runCatching {
                    audioManager?.setStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        target,
                        0,
                    )
                }
                mediaVolume = target
                volumeHintDismissed = true
            },
        )
        PlayerMenuPage.Color -> {
            CaptionColorSwatches(style = subStyle, onChange = { subStyle = it })
        }
        PlayerMenuPage.Edge -> {
            CaptionPreview(subStyle)
            Spacer(modifier = Modifier.height(12.dp))
            CaptionEdgeChips(style = subStyle, onChange = { subStyle = it })
        }
        PlayerMenuPage.Background -> {
            SubtitleBackgroundPanel(
                style = subStyle,
                onChange = { subStyle = it },
            )
        }
        PlayerMenuPage.Resize -> PlayerResizePage(
            resizeMode = resizeMode,
            onSelect = { resizeMode = it },
        )
        PlayerMenuPage.Sleep -> PlayerSleepPage(
            sleepChoice = sleepChoice,
            remainingMs = sleepRemainingMs,
            onSelect = { value ->
                sleepNote = null
                sleepChoice = value
                // The deadline lives outside the screen so the timer keeps
                // running when the player is closed.
                sleepArmedAt = SleepTimer.arm(context, value)
            },
        )
        PlayerMenuPage.Episodes -> {
            val fraction = if (durationMs > 0L && shelfMinutes >= 0) {
                (1f - (shelfMinutes * 60_000f / durationMs.toFloat())).coerceIn(0f, 1f)
            } else {
                0f
            }
            EpisodeSelectorPanel(
                episode = episode,
                totalEpisodes = totalEpisodes.coerceAtLeast(1),
                watchedThrough = watchedThrough,
                positionFraction = fraction,
                slides = displaySlides,
                fallbackArt = fallbackArt,
                minutesLeft = shelfMinutes.takeIf { it >= 0 },
                anilistId = anilistId,
                onPick = { picked ->
                    // The clicked episode button is the focused node. Removing
                    // the panel in this click disposes it mid-gesture and crashes.
                    if (picked != episode) {
                        onPickEpisode?.invoke(picked)
                    }
                    episodeJumpFocus = false
                    controlsVisible = true
                    downloadScope.launch {
                        yield()
                        panel = PlayerMenuPage.None
                    }
                },
                onToggleWatched = onToggleWatched,
                requestJumpFocus = episodeJumpFocus,
                fillerEpisodes = remember(anilistId) {
                    site.anikitty.app.data.filler.FillerCatalog.fillerSet(context, anilistId)
                },
            )
        }
    }
}
