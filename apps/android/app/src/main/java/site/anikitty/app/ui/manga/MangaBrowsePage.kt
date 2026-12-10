// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaPageResult
import site.anikitty.app.data.manga.MangaSource
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.app.SpacePageHeader
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType

/** Chip that searches every source that is on, instead of one. */
private const val ALL_SOURCES = "__all__"

/**
 * Manga catalogue: latest updates when the field is empty, search when it is not.
 *
 * Only enabled sources appear, and the reader picks between them with chips, so
 * a second manga source never has to fight the first one for the same screen.
 * "All sources" searches every one of them at once.
 */
@Composable
fun MangaBrowsePage(
    catalog: MangaCatalog,
    onBack: (() -> Unit)? = null,
    onOpen: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries by catalog.entries.collectAsStateWithLifecycle()
    val history by catalog.visibleProgress.collectAsStateWithLifecycle()
    val adult by catalog.adult.collectAsStateWithLifecycle()
    val sources = remember(entries) { entries.filter { it.enabled }.map { it.source } }

    var selectedId by remember(sources) { mutableStateOf(sources.firstOrNull()?.info?.id) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MangaSummary>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // The library is a page of its own on the manga tab, not a Settings row.
    var libraryOpen by remember { mutableStateOf(false) }

    if (libraryOpen) {
        MangaLibraryPage(
            catalog = catalog,
            onBack = { libraryOpen = false },
            onOpen = onOpen,
        )
        return
    }

    val source: MangaSource? = remember(sources, selectedId) {
        sources.firstOrNull { it.info.id == selectedId } ?: sources.firstOrNull()
    }

    LaunchedEffect(source?.info?.id, selectedId, query, retryTick, adult) {
        val active = source ?: return@LaunchedEffect
        // Typing should not fire a request per keystroke.
        if (query.isNotBlank()) delay(350)
        loading = true
        error = null
        runCatchingCancellable {
            when {
                query.isBlank() -> active.browse(1)
                // "All sources" asks every source that is on and merges what
                // answers; one dead source never empties the list.
                selectedId == ALL_SOURCES -> {
                    val merged = sources.map { candidate ->
                        runCatchingCancellable { candidate.search(query, 1) }.getOrNull()?.items.orEmpty()
                    }.flatten().distinctBy { "${it.sourceId}:${it.id}" }
                    MangaPageResult(items = merged, page = 1, totalPages = 1, totalResults = merged.size)
                }
                else -> active.search(query, 1)
            }
        }.onSuccess { result ->
            results = result.items
            page = result.page
            totalPages = result.totalPages
            loading = false
        }.onFailure { failure ->
            results = emptyList()
            error = failure.message ?: "This source could not be reached."
            loading = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SpacePageHeader(
            title = "Manga",
            subtitle = source?.let { "Reading from ${it.info.name}" } ?: "No manga source is on",
            onBack = onBack,
            eyebrow = "READ",
            trailing = {
                Text(
                    text = "Library",
                    style = KittyType.chip,
                    color = KittyMono.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyMono.White)
                        .spacePress { libraryOpen = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            },
        )

        if (sources.isEmpty()) {
            MangaEmpty(
                text = "Turn a manga source on to start reading.",
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = KittyMono.Silver)
            },
            placeholder = { Text("Search manga", style = KittyType.body, color = KittyMono.Ash) },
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (sources.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "All sources",
                    style = KittyType.chip,
                    color = if (selectedId == ALL_SOURCES) KittyMono.Black else KittyMono.Silver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selectedId == ALL_SOURCES) KittyMono.White else KittyMono.Coal)
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                        .spacePress { selectedId = ALL_SOURCES }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                sources.forEach { candidate ->
                    val selected = selectedId != ALL_SOURCES && candidate.info.id == source?.info?.id
                    Text(
                        text = candidate.info.name,
                        style = KittyType.chip,
                        color = if (selected) KittyMono.Black else KittyMono.Silver,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) KittyMono.White else KittyMono.Coal)
                            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                            .spacePress { selectedId = candidate.info.id }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        when {
            loading && results.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = KittyMono.White)
            }
error != null -> Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = error.orEmpty(), style = KittyType.body, color = KittyMono.Silver)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Try again",
                    style = KittyType.button,
                    color = KittyMono.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyMono.White)
                        .spacePress { retryTick++ }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            results.isEmpty() -> MangaEmpty(
                text = if (query.isBlank()) "Nothing to show yet." else "No results for “$query”.",
                modifier = Modifier.fillMaxSize(),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                // The dock floats over a tab, so the last row needs its own air.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (history.isNotEmpty()) {
                    item(key = "history-head", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "Continue reading",
                            style = KittyType.section,
                            color = KittyMono.White,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                    items(items = history.take(9), key = { "h-${it.sourceId}:${it.mangaId}" }) { row ->
                        MangaProgressCell(progress = row, onOpen = onOpen)
                    }
                    item(key = "history-gap", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "Latest updates",
                            style = KittyType.section,
                            color = KittyMono.White,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                items(items = results, key = { "${it.sourceId}:${it.id}" }) { manga ->
                    MangaCoverCard(manga = manga, onOpen = onOpen)
                }
                if (page < totalPages) {
                    item(key = "load-more") {
                        Text(
                            text = if (loadingMore) "Loading…" else "Load more",
                            style = KittyType.button,
                            color = KittyMono.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KittyRadius.button))
                                .background(KittyMono.Coal)
                                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.button))
                                .spacePress {
                                    val active = source ?: return@spacePress
                                    loadingMore = true
                                    val next = page + 1
                                    scope.launch {
                                        runCatchingCancellable {
                                            if (query.isBlank()) {
                                                active.browse(next)
                                            } else {
                                                active.search(query, next)
                                            }
                                        }.onSuccess { result ->
                                            results = results + result.items
                                            page = result.page
                                            totalPages = result.totalPages
                                            loadingMore = false
                                        }.onFailure { failure ->
                                            error = failure.message
                                            loadingMore = false
                                        }
                                    }
                                }
                                .padding(vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MangaCoverCard(
    manga: MangaSummary,
    onOpen: (MangaSummary) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                .clip(RoundedCornerShape(KittyRadius.xs)),
        )
        Text(
            text = manga.title,
            style = KittyType.caption,
            color = KittyMono.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
internal fun MangaEmpty(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text = text, style = KittyType.body, color = KittyMono.Silver)
    }
}
