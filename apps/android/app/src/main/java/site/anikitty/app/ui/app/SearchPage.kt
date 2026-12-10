// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.local.touchFromCatalog
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.data.net.ConnectivityMonitor
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.ui.manga.MangaCoverCard
import site.anikitty.app.data.search.CatalogFilter
import site.anikitty.app.data.search.LocalOrigin
import site.anikitty.app.data.search.LocalSearchIndex
import site.anikitty.app.data.search.LocalSearchMemory
import site.anikitty.app.data.search.PagedFeed
import site.anikitty.app.data.search.didYouMean
import site.anikitty.app.data.tenrai.TenraiScheduleStore
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.sharedPoster
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal const val SEARCH_RECENTS_PREFS = "anikitty_search"
internal const val SEARCH_RECENTS_KEY = "recent"
private const val SEARCH_LAYOUT_KEY = "layout"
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


/** Search scopes. Voice actors live in People. */
internal enum class SearchScope(val label: String, val needsNetwork: Boolean) {
    ALL("All", false),
    ANIME("Anime", false),
    MANGA("Manga", true),
    CHARACTERS("Characters", true),
    PEOPLE("People", true),
    STUDIOS("Studios", true),
}

private const val OFFLINE_MESSAGE = "You're offline"

private fun searchFailure(e: Throwable): String =
    if (e is IllegalStateException && !e.message.isNullOrBlank()) e.message!! else friendlyFailure(e.message)

private fun currentSeason(today: LocalDate = LocalDate.now()): Pair<String, Int> = when (today.monthValue) {
    12 -> "WINTER" to today.year + 1
    1, 2 -> "WINTER" to today.year
    3, 4, 5 -> "SPRING" to today.year
    6, 7, 8 -> "SUMMER" to today.year
    else -> "FALL" to today.year
}

private data class QuickChip(
    val label: String,
    val icon: ImageVector,
    val filter: CatalogFilter?,
    val manga: Boolean = false,
)

