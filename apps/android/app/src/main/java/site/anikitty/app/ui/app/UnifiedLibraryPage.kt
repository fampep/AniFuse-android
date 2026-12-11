// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.anilist.AniListMediaListEntry
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.ContinueHidden
import site.anikitty.app.data.local.WatchEventEntity
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.local.continueQueue
import site.anikitty.app.data.manga.LibraryEntry
import site.anikitty.app.data.manga.LibraryHistoryEntry
import site.anikitty.app.data.manga.LibraryKind
import site.anikitty.app.data.manga.MangaProgress
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.manga.mergedHistory
import site.anikitty.app.data.manga.mergedLibrary
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/*
 * The one library. Anime watch rows and manga progress rows are the same row
 * here: a kind filter (All / Anime / Manga), a title field, the sort the anime
 * library already had, a Continue shelf from both sides and the merged log.
 *
 * It is drawn as a plain Column, never a lazy list of its own, so the Library
 * tab can drop it inside its own LazyColumn item.
 */

/** Filter row keys — which half of the library is on screen. */
internal const val LibraryKindAll = "all"
internal const val LibraryKindAnime = "anime"
internal const val LibraryKindManga = "manga"
internal const val LibraryKindDownloads = "downloads"

/** Views the unified screen can show. */
internal const val LibraryViewRows = "library"
internal const val LibraryViewLog = "history"

/** Sort keys, shared by the chip row and the Library tools menu. */
internal val UnifiedLibrarySorts: List<Pair<String, String>> = listOf(
    "newest" to "Newest",
    "alpha" to "A–Z",
    "watched" to "Most progress",
    "score" to "Score",
    "fresh" to "New episodes first",
    "airing" to "Airing first",
)

/**
 * A row the user has finished: the list says COMPLETED, the row carries a
 * completed stamp, or the watched count caught up with the known episode total.
 *
 * Manga keeps no series total on the device, so a manga row never reads as
 * finished and the filter leaves it on screen.
 */
internal fun libraryRowFinished(entry: LibraryEntry): Boolean = when (entry) {
    is LibraryEntry.Anime -> {
        val row = entry.entry
        val total = row.totalEpisodes?.takeIf { it > 0 }
        row.listStatus?.equals("COMPLETED", ignoreCase = true) == true ||
            row.completedAtEpochMs != null ||
            (total != null && row.episodesFinished() >= total)
    }
    is LibraryEntry.Manga -> false
}

/**
 * The merged library, filtered by kind and title and ordered by [sort].
 *
 * Score, new-episode and airing order only know about anime rows, so manga rows
 * keep their newest-first order underneath them.
 */
internal fun unifiedLibraryRows(
    history: List<WatchHistoryEntity>,
    manga: List<MangaProgress>,
    kind: String,
    query: String,
    sort: String,
    scores: Map<Int, Int> = emptyMap(),
    freshIds: Set<Int> = emptySet(),
    airingIds: Set<Int> = emptySet(),
    /** Drops every row the user has finished. */
    unwatchedOnly: Boolean = false,
): List<LibraryEntry> {
    val rows = mergedLibrary(history, manga).filter { entry ->
        val kindOk = when (kind) {
            LibraryKindAnime -> entry.kind == LibraryKind.ANIME
            LibraryKindManga -> entry.kind == LibraryKind.MANGA
            else -> true
        }
        val needle = query.trim()
        kindOk &&
            (!unwatchedOnly || !libraryRowFinished(entry)) &&
            (needle.isEmpty() || entry.title.contains(needle, ignoreCase = true))
    }
    return when (sort) {
        "alpha" -> rows.sortedBy { it.title.lowercase() }
        "watched" -> rows.sortedByDescending { it.finishedCount }
        "score" -> rows.sortedByDescending { entry ->
            (entry as? LibraryEntry.Anime)?.let { scores[it.entry.anilistId] } ?: -1
        }
        "fresh" -> rows.sortedByDescending { entry ->
            (entry as? LibraryEntry.Anime)?.let { it.entry.anilistId in freshIds } ?: false
        }
        "airing" -> rows.sortedByDescending { entry ->
            (entry as? LibraryEntry.Anime)?.let { it.entry.anilistId in airingIds } ?: false
        }
        else -> rows
    }
}

