// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import site.anikitty.app.ui.icons.FluentuiSystemIconsStarFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.sharedPoster
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.episodeCountLabel
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.touchFromCatalog
import site.anikitty.app.data.tenrai.TenraiSearchStore
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import kotlin.math.roundToInt

private val SearchGenres = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror",
    "Mahou Shoujo", "Mecha", "Music", "Mystery", "Psychological", "Romance",
    "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
)

private val SearchTags = listOf(
    "Isekai", "School", "Reincarnation", "Magic", "Military", "Historical",
    "Martial Arts", "Super Power", "Time Travel", "Survival", "Cyberpunk",
    "Coming of Age", "Ensemble Cast", "Tragedy", "Vampire", "Demons",
    "Space", "Video Game", "Post-Apocalyptic",
)

private data class SearchPick(
    val format: String? = null,
    val status: String? = null,
    val country: String? = null,
    val season: String? = null,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val episodesFrom: Int? = null,
    val episodesTo: Int? = null,
    val durationFrom: Int? = null,
    val durationTo: Int? = null,
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val sort: String = "POPULARITY_DESC",
) {
    fun on(): Boolean =
        format != null || status != null || country != null || season != null ||
            yearFrom != null || yearTo != null || episodesFrom != null || episodesTo != null ||
            durationFrom != null || durationTo != null || genres.isNotEmpty() || tags.isNotEmpty() ||
            sort != "POPULARITY_DESC"
}

private data class ActiveSearchChip(val label: String, val clear: () -> Unit)

private data class QuickBrowse(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val pick: SearchPick,
)

/** Quick browse chips on the empty search page. */
private val SearchQuickBrowse = listOf(
    QuickBrowse("Trending", Icons.AutoMirrored.Outlined.TrendingUp, SearchPick(sort = "TRENDING_DESC")),
    QuickBrowse("Top rated", Icons.Outlined.StarOutline, SearchPick(sort = "SCORE_DESC")),
    QuickBrowse("Airing now", Icons.Outlined.LiveTv, SearchPick(status = "RELEASING")),
    QuickBrowse("Movies", Icons.Outlined.Movie, SearchPick(format = "MOVIE")),
    QuickBrowse("Action", Icons.Outlined.Bolt, SearchPick(genres = setOf("Action"))),
    QuickBrowse("Romance", Icons.Outlined.FavoriteBorder, SearchPick(genres = setOf("Romance"))),
    QuickBrowse("Comedy", Icons.Outlined.SentimentSatisfied, SearchPick(genres = setOf("Comedy"))),
)

internal const val SEARCH_RECENTS_PREFS = "anikitty_search"
internal const val SEARCH_RECENTS_KEY = "recent"
private const val SEARCH_RECENT_SEPARATOR = "\u001f"

internal fun decodeSearchRecents(raw: String): List<String> =
    raw.split(SEARCH_RECENT_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }

internal fun encodeSearchRecents(queries: List<String>): String =
    queries.joinToString(SEARCH_RECENT_SEPARATOR)

