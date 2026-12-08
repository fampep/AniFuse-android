// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyType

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

/**
 * Episode count badge for one track. Sub is the solid white pill, dub the black pill with a
 * white hairline, so the two read apart at a glance without any colour. A missing count
 * shows a dimmed dash instead of vanishing, so cards in a row keep the same layout.
 */
@Composable
fun AudioCountPill(
    dub: Boolean,
    count: Int?,
    modifier: Modifier = Modifier,
) {
    val known = count != null && count > 0
    val shape = RoundedCornerShape(999.dp)
    val track = if (dub) "Dub" else "Sub"
    val ink = when {
        !known -> Color.White.copy(alpha = 0.45f)
        dub -> Color.White
        else -> Color.Black
    }
    val fill = if (!dub && known) Color.White else Color.Black.copy(alpha = 0.55f)
    val edge = when {
        !dub && known -> Color.Transparent
        known -> Color.White.copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.2f)
    }
    AudioTrackLabel(
        label = if (known) "$count" else "–",
        track = track,
        color = ink,
        style = KittyType.label.copy(fontWeight = FontWeight.Bold),
        iconSize = 11.dp,
        modifier = modifier
            .clip(shape)
            .background(fill, shape)
            .border(0.5.dp, edge, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (known) "$track episode $count" else "$track not out yet"
            },
    )
}
