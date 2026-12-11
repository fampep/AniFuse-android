// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.CaptionStyleCompat
import android.graphics.Color as AndroidColor
import site.anikitty.app.ui.theme.kittyFloatingChrome

internal enum class GestureHudKind { Brightness, Volume, Seek }

internal data class GestureHud(
    val kind: GestureHudKind,
    val level: Float,
    val caption: String? = null,
)

/**
 * Shared monochrome glass for gesture HUD / theater toasts —
 * Space floating chrome (Home → dock → Title → theater).
 */
internal fun Modifier.theaterGestureGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    elevation: Dp = 16.dp,
): Modifier = this.kittyFloatingChrome(shape = shape, elevation = elevation)

/**
 * One-time hint for the player's touch gestures. Shown once per install and
 * dismissed by tapping anywhere on it; never shown on TV (remote focus instead).
 */
@Composable
internal fun PlayerGestureHint(
    seekStepSeconds: Int = 10,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .theaterGestureGlass(shape = shape, elevation = 22.dp)
            .clickable(role = Role.Button, onClick = onDismiss)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Touch gestures",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            letterSpacing = (-0.3).sp,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Tap the picture to show controls\nDouble-tap the sides to skip ${seekStepSeconds.coerceAtLeast(1)}s\nHold the centre for 2×, swipe the edges for light and volume\nPinch to zoom, drag sideways to seek\nTap the clock to see time left",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Got it",
            color = Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
                .border(0.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                .padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

internal fun timingLabel(pad: Float): String = when {
    pad <= 0.09f -> "Low"
    pad <= 0.15f -> "Mid"
    pad <= 0.21f -> "High"
    else -> "Top"
}

internal fun boostLabel(level: Int): String = when (level) {
    1 -> "Low"
    2 -> "Medium"
    3 -> "High"
    else -> "Off"
}

internal fun edgeLabel(edge: Int): String = when (edge) {
    CaptionStyleCompat.EDGE_TYPE_OUTLINE -> "Outline"
    CaptionStyleCompat.EDGE_TYPE_RAISED -> "Raised"
    CaptionStyleCompat.EDGE_TYPE_DEPRESSED -> "Depressed"
    CaptionStyleCompat.EDGE_TYPE_NONE -> "None"
    else -> "Shadow"
}

internal fun bgLabel(mode: SubBgMode): String = when (mode) {
    SubBgMode.None -> "None"
    SubBgMode.Soft -> "Soft"
    SubBgMode.Blur -> "Plate"
    SubBgMode.Solid -> "Solid"
}

internal fun captionColors(): List<Pair<Int, String>> = listOf(
    AndroidColor.rgb(242, 242, 242) to "Grey",
    AndroidColor.WHITE to "White",
    AndroidColor.YELLOW to "Yellow",
    AndroidColor.CYAN to "Cyan",
    AndroidColor.rgb(255, 210, 140) to "Warm",
    AndroidColor.rgb(180, 255, 180) to "Mint",
    AndroidColor.rgb(220, 220, 255) to "Ice",
)

internal fun captionColorLabel(color: Int): String =
    captionColors().firstOrNull { it.first == color }?.second ?: "Custom"

internal fun sleepLabel(choice: Int): String = when (choice) {
    15 -> "15 min"
    30 -> "30 min"
    45 -> "45 min"
    60 -> "60 min"
    -1 -> "End"
    else -> "Off"
}

/** "14:32" / "1:02:03" left on an armed sleep timer. */
internal fun sleepRemainingLabel(remainingMs: Long): String {
    val total = (remainingMs.coerceAtLeast(0L) + 999L) / 1_000L
    val hours = total / 3_600L
    val minutes = (total % 3_600L) / 60L
    val seconds = total % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** Theater chrome line — the time left, not the length that was picked. */
internal fun sleepChromeLabel(choice: Int, remainingMs: Long): String? = when {
    choice <= 0 -> null
    choice == -1 -> "Sleep · end of episode"
    remainingMs > 0L -> "Sleep ${sleepRemainingLabel(remainingMs)}"
    else -> "Sleep"
}

/** Settings row value for the sleep timer. */
internal fun sleepMenuValue(choice: Int, remainingMs: Long): String = when {
    choice <= 0 -> "Off"
    choice == -1 -> "End of episode"
    remainingMs > 0L -> sleepRemainingLabel(remainingMs)
    else -> sleepLabel(choice)
}

/** Speed and sleep, shown while the controls are hidden. Null when both are idle. */
internal fun playerQuietBadge(speed: Float, sleepChoice: Int, remainingMs: Long): String? {
    val parts = listOfNotNull(
        speedLabel(speed).takeIf { kotlin.math.abs(speed - 1f) >= 0.01f },
        sleepChromeLabel(sleepChoice, remainingMs),
    )
    return parts.joinToString(" · ").ifBlank { null }
}

internal fun speedLabel(speed: Float): String = when {
    kotlin.math.abs(speed - 1f) < 0.01f -> "1×"
    speed == speed.toInt().toFloat() -> "${speed.toInt()}×"
    // Two decimals, trailing zeros trimmed: 1.25×, 1.5×, 0.75× (not "1.3×").
    else -> String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.') + "×"
}

/** Speed presets in the speed sheet. Every preset sits on the 0.1× grid. */
internal val PLAYER_SPEED_PRESETS = listOf(0.5f, 0.8f, 1f, 1.2f, 1.5f, 1.8f, 2f, 2.5f, 3f)

internal const val PLAYER_SPEED_MIN = 0.5f
internal const val PLAYER_SPEED_MAX = 3f

/** One tap of the speed control: a tenth of a rate, end to end. */
internal const val PLAYER_SPEED_STEP = 0.1f

/** One step (±0.1×) from [speed], snapped to the 0.1 grid and clamped. */
internal fun stepSpeed(speed: Float, up: Boolean): Float {
    val grid = kotlin.math.round(speed * 10f) / 10f
    val next = if (up) grid + PLAYER_SPEED_STEP else grid - PLAYER_SPEED_STEP
    return snapSpeed(next)
}

/** Clamp to the supported range and snap to 0.1× so labels stay clean. */
internal fun snapSpeed(speed: Float): Float =
    (kotlin.math.round(speed.coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX) * 10f) / 10f)
        .coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX)

/** Plain words for the speed readout. */
internal fun speedMood(speed: Float): String = when {
    kotlin.math.abs(speed - 1f) < 0.01f -> "Normal"
    speed < 1f -> "Slower"
    speed <= 2f -> "Faster"
    else -> "Rewatch pace"
}

/**
 * Pinch on the fullscreen stage: spread to zoom-fill, squeeze back to fit.
 * Small finger jitter (under 12%) keeps the current mode.
 */
internal fun pinchResizeMode(current: Int, startSpan: Float, endSpan: Float): Int {
    if (startSpan <= 0f || endSpan <= 0f) return current
    val ratio = endSpan / startSpan
    return when {
        ratio > 1.12f -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        ratio < 0.88f -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
        else -> current
    }
}