/** Newest query first, eight at most. A short or blank query leaves the list alone. */
internal fun rememberSearchQuery(existing: List<String>, query: String): List<String> {
    val trimmed = query.trim()
    if (trimmed.length < 2) return existing
    return (listOf(trimmed) + existing.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchFeed(
    aniList: AniListClient,
    demo: Boolean = false,
    historyDao: WatchHistoryDao,
    onOpen: (AnimeSummary) -> Unit,
    requestedGenre: String? = null,
    onRequestedGenreConsumed: () -> Unit = {},
    listMarks: Map<Int, String> = emptyMap(),
    onOpenPeopleSearch: () -> Unit = {},
    onOpenCharts: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf(SearchSession.query) }
    var pick by remember { mutableStateOf(SearchPick()) }
    var asGrid by rememberSaveable { mutableStateOf(true) }
    var filtersOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf(SearchSession.restore(query)) }
    var discover by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var discoverError by remember { mutableStateOf<String?>(null) }
    var discoverTick by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var end by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val searchPrefs = remember {
        context.getSharedPreferences(SEARCH_RECENTS_PREFS, Context.MODE_PRIVATE)
    }
    var recentRaw by remember {
        mutableStateOf(searchPrefs.getString(SEARCH_RECENTS_KEY, "").orEmpty())
    }
    val recent = remember(recentRaw) { decodeSearchRecents(recentRaw) }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val gridState = rememberLazyGridState()

    fun persistRecent(next: List<String>) {
        val encoded = encodeSearchRecents(next)
        recentRaw = encoded
        searchPrefs.edit().putString(SEARCH_RECENTS_KEY, encoded).apply()
    }

    fun rememberQuery(q: String) {
        val next = rememberSearchQuery(recent, q)
        if (encodeSearchRecents(next) == recentRaw) return
        persistRecent(next)
    }

    fun runSearch(raw: String, more: Boolean = false, filters: SearchPick = pick) {
        val q = raw.trim()
        if (!more && q.length < 2 && !filters.on()) {
            searchJob?.cancel()
            items = emptyList()
            error = null
            loading = false
            page = 1
            end = false
            return
        }
        if (more && (loading || end || items.isEmpty())) return
        val nextPage = if (more) page + 1 else 1
        searchJob?.cancel()
        searchJob = scope.launch {
            try {
                if (demo) {
                    val base = if (q.length >= 2) {
                        site.anikitty.app.data.demo.DemoLibrary.search(q)
                    } else {
                        site.anikitty.app.data.demo.DemoLibrary.catalog
                    }
                    val genres = filters.genres
                    items = if (genres.isEmpty()) base else base.filter { anime -> genres.all { it in anime.genres } }
                    page = 1
                    end = true
                    error = null
                    return@launch
                }
                if (!more) delay(280)
                loading = true
                if (!more) error = null
                runCatching {
                    aniList.browse(
                        query = q,
                        format = filters.format,
                        status = filters.status,
                        season = filters.season,
                        genres = filters.genres.toList(),
                        tags = filters.tags.toList(),
                        country = filters.country,
                        yearFrom = filters.yearFrom,
                        yearTo = filters.yearTo,
                        episodesFrom = filters.episodesFrom,
                        episodesTo = filters.episodesTo,
                        durationFrom = filters.durationFrom,
                        durationTo = filters.durationTo,
                        sort = if (q.length >= 2 && filters.sort == "POPULARITY_DESC") "SEARCH_MATCH" else filters.sort,
                        page = nextPage,
                    )
                }.onSuccess { aniListFound ->
                    error = null
                    // AniList found nothing: try the MAL title (alternate/regional names) once,
                    // then resolve those MAL ids back to AniList media. Silent when Tenrai is down.
                    val found = if (!more && aniListFound.isEmpty() && q.length >= 3 && !filters.on()) {
                        runCatching {
                            val ids = TenraiSearchStore.malIds(q)
                            if (ids.isEmpty()) {
                                emptyList<AnimeSummary>()
                            } else {
                                val byMal = aniList.mediaByMalIds(ids).associateBy { it.malId }
                                ids.mapNotNull { byMal[it] }
                            }
                        }.getOrDefault(emptyList<AnimeSummary>())
                    } else {
                        aniListFound
                    }
                    items = if (more) (items + found).distinctBy { it.id } else found
                    if (!more) SearchSession.save(q, items)
                    page = nextPage
                    end = found.size < 24
                    if (q.length >= 2 && found.isNotEmpty()) rememberQuery(q)
                }.onFailure {
                    if (it is CancellationException) throw it
                    error = friendlyFailure(it.message)
                }
            } finally {
                if (isActive) loading = false
            }
        }
    }

    fun update(next: SearchPick) {
        pick = next
        runSearch(query, filters = next)
    }

    LaunchedEffect(Unit) {
        if (query.trim().length >= 2 && items.isEmpty() && !pick.on()) runSearch(query)
    }
    LaunchedEffect(discoverTick) {
        if (demo) {
            discover = site.anikitty.app.data.demo.DemoLibrary.catalog
            discoverError = null
            return@LaunchedEffect
        }
        discoverError = null
        runCatching { aniList.trending(perPage = 12) }
            .onSuccess { discover = it }
            .onFailure {
                if (it is CancellationException) throw it
                discoverError = friendlyFailure(it.message)
            }
    }
    LaunchedEffect(requestedGenre) {
        val next = requestedGenre ?: return@LaunchedEffect
        val withGenre = pick.copy(genres = pick.genres + next)
        pick = withGenre
        runSearch(query, filters = withGenre)
        onRequestedGenreConsumed()
    }
    val loadMore = remember { derivedStateOf {
        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
        last.index >= gridState.layoutInfo.totalItemsCount - 6
    } }
    LaunchedEffect(loadMore.value, items.size) {
        if (loadMore.value) runSearch(query, more = true)
    }

    val chips = activeChips(pick) { update(it) }
    val showingResults = items.isNotEmpty() || (query.trim().length >= 2 || pick.on())
    val suggestions = if (query.trim().length >= 2) items.take(6) else emptyList()
    val gridItems = if (items.isNotEmpty()) items else if (!showingResults) discover else emptyList()
    // MAL (Tenrai) fills a missing cover/score/genres from the disk cache; never a request per card.
    val shownGrid = rememberTenraiCards(gridItems, warm = true)

    val palette = LocalKittyPalette.current
    Box(modifier = Modifier.fillMaxSize().background(palette.page)) {
        LazyVerticalGrid(
            state = gridState,
            columns = if (asGrid) GridCells.Adaptive(110.dp) else GridCells.Fixed(1),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 124.dp),
            horizontalArrangement = Arrangement.spacedBy(if (asGrid) 10.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (asGrid) 14.dp else 10.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1200.dp)
                .align(Alignment.TopCenter),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.statusBarsPadding().padding(top = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Search",
                                color = palette.text,
                                fontWeight = FontWeight.Black,
                                fontSize = 30.sp,
                                letterSpacing = (-0.8).sp,
                            )
                            Text(
                                "Search by title, or narrow it down with filters.",
                                color = palette.muted,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        SpaceHeaderChrome {
                            SpaceChromeAction(
                                if (asGrid) "List" else "Grid",
                                onClick = { asGrid = !asGrid },
                            )
                            SpaceChromeAction(
                                if (chips.isNotEmpty()) "Filters · ${chips.size}" else "Filters",
                                onClick = { filtersOpen = true },
                                selected = filtersOpen || pick.on(),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            runSearch(it)
                        },
                        textStyle = TextStyle(color = palette.text, fontSize = 14.sp),
                        cursorBrush = SolidColor(palette.text),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .semantics { contentDescription = "Search titles" },
                        decorationBox = { inner ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .kittyFloatingChrome(shape = RoundedCornerShape(16.dp), elevation = 10.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.weight(1f)) {
                                    if (query.isEmpty()) {
                                        Text(
                                            "Titles, genres, specials…",
                                            color = palette.text.copy(alpha = 0.38f),
                                            fontSize = 14.sp,
                                        )
                                    }
                                    inner()
                                }
                                if (query.isNotEmpty()) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.text.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clickable {
                                                query = ""
                                                runSearch("")
                                            }
                                            .padding(10.dp),
                                    )
                                }
                            }
                        },
                    )
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SpaceChip(
                            label = "Voice actors",
                            selected = false,
                            icon = Icons.Outlined.RecordVoiceOver,
                            onClick = onOpenPeopleSearch,
                        )
                        SpaceChip(
                            label = "Charts",
                            selected = false,
                            icon = Icons.Outlined.BarChart,
                            onClick = onOpenCharts,
                        )
                    }
                    if (query.isBlank() && !pick.on()) {
                        // One tap into a ready-made browse: sort, format, status or a genre.
                        Row(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SearchQuickBrowse.forEach { quick ->
                                SpaceChip(
                                    label = quick.label,
                                    selected = false,
                                    icon = quick.icon,
                                    onClick = { update(quick.pick) },
                                )
                            }
                        }
                    }
                    if (suggestions.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        // Rows with the typed words picked out, MAL score first when cached.
                        val enriched = shownGrid.take(3).ifEmpty { suggestions.take(3) }
                        SearchTopMatches(
                            matches = enriched,
                            query = query,
                            onOpen = { anime ->
                                scope.launch { historyDao.touchFromCatalog(anime) }
                                onOpen(anime)
                            },
                        )
                    }
                    if (chips.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            chips.forEach { chip ->
                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 34.dp)
                                        .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                                        .spacePress(chip.clear)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                        .semantics { contentDescription = "Remove ${chip.label}" },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        chip.label,
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = null,
                                        tint = palette.text.copy(alpha = 0.75f),
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SearchFilterGrid(pick) { filtersOpen = true }
                    Spacer(Modifier.height(14.dp))
                }
            }

            if (loading && items.isEmpty() && showingResults) {
                items(6) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (asGrid) 170.dp else 84.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
            } else if (error != null && items.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    KittyEmptyState(
                        title = error ?: "Search failed",
                        body = "Check your connection and try again.",
                        actionLabel = "Retry",
                        onAction = { runSearch(query) },
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            } else if (showingResults && items.isEmpty() && !loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val canClear = pick.on()
                    KittyEmptyState(
                        title = "Nothing matches that yet",
                        body = "Try a shorter title, or clear the filters and browse what's trending.",
                        actionLabel = if (canClear) "Clear filters" else null,
                        onAction = if (canClear) ({ update(SearchPick()) }) else null,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            } else {
                if (showingResults && items.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Page $page",
                                    color = palette.muted,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.1.sp,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "${items.size}${if (!end) "+" else ""} results",
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "POPULARITY_DESC" to "Popular",
                                    "SCORE_DESC" to "Top score",
                                    "TRENDING_DESC" to "Trending",
                                    "START_DATE_DESC" to "Newest",
                                ).forEach { (id, label) ->
                                    SpaceChip(
                                        label = label,
                                        selected = pick.sort == id,
                                        onClick = { update(pick.copy(sort = id)) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
                if (!showingResults && recent.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Recent",
                                    color = palette.muted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.2.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                SpaceChromeAction(
                                    label = "Clear",
                                    onClick = { persistRecent(emptyList()) },
                                )
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                recent.forEach { saved ->
                                    SpaceChip(saved, selected = false) {
                                        query = saved
                                        runSearch(saved)
                                    }
                                }
                            }
                        }
                    }
                }
                if (!showingResults && discover.isEmpty() && discoverError != null && !loading) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        KittyEmptyState(
                            title = discoverError ?: "Couldn't load suggestions",
                            body = "Trending titles will show here when the catalog is reachable.",
                            actionLabel = "Retry",
                            onAction = { discoverTick++ },
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                if (!showingResults && discover.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "Trending",
                            color = palette.text,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = (-0.2).sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                        )
                    }
                }
                gridItems(shownGrid, key = { it.id }, contentType = { if (asGrid) "poster" else "row" }) { anime ->
                    val open = {
                        scope.launch { historyDao.touchFromCatalog(anime) }
                        onOpen(anime)
                    }
                    AnimatedContent(
                        targetState = asGrid,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "searchCell",
                    ) { grid ->
                        if (grid) SearchPoster(anime, listMarks[anime.id], open)
                        else SearchListRow(anime, listMarks[anime.id], open)
                    }
                }
                if (error != null && items.isNotEmpty() && !loading) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        KittyEmptyState(
                            title = error ?: "Couldn't load more",
                            body = "Your current results are still here — retry to fetch the next page.",
                            actionLabel = "Retry",
                            onAction = { runSearch(query, more = true) },
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                if (loading && items.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ShimmerBox(
                            modifier = Modifier
                                .padding(vertical = 12.dp)
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                }
            }
        }
    }

    if (filtersOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { filtersOpen = false },
            sheetState = sheetState,
            containerColor = palette.page,
            dragHandle = null,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SpaceHeaderChrome {
                    SpaceChromeAction("Filters")
                    if (pick.on()) {
                        SpaceChromeAction("Clear", onClick = { update(SearchPick()) })
                    }
                }
                FilterChoice("FORMAT", listOf("TV", "TV_SHORT", "MOVIE", "SPECIAL", "OVA", "ONA"), pick.format, ::formatLabel) {
                    update(pick.copy(format = it))
                }
                FilterChoice(
                    "STATUS",
                    listOf("RELEASING", "NOT_YET_RELEASED", "FINISHED", "CANCELLED"),
                    pick.status,
                    ::statusLabel,
                ) { update(pick.copy(status = it)) }
                FilterChoice(
                    "COUNTRY",
                    listOf("JP", "KR", "CN", "TW"),
                    pick.country,
                    { mapOf("JP" to "Japan", "KR" to "S. Korea", "CN" to "China", "TW" to "Taiwan")[it] ?: it },
                ) { update(pick.copy(country = it)) }
                FilterChoice("SEASON", listOf("WINTER", "SPRING", "SUMMER", "FALL"), pick.season, {
                    it.lowercase().replaceFirstChar { c -> c.uppercase() }
                }) { update(pick.copy(season = it)) }
                RangeBlock(
                    title = "YEARS",
                    start = (pick.yearFrom ?: 1970).toFloat(),
                    end = (pick.yearTo ?: 2026).toFloat(),
                    range = 1970f..2026f,
                    label = { a, b -> "$a - $b" },
                ) { a, b ->
                    update(pick.copy(yearFrom = a.takeIf { it > 1970 }, yearTo = b.takeIf { it < 2026 }))
                }
                RangeBlock(
                    title = "EPISODES",
                    start = (pick.episodesFrom ?: 1).toFloat(),
                    end = (pick.episodesTo ?: 100).toFloat(),
                    range = 1f..100f,
                    label = { a, b -> "$a - ${if (b >= 100) "100+" else b}" },
                ) { a, b ->
                    update(pick.copy(episodesFrom = a.takeIf { it > 1 }, episodesTo = b.takeIf { it < 100 }))
                }
                RangeBlock(
                    title = "DURATION (MINS)",
                    start = (pick.durationFrom ?: 1).toFloat(),
                    end = (pick.durationTo ?: 180).toFloat(),
                    range = 1f..180f,
                    label = { a, b -> "$a - ${if (b >= 180) "180+" else b}" },
                ) { a, b ->
                    update(pick.copy(durationFrom = a.takeIf { it > 1 }, durationTo = b.takeIf { it < 180 }))
                }
                SpaceLabel("GENRES", padded = false)
                FlowChips(SearchGenres, pick.genres) { name ->
                    val next = if (name in pick.genres) pick.genres - name else pick.genres + name
                    update(pick.copy(genres = next))
                }
                SpaceLabel("TAGS", padded = false)
                FlowChips(SearchTags, pick.tags) { name ->
                    val next = if (name in pick.tags) pick.tags - name else pick.tags + name
                    update(pick.copy(tags = next))
                }
                SpaceLabel("SORT BY", padded = false)
                FlowChips(
                    listOf("POPULARITY_DESC", "SCORE_DESC", "TRENDING_DESC", "START_DATE_DESC", "EPISODES_DESC"),
                    setOf(pick.sort),
                    label = ::sortLabel,
                ) { id -> update(pick.copy(sort = id)) }
            }
        }
    }
}

