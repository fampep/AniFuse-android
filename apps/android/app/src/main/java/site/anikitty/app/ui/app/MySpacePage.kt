// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.GridView
import site.anikitty.app.ui.components.KittyMenu
import site.anikitty.app.ui.components.KittyMenuEntry
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowSync
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowTrending
import site.anikitty.app.ui.icons.FluentuiSystemIconsCalendarClockOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsStarFilled
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import site.anikitty.app.ui.components.KittyImage
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.key
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.download.DownloadShelfAction
import site.anikitty.app.data.download.EpisodeDownloadEntity
import site.anikitty.app.data.download.EpisodeDownloads
import site.anikitty.app.data.download.LaneCandidate
import site.anikitty.app.data.download.downloadAhead
import site.anikitty.app.data.download.downloadShelfAction
import site.anikitty.app.data.download.downloadShelfCover
import site.anikitty.app.data.download.downloadShelfPhaseChip
import site.anikitty.app.data.download.downloadShelfStorageLabel
import site.anikitty.app.data.download.downloadShelfSubtitle
import site.anikitty.app.data.download.downloadShelfUsedBytes
import site.anikitty.app.data.download.playableFromDownload
import site.anikitty.app.data.servers.PlaybackHostHealth
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AniListMediaListEntry
import site.anikitty.app.data.anilist.AniListOAuth
import site.anikitty.app.data.anilist.AniListViewer
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.anilist.favouritesLookupUserId
import site.anikitty.app.data.anilist.mySpaceBulkCompletedProgress
import site.anikitty.app.data.anilist.mySpaceCompletedPushPlan
import site.anikitty.app.data.anilist.mySpaceEffectiveRemovedIds
import site.anikitty.app.data.anilist.mySpaceOverlayLocalMarks
import site.anikitty.app.data.anilist.mySpaceOverlayPendingFavourites
import site.anikitty.app.data.anilist.pendingFavouriteLocalSummaries
import site.anikitty.app.data.local.ContinueHidden
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.local.continueQueue
import site.anikitty.app.data.local.markEpisode
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.KittyMotion

