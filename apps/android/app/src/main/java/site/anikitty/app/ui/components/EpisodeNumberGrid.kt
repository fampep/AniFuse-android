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
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyGreen
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.data.account.EpisodeRatingSummary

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
    /** Community rating per episode, so the grid matches the list/rows views. */
    communityRatings: Map<Int, EpisodeRatingSummary> = emptyMap(),
) {
    val palette = LocalKittyPalette.current
    val pill = RoundedCornerShape(999.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        // Spec: four "EP n" pills per row. The playing one is the solid white
        // pill; the green dot marks watched episodes only.
        slides.chunked(EpisodeGridColumns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { slide ->
                    val selected = slide.number == current
                    val watched = watchedThrough > 0 &&
                        slide.number <= watchedThrough &&
                        slide.number != current
                    val filler = slide.marker == "FILLER"
                    val dub = slide.number in dubEpisodes
                    val rating = communityRatings[slide.number]?.takeIf { it.count > 0 }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .spacePress { onPick(slide.number) }
                            .clip(pill)
                            .background(if (selected) KittyMono.White else KittySurfaces.page)
                            .border(
                                width = 1.dp,
                                color = if (selected) KittyMono.White else KittySurfaces.hairline,
                                shape = pill,
                            )
                            .semantics(mergeDescendants = true) {
                                contentDescription = buildString {
                                    append("Episode ${slide.number}")
                                    if (selected) append(", playing")
                                    if (watched) append(", watched")
                                    if (filler) append(", filler")
                                    if (dub) append(", dub")
                                    rating?.let { append(", rated ${it.average} out of 5 by ${it.count}") }
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (watched) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(KittyGreen),
                            )
                        }
                        Text(
                            "EP ${slide.number}",
                            color = when {
                                selected -> KittyMono.Black
                                filler -> palette.faint
                                else -> palette.text
                            },
                            style = KittyType.chip.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (dub) {
                            Text(
                                "D",
                                color = if (selected) KittyMono.Ash else palette.faint,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                        if (rating != null) {
                            Text(
                                "★",
                                color = if (selected) KittyMono.Black else KittyGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                }
                repeat(EpisodeGridColumns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private const val EpisodeGridColumns = 4
