// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail

/** Floating glass meta pills for detail chrome — monochrome SpaceChip rails. */
@Composable
fun KittyMetaChips(
    items: List<String>,
    modifier: Modifier = Modifier,
    accentFirst: Boolean = false,
    onItemClick: ((String) -> Unit)? = null,
) {
    if (items.isEmpty()) return
    Row(
        modifier = modifier
            .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 12.dp)
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, label ->
            KittyMetaChip(
                label = label,
                emphasized = accentFirst && index == 0,
                onClick = onItemClick?.let { click -> { click(label) } },
            )
        }
    }
}

@Composable
fun KittyMetaChip(
    label: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (emphasized) LocalKittyPalette.current.onAccent else LocalKittyPalette.current.text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        maxLines = 1,
        modifier = modifier
            .then(
                if (emphasized) {
                    Modifier
                        .clip(shape)
                        .background(LocalKittyPalette.current.accent)
                        .border(0.5.dp, LocalKittyPalette.current.accent.copy(alpha = 0.55f), shape)
                } else {
                    Modifier.kittyGlassRail(shape = shape, elevation = 0.dp)
                },
            )
            .then(if (onClick != null) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
