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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaChapter
import site.anikitty.app.data.manga.MangaPage
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * Horizontal page reader.
 *
 * Pages swipe sideways, never vertically, and the window is pinned to portrait
 * for the whole session: a manga page is a tall image, so a landscape reader
 * would only letterbox it and hand the reader a smaller page. The lock is
 * released back to the app's own sensor-portrait on exit.
 */
@Composable
fun MangaReaderScreen(
    catalog: MangaCatalog,
    chapter: MangaChapter,
    chapters: List<MangaChapter>,
    title: String,
    onBack: () -> Unit,
    onOpenChapter: (MangaChapter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalContext.current as? Activity
    val source = remember(chapter.sourceId) { catalog.source(chapter.sourceId) }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pages by remember { mutableStateOf<List<MangaPage>>(emptyList()) }
    var previousId by remember { mutableStateOf<String?>(null) }
    var nextId by remember { mutableStateOf<String?>(null) }
    var chrome by remember { mutableStateOf(true) }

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

    val resumePage = remember(chapter.id, chapter.readerSource) {
        catalog.progress.pageFor(chapter)
    }
    var positioned by remember(chapter.id) { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    LaunchedEffect(chapter.id, pages.size) {
        if (pages.isNotEmpty()) {
            pagerState.scrollToPage(resumePage.coerceIn(0, pages.lastIndex))
            positioned = true
        }
    }
    // Only once the chapter is positioned, so opening a chapter does not
    // overwrite the saved page with the pager's starting index.
    LaunchedEffect(pagerState.currentPage, pages.size, positioned) {
        if (positioned && pages.isNotEmpty()) {
            catalog.progress.save(chapter, pagerState.currentPage, pages.size)
        }
    }

    val previous = remember(previousId, chapters) { chapters.firstOrNull { it.id == previousId } }
    val next = remember(nextId, chapters) { chapters.firstOrNull { it.id == nextId } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onTap = { chrome = !chrome }) },
    ) {
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = KittyMono.White,
            )
            error != null -> ReaderMessage(
                text = error.orEmpty(),
                modifier = Modifier.align(Alignment.Center),
            )
            else -> HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) { index ->
                val page = pages.getOrNull(index)
                AsyncImage(
                    model = page?.url,
                    contentDescription = page?.let { "Page ${it.index + 1}" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = KittyMono.White,
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = title,
                        style = KittyType.button,
                        color = KittyMono.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = chapterLabel(chapter),
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = chrome && pages.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Slider(
                    value = pagerState.currentPage.toFloat(),
                    onValueChange = { value ->
                        scope.launch { pagerState.scrollToPage(value.toInt()) }
                    },
                    valueRange = 0f..(pages.size - 1).coerceAtLeast(1).toFloat(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { previous?.let(onOpenChapter) },
                        enabled = previous != null,
                    ) {
                        Icon(
                            Icons.Outlined.ChevronLeft,
                            contentDescription = "Previous chapter",
                            tint = if (previous != null) KittyMono.White else KittyMono.Ash,
                        )
                    }
                    Text(
                        text = "${pagerState.currentPage + 1} / ${pages.size}",
                        style = KittyType.meta,
                        color = KittyMono.White,
                    )
                    IconButton(
                        onClick = { next?.let(onOpenChapter) },
                        enabled = next != null,
                    ) {
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = "Next chapter",
                            tint = if (next != null) KittyMono.White else KittyMono.Ash,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = KittyType.body,
        color = KittyMono.Silver,
        modifier = modifier.padding(32.dp),
    )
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
