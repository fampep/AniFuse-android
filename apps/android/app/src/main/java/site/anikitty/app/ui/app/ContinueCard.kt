// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.data.local.ContinueHidden
import site.anikitty.app.data.local.WatchEventEntity
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.local.continueCue
import site.anikitty.app.data.local.continueQueue
import site.anikitty.app.data.manga.MangaProgress
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.tmdb.EpisodeFrame
import site.anikitty.app.data.tmdb.TmdbCatalog
import site.anikitty.app.data.tmdb.transparentLogo
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittyMenu
import site.anikitty.app.ui.components.KittyMenuEntry
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.theme.KittyAtmosphere
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import androidx.compose.ui.platform.LocalView
import site.anikitty.app.data.net.runCatchingCancellable

private val ContinueCardWidthPhone = 196.dp

@Composable
fun ContinueWatchRow(
    entries: List<WatchHistoryEntity>,
    onOpen: (WatchHistoryEntity, Int) -> Unit,
    onRemove: (WatchHistoryEntity) -> Unit,
    onMarkWatched: (WatchHistoryEntity, Int) -> Unit,
    onOpenTitle: (WatchHistoryEntity) -> Unit = { entry -> onOpen(entry, entry.episode) },
    releasedEpisodes: Map<Int, Int> = emptyMap(),
) {
    if (entries.isEmpty()) return
    val homeAdaptive = LocalHomeAdaptive.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        items(entries.distinctBy { it.anilistId }, key = { it.anilistId }, contentType = { "continue" }) { entry ->
            ContinueWatchCard(
                entry = entry,
                cardWidth = homeAdaptive.continueWidth,
                releasedEpisodes = releasedEpisodes[entry.anilistId],
                onOpen = { episode -> onOpen(entry, episode) },
                onOpenTitle = { onOpenTitle(entry) },
                onRemove = { onRemove(entry) },
                onMarkWatched = { episode -> onMarkWatched(entry, episode) },
            )
        }
    }
}

@Composable
fun ContinueSkeletonRow() {
    // Same width, gap and 16:10 still as the real Continue card.
    val homeAdaptive = LocalHomeAdaptive.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        userScrollEnabled = false,
    ) {
        items(3) {
            Column(modifier = Modifier.width(homeAdaptive.continueWidth)) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(KittyRadius.xs)),
                )
                Spacer(modifier = Modifier.height(KittySpace.sm))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(KittyRadius.sm)),
                )
                Spacer(modifier = Modifier.height(6.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(KittyRadius.sm)),
                )
            }
        }
    }
}