private fun activeChips(pick: SearchPick, update: (SearchPick) -> Unit): List<ActiveSearchChip> {
    val list = mutableListOf<ActiveSearchChip>()
    pick.format?.let { list += ActiveSearchChip("Format: ${formatLabel(it)}") { update(pick.copy(format = null)) } }
    pick.status?.let { list += ActiveSearchChip("Status: ${statusLabel(it)}") { update(pick.copy(status = null)) } }
    pick.country?.let { list += ActiveSearchChip("Country: $it") { update(pick.copy(country = null)) } }
    pick.season?.let {
        list += ActiveSearchChip("Season: ${it.lowercase().replaceFirstChar { c -> c.uppercase() }}") {
            update(pick.copy(season = null))
        }
    }
    if (pick.yearFrom != null || pick.yearTo != null) {
        list += ActiveSearchChip("Years: ${pick.yearFrom ?: 1970} - ${pick.yearTo ?: 2026}") {
            update(pick.copy(yearFrom = null, yearTo = null))
        }
    }
    if (pick.episodesFrom != null || pick.episodesTo != null) {
        list += ActiveSearchChip("Episodes: ${pick.episodesFrom ?: 1} - ${pick.episodesTo ?: "100+"}") {
            update(pick.copy(episodesFrom = null, episodesTo = null))
        }
    }
    if (pick.durationFrom != null || pick.durationTo != null) {
        list += ActiveSearchChip("Duration: ${pick.durationFrom ?: 1} - ${pick.durationTo ?: "180+"}") {
            update(pick.copy(durationFrom = null, durationTo = null))
        }
    }
    pick.genres.forEach { name -> list += ActiveSearchChip(name) { update(pick.copy(genres = pick.genres - name)) } }
    pick.tags.forEach { name -> list += ActiveSearchChip(name) { update(pick.copy(tags = pick.tags - name)) } }
    if (pick.sort != "POPULARITY_DESC") {
        list += ActiveSearchChip("Sort: ${sortLabel(pick.sort)}") { update(pick.copy(sort = "POPULARITY_DESC")) }
    }
    return list
}

