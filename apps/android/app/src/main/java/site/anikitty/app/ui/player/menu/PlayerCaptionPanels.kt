// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import site.anikitty.app.ui.components.IconTextAction
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat

/**
 * Caption style menu panels extracted from [PlayerScreen] so the player
 * monolith stays focused on session / Media3 wiring while the Subtitle /
 * Style glass keeps a flagship monochrome control surface.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun CaptionPreview(style: SubStyle) {
    val previewColor = Color(style.color)
    val previewBg = when (style.bgMode) {
        SubBgMode.None -> Color.Transparent
        SubBgMode.Soft -> Color.Black.copy(alpha = style.bgAlpha * 0.55f)
        SubBgMode.Blur -> Color.Black.copy(alpha = style.bgAlpha * 0.78f)
        SubBgMode.Solid -> Color.Black.copy(alpha = style.bgAlpha.coerceAtLeast(0.75f))
    }
    val family = when (style.typeface) {
        SubTypeface.Sans -> FontFamily.SansSerif
        SubTypeface.Serif -> FontFamily.Serif
        SubTypeface.Mono -> FontFamily.Monospace
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Sample subtitle · 字幕サンプル",
            color = previewColor,
            fontSize = style.sizeSp.coerceIn(12f, 40f).sp,
            fontFamily = family,
            fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Medium,
            fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
            maxLines = 2,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(previewBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun CaptionColorSwatches(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            "COLOR",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            captionColors().forEach { (color, label) ->
                val selected = style.color == color
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .playerFocusCue(CircleShape)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                            shape = CircleShape,
                        )
                        .clickable(
                            onClickLabel = label,
                        ) { onChange(style.copy(color = color)) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Text("✓", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun CaptionEdgeChips(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            "EDGE",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(
                CaptionStyleCompat.EDGE_TYPE_OUTLINE to "Outline",
                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW to "Shadow",
                CaptionStyleCompat.EDGE_TYPE_RAISED to "Raised",
                CaptionStyleCompat.EDGE_TYPE_DEPRESSED to "Depressed",
                CaptionStyleCompat.EDGE_TYPE_NONE to "None",
            ).forEach { (edge, label) ->
                captionToggleChip(label, style.edgeType == edge) {
                    onChange(style.copy(edgeType = edge))
                }
            }
        }
    }
}

@Composable
internal fun SubtitleSizePanel(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
    compact: Boolean = false,
) {
    val sizeSp = style.sizeSp
    val percent = subtitlePercent(sizeSp)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!compact) {
            CaptionPreview(style)
            Spacer(Modifier.height(16.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "A",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier
                    .playerFocusCue(RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onChange(style.copy(sizeSp = (sizeSp - 2f).coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)))
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
            Slider(
                value = sizeSp,
                onValueChange = { onChange(style.copy(sizeSp = it.coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX))) },
                valueRange = SUB_SIZE_SP_MIN..SUB_SIZE_SP_MAX,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
            Text(
                "A",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .playerFocusCue(RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onChange(style.copy(sizeSp = (sizeSp + 2f).coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)))
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Text(
            "$percent% · ${sizeSp.toInt()} sp",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(50, 75, 100, 150, 200, 300).forEach { preset ->
                val sp = (DEFAULT_SUB_SIZE_SP * preset / 100f)
                    .coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)
                val selected = kotlin.math.abs(sizeSp - sp) < 0.8f
                Text(
                    "$preset%",
                    color = if (selected) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .playerFocusCue(RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
                        .clickable { onChange(style.copy(sizeSp = sp)) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            captionToggleChip("Bold", style.bold) { onChange(style.copy(bold = !style.bold)) }
            captionToggleChip("Italic", style.italic) { onChange(style.copy(italic = !style.italic)) }
            captionToggleChip("Sans", style.typeface == SubTypeface.Sans) {
                onChange(style.copy(typeface = SubTypeface.Sans))
            }
            captionToggleChip("Serif", style.typeface == SubTypeface.Serif) {
                onChange(style.copy(typeface = SubTypeface.Serif))
            }
            captionToggleChip("Mono", style.typeface == SubTypeface.Mono) {
                onChange(style.copy(typeface = SubTypeface.Mono))
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        IconTextAction(
            Icons.Outlined.RestartAlt,
            modifier = Modifier
                .playerFocusCue(RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .clickable { onChange(SubStyle()) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            tint = Color.White.copy(alpha = 0.75f),
        ) {
            Text(
                "Reset to default",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun captionToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .playerFocusCue(RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
internal fun SubtitleTimingPanel(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
    compact: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!compact) {
            CaptionPreview(style)
            Spacer(Modifier.height(16.dp))
        }
        Text(
            "POSITION",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Low",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(end = 12.dp),
            )
            Slider(
                value = style.bottomPad,
                onValueChange = { onChange(style.copy(bottomPad = it.coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX))) },
                valueRange = SUB_BOTTOM_MIN..SUB_BOTTOM_MAX,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
            Text(
                "High",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Text(
            timingLabel(style.bottomPad),
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf("Low" to 0.06f, "Mid" to 0.12f, "High" to 0.18f, "Top" to 0.24f).forEach { (label, pad) ->
                captionToggleChip(label, kotlin.math.abs(style.bottomPad - pad) < 0.01f) {
                    onChange(style.copy(bottomPad = pad))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun SubtitleBackgroundPanel(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
    compact: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!compact) {
            CaptionPreview(style)
            Spacer(Modifier.height(16.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(
                SubBgMode.None to "None",
                SubBgMode.Soft to "Soft",
                SubBgMode.Blur to "Plate",
                SubBgMode.Solid to "Solid",
            ).forEach { (mode, label) ->
                captionToggleChip(label, style.bgMode == mode) {
                    onChange(style.copy(bgMode = mode))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Opacity",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(end = 12.dp),
            )
            Slider(
                value = style.bgAlpha,
                onValueChange = { onChange(style.copy(bgAlpha = it.coerceIn(0.15f, 1f))) },
                valueRange = 0.15f..1f,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
        }
        Text(
            "${(style.bgAlpha * 100).toInt()}%",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Subtitle timing — moves every caption line earlier or later by a fraction of
 * a second. Media3 cannot offset cues, so the sidecar is re-timed at load
 * (see [SubtitleShiftDataSource]); this panel only owns the number.
 */
