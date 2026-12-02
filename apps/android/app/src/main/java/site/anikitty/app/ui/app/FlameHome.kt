// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.LocalKittyPalette

/** Deep ember at the hot end of the flame. */
internal val FlameEmber = Color(0xFFFF3D00)

/** Lighter flare used at the top of gradients. */
internal val FlameGold = Color(0xFFFFA23A)

/** Ember wash behind the whole Home screen. Fixed under the scrolling list. */
@Composable
internal fun FlameHomeBackdrop(modifier: Modifier = Modifier) {
    val accent = LocalKittyPalette.current.accent
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.30f),
                    accent.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.86f, size.height * 0.03f),
                radius = size.width * 0.95f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    FlameEmber.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.02f, size.height * 0.38f),
                radius = size.width * 0.80f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.10f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.55f, size.height * 0.94f),
                radius = size.width * 0.80f,
            ),
        )
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    accent.copy(alpha = 0.55f),
                    FlameEmber.copy(alpha = 0.30f),
                    Color.Transparent,
                ),
            ),
            start = Offset(0f, 0.6f),
            end = Offset(size.width, 0.6f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

/** Small flame silhouette for headings and selected chips. */
@Composable
internal fun FlameGlyph(modifier: Modifier = Modifier) {
    val accent = LocalKittyPalette.current.accent
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.02f)
            cubicTo(w * 0.62f, h * 0.24f, w * 0.88f, h * 0.36f, w * 0.80f, h * 0.64f)
            cubicTo(w * 0.74f, h * 0.87f, w * 0.55f, h * 0.98f, w * 0.42f, h * 0.94f)
            cubicTo(w * 0.20f, h * 0.87f, w * 0.15f, h * 0.60f, w * 0.30f, h * 0.42f)
            cubicTo(w * 0.34f, h * 0.55f, w * 0.39f, h * 0.61f, w * 0.43f, h * 0.64f)
            cubicTo(w * 0.46f, h * 0.48f, w * 0.43f, h * 0.22f, w * 0.50f, h * 0.02f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(FlameGold, accent, FlameEmber)),
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.14f),
            style = Stroke(width = 0.6.dp.toPx()),
        )
    }
}

/**
 * Section heading in the Home flame language: ember bar, optional eyebrow with
 * a flame mark, and an orange See all pill.
 */
@Composable
internal fun FlameHeading(
    title: String,
    subtitle: String? = null,
    eyebrow: String? = null,
    padded: Boolean = true,
    onMore: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (padded) Modifier.padding(horizontal = 16.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 11.dp)
                .size(width = 4.dp, height = if (eyebrow.isNullOrBlank()) 22.dp else 34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(FlameGold, palette.accent, FlameEmber),
                    ),
                ),
        )
        Column(modifier = Modifier.weight(1f)) {
            if (!eyebrow.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    FlameGlyph(modifier = Modifier.size(9.dp))
                    Text(
                        eyebrow.uppercase(),
                        color = palette.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.6.sp,
                    )
                }
                Spacer(modifier = Modifier.size(2.dp))
            }
            Text(
                title,
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 21.sp,
                letterSpacing = (-0.55).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.size(2.dp))
                Text(
                    subtitle,
                    color = palette.muted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
        if (onMore != null) {
            Spacer(modifier = Modifier.width(8.dp))
            FlameSeeAll(title = title, onClick = onMore)
        }
    }
}

@Composable
private fun FlameSeeAll(title: String, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .background(palette.accent.copy(alpha = 0.14f))
            .border(0.8.dp, palette.accent.copy(alpha = 0.38f), shape)
            .spacePress(onClick)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "See all",
            color = palette.accent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "See all $title",
            tint = palette.accent,
            modifier = Modifier.size(16.dp),
        )
    }
}
