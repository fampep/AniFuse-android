// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.kittySpringSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import site.anikitty.app.ui.theme.KittyHaptics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.data.skip.SkipTimes

/**
 * Flagship timeline — soft track, buffered rail, luminous progress bloom,
 * differentiated skip markers, springy glass thumb.
 */
@Composable
fun GlassScrubber(
    progress: Float,
    durationMs: Long,
    scrubbing: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    skipTimes: SkipTimes = SkipTimes(),
    buffered: Float = 0f,
    modifier: Modifier = Modifier,
    /** Gotaku thin bar — light track, smaller thumb, less bloom. */
    thin: Boolean = false,
    /**
     * Video.js Default `.vjs-progress-holder` colors/heights
     * (rgba load rail + white play-progress + circle thumb).
     */
    vjs: Boolean = false,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val reduced = prefersReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = when {
            scrubbing || reduced -> snap()
            else -> kittySpringSpec(KittySpring.layout())
        },
        label = "scrubProgress",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (scrubbing && !reduced) {
            when {
                // video.js v10 thumb: scale-90 while dragging.
                vjs -> 0.9f
                thin -> 1.14f
                else -> 1.42f
            }
        } else {
            1f
        },
        animationSpec = kittySpringSpec(KittySpring.press()),
        label = "thumbScale",
    )
    val trackHeightDp by animateFloatAsState(
        targetValue = when {
            // Video.js v10 Default seek track: 4px, and it stays 4px while scrubbing.
            vjs -> 4f
            thin && scrubbing -> 3.2f
            thin -> 2.4f
            scrubbing -> 6f
            else -> 4.5f
        },
        animationSpec = kittySpringSpec(KittySpring.layout()),
        label = "trackHeight",
    )
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnFinished by rememberUpdatedState(onScrubFinished)
    val density = LocalDensity.current
    val view = LocalView.current
    // Video.js v10 Default seek — translucent white rails (not classic v8 blue-gray).
    val vjsRail = Color.White.copy(alpha = 0.20f)
    val vjsLoad = Color.White.copy(alpha = 0.30f)
    val trackIdle = remember(thin, vjs) {
        when {
            vjs -> vjsRail
            thin -> Color.White.copy(alpha = 0.28f)
            else -> Color(0xFF292929)
        }
    }
    val trackBuffered = remember(thin, vjs) {
        when {
            vjs -> vjsLoad
            thin -> Color.White.copy(alpha = 0.42f)
            else -> Color(0xFF707070)
        }
    }
    // The v10 fill is the primary colour, which is white in the default skin.
    val playhead = remember(vjs) {
        if (vjs) Color.White else site.anikitty.app.ui.theme.KittyGreen
    }
    var focused by remember { mutableStateOf(false) }
    var latestFraction by remember { mutableFloatStateOf(clamped) }
    val markerEdges = remember(skipTimes, durationMs) {
        scrubMarkerEdges(skipTimes, durationMs)
    }
    // Skip stamps often arrive after duration — keep the gesture on live edges.
    val latestMarkerEdges by rememberUpdatedState(markerEdges)

    fun jumpBy(deltaMs: Long) {
        if (durationMs <= 0L) return
        val baseMs = latestFraction * durationMs
        val next = (baseMs + deltaMs).coerceIn(0f, durationMs.toFloat()) / durationMs
        latestFraction = next
        latestOnScrub(next)
        latestOnFinished(next)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) latestFraction = clamped
            }
            .semantics {
                contentDescription = seekBarDescription(clamped, durationMs)
                progressBarRangeInfo = ProgressBarRangeInfo(clamped.coerceIn(0f, 1f), 0f..1f)
                setProgress { value ->
                    if (durationMs <= 0L) return@setProgress false
                    val next = value.coerceIn(0f, 1f)
                    latestFraction = next
                    latestOnScrub(next)
                    latestOnFinished(next)
                    true
                }
            }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        jumpBy(-10_000)
                        true
                    }
                    Key.DirectionRight -> {
                        jumpBy(10_000)
                        true
                    }
                    else -> false
                }
            }
            .border(
                if (focused) 2.dp else 0.dp,
                Color.White.copy(alpha = if (focused) 0.85f else 0f),
                RoundedCornerShape(8.dp),
            ),
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(
                    when {
                        vjs -> 40.dp
                        thin -> 44.dp
                        else -> 32.dp
                    },
                )
                // Restart only when the drag coordinate space changes.
                // Duration (0→real) and late AniSkip stamps must not cancel
                // an in-flight drag — live values via rememberUpdatedState.
                .pointerInput(trackWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val slop = viewConfiguration.touchSlop
                        val start = down.position
                        fun fractionAt(x: Float): Float {
                            if (trackWidthPx <= 0f) return 0f
                            return (x / trackWidthPx).coerceIn(0f, 1f)
                        }
                        var latest = fractionAt(start.x)
                        var dragging = false
                        var finished = false
                        try {
                            while (true) {
                                if (!dragging) {
                                    val event = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                        awaitPointerEvent()
                                    }
                                    if (event == null) {
                                        dragging = true
                                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                                        latestFraction = latest
                                        latestOnScrub(latest)
                                        continue
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) break
                                    if (!change.pressed) {
                                        latestFraction = latest
                                        latestOnScrub(latest)
                                        latestOnFinished(latest)
                                        finished = true
                                        break
                                    }
                                    val dx = change.position.x - start.x
                                    val dy = change.position.y - start.y
                                    if (dx * dx + dy * dy > slop * slop) {
                                        dragging = true
                                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                                        change.consume()
                                        latest = fractionAt(change.position.x)
                                        latestFraction = latest
                                        latestOnScrub(latest)
                                    }
                                } else {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                                        latestOnFinished(latest)
                                        finished = true
                                        break
                                    }
                                    change.consume()
                                    val next = fractionAt(change.position.x)
                                    if (scrubCrossedMarker(latest, next, latestMarkerEdges)) {
                                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                                    }
                                    latest = next
                                    latestFraction = latest
                                    latestOnScrub(latest)
                                }
                            }
                        } finally {
                            if (dragging && !finished) {
                                KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                                latestOnFinished(latest)
                            }
                        }
                    }
                },
        ) {
            val cy = size.height / 2f
            val trackH = trackHeightDp.dp.toPx()
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            val unplayed = trackIdle
            val bufferedColor = trackBuffered
            val played = playhead
            val dur = durationMs.coerceAtLeast(1L).toFloat()
            // v10 chapters are cuts in the line: a 1px gap at every chapter edge.
            val chapterEdges = if (vjs && durationMs > 0 && !skipTimes.isEmpty) {
                skipTimes.segments
                    .flatMap { (_, iv) -> listOf(iv.startMs / dur, iv.endMs / dur) }
                    .filter { it > 0f && it < 1f }
                    .sorted()
                    .distinct()
            } else {
                emptyList()
            }
            val gapPx = 1.dp.toPx()

            drawIntoCanvas { canvas ->
                if (chapterEdges.isNotEmpty()) {
                    canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
                }

                drawRoundRect(
                    color = unplayed,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = radius,
                )

                val bufferedW = size.width * buffered.coerceIn(0f, 1f)
                if (bufferedW > 0f) {
                    // Flat grey buffered rail on every surface.
                    drawRoundRect(
                        color = bufferedColor,
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(bufferedW, trackH),
                        cornerRadius = radius,
                    )
                }

                val progressW = size.width * animatedProgress
                if (progressW > 0f) {
                    drawRoundRect(
                        color = played,
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(progressW, trackH),
                        cornerRadius = radius,
                    )
                }

                if (chapterEdges.isNotEmpty()) {
                    chapterEdges.forEach { edge ->
                        val x = size.width * edge
                        drawRect(
                            color = Color.Transparent,
                            topLeft = Offset(x - gapPx / 2f, 0f),
                            size = Size(gapPx, size.height),
                            blendMode = BlendMode.Clear,
                        )
                    }
                    canvas.restore()
                }

                if (!vjs && durationMs > 0 && !skipTimes.isEmpty) {
                    val tickH = trackH * 2.1f
                    skipTimes.segments.forEach { (kind, iv) ->
                        val start = (iv.startMs / dur).coerceIn(0f, 1f)
                        val end = (iv.endMs / dur).coerceIn(0f, 1f)
                        val left = size.width * start
                        val w = (size.width * (end - start)).coerceAtLeast(trackH)
                        val marker = when (kind) {
                            "intro" -> Color.White.copy(alpha = 0.55f)
                            "credits" -> Color.White.copy(alpha = 0.32f)
                            else -> Color.White.copy(alpha = 0.22f)
                        }
                        if (!thin) drawRoundRect(
                            color = marker,
                            topLeft = Offset(left, cy - trackH / 2f),
                            size = Size(w, trackH),
                            cornerRadius = radius,
                        )
                        // Edge ticks so intro/credits boundaries read as glass cuts.
                        val tickAlpha = when (kind) {
                            "intro" -> 0.78f
                            "credits" -> 0.48f
                            else -> 0.32f
                        }
                        listOf(start, end).forEach { edge ->
                            val x = size.width * edge
                            if (thin) {
                                // Spec notch: a 2dp cut through the line at each
                                // chapter edge (page black shows through).
                                if (edge > 0f && edge < 1f) {
                                    drawRect(
                                        color = Color(0xFF080808),
                                        topLeft = Offset(x - 1.dp.toPx(), cy - trackH),
                                        size = Size(2.dp.toPx(), trackH * 2f),
                                    )
                                }
                                return@forEach
                            }
                            drawRoundRect(
                                color = Color.White.copy(alpha = tickAlpha),
                                topLeft = Offset(x - 0.75.dp.toPx(), cy - tickH / 2f),
                                size = Size(1.5.dp.toPx(), tickH),
                                cornerRadius = CornerRadius(0.75.dp.toPx(), 0.75.dp.toPx()),
                            )
                        }
                    }
                }

                val thumbBase = when {
                    // v10 thumb is 12px; it only shows while the slider is in use.
                    vjs -> 6.dp
                    thin && scrubbing -> 7.dp
                    thin -> 6.dp
                    scrubbing -> 8.dp
                    else -> 7.dp
                }
                val thumbR = thumbBase.toPx() * thumbScale
                val thumbX = progressW.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR))
                val thumbCenter = Offset(thumbX, cy)
                if (vjs) {
                    if (scrubbing) {
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.28f),
                            radius = thumbR + 1.5.dp.toPx(),
                            center = thumbCenter,
                        )
                        drawCircle(
                            color = Color.White,
                            radius = thumbR,
                            center = thumbCenter,
                        )
                    }
                } else if (thin) {
                    drawCircle(
                        color = Color.Black.copy(alpha = if (scrubbing) 0.35f else 0.22f),
                        radius = thumbR + 1.6.dp.toPx(),
                        center = thumbCenter,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = thumbR,
                        center = thumbCenter,
                    )
                } else {
                    // Flat white thumb with a soft black halo so it holds on bright art.
                    drawCircle(
                        color = Color.Black.copy(alpha = if (scrubbing) 0.40f else 0.28f),
                        radius = thumbR + 2.dp.toPx(),
                        center = thumbCenter,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = thumbR,
                        center = thumbCenter,
                    )
                }
            }
        }
    }
}