private val AiringClock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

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
    history: List<WatchHistoryEntity> = emptyList(),
    onOpenPerson: (Int) -> Unit = {},
    onOpenCharacter: (Int) -> Unit = {},
    manga: MangaCatalog? = null,
    onOpenManga: (MangaSummary) -> Unit = {},
) {
    val engine = remember(aniList) { SearchEngine(aniList) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(SEARCH_RECENTS_PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    val online by ConnectivityMonitor.online.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf(SearchSession.query) }
    var filter by rememberSaveable(stateSaver = CatalogFilterSaver) { mutableStateOf(SearchSession.filter) }
    var scopeName by rememberSaveable { mutableStateOf(SearchScope.ALL.name) }
    val searchScope = SearchScope.valueOf(scopeName)
    var layout by remember {
        mutableStateOf(
            runCatching { SearchLayout.valueOf(prefs.getString(SEARCH_LAYOUT_KEY, null) ?: "ROWS") }
                .getOrDefault(SearchLayout.ROWS),
        )
    }
    var focused by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }

    var titles by remember { mutableStateOf(SearchSession.restore(query, filter)) }
    var titlesLoading by remember { mutableStateOf(false) }
    var titlesError by remember { mutableStateOf<String?>(null) }
    var savedOnly by remember { mutableStateOf(false) }
    var duplicates by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var end by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var titlesLight by remember { mutableStateOf(false) }
    var moreJob by remember { mutableStateOf<Job?>(null) }
    // A failed next page pauses paging until the user taps retry (no request spam).
    var moreError by remember { mutableStateOf<String?>(null) }

    // Narrowing of the results already on screen (see [ResultNarrow]). Kept apart
    // from `filter` on purpose: these three never re-run the query.
    var narrowFormat by rememberSaveable { mutableStateOf<String?>(null) }
    var narrowYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var narrowGenre by rememberSaveable { mutableStateOf<String?>(null) }
    var narrowOpen by remember { mutableStateOf(false) }

    // Nothing typed and no filter: the page is an endless browse feed (popular first)
    // under the quick chips and rails, so scrolling never runs dry.
    var feed by remember { mutableStateOf(PagedFeed<AnimeSummary>()) }
    var feedLoading by remember { mutableStateOf(false) }
    var feedJob by remember { mutableStateOf<Job?>(null) }
    var feedTick by remember { mutableIntStateOf(0) }

    var entities by remember { mutableStateOf(EntityResults()) }
    var entitiesLoading by remember { mutableStateOf(false) }
    var entitiesError by remember { mutableStateOf<String?>(null) }
    var entityPage by remember { mutableIntStateOf(1) }
    var entityEnd by remember { mutableStateOf(false) }
    var entityMoreLoading by remember { mutableStateOf(false) }
    var entityMoreError by remember { mutableStateOf<String?>(null) }
    var entityMoreJob by remember { mutableStateOf<Job?>(null) }

    var trending by remember { mutableStateOf(HomeShelfMemory.trending.take(12)) }
    var trendingError by remember { mutableStateOf<String?>(null) }
    var trendingTick by remember { mutableIntStateOf(0) }
    var airing by remember { mutableStateOf<List<Pair<AnimeSummary, ZonedDateTime>>>(emptyList()) }
    var airingLoading by remember { mutableStateOf(true) }
    var airingError by remember { mutableStateOf(false) }
    var airingTick by remember { mutableIntStateOf(0) }

    // Manga has its own scope: AniList knows nothing about it, so the manga
    // sources answer this query instead of the anime catalogue.
    var mangaResults by remember { mutableStateOf<List<MangaSummary>>(emptyList()) }
    var mangaLoading by remember { mutableStateOf(false) }
    var mangaError by remember { mutableStateOf<String?>(null) }
    var mangaPage by remember { mutableIntStateOf(1) }
    var mangaEnd by remember { mutableStateOf(true) }
    var mangaLoadingMore by remember { mutableStateOf(false) }
    var mangaTick by remember { mutableIntStateOf(0) }
    val mangaSource = manga?.activeSources()?.firstOrNull()

    var recentRaw by remember { mutableStateOf(prefs.getString(SEARCH_RECENTS_KEY, "").orEmpty()) }
    val recent = remember(recentRaw) { decodeSearchRecents(recentRaw) }

    // Built off the main thread (history plus up to 3000 titles seen this session).
    val localIndex by produceState(LocalSearchIndex.build(emptyList()), history, trending) {
        value = withContext(Dispatchers.Default) { buildLocalIndex(history, trending) }
    }
    val q = query.trim()
    val localHits = remember(localIndex, q) { if (q.isEmpty()) emptyList() else localIndex.search(q, 8) }
    val suggesting = focused && q.isNotEmpty()
    val emptyState = q.length < 2 && !filter.active()

    LaunchedEffect(q, searchScope, mangaTick) {
        if (searchScope != SearchScope.MANGA) return@LaunchedEffect
        val source = mangaSource ?: return@LaunchedEffect
        if (q.length < 2) {
            mangaResults = emptyList()
            return@LaunchedEffect
        }
        mangaLoading = true
        mangaError = null
        runCatchingCancellable { source.search(q, 1) }
            .onSuccess { result ->
                mangaResults = result.items
                mangaPage = result.page
                mangaEnd = result.page >= result.totalPages
                mangaLoading = false
            }
            .onFailure { failure ->
                mangaResults = emptyList()
                mangaError = failure.message ?: "This manga source could not be reached."
                mangaLoading = false
            }
    }

    fun loadMoreManga() {
        val source = mangaSource ?: return
        if (mangaLoadingMore || mangaEnd) return
        mangaLoadingMore = true
        scope.launch {
            runCatchingCancellable { source.search(q, mangaPage + 1) }
                .onSuccess { result ->
                    mangaResults = mangaResults + result.items
                    mangaPage = result.page
                    mangaEnd = result.page >= result.totalPages
                    mangaLoadingMore = false
                }
                .onFailure { failure ->
                    mangaError = failure.message
                    mangaLoadingMore = false
                }
        }
    }

    fun persistRecent(next: List<String>) {
        val encoded = encodeSearchRecents(next)
        if (encoded == recentRaw) return
        recentRaw = encoded
        prefs.edit().putString(SEARCH_RECENTS_KEY, encoded).apply()
    }

    fun rememberQuery(text: String) = persistRecent(rememberSearchQuery(recent, text))

    fun pickLayout(next: SearchLayout) {
        layout = next
        prefs.edit().putString(SEARCH_LAYOUT_KEY, next.name).apply()
    }

    fun open(anime: AnimeSummary) {
        if (q.length >= 2) rememberQuery(q)
        scope.launch { historyDao.touchFromCatalog(anime) }
        onOpen(anime)
    }

    fun submit() {
        if (q.length >= 2) rememberQuery(q)
        focusManager.clearFocus()
    }

    fun applyFilter(next: CatalogFilter) {
        filter = next
        if (searchScope != SearchScope.ALL && searchScope != SearchScope.ANIME) scopeName = SearchScope.ALL.name
    }

    fun loadMore() {
        if (demo || loadingMore || end || moreError != null || titles.isEmpty() || titlesLoading || !online) return
        val q0 = q
        val f0 = filter
        moreJob?.cancel()
        moreJob = scope.launch {
            loadingMore = true
            try {
                if (titlesLight) {
                    // While typing the first page is a light 8-row preview. Before
                    // paging, replace it with the full page so page numbers line up
                    // and the suggestion list can keep growing.
                    val full = engine.titles(q0, f0, 1)
                    if (q0 == query.trim() && f0 == filter) {
                        titles = full.items
                        page = 1
                        end = full.end
                        titlesLight = false
                    }
                } else {
                    val next = page + 1
                    val more = engine.titles(q0, f0, next)
                    if (q0 == query.trim() && f0 == filter) {
                        val grown = PagedFeed(titles, page, end).append(more.items, next) { it.id }
                        titles = grown.items
                        page = next
                        end = more.end || grown.end
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (q0 == query.trim() && f0 == filter) moreError = searchFailure(e)
            } finally {
                loadingMore = false
            }
        }
    }

    // Titles: cache first (0 ms), then a narrowed preview, then the network after a short
    // debounce. Sources stream in: the first one to answer replaces the skeleton, the rest
    // fill in. While focused the query is a light one (8 rows); submitting loads the full page.
    // A newer keystroke cancels this effect, which cancels the HTTP calls themselves.
    val perPage = if (suggesting) SearchEngine.SUGGEST_PAGE else SearchEngine.PAGE
    LaunchedEffect(q, filter, retryTick, online, perPage) {
        moreJob?.cancel()
        loadingMore = false
        moreError = null
        if (emptyState) {
            titles = emptyList()
            titlesError = null
            titlesLoading = false
            savedOnly = false
            duplicates = 0
            end = true
            titlesLight = false
            return@LaunchedEffect
        }
        if (demo) {
            val base = if (q.length >= 2) site.anikitty.app.data.demo.DemoLibrary.search(q) else site.anikitty.app.data.demo.DemoLibrary.catalog
            titles = if (filter.genres.isEmpty()) base else base.filter { anime -> filter.genres.all { it in anime.genres } }
            titlesError = null
            end = true
            return@LaunchedEffect
        }
        val cachedFull = engine.cachedTitles(q, filter)
        val cached = cachedFull ?: engine.cachedTitles(q, filter, perPage)
        if (cached != null) {
            val usedPerPage = if (cachedFull != null) SearchEngine.PAGE else perPage
            titles = cached.items
            page = 1
            end = engine.lastTitlePage(q, filter, usedPerPage)?.end ?: true
            titlesLight = usedPerPage != SearchEngine.PAGE
            savedOnly = false
            if (!cached.stale) {
                titlesError = null
                titlesLoading = false
                return@LaunchedEffect
            }
        } else {
            engine.narrowed(q, filter)?.let { titles = it }
        }
        if (!online) {
            if (cached == null) {
                titles = localIndex.search(q, 24).map { it.anime }
                end = true
            }
            savedOnly = true
            titlesError = OFFLINE_MESSAGE
            titlesLoading = false
            return@LaunchedEffect
        }
        titlesLoading = true
        if (cached == null) delay(if (q.length < 3) 300L else 140L)
        try {
            engine.titlesFlow(q, filter, 1, perPage).collect { result ->
                titles = result.items
                duplicates = result.duplicates
                end = result.end
                page = 1
                titlesLight = perPage != SearchEngine.PAGE
                savedOnly = false
                if (result.items.isNotEmpty() || !result.partial) titlesError = null
                if (!result.partial) SearchSession.save(q, result.items, filter)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (titles.isEmpty()) titlesError = searchFailure(e)
        } finally {
            if (isActive) titlesLoading = false
        }
    }

    fun loadFeedMore() {
        if (demo || feedLoading || !online || feed.items.isEmpty() || feed.end || feed.error != null) return
        val start = feed
        feedJob?.cancel()
        feedJob = scope.launch {
            feedLoading = true
            try {
                val next = start.nextPage
                val more = engine.titles("", CatalogFilter(), next)
                feed = start.append(more.items, next) { it.id }.let { if (more.end) it.copy(end = true) else it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                feed = start.failed(searchFailure(e))
            } finally {
                feedLoading = false
            }
        }
    }

    // Browse feed, first page: only while the empty state shows, after the rails have
    // had their turn (AniList starts are spaced), and kept when the user comes back.
    LaunchedEffect(emptyState, online, feedTick) {
        if (demo || !emptyState || !online || feed.items.isNotEmpty() || feed.end) return@LaunchedEffect
        feedLoading = true
        try {
            delay(1300)
            val first = engine.titles("", CatalogFilter(), 1)
            feed = PagedFeed<AnimeSummary>().append(first.items, 1) { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            feed = feed.failed(searchFailure(e))
        } finally {
            if (isActive) feedLoading = false
        }
    }

    // Characters, people and studios: slower debounce, 3+ letters on All.
    val entityKinds = when (searchScope) {
        SearchScope.ALL -> setOf(EntityKind.CHARACTERS, EntityKind.PEOPLE, EntityKind.STUDIOS)
        SearchScope.CHARACTERS -> setOf(EntityKind.CHARACTERS)
        SearchScope.PEOPLE -> setOf(EntityKind.PEOPLE)
        SearchScope.STUDIOS -> setOf(EntityKind.STUDIOS)
        // Manga answers from its own sources; AniList entities have no say.
        SearchScope.ANIME, SearchScope.MANGA -> emptySet()
    }
    val entityLimit = if (searchScope == SearchScope.ALL) 4 else 25
    LaunchedEffect(q, searchScope, retryTick, online) {
        entityMoreJob?.cancel()
        entityPage = 1
        entityEnd = false
        entityMoreLoading = false
        entityMoreError = null
        val minLength = if (searchScope == SearchScope.ALL) 3 else 2
        if (demo || entityKinds.isEmpty() || q.length < minLength) {
            entities = EntityResults()
            entitiesError = null
            entitiesLoading = false
            return@LaunchedEffect
        }
        val cached = engine.cachedEntities(q, entityKinds, entityLimit)
        if (cached != null) {
            entities = cached
            entitiesError = null
            entitiesLoading = false
            return@LaunchedEffect
        }
        if (!online) {
            entities = EntityResults()
            entitiesError = OFFLINE_MESSAGE
            entitiesLoading = false
            return@LaunchedEffect
        }
        entitiesLoading = true
        delay(350)
        try {
            engine.entitiesFlow(q, entityKinds, entityLimit).collect { found ->
                entities = found
                entitiesError = null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            entitiesError = searchFailure(e)
        } finally {
            if (isActive) entitiesLoading = false
        }
    }

    // Characters, People and Studios tabs page too: the next 25 (studios 12) when the list nears its end.
    fun loadMoreEntities() {
        val kind = when (searchScope) {
            SearchScope.CHARACTERS -> EntityKind.CHARACTERS
            SearchScope.PEOPLE -> EntityKind.PEOPLE
            SearchScope.STUDIOS -> EntityKind.STUDIOS
            else -> return
        }
        if (demo || entityMoreLoading || entityEnd || entityMoreError != null || entitiesLoading || !online || q.length < 2) return
        val have = when (kind) {
            EntityKind.CHARACTERS -> entities.characters.size
            EntityKind.PEOPLE -> entities.people.size
            EntityKind.STUDIOS -> entities.studios.size
        }
        val size = SearchEngine.entityPageSize(kind, entityLimit)
        // A short page is the last one: no extra request to learn that.
        if (have == 0 || have < size * entityPage) {
            entityEnd = true
            return
        }
        val q0 = q
        val scope0 = searchScope
        val next = entityPage + 1
        entityMoreJob?.cancel()
        entityMoreJob = scope.launch {
            entityMoreLoading = true
            try {
                val more = engine.moreEntities(q0, kind, next, entityLimit)
                if (q0 == query.trim() && searchScope == scope0) {
                    when (kind) {
                        EntityKind.CHARACTERS -> {
                            val grown = PagedFeed(entities.characters, entityPage, false).append(more.characters, next) { it.malId }
                            entities = entities.copy(characters = grown.items)
                            entityEnd = grown.end || more.characters.size < size
                        }
                        EntityKind.PEOPLE -> {
                            val grown = PagedFeed(entities.people, entityPage, false).append(more.people, next) { it.malId }
                            entities = entities.copy(people = grown.items)
                            entityEnd = grown.end || more.people.size < size
                        }
                        EntityKind.STUDIOS -> {
                            val grown = PagedFeed(entities.studios, entityPage, false).append(more.studios, next) { it.malId }
                            entities = entities.copy(studios = grown.items)
                            entityEnd = grown.end || more.studios.size < size
                        }
                    }
                    entityPage = next
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (q0 == query.trim()) entityMoreError = searchFailure(e)
            } finally {
                entityMoreLoading = false
            }
        }
    }

    // Empty-state rails only load while the empty state is showing, and after a short
    // pause, so they never queue ahead of the first search (AniList starts are spaced).
    LaunchedEffect(trendingTick, online, emptyState) {
        if (demo) {
            trending = site.anikitty.app.data.demo.DemoLibrary.catalog.take(12)
            return@LaunchedEffect
        }
        if (!emptyState || (!online && trending.isNotEmpty())) return@LaunchedEffect
        if (trending.isNotEmpty() && trendingTick == 0) return@LaunchedEffect
        delay(400)
        try {
            trending = aniList.trending(perPage = 12)
            trendingError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (trending.isEmpty()) trendingError = friendlyFailure(e.message)
        }
    }

    LaunchedEffect(airingTick, online, emptyState) {
        if (demo || !online || !emptyState) {
            if (demo || !online) airingLoading = false
            return@LaunchedEffect
        }
        airingLoading = airing.isEmpty()
        delay(900)
        try {
            val rows = TenraiScheduleStore.localDay(LocalDate.now().dayOfWeek)
            val top = rows.sortedByDescending { it.item.members ?: 0 }.take(12).sortedBy { it.localAt }
            val media = if (top.isEmpty()) emptyMap() else aniList.mediaByMalIds(top.map { it.item.malId }, slim = true).associateBy { it.malId }
            airing = top.mapNotNull { row -> media[row.item.malId]?.let { it to row.localAt } }.distinctBy { it.first.id }
            airingError = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            airingError = airing.isEmpty()
        } finally {
            if (isActive) airingLoading = false
        }
    }

    LaunchedEffect(requestedGenre) {
        val genre = requestedGenre ?: return@LaunchedEffect
        applyFilter(filter.copy(genres = filter.genres + genre))
        onRequestedGenreConsumed()
    }

    // A new search, filter or tab starts at the top; with endless scrolling the old
    // position can be hundreds of rows down, which looked like an empty page.
    LaunchedEffect(q, filter, searchScope) { gridState.scrollToItem(0) }

    // A different query or server filter is a different result set, so the local
    // narrowing starts clean instead of hiding a page it was never meant for.
    LaunchedEffect(q, filter) {
        narrowFormat = null
        narrowYear = null
        narrowGenre = null
    }

    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            last.index >= gridState.layoutInfo.totalItemsCount - PagedFeed.LOAD_AHEAD
        }
    }
    // MAL card data is read from cache only while typing; the batch fetch waits for settled results.
    val shownTitles = rememberTenraiCards(titles, warm = !titlesLoading && !suggesting)
    // Local narrowing: format / year / genre over what is already loaded. It
    // never touches `filter`, so a pick costs no request and paging keeps filling
    // the list underneath it.
    val narrow = ResultNarrow(format = narrowFormat, year = narrowYear, genre = narrowGenre)
    val narrowedTitles = remember(shownTitles, narrow) { narrowTitles(shownTitles, narrow) }
    val narrowChoices = remember(shownTitles) { narrowOptions(shownTitles) }
    val searching = !emptyState
    val animeListShown = searching && !suggesting && (searchScope == SearchScope.ALL || searchScope == SearchScope.ANIME)
    val scrolling by remember {
        derivedStateOf { gridState.isScrollInProgress }
    }
    val onEntityTab = searching && !suggesting &&
        (searchScope == SearchScope.CHARACTERS || searchScope == SearchScope.PEOPLE || searchScope == SearchScope.STUDIOS)
    LaunchedEffect(nearEnd, entities, onEntityTab, entityMoreError, entitiesLoading) {
        if (nearEnd && onEntityTab) loadMoreEntities()
    }
    LaunchedEffect(nearEnd, feed.items.size, emptyState, feed.error) {
        if (nearEnd && emptyState) loadFeedMore()
    }
    LaunchedEffect(nearEnd, titles.size, animeListShown, suggesting, scrolling) {
        // Grow the suggestion panel on real scrolling only: the full results
        // grid pages whenever it nears the end, and while typing we wait for a
        // scroll before upgrading the light preview and loading more pages.
        if (nearEnd && (animeListShown || (suggesting && scrolling))) loadMore()
    }
    // Manga is always a cover grid: the anime row layout has no meaning there.
    val grid = !suggesting && searching && (
        searchScope == SearchScope.MANGA ||
            (
                layout == SearchLayout.GRID &&
                    (searchScope == SearchScope.ALL || searchScope == SearchScope.ANIME)
                )
        )

    Box(Modifier.fillMaxSize().background(KittyMono.Black)) {
        Column(Modifier.fillMaxSize().widthIn(max = WideColumnCap).align(Alignment.TopCenter)) {
            Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Search", style = KittyType.display, color = KittyMono.White, modifier = Modifier.weight(1f))
                    HeaderLink("Charts", Icons.Outlined.BarChart, onOpenCharts)
                }
                Spacer(Modifier.height(10.dp))
                SearchField(
                    value = query,
                    onChange = { query = it },
                    onClear = {
                        query = ""
                        focusRequester.requestFocus()
                    },
                    onSubmit = { submit() },
                    onTune = { sheetOpen = true },
                    filterCount = filter.activeCount(),
                    focused = focused,
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused },
                )
                if (!online) {
                    Spacer(Modifier.height(8.dp))
                    OfflineBanner(saved = titles.isNotEmpty() && searching)
                }
                if (searching && !suggesting) {
                    Spacer(Modifier.height(8.dp))
                    ScopeTabs(searchScope, online) { scopeName = it.name }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp)) {
                if ((titlesLoading && titles.isNotEmpty()) || (entitiesLoading && !entities.isEmpty())) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(1.dp),
                        color = KittyMono.White,
                        trackColor = KittyMono.Line,
                    )
                } else if (searching && !suggesting) {
                    Box(Modifier.fillMaxSize().background(KittyMono.Line))
                }
            }
            LazyVerticalGrid(
                state = gridState,
                columns = if (grid) GridCells.Adaptive(108.dp) else GridCells.Fixed(1),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 124.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    suggesting -> suggestionItems(
                        query = q,
                        localHits = localHits.take(4).map { it.anime to it.origin },
                        titles = shownTitles,
                        titlesLoading = titlesLoading,
                        loadingMore = loadingMore,
                        moreError = moreError,
                        onRetryMore = {
                            moreError = null
                            loadMore()
                        },
                        entities = entities,
                        marks = listMarks,
                        onOpen = ::open,
                        onPerson = { rememberQuery(q); onOpenPerson(it) },
                        onCharacter = { rememberQuery(q); onOpenCharacter(it) },
                        onSeeAll = { submit() },
                    )
                    !searching -> emptyStateItems(
                        recent = recent,
                        trending = trending,
                        trendingError = trendingError,
                        airing = airing,
                        airingLoading = airingLoading,
                        airingError = airingError,
                        onRecent = {
                            query = it
                            rememberQuery(it)
                        },
                        onRemoveRecent = { gone -> persistRecent(recent.filterNot { it == gone }) },
                        onClearRecents = { persistRecent(emptyList()) },
                        onQuick = { chip ->
                            when {
                                chip.manga -> {
                                    scopeName = SearchScope.MANGA.name
                                    focusRequester.requestFocus()
                                }
                                chip.filter != null -> applyFilter(chip.filter)
                                else -> onOpenPeopleSearch()
                            }
                        },
                        onGenre = { applyFilter(CatalogFilter(genres = setOf(it))) },
                        onOpen = ::open,
                        onCharts = onOpenCharts,
                        onRetryTrending = { trendingTick++ },
                        onRetryAiring = { airingTick++ },
                        feed = feed.items,
                        feedLoading = feedLoading,
                        feedError = feed.error,
                        feedEnd = feed.end,
                        marks = listMarks,
                        onRetryFeed = {
                            feed = feed.retry()
                            if (feed.items.isEmpty()) feedTick++ else loadFeedMore()
                        },
                    )
                    searchScope == SearchScope.CHARACTERS || searchScope == SearchScope.PEOPLE || searchScope == SearchScope.STUDIOS ->
                        entityTabItems(
                            scope = searchScope,
                            query = q,
                            entities = entities,
                            loading = entitiesLoading,
                            error = entitiesError,
                            moreLoading = entityMoreLoading,
                            moreError = entityMoreError,
                            end = entityEnd,
                            onRetryMore = {
                                entityMoreError = null
                                loadMoreEntities()
                            },
                            online = online,
                            onRetry = { retryTick++ },
                            onPerson = { rememberQuery(q); onOpenPerson(it) },
                            onCharacter = { rememberQuery(q); onOpenCharacter(it) },
                            onStudio = { hit ->
                                query = ""
                                scopeName = SearchScope.ALL.name
                                filter = filter.copy(studioId = hit.malId, studioName = hit.name)
                            },
                        )
                    searchScope == SearchScope.MANGA -> mangaResultItems(
                        query = q,
                        sourceName = mangaSource?.info?.name,
                        results = mangaResults,
                        loading = mangaLoading,
                        error = mangaError,
                        end = mangaEnd,
                        loadingMore = mangaLoadingMore,
                        onLoadMore = ::loadMoreManga,
                        onRetry = { mangaTick++ },
                        onOpen = { summary ->
                            rememberQuery(q)
                            onOpenManga(summary)
                        },
                    )
                    else -> {
                        if (searchScope == SearchScope.ALL && !entities.isEmpty()) {
                            entitySections(
                                query = q,
                                entities = entities,
                                onPerson = { rememberQuery(q); onOpenPerson(it) },
                                onCharacter = { rememberQuery(q); onOpenCharacter(it) },
                                onStudio = { hit ->
                                    query = ""
                                    filter = filter.copy(studioId = hit.malId, studioName = hit.name)
                                },
                                onSeeAll = { scopeName = it.name },
                            )
                        }
                        // Until the first source answers, the matches already on the device show at once.
                        val interim = titles.isEmpty() && titlesLoading && localHits.isNotEmpty()
                        animeResultItems(
                            query = q,
                            filter = filter,
                            interim = interim,
                            titles = if (interim) localHits.map { it.anime } else narrowedTitles,
                            loading = titlesLoading,
                            error = titlesError,
                            savedOnly = savedOnly,
                            end = end,
                            loadingMore = loadingMore,
                            moreError = moreError,
                            onRetryMore = {
                                moreError = null
                                loadMore()
                            },
                            duplicates = duplicates,
                            layout = layout,
                            marks = listMarks,
                            candidates = {
                                (history.map { it.title } + trending.map { it.title } + recent +
                                    LocalSearchMemory.snapshot().map { it.title }).distinct()
                            },
                            narrow = narrow,
                            narrowTotal = if (interim) localHits.size else shownTitles.size,
                            narrowChoices = narrowChoices,
                            onNarrow = { next ->
                                narrowFormat = next.format
                                narrowYear = next.year
                                narrowGenre = next.genre
                            },
                            onOpenNarrow = { narrowOpen = true },
                            onOpen = ::open,
                            onLayout = ::pickLayout,
                            onSort = { applyFilter(filter.copy(sort = it)) },
                            onRemovePill = { applyFilter(filter.without(it)) },
                            onClearFilters = { applyFilter(CatalogFilter()) },
                            onRetry = { retryTick++ },
                            onSuggestion = { query = it },
                            onBrowseTrending = {
                                query = ""
                                filter = CatalogFilter(sort = "TRENDING_DESC", status = "RELEASING")
                            },
                        )
                    }
                }
            }
        }
    }

    if (sheetOpen) {
        CatalogFilterSheet(
            initial = filter,
            onDismiss = { sheetOpen = false },
            onApply = {
                applyFilter(it)
                sheetOpen = false
            },
            count = { draft -> if (demo) null else engine.count(q, draft) },
        )
    }

    if (narrowOpen) {
        ResultNarrowSheet(
            narrow = narrow,
            choices = narrowChoices,
            onNarrow = { next ->
                narrowFormat = next.format
                narrowYear = next.year
                narrowGenre = next.genre
            },
            onDismiss = { narrowOpen = false },
        )
    }
}

