// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The watch-page layout of the stage: whether the phone is held sideways, the
 * video column width and the insets it respects, plus the tab the page shows.
 */
internal class PlayerStageLayout(
    val watchSplit: Boolean,
    val watchSplitWidth: Dp,
    val watchSlotAlign: Alignment,
    val watchSplitInsets: WindowInsets,
    val watchStatusInsets: WindowInsets,
    val watchTabState: MutableState<String>,
) {
    /** The 16:9 video slot of the watch page: full width in portrait, the left column when split. */
    fun Modifier.slot(): Modifier = if (watchSplit) {
        this
            .windowInsetsPadding(watchSplitInsets)
            .width(watchSplitWidth)
            .aspectRatio(16f / 9f)
    } else {
        this
            .fillMaxWidth()
            .windowInsetsPadding(watchStatusInsets)
            .aspectRatio(16f / 9f)
    }
}

/** Reads the configuration and insets once per composition, in the order the screen always did. */
@Composable
internal fun rememberPlayerStageLayout(ctx: PlayerScreenContext): PlayerStageLayout {
    val anilistId = ctx.anilistId
    val television = ctx.television
    val theater = ctx.theater
    var inPip by ctx.inPipState
    // Phone held sideways (not fullscreen): video + dock on the left, page on the right.
    val watchConfig = LocalConfiguration.current
    val watchSplit = !television && !theater && !inPip &&
        watchPageSplit(watchConfig.screenWidthDp, watchConfig.screenHeightDp)
    val watchSplitWidth = watchSplitVideoWidthDp(watchConfig.screenWidthDp, watchConfig.screenHeightDp).dp
    val watchSlotAlign = if (watchSplit) Alignment.TopStart else Alignment.TopCenter
    // The watch page tab survives rotating between stacked and split.
    val watchTabState = androidx.compose.runtime.saveable.rememberSaveable(anilistId) { mutableStateOf("") }
    // Insets are read here (composable getters), not inside the modifier helper.
    val watchSplitInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Start)
    val watchStatusInsets = WindowInsets.statusBars
    return PlayerStageLayout(
        watchSplit = watchSplit,
        watchSplitWidth = watchSplitWidth,
        watchSlotAlign = watchSlotAlign,
        watchSplitInsets = watchSplitInsets,
        watchStatusInsets = watchStatusInsets,
        watchTabState = watchTabState,
    )
}
