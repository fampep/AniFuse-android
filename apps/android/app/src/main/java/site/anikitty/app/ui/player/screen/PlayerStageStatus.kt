// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.tv.awaitTvFocus

/** Loading, buffering, recovery and error layers. */
@Composable
internal fun BoxScope.PlayerStageStatus(ctx: PlayerScreenContext) {
    val title = ctx.title
    val episode = ctx.episode
    val anilistId = ctx.anilistId
    val onClose = ctx.onClose
    val onDismiss = ctx.onDismiss
    val onNextEpisode = ctx.onNextEpisode
    val episodeSlides = ctx.displaySlides
    val fallbackArt = ctx.fallbackArt
    val accountStore = ctx.accountStore
    val accountApi = ctx.accountApi
    val audioManager = ctx.audioManager
    val source = ctx.source
    val playbackReady = ctx.playbackReady
    val television = ctx.television
    val theater = ctx.theater
    val mediaVolumeOff = ctx.mediaVolumeOff
    val playbackLocal = ctx.playbackLocal
    val player = ctx.player
    val activePlayer = ctx.activePlayer
    val playingOffline = ctx.playingOffline
    val showEndAutoplay = ctx.showEndAutoplay
    val castChromeUp = ctx.castChromeUp
    val castScreenUp = ctx.castScreenUp
    var error by ctx.errorState
    var ready by ctx.readyState
    var playing by ctx.playingState
    var controlsVisible by ctx.controlsVisibleState
    var durationMs by ctx.durationMsState
    var scrubbing by ctx.scrubbingState
    var playAttempt by ctx.playAttemptState
    var autoRetries by ctx.autoRetriesState
    var retryCountdown by ctx.retryCountdownState
    var playlist by ctx.playlistState
    var sourceIndex by ctx.sourceIndexState
    var deadHosts by ctx.deadHostsState
    var refreshingSources by ctx.refreshingSourcesState
    var settleAfterResolve by ctx.settleAfterResolveState
    var recoveryNote by ctx.recoveryNoteState
    var failoverGlass by ctx.failoverGlassState
    var retriedSource by ctx.retriedSourceState
    var offlineRetried by ctx.offlineRetriedState
    var panel by ctx.panelState
    var sourcePanelFocus by ctx.sourcePanelFocusState
    var holdBoost by ctx.holdBoostState
    var controlsLocked by ctx.controlsLockedState
    var seekFlashMs by ctx.seekFlashMsState
    var buffering by ctx.bufferingState
    var isCasting by ctx.isCastingState
    var castHint by ctx.castHintState
    var noAudioNotice by ctx.noAudioNoticeState
    var mediaVolume by ctx.mediaVolumeState
    var mediaVolumeMax by ctx.mediaVolumeMaxState
    var castPending by ctx.castPendingState
    var castSeekArmedAt by ctx.castSeekArmedAtState
    var phoneSeekArmedAt by ctx.phoneSeekArmedAtState
    var phoneTrickleStallAgeMs by ctx.phoneTrickleStallAgeMsState
    var castTrickleStallAgeMs by ctx.castTrickleStallAgeMsState
    var nearEndDismissed by ctx.nearEndDismissedState
    var playbackEnded by ctx.playbackEndedState
    var autoplayCancelled by ctx.autoplayCancelledState
    var autoplaySecLeft by ctx.autoplaySecLeftState
    var nextTriggered by ctx.nextTriggeredState
    var sleepNote by ctx.sleepNoteState
    var volumeHintDismissed by ctx.volumeHintDismissedState
    var nearEndOffer by ctx.nearEndOfferState
    var inPip by ctx.inPipState
    var resumeNote by ctx.resumeNoteState
    fun leaveTheater(): Unit = ctx.actions.leaveTheaterLocal()
    fun enterTheater(): Unit = ctx.actions.enterTheaterLocal()
    fun goNextEpisode(): Unit = ctx.actions.goNextEpisodeLocal()
    fun shadowReadyNow(leaveOffline: Boolean = false): Boolean = ctx.actions.shadowReadyNowLocal(leaveOffline)
    fun pickQuality(index: Int): Unit = ctx.actions.pickQualityLocal(index)
    // Glass badge when chrome is down / connecting. Phone cast chrome owns
    // the status pill while controls are visible.
    val castBadgeNeeded = castChromeUp && (
        television ||
            !isCasting ||
            !theater ||
            !controlsVisible ||
            controlsLocked ||
            panel != PlayerMenuPage.None
        )

    if (!inPip && !ready && error == null && !castScreenUp) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f)),
        ) {}
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = PlayerChrome.Accent)
            if (recoveryNote != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    recoveryNote!!,
                    color = PlayerChrome.Paper,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            } else if (sourceIndex > 0 && playlist.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Trying server ${sourceIndex + 1} of ${playlist.size}",
                    color = PlayerChrome.Paper,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    } else if (
        !inPip && ready && buffering && error == null &&
        seekFlashMs == 0L && !scrubbing && !holdBoost &&
        // The centred cast card already says "Buffering on <TV>".
        !(castScreenUp && (!theater || castBadgeNeeded))
    ) {
        val chromeUp = theater && controlsVisible && !controlsLocked
        Column(
            modifier = Modifier
                .align(if (chromeUp) Alignment.TopCenter else Alignment.Center)
                .then(
                    if (chromeUp) {
                        Modifier
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(top = 72.dp)
                    } else {
                        Modifier
                    },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (chromeUp) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xCC101010))
                        .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.9f),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    val stallMs = if (isCasting) castTrickleStallAgeMs else phoneTrickleStallAgeMs
                    val note = playerBufferingGlassLabel(
                        PlayerBufferingGlassInput(
                            recoveryNote = recoveryNote,
                            isCasting = isCasting,
                            castPending = castPending,
                            castSeekArmedAt = castSeekArmedAt,
                            phoneSeekArmedAt = phoneSeekArmedAt,
                            nowMs = System.currentTimeMillis(),
                            playingOffline = playingOffline,
                            offlineRetried = offlineRetried,
                            shadowLeaveReady = shadowReadyNow(leaveOffline = true),
                            shadowStandbyReady = shadowReadyNow(),
                            phoneTrickleStallAgeMs = phoneTrickleStallAgeMs,
                            castTrickleStallAgeMs = castTrickleStallAgeMs,
                            sourceIndex = sourceIndex,
                            playlistSize = playlist.size,
                            refreshingSources = refreshingSources,
                            settleAfterResolve = settleAfterResolve,
                            failoverHostHint = failoverGlass?.hostHint
                                ?: playbackHost(source?.url.orEmpty())
                                    .takeIf { it.isNotEmpty() }
                                ?: deadHosts.lastOrNull()?.takeIf { it.isNotBlank() },
                            failoverMode = failoverGlass?.mode,
                            progressiveStandbyArming = offlineProgressiveStandbyArming(
                                playbackLocal = playbackLocal,
                                playingOffline = playingOffline,
                                playbackReady = ready,
                                shadowLeaveReady = shadowReadyNow(leaveOffline = true),
                            ),
                        ),
                    )
                    Text(
                        // A stall that keeps going tells the user how long it
                        // has been: "Buffering · 8s" instead of a static label.
                        if (note.startsWith("Buffering") && stallMs >= 2_000L) {
                            "$note · ${stallMs / 1000}s"
                        } else {
                            note
                        },
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            } else {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.9f),
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(36.dp),
                )
                if (recoveryNote != null) {
                    Text(
                        recoveryNote!!,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC101010))
                            .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (!inPip && sleepNote != null) {
        PlayerSleepNote(
            text = sleepNote!!,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 72.dp, start = 20.dp, end = 20.dp),
        )
    }

    val reducedStatus = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = !inPip && castHint != null,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedStatus) { -it / 4 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedStatus) { -it / 4 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 72.dp, start = 20.dp, end = 20.dp),
    ) {
        PlayerHintPill(text = castHint.orEmpty())
    }

    // "Resuming at 12:40" after an episode is reopened on a saved spot. It
    // shares the top slot with the cast hint, so only one of them is up.
    AnimatedVisibility(
        visible = !inPip && resumeNote != null && castHint == null,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedStatus) { -it / 4 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedStatus) { -it / 4 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 72.dp, start = 20.dp, end = 20.dp),
    ) {
        PlayerHintPill(text = resumeNote.orEmpty())
    }

    // A video-only source should say so and offer the fix, rather than
    // looking like a device volume problem.
    AnimatedVisibility(
        visible = !inPip && noAudioNotice && panel == PlayerMenuPage.None,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedStatus) { -it / 4 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedStatus) { -it / 4 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 118.dp, start = 20.dp, end = 20.dp),
    ) {
        PlayerNoAudioHint(
            onChangeSource = {
                sourcePanelFocus = true
                panel = PlayerMenuPage.Quality
                controlsVisible = true
            },
        )
    }

    // A working audio track can still be silent because the phone's media
    // stream is at zero. Say so and offer a one-tap fix.
    AnimatedVisibility(
        visible = !inPip && mediaVolumeOff && !noAudioNotice &&
            panel == PlayerMenuPage.None &&
            !(nearEndOffer || showEndAutoplay),
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedStatus) { it / 4 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedStatus) { it / 4 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 118.dp, start = 20.dp, end = 20.dp),
    ) {
        PlayerVolumeHint(
            onTurnUp = {
                val target = (mediaVolumeMax / 2).coerceAtLeast(1)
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
    }

    if (!inPip && (nearEndOffer || showEndAutoplay)) {
        val playNowFocus = remember { FocusRequester() }
        LaunchedEffect(television, showEndAutoplay) {
            if (television && showEndAutoplay) awaitTvFocus(playNowFocus)
        }
        if (television) {
            // TV has no bottom bar to sit above, so it keeps the centred prompt.
            NextEpisodePrompt(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                nextEpisode = episode + 1,
                ended = showEndAutoplay,
                secondsLeft = autoplaySecLeft,
                player = activePlayer,
                durationMs = durationMs,
                busy = nextTriggered,
                nextTitle = episodeSlides.firstOrNull { it.number == episode + 1 }?.title,
                nextArt = episodeSlides.firstOrNull { it.number == episode + 1 }?.imageUrl ?: fallbackArt,
                nextRuntimeMinutes = episodeSlides.firstOrNull { it.number == episode + 1 }?.runtimeMinutes,
                onPlayNow = { goNextEpisode() },
                playNowFocus = playNowFocus,
                onDismiss = {
                    if (showEndAutoplay) {
                        autoplayCancelled = true
                    } else {
                        nearEndDismissed = true
                    }
                },
            )
        } else {
            // Phone: one pill over the seek bar, bottom right. No end banner and
            // no offer card covering the picture — the next episode is offered
            // where the controls already are.
            NextEpisodePill(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                    )
                    .padding(end = 14.dp, bottom = 118.dp),
                secondsLeft = if (showEndAutoplay) autoplaySecLeft else null,
                nextEpisode = episode + 1,
                nextTitle = episodeSlides.firstOrNull { it.number == episode + 1 }?.title,
                busy = nextTriggered,
                onPlayNow = { goNextEpisode() },
                onDismiss = {
                    if (showEndAutoplay) {
                        autoplayCancelled = true
                    } else {
                        nearEndDismissed = true
                    }
                },
            )
        }
    }

    val failoverPlateVisible = error == null &&
        (refreshingSources || failoverGlass != null) &&
        !inPip
    val failoverMode = when {
        refreshingSources -> PlayerFailoverMode.ColdResolve
        failoverGlass != null -> failoverGlass!!.mode
        else -> PlayerFailoverMode.ColdResolve
    }
    val failoverHostHint = failoverGlass?.hostHint
        ?: playbackHost(source?.url.orEmpty()).takeIf { it.isNotEmpty() }
        ?: deadHosts.lastOrNull()?.takeIf { it.isNotBlank() }
    val pipBufferingGlass = PlayerBufferingGlassInput(
        recoveryNote = recoveryNote,
        isCasting = isCasting,
        castPending = castPending,
        castSeekArmedAt = castSeekArmedAt,
        phoneSeekArmedAt = phoneSeekArmedAt,
        nowMs = System.currentTimeMillis(),
        playingOffline = playingOffline,
        offlineRetried = offlineRetried,
        shadowLeaveReady = shadowReadyNow(leaveOffline = true),
        shadowStandbyReady = shadowReadyNow(),
        phoneTrickleStallAgeMs = phoneTrickleStallAgeMs,
        castTrickleStallAgeMs = castTrickleStallAgeMs,
        sourceIndex = sourceIndex,
        playlistSize = playlist.size,
        refreshingSources = refreshingSources,
        settleAfterResolve = settleAfterResolve,
        failoverHostHint = failoverHostHint,
        failoverMode = failoverGlass?.mode,
        progressiveStandbyArming = offlineProgressiveStandbyArming(
            playbackLocal = playbackLocal,
            playingOffline = playingOffline,
            playbackReady = ready,
            shadowLeaveReady = shadowReadyNow(leaveOffline = true),
        ),
    )
    PlayerFailoverGlassPlate(
        visible = failoverPlateVisible,
        mode = failoverMode,
        hostHint = failoverHostHint,
        hapticOnShow = refreshingSources,
        prefetchHot = failoverGlass?.prefetchHot == true,
        modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 28.dp),
    )

    val pipRecoveryShow = pipRecoveryVisible(
        inPip = inPip,
        castScreenUp = castScreenUp,
        error = error,
        ready = ready,
        buffering = buffering,
        recoveryNote = recoveryNote,
        refreshingSources = refreshingSources,
        playbackEnded = playbackEnded,
    )
    PipRecoveryGlass(
        label = pipRecoveryLabel(
            ready = ready,
            buffering = buffering,
            recoveryNote = recoveryNote,
            refreshingSources = refreshingSources,
            playbackEnded = playbackEnded,
            bufferingGlass = pipBufferingGlass,
            failoverMode = if (refreshingSources) failoverMode else failoverGlass?.mode,
            failoverHostHint = failoverHostHint,
        ),
        visible = pipRecoveryShow,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 10.dp, start = 8.dp, end = 8.dp),
    )

    LaunchedEffect(ready, playing) {
        if (ready && playing) autoRetries = 0
    }
    if (error != null) {
        LaunchedEffect(error, autoRetries) {
            retryCountdown = null
            if (isCasting || autoRetries >= PLAYER_AUTO_RETRY_MAX) return@LaunchedEffect
            val wait = playerRetryDelayMs(autoRetries + 1)
            var left = wait
            while (left > 0) {
                retryCountdown = ((left + 999) / 1000).toInt()
                val step = left.coerceAtMost(1_000L)
                delay(step)
                left -= step
            }
            retryCountdown = null
            autoRetries++
            AppLog.warn(LogCategory.PLAYER, "Auto retry $autoRetries after ${wait}ms")
            error = null
            ready = false
            playAttempt++
        }
        val servers = playlist.map { it.serverName ?: playableHost(it.url) }
        PlayerErrorCard(
            error = error!!,
            television = television,
            isMovie = ctx.isMovie,
            episode = episode,
            serverName = source?.serverName ?: source?.url?.let { playableHost(it) },
            otherServers = otherServerCount(servers, sourceIndex),
            retryInSeconds = retryCountdown,
            attempt = autoRetries + 1,
            maxAttempts = PLAYER_AUTO_RETRY_MAX,
            onRetry = {
                error = null
                ready = false
                playAttempt++
            },
            onChangeSource = {
                val next = nextServerIndex(servers, sourceIndex)
                if (next != null) {
                    error = null
                    ready = false
                    retriedSource = false
                    pickQuality(next)
                } else {
                    // Nothing else queued: open the source list, which
                    // only renders in fullscreen.
                    if (!theater) enterTheater()
                    sourcePanelFocus = true
                    panel = PlayerMenuPage.Quality
                    controlsVisible = true
                }
            },
            onBack = if (theater && !television) {
                { leaveTheater() }
            } else {
                onClose
            },
        )
    }

}