private fun LazyGridScope.full(key: Any, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/** Manga results for the Manga scope: covers from the first enabled source. */
private fun LazyGridScope.mangaResultItems(
    query: String,
    sourceName: String?,
    results: List<MangaSummary>,
    loading: Boolean,
    error: String?,
    end: Boolean,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (MangaSummary) -> Unit,
) {
    full("manga-head") {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
            Text("Manga", style = KittyType.section, color = KittyMono.White)
            Text(
                text = sourceName?.let { "from $it" } ?: "No manga source is on",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
    }
    when {
        loading && results.isEmpty() -> full("manga-loading") {
            Text(
                text = "Searching manga…",
                style = KittyType.body,
                color = KittyMono.Silver,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        }
        error != null -> full("manga-error") {
            KittyEmptyState(
                title = "Manga search didn't load",
                body = error,
                actionLabel = "Retry",
                onAction = onRetry,
            )
        }
        results.isEmpty() -> full("manga-none") {
            KittyEmptyState(
                title = "No manga matches",
                body = "Nothing on ${sourceName ?: "this source"} for “$query”.",
            )
        }
        else -> {
            results.forEach { manga ->
                item(key = "manga-${manga.sourceId}-${manga.id}") {
                    MangaCoverCard(manga = manga, onOpen = onOpen)
                }
            }
            if (!end) {
                full("manga-more") {
                    Text(
                        text = if (loadingMore) "Loading…" else "Load more",
                        style = KittyType.button,
                        color = KittyMono.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .spacePress(onLoadMore)
                            .padding(vertical = 16.dp),
                    )
                }
            }
        }
    }
}

private fun LazyGridScope.sectionLabel(key: String, text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    full(key) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text.uppercase(), style = KittyType.label, color = KittyMono.Silver, modifier = Modifier.weight(1f))
            if (action != null && onAction != null) {
                Row(
                    modifier = Modifier.spacePress(onAction).semantics { role = Role.Button }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(action, style = KittyType.chip, color = KittyMono.White)
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

// ----- Render 02: suggestions while typing -----

private fun LazyGridScope.suggestionItems(
    query: String,
    localHits: List<Pair<AnimeSummary, LocalOrigin>>,
    titles: List<AnimeSummary>,
    titlesLoading: Boolean,
    loadingMore: Boolean,
    moreError: String?,
    onRetryMore: () -> Unit,
    entities: EntityResults,
    marks: Map<Int, String>,
    onOpen: (AnimeSummary) -> Unit,
    onPerson: (Int) -> Unit,
    onCharacter: (Int) -> Unit,
    onSeeAll: () -> Unit,
) {
    val localIds = localHits.map { it.first.id }.toSet()
    if (localHits.isNotEmpty()) {
        sectionLabel("s-local-h", "In your library")
        localHits.forEach { (anime, origin) ->
            full("s-local-${anime.id}") {
                SearchResultLine(anime, query, marks[anime.id] ?: originLabel(origin)) { onOpen(anime) }
            }
        }
    }
    val remote = titles.filter { it.id !in localIds }
    if (remote.isNotEmpty() || titlesLoading) {
        sectionLabel("s-titles-h", "Anime")
        if (remote.isEmpty()) {
            repeat(3) { i -> full("s-skel-$i") { SearchSkeleton(SearchLayout.LIST) } }
        }
        remote.forEach { anime ->
            full("s-t-${anime.id}") { SearchResultLine(anime, query, marks[anime.id]) { onOpen(anime) } }
        }
    }
    if (moreError != null) {
        full("s-more-error") { MoreErrorRow(moreError, onRetryMore) }
    } else if (loadingMore) {
        full("s-more") {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                LinearProgressIndicator(
                    modifier = Modifier.width(96.dp).height(2.dp),
                    color = KittyMono.White,
                    trackColor = KittyMono.Line,
                )
            }
        }
    }
    if (entities.characters.isNotEmpty()) {
        sectionLabel("s-c-h", "Characters")
        entities.characters.take(2).forEachIndexed { i, hit ->
            full("s-c-$i-${hit.malId}") { CharacterResultRow(hit, query) { onCharacter(hit.malId) } }
        }
    }
    if (entities.people.isNotEmpty()) {
        sectionLabel("s-p-h", "People")
        entities.people.take(2).forEachIndexed { i, hit ->
            full("s-p-$i-${hit.malId}") { PersonSearchRow(hit, query) { onPerson(hit.malId) } }
        }
    }
    if (query.length >= 2) {
        full("s-all") {
            Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                SolidPill("See all results for \u201C$query\u201D", Icons.Outlined.Search, onSeeAll, height = 38.dp)
            }
        }
    }
}

private fun originLabel(origin: LocalOrigin): String? = when (origin) {
    LocalOrigin.LIBRARY -> "In your list"
    LocalOrigin.HISTORY -> "Watched"
    LocalOrigin.SEEN -> null
}

// ----- Render 01: empty state -----

private fun LazyGridScope.emptyStateItems(
    recent: List<String>,
    trending: List<AnimeSummary>,
    trendingError: String?,
    airing: List<Pair<AnimeSummary, ZonedDateTime>>,
    airingLoading: Boolean,
    airingError: Boolean,
    onRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecents: () -> Unit,
    onQuick: (QuickChip) -> Unit,
    onGenre: (String) -> Unit,
    onOpen: (AnimeSummary) -> Unit,
    onCharts: () -> Unit,
    onRetryTrending: () -> Unit,
    onRetryAiring: () -> Unit,
    feed: List<AnimeSummary>,
    feedLoading: Boolean,
    feedError: String?,
    feedEnd: Boolean,
    marks: Map<Int, String>,
    onRetryFeed: () -> Unit,
) {
    // Recent searches sit right under the search field, above the browse chips.
    if (recent.isNotEmpty()) {
        sectionLabel("e-recent-h", "Recent", "Clear", onClearRecents)
        recent.take(6).forEach { text ->
            full("e-recent-$text") { RecentRow(text, { onRecent(text) }, { onRemoveRecent(text) }) }
        }
    }
    full("e-quick") {
        val (season, year) = remember { currentSeason() }
        val chips = remember(season, year) {
            listOf(
                QuickChip("Airing now", Icons.Outlined.LiveTv, CatalogFilter(status = "RELEASING", sort = "TRENDING_DESC")),
                QuickChip("This season", Icons.Outlined.WbSunny, CatalogFilter(season = season, yearFrom = year, yearTo = year)),
                QuickChip("Top rated", Icons.Outlined.StarOutline, CatalogFilter(sort = "SCORE_DESC")),
                QuickChip("Movies", Icons.Outlined.Movie, CatalogFilter(format = "MOVIE")),
                QuickChip("Manga", Icons.Outlined.MenuBook, null, manga = true),
                QuickChip("People", Icons.Outlined.People, null),
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            chips.forEach { chip -> SpaceChip(label = chip.label, selected = false, icon = chip.icon, onClick = { onQuick(chip) }) }
        }
    }
    full("e-genres") {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            CATALOG_GENRES.forEach { genre -> SpaceChip(label = genre, selected = false, onClick = { onGenre(genre) }) }
        }
    }
    sectionLabel("e-trend-h", "Trending now", "Charts", onCharts)
    full("e-trend") {
        when {
            trending.isNotEmpty() -> PosterRail(trending.map { it to null }, ranked = true, onOpen = onOpen)
            trendingError != null -> KittyEmptyState(
                title = "Trending didn't load",
                body = trendingError,
                actionLabel = "Retry",
                onAction = onRetryTrending,
            )
            else -> RailSkeleton()
        }
    }
    if (airingLoading || airing.isNotEmpty() || airingError) {
        sectionLabel("e-air-h", "Airing today")
        full("e-air") {
            when {
                airing.isNotEmpty() -> PosterRail(
                    airing.map { (anime, at) -> anime to at.format(AiringClock) },
                    ranked = false,
                    onOpen = onOpen,
                )
                airingError -> KittyEmptyState(
                    title = "Schedule didn't load",
                    body = "Today's airing list is unavailable right now.",
                    actionLabel = "Retry",
                    onAction = onRetryAiring,
                )
                else -> RailSkeleton()
            }
        }
    }
    if (feed.isNotEmpty() || feedLoading || feedError != null) {
        sectionLabel("e-feed-h", "Browse everything")
        feed.distinctBy { it.id }.forEach { anime ->
            full("e-feed-${anime.id}") { SearchResultRow(anime, "", marks[anime.id]) { onOpen(anime) } }
        }
        loadMoreFooter("e-feed-foot", loading = feedLoading, error = feedError, onRetry = onRetryFeed)
        if (feedEnd && feed.size > 6) endFooter("e-feed-end")
    }
}

/** Thin white progress line while the next page loads; a hairline retry row when it failed. */
private fun LazyGridScope.loadMoreFooter(key: String, loading: Boolean, error: String?, onRetry: () -> Unit) {
    if (error != null) {
        full(key) { MoreErrorRow(error, onRetry) }
    } else if (loading) {
        full(key) {
            Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                LinearProgressIndicator(
                    modifier = Modifier.width(96.dp).height(2.dp),
                    color = KittyMono.White,
                    trackColor = KittyMono.Line,
                )
            }
        }
    }
}

private fun LazyGridScope.endFooter(key: String) {
    full(key) {
        Text(
            "That's everything",
            style = KittyType.meta,
            color = KittyMono.Ash,
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        )
    }
}

@Composable
private fun MoreErrorRow(message: String, onRetry: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Couldn't load more", style = KittyType.cardTitle, color = KittyMono.White)
            Text(message, style = KittyType.label, color = KittyMono.Ash, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        LinePill("Try again", Icons.Outlined.Refresh, onRetry, height = 32.dp)
    }
}

@Composable
private fun RecentRow(text: String, onClick: () -> Unit, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .spacePress(onClick)
            .semantics { contentDescription = "Search $text again" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.History, contentDescription = null, tint = KittyMono.Ash, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = KittyType.body, color = KittyMono.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .spacePress(onRemove)
                .semantics {
                    contentDescription = "Remove $text from recents"
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = KittyMono.Ash, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun PosterRail(items: List<Pair<AnimeSummary, String?>>, ranked: Boolean, onOpen: (AnimeSummary) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Airing can list one title twice (a double episode); keep the first slot.
        rowItemsIndexed(items.distinctBy { it.first.id }, key = { _, it -> it.first.id }) { index, (anime, caption) ->
            Column(
                Modifier
                    .width(104.dp)
                    .spacePress { onOpen(anime) }
                    .semantics { contentDescription = listOfNotNull(if (ranked) "Number ${index + 1}" else null, anime.title, caption).joinToString(". ") },
            ) {
                Box {
                    KittyImage(
                        url = anime.coverImageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        widthPx = 312,
                        heightPx = 468,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(SearchCardShape)
                            .searchHairline(),
                    )
                    if (ranked) {
                        Text(
                            "${index + 1}",
                            style = KittyType.title,
                            color = KittyMono.White,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(KittyMono.Black)
                                .padding(horizontal = 6.dp),
                        )
                    }
                    caption?.let {
                        Row(
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(KittyMono.Black)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(it, style = KittyType.label, color = KittyMono.White)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(anime.title, style = KittyType.meta, color = KittyMono.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun RailSkeleton() {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) {
            Box(Modifier.width(104.dp)) { SearchSkeleton(SearchLayout.GRID) }
        }
    }
}

// ----- Render 06: characters, people and studios -----

private fun LazyGridScope.entitySections(
    query: String,
    entities: EntityResults,
    onPerson: (Int) -> Unit,
    onCharacter: (Int) -> Unit,
    onStudio: (site.anikitty.app.data.tenrai.TenraiStudioHit) -> Unit,
    onSeeAll: (SearchScope) -> Unit,
) {
    if (entities.characters.isNotEmpty()) {
        sectionLabel("a-c-h", "Characters", "See all") { onSeeAll(SearchScope.CHARACTERS) }
        entities.characters.take(3).forEachIndexed { i, hit ->
            full("a-c-$i-${hit.malId}") { CharacterResultRow(hit, query) { onCharacter(hit.malId) } }
        }
    }
    if (entities.people.isNotEmpty()) {
        sectionLabel("a-p-h", "People", "See all") { onSeeAll(SearchScope.PEOPLE) }
        entities.people.take(3).forEachIndexed { i, hit ->
            full("a-p-$i-${hit.malId}") { PersonSearchRow(hit, query) { onPerson(hit.malId) } }
        }
    }
    if (entities.studios.isNotEmpty()) {
        sectionLabel("a-s-h", "Studios", "See all") { onSeeAll(SearchScope.STUDIOS) }
        entities.studios.take(2).forEachIndexed { i, hit ->
            full("a-s-$i-${hit.malId}") { StudioResultRow(hit, query) { onStudio(hit) } }
        }
    }
}

private fun LazyGridScope.entityTabItems(
    scope: SearchScope,
    query: String,
    entities: EntityResults,
    loading: Boolean,
    error: String?,
    moreLoading: Boolean,
    moreError: String?,
    end: Boolean,
    onRetryMore: () -> Unit,
    online: Boolean,
    onRetry: () -> Unit,
    onPerson: (Int) -> Unit,
    onCharacter: (Int) -> Unit,
    onStudio: (site.anikitty.app.data.tenrai.TenraiStudioHit) -> Unit,
) {
    val count = when (scope) {
        SearchScope.CHARACTERS -> entities.characters.size
        SearchScope.PEOPLE -> entities.people.size
        else -> entities.studios.size
    }
    when {
        !online && count == 0 -> full("x-offline") {
            KittyEmptyState(
                title = "${scope.label} need a connection",
                body = "Anime results still work offline from what you've opened before.",
                actionLabel = "Retry",
                onAction = onRetry,
            )
        }
        query.length < 2 -> full("x-short") {
            KittyEmptyState(title = "Type a name", body = "Search ${scope.label.lowercase()} by name, in English or Japanese.")
        }
        count == 0 && loading -> repeat(6) { i -> full("x-skel-$i") { EntitySkeleton(circle = scope != SearchScope.STUDIOS) } }
        count == 0 && error != null -> full("x-error") {
            KittyEmptyState(title = "Search didn't load", body = error, actionLabel = "Retry", onAction = onRetry)
        }
        count == 0 -> full("x-empty") {
            KittyEmptyState(title = "No ${scope.label.lowercase()} found", body = "Try another spelling, or the family name only.")
        }
        else -> {
            if (scope == SearchScope.PEOPLE) {
                full("x-hint") {
                    Text(
                        "Voice actors, directors and staff",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
            when (scope) {
                SearchScope.CHARACTERS -> entities.characters.forEachIndexed { i, hit ->
                    full("x-c-$i-${hit.malId}") { CharacterResultRow(hit, query) { onCharacter(hit.malId) } }
                }
                SearchScope.PEOPLE -> entities.people.forEachIndexed { i, hit ->
                    full("x-p-$i-${hit.malId}") { PersonSearchRow(hit, query) { onPerson(hit.malId) } }
                }
                else -> entities.studios.forEachIndexed { i, hit ->
                    full("x-s-$i-${hit.malId}") { StudioResultRow(hit, query) { onStudio(hit) } }
                }
            }
            loadMoreFooter("x-more", loading = moreLoading, error = moreError, onRetry = onRetryMore)
            if (end && moreError == null && !moreLoading && count > 6) endFooter("x-end")
        }
    }
}

// ----- Renders 03, 04, 07: anime results, layouts, no results -----

private val SortOptions = listOf("POPULARITY_DESC", "SCORE_DESC", "TRENDING_DESC", "START_DATE_DESC", "ID_DESC")

private fun LazyGridScope.animeResultItems(
    query: String,
    filter: CatalogFilter,
    interim: Boolean,
    titles: List<AnimeSummary>,
    loading: Boolean,
    error: String?,
    savedOnly: Boolean,
    end: Boolean,
    loadingMore: Boolean,
    moreError: String?,
    onRetryMore: () -> Unit,
    duplicates: Int,
    layout: SearchLayout,
    marks: Map<Int, String>,
    candidates: () -> List<String>,
    narrow: ResultNarrow,
    narrowTotal: Int,
    narrowChoices: NarrowOptions,
    onNarrow: (ResultNarrow) -> Unit,
    onOpenNarrow: () -> Unit,
    onOpen: (AnimeSummary) -> Unit,
    onLayout: (SearchLayout) -> Unit,
    onSort: (String) -> Unit,
    onRemovePill: (String) -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onSuggestion: (String) -> Unit,
    onBrowseTrending: () -> Unit,
) {
    if (filter.active()) {
        full("r-pills") {
            Box(Modifier.padding(top = 4.dp, bottom = 2.dp)) {
                FilterPillsRow(filter, onRemovePill, onClearFilters)
            }
        }
    }
    // Local narrowing only makes sense once there is something to narrow.
    if (!narrowChoices.isEmpty() && narrowTotal > 0) {
        full("r-narrow") {
            ResultNarrowRow(
                narrow = narrow,
                shown = titles.size,
                total = narrowTotal,
                onOpen = onOpenNarrow,
                onClear = { onNarrow(ResultNarrow()) },
                onRemove = { field -> onNarrow(narrow.without(field)) },
            )
        }
    }
    full("r-count") {
        CountRow(
            count = titles.size,
            more = !end,
            duplicates = duplicates,
            savedOnly = savedOnly,
            malOnly = filter.malOnly(),
            sort = filter.sort,
            layout = layout,
            onSort = onSort,
            onLayout = onLayout,
        )
    }
    when {
        titles.isEmpty() && loading -> repeat(if (layout == SearchLayout.GRID) 9 else 6) { i ->
            if (layout == SearchLayout.GRID) item(key = "r-skel-$i") { SearchSkeleton(layout) }
            else full("r-skel-$i") { SearchSkeleton(layout) }
        }
        // Everything on this page is hidden by the local narrowing: say so instead
        // of claiming the search itself found nothing.
        titles.isEmpty() && narrow.active() && narrowTotal > 0 -> full("r-narrowed-out") {
            KittyEmptyState(
                title = "Nothing here matches",
                body = "None of the $narrowTotal loaded results match this narrowing. Scroll for more, or clear it.",
                actionLabel = "Clear narrowing",
                onAction = { onNarrow(ResultNarrow()) },
            )
        }
        titles.isEmpty() && error == OFFLINE_MESSAGE -> full("r-offline") {
            KittyEmptyState(
                title = "Nothing saved for this search",
                body = "You're offline. Titles you've opened or searched before show up here.",
                actionLabel = "Retry",
                onAction = onRetry,
            )
        }
        titles.isEmpty() && error != null -> full("r-error") {
            KittyEmptyState(title = "Search didn't load", body = error, actionLabel = "Retry", onAction = onRetry)
        }
        titles.isEmpty() -> full("r-none") {
            NoResults(query, filter, candidates, onSuggestion, onClearFilters, onBrowseTrending)
        }
        else -> {
            // Cache, offline index and paging can each repeat a title; a repeated key crashes the grid.
            titles.distinctBy { it.id }.forEach { anime ->
                when (layout) {
                    SearchLayout.GRID -> item(key = "r-${anime.id}") {
                        SearchResultPoster(anime, query, marks[anime.id]) { onOpen(anime) }
                    }
                    SearchLayout.LIST -> full("r-${anime.id}") {
                        SearchResultLine(anime, query, marks[anime.id]) { onOpen(anime) }
                    }
                    SearchLayout.ROWS -> full("r-${anime.id}") {
                        SearchResultRow(anime, query, marks[anime.id]) { onOpen(anime) }
                    }
                }
            }
            if (interim) {
                repeat(2) { i ->
                    if (layout == SearchLayout.GRID) item(key = "r-interim-$i") { SearchSkeleton(layout) }
                    else full("r-interim-$i") { SearchSkeleton(layout) }
                }
            }
            if (moreError != null) {
                full("r-more-error") { MoreErrorRow(moreError, onRetryMore) }
            } else if (loadingMore) {
                loadMoreFooter("r-more", loading = true, error = null, onRetry = onRetryMore)
            } else if (end && titles.size > 6) {
                endFooter("r-end")
            }
        }
    }
}

/**
 * "Narrow" chip plus the active format / year / genre pills. Every pick here
 * works on the rows already loaded, so it never re-runs the search.
 */
@Composable
private fun ResultNarrowRow(
    narrow: ResultNarrow,
    shown: Int,
    total: Int,
    onOpen: () -> Unit,
    onClear: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpaceChip(
            label = if (narrow.active()) "$shown of $total" else "Narrow",
            selected = narrow.active(),
            icon = Icons.Outlined.Tune,
            onClick = onOpen,
        )
        narrow.format?.let { value ->
            SpaceChip(
                label = CatalogFilter.formatName(value),
                selected = true,
                onClick = { onRemove("format") },
            )
        }
        narrow.year?.let { value ->
            SpaceChip(label = "$value", selected = true, onClick = { onRemove("year") })
        }
        narrow.genre?.let { value ->
            SpaceChip(label = value, selected = true, onClick = { onRemove("genre") })
        }
        if (narrow.active()) {
            Text(
                "Clear",
                style = KittyType.chip,
                color = KittyMono.Ash,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress(onClear)
                    .semantics { role = Role.Button }
                    .padding(horizontal = 8.dp),
            )
        }
    }
}

/** Format / year / genre picks built from what the loaded results actually carry. */
@Composable
private fun ResultNarrowSheet(
    narrow: ResultNarrow,
    choices: NarrowOptions,
    onNarrow: (ResultNarrow) -> Unit,
    onDismiss: () -> Unit,
) {
    KittyBottomSheet(title = "Narrow results", onDismiss = onDismiss) {
        Text(
            "Hides rows that are already loaded — no new search. Scroll the results to load more.",
            style = KittyType.meta,
            color = KittyMono.Ash,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        if (choices.formats.isNotEmpty()) {
            NarrowGroup("FORMAT") {
                choices.formats.forEach { value ->
                    SpaceChip(
                        label = CatalogFilter.formatName(value),
                        selected = narrow.format == value,
                        onClick = {
                            onNarrow(narrow.copy(format = if (narrow.format == value) null else value))
                        },
                    )
                }
            }
        }
        if (choices.years.isNotEmpty()) {
            NarrowGroup("YEAR") {
                choices.years.forEach { value ->
                    SpaceChip(
                        label = "$value",
                        selected = narrow.year == value,
                        onClick = {
                            onNarrow(narrow.copy(year = if (narrow.year == value) null else value))
                        },
                    )
                }
            }
        }
        if (choices.genres.isNotEmpty()) {
            NarrowGroup("GENRE") {
                choices.genres.forEach { value ->
                    SpaceChip(
                        label = value,
                        selected = narrow.genre == value,
                        onClick = {
                            onNarrow(narrow.copy(genre = if (narrow.genre == value) null else value))
                        },
                    )
                }
            }
        }
        if (narrow.active()) {
            Text(
                "Clear narrowing",
                style = KittyType.chip,
                color = KittyMono.White,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress { onNarrow(ResultNarrow()) }
                    .semantics { role = Role.Button },
            )
        }
    }
}

@Composable
private fun NarrowGroup(title: String, content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            title,
            style = KittyType.label,
            color = KittyMono.Silver,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

@Composable
private fun CountRow(
    count: Int,
    more: Boolean,
    duplicates: Int,
    savedOnly: Boolean,
    malOnly: Boolean,
    sort: String,
    layout: SearchLayout,
    onSort: (String) -> Unit,
    onLayout: (SearchLayout) -> Unit,
) {
    var sortOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val label = when {
                count == 0 -> "Anime"
                savedOnly -> "$count saved"
                else -> "$count${if (more) "+" else ""} anime"
            }
            Text(label, style = KittyType.cardTitle, color = KittyMono.White)
            val note = listOfNotNull(
                if (malOnly) "MAL data" else null,
                if (duplicates > 0) "$duplicates merged" else null,
            ).joinToString(" · ")
            if (note.isNotEmpty()) Text(note, style = KittyType.label, color = KittyMono.Ash)
        }
        Box {
            LinePill(CatalogFilter.sortName(sort), Icons.AutoMirrored.Outlined.Sort, { sortOpen = true }, height = 32.dp)
            DropdownMenu(
                expanded = sortOpen,
                onDismissRequest = { sortOpen = false },
                modifier = Modifier.background(KittyMono.Coal).border(1.dp, KittyMono.Line),
            ) {
                SortOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                CatalogFilter.sortName(option),
                                style = KittyType.body,
                                color = if (option == sort) KittyMono.White else KittyMono.Silver,
                                fontWeight = if (option == sort) FontWeight.Bold else null,
                            )
                        },
                        onClick = {
                            sortOpen = false
                            onSort(option)
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        SearchLayoutSwitch(layout, onLayout)
    }
}

@Composable
private fun NoResults(
    query: String,
    filter: CatalogFilter,
    candidates: () -> List<String>,
    onSuggestion: (String) -> Unit,
    onClearFilters: () -> Unit,
    onBrowseTrending: () -> Unit,
) {
    val suggestion = remember(query) { if (query.length >= 3) didYouMean(query, candidates()) else null }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .clip(SearchCardShape)
            .searchHairline()
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            if (query.isNotEmpty()) "No anime for \u201C$query\u201D" else "No anime match these filters",
            style = KittyType.heading,
            color = KittyMono.White,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (filter.active()) "Try fewer filters, or another spelling." else "Check the spelling, or try the Japanese title.",
            style = KittyType.meta,
            color = KittyMono.Silver,
        )
        if (suggestion != null && !suggestion.equals(query, ignoreCase = true)) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.spacePress { onSuggestion(suggestion) }.semantics { role = Role.Button },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Did you mean ", style = KittyType.body, color = KittyMono.Silver)
                Text(suggestion, style = KittyType.body, color = KittyMono.White, fontWeight = FontWeight.Bold)
                Text("?", style = KittyType.body, color = KittyMono.Silver)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filter.active()) LinePill("Clear filters", Icons.Outlined.FilterAltOff, onClearFilters)
            SolidPill("Browse trending", Icons.AutoMirrored.Outlined.TrendingUp, onBrowseTrending, height = 34.dp)
        }
    }
}

// ----- Field, tabs, banner -----

@Composable
private fun HeaderLink(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
            .spacePress(onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = KittyType.chip, color = KittyMono.White)
    }
}

@Composable
private fun SearchField(
    value: String,
    onChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onTune: () -> Unit,
    filterCount: Int,
    focused: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, if (focused) KittyMono.White else KittyMono.Line, shape)
            .padding(start = 16.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = if (focused) KittyMono.White else KittyMono.Ash, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    "Anime, manga, characters, people",
                    style = KittyType.body,
                    color = KittyMono.Ash,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = KittyType.body.copy(color = KittyMono.White),
                cursorBrush = SolidColor(KittyMono.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                singleLine = true,
                modifier = modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search anime, characters, people and studios" },
            )
        }
        if (value.isNotEmpty()) {
            FieldButton(Icons.Filled.Close, "Clear search", onClear)
        }
        Box {
            FieldButton(Icons.Outlined.Tune, if (filterCount > 0) "Filters, $filterCount on" else "Filters", onTune, solid = filterCount > 0)
            if (filterCount > 0) {
                Text(
                    "$filterCount",
                    style = KittyType.label,
                    color = KittyMono.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .clip(CircleShape)
                        .background(KittyMono.Black)
                        .border(1.dp, KittyMono.White, CircleShape)
                        .padding(horizontal = 5.dp)
                        .clearAndSetSemantics { },
                )
            }
        }
    }
}

@Composable
private fun FieldButton(icon: ImageVector, description: String, onClick: () -> Unit, solid: Boolean = false) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .then(if (solid) Modifier.background(KittyMono.White) else Modifier)
            .spacePress(onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (solid) KittyMono.Black else KittyMono.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ScopeTabs(selected: SearchScope, online: Boolean, onPick: (SearchScope) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SearchScope.entries.forEach { tab ->
            val on = tab == selected
            val locked = !online && tab.needsNetwork
            Column(
                modifier = Modifier
                    .spacePress { onPick(tab) }
                    .semantics {
                        this.selected = on
                        role = Role.Tab
                        contentDescription = if (locked) "${tab.label}, needs a connection" else tab.label
                    }
                    .then(if (locked) Modifier.alpha(0.45f) else Modifier)
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (locked) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = KittyMono.Ash, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(tab.label, style = KittyType.chip, color = if (on) KittyMono.White else KittyMono.Ash)
                }
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .height(2.dp)
                        .width(if (on) 24.dp else 0.dp)
                        .background(KittyMono.White),
                )
            }
        }
    }
}

@Composable
private fun OfflineBanner(saved: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SearchCardShape)
            .background(KittyMono.Carbon)
            .border(1.dp, KittyMono.Line, SearchCardShape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text("You're offline", style = KittyType.cardTitle, color = KittyMono.White)
            Text(
                if (saved) "Showing saved results. Search refreshes when you're back." else "Saved results still work. Search refreshes when you're back.",
                style = KittyType.label,
                color = KittyMono.Silver,
            )
        }
        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = KittyMono.Ash, modifier = Modifier.size(16.dp))
    }
}

// ----- Kept: shared poster (Browse) and accessibility copy -----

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