@Composable
internal fun SubtitleDelayPanel(
    shiftMs: Int,
    onChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            "TIMING",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            SubtitleDelayStepButton(
                icon = Icons.Outlined.Remove,
                description = "Subtitles earlier",
                enabled = shiftMs > -SUB_SHIFT_LIMIT_MS,
                onClick = {
                    onChange((shiftMs - SUB_SHIFT_STEP_MS).coerceIn(-SUB_SHIFT_LIMIT_MS, SUB_SHIFT_LIMIT_MS))
                },
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    subtitleShiftLabel(shiftMs),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Text(
                    if (shiftMs == 0) "ON TIME" else if (shiftMs > 0) "LATER" else "EARLIER",
                    color = Color.White.copy(alpha = 0.56f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                )
            }
            SubtitleDelayStepButton(
                icon = Icons.Outlined.Add,
                description = "Subtitles later",
                enabled = shiftMs < SUB_SHIFT_LIMIT_MS,
                onClick = {
                    onChange((shiftMs + SUB_SHIFT_STEP_MS).coerceIn(-SUB_SHIFT_LIMIT_MS, SUB_SHIFT_LIMIT_MS))
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Shifts every line of this show. Saved for the next episode.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        if (shiftMs != 0) {
            captionToggleChip("On time", false) { onChange(0) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SubtitleDelayStepButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(
                1.dp,
                if (enabled) site.anikitty.app.ui.theme.KittyMono.Line else Color.White.copy(alpha = 0.12f),
                CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color(0xFFE8E8E8).copy(alpha = if (enabled) 1f else 0.32f),
            modifier = Modifier.size(19.dp),
        )
    }
}

/** "+0.3s" / "−0.2s" / "0.0s" — one decimal, always signed so the direction is obvious. */
internal fun subtitleShiftLabel(shiftMs: Int): String {
    val seconds = kotlin.math.abs(shiftMs) / 1000f
    val text = String.format(java.util.Locale.US, "%.1fs", seconds)
    return when {
        shiftMs > 0 -> "+$text"
        shiftMs < 0 -> "−$text"
        else -> text
    }
}
