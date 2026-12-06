// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import site.anikitty.app.ui.theme.KittyDarkPalette
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState

/**
 * The body of [PlayerScreen] after its state is set up: the menu actions, the
 * watch-page layout, the dismiss gesture and the video stage. The stage layers
 * live in the PlayerStage* files and run in the order they always did.
 */
@Composable
internal fun PlayerScreenContent(ctx: PlayerScreenContext) {
    val title = ctx.title
    val episode = ctx.episode
    val onReport = ctx.onReport
    val onDismiss = ctx.onDismiss
    val stageModifier = ctx.stageModifier
    val context = ctx.context
    var controlsVisible by ctx.controlsVisibleState
    var panel by ctx.panelState
    var episodeJumpFocus by ctx.episodeJumpFocusState
    var playerViewRef by ctx.playerViewRefState
    var controlsLocked by ctx.controlsLockedState
    var playerBackPose by ctx.playerBackPoseState
    fun goNextEpisode(): Unit = ctx.actions.goNextEpisodeLocal()
    fun enterPip(): Unit = ctx.actions.enterPipLocal()
    // Menu side effects live in a bundle so the sheet can move out of this file.
    val menuActions = PlayerMenuActions(
        openPage = { panel = it },
        close = { panel = PlayerMenuPage.None },
        lockControls = {
            controlsLocked = true
            panel = PlayerMenuPage.None
            controlsVisible = false
        },
        screenshot = {
            panel = PlayerMenuPage.None
            capturePlayerFrame(context, playerViewRef)
        },
        enterPip = { enterPip() },
        nextEpisode = {
            panel = PlayerMenuPage.None
            goNextEpisode()
        },
        openEpisodes = {
            episodeJumpFocus = false
            panel = PlayerMenuPage.Episodes
        },
        report = PlayerMenuActions.reportAction(context, onReport, title, episode),
    )

    LaunchedEffect(panel) {
        if (panel != PlayerMenuPage.Episodes) {
            episodeJumpFocus = false
        }
    }

    val layout = rememberPlayerStageLayout(ctx)

    var dismissY by remember { mutableFloatStateOf(0f) }
    val dismissScope = rememberCoroutineScope()
    fun Modifier.dismissDrag(): Modifier = pointerInput(onDismiss) {
        detectVerticalDragGestures(
            onVerticalDrag = { change, drag ->
                if (drag > 0f || dismissY > 0f) {
                    change.consume()
                    dismissY = (dismissY + drag).coerceAtLeast(0f)
                }
            },
            onDragEnd = {
                if (dismissY > 160f) {
                    onDismiss()
                } else {
                    val from = dismissY
                    dismissScope.launch {
                        animate(from, 0f) { value, _ -> dismissY = value }
                    }
                }
            },
            onDragCancel = {
                val from = dismissY
                dismissScope.launch {
                    animate(from, 0f) { value, _ -> dismissY = value }
                }
            },
        )
    }
    val playerPalette = KittyDarkPalette.copy(
        accent = LookState.accent,
        onAccent = LookState.onAccent(),
    )
    CompositionLocalProvider(LocalKittyPalette provides playerPalette) {
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = size.width * playerBackPose.translationFraction
                alpha = playerBackPose.alpha
                scaleX = playerBackPose.scale
                scaleY = playerBackPose.scale
            }
            .offset { androidx.compose.ui.unit.IntOffset(0, dismissY.toInt()) }
            .background(Color(0xFF080808)),
    ) {
        // AniFuse fullscreen chrome only — old page bar / 16:9 card / shelf gone.
        PlayerVideoStage(
            ctx = ctx,
            modifier = Modifier.weight(1f).then(stageModifier),
            layout = layout,
            menuActions = menuActions,
        )
    }
    }
    }
}
