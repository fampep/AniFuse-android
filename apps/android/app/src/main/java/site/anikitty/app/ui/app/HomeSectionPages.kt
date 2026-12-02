// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyPageBrush

/** One home shelf with everything its own page needs. */
internal data class HomeShelfPageData(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<AnimeSummary> = emptyList(),
    val genres: List<String> = emptyList(),
)

/**
 * Compact doorway grid that replaces the long stack of home rows. Each tile
 * opens a [HomeShelfPage] so no single screen has to carry every shelf.
 */
@Composable
internal fun HomeSectionDirectory(
    sections: List<HomeShelfPageData>,
    onOpen: (String) -> Unit,
) {
    if (sections.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = KittySpace.lg)) {
        FlameHeading(
            title = "Browse the shelves",
            subtitle = "Every shelf has its own page.",
            eyebrow = "EMBER PICKS",
        )
        Spacer(modifier = Modifier.height(10.dp))
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            val columns = when {
                maxWidth >= 960.dp -> 4
                maxWidth >= 620.dp -> 3
                else -> 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sections.chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { section ->
                            HomeShelfTile(
                                section = section,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpen(section.id) },
                            )
                        }
                        repeat(columns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(KittySpace.lg))
    }
}

@Composable
private fun HomeShelfTile(
    section: HomeShelfPageData,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 88.dp)
            .kittyFloatingChrome(shape = shape, elevation = 6.dp)
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.accent.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                ),
            )
            .border(0.8.dp, palette.accent.copy(alpha = 0.18f), shape)
            .spacePress(onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlameGlyph(modifier = Modifier.width(11.dp).height(11.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                section.title,
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.width(16.dp).height(16.dp),
            )
        }
        Text(
            section.subtitle,
            color = palette.accent.copy(alpha = 0.72f),
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (section.items.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                section.items.take(3).forEach { anime ->
                    KittyImage(
                        url = anime.coverImageUrl,
                        contentDescription = null,
                        widthPx = 72,
                        heightPx = 108,
                        modifier = Modifier
                            .width(24.dp)
                            .height(36.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    )
                }
            }
        }
    }
}

/** Full page for a single home shelf: one header, one grid, nothing else. */
@Composable
internal fun HomeSectionPage(
    section: HomeShelfPageData,
    onBack: () -> Unit,
    onOpen: (AnimeSummary) -> Unit,
    onGenre: (String) -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(kittyPageBrush(LookState.look != "amoled")),
    ) {
        FlameHomeBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1200.dp)
                .align(Alignment.TopCenter),
        ) {
            SpacePageHeader(
                title = section.title,
                subtitle = section.subtitle,
                onBack = onBack,
                eyebrow = "FLAME SHELF",
                trailing = {
                    if (section.items.isNotEmpty()) {
                        SpaceHeaderChrome {
                            SpaceChromeAction("${section.items.size}")
                        }
                    }
                },
            )
            when {
                section.genres.isNotEmpty() -> GenreShelfGrid(
                    names = section.genres,
                    onOpen = onGenre,
                    modifier = Modifier.weight(1f),
                )
                section.items.isEmpty() -> KittyEmptyState(
                    title = "Nothing here yet",
                    body = "This shelf is empty. Pull to refresh Home or pick another shelf.",
                    modifier = Modifier.padding(20.dp),
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 128.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 120.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(section.items, key = { it.id }) { anime ->
                        HomeShelfPoster(anime = anime, onOpen = onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeShelfPoster(
    anime: AnimeSummary,
    onOpen: (AnimeSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(modifier = Modifier.spacePress { onOpen(anime) }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            anime.title,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val meta = listOfNotNull(
            anime.averageScore?.takeIf { it > 0 }?.let { "$it%" },
            mediaFormatLabel(anime.format),
            anime.episodes?.takeIf { it > 0 }?.let { "$it ep" },
        ).joinToString("  ·  ")
        if (meta.isNotBlank()) {
            Text(
                meta,
                color = palette.muted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

@Composable
private fun GenreShelfGrid(
    names: List<String>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 132.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(names) { name ->
            Box(modifier = Modifier.fillMaxWidth()) {
                SpaceChip(
                    label = name,
                    selected = false,
                    onClick = { onOpen(name) },
                )
            }
        }
    }
}
