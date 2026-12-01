// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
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
    val miruroSideWidth: Dp,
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
        miruroSideWidth = 400.dp,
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
        miruroSideWidth = 360.dp,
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
        miruroSideWidth = 320.dp,
        heroHeight = 440.dp,
        bottomPad = 124.dp,
        shelfTake = 14,
        continueColumns = 3,
    )
    else -> {
        // Phone hero follows the banner's own proportions instead of a fixed
        // 438 dp box, which used to crop ~half of every 16:9 backdrop.
        val gutter = 16.dp
        val content = (maxWidth - gutter * 2).coerceAtLeast(240.dp)
        HomeAdaptive(
            maxWidth = maxWidth,
            contentMaxWidth = maxWidth,
            gutter = gutter,
            posterWidth = 124.dp,
            railPosterWidth = 112.dp,
            continueWidth = 268.dp,
            miruroSideWidth = 300.dp,
            heroHeight = (content * 0.72f).coerceIn(260.dp, 400.dp),
            bottomPad = 124.dp,
            shelfTake = 8,
            continueColumns = 2,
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
        // Keep the hero banner inside the visible window: landscape phones and
        // short tablets used to give it more height than the screen had.
        val cap = (height * 0.5f).coerceIn(240.dp, 560.dp)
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
