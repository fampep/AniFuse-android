// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Phone scrubbers get a readable glass still; tablets get a wider card.
 * Sized so the frame is obvious while dragging the Video.js pill bar.
 */
internal fun seekPreviewCardWidthDp(maxWidthDp: Float): Float =
    if (maxWidthDp < 480f) 168f else 200f

/** 16:9 media plane height for the glass card — never collapse to footer-only. */
internal fun seekPreviewMediaHeightDp(cardWidthDp: Float): Float =
    (cardWidthDp * 9f / 16f).coerceAtLeast(1f)

/**
 * Cold scrub still needs the media plane so the card does not jump from a
 * footer stub to a full still when the first VTT crop lands.
 */
internal fun seekPreviewShowsMediaPlane(scrubbing: Boolean): Boolean = scrubbing

/** Footer under the still — `CHAPTER · mm:ss` or just the clock. */
internal fun seekPreviewFooter(timeLabel: String, chapterLabel: String?): String {
    val chapter = chapterLabel?.takeIf { it.isNotBlank() } ?: return timeLabel
    return "$chapter · $timeLabel"
}

/** TalkBack string for the floating scrub card. */
internal fun seekPreviewDescription(timeLabel: String, chapterLabel: String?): String {
    val chapter = chapterLabel?.takeIf { it.isNotBlank() }
    return if (chapter != null) {
        "Seek preview, $chapter, $timeLabel"
    } else {
        "Seek preview, $timeLabel"
    }
}

/**
 * Thumbnail above the scrubber with a glass footer + stem.
 *
 * Uses a [Popup] with clipping disabled so the card escapes the Video.js
 * frosted pill's `clip()` — the old in-layout draw was cropped to the bar
 * and looked like scrubbing did nothing.
 */
@Composable
internal fun SeekPreview(
    fraction: Float,
    timeLabel: String,
    frame: Bitmap?,
    modifier: Modifier = Modifier,
    chapterLabel: String? = null,
    chapterKind: String? = null,
    frameKey: Long = 0L,
) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            // Anchor only — real chrome lives in the Popup above the rail.
            .height(0.dp),
    ) {
        val density = LocalDensity.current
        val cardWidthDp = seekPreviewCardWidthDp(maxWidth.value)
        val cardWidth = cardWidthDp.dp
        val cardHeight = seekPreviewMediaHeightDp(cardWidthDp).dp
        val stemHeight = 14.dp
        val gapAboveRail = 6.dp
        val clamped = fraction.coerceIn(0f, 1f)
        val x = (maxWidth * clamped - cardWidth / 2)
            .coerceIn(0.dp, (maxWidth - cardWidth).coerceAtLeast(0.dp))
        val popupOffset = with(density) {
            IntOffset(
                x = x.roundToPx(),
                // Popup origin is the top-left of this 0-height anchor (scrub rail top).
                y = -(cardHeight + stemHeight + gapAboveRail).roundToPx(),
            )
        }
        val cardShape = RoundedCornerShape(20.dp)
        val fadeMs = scrubPreviewCrossfadeMs(prefersReducedMotion())
        val footer = seekPreviewFooter(timeLabel, chapterLabel)
        val a11y = seekPreviewDescription(timeLabel, chapterLabel)

        Popup(
            offset = popupOffset,
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                clippingEnabled = false,
            ),
        ) {
            Column(
                modifier = Modifier
                    .width(cardWidth)
                    .clearAndSetSemantics { contentDescription = a11y },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .kittyFloatingChrome(shape = cardShape, elevation = 22.dp)
                        .border(
                            width = 0.5.dp,
                            color = seekChapterGlassBorder(chapterKind),
                            shape = cardShape,
                        ),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(cardHeight)
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                .background(Color(0xCC101012)),
                        ) {
                            Crossfade(
                                targetState = if (frame != null) frameKey else Long.MIN_VALUE,
                                animationSpec = tween(fadeMs),
                                label = "seekPreviewFrame",
                            ) { key ->
                                val bmp = frame
                                if (key != Long.MIN_VALUE && bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(cardHeight),
                                    )
                                } else {
                                    // Cold glass + live clock so drag always shows "where".
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(cardHeight)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.05f),
                                                        Color.White.copy(alpha = 0.12f),
                                                        Color.White.copy(alpha = 0.05f),
                                                    ),
                                                ),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            timeLabel,
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 18.sp,
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(cardHeight)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = seekChapterGlassSheen(chapterKind)),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.28f),
                                            ),
                                        ),
                                    ),
                            )
                        }
                        Text(
                            footer,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(top = gapAboveRail)
                        .width(3.dp)
                        .height(stemHeight)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                            ),
                        ),
                )
            }
        }
    }
}
