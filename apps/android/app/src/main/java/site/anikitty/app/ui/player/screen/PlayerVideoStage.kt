// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import site.anikitty.app.ui.theme.KittyInk
import site.anikitty.app.ui.tv.awaitTvFocus

/** The video stage: focus and remote-key handling around the stacked layers. */
@Composable
internal fun PlayerVideoStage(
    ctx: PlayerScreenContext,
    modifier: Modifier,
    layout: PlayerStageLayout,
    menuActions: PlayerMenuActions,
) {
    val seekStepMs = ctx.seekStepMs
    val television = ctx.television
    var controlsVisible by ctx.controlsVisibleState
    var chromeFocused by ctx.chromeFocusedState
    var panel by ctx.panelState
    var controlsLocked by ctx.controlsLockedState
    var tvShortcutHint by ctx.tvShortcutHintState
    fun seekBy(deltaMs: Long, revealControls: Boolean = true): Unit = ctx.actions.seekByLocal(deltaMs, revealControls)
    fun playOnScreen(): Unit = ctx.actions.playOnScreenLocal()
    fun pauseOnScreen(): Unit = ctx.actions.pauseOnScreenLocal()
    fun toggleOnScreen(): Unit = ctx.actions.toggleOnScreenLocal()
    val stageFocus = remember { FocusRequester() }
    LaunchedEffect(television, controlsVisible, panel) {
        if (television && panel == PlayerMenuPage.None && !controlsVisible) {
            awaitTvFocus(stageFocus)
        }
    }
    Box(
    modifier = modifier
        .clipToBounds()
        .background(KittyInk)
        .onFocusChanged { chromeFocused = it.hasFocus }
        .focusRequester(stageFocus)
        .focusProperties { canFocus = panel == PlayerMenuPage.None && !controlsVisible }
        .focusable()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val showChrome = {
                if (!controlsLocked) controlsVisible = true
            }
            // Back closes the shortcut list first. Every other key still
            // reaches the focused controls under it.
            if (tvShortcutHint && event.key == Key.Back) {
                tvShortcutHint = false
                return@onPreviewKeyEvent true
            }
            when (event.key) {
                Key.MediaPlay -> {
                    playOnScreen()
                    showChrome()
                    true
                }
                Key.MediaPause -> {
                    pauseOnScreen()
                    showChrome()
                    true
                }
                Key.MediaPlayPause -> {
                    toggleOnScreen()
                    showChrome()
                    true
                }
                Key.MediaRewind, Key.MediaPrevious -> {
                    seekBy(-seekStepMs.toLong())
                    true
                }
                Key.MediaFastForward, Key.MediaNext -> {
                    seekBy(seekStepMs.toLong())
                    true
                }
                Key.DirectionLeft -> {
                    if (!controlsVisible) {
                        if (controlsLocked) controlsVisible = true else seekBy(-seekStepMs.toLong())
                        true
                    } else {
                        false
                    }
                }
                Key.DirectionRight -> {
                    if (!controlsVisible) {
                        if (controlsLocked) controlsVisible = true else seekBy(seekStepMs.toLong())
                        true
                    } else {
                        false
                    }
                }
                Key.DirectionUp, Key.DirectionDown -> {
                    if (!controlsVisible) {
                        controlsVisible = true
                        true
                    } else {
                        false
                    }
                }
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    if (controlsLocked) {
                        controlsLocked = false
                        controlsVisible = true
                        true
                    } else if (!controlsVisible) {
                        controlsVisible = true
                        true
                    } else {
                        false
                    }
                }
                // Holding the remote's menu button lists what the buttons do.
                // A plain press is left to the system, as it always was.
                Key.Menu -> {
                    if (television && event.nativeKeyEvent.repeatCount > 0) {
                        tvShortcutHint = true
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    ) {
        PlayerStageSurface(ctx, layout)
        PlayerStageGestures(ctx)
        PlayerStageHud(ctx, layout)
        PlayerStageStatus(ctx)
        PlayerStageControls(ctx, menuActions)
        PlayerStageWatchPage(ctx, layout)
        CastReconnectOffer(ctx)
        TvShortcutHintOverlay(
            visible = television && tvShortcutHint,
            seekStepSeconds = (seekStepMs / 1000).coerceAtLeast(1),
            onDismiss = { tvShortcutHint = false },
            modifier = Modifier.align(Alignment.Center),
        )
    }
}
