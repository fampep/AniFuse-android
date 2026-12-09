// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaProgress
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.ui.app.SpacePageHeader
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * Every series with reading progress, newest first.
 *
 * This is the manga half of the library: the anime library is watch history,
 * this one is chapter progress, and both read from the same kind of local
 * store so a title never has to be fetched again just to draw a row.
 */
@Composable
fun MangaLibraryPage(
    catalog: MangaCatalog,
    onBack: () -> Unit,
    onOpen: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows by catalog.visibleProgress.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        SpacePageHeader(
            title = "Manga library",
            subtitle = if (rows.isEmpty()) "Nothing in progress yet" else "${rows.size} in progress",
            onBack = onBack,
            eyebrow = "MANGA",
        )
        if (rows.isEmpty()) {
            MangaEmpty(
                text = "Open a chapter and it shows up here, right where you stopped.",
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items = rows, key = { "${it.sourceId}:${it.mangaId}" }) { row ->
                MangaProgressCell(progress = row, onOpen = onOpen)
            }
        }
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
internal fun progressLabel(progress: MangaProgress): String {
    val number = progress.chapterNumber
    val chapter = when {
        number <= 0.0 -> "Ch."
        number % 1.0 == 0.0 -> "Ch.${number.toInt()}"
        else -> "Ch.$number"
    }
    return if (progress.pageCount > 0) {
        "$chapter · ${progress.page + 1}/${progress.pageCount}"
    } else {
        chapter
    }
}
