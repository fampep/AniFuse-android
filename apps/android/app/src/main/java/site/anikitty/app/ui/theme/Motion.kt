// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * True when the system animator scale is off. Motion should snap instead of travel.
 *
 * Everything animated in the app reads this once per screen and passes the
 * answer to the helpers below, so a single switch turns the whole motion
 * language off instead of leaving half of it running.
 */
@Composable
fun prefersReducedMotion(): Boolean {
    val context = LocalContext.current
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)
    return scale == 0f
}

/**
 * The motion vocabulary: every duration and the one easing curve.
 *
 * Three lengths, no others. [enter] is something arriving, [exit] is something
 * leaving (always a little shorter, so an exit never outlasts the arrival it
 * follows), and [state] is a value changing in place.
 */
object KittyMotion {
    /** Something arriving on screen: a page, a sheet body, a row of chrome. */
    const val enter = 220

    /** Something leaving. */
    const val exit = 160

    /** A value changing in place: chip colour, progress fill, dock tint. */
    const val state = 180

    /** The one curve. Nothing eases any other way. */
    val ease: Easing = FastOutSlowInEasing

    /** Press dip: controls sink to this scale while held, then spring back. */
    const val pressScale = 0.96f

    /** Chips and tabs dip a little deeper so the spring reads on small targets. */
    const val chipPressScale = 0.92f

