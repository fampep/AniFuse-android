// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowDown
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowUp
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.graphics.painter.ColorPainter
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaChapter
import site.anikitty.app.data.manga.MangaPage
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.manga.isMature
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.manga.MangaReaderPrefs
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.kittySheetIn

private enum class ReaderSheet { Chapters, Settings, Help }

/** Pages fetched ahead of the one on screen. */
private const val PRELOAD_AHEAD = 3

private const val PAGE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/**
 * Horizontal page reader.
 *
 * Pages swipe sideways, never vertically, and the window is pinned to portrait
 * for the whole session: a manga page is a tall image, so a landscape reader
 * would only letterbox it and hand the reader a smaller page. The lock is
 * released back to the app's own sensor-portrait on exit.
 *
 * The chrome floats instead of framing the page: a chapter chip and next
 * chapter top right, the scanlator under it, a vertical rail on the right edge
 * and a page counter bottom left. A tap hides all of it.
 *
 * Pinch or double tap zooms the current page and a one finger drag pans it
 * once zoomed; at 1x the pager keeps every swipe, so zooming never costs the
 * reader their place.
 */
@Composable
fun MangaReaderScreen(
    catalog: MangaCatalog,
    chapter: MangaChapter,
    chapters: List<MangaChapter>,
    manga: MangaSummary,
    onBack: () -> Unit,
    onOpenChapter: (MangaChapter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalContext.current as? Activity
    val source = remember(chapter.sourceId) { catalog.source(chapter.sourceId) }
    val prefs = catalog.readerPrefs
    val reducedChrome = site.anikitty.app.ui.theme.prefersReducedMotion()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pages by remember { mutableStateOf<List<MangaPage>>(emptyList()) }
    var previousId by remember { mutableStateOf<String?>(null) }
    var nextId by remember { mutableStateOf<String?>(null) }

    var chrome by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf<ReaderSheet?>(null) }

    var rightToLeft by remember { mutableStateOf(prefs.rightToLeft) }
    var fitWidth by remember { mutableStateOf(prefs.fitWidth) }
    var backgroundKey by remember { mutableStateOf(prefs.background) }

    // Manhwa and manhua are webtoons: they read as one continuous column even
    // when the source does not flag the title as a long strip. The rail can
    // flip it either way for this chapter.
    val autoStrip = remember(manga.id) {
        manga.isLongStrip ||
            manga.origin.equals("KR", ignoreCase = true) ||
            manga.origin.equals("CN", ignoreCase = true)
    }
    var stripOverride by remember(manga.id) { mutableStateOf<Boolean?>(null) }
    var modeChoice by remember { mutableStateOf(prefs.readingMode) }
    val strip = stripOverride ?: when (modeChoice) {
        MangaReaderPrefs.MODE_VERTICAL -> true
        MangaReaderPrefs.MODE_PAGED -> false
        else -> autoStrip
    }
    var scale by remember(manga.id) { mutableFloatStateOf(prefs.zoomFor("${manga.sourceId}:${manga.id}")) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var pageSize by remember { mutableStateOf(IntSize.Zero) }
    var pinching by remember { mutableStateOf(false) }

    DisposableEffect(activity) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(chapter.id, chapter.readerSource) {
        loading = true
        error = null
        pages = emptyList()
        previousId = null
        nextId = null
        runCatchingCancellable {
            source?.pages(chapter) ?: error("This manga source is turned off.")
        }.onSuccess { loaded ->
            pages = loaded.pages
            previousId = loaded.previousChapterId
            nextId = loaded.nextChapterId
            loading = false
        }.onFailure { failure ->
            error = failure.message ?: "This chapter could not be opened."
            loading = false
        }
    }

    val progressRows by catalog.progress.rows.collectAsStateWithLifecycle()
    val resumePage = remember(chapter.id, chapter.readerSource, progressRows) {
        catalog.progress.pageFor(chapter)
    }
    var positioned by remember(chapter.id) { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    // A long strip (webtoon) reads as one continuous column, exactly as the
    // site renders it; everything else is paged.
    val stripState = rememberLazyListState()
    val currentPage = if (strip) stripState.firstVisibleItemIndex else pagerState.currentPage

    LaunchedEffect(chapter.id, pages.size, strip) {
        if (pages.isNotEmpty()) {
            val target = resumePage.coerceIn(0, pages.lastIndex)
            if (strip) stripState.scrollToItem(target) else pagerState.scrollToPage(target)
            positioned = true
        }
    }
    // Only once the chapter is positioned, so opening a chapter does not
    // overwrite the saved page with the pager's starting index.
    LaunchedEffect(currentPage, pages.size, positioned) {
        if (positioned && pages.isNotEmpty()) {
            catalog.progress.save(chapter, currentPage, pages.size, manga.title, manga.coverUrl, manga.isMature)
        }
    }
    // A new page starts where this series was left: the zoom is remembered per
    // series, and the pan never carries over to a page the reader has not seen.
    LaunchedEffect(currentPage, chapter.id) {
        scale = prefs.zoomFor("${manga.sourceId}:${manga.id}")
        pan = Offset.Zero
    }
    // Saved a moment after the fingers stop, so a pinch writes once.
    LaunchedEffect(scale) {
        kotlinx.coroutines.delay(400L)
        prefs.setZoom("${manga.sourceId}:${manga.id}", scale)
    }

    // A blank frame while a page decodes reads as a stall, so pages land on a
    // matte and the next few are already in flight.
    val matte = remember { ColorPainter(KittyMono.Coal) }

    val context = LocalContext.current

    // Image hosts here answer 403 to a request without a browser user agent,
    // so every page goes out looking like one.
    fun pageModel(page: MangaPage): ImageRequest =
        ImageRequest.Builder(context)
            .data(page.url)
            .setHeader("User-Agent", PAGE_USER_AGENT)
            .apply { page.referer?.let { setHeader("Referer", it) } }
            .build()
    LaunchedEffect(pages, currentPage) {
        val loader = Coil.imageLoader(context)
        pages.drop(currentPage + 1).take(PRELOAD_AHEAD).forEach { page ->
            loader.enqueue(pageModel(page))
        }
    }
    val previous = remember(previousId, chapters) { chapters.firstOrNull { it.id == previousId } }
    val next = remember(nextId, chapters) { chapters.firstOrNull { it.id == nextId } }

    // Turning the last page opens the next chapter, but only when the reader
    // arrives there: a chapter that opens on its last page stays put.
    var autoAdvance by remember { mutableStateOf(prefs.autoAdvance) }
    var lastPage by remember(chapter.id) { mutableIntStateOf(-1) }
    LaunchedEffect(currentPage, pages.size, autoAdvance) {
        // Only a real turn counts: the page before must be an earlier one.
        val arrived = lastPage in 0 until currentPage && currentPage == pages.lastIndex
        lastPage = currentPage
        if (arrived && autoAdvance && positioned && next != null) onOpenChapter(next)
    }

    fun clampPan(candidate: Offset): Offset {
        val page = pages.getOrNull(currentPage) ?: return Offset.Zero
        val bounds = panBounds(pageSize, page, fitWidth, scale)
        return Offset(
            x = candidate.x.coerceIn(-bounds.x, bounds.x),
            y = candidate.y.coerceIn(-bounds.y, bounds.y),
        )
    }

    val background = readerBackground(backgroundKey)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .pointerInput(strip) {
                detectTapGestures(
                    onTap = { chrome = !chrome },
                    // A strip scrolls as one column; the site offers no zoom there.
                    onDoubleTap = if (strip) {
                        null
                    } else {
                        { scale = if (scale > 1f) 1f else 2f; pan = Offset.Zero }
                    },
                )
            }
            .then(
                if (strip) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                when {
                                    pressed >= 2 -> {
                                        // A pinch must never turn pages under the fingers.
                                        pinching = true
                                        scale = (scale * event.calculateZoom()).coerceIn(1f, 4f)
                                        pan = clampPan(pan + event.calculatePan())
                                        event.changes.forEach { it.consume() }
                                    }
                                    // One finger only pans a page that is already
                                    // zoomed; otherwise the pager keeps the swipe.
                                    pressed == 1 && scale > 1f -> {
                                        pan = clampPan(pan + event.calculatePan())
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            pinching = false
                        }
                    }
                },
            ),
    ) {
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = KittyMono.White,
            )
            error != null -> Text(
                text = error.orEmpty(),
                style = KittyType.body,
                color = KittyMono.Silver,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
            strip -> LazyColumn(
                state = stripState,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items = pages, key = { it.index }) { page ->
                    // Edge to edge: the strip's own aspect decides the height,
                    // so a page never gets letterboxed inside the column.
                    AsyncImage(
                        model = pageModel(page),
                        placeholder = matte,
                        error = matte,
                        contentDescription = "Page ${page.index + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            else -> HorizontalPager(
                state = pagerState,
                reverseLayout = rightToLeft,
                userScrollEnabled = scale <= 1f && !pinching,
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) { index ->
                val page = pages.getOrNull(index)
                val current = index == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { if (current) pageSize = it },
                    contentAlignment = Alignment.Center,
                ) {
                    if (page != null) {
                        val aspect = if (page.width > 0 && page.height > 0) {
                            page.width.toFloat() / page.height.toFloat()
                        } else {
                            0f
                        }
                        AsyncImage(
                            model = pageModel(page),
                        placeholder = matte,
                        error = matte,
                            contentDescription = "Page ${index + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .then(
                                    if (fitWidth && aspect > 0f) {
                                        Modifier.fillMaxWidth().aspectRatio(aspect)
                                    } else {
                                        Modifier.fillMaxSize()
                                    },
                                )
                                .graphicsLayer {
                                    val applied = if (current) scale else 1f
                                    scaleX = applied
                                    scaleY = applied
                                    translationX = if (current) pan.x else 0f
                                    translationY = if (current) pan.y else 0f
                                },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chrome,
            enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedChrome) { -it / 4 },
            exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedChrome) { -it / 4 },
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReaderPill(onClick = { sheet = ReaderSheet.Chapters }) {
                        Icon(
                            Icons.Outlined.MenuBook,
                            contentDescription = null,
                            tint = KittyGreen,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = shortChapterLabel(chapter),
                            style = KittyType.button,
                            color = KittyMono.White,
                        )
                    }
                    ReaderIconButton(
                        icon = Icons.Outlined.ChevronRight,
                        description = "Next chapter",
                        enabled = next != null,
                        onClick = { next?.let(onOpenChapter) },
                    )
                }
                val group = chapter.scanlator?.takeIf { it.isNotBlank() }
                    ?: chapter.group?.takeIf { it.isNotBlank() }
                if (group != null) {
                    ReaderTag {
                        Text("Scanlated by", style = KittyType.caption, color = KittyMono.Silver)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = group,
                            style = KittyType.caption,
                            color = KittyMono.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chrome,
            enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedChrome) { it / 6 },
            exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedChrome) { it / 6 },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Column(
                modifier = Modifier
                    .padding(end = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KittyMono.Black.copy(alpha = 0.72f))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(12.dp))
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ReaderRailButton(Icons.Outlined.Home, "Back to the manga", onClick = onBack)
                ReaderRailButton(
                    Icons.Outlined.FormatListBulleted,
                    "Chapters",
                    onClick = { sheet = ReaderSheet.Chapters },
                )
                ReaderRailButton(
                    if (strip) Icons.Outlined.ViewCarousel else Icons.Outlined.SwapVert,
                    if (strip) "Read page by page" else "Read as one column",
                    onClick = { stripOverride = !strip },
                )
                // A strip always fills the width, so only paged chapters fit.
                if (!strip) {
                    ReaderRailButton(
                        Icons.Outlined.ZoomOutMap,
                        if (fitWidth) "Fit the whole page" else "Fill the width",
                        onClick = {
                            fitWidth = !fitWidth
                            prefs.fitWidth = fitWidth
                            scale = 1f
                            pan = Offset.Zero
                        },
                    )
                }
                ReaderRailButton(
                    Icons.Outlined.KeyboardDoubleArrowUp,
                    "Previous chapter",
                    enabled = previous != null,
                    onClick = { previous?.let(onOpenChapter) },
                )
                ReaderRailButton(
                    Icons.Outlined.KeyboardDoubleArrowDown,
                    "Next chapter",
                    enabled = next != null,
                    onClick = { next?.let(onOpenChapter) },
                )
                ReaderRailButton(
                    Icons.Outlined.HelpOutline,
                    "How to read",
                    onClick = { sheet = ReaderSheet.Help },
                )
                ReaderRailButton(
                    Icons.Outlined.Tune,
                    "Reader settings",
                    onClick = { sheet = ReaderSheet.Settings },
                )
            }
        }

        AnimatedVisibility(
            visible = chrome && pages.isNotEmpty(),
            enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reducedChrome) { it / 4 },
            exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reducedChrome) { it / 4 },
            modifier = Modifier.align(Alignment.BottomStart),
        ) {
            ReaderTag(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(12.dp),
            ) {
                Text(
                    text = readerProgressLabel(currentPage, pages.size),
                    style = KittyType.caption,
                    color = KittyMono.White,
                )
            }
        }

        val open = sheet
        if (open != null) {
            Box(
                modifier = Modifier
                    .kittySheetIn()
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .pointerInput(open) { detectTapGestures { sheet = null } },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(KittyMono.Coal)
                        .border(
                            1.dp,
                            KittyMono.Line,
                            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = when (open) {
                            ReaderSheet.Chapters -> manga.title
                            ReaderSheet.Settings -> "Reader settings"
                            ReaderSheet.Help -> "How to read"
                        },
                        style = KittyType.heading,
                        color = KittyMono.White,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    when (open) {
                        ReaderSheet.Chapters -> LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                        ) {
                            items(items = chapters, key = { "${it.readerSource}:${it.id}" }) { row ->
                                val active = row.id == chapter.id
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .spacePress {
                                            sheet = null
                                            if (!active) onOpenChapter(row)
                                        }
                                        .padding(vertical = 10.dp),
                                ) {
                                    Text(
                                        text = chapterLabel(row),
                                        style = KittyType.body,
                                        color = if (active) KittyGreen else KittyMono.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        ReaderSheet.Settings -> Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ReaderChoice(
                                label = "Reading mode",
                                options = listOf(
                                    "Auto" to MangaReaderPrefs.MODE_AUTO,
                                    "Paged" to MangaReaderPrefs.MODE_PAGED,
                                    "One column" to MangaReaderPrefs.MODE_VERTICAL,
                                ),
                                selected = modeChoice,
                                onSelect = {
                                    modeChoice = it
                                    prefs.readingMode = it
                                    // An explicit choice replaces the rail's
                                    // per-chapter flip, and the new layout
                                    // starts unzoomed.
                                    stripOverride = null
                                    scale = 1f
                                    pan = Offset.Zero
                                },
                            )
                            if (pages.size > 1) {
                                val scope = rememberCoroutineScope()
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "Page ${currentPage + 1} of ${pages.size}",
                                        style = KittyType.meta,
                                        color = KittyMono.Ash,
                                    )
                                    Slider(
                                        value = currentPage.toFloat(),
                                        onValueChange = { value ->
                                            val target = value.toInt().coerceIn(0, pages.lastIndex)
                                            scope.launch {
                                                if (strip) {
                                                    stripState.scrollToItem(target)
                                                } else {
                                                    pagerState.scrollToPage(target)
                                                }
                                            }
                                        },
                                        valueRange = 0f..(pages.size - 1).toFloat(),
                                        steps = (pages.size - 2).coerceAtLeast(0),
                                    )
                                }
                            }
                            ReaderChoice(
                                label = "Next chapter",
                                options = listOf("Ask" to false, "Auto" to true),
                                selected = autoAdvance,
                                onSelect = {
                                    autoAdvance = it
                                    prefs.autoAdvance = it
                                },
                            )
                            ReaderChoice(
                                label = "Direction",
                                options = listOf("Left to right" to false, "Right to left" to true),
                                selected = rightToLeft,
                                onSelect = {
                                    rightToLeft = it
                                    prefs.rightToLeft = it
                                },
                            )
                            ReaderChoice(
                                label = "Page size",
                                options = listOf("Fill the width" to true, "Whole page" to false),
                                selected = fitWidth,
                                onSelect = {
                                    fitWidth = it
                                    prefs.fitWidth = it
                                    scale = 1f
                                    pan = Offset.Zero
                                },
                            )
                            ReaderChoice(
                                label = "Background",
                                options = listOf(
                                    "Black" to MangaReaderPrefs.BACKGROUND_BLACK,
                                    "Wine" to MangaReaderPrefs.BACKGROUND_WINE,
                                    "Paper" to MangaReaderPrefs.BACKGROUND_PAPER,
                                ),
                                selected = backgroundKey,
                                onSelect = {
                                    backgroundKey = it
                                    prefs.background = it
                                },
                            )
                        }
                        ReaderSheet.Help -> Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "Tap anywhere to hide or show the controls.",
                                "Swipe sideways to change page.",
                                "Pinch or double tap to zoom, then drag to move around the page.",
                                "The rail on the right holds the chapter list, page size and settings.",
                            ).forEach { line ->
                                Text(line, style = KittyType.bodySmall, color = KittyMono.Silver)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPill(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(KittyMono.Black.copy(alpha = 0.78f))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(10.dp))
            .spacePress(onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun ReaderTag(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(KittyMono.Black.copy(alpha = 0.78f))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun ReaderIconButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(KittyMono.Black.copy(alpha = 0.78f))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(10.dp))
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) KittyMono.White else KittyMono.Ash,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ReaderRailButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) KittyMono.White else KittyMono.Ash,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun <T> ReaderChoice(
    label: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = KittyType.meta, color = KittyMono.Ash)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (name, value) ->
                val active = value == selected
                Text(
                    text = name,
                    style = KittyType.chip,
                    color = if (active) KittyMono.Black else KittyMono.Silver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) KittyMono.White else KittyMono.Carbon)
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                        .spacePress { onSelect(value) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** "1 / 35 · 3%" — page, total and how far into the chapter that is. */
private fun readerProgressLabel(page: Int, total: Int): String {
    if (total <= 0) return "0 / 0"
    val percent = ((page + 1) * 100) / total
    return "${page + 1} / $total · $percent%"
}

/** How far the current page can be dragged before its edge comes into view. */
private fun panBounds(
    container: IntSize,
    page: MangaPage,
    fitWidth: Boolean,
    scale: Float,
): Offset {
    if (container.width <= 0 || container.height <= 0) return Offset.Zero
    if (page.width <= 0 || page.height <= 0) return Offset.Zero
    val aspect = page.width.toFloat() / page.height.toFloat()
    val width: Float
    val height: Float
    if (fitWidth) {
        width = container.width.toFloat()
        height = width / aspect
    } else {
        width = minOf(container.width.toFloat(), container.height * aspect)
        height = width / aspect
    }
    val maxX = ((width * scale) - container.width).coerceAtLeast(0f) / 2f
    val maxY = ((height * scale) - container.height).coerceAtLeast(0f) / 2f
    return Offset(maxX, maxY)
}

private fun readerBackground(key: String): Color = when (key) {
    MangaReaderPrefs.BACKGROUND_WINE -> Color(0xFF2B070C)
    MangaReaderPrefs.BACKGROUND_PAPER -> Color(0xFFEDEAE2)
    else -> Color.Black
}

/** "Ch.1" for the chip; the long form lives on the detail page. */
internal fun shortChapterLabel(chapter: MangaChapter): String {
    val number = chapter.number
    return when {
        number <= 0.0 -> "Ch."
        number % 1.0 == 0.0 -> "Ch.${number.toInt()}"
        else -> "Ch.$number"
    }
}

/** "Chapter 12" or the source's own title when it has one. */
internal fun chapterLabel(chapter: MangaChapter): String {
    val number = chapter.number
    val base = when {
        number <= 0.0 -> "Chapter"
        number % 1.0 == 0.0 -> "Chapter ${number.toInt()}"
        else -> "Chapter $number"
    }
    val title = chapter.title?.takeIf { it.isNotBlank() && !it.equals(base, ignoreCase = true) }
    return if (title == null) base else "$base · $title"
}
