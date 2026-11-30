// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.CaptionStyleCompat
import android.graphics.Color as AndroidColor

internal enum class GestureHudKind { Brightness, Volume, Seek }

internal data class GestureHud(
    val kind: GestureHudKind,
    val level: Float,
    val caption: String? = null,
)

/** Shared monochrome glass plate for gesture HUD / theater toasts. */
internal fun Modifier.theaterGestureGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    elevation: Dp = 16.dp,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.55f),
        spotColor = Color.Black.copy(alpha = 0.38f),
    )
    .clip(shape)
    .background(Color(0xF0101012))
    .background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.20f),
                Color.Transparent,
                Color.White.copy(alpha = 0.05f),
            ),
        ),
    )
    .border(0.5.dp, Color.White.copy(alpha = 0.36f), shape)

/**
 * One-time hint for the player's touch gestures. Shown once per install and
 * dismissed by tapping anywhere on it; never shown on TV (remote focus instead).
 */
@Composable
internal fun PlayerGestureHint(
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
            "Double-tap left or right to seek 10s\nDrag the left edge for brightness, the right edge for volume\nLong-press to play at 2×",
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
    -1 -> "End"
    else -> "Off"
}

internal fun speedLabel(speed: Float): String = when {
    kotlin.math.abs(speed - 1f) < 0.01f -> "1×"
    speed == speed.toInt().toFloat() -> "${speed.toInt()}×"
    else -> String.format(java.util.Locale.US, "%.2g×", speed)
}