/** The newest in-progress entries from both sides, one row per title. */
internal fun unifiedContinueRows(
    history: List<WatchHistoryEntity>,
    manga: List<MangaProgress>,
    kind: String,
    query: String,
    hiddenIds: Set<Int> = emptySet(),
): List<LibraryEntry> {
    // continueQueue drops finished / planned / dropped series and hidden cards.
    val queue = continueQueue(history, hiddenIds)
    val needle = query.trim()
    return mergedLibrary(queue, manga).filter { entry ->
        val kindOk = when (kind) {
            LibraryKindAnime -> entry.kind == LibraryKind.ANIME
            LibraryKindManga -> entry.kind == LibraryKind.MANGA
            else -> true
        }
        kindOk && (needle.isEmpty() || entry.title.contains(needle, ignoreCase = true))
    }
}

@Composable
internal fun UnifiedLibrarySection(
    history: List<WatchHistoryEntity>,
    /** 18+ rows already taken out — read `MangaCatalog.visibleProgress`. */
    manga: List<MangaProgress>,
    kind: String,
    onKind: (String) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    sort: String,
    onSort: (String) -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onOpenManga: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
    view: String = LibraryViewRows,
    onView: (String) -> Unit = {},
    selection: ShowSelection? = null,
    grid: Boolean = false,
    historyDao: WatchHistoryDao? = null,
    cloudLists: List<AniListMediaListEntry> = emptyList(),
    /** Anime-only shelf (offline downloads) shown under its own pill. */
    downloadsTab: (@Composable () -> Unit)? = null,
    downloadsCount: Int = 0,
    /** Hides rows the user has finished. Owns its own state when the caller does not. */
    unwatchedOnly: Boolean? = null,
    onUnwatchedOnly: (Boolean) -> Unit = {},
    onBrowse: () -> Unit = {},
    onSeeAllContinue: (() -> Unit)? = null,
    onOpenEpisode: (WatchHistoryEntity, Int) -> Unit = { entry, _ -> onOpenAnime(summaryFor(entry)) },
) {
    val palette = LocalKittyPalette.current
    val showingLog = view == LibraryViewLog
    val hidden = ContinueHidden.ids

    // The filter keeps its own state unless the caller (the Library tab, which
    // also selects every visible row) hands one down.
    var localUnwatched by rememberSaveable { mutableStateOf(false) }
    val hideFinished = unwatchedOnly ?: localUnwatched
    val setHideFinished: (Boolean) -> Unit = { next ->
        localUnwatched = next
        onUnwatchedOnly(next)
    }

    // MAL (Tenrai) fills a missing score / cover for anime rows; cached only.
    val animeCards = remember(history) { history.map { summaryFor(it) } }
    val tenrai = rememberTenraiCards(animeCards, warm = true).associateBy { it.id }
    val scores = remember(tenrai) {
        tenrai.mapNotNull { (id, anime) -> anime.shownScore?.let { id to it } }.toMap()
    }
    val freshIds = remember(cloudLists) {
        cloudLists
            .filter {
                libraryHasNewEpisode(
                    progress = it.progress,
                    nextAiringEpisode = it.media.nextAiring?.episode,
                    status = it.media.status,
                    total = it.media.episodes?.takeIf { count -> count > 0 },
                )
            }
            .map { it.media.id }
            .toSet()
    }
    val airingIds = remember(cloudLists) {
        cloudLists
            .filter { it.media.status.equals("RELEASING", ignoreCase = true) }
            .map { it.media.id }
            .toSet()
    }
    val rows = remember(history, manga, kind, query, sort, scores, freshIds, airingIds, hideFinished) {
        unifiedLibraryRows(history, manga, kind, query, sort, scores, freshIds, airingIds, hideFinished)
    }
    val continueRows = remember(history, manga, kind, query, hidden) {
        unifiedContinueRows(history, manga, kind, query, hidden)
    }

    fun open(entry: LibraryEntry) {
        when (entry) {
            is LibraryEntry.Anime -> onOpenAnime(tenrai[entry.entry.anilistId] ?: summaryFor(entry.entry))
            is LibraryEntry.Manga -> onOpenManga(entry.row.toSummary())
        }
    }

    // Only anime rows take part in a select session: the bulk actions are
    // watch / list-status actions and have nothing to say about a chapter.
    fun tap(entry: LibraryEntry) {
        val active = selection
        if (active != null && active.active && entry is LibraryEntry.Anime) {
            active.onToggle(entry.entry.anilistId)
        } else {
            open(entry)
        }
    }

    fun hold(entry: LibraryEntry) {
        val active = selection ?: return
        if (entry is LibraryEntry.Anime) active.onStart(entry.entry.anilistId)
    }

    fun fact(entry: LibraryEntry): String {
        if (kind != LibraryKindAll) return entry.factLine
        val label = if (entry.kind == LibraryKind.MANGA) "Manga" else "Anime"
        return "$label · ${entry.factLine}"
    }

    fun fresh(entry: LibraryEntry): Boolean =
        (entry as? LibraryEntry.Anime)?.let { it.entry.anilistId in freshIds } ?: false

    fun score(entry: LibraryEntry): Int? =
        (entry as? LibraryEntry.Anime)?.let { tenrai[it.entry.anilistId]?.shownScore }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = LibraryGutter),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LibraryTabPill(
                label = "Library",
                selected = !showingLog,
                onClick = { onView(LibraryViewRows) },
            )
            LibraryTabPill(
                label = "History",
                selected = showingLog,
                onClick = { onView(LibraryViewLog) },
            )
        }

        if (showingLog) {
            UnifiedHistoryLog(
                history = history,
                manga = manga,
                historyDao = historyDao,
                onOpenEpisode = onOpenEpisode,
                onOpenManga = onOpenManga,
            )
            return@Column
        }

        if (kind != LibraryKindDownloads && continueRows.isNotEmpty()) {
            LibraryResumeCard(continueRows.first(), onOpen = { tap(continueRows.first()) })
            if (continueRows.size > 1) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LibraryGutter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ALSO IN PROGRESS", style = KittyType.label, color = palette.muted)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        "${continueRows.size - 1}",
                        color = palette.muted,
                        style = KittyType.meta,
                    )
                    if (onSeeAllContinue != null) {
                        Text(
                            "See all",
                            color = palette.muted,
                            style = KittyType.meta,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .spacePress(onSeeAllContinue),
                        )
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = LibraryGutter),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(
                        items = continueRows.drop(1).take(12),
                        key = { it.key },
                        contentType = { "unified-continue" },
                    ) { entry ->
                        SpacePoster(
                            title = entry.title,
                            imageUrl = entry.coverUrl,
                            subtitle = fact(entry),
                            progress = entry.progress,
                            onClick = { tap(entry) },
                            wide = true,
                            selected = (entry as? LibraryEntry.Anime)
                                ?.let { selection?.ids?.contains(it.entry.anilistId) == true } == true,
                            selecting = selection?.active == true,
                            onLongClick = { hold(entry) },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = LibraryGutter),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val kinds = buildList {
                add(LibraryKindAll to "All")
                add(LibraryKindAnime to if (history.isNotEmpty()) "Anime · ${history.size}" else "Anime")
                add(LibraryKindManga to if (manga.isNotEmpty()) "Manga · ${manga.size}" else "Manga")
                if (downloadsTab != null) {
                    add(
                        LibraryKindDownloads to if (downloadsCount > 0) {
                            "Downloads · $downloadsCount"
                        } else {
                            "Downloads"
                        },
                    )
                }
            }
            kinds.forEach { (key, label) ->
                LibraryTabPill(label = label, selected = kind == key, onClick = { onKind(key) })
            }
            if (kind != LibraryKindDownloads) {
                LibraryTabPill(
                    label = "Unwatched only",
                    selected = hideFinished,
                    onClick = { setHideFinished(!hideFinished) },
                )
            }
        }

        LibraryFilterField(
            query = query,
            onQuery = onQuery,
            placeholder = "Search your library",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = LibraryGutter),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            UnifiedLibrarySorts.forEach { (key, label) ->
                LibraryTabPill(label = label, selected = sort == key, onClick = { onSort(key) })
            }
        }

        if (kind == LibraryKindDownloads && downloadsTab != null) {
            downloadsTab()
            return@Column
        }

        if (rows.isEmpty()) {
            LibraryEmptyCard(
                title = when {
                    query.isNotBlank() -> "No titles match \"${query.trim()}\""
                    hideFinished -> "Nothing left to watch"
                    kind == LibraryKindAnime -> "No anime in the library yet"
                    kind == LibraryKindManga -> "No manga in the library yet"
                    else -> "Nothing in the library yet"
                },
                body = when {
                    query.isNotBlank() -> null
                    hideFinished -> "Every row here is finished. Turn Unwatched only off to see them."
                    kind == LibraryKindAnime -> "Watch an episode and the show lands here."
                    kind == LibraryKindManga -> "Open a chapter and it shows up here, right where you stopped."
                    else -> "Anime you watch and manga you read share this shelf."
                },
                actionLabel = if (query.isBlank() && !hideFinished) "Browse seasonal" else null,
                onAction = onBrowse,
            )
            return@Column
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // The phone list and poster grid on every width: 3 posters across on
            // a phone, 5 on a tablet. Long lists reveal 60 at a time.
            val columns = if (maxWidth >= 700.dp) 5 else 3
            val gap = if (columns > 3) 10.dp else 8.dp
            val cell = (maxWidth - LibraryGutter * 2 - gap * (columns - 1)) / columns
            var shown by remember(kind, rows.size) { mutableStateOf(60) }
            if (grid) {
                Column(
                    modifier = Modifier.padding(horizontal = LibraryGutter),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows.take(shown).chunked(columns).forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            line.forEach { entry ->
                                SpacePoster(
                                    title = entry.title,
                                    imageUrl = entry.coverUrl,
                                    subtitle = fact(entry),
                                    progress = entry.progress,
                                    onClick = { tap(entry) },
                                    selected = (entry as? LibraryEntry.Anime)
                                        ?.let { selection?.ids?.contains(it.entry.anilistId) == true } == true,
                                    selecting = selection?.active == true,
                                    onLongClick = { hold(entry) },
                                    widthOverride = cell,
                                    heightOverride = cell * 1.42f,
                                )
                            }
                            repeat(columns - line.size) { Spacer(Modifier.width(cell)) }
                        }
                    }
                    LibraryShowMore(total = rows.size, shown = shown) { shown += 60 }
                }
            } else {
                // UI v3 library list: one #101010 row per title on a #1F1F1F
                // edge, 11dp apart.
                Column(
                    modifier = Modifier.padding(horizontal = LibraryGutter),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    rows.take(shown).forEach { entry ->
                        key(entry.key) {
                            LibraryListRow(
                                title = entry.title,
                                imageUrl = entry.coverUrl,
                                subtitle = fact(entry),
                                progress = entry.progress,
                                score = score(entry),
                                selected = (entry as? LibraryEntry.Anime)
                                    ?.let { selection?.ids?.contains(it.entry.anilistId) == true } == true,
                                onClick = { tap(entry) },
                                onLongClick = { hold(entry) },
                                fresh = fresh(entry),
                            )
                        }
                    }
                    LibraryShowMore(total = rows.size, shown = shown) { shown += 60 }
                }
            }
        }
    }
}

