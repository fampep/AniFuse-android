// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.components.stageGlassPlate
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.PlayerChrome

/**
 * Flagship AniFuse subtitle surface — monochrome floating glass rows with
 * source + age chips. Selection maps onto the existing text-option / Cast paths.
 */
@Composable
internal fun PlayerSubtitlePage(
    entries: List<SubtitleCatalogEntry>,
    selectedId: String,
    subsEnabled: Boolean,
    loading: Boolean,
    onSelect: (enabled: Boolean, selectedTextId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlayerSubtitleControlRow(
            label = "Off",
            meta = "Captions hidden",
            ageLabel = null,
            sourceLabel = null,
            selected = !subsEnabled || selectedId == "off",
            onClick = { onSelect(false, "off") },
        )
        PlayerSubtitleControlRow(
            label = "Auto",
            meta = "Prefer English · Cast-aware",
            ageLabel = glassSubtitleAutoAgeLabel(loading, entries.map { it.ageLabel }),
            sourceLabel = null,
            selected = subsEnabled && (selectedId.isBlank() || selectedId == "auto"),
            onClick = { onSelect(true, "auto") },
        )
        if (loading && entries.isEmpty()) {
            Text(
                glassCaptionsLoadingLabel(),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        entries.forEach { entry ->
            val selected = subsEnabled && selectedId == entry.id
            PlayerSubtitleControlRow(
                label = entry.track.label.ifBlank { entry.language.uppercase() },
                meta = entry.sourceLabel,
                ageLabel = entry.ageLabel,
                sourceLabel = entry.sourceId.takeIf { it.isNotBlank() },
                selected = selected,
                onClick = { onSelect(true, entry.id) },
            )
        }
        if (!loading && entries.isEmpty()) {
            Text(
                "No sealed tracks yet",
                color = PlayerChrome.Faint,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun PlayerSubtitleControlRow(
    label: String,
    meta: String,
    ageLabel: String?,
    sourceLabel: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    val plate = when {
        selected -> Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(2.dp, if (focused) Color.White else Color.White.copy(alpha = 0.28f), shape)
        focused -> Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(2.dp, Color.White, shape)
        else -> Modifier
            .stageGlassPlate(shape = shape)
            .border(2.dp, Color.Transparent, shape)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .menuInitialFocus(enabled = selected)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .then(plate)
            .clickable(role = Role.Button) {
                KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                onClick()
            }
            .clearAndSetSemantics {
                contentDescription = buildString {
                    append(label)
                    if (meta.isNotBlank()) append(", ").append(meta)
                    if (!ageLabel.isNullOrBlank()) append(", ").append(ageLabel)
                    if (selected) append(", selected")
                }
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.ClosedCaption,
            contentDescription = null,
            tint = if (selected || focused) Color.White else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                color = PlayerChrome.Paper,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    meta,
                    color = PlayerChrome.Faint,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!sourceLabel.isNullOrBlank() &&
                !sourceLabel.equals(meta, ignoreCase = true) &&
                !sourceLabel.equals(label, ignoreCase = true)
            ) {
                SubtitleAgeChip(sourceLabel.take(14), live = false)
            }
            if (!ageLabel.isNullOrBlank()) {
                SubtitleAgeChip(ageLabel, live = subtitleAgeChipLive(ageLabel))
            }
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun SubtitleAgeChip(label: String, live: Boolean) {
    Text(
        label.uppercase(),
        color = if (live) Color.Black else Color.White.copy(alpha = 0.85f),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (live) Color.White else Color.White.copy(alpha = 0.1f))
            .border(
                0.5.dp,
                if (live) Color.Transparent else Color.White.copy(alpha = 0.18f),
                RoundedCornerShape(999.dp),
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
