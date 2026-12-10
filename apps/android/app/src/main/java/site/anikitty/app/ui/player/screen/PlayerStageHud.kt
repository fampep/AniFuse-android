// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Forward10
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import site.anikitty.app.data.servers.audioSwitchLabel
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion

/** Small status layers: zoom note, audio switch note, cast badge and the brightness, volume and seek readout. */
@Composable
internal fun BoxScope.PlayerStageHud(ctx: PlayerScreenContext, layout: PlayerStageLayout) {
    val title = ctx.title
    val episode = ctx.episode
    val audio = ctx.audio
    val isMovie = ctx.isMovie
    val castHelper = ctx.castHelper
    val source = ctx.source
    val television = ctx.television
    val theater = ctx.theater
    val castChromeUp = ctx.castChromeUp
    val castScreenUp = ctx.castScreenUp
    var error by ctx.errorState
    var controlsVisible by ctx.controlsVisibleState
    var panel by ctx.panelState
    var zoomNote by ctx.zoomNoteState
    var gestureHud by ctx.gestureHudState
    var controlsLocked by ctx.controlsLockedState
    var buffering by ctx.bufferingState
    var isCasting by ctx.isCastingState
    var castWarmReady by ctx.castWarmReadyState
    var showAudioSwitch by ctx.showAudioSwitchState
    var inPip by ctx.inPipState
    val watchSlotAlign = layout.watchSlotAlign
    fun Modifier.watchVideoSlot(): Modifier = with(layout) { this@watchVideoSlot.slot() }
    val zoomShown = zoomNote
    if (zoomShown != null) {
        LaunchedEffect(zoomShown) {
            delay(1_200)
            if (zoomNote == zoomShown) zoomNote = null
        }
        if (!inPip) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 18.dp)
                    .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 18.dp)
                    .clearAndSetSemantics {
                        contentDescription = zoomShown
                        liveRegion = LiveRegionMode.Polite
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.AspectRatio,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(zoomShown, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }

    val switchingAudio = audioSwitchLabel(audio, source?.audioLanguage)
    if (!inPip && showAudioSwitch && switchingAudio != null && !castScreenUp && error == null) {
        Text(
            switchingAudio,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }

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
    if (castBadgeNeeded) {
        // Centred both ways: on the full screen in theater / TV, on the
        // 16:9 video slot on the phone watch page.
        Box(
            modifier = if (castStatusFillsScreen(theater, television)) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .align(watchSlotAlign)
                    .watchVideoSlot()
            },
            contentAlignment = Alignment.Center,
        ) {
            CastStatusBadge(
                episode = episode,
                title = title,
                isMovie = isMovie,
                connecting = !isCasting,
                buffering = buffering,
                warmReady = castWarmReady && !isCasting,
                deviceName = castHelper?.receiverName(),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }

    val playbackSpeed by ctx.playbackSpeedState
    val sleepChoice by ctx.sleepChoiceState
    val sleepRemainingMs by ctx.sleepRemainingMsState
    val quietBadge = playerQuietBadge(playbackSpeed, sleepChoice, sleepRemainingMs)
    if (
        quietBadge != null &&
        !inPip &&
        !castScreenUp &&
        error == null &&
        panel == PlayerMenuPage.None &&
        (theater || television) &&
        !controlsVisible &&
        !controlsLocked
    ) {
        Text(
            quietBadge,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 16.dp, top = 14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                .clickable { controlsVisible = true }
                .clearAndSetSemantics { contentDescription = quietBadge }
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }

    val hud = gestureHud
    var heldHud by remember { mutableStateOf<GestureHud?>(null) }
    if (hud != null) heldHud = hud
    val reducedHud = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = hud != null,
        modifier = Modifier
            .align(
            when (heldHud?.kind) {
                GestureHudKind.Brightness -> Alignment.CenterStart
                GestureHudKind.Seek -> Alignment.Center
                else -> Alignment.CenterEnd
            },
        )
            .padding(horizontal = 28.dp),
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedHud) { it / 6 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedHud) { it / 6 },
    ) {
        val shown = heldHud ?: return@AnimatedVisibility
        val pct = (shown.level.coerceIn(0f, 1f) * 100f).toInt()
        val hudShape = RoundedCornerShape(20.dp)
        val hudDescription = when {
            shown.kind == GestureHudKind.Seek -> "Seek to ${shown.caption ?: "$pct percent"}"
            shown.kind == GestureHudKind.Brightness -> "Brightness $pct percent"
            shown.caption != null -> "${shown.caption} volume $pct percent"
            else -> "Volume $pct percent"
        }
        if (shown.kind == GestureHudKind.Seek) {
            Row(
                modifier = Modifier
                    .kittyFloatingChrome(shape = hudShape, elevation = 14.dp)
                    .clearAndSetSemantics {
                        contentDescription = hudDescription
                        liveRegion = LiveRegionMode.Polite
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Forward10,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        shown.caption ?: "$pct%",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(shown.level.coerceIn(0f, 1f))
                                .background(Color.White),
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .kittyFloatingChrome(shape = hudShape, elevation = 14.dp)
                    .clearAndSetSemantics {
                        contentDescription = hudDescription
                        liveRegion = LiveRegionMode.Polite
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    when {
                        shown.kind == GestureHudKind.Brightness && shown.level < 0.34f ->
                            Icons.Outlined.BrightnessLow
                        shown.kind == GestureHudKind.Brightness && shown.level < 0.67f ->
                            Icons.Outlined.BrightnessMedium
                        shown.kind == GestureHudKind.Brightness ->
                            Icons.Outlined.BrightnessHigh
                        shown.level <= 0.01f -> Icons.AutoMirrored.Outlined.VolumeOff
                        shown.level < 0.45f -> Icons.AutoMirrored.Outlined.VolumeDown
                        else -> Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .height(118.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(shown.level.coerceIn(0f, 1f))
                            .background(Color.White),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (shown.caption != null) {
                    Text(
                        shown.caption,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    "$pct%",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        }
    }

}
