// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

// Shared pieces for the strict black/white screens (Account & data, watch
// party, Security): #080808 page, #101010 cards with #292929 6dp hairlines,
// white pills. Anime art is the only colour.

internal val MonoCardShape = RoundedCornerShape(6.dp)
internal val MonoPillShape = RoundedCornerShape(999.dp)

@Composable
internal fun MonoCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MonoCardShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, MonoCardShape),
        content = content,
    )
}

@Composable
internal fun MonoHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
}

@Composable
internal fun MonoWhitePill(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(MonoPillShape)
            .background(if (enabled) KittyMono.White else KittyMono.Graphite)
            .spacePress { if (enabled) onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (enabled) KittyMono.Black else KittyMono.Ash, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                label,
                style = KittyType.body,
                color = if (enabled) KittyMono.Black else KittyMono.Ash,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun MonoOutlinePill(label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(MonoPillShape)
            .border(1.dp, KittyMono.Ash, MonoPillShape)
            .spacePress(onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = KittyType.chip, color = KittyMono.White)
        }
    }
}

@Composable
internal fun MonoSubHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier.size(48.dp).clip(MonoPillShape).spacePress(onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = KittyMono.White)
        }
        Text(title, style = KittyType.heading, color = KittyMono.White, modifier = Modifier.sectionHeading())
    }
}

/** Label left, value right, one line each. */
@Composable
internal fun MonoValueRow(label: String, value: String, valueColor: Color = KittyMono.White) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(label, style = KittyType.body, color = KittyMono.White, modifier = Modifier.weight(1f))
        Text(
            value,
            style = KittyType.body,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
        )
    }
}