@Composable
private fun SearchFilterGrid(
    pick: SearchPick,
    onOpen: () -> Unit,
) {
    val genres = when {
        pick.genres.isEmpty() -> "Any"
        pick.genres.size == 1 -> pick.genres.first()
        else -> "${pick.genres.size} selected"
    }
    val tags = when {
        pick.tags.isEmpty() -> "Any"
        pick.tags.size == 1 -> pick.tags.first()
        else -> "${pick.tags.size} selected"
    }
    val year = if (pick.yearFrom == null && pick.yearTo == null) {
        "Any"
    } else {
        "${pick.yearFrom ?: 1970} - ${pick.yearTo ?: 2026}"
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterDoorRow(
            listOf("Genres" to genres, "Tags" to tags),
            onOpen = onOpen,
        )
        FilterDoorRow(
            listOf(
                "Formats" to (pick.format?.let(::formatLabel) ?: "Any"),
                "Status" to (pick.status?.let(::statusLabel) ?: "Any"),
            ),
            onOpen = onOpen,
        )
        FilterDoorRow(
            listOf("Year" to year, "Sort" to sortLabel(pick.sort)),
            onOpen = onOpen,
        )
    }
}

@Composable
private fun FilterDoorRow(
    doors: List<Pair<String, String>>,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        doors.forEach { (label, value) ->
            FilterDoor(
                label = label,
                value = value,
                modifier = Modifier.weight(1f),
                onClick = onOpen,
            )
        }
    }
}

