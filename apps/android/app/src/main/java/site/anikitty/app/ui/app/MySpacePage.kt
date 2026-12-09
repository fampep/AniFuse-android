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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.ColumnScope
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
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.key
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.local.continueQueue
import site.anikitty.app.data.local.markEpisode
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.KittyGlassFillStrong
import site.anikitty.app.ui.theme.KittyGlassStroke
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMotion
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.data.net.runCatchingCancellable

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
    onOpenMangaLibrary: () -> Unit = {},
    manga: MangaCatalog,
    onOpenHistory: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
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
    val historyNow by androidx.compose.runtime.rememberUpdatedState(history)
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
            if (DownloadPrefs.autoDelete(context)) {
                val finished = historyNow.associate { it.anilistId to it.episodesFinished() }
                val done = watchedDownloads(downloads, finished)
                if (done.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        done.forEach { row -> runCatching { EpisodeDownloads.remove(context, row) } }
                    }
                    val gone = done.map { it.anilistId to it.episode }.toSet()
                    downloads = downloads.filterNot { (it.anilistId to it.episode) in gone }
                }
            }
            delay(2_400L)
        }
    }
    var selectedTab by rememberSaveable(libraryFilter) {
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
            // List changes go to MyAnimeList through the offline queue (when connected).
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
                    val plan = mySpaceCompletedPushPlan(progress, knownEpisodes)
                    // Queued is offline success — SYNC · N owns it.
                    sync.pushProgress(id, plan.episode, plan.totalEpisodes)
                } else {
                    // Local-first — shelves + Room commit before the MyAnimeList delete.
                    // The row is gone after this, so hand the MAL id over directly.
                    val malId = fromHistory?.malId ?: anime?.malId
                    historyDao.delete(id)
                    updated.removeAll { it.media.id == id }
                    removed += id
                    sync.pushDelete(id, malId)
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
                bulkNote = "Could not update $remoteFailed on MyAnimeList"
            }
        }
    }

    /** Select bar "Move to": local rows first, then MyAnimeList through the offline queue. */
    fun moveSelected(status: String) {
        if (demo) return
        val ids = selectedIds.toList()
        if (ids.isEmpty() || bulkBusy) return
        bulkBusy = true
        bulkNote = null
        scope.launch {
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
                sync.pushListStatus(id, status, progress, fromList?.media?.episodes)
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
                        val prior = listStatus ?: localStatus
                        if (prior != null) {
                            if (listStatus != null && index >= 0) restored[index] = restored[index].copy(status = listStatus)
                            val row = restored.getOrNull(index)
                            val episodes = row?.progress ?: historyDao.get(id)?.episodesFinished() ?: 0
                            sync.pushListStatus(id, prior, episodes, row?.media?.episodes)
                        } else {
                            // It was not on the list before the move: take it back off.
                            if (index >= 0) restored.removeAt(index)
                            sync.pushDelete(id)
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
                favourites = runCatchingCancellable { aniList.favourites(token, userId = offlineId) }
                    .getOrDefault(favourites)
            }
            val profile = runCatchingCancellable { aniList.viewer(token) }.getOrNull()
                ?: return@LaunchedEffect
            viewer = profile
            val remoteFavs = runCatchingCancellable { aniList.favourites(token, userId = profile.id) }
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

    // UI v3 weekly goal ring: episodes marked watched over the last 7 days,
    // read from the watch_daily rollup so the ledger is not scanned.
    var weekEpisodes by remember { mutableStateOf(0) }
    LaunchedEffect(history) {
        val from = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        weekEpisodes = withContext(Dispatchers.IO) {
            runCatchingCancellable { historyDao.dailySince(from).sumOf { it.episodes } }.getOrDefault(0)
        }
    }

    // Sort / filter / grid tools now live on the header row, so the menu is
    // owned here instead of inside CloudSyncBlock.
    var toolsOpen by remember { mutableStateOf(false) }
    val tools = buildList<KittyMenuEntry> {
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
        add(KittyMenuEntry("Manga library", onOpenMangaLibrary))
        add(KittyMenuEntry("Airing reminders", onOpenReminders))
        if (!demo && site.anikitty.app.data.mal.MalAccount.isConnected) {
            add(KittyMenuEntry("Sync MyAnimeList") { site.anikitty.app.data.mal.MalAccount.pullNow() })
            add(KittyMenuEntry("Use MyAnimeList as-is…") { site.anikitty.app.data.mal.MalAccount.startOverwrite() })
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalKittyPalette.current.page),
    ) {
        val malSync by site.anikitty.app.data.mal.MalAccount.state.collectAsState()
        // Pull down to sync with MyAnimeList (sends queued changes first).
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = malSync.busy,
            onRefresh = { if (!demo) site.anikitty.app.data.mal.MalAccount.pullNow() },
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = WideColumnCap)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = if (selecting) 176.dp else 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "manga-library") {
                val mangaRows by manga.visibleProgress.collectAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(KittyMono.Coal)
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(12.dp))
                        .spacePress(onOpenMangaLibrary)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Manga & manhwa", style = KittyType.button, color = LocalKittyPalette.current.text)
                        Text(
                            text = if (mangaRows.isEmpty()) {
                                "Nothing in progress yet"
                            } else {
                                "${mangaRows.size} in progress"
                            },
                            style = KittyType.meta,
                            color = LocalKittyPalette.current.muted,
                        )
                    }
                    Icon(
                        V3Icons.ChevronRight,
                        contentDescription = null,
                        tint = LocalKittyPalette.current.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            item {
                // UI v3: title + count line with the sort/grid tools on the right,
                // then the weekly goal card 2dp under it.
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
                        actions = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box {
                                    LibraryToolButton(
                                        contentDescription = "Sort and filter",
                                        onClick = { toolsOpen = true },
                                        marked = librarySort != "newest" || libraryQuery.isNotEmpty(),
                                    ) {
                                        Icon(
                                            V3Icons.Sort,
                                            contentDescription = null,
                                            tint = Color(0xFFBDBDBD),
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    KittyMenu(
                                        expanded = toolsOpen,
                                        onDismiss = { toolsOpen = false },
                                        entries = tools,
                                    )
                                }
                                LibraryToolButton(
                                    contentDescription = if (libraryGrid) "Show as list" else "Show as grid",
                                    onClick = { libraryGrid = !libraryGrid },
                                ) {
                                    Icon(
                                        if (libraryGrid) {
                                            androidx.compose.material.icons.Icons.AutoMirrored.Rounded.List
                                        } else {
                                            V3Icons.Grid
                                        },
                                        contentDescription = null,
                                        tint = Color(0xFFBDBDBD),
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        },
                    )
                    if (!glassSyncLabel.isNullOrBlank() && glassSyncLabel != "Connected") {
                        SpaceStatusChip(glassSyncLabel)
                    }
                    LibraryWeeklyGoalCard(
                        episodes = weekEpisodes,
                        goal = LIBRARY_WEEK_GOAL_EPISODES,
                        onClick = onOpenStats,
                    )
                }
            }
            if (filterOpen || libraryQuery.isNotEmpty()) {
                item(key = "library-filter") {
                    LibraryFilterField(query = libraryQuery, onQuery = { libraryQuery = it })
                }
            }

            if (!demo) {
                item(key = "mal-moved") { MalMovedNotice() }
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
                    onConnect = { site.anikitty.app.data.mal.MalAccount.connect(context) },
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
        }
        if (!demo) MalOverwriteDialog()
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
    val mal by site.anikitty.app.data.mal.MalAccount.state.collectAsState()
    val malPending by site.anikitty.app.data.mal.MalAccount.pendingCount.collectAsState()
    val malReady = site.anikitty.app.data.mal.MalAccount.isConfigured()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!linked && (demo || malReady)) {
            // Honest state: MyAnimeList sync status, or local shelf until it is
            // connected. UI v3 card: 12dp on a #292929 edge, a 12.5sp/650 title
            // over a 10.5sp Ash detail line and a v3 chevron.
            val cardShape = RoundedCornerShape(12.dp)
            val title = when {
                demo -> "Demo library"
                mal.connected && mal.busy -> "Syncing with MyAnimeList…"
                mal.connected && malPending > 0 -> "MyAnimeList"
                mal.connected -> "Synced with MyAnimeList"
                else -> "Local shelf"
            }
            val detail = when {
                demo -> "Not your MyAnimeList account."
                mal.connected && mal.busy -> mal.name?.let { "@$it" } ?: "MyAnimeList"
                mal.connected && malPending > 0 -> "$malPending to send"
                mal.connected -> mal.name?.let { "@$it" }
                else -> "Connect MyAnimeList to sync"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LibraryGutter)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(cardShape)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, cardShape)
                    .then(
                        when {
                            demo -> Modifier
                            mal.connected -> Modifier.spacePress { if (!mal.busy) site.anikitty.app.data.mal.MalAccount.pullNow() }
                            else -> Modifier.spacePress(onConnect)
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = KittyMono.White,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight(650),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!detail.isNullOrBlank()) {
                        Text(
                            text = detail,
                            color = KittyMono.Ash,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                if (!demo) {
                    Icon(
                        V3Icons.ChevronRight,
                        contentDescription = null,
                        tint = KittyMono.Ash,
                        modifier = Modifier.size(16.dp),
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
            // UI v3 pill row: status pills scroll edge to edge; the sort and
            // grid tools now sit on the header title row.
            LazyRow(
                contentPadding = PaddingValues(start = LibraryGutter, end = LibraryGutter),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(tabs, key = { it }, contentType = { "chip" }) { tab ->
                    LibraryTabPill(
                        label = libraryTabLabel(tab),
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            if (selectedTab == "Downloads") {
                OfflineDownloadsShelf(
                    downloads = downloads,
                    history = history,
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
                        // The phone list and poster grid on every width. The grid tool
                        // shows 3 portrait posters across on a phone, 5 on a tablet.
                        val columns = if (maxWidth >= 700.dp) 5 else 3
                        // Long lists reveal 60 at a time (grid and list) so the column stays light.
                        var shown by remember(selectedTab, row.size) { mutableStateOf(60) }
                        val showMore: @Composable ColumnScope.() -> Unit = {
                            if (row.size > shown) {
                                Text(
                                    "Show ${minOf(60, row.size - shown)} more · ${row.size} in $selectedTab",
                                    color = KittyMono.Black,
                                    style = KittyType.chip,
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(top = 6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(KittyMono.White)
                                        .spacePress { shown += 60 }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                        if (grid) {
                            val gap = if (columns > 3) 10.dp else 8.dp
                            val pad = LibraryGutter
                            val cell = (maxWidth - pad * 2 - gap * (columns - 1)) / columns
                            Column(
                                modifier = Modifier.padding(horizontal = pad),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                row.take(shown).chunked(columns).forEach { pair ->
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
                                                heightOverride = cell * 1.42f,
                                            )
                                        }
                                        repeat(columns - pair.size) {
                                            Spacer(Modifier.width(cell))
                                        }
                                    }
                                }
                                showMore()
                            }
                        } else {
                            // UI v3 library list: one #101010 row per title on a
                            // #1F1F1F edge, 11dp apart.
                            // MAL (Tenrai) fills a missing score/cover for rows AniList did not
                            // describe; a few gap rows are fetched once, the rest comes from cache.
                            val tenraiRows = rememberTenraiCards(row.take(shown).map { it.anime }, warm = true)
                                .associateBy { it.id }
                            Column(
                                modifier = Modifier.padding(horizontal = LibraryGutter),
                                verticalArrangement = Arrangement.spacedBy(11.dp),
                            ) {
                                row.take(shown).forEach { card ->
                                    val mal = tenraiRows[card.anime.id] ?: card.anime
                                    key("cloud-${card.key}") {
                                        LibraryListRow(
                                            title = card.title,
                                            imageUrl = card.imageUrl?.takeIf { it.isNotBlank() } ?: mal.coverImageUrl,
                                            subtitle = listOfNotNull(
                                                card.subtitle.takeIf { it.isNotBlank() },
                                                (mal.malRank ?: card.anime.malRank)?.takeIf { it > 0 }?.let { "MAL #$it" },
                                            ).joinToString(" · ").takeIf { it.isNotBlank() },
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
                                showMore()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** UI v3 weekly goal: episodes marked watched this week against a 5-episode goal. */
private const val LIBRARY_WEEK_GOAL_EPISODES = 5

/**
 * UI v3 weekly goal card: 46dp ring (green arc on a #292929 track) with the
 * "3/5" label, "Weekly goal" + a 10.5sp Ash fact line, and a chevron.
 */
@Composable
private fun LibraryWeeklyGoalCard(
    episodes: Int,
    goal: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(13.dp)
    val fraction = if (goal <= 0) 0f else (episodes.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    val sweep by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(KittyMotion.duration(240)),
        label = "libraryWeekGoal",
    )
    val left = (goal - episodes).coerceAtLeast(0)
    val fact = if (left == 0) {
        "$episodes of $goal episodes · goal met"
    } else {
        "$episodes of $goal episodes · $left to go"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, start = LibraryGutter, end = LibraryGutter)
            .clip(shape)
            .background(KittyGlassFillStrong)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(
            modifier = Modifier.size(46.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 4.dp.toPx()
                val inset = w / 2f
                val arcSize = Size(size.width - w, size.height - w)
                drawArc(
                    color = KittyMono.Line,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(w),
                )
                if (sweep > 0f) {
                    drawArc(
                        color = KittyGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(w, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                "$episodes/$goal",
                color = KittyMono.White,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight(750),
                maxLines = 1,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Weekly goal",
                color = KittyMono.White,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight(700),
                maxLines = 1,
            )
            Text(
                fact,
                color = KittyMono.Ash,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Icon(
            V3Icons.ChevronRight,
            contentDescription = null,
            tint = KittyMono.Ash,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun OfflineDownloadsShelf(
    downloads: List<EpisodeDownloadEntity>,
    history: List<WatchHistoryEntity>,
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
    // Episode-keyed selection (anilistId:episode), not the show-level one the
    // library uses — a long-press here selects one download, not the whole show.
    var dlSelectedIds by remember { mutableStateOf(setOf<String>()) }
    var dlSelecting by remember { mutableStateOf(false) }
    val finished = history.associate { it.anilistId to it.episodesFinished() }
    DownloadsManager(
        downloads = downloads,
        covers = downloads.associate { it.anilistId to downloadShelfCover(it.anilistId, covers) },
        finished = finished,
        usedBytes = used,
        freeBytes = free,
        subtitleFor = { row ->
            downloadShelfSubtitle(
                episode = row.episode,
                phase = row.phase,
                percent = row.progressPercent,
                error = row.error,
                url = row.url,
                playingHost = playing,
                ahead = downloadAhead(row.updatedAtEpochMs, row.anilistId, row.episode, lane),
            )
        },
        selectedIds = dlSelectedIds,
        selecting = dlSelecting,
        onRowLongPress = { row ->
            val key = "${row.anilistId}:${row.episode}"
            dlSelecting = true
            dlSelectedIds = if (key in dlSelectedIds) dlSelectedIds - key else dlSelectedIds + key
        },
        onRowTapWhileSelecting = { row ->
            val key = "${row.anilistId}:${row.episode}"
            dlSelectedIds = if (key in dlSelectedIds) dlSelectedIds - key else dlSelectedIds + key
        },
        onPlay = { row -> onOpenDownload(row.anilistId, row.episode, row.title) },
        onRetry = onRetryDownload,
        onCancel = onRemoveDownload,
        onDelete = { row -> onRemoveDownloadsLater(listOf(row)) },
        onClearWatched = onRemoveDownloadsLater,
        onDeleteSelected = { rows -> onRemoveDownloadsLater(rows) },
        onCancelSelection = {
            dlSelectedIds = emptySet()
            dlSelecting = false
        },
    )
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
                items(rows.distinctBy { "cw-${it.anilistId}" }, key = { "cw-${it.anilistId}" }, contentType = { "continue" }) { watch ->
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
                    "Favourites came from AniList, and MyAnimeList has none for apps."
                } else {
                    "Favourites came from AniList, and MyAnimeList has none for apps."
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
    // UI v3 grid cell: no card behind the poster — 8dp art on a 1dp #292929
    // edge (white while selected), a 12sp/650 title and a 10.5sp Ash fact line.
    val width = widthOverride ?: if (wide) 180.dp else 140.dp
    val height = heightOverride ?: if (wide) 102.dp else 80.dp
    val artShape = RoundedCornerShape(8.dp)
    val frame by animateColorAsState(
        if (selected) KittyMono.White else KittyMono.Line,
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
            ),
    ) {
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(artShape)
                .background(KittyMono.Coal)
                .border(1.dp, frame, artShape),
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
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
            color = KittyMono.White,
            style = KittyType.cardTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = KittyMono.Ash,
            style = KittyType.meta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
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
    // UI v3 row: 12dp card on a #292929 edge (white while selected), 8dp cover,
    // a 12.5sp/650 title, a 10.5sp Ash fact line and v3 genre chips.
    val score = anime.shownScore
    val shape = RoundedCornerShape(12.dp)
    val stroke by animateColorAsState(
        if (selected) KittyMono.White else KittyMono.Line,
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
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, stroke, shape),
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
                    .background(KittyMono.Carbon),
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
                    // Monochrome score plate: the accent never tints an icon.
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.8f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$score%",
                            color = KittyMono.Silver,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight(600),
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = V3Icons.Star,
                            contentDescription = "Score",
                            tint = KittyMono.Ash,
                            modifier = Modifier
                                .padding(start = 3.dp)
                                .size(9.5.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = anime.title,
                    color = KittyMono.White,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight(650),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val formatText = formatLine(anime.format, anime.episodes)
                if (formatText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatText,
                        color = KittyMono.Ash,
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (anime.genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        anime.genres.take(3).forEach { genre ->
                            // UI v3 chip: 11/600, 1dp #292929 over a 2% white wash.
                            val chipShape = RoundedCornerShape(999.dp)
                            Box(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(KittyMono.White.copy(alpha = 0.02f))
                                    .border(1.dp, KittyMono.Line, chipShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = genre,
                                    color = KittyMono.Silver,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight(600),
                                    maxLines = 1,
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
    val ready = count > 0 && !busy
    // UI v3 glass bar: KittyGlassFillStrong, 1dp KittyGlassStroke, 22dp radius.
    val barShape = RoundedCornerShape(22.dp)
    val pill = RoundedCornerShape(999.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 14.dp, shape = barShape)
            .clip(barShape)
            .background(KittyGlassFillStrong)
            .border(1.dp, KittyGlassStroke, barShape)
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
                color = KittyMono.White,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight(650),
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
            // Outlined ghost: 1dp #292929, 12.5/650 Silver label, 48dp target.
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .then(if (busy) Modifier else Modifier.spacePress(onAll)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(pill)
                        .border(1.dp, KittyMono.Line, pill)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "All",
                        color = if (busy) KittyMono.Ash else KittyMono.Silver,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight(650),
                        maxLines = 1,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Ghost: "Not watched" — 1dp #292929, 12.5/650 Silver label.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .then(if (ready) Modifier.spacePress(onNotWatched) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(pill)
                        .border(1.dp, if (ready) KittyMono.Line else KittyMono.LineSoft, pill),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Not watched",
                        color = if (ready) KittyMono.Silver else KittyMono.Ash,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight(650),
                        maxLines = 1,
                    )
                }
            }
            // The one primary action: a solid white pill with an ink label.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .then(if (ready) Modifier.spacePress(onWatched) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(pill)
                        .background(
                            if (ready) KittyMono.White else KittyMono.White.copy(alpha = 0.12f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Watched",
                        color = if (ready) KittyMono.Black else KittyMono.Ash,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight(650),
                        maxLines = 1,
                    )
                }
            }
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
                    text = "Move to",
                    color = KittyMono.Ash,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight(600),
                    modifier = Modifier.padding(start = 6.dp, end = 2.dp),
                )
                LibraryMoveTargets.forEach { (status, label) ->
                    // Outlined ghost pill inside a 48dp touch target.
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .then(if (ready) Modifier.spacePress { onMove(status) } else Modifier)
                            .semantics { contentDescription = "Move selected to $label" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(pill)
                                .border(1.dp, KittyMono.Line, pill)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconTextAction(
                                Icons.AutoMirrored.Outlined.DriveFileMove,
                                iconSize = 14.dp,
                                tint = if (ready) KittyMono.Silver else KittyMono.Ash,
                            ) {
                                Text(
                                    text = label,
                                    color = if (ready) KittyMono.Silver else KittyMono.Ash,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight(650),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (!note.isNullOrBlank()) {
            Text(
                text = note,
                color = KittyMono.Silver,
                fontSize = 11.sp,
                lineHeight = 15.sp,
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
 * UI v3 library row: 78x44dp art on a #101010 card with a #1F1F1F edge, the
 * 12.5sp title, one 10.5sp fact line ("EP 7 of 12 · new episode"), a 3dp green
 * bar when started and "8.7 ★" on the right. Springs on press, long-press selects.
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
    // UI v3: 12dp radius, 10dp inset, 78x44dp art (6dp), 12.5sp/650 title,
    // 10.5sp Ash fact line, 3dp green bar, "8.7 ★" 11sp/700 in Silver.
    val shape = RoundedCornerShape(12.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.98f else 1f,
        animationSpec = site.anikitty.app.ui.theme.KittySpring.press(),
        label = "libraryRowPress",
    )
    // "New episode" rides on the fact line in v3 instead of its own row.
    val factLine = when {
        !subtitle.isNullOrBlank() && fresh -> "$subtitle · new episode"
        !subtitle.isNullOrBlank() -> subtitle
        fresh -> "New episode"
        else -> null
    }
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
                else KittyMono.Coal,
            )
            .border(
                1.dp,
                if (selected) KittyMono.White else KittyMono.LineSoft,
                shape,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 78.dp, height = 44.dp)
                .clip(RoundedCornerShape(6.dp))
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
                .padding(start = 10.dp, end = 10.dp),
        ) {
            Text(
                title,
                color = KittyMono.White,
                fontWeight = FontWeight(650),
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (factLine != null) {
                Text(
                    factLine,
                    color = KittyMono.Ash,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (progress > 0f) {
                StageProgressBar(
                    fraction = progress,
                    barHeight = 3.dp,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth(),
                )
            }
        }
        score?.takeIf { it > 0 }?.let {
            Text(
                "%.1f".format(java.util.Locale.US, it / 10.0),
                color = KittyMono.Silver,
                fontWeight = FontWeight(700),
                fontSize = 11.sp,
                maxLines = 1,
            )
            Icon(
                V3Icons.Star,
                contentDescription = null,
                tint = KittyMono.Ash,
                modifier = Modifier.padding(start = 3.dp).size(9.5.dp),
            )
        }
    }
}

/** Background lane for deletes that wait out an Undo window. */
private val DownloadDeleteScope = kotlinx.coroutines.CoroutineScope(
    kotlinx.coroutines.SupervisorJob() + Dispatchers.IO,
)

internal fun downloadUndoMessage(count: Int): String =
    if (count == 1) "Removed 1 download" else "Removed $count downloads"
