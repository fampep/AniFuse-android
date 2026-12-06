// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** True while the sample library is on screen. Never means an AniList session. */
val LocalDemoMode = staticCompositionLocalOf { false }

/**
 * One type scale for the whole app. Screens pick a role instead of passing
 * raw `fontSize` values, so headings and labels stay the same everywhere.
 */
object KittyType {
    /** Page hero: "Continue watching". */
    val display = TextStyle(
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-1.0).sp,
    )

    /** Screen header title. */
    val title = TextStyle(
        fontSize = 30.sp,
        lineHeight = 35.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.9).sp,
    )

    /** Card and sheet titles. */
    val heading = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.35).sp,
    )

    /** Row and body copy. */
    val body = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Eyebrows, section labels, chips. */
    val label = TextStyle(
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.7.sp,
    )

    /** Section heads: "Continue watching", "Popular this season". */
    val section = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp,
    )

    /** Card titles under posters; two lines max. */
    val cardTitle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.05).sp,
    )

    /** Facts under a card title: "TV • 12 eps", studio, airing countdown. */
    val meta = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    )

    /** Chips and pills: EP n, genre, sub/dub. */
    val chip = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.2.sp,
    )

    /** Secondary copy under titles and in lists: 13sp, regular weight. */
    val caption = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Compact body copy: synopses, bios and notes at 14sp. */
    val bodySmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Button and dock-pill labels at 14sp. */
    val button = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    )

    /** Filter chips, tabs and small pills at 12sp; [chip] is the bolder EP n form. */
    val pill = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    )

    /** Times, counts, sizes — pair with tabular figures. */
    val mono = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
    )
}

/** Spacing steps used by cards, rows, and page gutters. */
object KittySpace {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val smd = 12.dp
    val md = 16.dp
    val mdl = 20.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp

    /** Page gutter on phones. Rows, headers and grids all start here. */
    val gutter = 16.dp
    /** Gap between posters in a shelf or grid. */
    val cardGap = 12.dp
    /** Gap between page sections. */
    val section = 28.dp
}

/** Corner radii. Chips and badges use [pill]. */
object KittyRadius {
    val xs = 6.dp
    val poster = 10.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val feature = 22.dp
    val button = 16.dp
    val sheet = 24.dp
    val search = 16.dp
    val pill = 999.dp
}

/** Shadow depth for cards and sheets. Flat pages stay at [none]. */
object KittyElevation {
    val none = 0.dp
    val card = 8.dp
    val raised = 14.dp
    val sheet = 20.dp
}

/**
 * Motion lengths. [duration] multiplies by the system animator scale and
 * returns 0 when that scale is off, so callers can snap instead of travel.
 */
object KittyMotion {
    const val fast = 160
    const val medium = 240
    const val slow = 320
    val ease: Easing = FastOutSlowInEasing

    /** Press dip: controls sink to this scale while held, then spring back. */
    const val pressScale = 0.96f
    /** Chips and tabs dip a little deeper so the spring reads on small targets. */
    const val chipPressScale = 0.92f

    @Composable
    fun duration(millis: Int): Int {
        val scale = Settings.Global.getFloat(
            LocalContext.current.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        if (scale == 0f) return 0
        return (millis * scale).toInt().coerceAtLeast(0)
    }
}

/**
 * Shared springs. Presses are quick and lively; layout moves (dock pill, tab
 * indicator, sheet) are softer. Reduced motion should use `snap()` instead.
 */
object KittySpring {
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.55f, stiffness = 700f)
    fun <T> toggle(): SpringSpec<T> = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)
    fun <T> layout(): SpringSpec<T> = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
}
