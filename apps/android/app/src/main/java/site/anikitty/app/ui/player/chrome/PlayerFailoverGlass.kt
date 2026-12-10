// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.theme.kittyFloatingChrome

internal data class PlayerFailoverGlassState(
    val mode: PlayerFailoverMode,
    val hostHint: String? = null,
    val prefetchHot: Boolean = false,
)

@Composable
internal fun PlayerFailoverGlassPlate(
    visible: Boolean,
    mode: PlayerFailoverMode,
    hostHint: String?,
    hapticOnShow: Boolean,
    modifier: Modifier = Modifier,
    prefetchHot: Boolean = false,
) {
    val view = LocalView.current
    val copy = failoverGlassCopy(mode, hostHint, prefetchHot = prefetchHot)
    LaunchedEffect(visible, mode) {
        if (visible && hapticOnShow && mode == PlayerFailoverMode.ColdResolve) {
            KittyHaptics.perform(view, KittyHaptics.Kind.Error)
        }
    }
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = site.anikitty.app.ui.theme.KittyTransition.fadeInOnly(reduced),
        exit = site.anikitty.app.ui.theme.KittyTransition.fadeOutOnly(reduced),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 16.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                color = PlayerChrome.Paper,
                strokeWidth = 2.5.dp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Text(
                copy.title,
                color = PlayerChrome.Paper,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Text(
                copy.subtitle,
                color = PlayerChrome.Graphite,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}