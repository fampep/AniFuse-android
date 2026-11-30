// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.app.SpaceChromePill
import site.anikitty.app.ui.theme.KittyHaptics

/** Human label for AniSkip / credits chips (Plex-style CTA copy). */
internal fun glassSkipLabel(kind: String): String = when (kind) {
    "intro" -> "Skip Intro"
    "credits" -> "Skip Outro"
    "recap" -> "Skip Recap"
    "preview" -> "Skip Preview"
    else -> "Skip"
}

/**
 * Bottom inset so the Skip chip clears the floating glass dock when chrome is up.
 * Cast transport is slightly taller; chrome-down stays flush to the safe edge.
 */
internal fun glassSkipBottomPaddingDp(chromeUp: Boolean, casting: Boolean): Dp = when {
    !chromeUp -> 22.dp
    casting -> 136.dp
    else -> 128.dp
}

@Composable
internal fun GlassSkipChip(
    kind: String,
    casting: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    // Cast keeps a touch of extra breathing room beside the taller cast dock.
    SpaceChromePill(
        label = glassSkipLabel(kind),
        onClick = {
            KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
            onSkip()
        },
        modifier = modifier
            .then(if (casting) Modifier.padding(2.dp) else Modifier)
            .clearAndSetSemantics { contentDescription = skipActionDescription(kind) },
    )
}