@Composable
fun MySpaceFeed(
    history: List<WatchHistoryEntity>,
    historyDao: WatchHistoryDao,
    aniList: AniListClient,
    demo: Boolean = false,
    aniListLinked: Boolean,
    accessToken: String?,
    /** Encrypted auth-store userId — offline favourites key when viewer() is down. */
    storedUserId: Int = 0,
    accountLabel: String,
    syncLabel: String?,
    pendingPushCount: Int = 0,
    libraryFilter: String,
    onSync: () -> Unit,
    onOpen: (AnimeSummary) -> Unit,
    onOpenDownload: (anilistId: Int, episode: Int, title: String) -> Unit = { id, _, title ->
        onOpen(AnimeSummary(id = id, title = title, coverImageUrl = null, episodes = null, format = null, averageScore = null))
    },
    onOpenAccount: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onSignOut: () -> Unit,
    onSeeAllContinue: () -> Unit = {},
    onBrowse: () -> Unit = {},
    avatarUrl: String? = null,
    onFinishedEpisode: suspend (AnimeSummary, Int) -> Unit = { _, _ -> },
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aniListSync = remember(context) {
        (context.applicationContext as AnikittyApp).aniListSync
    }
    val pendingFavouriteStamp by aniListSync.observeFavouritePendingStamp()
        .collectAsState(initial = "")
    var viewer by remember { mutableStateOf<AniListViewer?>(null) }
    var favourites by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var cloudLists by remember { mutableStateOf<List<AniListMediaListEntry>>(emptyList()) }
    var loadingCloud by remember { mutableStateOf(false) }
    var downloads by remember { mutableStateOf<List<EpisodeDownloadEntity>>(emptyList()) }
    // Rows waiting out their Undo window: hidden now, deleted when the window closes.
    var pendingRemoval by remember { mutableStateOf(setOf<Pair<Int, Int>>()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val rows = withContext(Dispatchers.IO) {
                runCatching {
                    (context.applicationContext as AnikittyApp).database.episodeDownloadDao().recent()
                }.getOrDefault(emptyList())
            }
            downloads = rows.filterNot { (it.anilistId to it.episode) in pendingRemoval }
            delay(2_400L)
        }
    }
    var selectedTab by remember(libraryFilter) {
        mutableStateOf(tabForLibraryFilter(libraryFilter))
    }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Int>()) }
    var bulkBusy by remember { mutableStateOf(false) }
    var bulkNote by remember { mutableStateOf<String?>(null) }
    /** Local Not-watched removals until Sync / remote catch-up. */
    var bulkRemovedIds by remember { mutableStateOf(setOf<Int>()) }
    val glassSyncLabel = cloudSyncStatusLabel(syncLabel, pendingPushCount)
    // Phase busy only — SYNC · N must not disable the Sync control.
    val syncing = cloudSyncIsBusy(syncLabel)
    val selection = ShowSelection(
        active = selecting,
        ids = selectedIds,
        onToggle = { id ->
            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        },
        onStart = { id ->
            selecting = true
            selectedIds = selectedIds + id
        },
    )

    fun leaveSelection() {
        selecting = false
        selectedIds = emptySet()
        bulkNote = null
    }

    fun markSelected(watched: Boolean) {
        if (demo) return
        val ids = selectedIds.toList()
        if (ids.isEmpty() || bulkBusy) return
        bulkBusy = true
        bulkNote = null
        scope.launch {
            val token = accessToken?.takeIf { aniListLinked && it.isNotBlank() }
            val sync = (context.applicationContext as AnikittyApp).aniListSync
            var remoteFailed = 0
            val updated = cloudLists.toMutableList()
            val removed = bulkRemovedIds.toMutableSet()
            for (id in ids) {
                val fromList = updated.firstOrNull { it.media.id == id }
                val fromFav = favourites.firstOrNull { it.id == id }
                val fromHistory = history.firstOrNull { it.anilistId == id }
                val anime = fromList?.media ?: fromFav ?: fromHistory?.let { entry ->
                    AnimeSummary(
                        id = entry.anilistId,
                        title = entry.title,
                        coverImageUrl = entry.coverImageUrl,
                        episodes = null,
                        format = null,
                        averageScore = null,
                        malId = entry.malId,
                    )
                }
                val title = anime?.title ?: fromHistory?.title ?: "Show"
                val cover = anime?.coverImageUrl ?: fromHistory?.coverImageUrl
                val knownEpisodes = anime?.episodes?.takeIf { it > 0 }
                val movie = anime?.format.equals("MOVIE", ignoreCase = true)
                val progress = mySpaceBulkCompletedProgress(
                    movie = movie,
                    knownEpisodes = knownEpisodes,
                    listProgress = fromList?.progress,
                    historyEpisode = fromHistory?.episode,
                )
                val now = System.currentTimeMillis()
                // Local-first — Room + glass shelves commit before AniList.
                // Episode marks already use pushProgress; bulk COMPLETED must too.
                if (watched) {
                    removed.remove(id)
                    val existing = historyDao.get(id)
                    historyDao.upsert(
                        (existing ?: WatchHistoryEntity(
                            anilistId = id,
                            title = title,
                            coverImageUrl = cover,
                            episode = progress,
                            positionMs = 0L,
                            durationMs = 0L,
                            updatedAtEpochMs = now,
                            malId = anime?.malId,
                        )).copy(
                            title = title,
                            coverImageUrl = cover ?: existing?.coverImageUrl,
                            episode = progress,
                            positionMs = 0L,
                            durationMs = 0L,
                            updatedAtEpochMs = now,
                            listStatus = "COMPLETED",
                            malId = anime?.malId ?: existing?.malId,
                        ),
                    )
                    val completed = AniListMediaListEntry(
                        status = "COMPLETED",
                        progress = if (knownEpisodes != null || movie) progress else fromList?.progress ?: progress,
                        media = anime ?: AnimeSummary(
                            id = id,
                            title = title,
                            coverImageUrl = cover,
                            episodes = knownEpisodes,
                            format = if (movie) "MOVIE" else null,
                            averageScore = null,
                            malId = fromHistory?.malId,
                        ),
                        id = fromList?.id ?: 0,
                    )
                    val index = updated.indexOfFirst { it.media.id == id }
                    if (index >= 0) updated[index] = completed else updated += completed
                    if (token != null) {
                        val plan = mySpaceCompletedPushPlan(progress, knownEpisodes)
                        // Pending after drain is offline success — SYNC · N owns it.
                        sync.pushProgress(id, plan.episode, plan.totalEpisodes)
                    }
                } else {
                    // Local-first — shelves + Room commit before AniList delete.
                    historyDao.delete(id)
                    updated.removeAll { it.media.id == id }
                    removed += id
                    if (token != null) {
                        // Pending after drain is offline success — SYNC · N owns it.
                        sync.pushDelete(id)
                    }
                }
            }
            cloudLists = updated
            bulkRemovedIds = removed
            bulkBusy = false
            if (remoteFailed == 0) {
                bulkNote = null
                leaveSelection()
            } else {
                // Keep the select bar mounted so the AniList error stays visible.
                selectedIds = emptySet()
                bulkNote = "Could not update $remoteFailed on AniList"
            }
        }
    }

    /** Select bar "Move to": local rows first, then AniList through the offline queue. */
    fun moveSelected(status: String) {
        if (demo) return
        val ids = selectedIds.toList()
        if (ids.isEmpty() || bulkBusy) return
        bulkBusy = true
        bulkNote = null
        scope.launch {
            val token = accessToken?.takeIf { aniListLinked && it.isNotBlank() }
            val sync = (context.applicationContext as AnikittyApp).aniListSync
            val updated = cloudLists.toMutableList()
            // What each title was before, so Undo can put it back.
            val before = ArrayList<Triple<Int, String?, String?>>()
            for (id in ids) {
                val index = updated.indexOfFirst { it.media.id == id }
                val fromList = updated.getOrNull(index)
                val existing = historyDao.get(id)
                before += Triple(id, fromList?.status, existing?.listStatus)
                val progress = libraryMoveProgress(fromList?.progress, existing?.episode)
                if (existing != null) {
                    // Status only: keep updatedAt so the "Newest" order does not jump.
                    historyDao.upsert(existing.copy(listStatus = status))
                }
                if (fromList != null) {
                    updated[index] = fromList.copy(status = status, progress = maxOf(fromList.progress, progress))
                } else {
                    val anime = favourites.firstOrNull { it.id == id } ?: existing?.let { entry ->
                        AnimeSummary(
                            id = entry.anilistId,
                            title = entry.title,
                            coverImageUrl = entry.coverImageUrl,
                            episodes = null,
                            format = null,
                            averageScore = null,
                            malId = entry.malId,
                        )
                    }
                    if (anime != null) updated += AniListMediaListEntry(status = status, progress = progress, media = anime)
                }
                if (token != null) {
                    sync.pushListStatus(id, status, progress, fromList?.media?.episodes)
                }
            }
            cloudLists = updated
            bulkBusy = false
            leaveSelection()
            UndoBar.show(libraryMoveNote(ids.size, status)) {
                scope.launch {
                    val restored = cloudLists.toMutableList()
                    for ((id, listStatus, localStatus) in before) {
                        historyDao.get(id)?.let { historyDao.upsert(it.copy(listStatus = localStatus)) }
                        val index = restored.indexOfFirst { it.media.id == id }
                        if (listStatus != null) {
                            if (index >= 0) restored[index] = restored[index].copy(status = listStatus)
                            if (token != null) {
                                val row = restored.getOrNull(index)
                                sync.pushListStatus(id, listStatus, row?.progress ?: 0, row?.media?.episodes)
                            }
                        } else {
                            // It was not on the list before the move: take it back off.
                            if (index >= 0) restored.removeAt(index)
                            if (token != null) sync.pushDelete(id)
                        }
                    }
                    cloudLists = restored
                }
            }
        }
    }

    val listStamp = remember(history) {
        history.joinToString("|") { "${it.anilistId}:${it.listStatus}" }
    }
    LaunchedEffect(accessToken, syncLabel, listStamp, bulkBusy, pendingFavouriteStamp, pendingPushCount) {
        if (bulkBusy) return@LaunchedEffect
        val token = accessToken
        if (!aniListLinked || token.isNullOrBlank()) {
            viewer = null
            favourites = emptyList()
            cloudLists = emptyList()
            bulkRemovedIds = emptySet()
            loadingCloud = false
            return@LaunchedEffect
        }
        if (syncing) return@LaunchedEffect
        loadingCloud = viewer == null
        suspend fun overlayFavourites(
            remoteFavs: List<AnimeSummary>,
            remoteLists: List<AniListMediaListEntry>,
            historyById: Map<Int, WatchHistoryEntity>,
        ): List<AnimeSummary> {
            val pendingRows = aniListSync.pendingFavouriteRows()
            val pendingDesired = pendingRows.associate { it.anilistId to it.desiredFavourite }
            val localById = LinkedHashMap<Int, AnimeSummary>(
                historyById.size + remoteFavs.size + remoteLists.size + pendingRows.size,
            )
            localById.putAll(pendingFavouriteLocalSummaries(pendingRows))
            for (entry in historyById.values) {
                localById[entry.anilistId] = AnimeSummary(
                    id = entry.anilistId,
                    title = entry.title,
                    coverImageUrl = entry.coverImageUrl,
                    episodes = null,
                    format = null,
                    averageScore = null,
                    malId = entry.malId,
                )
            }
            for (fav in remoteFavs) localById[fav.id] = fav
            for (row in remoteLists) localById[row.media.id] = row.media
            return mySpaceOverlayPendingFavourites(
                remote = remoteFavs,
                pendingDesiredById = pendingDesired,
                localById = localById,
            )
        }
        try {
            // Paint last-good favourites before viewer — airplane must not
            // blank the wall waiting on an uncached profile GraphQL.
            val offlineId = favouritesLookupUserId(liveUserId = 0, storedUserId = storedUserId)
            if (offlineId > 0) {
                favourites = runCatching { aniList.favourites(token, userId = offlineId) }
                    .getOrDefault(favourites)
            }
            val profile = runCatching { aniList.viewer(token) }.getOrNull()
                ?: return@LaunchedEffect
            viewer = profile
            val remoteFavs = runCatching { aniList.favourites(token, userId = profile.id) }
                .getOrDefault(favourites)
            val remote = aniList.mediaListEntries(
                accessToken = token,
                userId = profile.id,
                interactive = true,
            )
            val historyById = historyDao.getAll().associateBy { it.anilistId }
            val sync = (context.applicationContext as AnikittyApp).aniListSync
            val pendingDeletes = sync.pendingDeleteIds()
            // Drop session removals AniList already caught up on after Sync / push.
            val stillRemoved = bulkRemovedIds.filter { id ->
                remote.any { it.media.id == id }
            }.toSet()
            bulkRemovedIds = stillRemoved
            cloudLists = mySpaceOverlayLocalMarks(
                remote = remote,
                historyById = historyById,
                removedIds = mySpaceEffectiveRemovedIds(stillRemoved, pendingDeletes),
            )
            favourites = overlayFavourites(remoteFavs, remote, historyById)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline / GraphQL miss — still overlay pending hearts onto the
            // shelf already on screen so queued fav/unfav are not stuck.
            val historyById = runCatching { historyDao.getAll() }.getOrDefault(emptyList())
                .associateBy { it.anilistId }
            favourites = overlayFavourites(
                remoteFavs = favourites,
                remoteLists = cloudLists,
                historyById = historyById,
            )
        } finally {
            if (isActive) loadingCloud = false
        }
    }

    var librarySort by rememberSaveable { mutableStateOf("newest") }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var libraryGrid by rememberSaveable { mutableStateOf(false) }
    val hiddenContinue = ContinueHidden.ids
    val continueWatching = remember(history, hiddenContinue, librarySort, libraryQuery) {
        val q = libraryQuery.trim()
        val queue = continueQueue(history, hiddenContinue)
            .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) }
        when (librarySort) {
            "alpha" -> queue.sortedBy { it.title.lowercase() }
            "watched" -> queue.sortedByDescending { it.episodesFinished() }
            else -> queue
        }
    }
    val favouritesShown = remember(favourites, libraryQuery) {
        val q = libraryQuery.trim()
        if (q.isEmpty()) {
            favourites
        } else {
            favourites.filter { it.title.contains(q, ignoreCase = true) }
        }
    }
    val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    val weekMinutes = history
        .filter { it.updatedAtEpochMs >= weekAgo }
        .sumOf { (it.positionMs.coerceAtLeast(0L) / 60_000L).toInt() }
    LaunchedEffect(selectedTab) {
        if (selectedTab.isBlank()) selectedTab = "Watching"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalKittyPalette.current.page),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = if (selecting) 176.dp else 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                // library.jpg: title + count line; tools live on the pill row.
                val titleCount = if (cloudLists.isNotEmpty()) {
                    cloudLists.map { it.media.id }.distinct().size
                } else {
                    history.count { !it.listStatus.isNullOrBlank() }
                }
                Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    LibraryHeader(
                        title = "Library",
                        subtitle = when {
                            selecting -> "${selectedIds.size} selected"
                            demo -> "Sample shelf · " + librarySubtitle(titleCount, downloads.count { it.phase == "READY" })
                            else -> librarySubtitle(titleCount, downloads.count { it.phase == "READY" })
                        },
                    )
                    if (!glassSyncLabel.isNullOrBlank() && glassSyncLabel != "Connected") {
                        SpaceStatusChip(glassSyncLabel)
                    }
                }
            }
            if (filterOpen || libraryQuery.isNotEmpty()) {
                item(key = "library-filter") {
                    LibraryFilterField(query = libraryQuery, onQuery = { libraryQuery = it })
                }
            }

            item {
                CloudSyncBlock(
                    demo = demo,
                    linked = aniListLinked && !accessToken.isNullOrBlank(),
                    viewer = viewer,
                    accountLabel = accountLabel,
                    syncing = syncing,
                    syncLabel = glassSyncLabel,
                    loading = loadingCloud,
                    tabs = LIBRARY_CATEGORIES,
                    selectedTab = selectedTab,
                    favourites = favouritesShown,
                    cloudLists = cloudLists,
                    history = history,
                    downloads = downloads,
                    sort = librarySort,
                    query = libraryQuery,
                    onSelectTab = { selectedTab = it },
                    onSync = onSync,
                    onConnect = { AniListOAuth.openAuthorize(context) },
                    onSignOut = onSignOut,
                    onOpen = onOpen,
                    onOpenDownload = onOpenDownload,
                    onRetryDownload = { row ->
                        scope.launch {
                            runCatching {
                                EpisodeDownloads.enqueue(
                                    context = context,
                                    anilistId = row.anilistId,
                                    episode = row.episode,
                                    title = row.title,
                                    source = playableFromDownload(row),
                                )
                            }
                        }
                    },
                    onRemoveDownload = { row ->
                        scope.launch {
                            runCatching { EpisodeDownloads.remove(context, row) }
                            downloads = downloads.filterNot {
                                it.anilistId == row.anilistId && it.episode == row.episode
                            }
                        }
                    },
                    onRemoveDownloadsLater = { rows ->
                        val keys = rows.map { it.anilistId to it.episode }.toSet()
                        pendingRemoval = pendingRemoval + keys
                        downloads = downloads.filterNot { (it.anilistId to it.episode) in keys }
                        val app = context.applicationContext
                        // Outlives the Library screen so leaving it does not cancel the delete.
                        val job = DownloadDeleteScope.launch {
                            delay(UNDO_LIFETIME_MS)
                            rows.forEach { row -> runCatching { EpisodeDownloads.remove(app, row) } }
                        }
                        UndoBar.show(downloadUndoMessage(rows.size)) {
                            job.cancel()
                            pendingRemoval = pendingRemoval - keys
                        }
                    },
                    selection = selection,
                    onBrowse = onBrowse,
                    grid = libraryGrid,
                    onToggleGrid = { libraryGrid = !libraryGrid },
                    toolsMarked = librarySort != "newest" || libraryQuery.isNotEmpty(),
                    tools = buildList {
                        add(KittyMenuEntry((if (librarySort == "newest") "✓ " else "") + "Sort: Newest") { librarySort = "newest" })
                        add(KittyMenuEntry((if (librarySort == "watched") "✓ " else "") + "Sort: Most watched") { librarySort = "watched" })
                        add(KittyMenuEntry((if (librarySort == "alpha") "✓ " else "") + "Sort: A–Z") { librarySort = "alpha" })
                        add(KittyMenuEntry((if (librarySort == "score") "✓ " else "") + "Sort: Score") { librarySort = "score" })
                        add(KittyMenuEntry((if (librarySort == "fresh") "✓ " else "") + "Sort: New episodes first") { librarySort = "fresh" })
                        add(KittyMenuEntry((if (librarySort == "airing") "✓ " else "") + "Sort: Airing first") { librarySort = "airing" })
                        add(KittyMenuEntry(if (filterOpen) "Hide title filter" else "Filter by title") {
                            filterOpen = !filterOpen
                            if (!filterOpen) libraryQuery = ""
                        })
                        add(KittyMenuEntry(if (selecting) "Cancel selection" else "Select titles") {
                            if (selecting) leaveSelection() else selecting = true
                        })
                        add(KittyMenuEntry("Watch history", onOpenHistory))
                        add(KittyMenuEntry("Watch stats", onOpenStats))
                        if (aniListLinked && !accessToken.isNullOrBlank()) {
                            add(KittyMenuEntry(if (syncing) "Syncing AniList…" else "Sync AniList") { if (!syncing) onSync() })
                            add(KittyMenuEntry("Sign out of AniList", onSignOut))
                        }
                    },
                )
            }

            item {
                FavoritesBlock(
                    favourites = favouritesShown,
                    linked = aniListLinked,
                    onOpen = onOpen,
                    onBrowse = onBrowse,
                    selection = selection,
                )
            }
        }
        if (selecting) {
            WatchSelectBar(
                count = selectedIds.size,
                busy = bulkBusy,
                note = bulkNote,
                onWatched = { markSelected(watched = true) },
                onNotWatched = { markSelected(watched = false) },
                onMove = { status -> moveSelected(status) },
                onAll = {
                    val visible = postersForTab(
                        selectedTab,
                        favouritesShown,
                        cloudLists,
                        history,
                        downloads,
                        sort = librarySort,
                        query = libraryQuery,
                    )
                        .map { it.anime.id }
                    val extra = continueWatching.map { it.anilistId } + favouritesShown.map { it.id }
                    selectedIds = (visible + extra).toSet()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp),
            )
        }
    }
}

