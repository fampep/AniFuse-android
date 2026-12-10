// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import site.anikitty.app.cast.safeSeekTarget
import site.anikitty.app.cast.seekPlayerCastAware
import site.anikitty.app.ui.tv.awaitTvFocus

/** The control layers: lock pill, theater chrome with its settings sheet, gesture hint and skip chip. */
@Composable
internal fun BoxScope.PlayerStageControls(ctx: PlayerScreenContext, menuActions: PlayerMenuActions) {
    val title = ctx.title
    val episode = ctx.episode
    val onDismiss = ctx.onDismiss
    val onNextEpisode = ctx.onNextEpisode
    val totalEpisodes = ctx.totalEpisodes
    val audio = ctx.audio
    val isMovie = ctx.isMovie
    val onPickEpisode = ctx.onPickEpisode
    val episodeSlides = ctx.episodeSlides
    val context = ctx.context
    val playerPrefs = ctx.playerPrefs
    val seekStepMs = ctx.seekStepMs
    val castHelper = ctx.castHelper
    val castRouteReason = ctx.castRouteReason
    val source = ctx.source
    val downloadAction = ctx.downloadAction
    val television = ctx.television
    val theater = ctx.theater
    val menuFocusGate = ctx.menuFocusGate
    val mediaVolumeSilent = ctx.mediaVolumeSilent
    val previewEngine = ctx.previewEngine
    val player = ctx.player
    val activePlayer = ctx.activePlayer
    val playhead = ctx.playhead
    val showEndAutoplay = ctx.showEndAutoplay
    val activeSkip = ctx.activeSkip
    val qualityLabel = ctx.qualityLabel
    val castChromeUp = ctx.castChromeUp
    val castScreenUp = ctx.castScreenUp
    val castBlocks = ctx.castBlocks
    var titleLogo by ctx.titleLogoState
    var error by ctx.errorState
    var playing by ctx.playingState
    var controlsVisible by ctx.controlsVisibleState
    var positionMs by ctx.positionMsState
    var durationMs by ctx.durationMsState
    var scrubbing by ctx.scrubbingState
    var scrubValue by ctx.scrubValueState
    var skipTimes by ctx.skipTimesState
    var didSeekStart by ctx.didSeekStartState
    var resumeAtMs by ctx.resumeAtMsState
    var allowHistoryFallback by ctx.allowHistoryFallbackState
    var panel by ctx.panelState
    var sourcePanelFocus by ctx.sourcePanelFocusState
    var episodeJumpFocus by ctx.episodeJumpFocusState
    var subsEnabled by ctx.subsEnabledState
    var selectedTextId by ctx.selectedTextIdState
    var selectedAudioId by ctx.selectedAudioIdState
    var audioOptions by ctx.audioOptionsState
    var playerViewRef by ctx.playerViewRefState
    var showGestureHint by ctx.showGestureHintState
    var playbackSpeed by ctx.playbackSpeedState
    var swallowCenterClick by ctx.swallowCenterClickState
    var controlsLocked by ctx.controlsLockedState
    var buffering by ctx.bufferingState
    var isCasting by ctx.isCastingState
    var castHint by ctx.castHintState
    var castWarmReady by ctx.castWarmReadyState
    var castSeekArmedAt by ctx.castSeekArmedAtState
    var phoneSeekArmedAt by ctx.phoneSeekArmedAtState
    var playbackEnded by ctx.playbackEndedState
    var sleepChoice by ctx.sleepChoiceState
    var sleepRemainingMs by ctx.sleepRemainingMsState
    var librarySubtitles by ctx.librarySubtitlesState
    var captionsLoading by ctx.captionsLoadingState
    var muted by ctx.mutedState
    var nearEndOffer by ctx.nearEndOfferState
    var inPip by ctx.inPipState
    var pipEnabled by ctx.pipEnabledState
    fun leaveTheater(): Unit = ctx.actions.leaveTheaterLocal()
    fun goNextEpisode(): Unit = ctx.actions.goNextEpisodeLocal()
    fun goPreviousEpisode(): Unit = ctx.actions.goPreviousEpisodeLocal()
    fun toggleMute(): Unit = ctx.actions.toggleMuteLocal()
    fun seekBy(deltaMs: Long, revealControls: Boolean = true): Unit = ctx.actions.seekByLocal(deltaMs, revealControls)
    fun skipTo(endMs: Long): Unit = ctx.actions.skipToLocal(endMs)
    fun enterPip(): Unit = ctx.actions.enterPipLocal()
    fun toggleOnScreen(): Unit = ctx.actions.toggleOnScreenLocal()
    if (!inPip && controlsLocked) {
        val unlockFocus = remember { FocusRequester() }
        val unlockShape = RoundedCornerShape(999.dp)
        // Phone: the sentence covers the picture, so it folds to a lock icon.
        // A tap on the picture brings the sentence back. TV keeps the sentence.
        var lockHint by remember { mutableStateOf(true) }
        LaunchedEffect(controlsLocked, controlsVisible, television) {
            if (television) {
                lockHint = true
                return@LaunchedEffect
            }
            lockHint = true
            kotlinx.coroutines.delay(2_800)
            lockHint = false
        }
        LaunchedEffect(television, controlsLocked, lockHint) {
            if (television && controlsLocked && lockHint) awaitTvFocus(unlockFocus)
        }
        Box(
            Modifier
                .fillMaxSize()
                .clickable { lockHint = true },
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 16.dp)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .focusRequester(unlockFocus)
                .playerFocusCue(unlockShape)
                .clip(unlockShape)
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), unlockShape)
                .clickable {
                    controlsLocked = false
                    controlsVisible = true
                }
                .padding(
                    horizontal = if (lockHint) 14.dp else 11.dp,
                    vertical = if (lockHint) 10.dp else 11.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (lockHint) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                contentDescription = "Unlock controls",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            if (lockHint) {
                Spacer(Modifier.width(8.dp))
                Text(
                    if (television) "Controls locked · select to unlock" else "Controls locked · tap to unlock",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }

    val chromeVisible = !inPip && theater && !controlsLocked &&
        (controlsVisible || error != null || panel != PlayerMenuPage.None)
    // The whole control layer fades and slides as one piece, on the shared clock.
    val reducedChrome = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = chromeVisible,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedChrome) { -it / 12 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedChrome) { -it / 12 },
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Phone theater (local + cast): AniFuse glass chrome only.
            // Opening a menu hides chrome under PlayerMenuFrame.
            val phoneChrome = !television && panel == PlayerMenuPage.None
            if (phoneChrome) {
                // The chip should agree with the Audio sheet: show the
                // selected embedded track's name when it has one, not a
                // stale global Sub/Dub label.
                val selectedTrack = audioOptions
                    .firstOrNull {
                        it.id == selectedAudioId ||
                            (selectedAudioId == "auto" && it.selectedByPlayer)
                    }
                    ?.label
                    ?.substringBefore(" ·")
                    ?.trim()
                    ?.takeIf {
                        it.isNotEmpty() &&
                            !it.equals("Audio", ignoreCase = true) &&
                            !it.startsWith("Track", ignoreCase = true)
                    }
                val audioDisplay = selectedTrack ?: if (audio == "dub") "Dub" else "Sub"
                val subsAgeHint = remember(
                    librarySubtitles,
                    captionsLoading,
                    subsEnabled,
                    selectedTextId,
                ) {
                    val nowMs = System.currentTimeMillis()
                    glassSubsActionPillAgeHint(
                        subsEnabled = subsEnabled,
                        selectedTextId = selectedTextId,
                        loading = captionsLoading,
                        languageAges = librarySubtitles.map { track ->
                            stableTextId(track.language, track.label) to
                                subtitleCatalogAgeLabel(
                                    track.resolvedAtMs,
                                    track.ageLabel,
                                    nowMs,
                                )
                        },
                    )
                }
                AniFusePlayerChrome(
                    title = title,
                    titleLogoUrl = titleLogo,
                    episodeLine = if (isMovie) {
                        "Movie"
                    } else {
                        playerEpisodeLine(
                            episode = episode,
                            episodeTitle = episodeSlides.firstOrNull { it.number == episode }?.title,
                        )
                    },
                    statusPill = if (castChromeUp) {
                        castTheaterStatusPill(
                            connecting = !isCasting,
                            buffering = buffering,
                            isMovie = isMovie,
                            episode = episode,
                            title = title,
                            warmReady = castWarmReady && !isCasting,
                        )
                    } else {
                        // Provider only — the audio track gets its own chip
                        // beside it, and the green chip already carries
                        // quality, so this line stays short.
                        source?.serverName?.takeIf { it.isNotBlank() } ?: "Player"
                    },
                    audioPill = if (castChromeUp) null else audioDisplay,
                    audioWarning = mediaVolumeSilent || muted,
                    onAudio = {
                        panel = PlayerMenuPage.Audio
                        controlsVisible = true
                    },
                    playing = playing,
                    showCenterTransport = error == null &&
                        !(nearEndOffer || showEndAutoplay),
                    speedLabel = speedLabel(playbackSpeed),
                    sleepLeft = sleepChromeLabel(sleepChoice, sleepRemainingMs),
                    qualityLabel = shortQuality(qualityLabel),
                    // Provider that resolved the stream. Reads ctx.source, so a
                    // failover walk / shadow swap updates the dock with it.
                    sourceLabel = source?.serverName?.takeIf { it.isNotBlank() },
                    showEpisodes = !isMovie && onPickEpisode != null && totalEpisodes > 1,
                    showPrevious = chromeShowsPreviousEpisode(
                        showEpisodes = !isMovie && onPickEpisode != null && totalEpisodes > 1,
                        episode = episode,
                    ),
                    showNext = chromeShowsNextEpisode(
                        showNext = onNextEpisode != null && episode < totalEpisodes,
                    ),
                    nextEpisodeNumber = if (onNextEpisode != null && episode < totalEpisodes) {
                        episode + 1
                    } else {
                        null
                    },
                    castUnavailable = castRouteReason,
                    onCastUnavailable = { castHint = it },
                    player = activePlayer,
                    scrubbing = scrubbing,
                    scrubValue = scrubValue,
                    durationMs = durationMs,
                    skipTimes = skipTimes,
                    thumbnails = source?.thumbnails,
                    mediaUrl = source?.url,
                    mediaHeaders = source?.headers.orEmpty(),
                    previewEngine = previewEngine,
                    onBack = { leaveTheater() },
                    onBackgroundTap = { controlsVisible = false },
                    backgroundTapsEnabled = !(nearEndOffer || showEndAutoplay),
                    onLock = {
                        controlsLocked = true
                        panel = PlayerMenuPage.None
                        controlsVisible = false
                    },
                    onSettings = {
                        sourcePanelFocus = false
                        panel = PlayerMenuPage.Root
                        controlsVisible = true
                    },
                    onPlayPause = {
                        if (!swallowCenterClick) toggleOnScreen()
                        controlsVisible = true
                    },
                    onSeekBack = { seekBy(-seekStepMs.toLong()) },
                    onSeekForward = { seekBy(seekStepMs.toLong()) },
                    seekStepSeconds = (seekStepMs / 1000).coerceAtLeast(1),
                    onEpisodes = {
                        panel = PlayerMenuPage.Episodes
                        controlsVisible = true
                    },
                    onPrevious = { goPreviousEpisode() },
                    onSources = {
                        sourcePanelFocus = true
                        panel = PlayerMenuPage.Quality
                        controlsVisible = true
                    },
                    onQuality = {
                        sourcePanelFocus = false
                        panel = PlayerMenuPage.Quality
                        controlsVisible = true
                    },
                    onSubtitles = {
                        panel = PlayerMenuPage.Subs
                        controlsVisible = true
                    },
                    onSpeed = {
                        panel = PlayerMenuPage.Speed
                        controlsVisible = true
                    },
                    onSpeedReset = { playbackSpeed = 1f },
                    skipLabel = activeSkip?.first?.let { skipActionDescription(it) },
                    onSkip = activeSkip?.second?.let { iv -> { skipTo(iv.endMs) } },
                    onNext = { goNextEpisode() },
                    subsAgeHint = subsAgeHint,
                    onScrub = {
                        scrubbing = true
                        scrubValue = it
                        controlsVisible = true
                    },
                    onScrubFinished = { fraction ->
                        val p = activePlayer
                        val raw = (fraction * durationMs).toLong()
                        val target = if (p != null) safeSeekTarget(raw, p.duration, durationMs) else raw.coerceAtLeast(0L)
                        seekPlayerCastAware(p, castHelper, target)
                        val seekStamp = System.currentTimeMillis()
                        phoneSeekArmedAt = seekStamp
                        if (isCasting) castSeekArmedAt = seekStamp
                        playhead.ms = target
                        positionMs = target
                        resumeAtMs = target
                        didSeekStart = false
                        allowHistoryFallback = false
                        scrubbing = false
                    },
                    castMode = castScreenUp || isCasting,
                    muted = muted,
                    onMute = { toggleMute() },
                    onPip = if (pipEnabled && !playbackEnded && !castBlocks) {
                        { enterPip() }
                    } else {
                        null
                    },
                    onDownload = downloadAction,
                    onFullscreen = { leaveTheater() },
                )
            }
            // TV wash only — phone cast uses AniFuse glass chrome.
            if (!phoneChrome && television) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (television) 96.dp else 160.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                        ),
                    ),
            )
            }

            // Title strip — TV only (phone local + cast use AniFuse chrome).
            if (panel == PlayerMenuPage.None && television) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChromeDisc(onClick = { leaveTheater() }, size = 44.dp) {
                        Icon(
                            if (television) Icons.AutoMirrored.Outlined.ArrowBack else Icons.Outlined.FullscreenExit,
                            contentDescription = if (television) "Close" else "Exit full screen",
                            tint = Color.White,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            title,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            // TV has no dock chip, so the provider that resolved
                            // the stream rides the episode line. It re-reads
                            // ctx.source, so a failover updates it too.
                            when {
                                isCasting && isMovie -> "Casting · Movie"
                                isCasting -> "Casting · Episode $episode of $totalEpisodes"
                                isMovie -> "Movie"
                                else -> "Episode $episode of $totalEpisodes"
                            } + source?.serverName
                                ?.takeIf { it.isNotBlank() }
                                ?.let { " · $it" }
                                .orEmpty(),
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isMovie && onPickEpisode != null && episode > 1) {
                        ChromeDisc(
                            onClick = { goPreviousEpisode() },
                            size = 44.dp,
                        ) {
                            Icon(
                                Icons.Outlined.SkipPrevious,
                                contentDescription = "Previous episode",
                                tint = Color.White,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    if (onNextEpisode != null && episode < totalEpisodes) {
                        ChromeDisc(onClick = { goNextEpisode() }, size = 44.dp) {
                            Icon(
                                Icons.Outlined.SkipNext,
                                contentDescription = "Next episode",
                                tint = Color.White,
                            )
                        }
                    }
                }

            }

            // TV capsules only — phone cast dock lives on AniFuse glass chrome.
            if (television) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                    )
                    .padding(horizontal = if (television) 36.dp else 22.dp)
                    .padding(top = if (television) 8.dp else 18.dp, bottom = if (television) 14.dp else 20.dp),
            ) {
                LiveTimeline(
                    player = activePlayer,
                    scrubbing = scrubbing,
                    scrubValue = scrubValue,
                    durationMs = durationMs,
                    skipTimes = skipTimes,
                    thumbnails = source?.thumbnails,
                    mediaUrl = source?.url,
                    mediaHeaders = source?.headers.orEmpty(),
                    previewEngine = previewEngine,
                    onScrub = {
                        scrubbing = true
                        scrubValue = it
                        controlsVisible = true
                    },
                    onScrubFinished = { fraction ->
                        val p = activePlayer
                        val raw = (fraction * durationMs).toLong()
                        val target = if (p != null) {
                            safeSeekTarget(raw, p.duration, durationMs)
                        } else {
                            raw.coerceAtLeast(0L)
                        }
                        seekPlayerCastAware(p, castHelper, target)
                        val seekStamp = System.currentTimeMillis()
                        phoneSeekArmedAt = seekStamp
                        if (isCasting) castSeekArmedAt = seekStamp
                        playhead.ms = target
                        positionMs = target
                        resumeAtMs = target
                        didSeekStart = false
                        allowHistoryFallback = false
                        scrubbing = false
                    },
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                        val playFocus = remember { FocusRequester() }
                        LaunchedEffect(television, controlsVisible, panel, controlsLocked, showEndAutoplay) {
                            if (
                                television &&
                                controlsVisible &&
                                !controlsLocked &&
                                panel == PlayerMenuPage.None &&
                                !showEndAutoplay
                            ) {
                                awaitTvFocus(playFocus)
                            }
                        }
                        PlayerCapsule {
                            PillIcon(
                                icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                description = if (playing) "Pause" else "Play",
                                focusRequester = if (television) playFocus else null,
                                onClick = {
                                    toggleOnScreen()
                                    controlsVisible = true
                                },
                            )
                            PillIcon(
                                icon = if (muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                description = if (muted) "Unmute" else "Mute",
                                onClick = { toggleMute() },
                            )
                            LiveClockText(
                                player = activePlayer,
                                scrubbing = scrubbing,
                                scrubValue = scrubValue,
                                durationMs = durationMs,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                        PlayerCapsule {
                            PillIcon(
                                icon = Icons.Outlined.Replay,
                                description = "Back ${seekStepMs / 1000} seconds",
                                onClick = { seekBy(-seekStepMs.toLong()) },
                            )
                            PillIcon(
                                icon = Icons.AutoMirrored.Outlined.Forward,
                                description = "Forward ${seekStepMs / 1000} seconds",
                                onClick = { seekBy(seekStepMs.toLong()) },
                            )
                            PillLabel(
                                label = "+85",
                                description = "Skip ahead 85 seconds",
                                onClick = { seekBy(85_000) },
                            )
                            PillLabel(
                                label = speedLabel(playbackSpeed),
                                description = "Play speed",
                                onClick = {
                                    panel = if (panel == PlayerMenuPage.Speed) {
                                        PlayerMenuPage.None
                                    } else {
                                        PlayerMenuPage.Speed
                                    }
                                    controlsVisible = true
                                },
                            )
                            val compactPills = LocalConfiguration.current.screenWidthDp < 840
                            if (!isMovie && onPickEpisode != null && totalEpisodes > 1) {
                                PillIcon(
                                    icon = Icons.Outlined.VideoLibrary,
                                    description = "Episodes",
                                    onClick = {
                                        if (panel == PlayerMenuPage.Episodes) {
                                            panel = PlayerMenuPage.None
                                            episodeJumpFocus = false
                                        } else {
                                            episodeJumpFocus = false
                                            panel = PlayerMenuPage.Episodes
                                        }
                                        controlsVisible = true
                                    },
                                )
                            }
                            if (!compactPills) {
                                PillIcon(
                                    icon = Icons.Outlined.PhotoCamera,
                                    description = "Screenshot",
                                    onClick = { capturePlayerFrame(context, playerViewRef) },
                                )
                            }
                            PillIcon(
                                icon = Icons.Outlined.Settings,
                                description = "Settings",
                                onClick = {
                                    panel = if (panel == PlayerMenuPage.None) {
                                        PlayerMenuPage.Root
                                    } else {
                                        PlayerMenuPage.None
                                    }
                                    controlsVisible = true
                                },
                            )
                            if (pipEnabled && !compactPills && !television) {
                                PillIcon(
                                    icon = Icons.Outlined.PictureInPicture,
                                    description = "Picture in picture",
                                    onClick = { enterPip() },
                                )
                            }
                            if (!television) {
                                PillIcon(
                                    icon = Icons.Outlined.FullscreenExit,
                                    description = "Exit full screen",
                                    onClick = { leaveTheater() },
                                )
                            }
                            CastRouteButton(
                                unavailable = castRouteReason,
                                onUnavailable = { castHint = it },
                                modifier = Modifier.size(48.dp),
                            )
                        }
                }
            }
            }

            if (panel != PlayerMenuPage.None) {
                if (!television && panel == PlayerMenuPage.Quality) {
                    // v3: Sources & Quality is a floating glass sheet over the
                    // video, bottom-right — not a page inside the settings menu.
                    // Tapping the video around it closes it.
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.BottomEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { panel = PlayerMenuPage.None },
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .windowInsetsPadding(
                                    WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                                )
                                .padding(end = 14.dp, bottom = 70.dp),
                        ) {
                            PlayerPanelContents(ctx, menuActions)
                        }
                    }
                } else {
                    PlayerMenuFrame(
                        theater = true,
                        page = panel,
                        onBack = { panel = PlayerMenuPage.Root },
                        onDismiss = { panel = PlayerMenuPage.None },
                        focusGate = menuFocusGate,
                    ) {
                        if (!television && panel != PlayerMenuPage.Root) {
                            PlayerDrawerTabs(page = panel, onSelect = { panel = it })
                        }
                        if (television && panel == PlayerMenuPage.Quality) {
                            // The sheet is a fixed 262dp panel; centre it in the
                            // wider TV menu body.
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlayerPanelContents(ctx, menuActions)
                            }
                        } else {
                            PlayerPanelContents(ctx, menuActions)
                        }
                    }
                }
            }
        }
    }

    if (!inPip && showGestureHint) {
        PlayerGestureHint(
            seekStepSeconds = (seekStepMs / 1000).coerceAtLeast(1),
            modifier = Modifier.align(Alignment.Center),
            onDismiss = {
                showGestureHint = false
                playerPrefs.edit().putBoolean("gesture_hint_seen", true).apply()
            },
        )
    }
    // Phone theater with the chrome up shows Skip intro inside the flat
    // bottom bar (approved fullscreen spec), so the floating chip waits.
    val skipInDock = theater && !television && controlsVisible && !controlsLocked
    if (!inPip && activeSkip != null && panel == PlayerMenuPage.None && !skipInDock) {
        val (kind, iv) = activeSkip
        val chromeUp = theater && controlsVisible && !controlsLocked
        val avoidNextCard = nearEndOffer || showEndAutoplay
        GlassSkipChip(
            kind = kind,
            casting = isCasting,
            onSkip = { skipTo(iv.endMs) },
            modifier = Modifier
                .align(
                    if (!television && chromeUp) {
                        Alignment.BottomEnd
                    } else if (avoidNextCard) {
                        Alignment.BottomEnd
                    } else {
                        Alignment.BottomStart
                    },
                )
                .then(
                    if (theater) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(
                    start = if (avoidNextCard) 0.dp else 22.dp,
                    end = if (chromeUp || avoidNextCard) 22.dp else 0.dp,
                    bottom = glassSkipBottomPaddingDp(chromeUp = chromeUp, casting = isCasting),
                )
                .playerFocusCue(RoundedCornerShape(if (isCasting) 16.dp else 14.dp)),
        )
    }
}