/** "Show 60 more · 240 in library" — long merged lists stay light. */
@Composable
private fun LibraryShowMore(total: Int, shown: Int, onMore: () -> Unit) {
    if (total <= shown) return
    Text(
        text = "Show ${minOf(60, total - shown)} more · $total in library",
        color = KittyMono.Black,
        style = KittyType.chip,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(KittyMono.White)
            .spacePress(onMore)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/**
 * The watch log and the reading log in one list, grouped by day.
 *
 * Anime lines come from the append-only `watch_event` ledger. Manga has no
 * ledger, so each series contributes one line stamped with its last read.
 */
@Composable
internal fun UnifiedHistoryLog(
    history: List<WatchHistoryEntity>,
    manga: List<MangaProgress>,
    historyDao: WatchHistoryDao?,
    onOpenEpisode: (WatchHistoryEntity, Int) -> Unit,
    onOpenManga: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    var events by remember { mutableStateOf<List<WatchEventEntity>>(emptyList()) }
    var loading by remember { mutableStateOf(historyDao != null) }
    LaunchedEffect(historyDao, history.size) {
        val dao = historyDao
        if (dao == null) {
            events = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        events = runCatchingCancellable { dao.recentEvents(400) }.getOrNull().orEmpty()
        loading = false
    }
    val historyById = remember(history) { history.associateBy { it.anilistId } }
    val rows = remember(events, historyById, manga) { mergedHistory(events, historyById, manga) }
    if (rows.isEmpty()) {
        LibraryEmptyCard(
            title = if (loading) "Reading your log…" else "No history yet",
            body = if (loading) {
                "Recent episodes and chapters will appear here."
            } else {
                "Finish an episode or read a chapter and it lands here with the date and time."
            },
            modifier = modifier,
        )
        return
    }
    val grouped = remember(rows) { rows.groupBy { historyDayLabel(it.atEpochMs) } }
    Column(
        modifier = modifier.padding(horizontal = LibraryGutter),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        grouped.forEach { (day, dayRows) ->
            Text(
                text = day,
                color = KittyMono.Ash,
                style = KittyType.label,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
            )
            dayRows.forEach { row ->
                key(row.key) {
                    UnifiedHistoryRow(
                        row = row,
                        onClick = {
                            val anime = row.anime
                            val progress = row.manga
                            when {
                                anime != null -> onOpenEpisode(anime, row.episode)
                                progress != null -> onOpenManga(progress.toSummary())
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedHistoryRow(row: LibraryHistoryEntry, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(KittyMono.Carbon),
        ) {
            KittyImage(
                url = row.coverUrl,
                contentDescription = null,
                widthPx = 180,
                heightPx = 270,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                color = KittyMono.White,
                style = KittyType.cardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.label,
                color = KittyMono.Silver,
                style = KittyType.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(historyTimeLabel(row.atEpochMs))
                    if (row.minutes > 0) {
                        append(" · ")
                        append("${row.minutes} min")
                    }
                },
                color = KittyMono.Ash,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
            )
        }
        Text(
            text = if (row.kind == LibraryKind.MANGA) "MANGA" else "ANIME",
            color = KittyMono.Ash,
            style = KittyType.label,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun LibraryResumeCard(entry: LibraryEntry, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LibraryGutter)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = entry.coverUrl,
            contentDescription = null,
            widthPx = 320,
            heightPx = 180,
            modifier = Modifier
                .width(112.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp)),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text("Resume", style = KittyType.label, color = KittyMono.Ash)
            Text(
                entry.title,
                color = KittyMono.White,
                style = KittyType.button,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                entry.factLine,
                color = KittyMono.Silver,
                style = KittyType.meta,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(KittyMono.Line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(entry.progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(Color.White),
                )
            }
        }
    }
}
