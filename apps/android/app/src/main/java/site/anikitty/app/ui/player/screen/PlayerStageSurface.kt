// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import site.anikitty.app.R
import site.anikitty.app.ui.theme.kittyFloatingChrome

/** The picture: ambient backdrop, the video surface and the hold-to-boost and seek flashes. */
@Composable
internal fun BoxScope.PlayerStageSurface(ctx: PlayerScreenContext, layout: PlayerStageLayout) {
    val fallbackArt = ctx.fallbackArt
    val television = ctx.television
    val theater = ctx.theater
    val player = ctx.player
    val castScreenUp = ctx.castScreenUp
    var error by ctx.errorState
    var resizeMode by ctx.resizeModeState
    var subStyle by ctx.subStyleState
    var playerViewRef by ctx.playerViewRefState
    var holdBoost by ctx.holdBoostState
    var swallowCenterClick by ctx.swallowCenterClickState
    var gestureHud by ctx.gestureHudState
    var gestureDragging by ctx.gestureDraggingState
    var seekFlashMs by ctx.seekFlashMsState
    var inPip by ctx.inPipState
    val nightMode by ctx.nightModeState
    val watchSlotAlign = layout.watchSlotAlign
    fun Modifier.watchVideoSlot(): Modifier = with(layout) { this@watchVideoSlot.slot() }
    LaunchedEffect(holdBoost) {
        if (holdBoost) return@LaunchedEffect
        delay(350)
        swallowCenterClick = false
    }
    LaunchedEffect(gestureHud, gestureDragging) {
        if (gestureDragging) return@LaunchedEffect
        val shown = gestureHud ?: return@LaunchedEffect
        delay(700)
        if (!gestureDragging && gestureHud == shown) gestureHud = null
    }
    val reducedStage = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = holdBoost,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedStage) { -it / 4 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedStage) { -it / 4 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 18.dp),
    ) {
        val boostShape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .kittyFloatingChrome(shape = boostShape, elevation = 18.dp)
                .clearAndSetSemantics {
                    contentDescription = "Playing at double speed"
                    liveRegion = LiveRegionMode.Polite
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.PlayCircle,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "2×",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                letterSpacing = 0.8.sp,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "HOLD",
                color = Color.White.copy(alpha = 0.62f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
            )
        }
    }
    AnimatedVisibility(
        visible = seekFlashMs != 0L,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedStage) { it / 6 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedStage) { it / 6 },
        modifier = Modifier
            .align(if (seekFlashMs < 0L) Alignment.CenterStart else Alignment.CenterEnd)
            .padding(horizontal = 28.dp),
    ) {
        val label = seekFlashLabel(seekFlashMs)
        val flashShape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .kittyFloatingChrome(shape = flashShape, elevation = 18.dp)
                .clearAndSetSemantics {
                    contentDescription = seekFlashDescription(seekFlashMs)
                    liveRegion = LiveRegionMode.Polite
                }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                seekFlashIcon(seekFlashMs),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                letterSpacing = 0.3.sp,
            )
        }
    }
    if (theater && !inPip && !castScreenUp) {
        PlayerAmbientBackdrop(
            url = fallbackArt,
            modifier = Modifier.fillMaxSize(),
        )
    }
    if (player != null && error == null && !castScreenUp) {
        val videoModifier = if (theater || television || inPip) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .align(watchSlotAlign)
                .watchVideoSlot()
        }
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_player, null) as PlayerView).apply {
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    this.resizeMode = resizeMode
                    // Let the ambient poster wash show through the
                    // letterbox bars instead of a black shutter.
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    this.player = player
                    subtitleView?.setApplyEmbeddedStyles(false)
                    applyCaptionStyle(this, subStyle)
                    playerViewRef = this
                }
            },
            update = {
                it.player = player
                it.resizeMode = resizeMode
                applyCaptionStyle(it, subStyle)
                playerViewRef = it
            },
            modifier = videoModifier,
        )
        // Night mode sits on the picture and under everything else, so the
        // gestures, HUD and controls are untouched.
        PlayerNightScrim(enabled = nightMode, modifier = videoModifier)
    }

}