@Composable
fun ContinueAllPage(
    history: List<WatchHistoryEntity>,
    onBack: () -> Unit,
    onOpen: (WatchHistoryEntity, Int) -> Unit,
    onRemove: (WatchHistoryEntity) -> Unit,
    onMarkWatched: (WatchHistoryEntity, Int) -> Unit,
    onOpenTitle: (WatchHistoryEntity) -> Unit = { entry -> onOpen(entry, entry.episode) },
    releasedEpisodes: Map<Int, Int> = emptyMap(),
    historyDao: WatchHistoryDao? = null,
    initialTab: String = "progress",
    /** Manga rows (18+ already filtered out) folded into the History tab. */
    mangaProgress: List<MangaProgress> = emptyList(),
    onOpenManga: (MangaSummary) -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val hidden = ContinueHidden.ids
    val queue = remember(history, hidden, releasedEpisodes) {
        continueQueue(history, hidden, releasedEpisodes)
    }
    val historyById = remember(history) { history.associateBy { it.anilistId } }
    var tab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var events by remember { mutableStateOf<List<WatchEventEntity>>(emptyList()) }
    var eventsLoading by remember { mutableStateOf(false) }
    LaunchedEffect(tab, history.size) {
        if (tab != "history") return@LaunchedEffect
        eventsLoading = true
        events = runCatchingCancellable { historyDao?.recentEvents(400) }.getOrNull().orEmpty()
        eventsLoading = false
    }
    val showingHistory = tab == "history"
    val historyRows = remember(events, historyById) {
        events.mapNotNull { event ->
            historyById[event.anilistId]?.let { entry -> entry to event }
        }.distinctBy { (entry, event) -> entry.anilistId to event.episode }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        KittyAtmosphere()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            SpacePageHeader(
                title = if (showingHistory) "History" else "Continue",
                subtitle = when {
                    showingHistory && historyRows.isEmpty() -> "No finished episodes yet"
                    showingHistory -> "Every episode you finished"
                    queue.isEmpty() -> "Nothing in progress"
                    else -> "Most recent first"
                },
                onBack = onBack,
                eyebrow = if (showingHistory) "WATCH LOG" else "QUEUE",
                trailing = {
                    val count = if (showingHistory) historyRows.size else queue.size
                    if (count > 0) {
                        Text(
                            "$count",
                            color = palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 12.dp)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                },
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpaceChip(
                    label = "In progress",
                    selected = !showingHistory,
                    onClick = { tab = "progress" },
                )
                SpaceChip(
                    label = "History",
                    selected = showingHistory,
                    onClick = { tab = "history" },
                )
            }
            if (showingHistory) {
                if (mangaProgress.isNotEmpty()) {
                    // One log for both halves: the watch ledger plus the manga
                    // rows, newest first. Manga has no ledger, so each series
                    // is one line stamped with its last read.
                    UnifiedHistoryLog(
                        history = history,
                        manga = mangaProgress,
                        historyDao = historyDao,
                        onOpenEpisode = { entry, episode -> onOpen(entry, episode) },
                        onOpenManga = onOpenManga,
                    )
                } else {
                    WatchHistoryLog(
                        rows = historyRows,
                        loading = eventsLoading,
                        onOpen = onOpen,
                    )
                }
            } else if (queue.isEmpty()) {
                KittyEmptyState(
                    title = "Nothing in progress",
                    body = "Start an episode and it lands here. Finished series stay off this list.",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            } else {
                val homeAdaptive = rememberHomeAdaptive()
                ProvideHomeAdaptive(homeAdaptive.maxWidth) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(homeAdaptive.continueColumns),
                        contentPadding = PaddingValues(
                            start = homeAdaptive.gutter,
                            end = homeAdaptive.gutter,
                            bottom = 120.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                        verticalArrangement = Arrangement.spacedBy(KittySpace.md),
                    ) {
                        items(queue.distinctBy { it.anilistId }, key = { it.anilistId }) { entry ->
                            ContinueWatchCard(
                                entry = entry,
                                fillWidth = true,
                                releasedEpisodes = releasedEpisodes[entry.anilistId],
                                onOpen = { episode -> onOpen(entry, episode) },
                                onOpenTitle = { onOpenTitle(entry) },
                                onRemove = { onRemove(entry) },
                                onMarkWatched = { episode -> onMarkWatched(entry, episode) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchHistoryLog(
    rows: List<Pair<WatchHistoryEntity, WatchEventEntity>>,
    loading: Boolean,
    onOpen: (WatchHistoryEntity, Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    if (rows.isEmpty()) {
        KittyEmptyState(
            title = if (loading) "Reading your log…" else "No history yet",
            body = if (loading) {
                "Recent episodes will appear here."
            } else {
                "Finish an episode and it lands here with the date and time."
            },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
        )
        return
    }
    val grouped = remember(rows) { rows.groupBy { historyDayLabel(it.second.watchedAtEpochMs) } }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        grouped.forEach { (day, dayRows) ->
            item(key = "day-$day") {
                Text(
                    day,
                    color = palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
            }
            items(dayRows.distinctBy { "event-${it.second.id}" }, key = { "event-${it.second.id}" }) { (entry, event) ->
                HistoryRow(
                    entry = entry,
                    event = event,
                    onClick = { onOpen(entry, event.episode) },
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: WatchHistoryEntity,
    event: WatchEventEntity,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.text.copy(alpha = 0.045f))
            .spacePress(onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            KittyImage(
                url = entry.coverImageUrl,
                contentDescription = null,
                widthPx = 180,
                heightPx = 270,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.title,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Episode ${event.episode}",
                color = palette.muted,
                fontSize = 11.sp,
                maxLines = 1,
            )
            Text(
                buildString {
                    append(historyTimeLabel(event.watchedAtEpochMs))
                    if (event.minutes > 0) {
                        append(" · ")
                        append("${event.minutes} min")
                    }
                },
                color = palette.faint,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = "Play episode ${event.episode}",
            tint = palette.accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

internal fun historyDayLabel(epochMs: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val date = java.time.Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
    val today = java.time.LocalDate.now(zone)
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
    }
}

internal fun historyTimeLabel(epochMs: Long): String =
    java.time.Instant.ofEpochMilli(epochMs)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalTime()
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueWatchCard(
    entry: WatchHistoryEntity,
    fillWidth: Boolean = false,
    showWithoutCue: Boolean = false,
    releasedEpisodes: Int? = null,
    cardWidth: androidx.compose.ui.unit.Dp = ContinueCardWidthPhone,
    onOpen: (Int) -> Unit,
    onOpenTitle: () -> Unit = { onOpen(entry.episode.coerceAtLeast(1)) },
    onRemove: (() -> Unit)? = null,
    onMarkWatched: ((Int) -> Unit)? = null,
    /** When set, the card joins a multi-select session instead of opening. */
    onToggleSelect: (() -> Unit)? = null,
    selected: Boolean = false,
) {
    val cue = continueCue(entry, releasedEpisodes)
    if (cue == null && !showWithoutCue) return
    val shown = cue ?: libraryCue(entry)
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val view = LocalView.current
    val shape = RoundedCornerShape(24.dp)
    var frame by remember(entry.anilistId, shown.episode) { mutableStateOf<EpisodeFrame?>(null) }
    var menu by remember(entry.anilistId) { mutableStateOf(false) }
    LaunchedEffect(entry.anilistId, shown.episode) {
        frame = runCatchingCancellable {
            withContext(Dispatchers.IO) {
                TmdbCatalog.shared(context).episodeFrame(entry.anilistId, shown.episode)
            }
        }.getOrNull()
    }
    val image = frame?.stillUrl ?: frame?.thumbUrl ?: frame?.backdropUrl ?: entry.coverImageUrl
    val season = frame?.season
    val percent = if (shown.progress > 0f) (shown.progress * 100).toInt() else null
    val epLabel = season?.takeIf { it > 0 }?.let { "S$it · Episode ${shown.episode}" }
        ?: "Episode ${shown.episode}"
    val line = buildString {
        append(epLabel)
        if (percent != null) {
            append(" · ")
            append("$percent%")
        }
    }
    val episodeLine = buildAnnotatedString {
        append(epLabel)
        if (percent != null) {
            append(" · ")
            withStyle(androidx.compose.ui.text.SpanStyle(color = site.anikitty.app.ui.theme.KittyGreen)) {
                append("$percent%")
            }
        }
    }
    val time = when {
        shown.minutesLeft != null -> "${shown.minutesLeft}m left"
        shown.next -> "Up next"
        shown.progress > 0f -> "Resume"
        else -> null
    }
    val entries = buildList {
        if (onRemove != null) add(KittyMenuEntry("Remove from row", onRemove))
        if (onMarkWatched != null) add(KittyMenuEntry("Mark watched") { onMarkWatched(shown.episode) })
        add(KittyMenuEntry("Go to title") { onOpenTitle() })
    }
    // UI v3 card: #101010 with a #292929 hairline and a 12dp radius; a 16:9
    // still with the EP chip on it, then the title, "12m left" and the green
    // progress line inside the body. Springs on press.
    val cardShape = RoundedCornerShape(12.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduced) site.anikitty.app.ui.theme.KittyMotion.pressScale else 1f,
        animationSpec = site.anikitty.app.ui.theme.KittySpring.press(),
        label = "continuePress",
    )
    Column(
        modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(cardWidth))
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(cardShape)
            .background(site.anikitty.app.ui.theme.KittySurfaces.card)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Color.White else site.anikitty.app.ui.theme.KittySurfaces.hairline,
                cardShape,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    val toggle = onToggleSelect
                    if (toggle != null) {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        toggle()
                    } else {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        onOpen(shown.episode)
                    }
                },
                onLongClick = {
                    val toggle = onToggleSelect
                    if (toggle != null) {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        toggle()
                    } else {
                        menu = true
                    }
                },
            )
            .semantics {
                contentDescription = continueCardDescription(entry.title, line, time)
                if (selected) stateDescription = "Selected"
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
        ) {
            if (image.isNullOrBlank()) {
                // Still missing: a flat plate with the EP mark, not a stuck shimmer.
                Text(
                    "EP ${shown.episode}",
                    color = Color(0xFF707070),
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    letterSpacing = 1.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                KittyImage(
                    url = image,
                    contentDescription = null,
                    widthPx = 480,
                    heightPx = 270,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // UI v3: the episode rides on the still as a dark 9.5/650 chip.
            AnimatedContent(
                targetState = shown.episode,
                transitionSpec = { site.anikitty.app.ui.theme.KittyTransition.swap(reduced) },
                label = "continueEpBadge",
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 6.dp),
            ) { ep ->
                Text(
                    season?.takeIf { it > 0 }?.let { "S$it · EP $ep" } ?: "EP $ep",
                    color = Color(0xFFDCDCDC),
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight(650),
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF080808).copy(alpha = 0.8f))
                        .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clearAndSetSemantics { },
                )
            }
            // Actions stay on long-press; the preview shows no overflow button.
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                KittyMenu(expanded = menu, onDismiss = { menu = false }, entries = entries)
            }
        }
        Column(modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 7.dp, bottom = 9.dp)) {
            Text(
                entry.title,
                color = palette.text,
                style = site.anikitty.app.ui.theme.KittyType.cardTitle,
                maxLines = 2,
                // Two lines always, so cards in the row share one height.
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
            if (time != null) {
                Text(
                    time,
                    // "Up next" is an active state, so it takes the muted green.
                    color = if (shown.next && shown.minutesLeft == null) {
                        site.anikitty.app.ui.theme.KittyGreen
                    } else {
                        palette.faint
                    },
                    style = site.anikitty.app.ui.theme.KittyType.meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp).clearAndSetSemantics { },
                )
            }
            // v3 keeps the progress line inside the body, under the fact line.
            StageProgressBar(
                fraction = shown.progress,
                barHeight = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}

private fun libraryCue(entry: WatchHistoryEntity): site.anikitty.app.data.local.ContinueCue {
    val progress = if (entry.durationMs > 0L) {
        (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    return site.anikitty.app.data.local.ContinueCue(
        episode = entry.episode.coerceAtLeast(1),
        next = false,
        progress = progress,
        minutesLeft = site.anikitty.app.data.minutesLeft(entry.positionMs, entry.durationMs),
    )
}

internal fun continueCardDescription(title: String, line: String, time: String?): String =
    listOf(title.trim(), line.trim(), time?.trim().orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(". ")
