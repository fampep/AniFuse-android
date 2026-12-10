// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaChapter
import site.anikitty.app.data.manga.MangaDetail
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.manga.isMature
import site.anikitty.app.data.manga.mangaSeriesKey
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.app.InfoChipFlow
import site.anikitty.app.ui.app.InfoFactGrid
import site.anikitty.app.ui.app.InfoPill
import site.anikitty.app.ui.app.InfoSecondaryButton
import site.anikitty.app.ui.app.InfoSectionHead
import site.anikitty.app.ui.app.InfoStatCallouts
import site.anikitty.app.ui.app.InfoStoryline
import site.anikitty.app.ui.app.InfoWatchButton
import site.anikitty.app.ui.app.SpineFact
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyGreenSoft
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion

private enum class MangaTab(val label: String) { Chapters("Chapters"), Info("Info") }

/** Which chapters the list shows. */
private enum class ChapterFilter(val label: String) { All("All"), Unread("Unread"), Read("Read") }

private val MangaCardShape = RoundedCornerShape(KittyRadius.sm)
private val MangaPillShape = RoundedCornerShape(KittyRadius.pill)

/**
 * One manga, laid out the way the anime title page is: banner fading into the
 * page, an overlapping poster, title and stat pills, one primary action, the
 * hairline action row, then a tab dock.
 *
 * The shared title-page pieces (watch button, storyline, chip flow, fact grid,
 * stat callouts) are reused rather than re-drawn, so the two title pages stay
 * the same page with different content.
 *
 * A related title opens inside this page: the shell only knows the series it
 * was handed, so the page keeps its own drill-down — and its own reader, since
 * a chapter of a related series cannot be handed back to the shell with the
 * series the shell already holds.
 */