@Composable
private fun FilterDoor(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .kittyGlassRail(shape = RoundedCornerShape(12.dp), elevation = 0.dp)
            .spacePress(onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
            )
            Text(
                value,
                color = palette.muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun FilterChoice(
    title: String,
    values: List<String>,
    selected: String?,
    label: (String) -> String,
    onPick: (String?) -> Unit,
) {
    Column {
        SpaceLabel(title, padded = false)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                SpaceChip("Any", selected = selected == null) { onPick(null) }
            }
            lazyItems(values) { value ->
                SpaceChip(label(value), selected = selected == value) {
                    onPick(if (selected == value) null else value)
                }
            }
        }
    }
}

@Composable
private fun FlowChips(
    values: List<String>,
    selected: Set<String>,
    label: (String) -> String = { it },
    onToggle: (String) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        lazyItems(values) { value ->
            SpaceChip(label(value), selected = value in selected) { onToggle(value) }
        }
    }
}

@Composable
private fun RangeBlock(
    title: String,
    start: Float,
    end: Float,
    range: ClosedFloatingPointRange<Float>,
    label: (Int, Int) -> String,
    onFinish: (Int, Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var local by remember(start, end) { mutableStateOf(start..end) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SpaceLabel(title, padded = false)
            Text(
                label(local.start.roundToInt(), local.endInclusive.roundToInt()),
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        RangeSlider(
            value = local,
            onValueChange = { local = it },
            valueRange = range,
            onValueChangeFinished = { onFinish(local.start.roundToInt(), local.endInclusive.roundToInt()) },
            colors = SliderDefaults.colors(
                thumbColor = palette.text,
                activeTrackColor = palette.text,
                inactiveTrackColor = palette.hairline,
            ),
        )
    }
}

@Composable
internal fun SearchPoster(anime: AnimeSummary, badge: String?, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    val releasing = anime.status.equals("RELEASING", true)
    val artShape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .spacePress(onClick)
            .semantics {
                contentDescription = searchResultDescription(
                    anime.title,
                    anime.airedLabel(),
                    anime.format,
                    releasing,
                    badge,
                )
            },
    ) {
        KittyImage(
            url = anime.coverImageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            widthPx = 360,
            heightPx = 540,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .sharedPoster(anime.id)
                .kittyFloatingChrome(shape = artShape, elevation = 10.dp),
        )
        Spacer(Modifier.height(5.dp))
        val meta = listOfNotNull(
            anime.episodes?.takeIf { it > 0 }?.let { "$it ep" },
            anime.format?.takeIf { it.isNotBlank() }?.let(::formatLabel),
            anime.seasonYear?.toString(),
        ).joinToString("  ·  ")
        if (meta.isNotBlank()) {
            Text(
                meta,
                color = palette.text.copy(alpha = 0.52f),
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .padding(end = 5.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        if (releasing) palette.accent else palette.text.copy(alpha = 0.28f),
                    ),
            )
            Text(
                anime.title,
                color = palette.text,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.sp,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        badge?.let {
            Text(
                it,
                color = palette.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun SearchListRow(anime: AnimeSummary, badge: String?, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = shape, elevation = 10.dp)
            .spacePress(onClick)
            .semantics {
                contentDescription = searchResultDescription(
                    anime.title,
                    anime.airedLabel(),
                    anime.format,
                    anime.status.equals("RELEASING", true),
                    badge,
                )
            }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(72.dp)
                .aspectRatio(0.7f)
                .kittyFloatingChrome(shape = RoundedCornerShape(10.dp), elevation = 6.dp)
                .clearAndSetSemantics { },
        ) {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier.fillMaxSize(),
            )
            anime.scoreLabel()?.let { score ->
                ScoreBadge("★ $score", Modifier.align(Alignment.BottomStart).padding(4.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                anime.title,
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
            val meta = listOfNotNull(
                formatLabel(anime.format ?: ""),
                anime.seasonYear?.toString(),
                anime.episodes?.let(::episodeCountLabel),
            )
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    color = palette.text.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            if (anime.genres.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    anime.genres.take(3).joinToString("  ·  "),
                    color = palette.text.copy(alpha = 0.45f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            badge?.let {
                Text(
                    it,
                    color = palette.text,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .clearAndSetSemantics { },
                )
            }
        }
    }
}

@Composable
private fun ScoreBadge(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(FluentuiSystemIconsStarFilled, contentDescription = "Score", tint = Color.White, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(2.dp))
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

private fun formatLabel(fmt: String) = mediaFormatLabel(fmt) ?: fmt

internal fun searchResultDescription(
    title: String,
    aired: String?,
    format: String?,
    releasing: Boolean,
    badge: String?,
): String = buildString {
    append(title.trim())
    aired?.takeIf { it.isNotBlank() }?.let { append(". $it") }
    mediaFormatLabel(format)?.let { append(". $it") }
    if (releasing) append(". Releasing")
    badge?.takeIf { it.isNotBlank() }?.let { append(". $it") }
}

private fun statusLabel(stat: String) = when (stat) {
    "NOT_YET_RELEASED" -> "Not released"
    "RELEASING" -> "Releasing"
    "FINISHED" -> "Finished"
    "CANCELLED" -> "Canceled"
    else -> stat
}

private fun sortLabel(id: String) = when (id) {
    "SCORE_DESC" -> "Score"
    "TRENDING_DESC" -> "Trending"
    "START_DATE_DESC" -> "Date"
    "EPISODES_DESC" -> "Episodes"
    else -> "Popular"
}
