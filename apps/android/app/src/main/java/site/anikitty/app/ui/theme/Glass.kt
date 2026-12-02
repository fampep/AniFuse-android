// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val KittyGlassShape = RoundedCornerShape(28.dp)
val KittyGlassShapeTight = RoundedCornerShape(18.dp)
val KittyGlassShapePill = RoundedCornerShape(999.dp)

/** Floating dock / top chrome — translucent so artwork bleeds through. */
val KittyDockFill = Color(0xE60E1016)
val KittyDockStroke = Color(0x40FFFFFF)
val KittyChromeFill = Color(0xE60E1016)
val KittyChromeStroke = Color(0x30FFFFFF)

/** Solid dark panel — no frosted sheen. */
fun Modifier.kittyGlass(
    shape: Shape = KittyGlassShape,
    elevated: Boolean = false,
): Modifier = this
    .shadow(
        elevation = if (elevated) 14.dp else 8.dp,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.58f),
        spotColor = Color.Black.copy(alpha = 0.42f),
    )
    .clip(shape)
    .background(if (elevated) KittySurfaceElevated else KittySurface)
    .border(0.8.dp, Color.White.copy(alpha = 0.18f), shape)

fun Modifier.kittyGlassSoft(shape: Shape = KittyGlassShape): Modifier = this
    .clip(shape)
    .background(KittyGlass)
    .border(1.dp, Color.White.copy(alpha = 0.10f), shape)

fun Modifier.kittyGlassField(shape: Shape = KittyGlassShapeTight): Modifier = this
    .clip(shape)
    .background(KittySurface)
    .border(1.dp, KittyOutlineSoft, shape)

fun Modifier.kittyGlassMirror(
    shape: Shape = KittyGlassShape,
    elevation: Dp = 12.dp,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.52f),
        spotColor = Color.Black.copy(alpha = 0.36f),
    )
    .clip(shape)
    .background(KittyGlassStrong)
    .border(0.5.dp, Color.White.copy(alpha = 0.22f), shape)

/** Floating chrome capsule used by the home bar and glass sheets. */
fun Modifier.kittyFloatingChrome(
    shape: Shape = KittyGlassShapePill,
    elevation: Dp = 16.dp,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.58f),
        spotColor = Color.Black.copy(alpha = 0.40f),
    )
    .clip(shape)
    .background(KittyChromeFill)
    .background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.14f),
                Color.Transparent,
                Color.White.copy(alpha = 0.04f),
            ),
        ),
    )
    // Specular top edge — every floating capsule reads as a lit pane of glass.
    .drawBehind {
        val inset = 10.dp.toPx()
        if (size.width > inset * 2f) {
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(inset, 1.dp.toPx()),
                end = Offset(size.width - inset, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
    .border(0.5.dp, KittyChromeStroke, shape)

/**
 * Horizontal shelf / section rail — floating glass strip that lets poster
 * colour bleed under the chrome while keeping typography monochrome.
 */
fun Modifier.kittyGlassRail(
    shape: Shape = KittyGlassShapeTight,
    elevation: Dp = 10.dp,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.48f),
        spotColor = Color.Black.copy(alpha = 0.32f),
    )
    .clip(shape)
    .background(Color(0xCC0E1016))
    .background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.10f),
                Color.Transparent,
            ),
        ),
    )
    .border(0.8.dp, Color.White.copy(alpha = 0.16f), shape)

/** Page atmosphere — dark glass gradient, or flat black in AMOLED mode. */
@Composable
fun KittyAtmosphere(modifier: Modifier = Modifier) {
    LookState.ensure(androidx.compose.ui.platform.LocalContext.current)
    val glass = LookState.look != "amoled"
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(kittyPageBrush(glass))
            .then(
                if (glass) {
                    Modifier.drawBehind {
                        // Website atmosphere: warm bloom at the top and a
                        // faint cool glow to the right, over the dark lift.
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFF97316).copy(alpha = 0.14f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.04f),
                                radius = size.width * 0.85f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFF97316).copy(alpha = 0.07f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.88f, size.height * 0.28f),
                                radius = size.width * 0.55f,
                            ),
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.030f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = size.height * 0.28f,
                            ),
                        )
                        // Bottom vignette so the floating dock sits on ink, not flat grey.
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.60f),
                                ),
                                startY = size.height * 0.72f,
                                endY = size.height,
                            ),
                        )
                        // Hairline horizon under the status area.
                        drawLine(
                            color = Color.White.copy(alpha = 0.05f),
                            start = Offset(0f, size.height * 0.02f),
                            end = Offset(size.width, size.height * 0.02f),
                            strokeWidth = 1f,
                        )
                    }
                } else {
                    Modifier
                },
            ),
    )
}

@Composable
fun KittyGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = KittyGlassShape,
    elevated: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.kittyGlass(shape = shape, elevated = elevated),
        content = content,
    )
}
