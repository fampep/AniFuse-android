// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaProgress
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.manga.mangaProgressLabel
import site.anikitty.app.ui.app.LibraryKindManga
import site.anikitty.app.ui.app.LibraryToolButton
import site.anikitty.app.ui.app.LibraryViewRows
import site.anikitty.app.ui.app.SpacePageHeader
import site.anikitty.app.ui.app.UnifiedLibrarySection
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * The manga half of the one library.
 *
 * This is the same unified screen the Library tab shows, opened on Manga: the
 * merged list, the Continue shelf, the title field, the sorts and the log, all
 * reading the same rows. Anime rows only exist here when the caller passes
 * them, so the All / Anime pills stay honest about an empty half.
 */
@Composable
fun MangaLibraryPage(
    catalog: MangaCatalog,
    onBack: () -> Unit,
    onOpen: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
    /** Anime rows, when the caller has them; empty keeps this page manga-only. */
    history: List<WatchHistoryEntity> = emptyList(),
    onOpenAnime: (AnimeSummary) -> Unit = {},
) {
    // 18+ rows stay hidden while the adult switch is off.
    val rows by catalog.visibleProgress.collectAsStateWithLifecycle()
    var kind by remember { mutableStateOf(LibraryKindManga) }
    var view by remember { mutableStateOf(LibraryViewRows) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("newest") }
    var grid by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxSize()) {
        SpacePageHeader(
            title = "Manga library",
            subtitle = when {
                rows.isEmpty() && history.isEmpty() -> "Nothing in progress yet"
                rows.isEmpty() -> "No manga in progress"
                else -> "${rows.size} in progress"
            },
            onBack = onBack,
            eyebrow = "MANGA",
            trailing = {
                LibraryToolButton(
                    contentDescription = if (grid) "Show as list" else "Show as grid",
                    onClick = { grid = !grid },
                ) {
                    Icon(
                        if (grid) Icons.AutoMirrored.Rounded.List else V3Icons.Grid,
                        contentDescription = null,
                        tint = KittyMono.Silver,
                        modifier = Modifier.size(19.dp),
                    )
                }
            },
        )
        UnifiedLibrarySection(
            history = history,
            manga = rows,
            kind = kind,
            onKind = { kind = it },
            query = query,
            onQuery = { query = it },
            sort = sort,
            onSort = { sort = it },
            onOpenAnime = onOpenAnime,
            onOpenManga = onOpen,
            view = view,
            onView = { view = it },
            grid = grid,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                // The dock floats over a tab, so the last row needs its own air.
                .padding(bottom = 120.dp),
        )
    }
}

/** One in-progress series: cover, title and where the reader stopped. */
@Composable
internal fun MangaProgressCell(
    progress: MangaProgress,
    onOpen: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .spacePress { onOpen(progress.toSummary()) },
    ) {
        Box {
            KittyImage(
                url = progress.coverUrl,
                contentDescription = progress.title,
                widthPx = 320,
                heightPx = 480,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(KittyRadius.xs))
                    .background(KittyMono.Graphite)
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
            )
            Text(
                text = progressLabel(progress),
                color = KittyMono.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                modifier = Modifier
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(KittyMono.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
            // The source has published chapters the reader has not seen yet.
            if (progress.newChapters > 0) {
                Text(
                    text = if (progress.newChapters == 1) "1 new" else "${progress.newChapters} new",
                    color = KittyMono.Black,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(KittyGreen)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = progress.title,
            style = KittyType.caption,
            color = palette.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** "Ch.12 · 5/30" — chapter and the page it stopped on. */
internal fun progressLabel(progress: MangaProgress): String = mangaProgressLabel(progress)
