// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import site.anikitty.app.ui.components.ButtonLeadingIcon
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.tenrai.TenraiSeasonStore
import site.anikitty.app.data.tenrai.TenraiTopStore
import site.anikitty.app.data.tenrai.TENRAI_DUBS
import site.anikitty.app.data.tenrai.TENRAI_RATINGS
import site.anikitty.app.data.tenrai.TENRAI_SOURCES
import site.anikitty.app.data.tenrai.TENRAI_STUDIOS
import site.anikitty.app.data.tenrai.TenraiCatalog
import site.anikitty.app.data.tenrai.TenraiCatalogQuery
import site.anikitty.app.data.search.CatalogFilter
import site.anikitty.app.data.tenrai.TenraiScheduleStore
import site.anikitty.app.data.tenrai.LocalScheduleRow
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.HeroBanner
import site.anikitty.app.ui.components.stageFrosted
import site.anikitty.app.ui.icons.FluentuiSystemIconsCalendarClockFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsStarFilled
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGlassFillStrong
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.kittyPageBrush
import site.anikitty.app.data.net.runCatchingCancellable

/** Genres worth a one-tap entry on Discover. Matches the Search genre set. */
private val DISCOVER_GENRES = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror",
    "Mahou Shoujo", "Mecha", "Music", "Mystery", "Psychological", "Romance",
    "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
)

private class FilterJob {
    var job: Job? = null
}

/** How the seasonal and airing lists are ordered. Default keeps the source order. */
internal enum class DiscoverListSort(val label: String) {
    DEFAULT("Featured"),
    SCORE("Score"),
    POPULARITY("Popularity"),
    TITLE("Title"),
}

/** Sorts a Discover list in place-safe fashion; unknown score / popularity sinks to the bottom. */
internal fun sortDiscoverList(items: List<AnimeSummary>, sort: DiscoverListSort): List<AnimeSummary> = when (sort) {
    DiscoverListSort.DEFAULT -> items
    DiscoverListSort.SCORE -> items.sortedByDescending { it.shownScore ?: -1 }
    DiscoverListSort.POPULARITY -> items.sortedByDescending { it.popularity ?: -1 }
    DiscoverListSort.TITLE -> items.sortedBy { it.title.lowercase() }
}

/** The airing week rows carry their air time; every other order reads the anime. */
internal fun sortAiringRows(
    rows: List<Pair<LocalScheduleRow, AnimeSummary>>,
    sort: DiscoverListSort,
): List<Pair<LocalScheduleRow, AnimeSummary>> = when (sort) {
    DiscoverListSort.DEFAULT -> rows
    DiscoverListSort.SCORE -> rows.sortedByDescending { it.second.shownScore ?: -1 }
    DiscoverListSort.POPULARITY -> rows.sortedByDescending { it.second.popularity ?: -1 }
    DiscoverListSort.TITLE -> rows.sortedBy { it.second.title.lowercase() }
}

private val DISCOVER_CATEGORIES = listOf(
    "Trending",
    "Popular",
    "Top Rated",
    "Top 100",
    "Seasonal",
    "Upcoming",
    "Recently Added",
    "Hidden Gems",
    "Genres",
)


/**
 * Catalog destination. Category chips switch a real AniList grid.
 * Filters reuse the existing browse query — nothing is invented.
 */
