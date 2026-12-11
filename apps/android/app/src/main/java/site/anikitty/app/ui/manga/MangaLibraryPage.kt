// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaProgress
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.manga.mangaProgressLabel
import site.anikitty.app.data.watchedAgo
import site.anikitty.app.ui.app.LibraryFilterField
import site.anikitty.app.ui.app.SpacePageHeader
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/** Sorts the manga library offers. */
private val MangaLibrarySorts: List<Pair<String, String>> = listOf(
    "newest" to "Newest",
    "alpha" to "A–Z",
    "watched" to "Most progress",
)

/**
 * The manga half of the library: what the reader is in the middle of.
 *
 * The page opens on a rail of the most recent series, then lists everything
 * as rows with the source, where the reader stopped and when.
 */
@Composable
fun MangaLibraryPage(
    catalog: MangaCatalog,
    onBack: () -> Unit,
    onOpen: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 18+ rows stay hidden while the adult switch is off.
    val rows by catalog.visibleProgress.collectAsStateWithLifecycle()
    val entries by catalog.entries.collectAsStateWithLifecycle()
    val sourceNames = remember(entries) {
        entries.associate { it.source.info.id to it.source.info.name }
    }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("newest") }
    var sortOpen by remember { mutableStateOf(false) }

    val shown = remember(rows, query, sort) {
        val needle = query.trim()
        val filtered = rows.filter { needle.isEmpty() || it.title.contains(needle, ignoreCase = true) }
        when (sort) {
            "alpha" -> filtered.sortedBy { it.title.lowercase() }
            "watched" -> filtered.sortedByDescending { it.readChapters.size }
            else -> filtered.sortedByDescending { it.updatedAtMs }
        }
    }
    val sortLabel = MangaLibrarySorts.firstOrNull { it.first == sort }?.second ?: "Newest"

    Column(modifier = modifier.fillMaxSize()) {
        SpacePageHeader(
            title = "Manga library",
            subtitle = if (rows.isEmpty()) "Nothing in progress yet" else "${rows.size} in progress",
            onBack = onBack,
            eyebrow = "MANGA",
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                // The dock floats over a tab, so the last row needs its own air.
                .padding(bottom = 120.dp),
        ) {
            LibraryFilterField(
                query = query,
                onQuery = { query = it },
                placeholder = "Search your library",
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    MangaLibraryChip(
                        label = sortLabel,
                        trailing = true,
                        onClick = { sortOpen = true },
                    )
                    DropdownMenu(
                        expanded = sortOpen,
                        onDismissRequest = { sortOpen = false },
                        containerColor = KittyMono.Coal,
                        border = androidx.compose.foundation.BorderStroke(1.dp, KittyMono.Line),
                    ) {
                        MangaLibrarySorts.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        color = if (key == sort) KittyGreen else KittyMono.White,
                                        fontSize = 13.sp,
                                        fontWeight = if (key == sort) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                onClick = {
                                    sort = key
                                    sortOpen = false
                                },
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                Text(
                    if (query.isBlank()) "Nothing in progress yet." else "No titles match \"${query.trim()}\".",
                    color = KittyMono.Silver,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            } else {
                MangaLibraryHead(title = "Continue reading", detail = "where you stopped")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown.take(8), key = { "${it.sourceId}:${it.mangaId}" }) { row ->
                        MangaLibraryCard(
                            progress = row,
                            sourceName = sourceNames[row.sourceId],
                            onOpen = onOpen,
                        )
                    }
                }
                MangaLibraryHead(title = "All series", detail = "${shown.size} in the library")
                shown.forEach { row ->
                    MangaLibraryRow(
                        progress = row,
                        sourceName = sourceNames[row.sourceId],
                        onOpen = onOpen,
                    )
                }
            }
        }
    }
}

/** One section head: a large title with the detail under it. */
@Composable
private fun MangaLibraryHead(title: String, detail: String) {
    val palette = LocalKittyPalette.current
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp)) {
        Text(
            title,
            color = palette.text,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight(800),
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            detail,
            color = palette.muted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight(600),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A rail card: the cover with the title over it, a badge and an info button. */
@Composable
private fun MangaLibraryCard(
    progress: MangaProgress,
    sourceName: String?,
    onOpen: (MangaSummary) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(150.dp)
            .spacePress { onOpen(progress.toSummary()) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(KittyMono.Graphite),
        ) {
            KittyImage(
                url = progress.coverUrl,
                contentDescription = progress.title,
                widthPx = 320,
                heightPx = 480,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                        ),
                    ),
            )
            Text(
                progress.title,
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
            // Where the reader stopped, or what is new when the source published more.
            val hasNew = progress.newChapters > 0
            Text(
                if (hasNew) {
                    if (progress.newChapters == 1) "1 new" else "${progress.newChapters} new"
                } else {
                    "Ch. ${progress.chapterNumber.toInt()}"
                },
                color = if (hasNew) KittyMono.Black else Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (hasNew) KittyGreen else Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { onOpen(progress.toSummary()) }
                    .semantics { contentDescription = "Open ${progress.title}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            listOfNotNull(sourceName, mangaProgressLabel(progress)).joinToString(" · "),
            color = KittyMono.Silver,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** One list row: cover, title, where the reader stopped, when, and the tags. */
@Composable
private fun MangaLibraryRow(
    progress: MangaProgress,
    sourceName: String?,
    onOpen: (MangaSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress { onOpen(progress.toSummary()) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = progress.coverUrl,
            contentDescription = null,
            widthPx = 180,
            heightPx = 270,
            modifier = Modifier
                .width(64.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(KittyMono.Graphite),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                progress.title,
                color = palette.text,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(sourceName, mangaProgressLabel(progress)).joinToString(" · "),
                color = KittyMono.Silver,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = KittyMono.Ash,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    watchedAgo(progress.updatedAtMs),
                    color = KittyMono.Ash,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                sourceName?.let { MangaLibraryTag(it) }
                if (progress.newChapters > 0) {
                    MangaLibraryTag(
                        if (progress.newChapters == 1) "1 new" else "${progress.newChapters} new",
                        accent = true,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(1.dp, KittyMono.Line, CircleShape)
                .clickable { onOpen(progress.toSummary()) }
                .semantics { contentDescription = "Open ${progress.title}" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = KittyMono.Silver,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** A filter chip with an optional chevron, the way the sort opens. */
@Composable
private fun MangaLibraryChip(label: String, trailing: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = KittyMono.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (trailing) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = KittyMono.Silver,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** A small tag: the source, or what is new. */
@Composable
private fun MangaLibraryTag(label: String, accent: Boolean = false) {
    Text(
        label,
        color = if (accent) KittyMono.Black else KittyMono.White,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (accent) KittyGreen else Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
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
