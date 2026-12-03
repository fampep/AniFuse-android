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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val KittyGlassShape = RoundedCornerShape(28.dp)
val KittyGlassShapeTight = RoundedCornerShape(18.dp)
val KittyGlassShapePill = RoundedCornerShape(999.dp)

/**
 * Docks and control bars are flat: solid black with a white hairline, or a
 * solid white pill. Nothing here is translucent and nothing carries a sheen.
 */
val KittyDockFill = KittyMono.Black
val KittyDockStroke = KittyMono.Hairline
val KittyChromeFill = KittyMono.Black
val KittyChromeStroke = KittyMono.Hairline

/** Solid dark panel with a #292929 hairline. No frosted sheen, no drop shadow. */
fun Modifier.kittyGlass(
    shape: Shape = KittyGlassShape,
    elevated: Boolean = false,
): Modifier = this
    .clip(shape)
    .background(if (elevated) KittySurfaceElevated else KittySurface)
    .border(1.dp, KittyOutline, shape)

fun Modifier.kittyGlassSoft(shape: Shape = KittyGlassShape): Modifier = this
    .clip(shape)
    .background(KittyGlass)
    .border(1.dp, KittyOutline, shape)

fun Modifier.kittyGlassField(shape: Shape = KittyGlassShapeTight): Modifier = this
    .clip(shape)
    .background(KittySurface)
    .border(1.dp, KittyOutlineSoft, shape)

/** Kept for older call sites. The mirror sheen is gone; this is a flat panel. */
fun Modifier.kittyGlassMirror(
    shape: Shape = KittyGlassShape,
    elevation: Dp = 12.dp,
): Modifier = kittyGlass(shape = shape, elevated = elevation > 8.dp)

/**
 * Floating chrome: docks, header clusters, control bars. Solid #080808 with a
 * 0.5dp white hairline. [elevation] only lifts the piece off artwork with a
 * soft black shadow; it never adds a highlight.
 */
fun Modifier.kittyFloatingChrome(
    shape: Shape = KittyGlassShapePill,
    elevation: Dp = 16.dp,
): Modifier = this
    .then(
        if (elevation > 0.dp) {
            Modifier.shadow(
                elevation = elevation.coerceAtMost(12.dp),
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.4f),
            )
        } else {
            Modifier
        },
    )
    .clip(shape)
    .background(KittyChromeFill)
    .border(0.5.dp, KittyChromeStroke, shape)

/** The other flat dock: a solid white pill. Put black type and icons on it. */
fun Modifier.kittyWhitePill(shape: Shape = KittyGlassShapePill): Modifier = this
    .clip(shape)
    .background(KittyMono.White)

/**
 * Rails, chips, and secondary pills: solid #151515 with a #292929 hairline.
 * Flat on purpose, so a row of chips reads as one even strip.
 */
fun Modifier.kittyGlassRail(
    shape: Shape = KittyGlassShapeTight,
    elevation: Dp = 10.dp,
): Modifier = this
    .clip(shape)
    .background(KittySurfaceElevated)
    .border(1.dp, KittyOutline, shape)

/** Page atmosphere — one grey step at the top, or flat black in AMOLED mode. */
@Composable
fun KittyAtmosphere(modifier: Modifier = Modifier) {
    LookState.ensure(androidx.compose.ui.platform.LocalContext.current)
    val glass = LookState.look != "amoled"
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(kittyPageBrush(glass)),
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
