// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import site.anikitty.app.ui.theme.prefersReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * AniFuse mark — custom geometric capital A (notches + floating crossbar).
 * Artwork carries colour; the logo stays monochrome white.
 */
@Composable
fun PrismMark(
    modifier: Modifier = Modifier,
    glow: Boolean = true,
    contentDescription: String? = "AniFuse",
) {
    val reduced = prefersReducedMotion()
    val phase by rememberInfiniteTransition(label = "anifuse-a").animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "a-phase",
    )
    val livePhase = if (reduced || !glow) 0f else phase

    Canvas(
        modifier = modifier.semantics {
            if (contentDescription != null) {
                this.contentDescription = contentDescription
            }
        },
    ) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f

        fun pt(x: Float, y: Float) = Offset(cx + (x - 54f) / 108f * s, cy + (y - 54f) / 108f * s)

        val ink = Color.White
        val bloom = 0.45f + 0.35f * sin(livePhase)
        val barY = 54f + sin(livePhase * 0.85f) * 1.15f

        if (glow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.12f + bloom * 0.10f),
                        Color.White.copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = s * 0.52f,
                ),
                radius = s * 0.52f,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f + bloom * 0.06f),
                radius = s * 0.38f,
                center = Offset(cx, cy),
                style = Stroke(width = s * 0.016f),
            )
        }

        // Legs + counter void + outer notches (letter DNA).
        val letter = Path().apply {
            fillType = PathFillType.EvenOdd
            moveTo(pt(54f, 20f).x, pt(54f, 20f).y)
            lineTo(pt(78f, 84f).x, pt(78f, 84f).y)
            lineTo(pt(67.2f, 84f).x, pt(67.2f, 84f).y)
            lineTo(pt(62.4f, 69.2f).x, pt(62.4f, 69.2f).y)
            lineTo(pt(45.6f, 69.2f).x, pt(45.6f, 69.2f).y)
            lineTo(pt(40.8f, 84f).x, pt(40.8f, 84f).y)
            lineTo(pt(30f, 84f).x, pt(30f, 84f).y)
            close()
            // Tall counter so the crossbar can float clear of the legs.
            moveTo(pt(54f, 34f).x, pt(54f, 34f).y)
            lineTo(pt(48.2f, 54.5f).x, pt(48.2f, 54.5f).y)
            lineTo(pt(59.8f, 54.5f).x, pt(59.8f, 54.5f).y)
            close()
            // Left notch
            addOval(Rect(pt(34.2f, 52f), pt(43f, 60.8f)))
            // Right notch
            addOval(Rect(pt(65f, 52f), pt(73.8f, 60.8f)))
        }
        drawPath(letter, color = ink)

        // Floating crossbar — never welded to the legs.
        val bar = Path().apply {
            moveTo(pt(46f, barY).x, pt(46f, barY).y)
            lineTo(pt(62f, barY).x, pt(62f, barY).y)
            lineTo(pt(60.4f, barY + 5.2f).x, pt(60.4f, barY + 5.2f).y)
            lineTo(pt(47.6f, barY + 5.2f).x, pt(47.6f, barY + 5.2f).y)
            close()
        }
        drawPath(bar, color = ink)
    }
}
