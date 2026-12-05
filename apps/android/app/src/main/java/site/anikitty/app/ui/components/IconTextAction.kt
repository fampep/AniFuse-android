// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A text action with its icon: the modifier (click, padding, shape) moves
 * from the label to this row, so the tap target stays the same size.
 * Icons are 16dp, tinted like the label, with a 6dp gap.
 */
@Composable
fun IconTextAction(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 16.dp,
    trailing: Boolean = false,
    /** Centre icon + label when the label used to be centred in a wide slot. */
    center: Boolean = false,
    label: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (center) Arrangement.Center else Arrangement.Start,
    ) {
        if (!trailing) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            Spacer(Modifier.width(6.dp))
        }
        label()
        if (trailing) {
            Spacer(Modifier.width(2.dp))
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
        }
    }
}
