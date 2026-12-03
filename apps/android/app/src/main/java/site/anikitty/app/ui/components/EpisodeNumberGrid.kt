// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * Compact number grid for long shows (the ani.pm grid view). The title page
 * already limits slides to the selected range, so a plain chunked grid is
 * cheaper than nesting another lazy list inside the page.
 */
@Composable
fun EpisodeNumberGrid(
    slides: List<EpisodeSlide>,
    current: Int,
    watchedThrough: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    subEpisodes: Set<Int> = emptySet(),
    dubEpisodes: Set<Int> = emptySet(),
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        slides.chunked(6).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { slide ->
                    val selected = slide.number == current
                    val watched = watchedThrough > 0 &&
                        slide.number <= watchedThrough &&
                        slide.number != current
                    val filler = slide.marker == "FILLER"
                    val cellShape = if (selected) RoundedCornerShape(999.dp) else shape
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.4f)
                            .padding(horizontal = if (selected) 1.dp else 0.dp)
                            .clip(cellShape)
                            .background(
                                when {
                                    selected -> Color.White
                                    watched -> Color.White.copy(alpha = 0.04f)
                                    else -> Color.White.copy(alpha = 0.08f)
                                },
                            )
                            .border(
                                width = 0.5.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
                                shape = cellShape,
                            )
                            .spacePress { onPick(slide.number) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            slide.number.toString(),
                            color = when {
                                selected -> Color.Black
                                watched -> palette.muted
                                else -> palette.text
                            },
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (watched) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = 0.55f)),
                            )
                        }
                        if (slide.number in subEpisodes || slide.number in dubEpisodes) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 3.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                if (slide.number in subEpisodes) {
                                    Text(
                                        "S",
                                        color = if (selected) palette.onAccent.copy(alpha = 0.75f) else palette.muted,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (slide.number in dubEpisodes) {
                                    Text(
                                        "D",
                                        color = if (selected) palette.onAccent.copy(alpha = 0.55f) else palette.faint,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        if (filler) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 4.dp)
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) palette.onAccent else palette.accent,
                                    ),
                            )
                        }
                    }
                }
                repeat(6 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
