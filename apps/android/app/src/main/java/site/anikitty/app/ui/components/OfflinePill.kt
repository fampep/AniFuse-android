// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.net.ConnectivityMonitor
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyGlassRail

/**
 * A small floating note above the dock when the phone has no internet, so an
 * empty shelf reads as "saved data" instead of a broken app.
 */
@Composable
fun OfflinePill(modifier: Modifier = Modifier) {
    val online by ConnectivityMonitor.online.collectAsStateWithLifecycle()
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = !online,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reduced) { it / 2 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reduced) { it / 2 },
        modifier = modifier,
    ) {
        val palette = LocalKittyPalette.current
        Row(
            modifier = Modifier
                .padding(bottom = 8.dp)
                .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 10.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFA1A1A1)),
            )
            Text(
                "No connection — showing saved data",
                color = palette.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
