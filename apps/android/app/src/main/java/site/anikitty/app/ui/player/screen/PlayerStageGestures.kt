// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.app.Activity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.media3.ui.AspectRatioFrameLayout
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.cast.castVolumeFromGesture
import site.anikitty.app.cast.safeSeekTarget
import site.anikitty.app.cast.seekPlayerCastAware

/** Touch gestures over the picture while the controls are down: tap, double tap, edge swipes, hold and pinch. */
@Composable
internal fun BoxScope.PlayerStageGestures(ctx: PlayerScreenContext) {
    val context = ctx.context
    val activity = ctx.activity
    val seekStepMs = ctx.seekStepMs
    val castHelper = ctx.castHelper
    val television = ctx.television
    val theater = ctx.theater
    val activePlayer = ctx.activePlayer
    val playhead = ctx.playhead
    var controlsVisible by ctx.controlsVisibleState
    var positionMs by ctx.positionMsState
    var durationMs by ctx.durationMsState
    var scrubbing by ctx.scrubbingState
    var scrubValue by ctx.scrubValueState
    var didSeekStart by ctx.didSeekStartState
    var resumeAtMs by ctx.resumeAtMsState
    var allowHistoryFallback by ctx.allowHistoryFallbackState
    var panel by ctx.panelState
    var resizeMode by ctx.resizeModeState
    var holdBoost by ctx.holdBoostState
    var swallowCenterClick by ctx.swallowCenterClickState
    var zoomNote by ctx.zoomNoteState
    var gestureHud by ctx.gestureHudState
    var gestureDragging by ctx.gestureDraggingState
    var controlsLocked by ctx.controlsLockedState
    var isCasting by ctx.isCastingState
    var castSeekArmedAt by ctx.castSeekArmedAtState
    var phoneSeekArmedAt by ctx.phoneSeekArmedAtState
    var muted by ctx.mutedState
    val swipeTravel = playerSwipeTravel(ctx.swipeTravelState.intValue)
    fun seekBy(deltaMs: Long, revealControls: Boolean = true): Unit = ctx.actions.seekByLocal(deltaMs, revealControls)
    // Tap-to-reveal sits on the video, below the chrome. The stage no
    // longer owns a full-screen pointer layer, so the chrome buttons can
    // receive their taps; this child only exists while the chrome is down.
    if ((!controlsVisible || gestureDragging) && panel == PlayerMenuPage.None && (theater || television)) {
        Box(
            Modifier
                .fillMaxSize()
                // Keyed on the step too: the block captures seekStepMs, so a
                // step picked in the menu must restart it, not wait for a lock flip.
                .pointerInput(controlsLocked, seekStepMs) {
                    if (controlsLocked) return@pointerInput
                    detectTapGestures(
                        onTap = { if (!swallowCenterClick) controlsVisible = true },
                        onDoubleTap = { offset ->
                            if (offset.x < size.width / 2f) {
                                seekBy(-seekStepMs.toLong(), revealControls = false)
                            } else {
                                seekBy(seekStepMs.toLong(), revealControls = false)
                            }
                        },
                    )
                }
        .pointerInput(controlsLocked, panel, swipeTravel) {
            // Lives on the chrome-down overlay, so the visible chrome keeps
            // its own taps. Edge swipes for brightness / volume, a centre
            // hold for 2x, a sideways drag to seek and a pinch for zoom.
            if (playerMenuBlocksTheaterGestures(panel)) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val start = down.position
                val edgeZone = playerEdgeZone(start.x, size.width)
                var dragged = false
                var pinching = false
                var horizontal = false
                val releasedEarly = withTimeoutOrNull(280L) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) {
                            pinching = true
                            return@withTimeoutOrNull false
                        }
                        val change = event.changes.firstOrNull() ?: return@withTimeoutOrNull true
                        if (!change.pressed) return@withTimeoutOrNull true
                        val dx = kotlin.math.abs(change.position.x - start.x)
                        val dy = kotlin.math.abs(change.position.y - start.y)
                        if (!controlsLocked && dx > 36f && dx > dy) {
                            dragged = true
                            horizontal = true
                            return@withTimeoutOrNull false
                        }
                        // Brightness / volume only from screen edges — center is scrub + double-tap.
                        // How far the finger has to travel before it takes over
                        // is the Swipe distance setting.
                        if (edgeZone != PlayerEdgeZone.Center && dy > swipeStartSlopPx(swipeTravel) && dy > dx) {
                            dragged = true
                            return@withTimeoutOrNull false
                        }
                    }
                }
                if (pinching) {
                    if (controlsLocked) return@awaitEachGesture
                    var startSpan = 0f
                    var lastSpan = 0f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size < 2) break
                        val span = (pressed[0].position - pressed[1].position).getDistance()
                        if (startSpan <= 0f) startSpan = span
                        lastSpan = span
                        pressed.forEach { it.consume() }
                    }
                    val next = pinchResizeMode(resizeMode, startSpan, lastSpan)
                    if (next != resizeMode) {
                        resizeMode = next
                        zoomNote = if (next == AspectRatioFrameLayout.RESIZE_MODE_FIT) "Fit to screen" else "Zoomed to fill"
                    }
                    return@awaitEachGesture
                }
                // Locked: still allow brightness / volume edge swipes; block 2× hold.
                if (!dragged && releasedEarly == null) {
                    if (controlsLocked) return@awaitEachGesture
                    holdBoost = true
                    swallowCenterClick = true
                    // The pointer coroutine is cancelled when this overlay leaves
                    // composition (panel opens, PiP, app backgrounded). Without a
                    // finally the boost would stick at 2× with no finger down.
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) break
                        }
                    } finally {
                        holdBoost = false
                    }
                } else if (dragged && horizontal) {
                    // Drive the same scrubbing path as GlassScrubber so SeekPreview + clock update.
                    gestureDragging = true
                    scrubbing = true
                    controlsVisible = true
                    val origin = activePlayer?.currentPosition?.coerceAtLeast(0L) ?: positionMs
                    val span = (activePlayer?.duration?.takeIf { it > 0L } ?: durationMs).coerceAtLeast(1L)
                    var fraction = if (span > 0L) (origin.toFloat() / span.toFloat()).coerceIn(0f, 1f) else 0f
                    scrubValue = fraction
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.pressed }
                        if (change == null) break
                        change.consume()
                        fraction = gestureScrubFraction(
                            originMs = origin,
                            deltaX = change.position.x - start.x,
                            width = size.width,
                            durationMs = span,
                        )
                        scrubValue = fraction
                    }
                    val raw = (fraction * span).toLong()
                    val landed = safeSeekTarget(raw, activePlayer?.duration ?: span, durationMs)
                    seekPlayerCastAware(activePlayer, castHelper, landed)
                    val seekStamp = System.currentTimeMillis()
                    phoneSeekArmedAt = seekStamp
                    if (isCasting) castSeekArmedAt = seekStamp
                    positionMs = landed
                    playhead.ms = landed
                    resumeAtMs = landed
                    didSeekStart = false
                    allowHistoryFallback = false
                    scrubbing = false
                    gestureDragging = false
                } else if (dragged && edgeZone != PlayerEdgeZone.Center) {
                    gestureDragging = true
                    val activity = context as? Activity
                    val startBrightness = activity?.let { brightnessFraction(it) } ?: 0.5f
                    val startVolume = volumeFraction(context)
                    val startCastVolume = castHelper?.readDeviceVolume() ?: startVolume
                    val brightnessEdge = edgeZone == PlayerEdgeZone.Brightness
                    // Swipe distance setting: the share of the stage height a
                    // finger crosses for the whole 0..1 range.
                    val travelPx = (size.height * swipeTravelFraction(swipeTravel)).coerceAtLeast(1f)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.pressed }
                        if (change == null) break
                        val delta = (start.y - change.position.y) / travelPx
                        change.consume()
                        if (brightnessEdge && activity != null) {
                            val level = (startBrightness + delta).coerceIn(0.01f, 1f)
                            applyBrightness(activity, level)
                            gestureHud = GestureHud(
                                kind = GestureHudKind.Brightness,
                                level = level,
                            )
                        } else if (isCasting) {
                            // Continuous finger volume coalesces latest
                            // setVolume through CastPendingResultGate —
                            // HUD uses the optimistic held level.
                            val level = castHelper?.gestureDeviceVolume(startCastVolume, delta)
                                ?: castVolumeFromGesture(startCastVolume, delta)
                            if (delta > 0.012f && level > 0.02f && muted) {
                                muted = false
                                castHelper?.setTvMuted(false)
                            }
                            gestureHud = GestureHud(
                                kind = GestureHudKind.Volume,
                                level = level,
                                caption = "TV",
                            )
                        } else {
                            val level = (startVolume + delta).coerceIn(0f, 1f)
                            applyVolumeFraction(context, level)
                            gestureHud = GestureHud(
                                kind = GestureHudKind.Volume,
                                level = level,
                            )
                        }
                    }
                    gestureDragging = false
                }
            }
        },
        )
    }

}
