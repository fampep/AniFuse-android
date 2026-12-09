// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaChapter
import site.anikitty.app.data.manga.MangaDetail
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.app.SpacePageHeader
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType

/**
 * One manga: cover, synopsis and the chapter list.
 *
 * Chapters are grouped by language because a series usually ships the same
 * numbers in several languages, and reading chapter 12 in English after 11 in
 * Spanish is not what anyone wants.
 */
@Composable
fun MangaDetailPage(
    catalog: MangaCatalog,
    manga: MangaSummary,
    onBack: () -> Unit,
    onOpenChapter: (MangaChapter, List<MangaChapter>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var detail by remember { mutableStateOf<MangaDetail?>(null) }
    var chapters by remember { mutableStateOf<List<MangaChapter>>(emptyList()) }
    var language by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(manga.sourceId, manga.id) {
        val source = catalog.source(manga.sourceId) ?: return@LaunchedEffect
        loading = true
        error = null
        runCatchingCancellable {
            source.detail(manga.id) to source.chapters(manga.id)
        }.onSuccess { (loadedDetail, loadedChapters) ->
            detail = loadedDetail
            chapters = loadedChapters
            language = loadedChapters.firstOrNull { it.language == "en" }?.language
                ?: loadedChapters.firstOrNull()?.language
            loading = false
        }.onFailure { failure ->
            error = failure.message ?: "This manga could not be opened."
            loading = false
        }
    }

    val languages = remember(chapters) { chapters.map { it.language }.distinct().sorted() }
    val visible = remember(chapters, language) {
        chapters.filter { language == null || it.language == language }.sortedBy { it.number }
    }
    val summary = detail?.summary ?: manga

    // Progress is written by the reader, so re-read it whenever it changes.
    val progressStamp by catalog.progress.changes.collectAsStateWithLifecycle()
    val progress = remember(manga.sourceId, manga.id, progressStamp) {
        catalog.progress.last(manga.sourceId, manga.id)
    }
    val resumeChapter = remember(progress, visible) {
        progress?.let { saved -> visible.firstOrNull { it.id == saved.chapterId } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SpacePageHeader(
            title = summary.title,
            subtitle = summary.altTitle ?: summary.status ?: "Manga",
            onBack = onBack,
            eyebrow = "MANGA",
        )

        when {
            loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = KittyMono.White)
            }
            error != null -> MangaEmpty(text = error.orEmpty(), modifier = Modifier.fillMaxSize())
            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        KittyImage(
                            url = summary.coverUrl,
                            contentDescription = summary.title,
                            widthPx = 360,
                            heightPx = 540,
                            modifier = Modifier
                                .width(120.dp)
                                .height(180.dp)
                                .clip(RoundedCornerShape(KittyRadius.xs)),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = mangaMetaLine(summary),
                                style = KittyType.meta,
                                color = KittyMono.Silver,
                            )
                            if (summary.genres.isNotEmpty()) {
                                Text(
                                    text = summary.genres.joinToString(" · "),
                                    style = KittyType.caption,
                                    color = KittyMono.Ash,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val first = visible.firstOrNull()
                            val resume = resumeChapter
                            if (resume != null) {
                                Text(
                                    text = "Continue ${chapterLabel(resume)}",
                                    style = KittyType.button,
                                    color = KittyMono.Black,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(KittyMono.White)
                                        .spacePress { onOpenChapter(resume, visible) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                            if (first != null && first.id != resume?.id) {
                                Text(
                                    text = "Read ${chapterLabel(first)}",
                                    style = KittyType.button,
                                    color = KittyMono.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(
                                            1.dp,
                                            KittyMono.Line,
                                            RoundedCornerShape(999.dp),
                                        )
                                        .spacePress { onOpenChapter(first, visible) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }

                val description = detail?.description?.takeIf { it.isNotBlank() }
                if (description != null) {
                    item(key = "description") {
                        Text(
                            text = description,
                            style = KittyType.bodySmall,
                            color = KittyMono.Silver,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                if (languages.size > 1) {
                    item(key = "languages") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            languages.forEach { code ->
                                val selected = code == language
                                Text(
                                    text = code.uppercase(),
                                    style = KittyType.chip,
                                    color = if (selected) KittyMono.Black else KittyMono.Silver,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (selected) KittyMono.White else KittyMono.Coal)
                                        .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                                        .spacePress { language = code }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                if (visible.isEmpty()) {
                    item(key = "no-chapters") {
                        MangaEmpty(
                            text = "No chapters in this language.",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                items(items = visible, key = { "${it.readerSource}:${it.id}" }) { chapter ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .spacePress { onOpenChapter(chapter, visible) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = chapterLabel(chapter),
                            style = KittyType.body,
                            color = KittyMono.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = chapterMeta(chapter)
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = KittyType.caption,
                                color = KittyMono.Ash,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun mangaMetaLine(summary: MangaSummary): String {
    val parts = listOfNotNull(
        summary.status?.takeIf { it.isNotBlank() },
        summary.year?.toString(),
        summary.origin?.takeIf { it.isNotBlank() },
        summary.chapterCount?.takeIf { it > 0 }?.let { "$it chapters" },
    )
    return parts.joinToString(" · ").ifBlank { "Manga" }
}

private fun chapterMeta(chapter: MangaChapter): String {
    val parts = listOfNotNull(
        chapter.group?.takeIf { it.isNotBlank() },
        chapter.scanlator?.takeIf { it.isNotBlank() },
        chapter.pageCount?.takeIf { it > 0 }?.let { "$it pages" },
    )
    return parts.joinToString(" · ")
}