    /**
     * Scales a length by the system animator scale and returns 0 when that
     * scale is off, so a caller that cannot use [prefersReducedMotion] (a
     * non-composable scope) still snaps.
     */
    @Composable
    fun duration(millis: Int): Int {
        val scale = runCatching {
            Settings.Global.getFloat(
                LocalContext.current.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        if (scale == 0f) return 0
        return (millis * scale).toInt().coerceAtLeast(0)
    }
}

/**
 * The shared springs. Presses are quick and lively; layout moves (dock pill,
 * tab indicator, sheet) are softer. Use `kittySpringSpec` so reduced motion
 * snaps instead.
 */
object KittySpring {
    /** The one press response: sink, then bounce back. */
    fun <T> press(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)

    /** A control changing state: knob travel, chip fill, selected row. */
    fun <T> toggle(): SpringSpec<T> = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)

    /** Content moving inside a page: shared elements, expanding sections. */
    fun <T> layout(): SpringSpec<T> = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    /** Sheets and dialogs: settles without overshoot. */
    fun <T> sheet(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /** A page settling into place, and the poster that flies into it. */
    fun <T> page(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** A tween on the shared curve — the only way a duration should be spent. */
fun <T> kittyTween(millis: Int): TweenSpec<T> =
    tween(durationMillis = millis, easing = KittyMotion.ease)

/** The spec for a value changing in place, or a snap when motion is reduced. */
@Composable
fun <T> kittyStateSpec(): FiniteAnimationSpec<T> =
    if (prefersReducedMotion()) snap() else kittyTween(KittyMotion.state)

/** A shared spring, or a snap when motion is reduced. */
@Composable
fun <T> kittySpringSpec(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (prefersReducedMotion()) snap() else spec

/**
 * The shared transitions.
 *
 * These are plain functions so they can be built inside an `AnimatedContent`
 * `transitionSpec`, which is not a composable scope: the caller reads
 * [prefersReducedMotion] once at the top of the screen and passes it in.
 *
 * Every transition moves its parts on one clock — a screen never slides on one
 * length and fades on another — and reduced motion returns [EnterTransition.None].
 */
object KittyTransition {
    /** A swap inside one surface: a day, a badge, a status line. */
    fun swap(reduced: Boolean): ContentTransform = if (reduced) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        fadeIn(kittyTween(KittyMotion.enter)) togetherWith fadeOut(kittyTween(KittyMotion.exit))
    }

    /**
     * Tab switch, direction-aware: the incoming tab nudges in from the side it
     * sits on while the outgoing one leaves the other way.
     */
    fun tab(forward: Boolean, reduced: Boolean): ContentTransform = if (reduced) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        val dir = if (forward) 1 else -1
        (fadeIn(kittyTween(KittyMotion.enter)) + slideInHorizontally(kittyTween(KittyMotion.enter)) { it / 8 * dir }) togetherWith
            (fadeOut(kittyTween(KittyMotion.exit)) + slideOutHorizontally(kittyTween(KittyMotion.exit)) { -it / 10 * dir })
    }

    /** Pushing a page: the new page arrives from the trailing edge. */
    fun push(reduced: Boolean): ContentTransform = page(forward = true, reduced = reduced)

    /** Going back: the page returns from the leading edge. */
    fun back(reduced: Boolean): ContentTransform = page(forward = false, reduced = reduced)

    /** One direction-aware page transition; [push] and [back] are its two sides. */
    fun page(forward: Boolean, reduced: Boolean): ContentTransform = if (reduced) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        val dir = if (forward) 1 else -1
        (fadeIn(kittyTween(KittyMotion.enter)) + slideInHorizontally(kittyTween(KittyMotion.enter)) { it / 5 * dir }) togetherWith
            (fadeOut(kittyTween(KittyMotion.exit)) + slideOutHorizontally(kittyTween(KittyMotion.exit)) { -it / 6 * dir })
    }

    /** Chrome arriving: fades and slides on one clock. [offset] is the travel. */
    fun chromeIn(reduced: Boolean, offset: (Int) -> Int): EnterTransition = if (reduced) {
        EnterTransition.None
    } else {
        fadeIn(kittyTween(KittyMotion.enter)) + slideInVertically(kittyTween(KittyMotion.enter), offset)
    }

    /** Chrome leaving along the same line it arrived on. */
    fun chromeOut(reduced: Boolean, offset: (Int) -> Int): ExitTransition = if (reduced) {
        ExitTransition.None
    } else {
        fadeOut(kittyTween(KittyMotion.exit)) + slideOutVertically(kittyTween(KittyMotion.exit), offset)
    }

    /** A row, card or dialog body rising into place. */
    fun riseIn(reduced: Boolean): EnterTransition = chromeIn(reduced) { it / 8 }

    /** The same rise, reversed. */
    fun riseOut(reduced: Boolean): ExitTransition = chromeOut(reduced) { it / 8 }

    /** Fade only, for a piece that should not travel. */
    fun fadeInOnly(reduced: Boolean): EnterTransition = if (reduced) {
        EnterTransition.None
    } else {
        fadeIn(kittyTween(KittyMotion.enter))
    }

    /** The same fade, leaving. */
    fun fadeOutOnly(reduced: Boolean): ExitTransition = if (reduced) {
        ExitTransition.None
    } else {
        fadeOut(kittyTween(KittyMotion.exit))
    }
}

/**
 * The one way a row, card or dialog body appears as it loads: a short fade
 * with a small rise.
 *
 * The caller owns when this enters composition, so a scroll recycle does not
 * replay it. Reduced motion draws the content in place.
 */
@Composable
fun Modifier.kittyArrive(): Modifier {
    if (prefersReducedMotion()) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, kittyTween(KittyMotion.enter))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 12.dp.toPx()
    }
}

/**
 * The one way a sheet or dialog body opens: the same fade, on a longer rise
 * that settles on the sheet spring instead of the row tween.
 *
 * Reduced motion draws the surface in place.
 */
@Composable
fun Modifier.kittySheetIn(): Modifier {
    if (prefersReducedMotion()) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, KittySpring.sheet())
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24.dp.toPx()
    }
}

/** Soft moving highlight used while a poster, banner, or row is still loading. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val reduced = prefersReducedMotion()
    val base = KittyMono.Carbon
    val highlight = KittyMono.Line
    val labeled = modifier.semantics { contentDescription = "Loading" }
    if (reduced) {
        androidx.compose.foundation.layout.Box(labeled.background(base))
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val travel by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerX",
    )
    androidx.compose.foundation.layout.Box(
        labeled.background(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(travel * 900f - 400f, 0f),
                end = Offset(travel * 900f, 240f),
            ),
        ),
    )
}