@Composable
fun MangaDetailPage(
    catalog: MangaCatalog,
    manga: MangaSummary,
    onBack: () -> Unit,
    onOpenChapter: (MangaChapter, List<MangaChapter>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var opened by remember(manga.id) { mutableStateOf<MangaSummary?>(null) }
    var reading by remember(manga.id) { mutableStateOf<MangaReading?>(null) }
    val current = opened ?: manga

    // The same series often lives on more than one source, and every source
    // knows it by its own id. Reopening it starts on the source it was last
    // read on — as long as that source is still on and the series is not one
    // the 18+ switch is hiding. Nothing is fetched here: the id came back with
    // the remembered row, so the switch costs no request of its own.
    var sourceResolved by remember(manga.id) { mutableStateOf(false) }
    LaunchedEffect(manga.sourceId, manga.id) {
        if (sourceResolved) return@LaunchedEffect
        sourceResolved = true
        val remembered = catalog.store.lastSeriesSource(mangaSeriesKey(manga.title)) ?: return@LaunchedEffect
        if (remembered.sourceId == manga.sourceId) return@LaunchedEffect
        if (!catalog.store.isEnabled(remembered.sourceId)) return@LaunchedEffect
        if (remembered.isAdult && !catalog.adult.value) return@LaunchedEffect
        if (catalog.source(remembered.sourceId) == null) return@LaunchedEffect
        opened = MangaSummary(
            sourceId = remembered.sourceId,
            id = remembered.mangaId,
            title = remembered.title.ifBlank { manga.title },
            coverUrl = remembered.coverUrl ?: manga.coverUrl,
            isAdult = remembered.isAdult,
        )
    }

    val active = reading
    if (active != null) {
        MangaReaderScreen(
            catalog = catalog,
            chapter = active.chapter,
            chapters = active.chapters,
            manga = current,
            onBack = { reading = null },
            onOpenChapter = { reading = active.copy(chapter = it) },
            modifier = modifier,
        )
        return
    }

    MangaDetailContent(
        catalog = catalog,
        manga = current,
        onBack = {
            if (opened != null) opened = null else onBack()
        },
        onOpenChapter = { chapter, chapters ->
            // Opening a chapter is what using a source means: remember it, so
            // this series opens here the next time it is reopened.
            catalog.store.rememberSeriesSource(current)
            if (opened == null) onOpenChapter(chapter, chapters) else reading = MangaReading(chapter, chapters)
        },
        onOpenManga = { opened = it },
        modifier = modifier,
    )
}

/** A chapter opened from inside the page, with the list it was opened from. */
private data class MangaReading(
    val chapter: MangaChapter,
    val chapters: List<MangaChapter>,
)

@Composable
private fun MangaDetailContent(
    catalog: MangaCatalog,
    manga: MangaSummary,
    onBack: () -> Unit,
    onOpenChapter: (MangaChapter, List<MangaChapter>) -> Unit,
    onOpenManga: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current

    var detail by remember(manga.id) { mutableStateOf<MangaDetail?>(null) }
    var chapters by remember(manga.id) { mutableStateOf<List<MangaChapter>>(emptyList()) }
    var language by remember(manga.id) { mutableStateOf<String?>(null) }
    var tab by rememberSaveable(manga.id) { mutableStateOf(MangaTab.Chapters) }
    var descending by rememberSaveable(manga.id) { mutableStateOf(false) }
    var readFilter by rememberSaveable(manga.id) { mutableStateOf(ChapterFilter.All) }
    var chapterQuery by remember(manga.id) { mutableStateOf("") }
    var loading by remember(manga.id) { mutableStateOf(true) }
    var error by remember(manga.id) { mutableStateOf<String?>(null) }
    var related by remember(manga.id) { mutableStateOf<List<MangaSummary>>(emptyList()) }
    val scope = rememberCoroutineScope()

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
            // The reader is looking at the list now, so nothing on it is news
            // any more and the "new chapters" marker goes away.
            catalog.updates.markSeen(manga.sourceId, manga.id, loadedChapters)
            loading = false
        }.onFailure { failure ->
            error = failure.message ?: "This manga could not be opened."
            loading = false
        }
    }

    // Other series from the same source. Re-read when the 18+ switch flips, so
    // the row never keeps a title the switch has just hidden.
    val adult by catalog.adult.collectAsStateWithLifecycle()
    LaunchedEffect(manga.sourceId, manga.id, detail?.summary?.id, adult) {
        val loaded = detail ?: return@LaunchedEffect
        val source = catalog.source(manga.sourceId) ?: return@LaunchedEffect
        related = emptyList()
        runCatchingCancellable { source.related(manga.id, loaded) }
            .onSuccess { related = it }
            .onFailure { related = emptyList() }
    }

    val languages = remember(chapters) { chapters.map { it.language }.distinct().sorted() }
    val visible = remember(chapters, language, descending) {
        chapters
            .filter { language == null || it.language == language }
            .sortedBy { it.number }
            .let { rows -> if (descending) rows.reversed() else rows }
    }
    val summary = detail?.summary ?: manga

    // Progress is written by the reader, so re-read it whenever it changes.
    val progressRows by catalog.progress.rows.collectAsStateWithLifecycle()
    val progress = remember(manga.sourceId, manga.id, progressRows) {
        catalog.progress.last(manga.sourceId, manga.id)
    }
    val resumeChapter = remember(progress, visible) {
        progress?.let { saved -> visible.firstOrNull { it.id == saved.chapterId } }
    }
    val readIds = progress?.readChapters.orEmpty()
    val readCount = visible.count { it.id in readIds }
    val firstChapter = visible.firstOrNull()
    val target = resumeChapter ?: firstChapter
    val firstUnread = remember(visible, readIds) { visible.firstOrNull { it.id !in readIds } }

    val filtered = remember(visible, readFilter, readIds) {
        when (readFilter) {
            ChapterFilter.All -> visible
            ChapterFilter.Unread -> visible.filterNot { it.id in readIds }
            ChapterFilter.Read -> visible.filter { it.id in readIds }
        }
    }
    val shown = remember(filtered, chapterQuery) {
        val q = chapterQuery.trim()
        if (q.isBlank()) {
            filtered
        } else {
            filtered.filter {
                chapterLabel(it).contains(q, ignoreCase = true) ||
                    it.number.toString().contains(q)
            }
        }
    }

    // A source that numbers its volumes gets one collapsible header per
    // volume; a source that does not keeps the flat list it always had.
    val grouped = remember(shown) { shown.any { it.volume != null } }
    val groups = remember(shown, grouped) { chapterGroups(shown, grouped) }
    var collapsed by remember(manga.id) { mutableStateOf<Set<Int?>>(emptySet()) }

    // Chapters saved on the device, so a chapter can be read with no connection.
    val savedChapters by catalog.downloads.saved.collectAsStateWithLifecycle()
    val savingChapters by catalog.downloads.saving.collectAsStateWithLifecycle()

    // Open on the chapter you were reading instead of the top of a long list.
    // Items above the chapters: hero, read, progress, actions, tabs, then the
    // chapter search and head when the Chapters tab is showing.
    val listState = rememberLazyListState()
    var jumped by remember(manga.id) { mutableStateOf(false) }
    val chapterStart = 1 +
        (if (target != null) 1 else 0) +
        (if (visible.isNotEmpty()) 1 else 0) +
        2 +
        (if (tab == MangaTab.Chapters) 2 else 0)
    LaunchedEffect(resumeChapter?.id, shown.size, tab, loading) {
        if (jumped || loading || tab != MangaTab.Chapters) return@LaunchedEffect
        val chapter = resumeChapter ?: return@LaunchedEffect
        // A volume header is a row of its own, so the chapter sits further
        // down the list than its place among the chapters.
        val index = chapterItemIndex(groups, grouped, collapsed, chapter) ?: return@LaunchedEffect
        listState.scrollToItem(chapterStart + index)
        jumped = true
    }

    Box(modifier = modifier.fillMaxSize().background(palette.page)) {
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = KittyMono.White,
            )
            error != null -> MangaEmpty(text = error.orEmpty(), modifier = Modifier.fillMaxSize())
            else -> LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 120.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    MangaHero(
                        summary = summary,
                        bannerUrl = detail?.bannerUrl,
                        pills = mangaPills(summary, detail),
                        onBack = onBack,
                    )
                }

                if (target != null) {
                    item(key = "read") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfoWatchButton(
                                label = if (resumeChapter != null) "Continue" else "Read",
                                subline = when {
                                    resumeChapter != null && progress != null && progress.pageCount > 0 ->
                                        "${chapterLabel(resumeChapter)} · page ${progress.page + 1} of ${progress.pageCount}"
                                    else -> chapterLabel(target)
                                },
                                fraction = progress
                                    ?.takeIf { it.chapterId == target.id && it.pageCount > 0 }
                                    ?.let { (it.page + 1f) / it.pageCount }
                                    ?: 0f,
                                busy = false,
                                busyLabel = null,
                                onClick = { onOpenChapter(target, visible) },
                                modifier = Modifier.weight(1f),
                            )
                            // Only while it lands somewhere else than Continue.
                            val unread = firstUnread
                            if (unread != null && unread.id != target.id) {
                                InfoSecondaryButton(
                                    label = "First unread",
                                    icon = Icons.Outlined.Bookmark,
                                    onClick = { onOpenChapter(unread, visible) },
                                )
                            }
                        }
                    }
                }

                if (visible.isNotEmpty()) {
                    item(key = "progress") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 12.dp),
                        ) {
                            Text(
                                text = "Read " + readCount + " of " + visible.size + " chapters",
                                style = KittyType.meta,
                                color = KittyMono.Silver,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(KittyMono.Line),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            (readCount.toFloat() / visible.size).coerceIn(0f, 1f),
                                        )
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(KittyGreen),
                                )
                            }
                        }
                    }
                }

                item(key = "actions") {
                    Column {
                        MangaActionRow(
                            onShare = {
                                val url = summary.webUrl ?: return@MangaActionRow
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, url)
                                }
                                runCatching { context.startActivity(Intent.createChooser(send, "Share")) }
                            },
                            onSite = {
                                val url = summary.webUrl ?: return@MangaActionRow
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            siteEnabled = !summary.webUrl.isNullOrBlank(),
                        )
                        if (related.isNotEmpty()) {
                            MangaRelatedRow(
                                title = "More from ${sourceName(catalog, manga.sourceId)}",
                                rows = related,
                                onOpen = onOpenManga,
                            )
                        }
                    }
                }

                item(key = "tabs") {
                    MangaTabDock(
                        selected = tab,
                        onSelect = { tab = it },
                        modifier = Modifier.padding(top = KittySpace.md),
                    )
                }

                if (tab == MangaTab.Chapters) {
                    item(key = "chapter-search") {
                        Column {
                            OutlinedTextField(
                                value = chapterQuery,
                                onValueChange = { chapterQuery = it },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = KittyMono.Silver,
                                    )
                                },
                                placeholder = {
                                    Text(
                                        "Search chapters",
                                        style = KittyType.body,
                                        color = KittyMono.Ash,
                                    )
                                },
                                textStyle = KittyType.body,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = KittyMono.White,
                                    unfocusedBorderColor = KittyMono.Line,
                                    focusedTextColor = KittyMono.White,
                                    unfocusedTextColor = KittyMono.White,
                                    cursorColor = KittyMono.White,
                                ),
                                shape = RoundedCornerShape(KittyRadius.button),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KittySpace.md)
                                    .padding(top = KittySpace.md),
                            )
                            // Read / unread filter, right under the search field
                            // and above the sort toggle.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KittySpace.md),
                                horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                            ) {
                                ChapterFilter.entries.forEach { entry ->
                                    MangaFilterPill(
                                        label = entry.label,
                                        selected = entry == readFilter,
                                        onClick = { readFilter = entry },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "chapters-head") {
                        Column {
                            InfoSectionHead(
                                title = chapterCountLabel(visible.size, chapters.size),
                                action = if (descending) "Oldest first" else "Newest first",
                                onAction = { descending = !descending },
                            )
                            Text(
                                "Long-press a chapter to mark everything up to it read.",
                                style = KittyType.meta,
                                color = KittyMono.Ash,
                                modifier = Modifier
                                    .padding(horizontal = KittySpace.md)
                                    .padding(bottom = KittySpace.sm),
                            )
                            if (languages.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KittySpace.md)
                                        .padding(bottom = KittySpace.sm),
                                    horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                                ) {
                                    languages.forEach { code ->
                                        val selected = code == language
                                        Text(
                                            text = code.uppercase(),
                                            style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) Color.Black else KittyMono.Silver,
                                            modifier = Modifier
                                                .clip(MangaPillShape)
                                                .background(if (selected) KittyMono.White else KittyMono.Coal)
                                                .border(1.dp, KittyMono.Line, MangaPillShape)
                                                .spacePress { language = code }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (shown.isEmpty()) {
                        item(key = "no-chapters") {
                            MangaEmpty(
                                text = when {
                                    visible.isEmpty() -> "No chapters in this language."
                                    readFilter == ChapterFilter.Unread -> "Every chapter here is read."
                                    readFilter == ChapterFilter.Read -> "No chapter here is read yet."
                                    else -> "No chapters match “$chapterQuery”."
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    groups.forEach { group ->
                        if (grouped) {
                            item(key = "volume-${group.volume ?: "none"}") {
                                MangaVolumeHeader(
                                    volume = group.volume,
                                    count = group.chapters.size,
                                    readCount = group.chapters.count { it.id in readIds },
                                    collapsed = group.volume in collapsed,
                                    onToggle = {
                                        collapsed = if (group.volume in collapsed) {
                                            collapsed - group.volume
                                        } else {
                                            collapsed + group.volume
                                        }
                                    },
                                )
                            }
                        }
                        // A folded volume keeps its header and drops its rows.
                        if (!grouped || group.volume !in collapsed) {
                            items(items = group.chapters, key = { "${it.readerSource}:${it.id}" }) { chapter ->
                                val downloadKey = catalog.downloads.keyOf(chapter)
                                MangaChapterRow(
                                    chapter = chapter,
                                    reading = chapter.id == progress?.chapterId,
                                    read = chapter.id in readIds,
                                    saved = downloadKey in savedChapters,
                                    savingPercent = savingChapters[downloadKey],
                                    onOpen = { onOpenChapter(chapter, visible) },
                                    onToggleRead = {
                                        catalog.progress.setRead(
                                            chapter = chapter,
                                            read = chapter.id !in readIds,
                                            title = summary.title,
                                            coverUrl = summary.coverUrl,
                                            isAdult = summary.isMature,
                                        )
                                    },
                                    onMarkUpTo = {
                                        catalog.progress.markReadUpTo(
                                            chapter = chapter,
                                            chapters = visible,
                                            title = summary.title,
                                            coverUrl = summary.coverUrl,
                                            isAdult = summary.isMature,
                                        )
                                    },
                                    onDownload = {
                                        val source = catalog.source(chapter.sourceId)
                                        if (source != null) {
                                            scope.launch {
                                                if (downloadKey in savedChapters) {
                                                    catalog.downloads.remove(chapter)
                                                } else {
                                                    catalog.downloads.download(source, chapter)
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                } else {
                    val description = detail?.description?.takeIf { it.isNotBlank() }
                    if (description != null) {
                        item(key = "storyline") {
                            InfoStoryline(text = description, maxLines = 6, onReadMore = null)
                        }
                    }
                    if (summary.genres.isNotEmpty()) {
                        item(key = "genres") {
                            InfoChipFlow(title = "Genres", labels = summary.genres, onClick = null)
                        }
                    }
                    val tags = detail?.tags.orEmpty()
                    if (tags.isNotEmpty()) {
                        item(key = "tags") {
                            InfoChipFlow(title = "Tags", labels = tags, onClick = null)
                        }
                    }
                    val stats = mangaStats(summary, detail)
                    if (stats.isNotEmpty()) {
                        item(key = "stats") { InfoStatCallouts(stats = stats) }
                    }
                    val facts = mangaFacts(summary, detail)
                    if (facts.isNotEmpty()) {
                        item(key = "facts") { InfoFactGrid(title = "Details", facts = facts) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MangaHero(
    summary: MangaSummary,
    bannerUrl: String?,
    pills: List<InfoPill>,
    onBack: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val bannerHeight = 280.dp
    val overlap = 76.dp
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(bannerHeight),
        ) {
            KittyImage(
                url = bannerUrl ?: summary.coverUrl,
                contentDescription = null,
                widthPx = 900,
                heightPx = 520,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // The one gradient the rules allow: the banner fading into the page.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.30f),
                            0.30f to Color.Transparent,
                            0.62f to palette.page.copy(alpha = 0.42f),
                            1f to palette.page,
                        ),
                    ),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 14.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .spacePress(onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (!summary.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = summary.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = summary.title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
        }

        Row(
            modifier = Modifier
                .padding(top = bannerHeight - overlap)
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(KittySpace.md),
        ) {
            KittyImage(
                url = summary.coverUrl,
                contentDescription = "${summary.title} cover",
                widthPx = 360,
                heightPx = 520,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(112.dp)
                    .height(164.dp)
                    .clip(MangaCardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.72f), MangaCardShape),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = KittySpace.xs),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = summary.title,
                    style = KittyType.heading.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight(800),
                        letterSpacing = (-0.5).sp,
                    ),
                    color = palette.text,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = summary.altTitle?.takeIf { it.isNotBlank() }
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = KittyType.meta.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                        color = KittyMono.Silver,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pills.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pills.forEach { MangaStatPill(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MangaStatPill(pill: InfoPill) {
    val palette = LocalKittyPalette.current
    val score = pill.kind == InfoPill.Kind.Score
    Row(
        modifier = Modifier
            .clip(MangaPillShape)
            .background(if (score) KittyGreenSoft else KittyMono.Coal)
            .border(
                1.dp,
                if (score) KittyGreen.copy(alpha = 0.45f) else KittyMono.Line,
                MangaPillShape,
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (pill.kind) {
            InfoPill.Kind.Score -> Icon(
                Icons.Rounded.Star,
                contentDescription = "Score",
                tint = KittyGreen,
                modifier = Modifier.size(13.dp),
            )
            InfoPill.Kind.Airing, InfoPill.Kind.Ended -> Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (pill.kind == InfoPill.Kind.Airing) KittyGreen else KittyMono.Ash),
            )
            InfoPill.Kind.Plain -> Unit
        }
        Text(pill.text, style = KittyType.chip, color = palette.text, maxLines = 1)
    }
}

@Composable
private fun MangaActionRow(
    onShare: () -> Unit,
    onSite: () -> Unit,
    siteEnabled: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaActionPill(label = "Share", icon = Icons.Outlined.Share, onClick = onShare)
        if (siteEnabled) {
            MangaActionPill(label = "Site", icon = Icons.Outlined.OpenInNew, onClick = onSite)
        }
    }
}

/** One action pill: 32dp high, button radius, 1dp #292929 edge, 12sp Silver label. */
@Composable
private fun MangaActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KittyRadius.button)
    Row(
        modifier = Modifier
            .height(48.dp)
            .spacePress(onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.03f))
                .border(1.dp, KittyMono.Line, shape)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = KittyMono.Silver,
                modifier = Modifier.size(14.dp),
            )
            Text(
                label,
                color = KittyMono.Silver,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/** A read / unread filter chip: same pill as the actions, 48dp to press. */
@Composable
private fun MangaFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .spacePress(onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = label
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.Black else KittyMono.Silver,
            maxLines = 1,
            modifier = Modifier
                .height(32.dp)
                .clip(MangaPillShape)
                .background(if (selected) KittyMono.White else KittyMono.Coal)
                .border(1.dp, KittyMono.Line, MangaPillShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/** Other series from the same source, one rail of covers under the actions. */
@Composable
private fun MangaRelatedRow(
    title: String,
    rows: List<MangaSummary>,
    onOpen: (MangaSummary) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        InfoSectionHead(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(items = rows, key = { "${it.sourceId}:${it.id}" }) { row ->
                MangaRelatedCard(manga = row, onOpen = onOpen)
            }
        }
    }
}

/** One cover in the related rail: poster at 2:3, title under it. */
@Composable
private fun MangaRelatedCard(
    manga: MangaSummary,
    onOpen: (MangaSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier
            .width(116.dp)
            .spacePress { onOpen(manga) },
    ) {
        KittyImage(
            url = manga.coverUrl,
            contentDescription = manga.title,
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
            text = manga.title,
            style = KittyType.caption,
            color = palette.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

private fun sourceName(catalog: MangaCatalog, sourceId: String): String =
    catalog.source(sourceId)?.info?.name ?: "this source"

@Composable
private fun MangaTabDock(
    selected: MangaTab,
    onSelect: (MangaTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .clip(MangaCardShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, MangaCardShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MangaTab.entries.forEach { entry ->
            val active = entry == selected
            val fill by animateColorAsState(
                targetValue = if (active) Color.White else Color.Transparent,
                animationSpec = site.anikitty.app.ui.theme.kittySpringSpec(KittySpring.toggle()),
                label = "mangaTabFill",
            )
            val ink by animateColorAsState(
                targetValue = if (active) Color.Black else KittyMono.Silver,
                animationSpec = site.anikitty.app.ui.theme.kittySpringSpec(KittySpring.toggle()),
                label = "mangaTabInk",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(MangaPillShape)
                    .background(fill)
                    .spacePress { onSelect(entry) }
                    .semantics {
                        role = Role.Tab
                        // `selected` is also this dock's parameter, so the
                        // semantics property has to be reached through `this`.
                        this.selected = active
                        contentDescription = entry.label
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = entry.icon(),
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    entry.label,
                    style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold),
                    color = ink,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun MangaTab.icon(): ImageVector = when (this) {
    MangaTab.Chapters -> Icons.Rounded.MenuBook
    MangaTab.Info -> Icons.Outlined.Info
}

@Composable
private fun MangaChapterRow(
    chapter: MangaChapter,
    reading: Boolean,
    read: Boolean,
    saved: Boolean,
    savingPercent: Int?,
    onOpen: () -> Unit,
    onToggleRead: () -> Unit,
    onMarkUpTo: () -> Unit,
    onDownload: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                // A long press marks everything up to this chapter read.
                .spacePress(onOpen, onMarkUpTo)
                .padding(vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chapterLabel(chapter),
                    style = KittyType.body.copy(fontWeight = FontWeight.SemiBold),
                    color = when {
                        reading -> KittyGreen
                        read -> palette.muted
                        else -> palette.text
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (reading) {
                    Text(
                        text = "Reading",
                        style = KittyType.chip,
                        color = KittyGreen,
                        modifier = Modifier
                            .clip(MangaPillShape)
                            .border(1.dp, KittyGreen.copy(alpha = 0.45f), MangaPillShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                } else if (read) {
                    Text(
                        text = "Read",
                        style = KittyType.chip,
                        color = KittyMono.Ash,
                        modifier = Modifier
                            .clip(MangaPillShape)
                            .border(1.dp, KittyMono.Line, MangaPillShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (saved) {
                    Text(
                        text = "Saved",
                        style = KittyType.chip,
                        color = KittyGreen,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .clip(MangaPillShape)
                            .border(1.dp, KittyGreen.copy(alpha = 0.45f), MangaPillShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            val meta = chapterMeta(chapter)
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = KittyType.caption,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Save the chapter for a read with no connection; a second tap on a
        // saved chapter drops it again.
        val saving = savingPercent != null
        Box(
            modifier = Modifier
                .size(48.dp)
                .then(if (saving) Modifier else Modifier.spacePress(onDownload)),
            contentAlignment = Alignment.Center,
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = KittyGreen,
                )
            } else {
                Icon(
                    imageVector = if (saved) Icons.Outlined.DownloadDone else Icons.Outlined.Download,
                    contentDescription = if (saved) "Remove the saved chapter" else "Save this chapter",
                    tint = if (saved) KittyGreen else KittyMono.Ash,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        // Read / unread, the same affordance the anime page has for episodes.
        Box(
            modifier = Modifier
                .size(44.dp)
                .spacePress(onToggleRead),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (read) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Outlined.RadioButtonUnchecked
                },
                contentDescription = if (read) "Mark unread" else "Mark read",
                tint = if (read) KittyGreen else KittyMono.Ash,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** One volume's worth of chapters, in the order the list shows them. */
private data class ChapterGroup(
    val volume: Int?,
    val chapters: List<MangaChapter>,
)

/**
 * Splits [chapters] into volumes, keeping the order the list already has, so
 * "Newest first" still reads newest volume first. Chapters the source gives no
 * volume for land in one group of their own.
 *
 * With [grouped] false the list is left alone: one group, no header.
 */
private fun chapterGroups(chapters: List<MangaChapter>, grouped: Boolean): List<ChapterGroup> {
    if (!grouped) return listOf(ChapterGroup(null, chapters))
    val out = LinkedHashMap<Int?, MutableList<MangaChapter>>()
    chapters.forEach { chapter -> out.getOrPut(chapter.volume) { mutableListOf() } += chapter }
    return out.map { (volume, rows) -> ChapterGroup(volume, rows) }
}

/**
 * Where [chapter] sits among the rows of the chapter list, volume headers
 * included, or null when a folded volume is hiding it.
 */
private fun chapterItemIndex(
    groups: List<ChapterGroup>,
    grouped: Boolean,
    collapsed: Set<Int?>,
    chapter: MangaChapter,
): Int? {
    var index = 0
    for (group in groups) {
        if (grouped) {
            // The header is a row whether or not its chapters are folded away.
            index += 1
            if (group.volume in collapsed) continue
        }
        val at = group.chapters.indexOfFirst { it.id == chapter.id }
        if (at >= 0) return index + at
        index += group.chapters.size
    }
    return null
}

/** One volume head: tap to fold its chapters away or bring them back. */
@Composable
private fun MangaVolumeHeader(
    volume: Int?,
    count: Int,
    readCount: Int,
    collapsed: Boolean,
    onToggle: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .spacePress(onToggle)
            .padding(horizontal = KittySpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
            contentDescription = if (collapsed) "Show this volume" else "Hide this volume",
            tint = KittyMono.Silver,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = volume?.let { "Volume $it" } ?: "Other chapters",
            style = KittyType.body.copy(fontWeight = FontWeight.SemiBold),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = when {
                readCount > 0 -> "$readCount of $count read"
                count == 1 -> "1 chapter"
                else -> "$count chapters"
            },
            style = KittyType.caption,
            color = KittyMono.Ash,
            maxLines = 1,
        )
    }
}

private fun mangaPills(summary: MangaSummary, detail: MangaDetail?): List<InfoPill> {
    val rating = detail?.rating?.takeIf { it > 0.0 }
    val status = summary.status?.takeIf { it.isNotBlank() }
    val ongoing = status?.equals("ongoing", ignoreCase = true) == true
    return listOfNotNull(
        rating?.let { InfoPill(String.format(java.util.Locale.US, "%.1f", it), InfoPill.Kind.Score) },
        status?.let { InfoPill(it, if (ongoing) InfoPill.Kind.Airing else InfoPill.Kind.Ended) },
        summary.year?.let { InfoPill(it.toString()) },
        summary.origin?.takeIf { it.isNotBlank() }?.let { InfoPill(originLabel(it)) },
        summary.chapterCount?.takeIf { it > 0 }?.let { InfoPill("$it chapters") },
    )
}

private fun mangaStats(summary: MangaSummary, detail: MangaDetail?): List<SpineFact> = listOfNotNull(
    summary.chapterCount?.takeIf { it > 0 }?.let { SpineFact("Chapters", it.toString()) },
    detail?.viewCount?.takeIf { it > 0 }?.let { SpineFact("Views", infoCount(it.toInt())) },
    detail?.rating?.takeIf { it > 0.0 }?.let {
        SpineFact("Rating", String.format(java.util.Locale.US, "%.1f", it))
    },
)

private fun mangaFacts(summary: MangaSummary, detail: MangaDetail?): List<SpineFact> = listOfNotNull(
    detail?.authors?.takeIf { it.isNotEmpty() }?.let { SpineFact("Author", it.joinToString(", ")) },
    detail?.artists?.takeIf { it.isNotEmpty() }?.let { SpineFact("Artist", it.joinToString(", ")) },
    summary.status?.takeIf { it.isNotBlank() }?.let { SpineFact("Status", it) },
    summary.year?.let { SpineFact("Year", it.toString()) },
    summary.origin?.takeIf { it.isNotBlank() }?.let { SpineFact("Origin", originLabel(it)) },
    detail?.languages?.takeIf { it.isNotEmpty() }?.let {
        SpineFact("Languages", it.joinToString(", ") { code -> code.uppercase() })
    },
)

private fun chapterCountLabel(shown: Int, total: Int): String = when {
    shown <= 0 -> "Chapters"
    shown == total -> if (total == 1) "1 chapter" else "$total chapters"
    else -> "$shown of $total chapters"
}

private fun originLabel(code: String): String = when (code.uppercase()) {
    "JP" -> "Manga"
    "KR" -> "Manhwa"
    "CN" -> "Manhua"
    "EN" -> "Comic"
    else -> code
}

/** 1 234 — the same shape the title page uses for counts. */
private fun infoCount(value: Int): String {
    if (value < 1000) return value.toString()
    return value.toString().reversed().chunked(3).joinToString(" ").reversed()
}

private fun chapterMeta(chapter: MangaChapter): String {
    val parts = listOfNotNull(
        // Scanlator first, group second, and never the same name twice.
        chapterCredit(chapter),
        chapter.pageCount?.takeIf { it > 0 }?.let { "$it pages" },
    )
    return parts.joinToString(" · ")
}
