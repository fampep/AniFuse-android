// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One look for the audio track everywhere in the app: CC for subbed, a mic for dubbed.
 * Pass the track key ("sub" / "dub", any case) or a label such as "Dub" or "SUB 12".
 */
fun audioTrackIcon(track: String?): ImageVector? {
    val key = track?.trim()?.lowercase().orEmpty()
    return when {
        key == "dub" || key == "dubbed" || key.startsWith("dub ") -> Icons.Outlined.Mic
        key == "sub" || key == "subbed" || key == "subtitled" || key.startsWith("sub ") -> Icons.Outlined.ClosedCaption
        else -> null
    }
}

/**
 * Icon plus label for a sub or dub chip, pill or segment. Labels that are not a
 * track (Grid, Auto, a track name) render as plain text, so callers can pass any option.
 */
@Composable
fun AudioTrackLabel(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    track: String? = label,
    fontSize: TextUnit = 12.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    iconSize: Dp = 14.dp,
    style: TextStyle? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) {
    val icon = audioTrackIcon(track)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(iconSize))
        }
        if (style != null) {
            Text(label, color = color, style = style, maxLines = 1)
        } else {
            Text(
                label,
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                letterSpacing = letterSpacing,
                maxLines = 1,
            )
        }
    }
}
