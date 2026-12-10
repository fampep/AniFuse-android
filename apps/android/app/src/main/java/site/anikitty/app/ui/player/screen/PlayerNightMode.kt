// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import site.anikitty.app.ui.theme.KittyMotion
import site.anikitty.app.ui.theme.kittyTween
import site.anikitty.app.ui.theme.prefersReducedMotion

/** Player preference: night mode. Off until the viewer turns it on. */
internal const val NIGHT_MODE_KEY = "night_mode"

/** How much of the picture night mode takes away. */
private const val NIGHT_DIM_ALPHA = 0.34f

/** A little amber on top of the dim, so the picture is warmer, not just darker. */
private const val NIGHT_WARM_ALPHA = 0.10f

private val NightWarm = Color(0xFFFF8A2A)

/**
 * Night mode for the picture: a dim layer plus a slight warm tint.
 *
 * It is drawn over the video surface and under the chrome, and it never takes
 * a touch — the gestures, HUD and controls above it behave exactly as they do
 * with the setting off. The fade respects the reduced-motion setting, and the
 * layer is hidden from TalkBack because the menu row already announces it.
 */
@Composable
internal fun PlayerNightScrim(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduced = prefersReducedMotion()
    val strength by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = if (reduced) snap() else kittyTween<Float>(KittyMotion.enter),
        label = "nightMode",
    )
    if (strength <= 0f) return
    Box(modifier.fillMaxSize().clearAndSetSemantics { }) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = NIGHT_DIM_ALPHA * strength)),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(NightWarm.copy(alpha = NIGHT_WARM_ALPHA * strength)),
        )
    }
}
