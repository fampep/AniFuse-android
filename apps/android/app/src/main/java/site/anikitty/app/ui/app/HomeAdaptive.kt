// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Home layout tokens for phone → tablet → large tablet.
 *
 * Aligns with [posterColumns] breakpoints (600 / 840 / 1000) so Discover and
 * Home share the same width grammar without Material WindowSizeClass yet.
 */
@Immutable
internal data class HomeAdaptive(
    val maxWidth: Dp,
    /** Cap the feed column so 12–13" tablets do not stretch gutters forever. */
    val contentMaxWidth: Dp,
    val gutter: Dp,
    val posterWidth: Dp,
    val railPosterWidth: Dp,
    val continueWidth: Dp,
    val heroHeight: Dp,
    val bottomPad: Dp,
    val shelfTake: Int,
    val continueColumns: Int,
) {
    val wide: Boolean get() = maxWidth >= 600.dp
    val expanded: Boolean get() = maxWidth >= 840.dp
}

internal val LocalHomeAdaptive = compositionLocalOf { homeAdaptiveFor(411.dp) }

internal fun homeAdaptiveFor(maxWidth: Dp): HomeAdaptive = when {
    maxWidth >= 1000.dp -> HomeAdaptive(
        maxWidth = maxWidth,
        contentMaxWidth = 1280.dp,
        gutter = 32.dp,
        posterWidth = 168.dp,
        railPosterWidth = 140.dp,
        continueWidth = 340.dp,
        heroHeight = 520.dp,
        bottomPad = 132.dp,
        shelfTake = 24,
        continueColumns = 4,
    )
    maxWidth >= 840.dp -> HomeAdaptive(
        maxWidth = maxWidth,
        contentMaxWidth = 1120.dp,
        gutter = 28.dp,
        posterWidth = 156.dp,
        railPosterWidth = 132.dp,
        continueWidth = 320.dp,
        heroHeight = 480.dp,
        bottomPad = 128.dp,
        shelfTake = 18,
        continueColumns = 3,
    )
    maxWidth >= 600.dp -> HomeAdaptive(
        maxWidth = maxWidth,
        contentMaxWidth = 920.dp,
        gutter = 24.dp,
        posterWidth = 148.dp,
        railPosterWidth = 124.dp,
        continueWidth = 300.dp,
        heroHeight = 440.dp,
        bottomPad = 124.dp,
        shelfTake = 14,
        continueColumns = 3,
    )
    else -> {
        // Phone values: 10dp gutter and four posters across, 6dp apart, from
        // spec-v2/home.jpg (720px = 360dp). Home v2 widens Continue cards so
        // about 1.7 show (two-line titles fit, and the peek says "scroll"), and
        // gives the hero a taller 1.7:1 stage so bottom text has room.
        val gutter = 10.dp
        val content = (maxWidth - gutter * 2).coerceAtLeast(240.dp)
        val poster = ((content - 6.dp * 3) / 4f).coerceIn(76.dp, 120.dp)
        HomeAdaptive(
            maxWidth = maxWidth,
            contentMaxWidth = maxWidth,
            gutter = gutter,
            posterWidth = poster,
            railPosterWidth = poster,
            continueWidth = ((content - 6.dp) / 1.7f).coerceIn(168.dp, 220.dp),
            heroHeight = (content * 0.59f).coerceIn(190.dp, 260.dp),
            bottomPad = 124.dp,
            shelfTake = 8,
            continueColumns = 3,
        )
    }
}

@Composable
internal fun rememberHomeAdaptive(maxWidth: Dp? = null): HomeAdaptive {
    val configuration = LocalConfiguration.current
    val width = maxWidth ?: configuration.screenWidthDp.dp
    val height = configuration.screenHeightDp.dp
    return remember(width, height) {
        val base = homeAdaptiveFor(width)
        // Miruro-style hero is tall on phones but never taller than the window.
        val cap = (height * 0.74f).coerceIn(300.dp, 620.dp)
        base.copy(heroHeight = minOf(base.heroHeight, cap))
    }
}

@Composable
internal fun ProvideHomeAdaptive(
    maxWidth: Dp,
    content: @Composable () -> Unit,
) {
    val adaptive = rememberHomeAdaptive(maxWidth)
    CompositionLocalProvider(LocalHomeAdaptive provides adaptive, content = content)
}

/** Widest a content column grows on a tablet: title, people and search pages. */
internal val WideColumnCap = 920.dp

/** Centres a full screen in a [WideColumnCap] column; below the cap it is a no-op. */
@Composable
internal fun WideColumn(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = WideColumnCap).fillMaxSize()) { content() }
    }
}
