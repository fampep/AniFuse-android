// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.tv.isTelevision

/**
 * Flagship AniFuse subtitle dock — monochrome glass Off · Auto · lang chips
 * with compact age micro-chips (warm / live / cached / Nm ago).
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
    val warming = loading && entries.isEmpty()
    val options = remember(entries, warming) {
        if (warming) {
            glassCaptionsLoadingChipOptions()
        } else {
            glassCaptionChipOptions(
                entries.map { entry ->
                    entry.id to entry.track.label.ifBlank { entry.language.uppercase() }
                },
            )
        }
    }
    val ageById = remember(entries, loading) {
        glassCaptionChipAgeById(
            loading = loading,
            languageAges = entries.map { it.id to it.ageLabel },
        )
    }
    val chipSelectedId = if (warming) {
        "cc-warm"
    } else {
        glassSubsSelectedCaptionId(subsEnabled, selectedId)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        GlassCaptionChipRow(
            options = options,
            ageById = ageById,
            selectedId = chipSelectedId,
            onSelect = { id ->
                if (warming) return@GlassCaptionChipRow
                val (on, sel) = glassCaptionSelectionAfterTap(id)
                onSelect(on, sel)
            },
        )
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
internal fun GlassCaptionChipRow(
    options: List<Pair<String, String>>,
    ageById: Map<String, String>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val television = isTelevision()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val spacingPx = with(density) { 8.dp.toPx() }
    val paddingStartPx = with(density) { 12.dp.toPx() }
    var viewportPx by remember { mutableStateOf(0f) }
    var widthsTick by remember { mutableStateOf(0) }
    val optionIds = options.map { it.first }
    val chipWidths = remember(optionIds) { MutableList(optionIds.size) { 0f } }
    val selectedIndex = glassChipRowSelectedIndex(optionIds, selectedId)
    LaunchedEffect(selectedId, optionIds, viewportPx, widthsTick, television) {
        if (television || viewportPx <= 0f) return@LaunchedEffect
        if (chipWidths.any { it <= 0f }) return@LaunchedEffect
        val target = glassChipRowScrollOffsetPx(
            selectedIndex = selectedIndex,
            chipWidthsPx = chipWidths.toList(),
            spacingPx = spacingPx,
            viewportPx = viewportPx,
            paddingStartPx = paddingStartPx,
        )
        if (scroll.value != target) scroll.scrollTo(target)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportPx = it.width.toFloat() }
            .horizontalScroll(scroll, enabled = !television)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, (id, label) ->
            key(glassChipRowItemKey(id, index)) {
                val age = ageById[id]?.takeIf { it.isNotBlank() }
                GlassCaptionChip(
                    label = glassCaptionChipLabel(label),
                    ageLabel = age,
                    selected = id.equals(selectedId, ignoreCase = true),
                    claimInitialFocus = glassChipRowClaimsInitialFocusAt(index, selectedIndex),
                    onClick = { onSelect(id) },
                    onWidthPx = { w ->
                        if (index in chipWidths.indices && chipWidths[index] != w) {
                            chipWidths[index] = w
                            widthsTick++
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun GlassCaptionChip(
    label: String,
    ageLabel: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onWidthPx: ((Float) -> Unit)? = null,
    claimInitialFocus: Boolean = glassChipRowClaimsInitialFocus(selected),
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(999.dp)
    var focused by remember { mutableStateOf(false) }
    val talkback = buildString {
        append(label)
        if (!ageLabel.isNullOrBlank()) append(", ").append(ageLabel)
        if (selected) append(", selected")
    }
    Row(
        modifier = Modifier
            .onSizeChanged { onWidthPx?.invoke(it.width.toFloat()) }
            .menuInitialFocus(enabled = claimInitialFocus)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(shape)
            .background(
                when {
                    selected -> Color.White
                    focused -> Color.White.copy(alpha = 0.18f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
            )
            .border(
                width = 2.dp,
                color = when {
                    focused -> Color.White
                    selected -> Color.White.copy(alpha = 0.0f)
                    else -> Color.White.copy(alpha = 0.16f)
                },
                shape = shape,
            )
            .clickable(role = Role.Button) {
                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                onClick()
            }
            .clearAndSetSemantics {
                contentDescription = talkback
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
        )
        if (!ageLabel.isNullOrBlank()) {
            CaptionDockAgeMicro(
                label = ageLabel,
                live = subtitleAgeChipLive(ageLabel),
                onSelectedChip = selected,
            )
        }
    }
}

/** Dense age pill nested inside a caption dock chip — flagship, no clutter. */
@Composable
internal fun CaptionDockAgeMicro(
    label: String,
    live: Boolean,
    onSelectedChip: Boolean,
) {
    val fill = when {
        onSelectedChip && live -> Color.Black
        onSelectedChip -> Color.Black.copy(alpha = 0.08f)
        live -> Color.White
        else -> Color.White.copy(alpha = 0.12f)
    }
    val ink = when {
        onSelectedChip && live -> Color.White
        onSelectedChip -> Color.Black.copy(alpha = 0.72f)
        live -> Color.Black
        else -> Color.White.copy(alpha = 0.88f)
    }
    val stroke = when {
        onSelectedChip && live -> Color.Transparent
        onSelectedChip -> Color.Black.copy(alpha = 0.14f)
        live -> Color.Transparent
        else -> Color.White.copy(alpha = 0.18f)
    }
    Text(
        label.uppercase(),
        color = ink,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.35.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(fill)
            .border(0.5.dp, stroke, RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
