// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import site.anikitty.app.cast.safeSeekTarget
import site.anikitty.app.cast.seekPlayerCastAware
import site.anikitty.app.data.skip.malIdFromTitleHint

/** The portrait or sideways watch page under or beside the video. */
@Composable
internal fun BoxScope.PlayerStageWatchPage(ctx: PlayerScreenContext, layout: PlayerStageLayout) {
    val title = ctx.title
    val episode = ctx.episode
    val anilistId = ctx.anilistId
    val titleHint = ctx.titleHint
    val onToggleWatched = ctx.onToggleWatched
    val totalEpisodes = ctx.totalEpisodes
    val watchedThrough = ctx.watchedThrough
    val audio = ctx.audio
    val isMovie = ctx.isMovie
    val onPickEpisode = ctx.onPickEpisode
    val fallbackArt = ctx.fallbackArt
    val accountStore = ctx.accountStore
    val accountApi = ctx.accountApi
    val accountSync = ctx.accountSync
    val displaySlides = ctx.displaySlides
    val seekStepMs = ctx.seekStepMs
    val castHelper = ctx.castHelper
    val castRouteReason = ctx.castRouteReason
    val download = ctx.download
    val downloadAction = ctx.downloadAction
    val television = ctx.television
    val theater = ctx.theater
    val activePlayer = ctx.activePlayer
    val playhead = ctx.playhead
    val qualityLabel = ctx.qualityLabel
    val audioLabel = ctx.audioLabel
    val castScreenUp = ctx.castScreenUp
    var playing by ctx.playingState
    var controlsVisible by ctx.controlsVisibleState
    var positionMs by ctx.positionMsState
    var durationMs by ctx.durationMsState
    var scrubbing by ctx.scrubbingState
    var scrubValue by ctx.scrubValueState
    var didSeekStart by ctx.didSeekStartState
    var resumeAtMs by ctx.resumeAtMsState
    var allowHistoryFallback by ctx.allowHistoryFallbackState
    var panel by ctx.panelState
    var sourcePanelFocus by ctx.sourcePanelFocusState
    var playbackSpeed by ctx.playbackSpeedState
    var isCasting by ctx.isCastingState
    var castHint by ctx.castHintState
    var castSeekArmedAt by ctx.castSeekArmedAtState
    var phoneSeekArmedAt by ctx.phoneSeekArmedAtState
    var stageChrome by ctx.stageChromeState
    var stagePoke by ctx.stagePokeState
    var shelfMinutes by ctx.shelfMinutesState
    var inPip by ctx.inPipState
    fun enterTheater(): Unit = ctx.actions.enterTheaterLocal()
    fun seekBy(deltaMs: Long, revealControls: Boolean = true): Unit = ctx.actions.seekByLocal(deltaMs, revealControls)
    fun toggleOnScreen(): Unit = ctx.actions.toggleOnScreenLocal()
    val watchSplit = layout.watchSplit
    val watchSplitWidth = layout.watchSplitWidth
    val watchSlotAlign = layout.watchSlotAlign
    val watchSplitInsets = layout.watchSplitInsets
    var watchTab by layout.watchTabState
    fun Modifier.watchVideoSlot(): Modifier = with(layout) { this@watchVideoSlot.slot() }
    // Casting keeps the watch page: the 16:9 slot shows the cast status
    // and the flat dock drives the TV. Hiding it here made casting look
    // like an automatic jump to fullscreen.
    //
    // The end screen is drawn below this layer, so leaving the watch page up
    // while autoplay counts down stacked its "UP NEXT" card on top of the end
    // screen's own next-episode card. The end screen owns the screen until the
    // countdown is dismissed or the next episode starts.
    if (
        phoneWatchPageVisible(
            television = television,
            theater = theater,
            inPip = inPip,
            casting = castScreenUp,
        ) && !ctx.showEndAutoplay
    ) {
        // Menus live in fullscreen; the watch page opens it on the right page.
        fun openWatchMenu(page: PlayerMenuPage) {
            enterTheater()
            sourcePanelFocus = false
            panel = page
            controlsVisible = true
        }
        val watchMalId = remember(titleHint) { malIdFromTitleHint(titleHint) }
        val watchDock: @Composable (Boolean) -> Unit = { compactDock ->
            PortraitStageDock(
                playing = playing,
                positionMs = if (scrubbing && durationMs > 0L) {
                    (scrubValue * durationMs).toLong()
                } else {
                    positionMs
                },
                durationMs = durationMs,
                seekStepSeconds = (seekStepMs / 1000).coerceAtLeast(1),
                onPlayPause = {
                    toggleOnScreen()
                    stageChrome = true
                    stagePoke++
                },
                onSeekBack = {
                    seekBy(-seekStepMs.toLong(), revealControls = false)
                    stageChrome = true
                    stagePoke++
                },
                onSeekForward = {
                    seekBy(seekStepMs.toLong(), revealControls = false)
                    stageChrome = true
                    stagePoke++
                },
                onScrub = {
                    scrubbing = true
                    scrubValue = it
                    stageChrome = true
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
                    stageChrome = true
                    stagePoke++
                },
                onFullscreen = { enterTheater() },
                qualityLabel = shortQuality(qualityLabel),
                onQuality = {
                    // Menus live in fullscreen; open it on the quality page.
                    enterTheater()
                    sourcePanelFocus = false
                    panel = PlayerMenuPage.Quality
                    controlsVisible = true
                },
                castUnavailable = castRouteReason,
                onCastUnavailable = { castHint = it },
                bufferedFraction = activePlayer?.let { p ->
                    if (durationMs > 0L) (p.bufferedPosition.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                } ?: 0f,
                compact = compactDock,
                showNext = ctx.onNextEpisode != null && episode < totalEpisodes,
                nextEpisodeNumber = if (ctx.onNextEpisode != null && episode < totalEpisodes) {
                    episode + 1
                } else {
                    null
                },
                onNext = { ctx.actions.goNextEpisodeLocal() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val watchBelow: @Composable (Modifier, Boolean) -> Unit = { belowModifier, splitPage ->
            PlayerWatchBelow(
                title = title,
                episode = episode,
                totalEpisodes = totalEpisodes,
                watchedThrough = watchedThrough,
                positionFraction = if (durationMs > 0L) {
                    (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                },
                slides = displaySlides,
                fallbackArt = fallbackArt,
                minutesLeft = shelfMinutes.takeIf { it >= 0 },
                anilistId = anilistId,
                isMovie = isMovie,
                accountStore = accountStore,
                accountApi = accountApi,
                accountSync = accountSync,
                onPickEpisode = onPickEpisode,
                onToggleWatched = onToggleWatched,
                onExpandTheater = { enterTheater() },
                modifier = belowModifier,
                malId = watchMalId,
                split = splitPage,
                qualityLabel = shortQuality(qualityLabel),
                audioLabel = if (audio == "dub") "Dub" else "Sub",
                speedLabel = watchSpeedLabel(playbackSpeed),
                onQuality = { openWatchMenu(PlayerMenuPage.Quality) },
                onAudio = { openWatchMenu(PlayerMenuPage.Audio) },
                onSubtitles = { openWatchMenu(PlayerMenuPage.Subs) },
                onSpeed = { openWatchMenu(PlayerMenuPage.Speed) },
                selectedTab = watchTab.ifEmpty { null },
                onSelectTab = { watchTab = it },
                downloadLabel = download?.let { if (it.canStart) "Download" else it.label },
                onDownload = downloadAction,
            )
        }
        if (watchSplit) {
            // Sideways: video, dock and a compact title on the left; the
            // tabbed page on the right. Same player, same surface.
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .windowInsetsPadding(watchSplitInsets)
                        .width(watchSplitWidth)
                        .fillMaxHeight(),
                ) {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                    watchDock(true)
                    WatchSplitTitle(
                        title = title,
                        episode = episode,
                        totalEpisodes = totalEpisodes,
                        isMovie = isMovie,
                        slides = displaySlides,
                        malId = watchMalId,
                    )
                }
                watchBelow(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(
                            WindowInsets.statusBars.union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top + WindowInsetsSides.End),
                        ),
                    true,
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .aspectRatio(16f / 9f),
                )
                // Spec: the seek bar, clock and control bar sit flat under the
                // video and stay put, so the picture is never covered on a phone.
                watchDock(false)
                watchBelow(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    false,
                )
            }
        }
        Box(
            Modifier
                .align(watchSlotAlign)
                .watchVideoSlot()
                .pointerInput(Unit) {
                    // The controls live under the video now, so a tap on the
                    // picture plays or pauses instead of revealing chrome.
                    detectTapGestures(onTap = {
                        toggleOnScreen()
                        stagePoke++
                    })
                },
        )
    }
}
