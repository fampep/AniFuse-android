// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import site.anikitty.app.ui.theme.KittyA11y
import site.anikitty.app.ui.theme.kittyCappedDensity

internal val LocalStageHaze = staticCompositionLocalOf<HazeState?> { null }
internal val LocalStageBackPose = compositionLocalOf { StageBackPose.Rest }

private val NightFrost = HazeStyle(
    backgroundColor = Color(0xFF080808),
    tint = HazeTint(Color(0xCC080808)),
    blurRadius = 24.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color(0xE6101010)),
)

/** UI v3 dock glass: rgba(19,19,20,.66) over a 22dp blur, no sheen. */
private val DockFrost = HazeStyle(
    backgroundColor = Color(0xFF131314),
    tint = HazeTint(Color(0xA8131314)),
    blurRadius = 22.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color(0xE6131314)),
)

/** Opaque plate drawn in place of [NightFrost] when transparency is reduced. */
private val NightPlate = Color(0xFF080808)

/** Opaque plate drawn in place of [DockFrost] when transparency is reduced. */
private val DockPlate = Color(0xFF131314)

/**
 * One haze source and one predictive-back pose for the shell under this call.
 * Inline so screen `return`s inside [content] still leave the host composable.
 * The text scale is capped here too, so the whole shell reads at one size.
 */
@Composable
internal fun ProvideStageChrome(
    pose: StageBackPose,
    content: @Composable () -> Unit,
) {
    val haze = remember { HazeState() }
    CompositionLocalProvider(
        LocalStageHaze provides haze,
        LocalStageBackPose provides pose,
        LocalDensity provides kittyCappedDensity(),
        content = content,
    )
}

/** Samples the page so floating chrome can blur the artwork behind it. */
@Composable
internal fun Modifier.stageHazeSource(): Modifier {
    val state = LocalStageHaze.current ?: return this
    return this.hazeSource(state)
}

/**
 * The one glass surface left in AniFuse. Use it only on chrome that floats over
 * artwork at the top of a page (a header cluster over a hero). Docks and control
 * bars never use it: they are flat. Real backdrop blur on API 31+ when the
 * device is not low-RAM; otherwise a solid #080808 scrim. No sheen, no light variant.
 *
 * With "Reduce transparency" on, the blur is skipped entirely and [solidFill] is
 * painted opaque — the same plate, without anything showing through it.
 */
@Composable
internal fun Modifier.stageFrosted(
    shape: androidx.compose.ui.graphics.Shape,
    style: HazeStyle = NightFrost,
    stroke: Color = StageGlassStroke,
    strokeWidth: androidx.compose.ui.unit.Dp = 0.5.dp,
    solidFill: Color = NightPlate,
): Modifier {
    val state = LocalStageHaze.current
    val blur = frostBlurEnabled()
    KittyA11y.ensure(LocalContext.current)
    val frosted = when {
        KittyA11y.reduceTransparency -> this.clip(shape).background(solidFill)
        state != null -> this.clip(shape).hazeEffect(state, style) {
            blurEnabled = blur
        }
        else -> this.clip(shape).background(StageGlassFill)
    }
    return frosted.border(strokeWidth, stroke, shape)
}

/**
 * The UI v3 floating dock surface: blurred glass at 66% over whatever scrolls
 * underneath, with a 9% white hairline. Falls back to a solid plate on API < 31
 * or a low-RAM device, and on a reduced-transparency setting.
 */
@Composable
internal fun Modifier.stageDockGlass(shape: androidx.compose.ui.graphics.Shape): Modifier =
    stageFrosted(
        shape = shape,
        style = DockFrost,
        stroke = Color.White.copy(alpha = 0.09f),
        strokeWidth = 1.dp,
        solidFill = DockPlate,
    )

@Composable
internal fun Modifier.stagePredictive(): Modifier {
    val pose = LocalStageBackPose.current
    if (pose == StageBackPose.Rest) return this
    return this.graphicsLayer {
        translationX = size.width * pose.translationFraction
        alpha = pose.alpha
        scaleX = pose.scale
        scaleY = pose.scale
    }
}

@Composable
internal fun frostBlurEnabled(): Boolean {
    if (Build.VERSION.SDK_INT < 31) return false
    val context = LocalContext.current
    return remember(context) { !isLowRam(context) }
}

internal fun isLowRam(context: Context): Boolean {
    val manager = context.getSystemService(ActivityManager::class.java) ?: return false
    return manager.isLowRamDevice
}
