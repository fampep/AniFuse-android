// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.KittyElevation
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail

/** Flat page plate. Use [KittyCard] when the block should read as a raised group. */
@Composable
fun KittySurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier.background(palette.page),
        content = { content() },
    )
}

@Composable
fun KittyCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(KittyRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.spacePress(onClick) else Modifier)
            .kittyFloatingChrome(shape = shape, elevation = 10.dp)
            .padding(KittySpace.md),
        content = content,
    )
}

/**
 * Short label on flagship floating glass — quality, audio, and demo marks.
 * Dark: [kittyGlassRail] pill. Light: solid white twin of SpaceChip selected.
 */
@Composable
fun KittyBadge(
    label: String,
    modifier: Modifier = Modifier,
    onDark: Boolean = true,
) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (onDark) Color.White else Color.Black,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        maxLines = 1,
        modifier = modifier
            .then(
                if (onDark) {
                    Modifier.kittyGlassRail(shape = shape, elevation = 0.dp)
                } else {
                    Modifier
                        .clip(shape)
                        .background(LocalKittyPalette.current.accent)
                        .border(0.5.dp, LocalKittyPalette.current.accent.copy(alpha = 0.55f), shape)
                },
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/**
 * AniList-style score: "82%" on a solid black chip over the poster. Scores of
 * 75% and up get the green dot; the rest a grey one. Pass AniList's 0–100 score.
 */
@Composable
fun KittyScoreBadge(
    score: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KittyRadius.xs)
    val high = score >= 75
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(0xE6080808))
            .border(0.5.dp, if (high) KittyGreen.copy(alpha = 0.55f) else Color(0xFF292929), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(5.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (high) KittyGreen else Color(0xFF707070)),
        )
        Text(
            "$score%",
            color = if (high) KittyGreen else Color.White,
            style = KittyType.chip.copy(fontSize = 10.sp, lineHeight = 13.sp),
            maxLines = 1,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
fun KittyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier
            .size(size)
            .spacePress(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = palette.text, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun KittyListRow(
    title: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .spacePress(onClick)
            .padding(KittySpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            androidx.compose.foundation.layout.Spacer(Modifier.size(KittySpace.md))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(detail, color = palette.muted, fontSize = 12.sp, maxLines = 1)
        }
        trailing?.invoke(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KittyBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalKittyPalette.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = palette.page,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        contentColor = palette.text,
        tonalElevation = KittyElevation.sheet,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = KittySpace.sm)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .background(Color.White.copy(alpha = 0.28f)),
            )
        },
    ) {
        Column(modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.sm)) {
            Text(
                "PANEL",
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
            )
            Text(title, color = palette.text, fontWeight = FontWeight.Black, fontSize = 22.sp, letterSpacing = (-0.4).sp)
            androidx.compose.foundation.layout.Spacer(Modifier.size(KittySpace.sm))
            content()
            androidx.compose.foundation.layout.Spacer(Modifier.size(KittySpace.lg))
        }
    }
}
