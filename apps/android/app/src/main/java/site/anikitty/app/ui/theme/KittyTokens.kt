// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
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
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    )

    /** Eyebrows, section labels, chips. */
    val label = TextStyle(
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.7.sp,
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
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

/** Corner radii. Chips and badges use [pill]. */
object KittyRadius {
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val feature = 28.dp
    val button = 20.dp
    val sheet = 28.dp
    val search = 18.dp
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
