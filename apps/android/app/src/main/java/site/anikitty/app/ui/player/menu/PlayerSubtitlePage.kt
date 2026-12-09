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
import androidx.compose.foundation.layout.defaultMinSize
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
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.tv.isTelevision

/**
 * Flagship AniFuse subtitle dock — Space floating chrome tray with Off · Auto ·
 * lang chips and compact age micro-chips (warm / live / cached / Nm ago).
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
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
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
    val paddingStartPx = with(density) { 8.dp.toPx() }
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
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 14.dp)
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .onSizeChanged { viewportPx = it.width.toFloat() }
            .horizontalScroll(scroll, enabled = !television),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
            .defaultMinSize(minHeight = 48.dp)
            // v3 chip: solid white when selected, otherwise a 2% white wash on a
            // 1dp #292929 edge.
            .clip(shape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.02f))
            .border(
                1.dp,
                if (selected) Color.White else site.anikitty.app.ui.theme.KittyMono.Line,
                shape,
            )
            .border(
                width = if (focused && !selected) 2.dp else 0.dp,
                color = if (focused && !selected) Color.White else Color.Transparent,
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
            color = if (selected) Color.Black else site.anikitty.app.ui.theme.KittyMono.Silver,
            fontSize = 11.sp,
            fontWeight = FontWeight(600),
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

/** Dense age pill nested inside a caption dock chip — Space glass, no clutter. */
@Composable
internal fun CaptionDockAgeMicro(
    label: String,
    live: Boolean,
    onSelectedChip: Boolean,
) {
    val shape = RoundedCornerShape(999.dp)
    val ink = when {
        onSelectedChip && live -> Color.White
        onSelectedChip -> Color.Black.copy(alpha = 0.72f)
        live -> Color.Black
        else -> Color.White.copy(alpha = 0.88f)
    }
    Text(
        label.uppercase(),
        color = ink,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.35.sp,
        maxLines = 1,
        modifier = Modifier
            .then(
                when {
                    onSelectedChip && live -> {
                        Modifier
                            .clip(shape)
                            .background(Color.Black)
                    }
                    onSelectedChip -> {
                        Modifier
                            .clip(shape)
                            .background(Color.Black.copy(alpha = 0.08f))
                            .border(0.5.dp, Color.Black.copy(alpha = 0.14f), shape)
                    }
                    live -> {
                        Modifier
                            .clip(shape)
                            .background(Color.White)
                            .border(0.5.dp, Color.White.copy(alpha = 0.55f), shape)
                    }
                    else -> Modifier.kittyGlassRail(shape = shape, elevation = 0.dp)
                },
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
