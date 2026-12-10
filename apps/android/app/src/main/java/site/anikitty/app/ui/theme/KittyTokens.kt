// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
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

// Durations, easing and springs live in Motion.kt, next to the reduced-motion
// switch every one of them honours.

/**
 * The two reading-comfort switches, kept next to the type scale they change.
 *
 * [textScaleCap] is the largest system font scale the app will draw at; 0 means
 * "follow the system" with no ceiling. [reduceTransparency] swaps the frosted
 * glass for a solid plate. Both live in their own prefs file, so a settings
 * page only has to call [setTextScaleCap] / [setReduceTransparency].
 */
object KittyA11y {
    private const val PREFS = "anikitty_a11y"

    /** Caps offered in Settings; 0 follows the system scale. */
    val textScaleCaps: List<Pair<Float, String>> = listOf(
        0f to "System",
        1.15f to "115%",
        1.3f to "130%",
        1.5f to "150%",
    )

    /** Largest system font scale drawn, or 0 to follow the system. */
    var textScaleCap by mutableStateOf(0f)
        private set

    /** True while frosted glass is replaced by a solid plate. */
    var reduceTransparency by mutableStateOf(false)
        private set

    private var loaded = false

    fun ensure(context: Context) {
        if (loaded) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        textScaleCap = prefs.getFloat("text_scale_cap", 0f).takeIf { it == 0f || it in 1f..2f } ?: 0f
        reduceTransparency = prefs.getBoolean("reduce_transparency", false)
        loaded = true
    }

    fun setTextScaleCap(context: Context, cap: Float) {
        textScaleCap = cap.takeIf { it == 0f || it in 1f..2f } ?: 0f
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat("text_scale_cap", textScaleCap)
            .apply()
    }

    fun setReduceTransparency(context: Context, on: Boolean) {
        reduceTransparency = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("reduce_transparency", on)
            .apply()
    }
}

/**
 * The system font scale with [KittyA11y.textScaleCap] applied. A cap only ever
 * holds text back: a system scale below 1 stays as it is.
 */
@Composable
fun kittyFontScale(): Float {
    val system = LocalConfiguration.current.fontScale
    val cap = KittyA11y.textScaleCap
    return if (cap <= 0f || system <= 0f) system else minOf(system, cap)
}

/**
 * This composition's density with the font scale capped, so a very large system
 * text size cannot break the layout. `dp` is untouched — only `sp` shrinks.
 */
@Composable
fun kittyCappedDensity(): Density {
    KittyA11y.ensure(LocalContext.current)
    val density = LocalDensity.current
    val scale = kittyFontScale()
    return if (density.fontScale == scale) density else Density(density.density, scale)
}

/** Wraps [content] in the capped text scale. The phone shell and the TV roots use it. */
@Composable
fun ProvideKittyTextScale(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides kittyCappedDensity(), content = content)
}
