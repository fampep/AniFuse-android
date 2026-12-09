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
 * One type scale for the whole app, set to the UI v3 render sheet. Screens pick
 * a role instead of passing raw `fontSize` values, so headings and labels stay
 * the same everywhere. v3 is a dense scale: a screen title is 24/800, a section
 * head 16/750, a card title 12/650 and a fact line 10.5/600.
 */
object KittyType {
    /** Screen header title: "Discover", "Library", "Profile". */
    val display = TextStyle(
        fontSize = 24.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight(800),
        letterSpacing = (-0.9).sp,
    )

    /** Screen header title on pushed pages. */
    val title = TextStyle(
        fontSize = 24.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight(800),
        letterSpacing = (-0.9).sp,
    )

    /** Card and sheet titles: the watch-page title, the profile name. */
    val heading = TextStyle(
        fontSize = 17.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight(800),
        letterSpacing = (-0.4).sp,
    )

    /** Row and body copy. */
    val body = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Eyebrows, section labels, chips: SPOTLIGHT, WATCHING NOW. */
    val label = TextStyle(
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight(700),
        letterSpacing = 1.3.sp,
    )

    /** Section heads: "Continue watching", "Popular this season". */
    val section = TextStyle(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight(750),
        letterSpacing = (-0.35).sp,
    )

    /** Card titles under posters and in rows; two lines max. */
    val cardTitle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight(650),
        letterSpacing = (-0.1).sp,
    )

    /** Facts under a card title: "TV • 12 eps", studio, airing countdown. */
    val meta = TextStyle(
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight(600),
        letterSpacing = 0.1.sp,
    )

    /** Chips and pills: EP n, genre, sub/dub. */
    val chip = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight(600),
        letterSpacing = 0.2.sp,
    )

    /** Secondary copy under titles and in lists. */
    val caption = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Compact body copy: synopses, bios and notes. */
    val bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Button and dock-pill labels. */
    val button = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight(650),
        letterSpacing = (-0.1).sp,
    )

    /** Filter chips, tabs and small pills; [chip] is the bolder EP n form. */
    val pill = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight(600),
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

/**
 * Corner radii, set to the UI v3 sheet: cards are 12dp, the hero and the
 * "door" tiles 14dp, poster covers 8dp, the dock 22dp. Chips and badges use
 * [pill].
 */
object KittyRadius {
    /** Thumbnails, list-row art, small plates. */
    val xs = 8.dp
    /** Poster covers. */
    val poster = 8.dp
    /** Cards, rows, stat tiles, empty states. */
    val sm = 12.dp
    /** Hero, door tiles, larger cards. */
    val md = 14.dp
    val lg = 18.dp
    /** The floating dock. */
    val feature = 22.dp
    /** Buttons and episode-grid cells. */
    val button = 10.dp
    val sheet = 24.dp
    /** The search field. */
    val search = 13.dp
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