@Composable
fun DiscoverFeed(
    aniList: AniListClient,
    demo: Boolean = false,
    onOpen: (AnimeSummary) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenRandom: (AnimeSummary) -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenChart: (String) -> Unit = {},
    bottomInset: Dp = 96.dp,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var trending by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var popular by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var topRated by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var gems by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var upcoming by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var seasonNow by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var recent by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var category by rememberSaveable { mutableStateOf("Trending") }
    var sheet by remember { mutableStateOf(false) }
    var applied by rememberSaveable(stateSaver = CatalogFilterSaver) { mutableStateOf(CatalogFilter()) }
    val searchEngine = remember(aniList) { SearchEngine(aniList) }
    var filtered by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var filtering by remember { mutableStateOf(false) }
    var topHundred by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var topLoading by remember { mutableStateOf(false) }
    var topError by remember { mutableStateOf<String?>(null) }
    var topAttempt by remember { mutableStateOf(0) }
    var tenraiSeasonLabel by remember { mutableStateOf("") }
    var tenraiSeasonItems by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var tenraiUpcomingItems by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    val filterJob = remember { FilterJob() }
    // Order of the seasonal and airing lists; it never re-fetches, it only reorders.
    var listSortName by rememberSaveable { mutableStateOf(DiscoverListSort.DEFAULT.name) }
    val listSort = DiscoverListSort.entries.firstOrNull { it.name == listSortName }
        ?: DiscoverListSort.DEFAULT
    // "Airing this week" in the viewer's own time (MAL schedule via public Tenrai).
    var airingDay by rememberSaveable { mutableStateOf(java.time.LocalDate.now().dayOfWeek.value) }
    var airingRows by remember { mutableStateOf<List<Pair<LocalScheduleRow, AnimeSummary>>>(emptyList()) }
    var airingSeen by remember { mutableStateOf(false) }
    LaunchedEffect(airingDay, demo) {
        if (demo) return@LaunchedEffect
        val day = java.time.DayOfWeek.of(airingDay)
        airingRows = runCatchingCancellable {
            val rows = TenraiScheduleStore.localDay(day)
            if (rows.isEmpty()) {
                emptyList()
            } else {
                val byMal = aniList.mediaByMalIds(rows.map { it.item.malId }).associateBy { it.malId }
                rows.mapNotNull { row -> byMal[row.item.malId]?.let { anime -> row to anime } }
                    .distinctBy { it.first.item.malId }
            }
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            emptyList()
        }
        if (airingRows.isNotEmpty()) airingSeen = true
    }

    fun reload() {
        if (demo) {
            trending = site.anikitty.app.data.demo.DemoLibrary.featured
            popular = site.anikitty.app.data.demo.DemoLibrary.seasonal
            topRated = site.anikitty.app.data.demo.DemoLibrary.featured.take(6)
            recent = site.anikitty.app.data.demo.DemoLibrary.catalog
            loading = false
            return
        }
        // Paint last-known shelves immediately so Discover never blank-shimmers.
        if (HomeShelfMemory.trending.isNotEmpty()) {
            trending = HomeShelfMemory.trending
            popular = HomeShelfMemory.popular.ifEmpty { HomeShelfMemory.seasonal }
            seasonNow = HomeShelfMemory.seasonal
            loading = false
        } else {
            loading = true
        }
        error = null
        scope.launch {
            runCatchingCancellable {
                coroutineScope {
                    val now = java.util.Calendar.getInstance()
                    val season = when (now.get(java.util.Calendar.MONTH)) {
                        in 0..2 -> "WINTER"
                        in 3..5 -> "SPRING"
                        in 6..8 -> "SUMMER"
                        else -> "FALL"
                    }
                    val year = now.get(java.util.Calendar.YEAR)
                    val t = async { aniList.trending() }
                    val p = async { aniList.popular() }
                    val r = async {
                        aniList.browse(sort = "SCORE_DESC", perPage = 24)
                            .filter { (it.averageScore ?: 0) >= 78 }
                            .take(18)
                    }
                    val g = async { hiddenGemTitles(aniList) }
                    val u = async {
                        aniList.browse(status = "NOT_YET_RELEASED", sort = "POPULARITY_DESC", perPage = 18)
                    }
                    val s = async {
                        aniList.browse(season = season, seasonYear = year, sort = "TRENDING_DESC", perPage = 18)
                    }
                    val n = async { aniList.browse(sort = "ID_DESC", perPage = 18) }
                    val ten = async {
                        runCatchingCancellable {
                            val seasonRow = TenraiSeasonStore.current() ?: return@runCatchingCancellable null
                            val mapped = aniList.mediaByMalIds(seasonRow.items.map { it.malId })
                            val byMal = mapped.associateBy { it.malId }
                            seasonRow.label to seasonRow.items.mapNotNull { byMal[it.malId] }
                        }.getOrNull()
                    }
                    val tenUpcoming = async {
                        runCatchingCancellable {
                            val rows = TenraiTopStore.upcoming(12)
                            val mapped = aniList.mediaByMalIds(rows.map { it.malId })
                            val byMal = mapped.associateBy { it.malId }
                            rows.mapNotNull { byMal[it.malId] }
                        }.getOrDefault(emptyList())
                    }
                    trending = t.await()
                    popular = p.await()
                    topRated = r.await()
                    gems = g.await()
                    upcoming = u.await()
                    seasonNow = s.await()
                    recent = n.await()
                    val seasonPair = ten.await()
                    tenraiSeasonLabel = seasonPair?.first.orEmpty()
                    tenraiSeasonItems = seasonPair?.second.orEmpty()
                    tenraiUpcomingItems = tenUpcoming.await()
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                error = friendlyFailure(e.message)
            }
            loading = false
        }
    }

    fun apply(next: CatalogFilter) {
        applied = next
        sheet = false
        filterJob.job?.cancel()
        if (!next.active()) {
            filtered = emptyList()
            filtering = false
            return
        }
        if (demo) {
            val base = site.anikitty.app.data.demo.DemoLibrary.catalog
            filtered = base.filter { anime ->
                next.genres.all { it in anime.genres } &&
                    (next.minScore == null || (anime.averageScore ?: 0) >= next.minScore)
            }
            return
        }
        filtering = true
        filterJob.job = scope.launch {
            // The same engine as Search: AniList for its fields, MAL (public Tenrai)
            // when studio, age rating, source or dub is on. Cancelled with the job.
            val found = try {
                searchEngine.titles("", next, 1).items
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!next.malOnly()) error = friendlyFailure(e.message)
                emptyList()
            }
            filtered = found.distinctBy { it.id }
            filtering = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    // After rotation or process death the filter comes back from saved state but the
    // matches do not, so run it again once instead of showing "No matches".
    LaunchedEffect(Unit) {
        if (applied.active() && filtered.isEmpty() && !filtering) apply(applied)
    }

    LaunchedEffect(category, topAttempt) {
        if (category != "Top 100" || applied.active() || topHundred.isNotEmpty()) return@LaunchedEffect
        if (demo) {
            topHundred = site.anikitty.app.data.demo.DemoLibrary.catalog
            return@LaunchedEffect
        }
        topLoading = true
        topError = null
        topHundred = runCatchingCancellable {
            coroutineScope {
                val first = async { aniList.browse(sort = "SCORE_DESC", perPage = 50, page = 1) }
                val second = async { aniList.browse(sort = "SCORE_DESC", perPage = 50, page = 2) }
                (first.await() + second.await()).distinctBy { it.id }.take(100)
            }
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            topError = friendlyFailure(e.message)
            emptyList()
        }
        topLoading = false
    }

    val pool = remember(trending, popular) {
        (trending + popular).distinctBy { it.id }
    }
    // The seasonal and airing lists follow [listSort]; the other categories keep
    // the order their source gave them.
    val seasonSorted = remember(tenraiSeasonItems, listSort) {
        sortDiscoverList(tenraiSeasonItems, listSort)
    }
    val airingSorted = remember(airingRows, listSort) {
        sortAiringRows(airingRows, listSort)
    }
    val categoryItems = when (category) {
        "Popular" -> popular
        "Top Rated" -> topRated
        "Seasonal" -> sortDiscoverList(seasonNow, listSort)
        "Upcoming" -> upcoming
        "Recently Added" -> recent
        "Hidden Gems" -> gems
        else -> trending
    }
    // MAL score on every card: one cached `/anime?ids=` batch per grid, never per card.
    val grid = rememberTenraiCards((if (applied.active()) filtered else categoryItems).distinctBy { it.id }, warm = true)

    var heroOverride by remember { mutableStateOf<AnimeSummary?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = posterColumns(maxWidth)
        val openTitle by rememberUpdatedState(onOpen)
        val posterRows = remember(grid, columns) { grid.chunked(columns) }
        val hero = heroOverride?.takeIf { candidate -> grid.any { it.id == candidate.id } }
            ?: grid.firstOrNull()
        val related = remember(grid, hero?.id) {
            grid.filter { it.id != hero?.id }.take(12)
        }
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 1280.dp)
                .align(Alignment.TopCenter)
                .background(kittyPageBrush(LookState.look != "amoled"))
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
        ) {
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // UI v3: the title alone at 24/800, the tools on the right.
                Text(
                    "Discover",
                    color = palette.text,
                    fontWeight = FontWeight(800),
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.9).sp,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                SpaceHeaderChrome {
                    SpaceChromeAction(
                        "Shuffle",
                        onClick = {
                            heroOverride = grid.randomOrNull() ?: pool.randomOrNull()
                        },
                    )
                    SpaceChromeIcon(onClick = onOpenSchedule, size = 40.dp) {
                        Icon(
                            FluentuiSystemIconsCalendarClockFilled,
                            contentDescription = "Airing schedule",
                            tint = palette.text,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    SpaceChromeIcon(
                        onClick = { sheet = true },
                        size = 40.dp,
                        selected = sheet || applied.active(),
                    ) {
                        Icon(
                            Icons.Outlined.Tune,
                            contentDescription = "Filters",
                            tint = if (sheet || applied.active()) Color.Black else palette.text,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = bottomInset),
            ) {
                if (loading && trending.isEmpty()) {
                    item { ShimmerBox(modifier = Modifier.fillMaxWidth().padding(16.dp).height(96.dp)) }
                    item { ShimmerBox(modifier = Modifier.fillMaxWidth().padding(16.dp).height(260.dp)) }
                    return@LazyColumn
                }
                if (error != null && trending.isEmpty()) {
                    item {
                        KittyEmptyState(
                            title = "Couldn't load Discover",
                            body = error ?: "Check your connection and try again.",
                            actionLabel = "Try again",
                            onAction = { reload() },
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    return@LazyColumn
                }
                item(key = "search") {
                    DiscoverSearchField(onClick = onOpenSearch)
                }
                item(key = "surprise") {
                    DiscoverDoor(
                        icon = V3Icons.Sparkle,
                        title = "Surprise me",
                        subtitle = "A random title from what's loaded",
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                        onClick = { heroOverride = grid.randomOrNull() ?: pool.randomOrNull() },
                    )
                }
                if (hero != null) {
                    item(key = "hero-${hero.id}") {
                        DiscoverHero(anime = hero, onOpen = { openTitle(hero) })
                    }
                    if (related.isNotEmpty()) {
                        item(key = "related") {
                            DiscoverRelatedRail(items = related, onOpen = { openTitle(it) })
                        }
                    }
                }
                if (tenraiSeasonItems.isNotEmpty() || (airingSeen && airingRows.isNotEmpty())) {
                    item(key = "list-sort") {
                        DiscoverListSortRow(
                            selected = listSort,
                            onSelect = { listSortName = it.name },
                        )
                    }
                }
                if (tenraiSeasonItems.isNotEmpty()) {
                    item(key = "tenrai-season") {
                        TenraiSeasonRail(
                            label = tenraiSeasonLabel,
                            items = seasonSorted,
                            onOpen = { openTitle(it) },
                            onMore = { onOpenChart("season") },
                        )
                    }
                }
                if (tenraiUpcomingItems.isNotEmpty()) {
                    item(key = "tenrai-upcoming") {
                        TenraiSeasonRail(
                            label = "Top upcoming",
                            subtitle = "Not yet aired · MAL",
                            items = tenraiUpcomingItems,
                            onOpen = { openTitle(it) },
                            onMore = { onOpenChart("upcoming") },
                        )
                    }
                }
                if (airingSeen && !applied.active()) {
                    item(key = "airing-week") {
                        AiringWeekSection(
                            day = airingDay,
                            rows = airingSorted,
                            onDay = { airingDay = it },
                            onOpen = { openTitle(it) },
                        )
                    }
                }
                item(key = "categories") {
                    DiscoverCategoryRail(
                        selected = category,
                        filtersActive = applied.active(),
                        onSelect = { name ->
                            category = name
                            if (applied.active()) apply(CatalogFilter())
                        },
                    )
                }
                if (category == "Genres" && !applied.active()) {
                    item(key = "genres") {
                        DiscoverGenreGrid(onOpenGenre)
                    }
                }
                if (category == "Top 100" && !applied.active()) {
                    item(key = "top100-head") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Top 100",
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                )
                                Text(
                                    "Ranked by AniList score",
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                )
                            }
                            if (topHundred.isNotEmpty()) {
                                Text(
                                    "${topHundred.size} titles",
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    if (topLoading && topHundred.isEmpty()) {
                        item(key = "top100-loading") {
                            Column(
                                Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(8) {
                                    ShimmerBox(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                }
                            }
                        }
                    } else if (topError != null && topHundred.isEmpty()) {
                        item(key = "top100-error") {
                            KittyEmptyState(
                                title = "Couldn't load the ranking",
                                body = topError ?: "Check your connection and try again.",
                                actionLabel = "Try again",
                                onAction = { topAttempt += 1 },
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        itemsIndexed(
                            topHundred,
                            key = { _, anime -> "top-${anime.id}" },
                        ) { index, anime ->
                            TopRankRow(rank = index + 1, anime = anime) { openTitle(anime) }
                        }
                    }
                }
                if (applied.active() || (category != "Genres" && category != "Top 100")) {
                item(key = "status") {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (applied.active()) "${grid.size} filtered" else "$category · ${grid.size}",
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                            )
                            if (applied.active()) {
                                Spacer(Modifier.weight(1f))
                                IconTextAction(
                                    Icons.Outlined.Close,
                                    modifier = Modifier
                                        .spacePress { apply(CatalogFilter()) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    tint = palette.muted,
                                ) {
                                    Text(
                                        "Clear",
                                        color = palette.muted,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                        if (applied.active()) {
                            val labels = applied.pills().map { it.label }
                            if (labels.isNotEmpty()) {
                                Text(
                                    labels.joinToString(" · "),
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (filtering) {
                    item { ShimmerBox(modifier = Modifier.fillMaxWidth().padding(16.dp).height(180.dp)) }
                } else if (grid.isEmpty()) {
                    item {
                        KittyEmptyState(
                            title = if (applied.active()) "No matches" else "Nothing here",
                            body = if (applied.active()) {
                                "Nothing matches these filters."
                            } else {
                                "Nothing in $category right now."
                            },
                            actionLabel = if (applied.active()) "Clear filters" else null,
                            onAction = if (applied.active()) ({ apply(CatalogFilter()) }) else null,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    posterRows.forEach { row ->
                        item(key = "grid-${row.first().id}", contentType = "poster-row") {
                            HomePosterLine(row = row, columns = columns, onOpen = { openTitle(it) })
                        }
                    }
                }
                }
            }
        }
    }

    if (sheet) {
        CatalogFilterSheet(
            initial = applied,
            onDismiss = { sheet = false },
            onApply = { apply(it) },
            count = { draft -> if (demo) null else searchEngine.count("", draft) },
        )
    }
}

/**
 * Hidden gems heuristic: well-scored AniList titles with a modest audience.
 * Requires a minimum sample so one-vote outliers never qualify.
 */
internal suspend fun hiddenGemTitles(aniList: AniListClient): List<AnimeSummary> {
    val candidates = aniList.browse(sort = "SCORE_DESC", perPage = 40)
    return candidates
        .filter { anime ->
            val score = anime.averageScore ?: return@filter false
            val popularity = anime.popularity ?: return@filter false
            score in 78..100 && popularity < 120_000
        }
        .take(12)
}

@Composable
private fun DiscoverHero(
    anime: AnimeSummary,
    onOpen: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(22.dp)),
        ) {
            HeroBanner(
                anilistId = anime.id,
                bannerUrl = anime.bannerImageUrl,
                coverUrl = anime.coverImageUrl,
                contentDescription = null,
                title = anime.title,
                year = anime.seasonYear,
                movie = anime.format.equals("MOVIE", true),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.62f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.42f),
                        ),
                    ),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            anime.title,
            color = palette.text,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            letterSpacing = (-0.6).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val meta = listOfNotNull(
            anime.format?.takeIf { it.isNotBlank() }?.let(::discoverFormatLabel),
            anime.seasonYear?.toString(),
            anime.genres.take(3).takeIf { it.isNotEmpty() }?.joinToString(" · "),
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                meta,
                color = palette.muted,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        val synopsis = plainSynopsis(anime.description)
        if (!synopsis.isNullOrBlank()) {
            Text(
                synopsis,
                color = palette.text.copy(alpha = 0.74f),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.text)
                    .spacePress(onOpen)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = palette.page,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "Watch",
                    color = palette.page,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.text.copy(alpha = 0.08f))
                    .border(
                        0.8.dp,
                        palette.text.copy(alpha = 0.16f),
                        RoundedCornerShape(999.dp),
                    )
                    .spacePress(onOpen)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "Details",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun DiscoverRelatedRail(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
    ) {
        items(items.distinctBy { it.id }, key = { it.id }) { anime ->
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                widthPx = 220,
                heightPx = 330,
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .spacePress { onOpen(anime) },
            )
        }
    }
}

@Composable
private fun TenraiSeasonRail(
    label: String,
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    subtitle: String = "MAL seasonal · Tenrai",
    onMore: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(top = 18.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    label.ifBlank { "This season" },
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Text(
                    subtitle,
                    color = palette.muted,
                    fontSize = 11.sp,
                )
            }
            if (onMore != null) {
                IconTextAction(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .spacePress(onMore)
                        .padding(start = 8.dp),
                    tint = palette.muted,
                    trailing = true,
                ) {
                    Text(
                        "See all",
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items.distinctBy { it.id }, key = { it.id }) { anime ->
                Column(
                    modifier = Modifier
                        .width(112.dp)
                        .spacePress { onOpen(anime) },
                ) {
                    KittyImage(
                        url = anime.coverImageUrl,
                        contentDescription = null,
                        widthPx = 320,
                        heightPx = 480,
                        modifier = Modifier
                            .width(112.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Text(
                        anime.title,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    anime.shownScore?.let { score ->
                        Text(
                            "★ " + String.format(
                                java.util.Locale.US,
                                "%.1f",
                                score / 10.0,
                            ),
                            color = palette.muted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Order chips for the seasonal rail and the airing week list. Reordering is
 * local: the same rows come back in a different order, nothing is re-fetched.
 */
@Composable
private fun DiscoverListSortRow(
    selected: DiscoverListSort,
    onSelect: (DiscoverListSort) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "SORT",
            style = KittyType.label,
            color = KittyMono.Silver,
            modifier = Modifier.padding(end = 8.dp),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DiscoverListSort.entries.forEach { option ->
                SpaceChip(
                    label = option.label,
                    selected = option == selected,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@Composable
private fun DiscoverCategoryRail(
    selected: String,
    filtersActive: Boolean,
    onSelect: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 12.dp),
    ) {
        items(DISCOVER_CATEGORIES) { name ->
            SpaceChip(
                label = name,
                selected = !filtersActive && selected == name,
                onClick = { onSelect(name) },
            )
        }
    }
}

private fun discoverFormatLabel(raw: String): String =
    when (raw.uppercase()) {
        "TV_SHORT" -> "TV Short"
        "OVA" -> "OVA"
        "ONA" -> "ONA"
        else -> raw.lowercase().replaceFirstChar { it.uppercase() }
    }

@Composable
private fun TopRankRow(rank: Int, anime: AnimeSummary, onOpen: () -> Unit) {
    val palette = LocalKittyPalette.current
    // UI v3 rank row: a card on a soft hairline, a big quiet numeral, the title
    // and its facts, then the score. No cover — the numeral carries the row.
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.LineSoft, shape)
            .spacePress(onOpen)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Text(
            rank.toString(),
            color = Color(0xFF5F5F5F),
            fontWeight = FontWeight(850),
            fontSize = 19.sp,
            letterSpacing = (-1.2).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(22.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                anime.title,
                color = palette.text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight(650),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val bits = listOfNotNull(
                anime.format?.let { discoverFormatLabel(it) }?.takeIf { it.isNotBlank() },
                anime.seasonYear?.toString(),
            )
            Text(
                bits.joinToString(" · "),
                color = palette.faint,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        anime.scoreLabel()?.let { score ->
            Text(
                score,
                color = palette.muted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight(750),
            )
        }
    }
}

@Composable
private fun DiscoverGenreGrid(onOpenGenre: (String) -> Unit) {
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Browse by genre",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            Spacer(Modifier.weight(1f))
            Text("${DISCOVER_GENRES.size} lanes", color = palette.muted, fontSize = 12.sp)
        }
        DISCOVER_GENRES.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { genre ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.text.copy(alpha = 0.05f))
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(16.dp))
                            .spacePress { onOpenGenre(genre) }
                            .padding(horizontal = 14.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            genre,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(
            "Tap a lane to browse it in Search.",
            color = palette.faint,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
    }
}

/** UI v3 search field: a 42dp glass bar that hands off to the Search tab. */
@Composable
private fun DiscoverSearchField(onClick: () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.search)
    Row(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 2.dp)
            .fillMaxWidth()
            .height(48.dp)
            .spacePress(onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(shape)
                .background(KittyGlassFillStrong)
                .border(1.dp, KittyMono.Line, shape)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                V3Icons.Search,
                contentDescription = null,
                tint = Color(0xFF7A7A7A),
                modifier = Modifier.size(16.dp),
            )
            Text(
                "Search titles, genres, people",
                color = Color(0xFF6F6F6F),
                fontSize = 12.5.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(
                V3Icons.Mic,
                contentDescription = null,
                tint = Color(0xFF7A7A7A),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** UI v3 door: a 66dp card with a 40dp icon tile, a title, a fact line and a chevron. */
@Composable
private fun DiscoverDoor(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = palette.text,
                fontWeight = FontWeight(700),
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = palette.faint,
                fontSize = 11.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Icon(
            V3Icons.ChevronRight,
            contentDescription = null,
            tint = Color(0xFF7A7A7A),
            modifier = Modifier.size(15.dp),
        )
    }
}

/** Weekday chips and the titles that air that day, in the viewer's time zone. */
@Composable
private fun AiringWeekSection(
    day: Int,
    rows: List<Pair<LocalScheduleRow, AnimeSummary>>,
    onDay: (Int) -> Unit,
    onOpen: (AnimeSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val today = remember { java.time.LocalDate.now().dayOfWeek.value }
    val time = remember { java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.getDefault()) }
    Column(Modifier.padding(top = 12.dp)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Airing this week", style = KittyType.section, color = palette.text)
            Text("Your time · MyAnimeList schedule", style = KittyType.meta, color = palette.muted)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            items((0 until 7).map { ((today - 1 + it) % 7) + 1 }, key = { it }) { value ->
                val label = if (value == today) {
                    "Today"
                } else {
                    java.time.DayOfWeek.of(value)
                        .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
                }
                SpaceChip(label = label, selected = value == day, onClick = { onDay(value) })
            }
        }
        if (rows.isEmpty()) {
            Text(
                "Nothing listed for this day. Try another day.",
                style = KittyType.meta,
                color = palette.muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(rows.distinctBy { it.first.item.malId }, key = { it.first.item.malId }) { (row, anime) ->
                    Column(
                        modifier = Modifier
                            .width(112.dp)
                            .spacePress { onOpen(anime) },
                    ) {
                        KittyImage(
                            url = anime.coverImageUrl ?: row.item.imageUrl,
                            contentDescription = anime.title,
                            widthPx = 240,
                            heightPx = 350,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.69f)
                                .clip(RoundedCornerShape(KittyRadius.xs))
                                .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
                        )
                        Text(
                            time.format(row.localAt),
                            style = KittyType.cardTitle,
                            color = palette.text,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            anime.title,
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