@Composable
private fun LibraryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .kittyGlassRail(shape = RoundedCornerShape(16.dp), elevation = 6.dp)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.48f), fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun CloudSyncBlock(
    demo: Boolean = false,
    linked: Boolean,
    viewer: AniListViewer?,
    accountLabel: String,
    syncing: Boolean,
    syncLabel: String? = null,
    loading: Boolean,
    tabs: List<String>,
    selectedTab: String,
    favourites: List<AnimeSummary>,
    cloudLists: List<AniListMediaListEntry>,
    history: List<WatchHistoryEntity>,
    downloads: List<EpisodeDownloadEntity> = emptyList(),
    sort: String = "newest",
    query: String = "",
    onSelectTab: (String) -> Unit,
    onSync: () -> Unit,
    onConnect: () -> Unit,
    onSignOut: () -> Unit,
    onOpen: (AnimeSummary) -> Unit,
    onOpenDownload: (anilistId: Int, episode: Int, title: String) -> Unit = { _, _, _ -> },
    onRetryDownload: (EpisodeDownloadEntity) -> Unit = {},
    onRemoveDownload: (EpisodeDownloadEntity) -> Unit = {},
    onRemoveDownloadsLater: (List<EpisodeDownloadEntity>) -> Unit = { rows -> rows.forEach(onRemoveDownload) },
    selection: ShowSelection,
    onBrowse: () -> Unit = {},
    grid: Boolean = false,
    onToggleGrid: () -> Unit = {},
    toolsMarked: Boolean = false,
    tools: List<KittyMenuEntry> = emptyList(),
) {
    val palette = LocalKittyPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!linked) {
            // Honest state: local shelf until AniList is connected. Flat card,
            // 8dp radius, #292929 hairline like the rest of library.jpg.
            val cardShape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LibraryGutter)
                    .clip(cardShape)
                    .background(Color(0xFF101010))
                    .border(1.dp, Color(0xFF292929), cardShape)
                    .then(if (demo) Modifier else Modifier.spacePress(onConnect))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (demo) "Demo library. Not your AniList account." else "Local shelf · Connect AniList to sync",
                    color = palette.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (!demo) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color(0xFFA1A1A1),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (linked && loading && viewer == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(4) {
                    site.anikitty.app.ui.theme.ShimmerBox(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(6.dp)),
                    )
                }
            }
        } else {
            // library.jpg pill row: status pills scroll, the sort/filter and
            // grid tools stay pinned at the right edge.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = LibraryGutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    contentPadding = PaddingValues(start = LibraryGutter, end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(tabs, key = { it }, contentType = { "chip" }) { tab ->
                        LibraryTabPill(
                            label = libraryTabLabel(tab),
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                        )
                    }
                }
                var toolsOpen by remember { mutableStateOf(false) }
                Box {
                    LibraryToolButton(
                        contentDescription = "Sort and filter",
                        onClick = { toolsOpen = true },
                        marked = toolsMarked,
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    KittyMenu(expanded = toolsOpen, onDismiss = { toolsOpen = false }, entries = tools)
                }
                Spacer(Modifier.width(6.dp))
                LibraryToolButton(
                    contentDescription = if (grid) "Show as list" else "Show as grid",
                    onClick = onToggleGrid,
                ) {
                    Icon(
                        if (grid) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.List else androidx.compose.material.icons.Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            if (selectedTab == "Downloads") {
                OfflineDownloadsShelf(
                    downloads = downloads,
                    history = history,
                    selection = selection,
                    onOpenDownload = onOpenDownload,
                    onRetryDownload = onRetryDownload,
                    onRemoveDownload = onRemoveDownload,
                    onRemoveDownloadsLater = onRemoveDownloadsLater,
                    onOpenAnime = onOpen,
                )
            } else {
                val row = postersForTab(
                    selectedTab,
                    favourites,
                    cloudLists,
                    history,
                    downloads,
                    sort = sort,
                    query = query,
                )
                if (row.isEmpty()) {
                    LibraryEmptyCard(
                        title = when {
                            query.isNotBlank() -> "No titles match \"${query.trim()}\""
                            selectedTab == "Plan to Watch" -> "Nothing planned yet"
                            selectedTab == "Watching" -> "Nothing on the go"
                            else -> "Nothing in ${libraryTabLabel(selectedTab)} yet"
                        },
                        actionLabel = if (query.isBlank()) "Browse seasonal" else null,
                        onAction = onBrowse,
                    )
                } else {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val tablet = maxWidth >= 700.dp
                        if (tablet || grid) {
                            // Grid tool: 3 portrait posters across on phones,
                            // the two-column cards on tablets.
                            val columns = if (tablet) 2 else 3
                            val gap = if (tablet) 12.dp else 8.dp
                            val pad = if (tablet) 20.dp else LibraryGutter
                            val cell = (maxWidth - pad * 2 - gap * (columns - 1)) / columns
                            Column(
                                modifier = Modifier.padding(horizontal = pad),
                                verticalArrangement = Arrangement.spacedBy(if (tablet) 14.dp else 10.dp),
                            ) {
                                row.chunked(columns).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(gap),
                                    ) {
                                        pair.forEach { card ->
                                            SpacePoster(
                                                title = card.title,
                                                imageUrl = card.imageUrl,
                                                subtitle = card.subtitle,
                                                progress = card.progress,
                                                selected = card.anime.id in selection.ids,
                                                selecting = selection.active,
                                                onClick = {
                                                    if (selection.active) {
                                                        selection.onToggle(card.anime.id)
                                                    } else {
                                                        onOpen(card.anime)
                                                    }
                                                },
                                                onLongClick = { selection.onStart(card.anime.id) },
                                                widthOverride = cell,
                                                heightOverride = if (tablet) cell * 0.58f else cell * 1.42f,
                                            )
                                        }
                                        repeat(columns - pair.size) {
                                            Spacer(Modifier.width(cell))
                                        }
                                    }
                                }
                            }
                        } else {
                            // Spec library list: one #101010 hairline row per title.
                            // Long lists reveal 60 at a time so the column stays light.
                            var shown by remember(selectedTab, row.size) { mutableStateOf(60) }
                            // MAL (Tenrai) fills a missing score/cover for rows AniList did not
                            // describe; a few gap rows are fetched once, the rest comes from cache.
                            val tenraiRows = rememberTenraiCards(row.take(shown).map { it.anime }, warm = true)
                                .associateBy { it.id }
                            Column(
                                modifier = Modifier.padding(horizontal = LibraryGutter),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                row.take(shown).forEach { card ->
                                    val mal = tenraiRows[card.anime.id] ?: card.anime
                                    key("cloud-${card.key}") {
                                        LibraryListRow(
                                            title = card.title,
                                            imageUrl = card.imageUrl?.takeIf { it.isNotBlank() } ?: mal.coverImageUrl,
                                            subtitle = card.subtitle,
                                            progress = card.progress,
                                            score = mal.shownScore ?: card.anime.shownScore,
                                            fresh = card.fresh,
                                            selected = card.anime.id in selection.ids,
                                            onClick = {
                                                if (selection.active) selection.onToggle(card.anime.id)
                                                else onOpen(card.anime)
                                            },
                                            onLongClick = { selection.onStart(card.anime.id) },
                                        )
                                    }
                                }
                                if (row.size > shown) {
                                    Text(
                                        "Show ${minOf(60, row.size - shown)} more · ${row.size} in $selectedTab",
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .spacePress { shown += 60 }
                                            .clip(RoundedCornerShape(999.dp))
                                            .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineDownloadsShelf(
    downloads: List<EpisodeDownloadEntity>,
    history: List<WatchHistoryEntity>,
    selection: ShowSelection,
    onOpenDownload: (anilistId: Int, episode: Int, title: String) -> Unit,
    onRetryDownload: (EpisodeDownloadEntity) -> Unit,
    onRemoveDownload: (EpisodeDownloadEntity) -> Unit,
    onRemoveDownloadsLater: (List<EpisodeDownloadEntity>) -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
) {
    val playing = PlaybackHostHealth.playingHost()
    val covers = history.associate { it.anilistId to it.coverImageUrl }
    val lane = downloads.filter { it.phase == "QUEUED" || it.phase == "RUNNING" }.map { row ->
        LaneCandidate(row.anilistId, row.episode, row.url, row.updatedAtEpochMs)
    }
    val used = downloadShelfUsedBytes(downloads)
    // Re-read free space whenever used bytes change so the header cannot drift.
    val free = remember(used, downloads.size) {
        runCatching { java.io.File(android.os.Environment.getDataDirectory().path).usableSpace }
            .getOrDefault(0L)
    }
    if (downloads.isEmpty()) {
        LibraryEmptyCard(
            title = "Nothing in Downloads yet",
            body = "Save an episode offline from the player and it shows up here.",
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpaceLabel("OFFLINE", padded = false)
        Spacer(modifier = Modifier.weight(1f))
        val failed = downloads.count { it.phase == "FAILED" }
        val finished = history.associate { it.anilistId to it.episodesFinished() }
        val watched = downloads.filter { row ->
            row.episode <= (finished[row.anilistId] ?: 0)
        }
        SpaceHeaderChrome {
            if (watched.isNotEmpty()) {
                SpaceChromeAction(
                    "Clear ${watched.size} watched",
                    onClick = { onRemoveDownloadsLater(watched) },
                )
            }
            if (failed > 0) {
                SpaceChromeAction(
                    "Retry $failed",
                    onClick = {
                        downloads.filter { it.phase == "FAILED" }.forEach(onRetryDownload)
                    },
                )
            }
            SpaceChromeAction(downloadShelfStorageLabel(used, free))
            SpaceChromeAction("${downloads.size}")
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    var filter by remember { mutableStateOf(DownloadFilter.All) }
    val filterChips = downloadFilterChips(downloads)
    // A bucket that emptied out (all retried, all finished) falls back to All.
    val activeFilter = if (filterChips.any { it.first == filter }) filter else DownloadFilter.All
    if (filterChips.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filterChips.forEach { (option, label) ->
                SpaceChip(label = label, selected = option == activeFilter) { filter = option }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
    val groups = downloads
        .filter { activeFilter.matches(it.phase) }
        .groupBy { it.anilistId }
        .values
        .sortedByDescending { rows -> rows.maxOf { it.updatedAtEpochMs } }
    groups.forEach { rows ->
        val show = rows.first()
        val showTitle = show.title.substringBefore(" · ").ifBlank { "Saved" }
        Text(
            "$showTitle · ${rows.size}",
            color = LocalKittyPalette.current.muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(rows.sortedBy { it.episode }, key = { "dl-${it.anilistId}-${it.episode}" }, contentType = { "offline" }) { row ->
            val ahead = downloadAhead(row.updatedAtEpochMs, row.anilistId, row.episode, lane)
            val chip = downloadShelfPhaseChip(
                phase = row.phase,
                percent = row.progressPercent,
                url = row.url,
                playingHost = playing,
                ahead = ahead,
            )
            val action = downloadShelfAction(row.phase)
            OfflineDownloadCard(
                title = row.title.ifBlank { "Episode ${row.episode}" },
                episode = row.episode,
                imageUrl = downloadShelfCover(row.anilistId, covers),
                phaseChip = chip,
                progress = (row.progressPercent / 100f).coerceIn(0f, 1f),
                selected = row.anilistId in selection.ids,
                selecting = selection.active,
                onClick = {
                    if (selection.active) {
                        selection.onToggle(row.anilistId)
                        return@OfflineDownloadCard
                    }
                    when (action) {
                        DownloadShelfAction.Play ->
                            onOpenDownload(row.anilistId, row.episode, row.title)
                        DownloadShelfAction.Retry -> onRetryDownload(row)
                        DownloadShelfAction.Cancel -> onRemoveDownload(row)
                        DownloadShelfAction.Open -> onOpenAnime(
                            AnimeSummary(
                                id = row.anilistId,
                                title = row.title,
                                coverImageUrl = downloadShelfCover(row.anilistId, covers),
                                episodes = null,
                                format = null,
                                averageScore = null,
                            ),
                        )
                    }
                },
                onLongClick = {
                    if (selection.active) {
                        selection.onToggle(row.anilistId)
                    } else {
                        selection.onStart(row.anilistId)
                    }
                },
            )
        }
        }
    }
}

@Composable
private fun OfflineDownloadCard(
    title: String,
    episode: Int,
    imageUrl: String?,
    phaseChip: String,
    progress: Float,
    onClick: () -> Unit,
    selected: Boolean = false,
    selecting: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val width = 156.dp
    val height = 88.dp
    val frame by animateColorAsState(
        if (selected) palette.text else Color.Transparent,
        tween(KittyMotion.duration(160)),
        label = "offlineFrame",
    )
    Column(
        modifier = Modifier
            .width(width)
            .spaceHold(
                onClick = onClick,
                onLongClick = { onLongClick?.invoke() },
            )
            .border(1.5.dp, frame, RoundedCornerShape(12.dp))
            .padding(2.dp),
    ) {
        val artShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .kittyFloatingChrome(shape = artShape, elevation = 14.dp),
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                        ),
                    ),
            )
            Text(
                text = phaseChip,
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Text(
                text = "EP $episode",
                color = Color.White.copy(alpha = 0.9f),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
            if (progress > 0f && progress < 1f) {
                StageProgressBar(
                    fraction = progress.coerceIn(0.04f, 1f),
                    barHeight = 3.5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart),
                )
            }
            if (selecting) {
                SelectMark(
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ContinueBlock(
    rows: List<WatchHistoryEntity>,
    selection: ShowSelection,
    onSeeAll: () -> Unit,
    onOpen: (WatchHistoryEntity) -> Unit,
    onRemove: (WatchHistoryEntity) -> Unit,
    onMarkWatched: (WatchHistoryEntity, Int) -> Unit,
) {
    if (rows.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpaceLabel("CONTINUE WATCHING", padded = false)
            Spacer(modifier = Modifier.weight(1f))
            Text(
                "${rows.size}",
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
            )
            IconTextAction(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress(onSeeAll)
                    .padding(start = 12.dp),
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
        if (selection.active) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(rows, key = { "cw-${it.anilistId}" }, contentType = { "continue" }) { watch ->
                    SpacePoster(
                        title = watch.title,
                        imageUrl = watch.coverImageUrl,
                        subtitle = "EP ${watch.episode}",
                        progress = if (watch.durationMs > 0L) {
                            (watch.positionMs.toFloat() / watch.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        wide = true,
                        selected = watch.anilistId in selection.ids,
                        selecting = true,
                        onClick = { selection.onToggle(watch.anilistId) },
                        onLongClick = { selection.onStart(watch.anilistId) },
                    )
                }
            }
        } else {
            ContinueWatchRow(
                entries = rows,
                onOpen = { entry, _ -> onOpen(entry) },
                onRemove = onRemove,
                onMarkWatched = onMarkWatched,
            )
        }
    }
}

private fun summaryFor(entry: WatchHistoryEntity) = AnimeSummary(
    id = entry.anilistId,
    title = entry.title,
    coverImageUrl = entry.coverImageUrl,
    episodes = null,
    format = null,
    averageScore = null,
    malId = entry.malId,
)

@Composable
private fun FavoritesBlock(
    favourites: List<AnimeSummary>,
    linked: Boolean,
    onOpen: (AnimeSummary) -> Unit,
    onBrowse: () -> Unit,
    selection: ShowSelection,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpaceLabel("MY FAVORITES", padded = false)
            Spacer(modifier = Modifier.weight(1f))
            if (favourites.isNotEmpty()) {
                SpaceHeaderChrome {
                    SpaceChromeAction("${favourites.size}")
                }
            }
        }
        if (favourites.isEmpty()) {
            KittyEmptyState(
                title = "Your favorites will gather here",
                body = if (linked) {
                    "Favourite a show on AniList and it will show up in this row."
                } else {
                    "Sign in and your AniList favorites will land here."
                },
                actionLabel = "Browse",
                onAction = onBrowse,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                favourites.forEach { anime ->
                    FavoriteRow(
                        anime = anime,
                        selected = anime.id in selection.ids,
                        selecting = selection.active,
                        onClick = {
                            if (selection.active) selection.onToggle(anime.id) else onOpen(anime)
                        },
                        onLongClick = { selection.onStart(anime.id) },
                    )
                }
            }
        }
    }
}


@Composable
private fun SpacePoster(
    title: String,
    imageUrl: String?,
    subtitle: String,
    progress: Float,
    onClick: () -> Unit,
    wide: Boolean = false,
    selected: Boolean = false,
    selecting: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    widthOverride: Dp? = null,
    heightOverride: Dp? = null,
) {
    val palette = LocalKittyPalette.current
    val width = widthOverride ?: if (wide) 180.dp else 140.dp
    val height = heightOverride ?: if (wide) 102.dp else 80.dp
    val frame by animateColorAsState(
        if (selected) palette.text else Color.Transparent,
        tween(KittyMotion.duration(160)),
        label = "posterFrame",
    )
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .width(width)
            .spaceHold(
                onClick = onClick,
                onLongClick = {
                    if (selecting) onLongClick?.invoke() else menu = true
                },
            )
            .border(1.5.dp, frame, RoundedCornerShape(10.dp))
            .padding(2.dp),
    ) {
        val artShape = RoundedCornerShape(8.dp)
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .then(
                    if (progress > 0f) {
                        Modifier.kittyFloatingChrome(shape = artShape, elevation = 14.dp)
                    } else {
                        Modifier
                            .clip(artShape)
                            .background(palette.text.copy(alpha = 0.05f))
                    },
                ),
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)),
                        ),
                    ),
            )
            if (progress > 0f) {
                StageProgressBar(
                    fraction = progress.coerceIn(0.04f, 1f),
                    barHeight = 3.5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart),
                )
            }
            if (selecting) {
                SelectMark(
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
            site.anikitty.app.ui.components.KittyMenu(
                expanded = menu,
                onDismiss = { menu = false },
                entries = listOf(
                    site.anikitty.app.ui.components.KittyMenuEntry("Open", onClick),
                    site.anikitty.app.ui.components.KittyMenuEntry("Select") {
                        onLongClick?.invoke()
                    },
                ),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            color = palette.text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 14.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = subtitle,
            color = palette.muted,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun FavoriteRow(
    anime: AnimeSummary,
    onClick: () -> Unit,
    selected: Boolean = false,
    selecting: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val score = anime.shownScore
    val stroke by animateColorAsState(
        if (selected) palette.text else palette.text.copy(alpha = 0.08f),
        tween(KittyMotion.duration(160)),
        label = "favStroke",
    )
    var menu by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .spaceHold(
                onClick = onClick,
                onLongClick = {
                    if (selecting) onLongClick?.invoke() else menu = true
                },
            )
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .border(if (selected) 1.5.dp else 0.5.dp, stroke, RoundedCornerShape(12.dp)),
    ) {
        if (!anime.bannerImageUrl.isNullOrBlank()) {
            AsyncImage(
                model = anime.bannerImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = 0.15f },
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Black.copy(alpha = 0.94f), Color.Black.copy(alpha = 0.5f)),
                        ),
                    ),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(0.7f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface),
            ) {
                AsyncImage(
                    model = anime.coverImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selecting) {
                    SelectMark(
                        selected = selected,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                    )
                }
                if (score != null) {
                    val scoreColor = when {
                        score > 75 -> site.anikitty.app.ui.theme.KittyGreen
                        score > 50 -> Color(0xFFA1A1A1)
                        else -> Color(0xFF707070)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.8f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = FluentuiSystemIconsStarFilled,
                                contentDescription = "Score",
                                tint = scoreColor,
                                modifier = Modifier.size(8.dp),
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "$score%",
                                color = palette.text,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = anime.title,
                    color = palette.text,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        letterSpacing = (-0.1).sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val formatText = formatLine(anime.format, anime.episodes)
                if (formatText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatText,
                        color = palette.text.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (anime.genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        anime.genres.take(3).forEach { genre ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.text.copy(alpha = 0.05f))
                                    .border(0.5.dp, palette.text.copy(alpha = 0.06f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = genre,
                                    color = palette.text.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                )
                            }
                        }
                    }
                }
            }
        }
        site.anikitty.app.ui.components.KittyMenu(
            expanded = menu,
            onDismiss = { menu = false },
            entries = listOf(
                site.anikitty.app.ui.components.KittyMenuEntry("Open", onClick),
                site.anikitty.app.ui.components.KittyMenuEntry("Select") {
                    onLongClick?.invoke()
                },
            ),
        )
    }
}

private data class SpaceCard(
    val key: String,
    val title: String,
    val imageUrl: String?,
    val subtitle: String,
    val progress: Float,
    val anime: AnimeSummary,
    /** AniList says an aired episode is past the list progress. */
    val fresh: Boolean = false,
)

private val LIBRARY_CATEGORIES = listOf(
    "Watching",
    "Plan to Watch",
    "Completed",
    "On Hold",
    "Dropped",
    "Favourites",
    "History",
    "Downloads",
)

private fun postersForTab(
    tab: String,
    favourites: List<AnimeSummary>,
    cloudLists: List<AniListMediaListEntry>,
    history: List<WatchHistoryEntity>,
    downloads: List<EpisodeDownloadEntity> = emptyList(),
    sort: String = "newest",
    query: String = "",
): List<SpaceCard> {
    val needle = query.trim()
    fun matches(title: String) = needle.isEmpty() || title.contains(needle, ignoreCase = true)
    fun List<SpaceCard>.ordered(): List<SpaceCard> = when (sort) {
        "alpha" -> sortedBy { it.title.lowercase() }
        "watched" -> sortedByDescending { it.progress }
        // Unscored titles (local history rows) keep their order at the end.
        "score" -> sortedByDescending { it.anime.shownScore ?: -1 }
        "fresh" -> sortedByDescending { it.fresh }
        "airing" -> sortedByDescending { it.anime.status.equals("RELEASING", ignoreCase = true) }
        else -> this
    }
    if (tab == "History") {
        return history.filter { matches(it.title) }.map { entry -> historyCard(entry) }.ordered()
    }
    if (tab == "Downloads") {
        val playing = PlaybackHostHealth.playingHost()
        val covers = history.associate { it.anilistId to it.coverImageUrl }
        val lane = downloads.filter { it.phase == "QUEUED" || it.phase == "RUNNING" }.map { row ->
            LaneCandidate(row.anilistId, row.episode, row.url, row.updatedAtEpochMs)
        }
        return downloads
            .filter { matches(it.title.ifBlank { "Episode ${it.episode}" }) }
            .map { row ->
            val cover = downloadShelfCover(row.anilistId, covers)
            SpaceCard(
                key = "dl-${row.anilistId}-${row.episode}",
                title = row.title.ifBlank { "Episode ${row.episode}" },
                imageUrl = cover,
                subtitle = downloadShelfSubtitle(
                    episode = row.episode,
                    phase = row.phase,
                    percent = row.progressPercent,
                    error = row.error,
                    url = row.url,
                    playingHost = playing,
                    ahead = downloadAhead(row.updatedAtEpochMs, row.anilistId, row.episode, lane),
                ),
                progress = (row.progressPercent / 100f).coerceIn(0f, 1f),
                anime = AnimeSummary(
                    id = row.anilistId,
                    title = row.title.ifBlank { "Episode ${row.episode}" },
                    coverImageUrl = cover,
                    episodes = null,
                    format = null,
                    averageScore = null,
                ),
            )
        }.ordered()
    }
    if (tab == "Favorites" || tab == "Favourites") {
        return favourites.filter { matches(it.title) }.map { anime ->
            SpaceCard(
                key = "fav-${anime.id}",
                title = anime.title,
                imageUrl = anime.bannerImageUrl ?: anime.coverImageUrl,
                subtitle = formatLine(anime.format, anime.episodes).ifBlank { "Anime" },
                progress = 0f,
                anime = anime,
            )
        }.ordered()
    }
    val status = statusForName(tab) ?: return emptyList()
    if (cloudLists.isNotEmpty()) {
        return cloudLists
            .filter { it.status.equals(status, ignoreCase = true) && matches(it.media.title) }
            .map { entry ->
            val total = entry.media.episodes?.takeIf { it > 0 }
            val fraction = if (total != null && entry.progress > 0) {
                (entry.progress.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            SpaceCard(
                key = "list-$status-${entry.media.id}",
                title = entry.media.title,
                imageUrl = entry.media.bannerImageUrl ?: entry.media.coverImageUrl,
                subtitle = if (entry.media.format.equals("MOVIE", ignoreCase = true)) {
                    "Movie"
                } else if (entry.progress > 0) {
                    if (total != null) "EP ${entry.progress} of $total" else "EP ${entry.progress}"
                } else {
                    formatLine(entry.media.format, entry.media.episodes)
                },
                progress = fraction,
                anime = entry.media,
                fresh = libraryHasNewEpisode(entry.progress, entry.media.nextAiring?.episode, entry.media.status, total),
            )
        }.ordered()
    }
    return history
        .filter { it.listStatus.equals(status, ignoreCase = true) && matches(it.title) }
        .map { entry ->
            historyCard(entry).copy(key = "local-$status-${entry.anilistId}")
        }.ordered()
}

private fun historyCard(entry: WatchHistoryEntity) = SpaceCard(
    key = "hist-${entry.anilistId}",
    title = entry.title,
    imageUrl = entry.coverImageUrl,
    subtitle = "EP ${entry.episode}",
    progress = if (entry.durationMs > 0L) {
        (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    },
    anime = AnimeSummary(
        id = entry.anilistId,
        title = entry.title,
        coverImageUrl = entry.coverImageUrl,
        episodes = null,
        format = null,
        averageScore = null,
        malId = entry.malId,
    ),
)

private fun tabCount(
    tab: String,
    favourites: List<AnimeSummary>,
    cloudLists: List<AniListMediaListEntry>,
    history: List<WatchHistoryEntity>,
    downloads: List<EpisodeDownloadEntity> = emptyList(),
): Int {
    if (tab == "History") return history.size
    if (tab == "Downloads") return downloads.size
    if (tab == "Favorites" || tab == "Favourites") return favourites.size
    val status = statusForName(tab) ?: return 0
    return if (cloudLists.isNotEmpty()) {
        cloudLists.count { it.status.equals(status, ignoreCase = true) }
    } else {
        history.count { it.listStatus.equals(status, ignoreCase = true) }
    }
}

private fun listStatusName(status: String): String = when (status.uppercase()) {
    "CURRENT" -> "Watching"
    "REPEATING" -> "Rewatching"
    "PLANNING" -> "Planning"
    "PAUSED" -> "Paused"
    "COMPLETED" -> "Completed"
    "DROPPED" -> "Dropped"
    else -> status
}

private fun statusForName(name: String): String? = when (name) {
    "Watching" -> "CURRENT"
    "Rewatching" -> "REPEATING"
    "Planning", "Plan to Watch" -> "PLANNING"
    "Paused", "On Hold" -> "PAUSED"
    "Completed" -> "COMPLETED"
    "Dropped" -> "DROPPED"
    else -> null
}

private fun tabForLibraryFilter(filter: String): String = when (filter) {
    "watching" -> "Watching"
    "plan" -> "Plan to Watch"
    "paused" -> "On Hold"
    "done" -> "Completed"
    "dropped" -> "Dropped"
    "favourites" -> "Favourites"
    "history" -> "History"
    "downloads" -> "Downloads"
    else -> "Watching"
}

private fun formatLine(format: String?, episodes: Int?): String {
    val label = when (format?.uppercase()) {
        "MOVIE" -> "Movie"
        "TV" -> "TV"
        "TV_SHORT" -> "Short"
        "OVA" -> "OVA"
        "ONA" -> "ONA"
        "SPECIAL" -> "Special"
        "MUSIC" -> "Music"
        null, "" -> ""
        else -> format
    }
    val count = if (!format.equals("MOVIE", ignoreCase = true)) episodes?.takeIf { it > 0 } else null
    return listOfNotNull(label.takeIf { it.isNotEmpty() }, count?.let { "$it Eps" }).joinToString(" • ")
}

private class ShowSelection(
    val active: Boolean,
    val ids: Set<Int>,
    val onToggle: (Int) -> Unit,
    val onStart: (Int) -> Unit,
)

@Composable
private fun WatchSelectBar(
    count: Int,
    busy: Boolean,
    note: String?,
    onWatched: () -> Unit,
    onNotWatched: () -> Unit,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
    onMove: ((String) -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val ready = count > 0 && !busy
    Column(
        modifier = modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 16.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    busy -> "Updating…"
                    count == 1 -> "1 selected"
                    else -> "$count selected"
                },
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
            SpaceHeaderChrome {
                SpaceChromeAction(
                    "All",
                    onClick = if (busy) null else onAll,
                    enabled = !busy,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Not watched",
                color = if (ready) palette.text else palette.faint,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                    .then(if (ready) Modifier.spacePress(onNotWatched) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
            Text(
                text = "Watched",
                color = if (ready) Color.Black else palette.faint,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (ready) Color.White else palette.text.copy(alpha = 0.12f))
                    .border(
                        0.5.dp,
                        if (ready) Color.White.copy(alpha = 0.55f) else Color.Transparent,
                        RoundedCornerShape(999.dp),
                    )
                    .then(if (ready) Modifier.spacePress(onWatched) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
        }
        if (onMove != null) {
            // Quick status change for the whole selection.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Move to",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 6.dp, end = 2.dp),
                )
                LibraryMoveTargets.forEach { (status, label) ->
                    IconTextAction(
                        Icons.AutoMirrored.Outlined.DriveFileMove,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                            .then(if (ready) Modifier.spacePress { onMove(status) } else Modifier)
                            .semantics { contentDescription = "Move selected to $label" }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        tint = if (ready) palette.text else palette.faint,
                    ) {
                        Text(
                            text = label,
                            color = if (ready) palette.text else palette.faint,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
        if (!note.isNullOrBlank()) {
            Text(
                note,
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun SelectMark(selected: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) palette.text else Color.Black.copy(alpha = 0.45f))
            .border(1.5.dp, palette.text, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = palette.onAccent,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.spaceHold(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(KittyMotion.duration(140)),
        label = "hold",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.combinedClickable(
        interactionSource = interaction,
        indication = null,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

/**
 * Library row from the approved preview: poster, title, the shelf line
 * ("EP 7 of 12"), a green progress bar when started, then score ★ and a chevron.
 * #101010 card with a #292929 hairline; springs on press, long-press selects.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryListRow(
    title: String,
    imageUrl: String?,
    subtitle: String?,
    progress: Float,
    score: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    fresh: Boolean = false,
) {
    val palette = LocalKittyPalette.current
    // library.jpg row: 6dp radius, 5dp inset, 77x59dp art (4dp), 16sp title,
    // 14sp shelf line, 4dp green bar, "8.7 ★" 16sp and a #A1A1A1 chevron.
    val shape = RoundedCornerShape(6.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.98f else 1f,
        animationSpec = site.anikitty.app.ui.theme.KittySpring.press(),
        label = "libraryRowPress",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                if (selected) site.anikitty.app.ui.theme.KittySurfaces.pressed
                else site.anikitty.app.ui.theme.KittySurfaces.card,
            )
            .border(
                1.dp,
                if (selected) Color.White else site.anikitty.app.ui.theme.KittySurfaces.hairline,
                shape,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(start = 5.dp, top = 5.dp, bottom = 5.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 77.dp, height = 59.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                KittyImage(
                    url = imageUrl,
                    contentDescription = null,
                    widthPx = 288,
                    heightPx = 192,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, end = 10.dp),
        ) {
            Text(
                title,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = Color(0xFFA1A1A1),
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (fresh) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(site.anikitty.app.ui.theme.KittyGreen),
                    )
                    Text(
                        "New episode",
                        color = Color(0xFFA1A1A1),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            if (progress > 0f) {
                StageProgressBar(
                    fraction = progress,
                    barHeight = 4.dp,
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .fillMaxWidth(0.86f),
                )
            }
        }
        score?.takeIf { it > 0 }?.let {
            Text(
                "%.1f".format(java.util.Locale.US, it / 10.0),
                color = palette.text,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
            )
            Icon(
                FluentuiSystemIconsStarFilled,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.padding(start = 4.dp, end = 8.dp).size(15.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFFA1A1A1),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Background lane for deletes that wait out an Undo window. */
private val DownloadDeleteScope = kotlinx.coroutines.CoroutineScope(
    kotlinx.coroutines.SupervisorJob() + Dispatchers.IO,
)

internal fun downloadUndoMessage(count: Int): String =
    if (count == 1) "Removed 1 download" else "Removed $count downloads"
