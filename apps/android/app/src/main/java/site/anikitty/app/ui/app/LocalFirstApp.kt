// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.room.withTransaction
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import site.anikitty.app.data.anifuse.AnifuseApi
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.tmdb.TmdbCatalog
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AniListAuthStore
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.tenrai.withTenrai
import site.anikitty.app.data.episodeCountLabel
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.data.anilist.AniListSync
import site.anikitty.app.data.anilist.AniListSyncPhase
import site.anikitty.app.data.anilist.aniListFavouriteOptimistic
import site.anikitty.app.data.anilist.aniListSyncResultLabel
import site.anikitty.app.data.anilist.anilistShouldStampSyncFailure
import site.anikitty.app.data.anilist.AnimeEpisodeItem
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.ContinueHidden
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.local.continueCue
import site.anikitty.app.data.local.continueQueue
import site.anikitty.app.data.local.markEpisode
import site.anikitty.app.data.local.AutoMarkDecision
import site.anikitty.app.data.local.autoMarkDecision
import site.anikitty.app.data.local.shouldMarkWatched
import site.anikitty.app.data.local.touchFromCatalog
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.ServerCatalog
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsHomeFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsHomeOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsSearchSparkleFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsSearchSparkleOutline
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.components.KittyBottomNav
import site.anikitty.app.ui.components.LocalPosterFlight
import site.anikitty.app.ui.components.LocalPosterMotion
import site.anikitty.app.ui.components.PosterFlight
import site.anikitty.app.ui.components.PosterMotion
import site.anikitty.app.ui.components.KittyDock
import site.anikitty.app.ui.components.rememberDockScroll
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyNavTab
import site.anikitty.app.cast.CAST_AWAY_STANDBY_WARM_INTERVAL_MS
import site.anikitty.app.cast.CastAwayBinge
import site.anikitty.app.cast.CastAwayHandoff
import site.anikitty.app.cast.CastAwayHandoffPrefs
import site.anikitty.app.cast.CastAwayStandbyKeeper
import site.anikitty.app.cast.castAwayCapturePrefs
import site.anikitty.app.cast.castAwayFailoverIndices
import site.anikitty.app.cast.castAwayLaneHoldsUrl
import site.anikitty.app.cast.castAwayMaySoftReplace
import site.anikitty.app.cast.castAwaySoftReplaceHotHost
import site.anikitty.app.cast.castAwaySoftReplacePrepareHit
import site.anikitty.app.cast.castAwaySoftReplaceSkipPrefetch
import site.anikitty.app.cast.castAwayPrepareSource
import site.anikitty.app.cast.castAwayQueueLoadOrder
import site.anikitty.app.cast.castSoftReplaceMaxHeight
import site.anikitty.app.cast.CastLifetime
import site.anikitty.app.cast.CastNowPlaying
import site.anikitty.app.cast.CastNowPlayingSnapshot
import site.anikitty.app.cast.CastPlaybackService
import site.anikitty.app.cast.CastProgressTarget
import site.anikitty.app.cast.CastResumeRoute
import site.anikitty.app.cast.CastSessionHelper
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.PlayableWarmCache
import site.anikitty.app.data.servers.SubtitleLibrary
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.data.skip.chooseSkip
import site.anikitty.app.data.skip.malIdFromTitleHint
import site.anikitty.app.ui.cast.CastMiniControllerHost
import site.anikitty.app.ui.player.PlayerScreen
import site.anikitty.app.ui.player.abrNetworkClassFor
import site.anikitty.app.ui.tv.TvShell
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.theme.KittyAccent
import site.anikitty.app.ui.theme.KittyAtmosphere
import site.anikitty.app.ui.theme.KittyFaint
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.demo.DemoLibrary
import site.anikitty.app.data.local.applyWatchImport
import site.anikitty.app.data.local.readWatchProgressBackup
import site.anikitty.app.data.local.shareWatchProgress
import site.anikitty.app.data.local.watchImportSummary
import site.anikitty.app.ui.components.OfflinePill
import site.anikitty.app.ui.components.ProvideStageChrome
import site.anikitty.app.ui.components.STAGE_EDGE_LEFT
import site.anikitty.app.ui.components.STAGE_EDGE_RIGHT
import site.anikitty.app.ui.components.StageBackBridge
import site.anikitty.app.ui.components.StageBackPose
import site.anikitty.app.ui.components.stageBackPose
import site.anikitty.app.ui.components.stageHazeSource
import site.anikitty.app.ui.components.stagePredictive
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.components.stageDockGlass
import site.anikitty.app.ui.icons.FluentuiSystemIconsChatOutline
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.KittyTransition
import site.anikitty.app.ui.theme.kittyStateSpec
import site.anikitty.app.ui.theme.KittyOnAccent
import site.anikitty.app.ui.theme.KittyOutlineSoft
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittySurface
import site.anikitty.app.ui.theme.KittySurfaceElevated
import site.anikitty.app.ui.theme.KittyText
import site.anikitty.app.ui.theme.kittyPageBrush
import androidx.compose.runtime.produceState
import kotlinx.coroutines.flow.first
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaChapter
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.ui.manga.MangaBrowsePage
import site.anikitty.app.ui.manga.MangaLibraryPage
import site.anikitty.app.ui.manga.MangaDetailPage
import site.anikitty.app.ui.manga.MangaReaderScreen
import site.anikitty.app.ui.manga.MangaSourcesPage
import site.anikitty.app.ui.manga.HomeMangaShelf

private fun screenDepth(screen: Screen): Int = when (screen) {
    Screen.Tabs -> 0
    is Screen.Player -> 2
    is Screen.MangaReader -> 2
    else -> 1
}

private sealed class Screen {
    data object Tabs : Screen()
    data class Detail(
        val anime: AnimeSummary,
        val startEpisode: Int? = null,
        val autoPlay: Boolean = false,
        val openComments: Boolean = false,
    ) : Screen()
    data class Player(
        val anime: AnimeSummary,
        val episode: Int,
        val sources: List<PlayableSource>,
    ) : Screen()
    data object Schedule : Screen()
    data object Builds : Screen()
    data object Changelog : Screen()
    data object Continue : Screen()
    data object Providers : Screen()
    data object Inbox : Screen()
    data object Upcoming : Screen()
    data object Forum : Screen()
    data object Diagnostics : Screen()
    data object Stats : Screen()
    data object Reminders : Screen()
    data object Snapshots : Screen()
    data object PeopleSearch : Screen()
    data class Person(val malId: Int) : Screen()
    data class Character(val malId: Int) : Screen()
    data class TmdbPerson(val tmdbId: Int) : Screen()
    data class Browse(val chart: String) : Screen()
    data object Manga : Screen()
    data object MangaSources : Screen()
    data object MangaLibrary : Screen()
    data class MangaDetail(val manga: MangaSummary) : Screen()
    data class MangaReader(
        val manga: MangaSummary,
        val chapters: List<MangaChapter>,
        val chapter: MangaChapter,
    ) : Screen()
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LocalFirstApp(
    aniList: AniListClient,
    aniListAuth: AniListAuthStore,
    aniListSync: AniListSync,
    historyDao: WatchHistoryDao,
    streamServers: ServerCatalog,
    manga: MangaCatalog,
    anifuseApi: AnifuseApi,
    anifuseStore: AnifuseApiStore,
    accountLabel: String,
    pendingAniListToken: String? = null,
    pendingAniListError: String? = null,
    onConsumedAniListToken: () -> Unit = {},
    onAniListReady: () -> Unit = {},
    onSignOut: () -> Unit,
    demo: Boolean = false,
    accountStore: site.anikitty.app.data.account.AccountStore? = null,
    accountApi: site.anikitty.app.data.account.AccountApi? = null,
    accountSync: site.anikitty.app.data.account.AccountSync? = null,
    onAccountSignOut: () -> Unit = {},
    pendingTitleId: Int? = null,
    pendingEpisode: Int? = null,
    onConsumedPendingTitle: () -> Unit = {},
) {
    val context = LocalContext.current
    ContinueHidden.install(context)
    val homeLayout = remember { HomeLayoutStore(context) }
    // Tab survives recreation; detail/player stack relies on configChanges in the manifest
    // so landscape lock in PlayerScreen does not wipe navigation.
    var tab by rememberSaveable {
        mutableStateOf("home")
    }
    // The chat dock is gone; a restored "chat" tab would render nothing.
    if (tab == "chat") tab = "home"
    var tvSettings by rememberSaveable { mutableStateOf(false) }
    var forumUrl by rememberSaveable {
        mutableStateOf("https://anikitty.moe/forum.html?ref=app")
    }
    /** Where Extension store Back returns — Profile or Home. */
    var storeReturnTab by rememberSaveable { mutableStateOf("profile") }
    var screen by remember { mutableStateOf<Screen>(Screen.Tabs) }
    var personBack by remember { mutableStateOf<Screen>(Screen.Tabs) }
    var characterBack by remember { mutableStateOf<Screen>(Screen.Tabs) }
    var tmdbPersonBack by remember { mutableStateOf<Screen>(Screen.Tabs) }
    // People pages opened from other people pages stack here, so back walks the trail.
    val peopleTrail = remember { mutableStateListOf<Screen>() }
    var browseBack by remember { mutableStateOf<Screen>(Screen.Tabs) }
    var searchGenre by remember { mutableStateOf<String?>(null) }
    var libraryFilter by rememberSaveable { mutableStateOf("all") }
    var homeShelfName by rememberSaveable { mutableStateOf(HomeShelf.All.name) }
    var homeTopName by rememberSaveable { mutableStateOf(HomeTopWindow.Season.name) }
    /** Which tab the Continue screen opens on: progress or the dated log. */
    var continueInitialTab by rememberSaveable { mutableStateOf("progress") }
    val homeListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    /** Prior detail frames when drilling into related / other seasons. */
    var detailBackStack by remember { mutableStateOf<List<Screen.Detail>>(emptyList()) }
    val storedHistory by historyDao.observeAll().collectAsState(initial = emptyList())
    val history = if (demo) site.anikitty.app.data.demo.DemoLibrary.history else storedHistory
    fun isolated(id: Int) = demo || site.anikitty.app.data.demo.DemoLibrary.find(id) != null
    val listMarks = remember(history) {
        history.mapNotNull { entry ->
            val badge = listStatusBadge(entry.listStatus)
                ?: if (entry.positionMs > 2_000L || entry.episodesFinished() > 1) "Continue" else null
            badge?.let { entry.anilistId to it }
        }.toMap()
    }
    val followedEpisodes = remember(history) {
        history.associate { it.anilistId to it.episodesFinished() }
    }
    val inProgressIds = remember(history) {
        history.mapNotNull { entry ->
            val stillWatching = entry.positionMs > 2_000L &&
                !shouldMarkWatched(entry.positionMs, entry.durationMs)
            entry.anilistId.takeIf { stillWatching }
        }.toSet()
    }
    val scope = rememberCoroutineScope()
    var syncLabel by remember { mutableStateOf<String?>(null) }
    val pendingPushCount by aniListSync.observePendingCount().collectAsState(initial = 0)
    var aniLinkStatus by remember { mutableStateOf<String?>(null) }
    var aniLinkTick by remember { mutableIntStateOf(0) }
    val aniListPrefs = remember(context) {
        context.getSharedPreferences("anikitty_anilist_prefs", android.content.Context.MODE_PRIVATE)
    }
    var aniListAutoSync by remember {
        mutableStateOf(aniListPrefs.getBoolean("auto_sync", true))
    }
    var openAccountTick by remember { mutableIntStateOf(0) }
    // AniList has the richer profile, but a cloud account can exist without it.
    // Fall back to the AniFuse GIF avatar so docks and home never show a blank mark.
    val accountProfile by remember(accountSync) {
        accountSync?.profile
            ?: MutableStateFlow<site.anikitty.app.data.account.AccountUser?>(null)
    }.collectAsState()
    val profileAvatarUrl = accountProfile?.avatarUrl?.takeIf { it.isNotBlank() }

    fun openDetail(
        anime: AnimeSummary,
        startEpisode: Int? = null,
        pushCurrent: Boolean = false,
        autoPlay: Boolean = false,
    ) {
        val next = Screen.Detail(anime, startEpisode, autoPlay)
        if (pushCurrent) {
            val current = screen
            if (current is Screen.Detail) {
                detailBackStack = detailBackStack + current
            }
        } else {
            detailBackStack = emptyList()
        }
        screen = next
    }

    /** MAL id -> AniList title, for rows that only know the MAL entry. */
    fun openMalTitle(malId: Int) {
        if (malId <= 0) return
        scope.launch {
            val anime = runCatchingCancellable { aniList.mediaByMalIds(listOf(malId)) }
                .getOrDefault(emptyList())
                .firstOrNull() ?: return@launch
            openDetail(anime)
        }
    }

    fun popDetailOrTabs() {
        val prior = detailBackStack.lastOrNull()
        if (prior != null) {
            detailBackStack = detailBackStack.dropLast(1)
            screen = prior
        } else {
            screen = Screen.Tabs
        }
    }

    /** Return to cast theater — join-live; do not reload the TV item. */
    fun reopenCastTheater() {
        val route = CastNowPlaying.resume ?: return
        val sources = route.sources.ifEmpty {
            site.anikitty.app.data.servers.PlayableWarmCache.peek(
                anilistId = route.anilistId,
                episode = route.episode,
                audio = route.audio,
            ).orEmpty()
        }
        if (sources.isEmpty()) {
            openDetail(route.anime, route.episode, autoPlay = true)
            return
        }
        KittyDock.shown = true
        screen = Screen.Player(route.anime, route.episode, sources)
    }

    /**
     * Walk SoftReplace loads through [CastPendingResultGate]-owned
     * [CastSessionHelper.load]. Captions + Quality ceiling + audio stay on
     * [prefs] for every attempt. Declared first — Kotlin local fns cannot be
     * forward-referenced from sibling locals.
     */
    fun castAwayLoadWalk(
        helper: CastSessionHelper,
        route: CastResumeRoute,
        episode: Int,
        sources: List<PlayableSource>,
        order: List<Int>,
        orderIndex: Int,
        positionMs: Long,
        prefs: CastAwayHandoffPrefs,
        hasMore: Boolean,
        settleBinge: Boolean,
        onExhausted: () -> Unit,
    ) {
        if (orderIndex !in order.indices) {
            onExhausted()
            return
        }
        if (CastLifetime.current() !== helper) {
            onExhausted()
            return
        }
        val srcIndex = order[orderIndex]
        val raw = sources.getOrNull(srcIndex) ?: run {
            onExhausted()
            return
        }
        val library = SubtitleLibrary.peek(route.anilistId, episode).orEmpty()
        val prepared = castAwayPrepareSource(raw, prefs.audio, library)
        CastAwayHandoff.advanceTo(srcIndex)
        helper.applySubtitles(
            enabled = prefs.captionsOn,
            language = prefs.captionLanguage,
            label = prefs.captionLabel,
        )
        // SoftReplace path ceiling: stamped Quality ∩ live network ∩ this host's
        // remembered RTT — mirrors phone abrPathMaxVideoBitrate so a weak lead
        // cannot uplink-thrash while phone ABR is already clamped.
        val ceiling = castSoftReplaceMaxHeight(
            stampedHeight = prefs.maxVideoHeight,
            network = abrNetworkClassFor(context),
            mirrorUrl = prepared.url,
        )
        // Zero-reprepare: LANE_STANDBY/SHADOW + CastRelay warm body → skip CDN
        // prefetch and let load → prepare reuse the already-warm playlist.
        val audioKey = prefs.audio.trim().lowercase().ifBlank { "sub" }
        val laneHolds = castAwayLaneHoldsUrl(
            url = prepared.url,
            peekedStandby = PlayableWarmCache.peek(
                route.anilistId, episode, audioKey, PlayableWarmCache.LANE_STANDBY,
            ),
            peekedShadow = PlayableWarmCache.peek(
                route.anilistId, episode, audioKey, PlayableWarmCache.LANE_SHADOW,
            ),
        )
        val warmHit = helper.isWarmHit(prepared.url, ceiling)
        val prepareHit = castAwaySoftReplacePrepareHit(laneHolds, warmHit)
        if (castAwaySoftReplaceSkipPrefetch(prepareHit)) {
            android.util.Log.i(
                "AniKittyCast",
                "Cast-away SoftReplace prepare-hit host=${playableHost(prepared.url)} — zero-reprepare",
            )
            // Exact-hit zero-reprepare skips prefetch — still refresh the muted
            // ShadowStandby media-sequence window so mid-show seek stays hot
            // even when height keys do not path-drop.
            runCatching { helper.refreshExactHitWarmLead(prepared, ceiling) }
        } else if (!warmHit) {
            // Cold SoftReplace lead — prime CastRelay under the path-aware ceiling.
            runCatching { helper.prefetchForCastSwitch(prepared, ceiling) }
        }
        helper.load(
            source = prepared,
            title = route.anime.title,
            episode = episode,
            positionMs = positionMs,
            anilistId = route.anilistId,
            maxVideoHeight = ceiling,
            onReady = {
                CastAwayHandoff.endFailover()
                CastAwayHandoff.bindPlaylist(sources, srcIndex)
                CastAwayHandoff.remember(prefs)
                val newRoute = route.copy(episode = episode, sources = sources, audio = prefs.audio)
                CastNowPlaying.bindResume(newRoute)
                val prior = CastNowPlaying.snapshot
                CastNowPlaying.publish(
                    CastNowPlayingSnapshot(
                        anilistId = route.anilistId,
                        title = route.anime.title,
                        episode = episode,
                        coverImageUrl = route.anime.coverImageUrl ?: prior?.coverImageUrl,
                        isMovie = route.isMovie,
                        playing = true,
                        positionMs = positionMs,
                        durationMs = helper.receiverDurationMs(),
                        muted = prior?.muted == true,
                        buffering = false,
                    ),
                )
                helper.noteProgress(
                    CastProgressTarget(
                        anilistId = route.anilistId,
                        title = route.anime.title,
                        episode = episode,
                        totalEpisodes = route.anime.episodes ?: 0,
                        outroStartMs = prepared.skip.outro?.startMs,
                    ),
                )
                CastPlaybackService.promote(
                    context.applicationContext,
                    route.anime.title,
                    episode,
                )
                // Late library captions SoftReplace through the PendingResult gate.
                val lateCaps = SubtitleLibrary.peek(route.anilistId, episode).orEmpty()
                if (lateCaps.isNotEmpty()) {
                    helper.pushLibrarySubtitles(lateCaps, positionMs)
                }
                helper.applySubtitles(
                    enabled = prefs.captionsOn,
                    language = prefs.captionLanguage,
                    label = prefs.captionLabel,
                )
                if (settleBinge) {
                    CastAwayBinge.onNextSettled(
                        nextEpisode = episode,
                        skip = prepared.skip,
                        hasNextEpisode = hasMore,
                    )
                    scope.launch {
                        val mal = route.anime.malId
                            ?: malIdFromTitleHint(route.anime.streamTitleHint())
                        val stamps = if (mal > 0) {
                            runCatchingCancellable {
                                streamServers.aniSkipStamps(mal, episode)
                            }.getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                        val merged = chooseSkip(prepared.skip, stamps, 0.0)
                        CastAwayBinge.syncFromTheater(
                            episode = episode,
                            skip = merged,
                            hasNextEpisode = hasMore,
                        )
                        helper.noteProgress(
                            CastProgressTarget(
                                anilistId = route.anilistId,
                                title = route.anime.title,
                                episode = episode,
                                totalEpisodes = route.anime.episodes ?: 0,
                                outroStartMs = merged.outro?.startMs,
                            ),
                        )
                    }
                }
            },
            onError = { err ->
                val host = playableHost(prepared.url).ifBlank { null }
                CastAwayHandoff.markDead(host)
                if (host != null) PlaybackHostHealth.note(host, ok = false)
                android.util.Log.w(
                    "AniKittyCast",
                    "Cast-away SoftReplace failed host=$host — trying next ($err)",
                )
                castAwayLoadWalk(
                    helper = helper,
                    route = route,
                    episode = episode,
                    sources = sources,
                    order = order,
                    orderIndex = orderIndex + 1,
                    positionMs = positionMs,
                    prefs = prefs,
                    hasMore = hasMore,
                    settleBinge = settleBinge,
                    onExhausted = onExhausted,
                )
            },
        )
    }

    /** Seed / refresh SoftReplace integrity prefs from the live Cast helper. */
    fun castAwaySyncHandoff(helper: CastSessionHelper, audio: String) {
        val prior = CastAwayHandoff.prefs
        val prefs = castAwayCapturePrefs(
            audio = audio.ifBlank { prior?.audio ?: "sub" },
            playingHeight = helper.playingItem?.height,
            heldHeight = prior?.maxVideoHeight ?: helper.loadedItem?.height,
            captionsOn = helper.heldSubtitlesOn,
            captionLanguage = helper.heldSubtitleLanguage ?: prior?.captionLanguage,
            captionLabel = helper.heldSubtitleLabel ?: prior?.captionLabel,
        )
        CastAwayHandoff.remember(prefs)
        helper.applySubtitles(
            enabled = prefs.captionsOn,
            language = prefs.captionLanguage,
            label = prefs.captionLabel,
        )
    }

    /**
     * SoftReplace the next healthy mirror onto the live Cast session after a
     * mid-stream CDN death — never drops the TV session or reopens theater.
     */
    fun castAwayFailoverLive(message: String) {
        val route = CastNowPlaying.resume ?: return
        val helper = CastLifetime.current() ?: return
        if (!castAwayMaySoftReplace(helper.casting, helper.isLoadInFlight(), helper.hasScreen())) {
            return
        }
        // SoftReplace walk owns in-flight loads via onError; never double-enter.
        if (CastAwayHandoff.failoverBusy || helper.isLoadInFlight()) return
        val sources = CastAwayHandoff.playlist.ifEmpty { route.sources }
        if (sources.isEmpty()) {
            android.util.Log.w("AniKittyCast", "Cast-away failover has no playlist: $message")
            return
        }
        val playingIndex = CastAwayHandoff.sourceIndex
        val failedHost = sources.getOrNull(playingIndex)?.url?.let { playableHost(it) }
            ?: helper.playingItem?.url?.let { playableHost(it) }
            ?: helper.loadedItem?.url?.let { playableHost(it) }
        CastAwayHandoff.markDead(failedHost)
        android.util.Log.w(
            "AniKittyCast",
            "Cast-away failover SoftReplace host=$failedHost — $message",
        )
        val audioKey = (CastAwayHandoff.prefs?.audio ?: route.audio)
            .trim().lowercase().ifBlank { "sub" }
        val peekedStandby = PlayableWarmCache.peek(
            anilistId = route.anilistId,
            episode = route.episode,
            audio = audioKey,
            lane = PlayableWarmCache.LANE_STANDBY,
        )
        val peekedShadow = PlayableWarmCache.peek(
            anilistId = route.anilistId,
            episode = route.episode,
            audio = audioKey,
            lane = PlayableWarmCache.LANE_SHADOW,
        )
        // Prefer CastRelay-confirmed-hot LANE lead so SoftReplace is prepare-hit.
        val standby = castAwaySoftReplaceHotHost(
            peekedStandby = peekedStandby,
            peekedShadow = peekedShadow,
            warmUrls = helper.warmUrls(),
        ) ?: peekedStandby?.firstOrNull()?.url?.let { playableHost(it) }
            ?: peekedShadow?.firstOrNull()?.url?.let { playableHost(it) }
        val order = castAwayFailoverIndices(
            sources = sources,
            playingIndex = playingIndex,
            deadHosts = CastAwayHandoff.deadHosts,
            standbyHost = standby,
            scoreOf = { PlaybackHostHealth.score(it) },
        )
        if (order.isEmpty()) {
            android.util.Log.w("AniKittyCast", "Cast-away failover exhausted: $message")
            return
        }
        val prefs = CastAwayHandoff.prefs ?: castAwayCapturePrefs(
            audio = route.audio,
            playingHeight = helper.playingItem?.height,
            heldHeight = null,
            captionsOn = helper.heldSubtitlesOn,
            captionLanguage = helper.heldSubtitleLanguage,
            captionLabel = helper.heldSubtitleLabel,
        )
        CastAwayHandoff.remember(prefs)
        CastAwayHandoff.beginFailover()
        val positionMs = helper.receiverPositionMs().coerceAtLeast(0L)
        scope.launch {
            try {
                castAwayLoadWalk(
                    helper = helper,
                    route = route,
                    episode = route.episode,
                    sources = sources,
                    order = order,
                    orderIndex = 0,
                    positionMs = positionMs,
                    prefs = prefs,
                    hasMore = CastAwayBinge.hasNext,
                    settleBinge = false,
                    onExhausted = {
                        CastAwayHandoff.endFailover()
                    },
                )
            } catch (cancelled: CancellationException) {
                CastAwayHandoff.endFailover()
                throw cancelled
            } catch (_: Exception) {
                CastAwayHandoff.endFailover()
            }
        }
    }

    /**
     * Queue the next episode onto the live Cast session without opening theater.
     * Home mini remote + credits auto-advance both land here. SoftReplace walks
     * standby/next mirrors on CDN death while preserving caption/Quality/audio.
     */
    fun castAwayQueueNext() {
        val route = CastNowPlaying.resume ?: run {
            CastAwayBinge.onNextFailed()
            return
        }
        if (route.isMovie) {
            CastAwayBinge.onNextFailed()
            return
        }
        val nextEp = route.episode + 1
        val released = route.anime.releasedEpisodeCount()
        if (released > 0 && nextEp > released) {
            CastAwayBinge.onNextFailed()
            return
        }
        scope.launch {
            try {
                val helper = CastLifetime.current()
                if (helper == null || (!helper.casting && !helper.isLoadInFlight())) {
                    CastAwayBinge.onNextFailed()
                    return@launch
                }
                castAwaySyncHandoff(helper, route.audio)
                val prefs = CastAwayHandoff.prefs ?: castAwayCapturePrefs(
                    audio = route.audio,
                    playingHeight = helper.playingItem?.height,
                    heldHeight = null,
                    captionsOn = helper.heldSubtitlesOn,
                    captionLanguage = helper.heldSubtitleLanguage,
                    captionLabel = helper.heldSubtitleLabel,
                )
                val audio = prefs.audio
                val demoClip = if (demo) {
                    DemoLibrary.clip(context, route.anilistId)
                } else {
                    null
                }
                val sources = when {
                    demoClip != null -> listOf(demoClip)
                    else -> {
                        val warmed = streamServers.takeProbedLive(
                            anilistId = route.anilistId,
                            episode = nextEp,
                            audio = audio,
                        )
                        if (warmed.isNotEmpty()) {
                            warmed
                        } else {
                            streamServers.resolveWithFailover(
                                anilistId = route.anilistId,
                                episode = nextEp,
                                audio = audio,
                                titleHint = route.anime.streamTitleHint(),
                            ).sources
                        }
                    }
                }
                ensureActive()
                if (sources.isEmpty()) {
                    CastAwayBinge.onNextFailed()
                    return@launch
                }
                site.anikitty.app.data.servers.SourceBadgeCache.remember(
                    context,
                    route.anilistId,
                    nextEp,
                    sources,
                )
                if (!isolated(route.anilistId)) {
                    val existing = historyDao.get(route.anilistId)
                    historyDao.upsert(
                        WatchHistoryEntity(
                            anilistId = route.anilistId,
                            title = route.anime.title,
                            coverImageUrl = route.anime.coverImageUrl ?: existing?.coverImageUrl,
                            episode = nextEp,
                            positionMs = 0L,
                            durationMs = 0L,
                            updatedAtEpochMs = System.currentTimeMillis(),
                            listStatus = existing?.listStatus ?: "CURRENT",
                            malId = route.anime.malId ?: existing?.malId,
                        ),
                    )
                    accountSync?.schedulePush(800L)
                }
                val hasMore = released <= 0 || nextEp < released
                runCatchingCancellable { SubtitleLibrary.prefetch(route.anilistId, nextEp) }
                val order = castAwayQueueLoadOrder(
                    sources = sources,
                    scoreOf = { PlaybackHostHealth.score(it) },
                )
                if (order.isEmpty()) {
                    CastAwayBinge.onNextFailed()
                    return@launch
                }
                CastAwayHandoff.bindPlaylist(sources, order.first())
                withContext(Dispatchers.Main) {
                    if (CastLifetime.current() !== helper) {
                        CastAwayBinge.onNextFailed()
                        return@withContext
                    }
                    castAwayLoadWalk(
                        helper = helper,
                        route = route,
                        episode = nextEp,
                        sources = sources,
                        order = order,
                        orderIndex = 0,
                        positionMs = 0L,
                        prefs = prefs,
                        hasMore = hasMore,
                        settleBinge = true,
                        onExhausted = { CastAwayBinge.onNextFailed() },
                    )
                }
            } catch (cancelled: CancellationException) {
                CastAwayBinge.onNextFailed()
                throw cancelled
            } catch (_: Exception) {
                CastAwayBinge.onNextFailed()
            }
        }
    }

    // Keep browse-away binge hooks alive while Cast remote is up (theater leave).
    LaunchedEffect(CastNowPlaying.resume?.anilistId, CastNowPlaying.snapshot?.episode) {
        val route = CastNowPlaying.resume
        val snap = CastNowPlaying.snapshot
        if (route == null || snap == null) {
            CastAwayBinge.onRequestNext = null
            CastAwayBinge.onWarmNext = null
            CastAwayBinge.onArmCredits = null
            CastAwayBinge.onMediaFailed = null
            CastLifetime.current()?.setPlaybackFailedListener(null)
            return@LaunchedEffect
        }
        val released = route.anime.releasedEpisodeCount()
        val hasNext = !route.isMovie && (released <= 0 || route.episode < released)
        val audioPref = CastAwayHandoff.prefs?.audio ?: route.audio
        CastAwayBinge.syncFromTheater(
            episode = route.episode,
            skip = CastAwayBinge.skipTimes,
            hasNextEpisode = hasNext,
        )
        val helper = CastLifetime.current()
        helper?.let { castAwaySyncHandoff(it, audioPref) }
        if (CastAwayHandoff.playlist.isEmpty() && route.sources.isNotEmpty()) {
            CastAwayHandoff.bindPlaylist(route.sources, 0)
        }
        val failHook: (String) -> Unit = { msg -> castAwayFailoverLive(msg) }
        CastAwayBinge.onRequestNext = { castAwayQueueNext() }
        // Direct helper + service parachute — MediaStatus / SoftReplace TTFB /
        // buffer stall all land on castAwayFailoverLive under Handoff prefs.
        CastAwayBinge.onMediaFailed = failHook
        helper?.setPlaybackFailedListener(failHook)
        CastAwayBinge.onWarmNext = warm@{
            if (demo || DemoLibrary.find(route.anilistId) != null) return@warm
            scope.launch {
                runCatchingCancellable {
                    SubtitleLibrary.prefetch(
                        route.anilistId,
                        route.episode + 1,
                    )
                    streamServers.resolveWithFailover(
                        anilistId = route.anilistId,
                        episode = route.episode + 1,
                        audio = audioPref,
                        titleHint = route.anime.streamTitleHint(),
                    )
                }
            }
        }
        CastAwayBinge.onArmCredits = arm@{ playingHost ->
            if (demo || DemoLibrary.find(route.anilistId) != null) return@arm
            scope.launch {
                runCatchingCancellable {
                    if (hasNext) {
                        streamServers.resolveWithFailover(
                            anilistId = route.anilistId,
                            episode = route.episode + 1,
                            audio = audioPref,
                            titleHint = route.anime.streamTitleHint(),
                        )
                    }
                    val host = playingHost ?: return@launch
                    val cached = PlayableWarmCache.peek(
                        anilistId = route.anilistId,
                        episode = route.episode,
                        audio = audioPref,
                        lane = PlayableWarmCache.LANE_SHADOW,
                    )
                    val ready = site.anikitty.app.data.servers.creditsStandby(
                        cached.orEmpty(),
                        host,
                    )
                    if (ready.isNotEmpty()) {
                        PlayableWarmCache.put(
                            anilistId = route.anilistId,
                            episode = route.episode,
                            audio = audioPref,
                            lane = PlayableWarmCache.LANE_STANDBY,
                            sources = ready,
                        )
                    }
                }
            }
        }
        // Immediate browse-away standby keep-alive — service ticker also owns
        // this, but seed CastRelay + STANDBY as soon as theater detaches.
        helper?.let { live ->
            CastAwayStandbyKeeper.tick(
                context = context.applicationContext,
                helper = live,
                anilistId = route.anilistId,
                episode = route.episode,
                audio = audioPref,
                playheadMs = live.receiverPositionMs().coerceAtLeast(0L),
            )
        }
    }

    // Periodic browse-away SoftReplace warm while Home remote is up — backs the
    // service ticker if Compose stays alive without CastPlaybackService ticks.
    LaunchedEffect(CastNowPlaying.resume?.anilistId, CastNowPlaying.snapshot?.episode) {
        while (true) {
            val route = CastNowPlaying.resume ?: return@LaunchedEffect
            val helper = CastLifetime.current()
            if (helper == null || !helper.casting || helper.hasScreen()) {
                delay(CAST_AWAY_STANDBY_WARM_INTERVAL_MS)
                continue
            }
            val audioPref = CastAwayHandoff.prefs?.audio ?: route.audio
            CastAwayStandbyKeeper.tick(
                context = context.applicationContext,
                helper = helper,
                anilistId = route.anilistId,
                episode = route.episode,
                audio = audioPref,
                playheadMs = helper.receiverPositionMs().coerceAtLeast(0L),
            )
            delay(CAST_AWAY_STANDBY_WARM_INTERVAL_MS)
        }
    }

    // AniList sign-in was retired (list sync is MyAnimeList only). A stale
    // AniList OAuth callback is consumed and ignored.
    LaunchedEffect(pendingAniListToken, pendingAniListError) {
        if (!pendingAniListToken.isNullOrBlank() || !pendingAniListError.isNullOrBlank()) {
            onConsumedAniListToken()
        }
    }

    // Vault: pull-first once, then heartbeat + push every few minutes while open.
    LaunchedEffect(accountStore?.sessionToken) {
        if (accountStore?.signedIn != true || accountSync == null) return@LaunchedEffect
        runCatchingCancellable { accountSync.pullFirst() }
        site.anikitty.app.data.account.AccountLevels.syncNow()
        while (true) {
            delay(3 * 60_000L)
            runCatchingCancellable { accountSync.pushAndPull() }
            site.anikitty.app.data.account.AccountLevels.scheduleFlush()
        }
    }

    // MyAnimeList: pull on start and on every return to the foreground, at most
    // every 15 minutes (MalAccount throttles); the loop only runs while visible.
    WhileStarted {
        while (true) {
            if (!demo) site.anikitty.app.data.mal.MalAccount.pullIfStale()
            delay(60_000L)
        }
    }

    // Warm Race dock / resolve ranking from remembered + affinity CDN hosts.
    // Prefer the selected provider's mapped CDN (or its affinity seed) so
    // LEAD · ms is hot before Store opens — not a generic remembered wave.
    LaunchedEffect(Unit) {
        delay(400)
        while (true) {
            runCatchingCancellable {
                val selected = streamServers.selectedId.value
                val seedHosts = streamServers.affinitySeedHosts()
                val seedProviders = streamServers.affinitySeedProviders()
                val preferred = site.anikitty.app.data.servers.homeProbePreferredHost(
                    mappedCdn = site.anikitty.app.data.servers.PlaybackHostHealth
                        .providerCdnHost(selected),
                    selectedProviderId = selected,
                    seedProviders = seedProviders,
                    affinityHosts = seedHosts,
                )
                site.anikitty.app.data.servers.HostHealthProbe.refreshRemembered(
                    preferredHost = preferred,
                    seedHosts = seedHosts,
                    seedProviders = seedProviders,
                )
            }
            delay(45_000L)
        }
    }

    // A change made offline stays queued. Coming back online sends it now
    // (WorkManager also sends it if the app is closed by then).
    DisposableEffect(Unit) {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
            ?: return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                site.anikitty.app.data.mal.MalAccount.retryNow()
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { connectivity.registerNetworkCallback(request, callback) }
        onDispose { runCatching { connectivity.unregisterNetworkCallback(callback) } }
    }

    val tabs = remember {
        listOf(
            KittyNavTab("home", "Home", V3Icons.Home, V3Icons.Home),
            KittyNavTab("discover", "Discover", V3Icons.Compass, V3Icons.Compass),
            KittyNavTab("search", "Search", V3Icons.Search, V3Icons.Search),
            KittyNavTab("manga", "Manga", Icons.Outlined.MenuBook, Icons.Outlined.MenuBook),
            KittyNavTab("library", "Library", V3Icons.Book, V3Icons.Book),
            KittyNavTab("profile", "Profile", V3Icons.User, V3Icons.User),
        )
    }

    suspend fun openHistory(entry: WatchHistoryEntity, episode: Int?, autoPlay: Boolean = false) {
        val detail = site.anikitty.app.data.demo.DemoLibrary.find(entry.anilistId)
            ?: aniList.media(entry.anilistId)
            ?: summaryFrom(entry)
        val total = detail.releasedEpisodeCount().takeIf { it > 0 }
        if (episode != null && total != null && episode > total) {
            openDetail(detail, null, autoPlay = false)
            return
        }
        val play = when {
            episode == null -> null
            total != null -> episode.coerceAtMost(total)
            else -> episode
        }
        openDetail(detail, play, autoPlay = autoPlay && play != null)
    }

    /** New-episode notification: resolve the id, then open the title. */
    LaunchedEffect(pendingTitleId, pendingEpisode) {
        val id = pendingTitleId ?: return@LaunchedEffect
        val episode = pendingEpisode
        onConsumedPendingTitle()
        val detail = site.anikitty.app.data.demo.DemoLibrary.find(id)
            ?: runCatchingCancellable { aniList.media(id) }.getOrNull()
            ?: return@LaunchedEffect
        openDetail(detail, episode)
    }

    var releasedById by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    LaunchedEffect(demo, history.map { it.anilistId }) {
        if (demo) {
            releasedById = site.anikitty.app.data.demo.DemoLibrary.catalog
                .mapNotNull { anime ->
                    anime.releasedEpisodeCount().takeIf { it > 0 }?.let { anime.id to it }
                }
                .toMap()
            return@LaunchedEffect
        }
        val missing = history.map { it.anilistId }.distinct().filter { it !in releasedById }.take(50)
        if (missing.isEmpty()) return@LaunchedEffect
        val found = runCatchingCancellable { aniList.mediaBrief(missing) }.getOrDefault(emptyMap())
        if (found.isNotEmpty()) releasedById = releasedById + found
    }
    val shellBackEnabled = screen is Screen.Detail ||
        screen == Screen.Continue ||
        screen == Screen.Schedule ||
        screen == Screen.Providers ||
        screen == Screen.Inbox ||
        screen == Screen.Upcoming ||
        screen == Screen.Forum ||
        screen == Screen.Diagnostics ||
        screen == Screen.Stats ||
        screen == Screen.Reminders ||
        screen == Screen.Snapshots ||
        screen == Screen.PeopleSearch ||
        screen is Screen.Person ||
        screen is Screen.Character ||
        screen is Screen.TmdbPerson ||
        screen is Screen.Browse ||
        screen == Screen.MangaLibrary ||
        screen == Screen.Manga ||
        screen == Screen.MangaSources ||
        screen is Screen.MangaDetail ||
        screen is Screen.MangaReader ||
        (screen == Screen.Tabs && tab != "home")
    LaunchedEffect(screen) {
        if (screen !is Screen.Person && screen !is Screen.Character && screen !is Screen.TmdbPerson) peopleTrail.clear()
    }
    val shellBack = remember { StageBackBridge() }
    var stagePose by remember { mutableStateOf(StageBackPose.Rest) }
    val shellView = LocalView.current
    shellBack.slide = true
    shellBack.reduced = prefersReducedMotion()
    shellBack.onPose = { stagePose = it }
    shellBack.onHaptic = { KittyHaptics.perform(shellView, KittyHaptics.Kind.Confirm) }
    shellBack.onCommit = {
        when {
            screen is Screen.Detail -> popDetailOrTabs()
            screen is Screen.Person || screen is Screen.Character || screen is Screen.TmdbPerson ->
                screen = peopleBack(peopleTrail, screen, personBack, characterBack, tmdbPersonBack)
            screen is Screen.Browse -> screen = browseBack
            screen is Screen.MangaReader -> {
                val reader = screen as Screen.MangaReader
                screen = Screen.MangaDetail(reader.manga)
            }
            screen is Screen.MangaDetail -> screen = Screen.Manga
            screen == Screen.MangaLibrary ||
        screen == Screen.Manga || screen == Screen.MangaSources -> screen = Screen.Tabs
            screen == Screen.PeopleSearch -> screen = Screen.Tabs
            screen == Screen.Continue || screen == Screen.Schedule ||
                screen == Screen.Providers || screen == Screen.Inbox ||
                screen == Screen.Upcoming || screen == Screen.Forum ||
                screen == Screen.Diagnostics || screen == Screen.Stats ||
                screen == Screen.Reminders ||
                screen == Screen.Snapshots -> screen = Screen.Tabs
            screen == Screen.Tabs && tab != "home" -> tab = "home"
            else -> Unit
        }
    }
    PredictiveBackHandler(enabled = shellBackEnabled) { events ->
        var edge = STAGE_EDGE_LEFT
        try {
            events.collect { event ->
                edge = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) {
                    STAGE_EDGE_RIGHT
                } else {
                    STAGE_EDGE_LEFT
                }
                shellBack.onPose(stageBackPose(event.progress, edge, shellBack.reduced))
            }
            shellBack.onHaptic()
            shellBack.onCommit()
        } finally {
            shellBack.onPose(StageBackPose.Rest)
        }
    }
    ProvideStageChrome(pose = stagePose) {
    var shellHandled = false
    when (screen) {
        Screen.Schedule -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                Box(Modifier.fillMaxSize().stageHazeSource()) {
                ScheduleFeed(
                    aniList = aniList,
                    onBack = { screen = Screen.Tabs },
                    onOpen = { anime, episode -> openDetail(anime, episode) },
                    followedEpisodes = followedEpisodes,
                    inProgressIds = inProgressIds,
                    subDubLoader = {
                        val snapshot = site.anikitty.app.data.anifuse.LatestSubDubLedger.collectCached(
                            api = anifuseApi,
                            aniList = aniList,
                            anikotoLatest = { streamServers.anikotoLatestUpdates(kind = "all") },
                        )
                        ScheduleAvailability(
                            subById = snapshot.subById,
                            dubById = snapshot.dubById,
                            sourcesById = snapshot.sourcesById,
                        )
                    },
                )
                }
                DockOverlay(
                    tabs = tabs,
                    selectedId = "discover",
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Upcoming -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                Box(Modifier.fillMaxSize().stageHazeSource()) {
                    UpcomingPage(
                        load = {
                            val catalog = TmdbCatalog.shared(context)
                            val dated = withContext(Dispatchers.IO) {
                                catalog.upcomingTitles(limit = 30)
                            }
                            dated.mapNotNull { item ->
                                runCatchingCancellable { aniList.media(item.anilistId) }
                                    .getOrNull()
                                    ?.let { it to item.dateLabel }
                            }
                        },
                        onOpen = { anime -> openDetail(anime, null) },
                        onPlan = { anime ->
                            scope.launch {
                                val existing = historyDao.get(anime.id)
                                if (existing?.listStatus.isNullOrBlank()) {
                                    historyDao.upsert(
                                        WatchHistoryEntity(
                                            anilistId = anime.id,
                                            title = anime.title,
                                            coverImageUrl = anime.coverImageUrl
                                                ?: existing?.coverImageUrl,
                                            episode = existing?.episode ?: 1,
                                            positionMs = existing?.positionMs ?: 0L,
                                            durationMs = existing?.durationMs ?: 0L,
                                            updatedAtEpochMs = System.currentTimeMillis(),
                                            listStatus = "PLANNING",
                                            malId = anime.malId ?: existing?.malId,
                                        ),
                                    )
                                    if (!demo) {
                                        aniListSync.pushListStatus(
                                            anilistId = anime.id,
                                            status = "PLANNING",
                                            episode = existing?.episode ?: 1,
                                            totalEpisodes = anime.episodes,
                                        )
                                    }
                                }
                            }
                        },
                        plannedIds = history
                            .filter { it.listStatus.equals("PLANNING", ignoreCase = true) }
                            .map { it.anilistId }
                            .toSet(),
                        onBack = { screen = Screen.Tabs },
                    )
                }
                DockOverlay(
                    tabs = tabs,
                    selectedId = "home",
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Forum -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                ForumWebPage(
                    initialUrl = forumUrl,
                    token = accountStore?.sessionToken,
                    username = accountStore?.username,
                    avatarUrl = accountStore?.avatarUrl,
                    onBack = { screen = Screen.Tabs },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Snapshots -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                val store = accountStore
                val sync = accountSync
                if (store != null && sync != null) {
                    VaultSnapshotsPage(
                        accountStore = store,
                        accountSync = sync,
                        onBack = { screen = Screen.Tabs },
                    )
                } else {
                    site.anikitty.app.ui.components.KittyEmptyState(
                        title = "Sign in first",
                        body = "Snapshots belong to your AniFuse account.",
                        modifier = Modifier.padding(24.dp),
                    )
                }
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Stats -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                WatchStatsPage(
                    history = history,
                    onBack = { screen = Screen.Tabs },
                    loadEvents = { from, to -> historyDao.eventsBetween(from, to) },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Reminders -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                RemindersPage(
                    aniList = aniList,
                    history = history,
                    onBack = { screen = Screen.Tabs },
                    onOpen = { openDetail(it) },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Diagnostics -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                DiagnosticsPage(
                    onBack = { screen = Screen.Tabs },
                    onOpenForum = {
                        forumUrl = "https://anikitty.moe/forum.html?ref=diagnostics"
                        screen = Screen.Forum
                    },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Inbox -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                Box(Modifier.fillMaxSize().stageHazeSource()) {
                NotificationCenter(
                    aniList = aniList,
                    history = history,
                    onBack = { screen = Screen.Tabs },
                    onOpen = { anime, episode -> openDetail(anime, episode) },
                    accountApi = accountApi,
                    accountToken = accountStore?.takeIf { it.signedIn }?.sessionToken,
                )
                }
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Continue -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                ContinueAllPage(
                    history = history,
                    releasedEpisodes = releasedById,
                    historyDao = historyDao,
                    initialTab = continueInitialTab,
                    onBack = { screen = Screen.Tabs },
                    onOpen = { entry, episode ->
                        scope.launch { openHistory(entry, episode, autoPlay = true) }
                    },
                    onOpenTitle = { entry ->
                        scope.launch { openHistory(entry, null) }
                    },
                    onRemove = { entry ->
                        ContinueHidden.hide(context, entry.anilistId)
                        UndoBar.show(continueUndoMessage(entry.title)) { ContinueHidden.reveal(context, entry.anilistId) }
                    },
                    onMarkWatched = { entry, episode ->
                        scope.launch {
                            val anime = summaryFrom(entry)
                            val finished = historyDao.markEpisode(anime, episode) ?: return@launch
                            if (!demo) {
                                pushFinishedEpisode(aniList, aniListSync, anime, finished)
                            }
                        }
                    },
                )
                if (!isTelevision()) {
                    CastAwayChrome(
                        onExpandCast = { reopenCastTheater() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                    )
                }
            }
            shellHandled = true
        }
        Screen.Builds -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                Box(Modifier.fillMaxSize().stageHazeSource()) {
                UpdateInstallPage(onBack = { screen = Screen.Tabs })
                }
                if (!isTelevision()) DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.Changelog -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                Box(Modifier.fillMaxSize().stageHazeSource()) {
                    UpdateInstallPage(onBack = { screen = Screen.Tabs })
                }
            }
            shellHandled = true
        }
        Screen.Providers -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                AnifuseProvidersPage(
                    api = anifuseApi,
                    store = anifuseStore,
                    onBack = { screen = Screen.Tabs },
                )
                if (!isTelevision()) {
                    CastAwayChrome(
                        onExpandCast = { reopenCastTheater() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                    )
                }
            }
            shellHandled = true
        }
        Screen.Manga -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                MangaBrowsePage(
                    catalog = manga,
                    onBack = { screen = Screen.Tabs },
                    onOpen = { summary -> screen = Screen.MangaDetail(summary) },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.MangaLibrary -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                MangaLibraryPage(
                    catalog = manga,
                    onBack = { screen = Screen.Tabs },
                    onOpen = { summary -> screen = Screen.MangaDetail(summary) },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        Screen.MangaSources -> {
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                MangaSourcesPage(
                    catalog = manga,
                    onBack = { screen = Screen.Tabs },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        is Screen.MangaDetail -> {
            // The shell when has no `current`: that name only exists inside the
            // tab AnimatedContent below.
            val state = screen as Screen.MangaDetail
            Box(modifier = Modifier.fillMaxSize().stagePredictive()) {
                MangaDetailPage(
                    catalog = manga,
                    manga = state.manga,
                    onBack = { screen = Screen.Manga },
                    onOpenChapter = { chapter, chapters ->
                        screen = Screen.MangaReader(state.manga, chapters, chapter)
                    },
                )
                DockOverlay(
                    tabs = tabs,
                    selectedId = if (tab == "store") "" else tab,
                    profileImageUrl = profileAvatarUrl,
                    onSelect = { id ->
                        screen = Screen.Tabs
                        tab = id
                    },
                    onExpandCast = { reopenCastTheater() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            shellHandled = true
        }
        is Screen.MangaReader -> {
            val state = screen as Screen.MangaReader
            // No dock: the reader owns the whole window.
            MangaReaderScreen(
                catalog = manga,
                chapter = state.chapter,
                chapters = state.chapters,
                manga = state.manga,
                onBack = { screen = Screen.MangaDetail(state.manga) },
                onOpenChapter = { chapter -> screen = state.copy(chapter = chapter) },
            )
            shellHandled = true
        }
        else -> Unit
    }

    if (!shellHandled) {
    @Composable
    fun PhoneTabs(modifier: Modifier) {
        val reducedTabs = prefersReducedMotion()
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val order = listOf("home", "discover", "search", "manga", "library", "profile", "store")
                val forward = order.indexOf(targetState).coerceAtLeast(0) >=
                    order.indexOf(initialState).coerceAtLeast(0)
                KittyTransition.tab(forward = forward, reduced = reducedTabs)
            },
            label = "tabFade",
            modifier = modifier,
        ) { currentTab ->
            when (currentTab) {
                "home" -> HomeFeed(
                    aniList = aniList,
                    aniListAuth = aniListAuth,
                    aniListSync = aniListSync,
                    demo = demo,
                    history = history,
                    historyDao = historyDao,
                    streamServers = streamServers,
                    anifuseApi = anifuseApi,
                    onOpen = { anime, ep -> openDetail(anime, ep) },
                    onOpenSearch = { tab = "search" },
                    onOpenDiscover = { tab = "discover" },
                    onOpenChart = { chart ->
                        browseBack = screen
                        screen = Screen.Browse(chart)
                    },
                    onOpenGenre = { genre ->
                        searchGenre = genre
                        tab = "search"
                    },
                    onOpenSchedule = {
                        screen = Screen.Schedule
                    },
                    onOpenAccount = { tab = "profile" },
                    onOpenNotifications = { screen = Screen.Inbox },
                    onSeeAllContinue = { continueInitialTab = "progress"; screen = Screen.Continue },
                    onOpenUpcoming = { screen = Screen.Upcoming },
                    homeLayout = homeLayout,
                    shelfName = homeShelfName,
                    onShelfName = { homeShelfName = it },
                    topWindowName = homeTopName,
                    onTopWindowName = { homeTopName = it },
                    homeListState = homeListState,
                    profileAvatarUrl = profileAvatarUrl,
                    viewerName = accountProfile?.username,
                    releasedEpisodes = releasedById,
                    onResumeContinue = { entry, episode ->
                        scope.launch { openHistory(entry, episode, autoPlay = true) }
                    },
                    onOpenContinueTitle = { entry ->
                        scope.launch { openHistory(entry, null) }
                    },
                    onFinishedEpisode = { anime, finished ->
                        if (!demo) {
                            pushFinishedEpisode(aniList, aniListSync, anime, finished)
                        }
                    },
                    onOpenBuilds = { screen = Screen.Changelog },
                    manga = manga,
                    onOpenManga = { summary -> screen = Screen.MangaDetail(summary) },
                    onOpenMangaBrowse = { screen = Screen.Manga },
                )
                "discover" -> DiscoverFeed(
                    aniList = aniList,
                    demo = demo,
                    onOpen = { anime -> openDetail(anime, null) },
                    onOpenSchedule = { screen = Screen.Schedule },
                    onOpenGenre = { genre ->
                        searchGenre = genre
                        tab = "search"
                    },
                    onOpenRandom = { anime -> openDetail(anime, null) },
                    onOpenSearch = { tab = "search" },
                    onOpenChart = { chart ->
                        browseBack = screen
                        screen = Screen.Browse(chart)
                    },
                    bottomInset = 100.dp,
                )
                "search" -> SearchFeed(
                    aniList = aniList,
                    demo = demo,
                    historyDao = historyDao,
                    requestedGenre = searchGenre,
                    onRequestedGenreConsumed = { searchGenre = null },
                    listMarks = listMarks,
                    onOpen = { openDetail(it) },
                    onOpenPeopleSearch = { screen = Screen.PeopleSearch },
                    onOpenCharts = {
                        browseBack = screen
                        screen = Screen.Browse("airing")
                    },
                    history = history,
                    onOpenPerson = { id ->
                        personBack = screen
                        screen = Screen.Person(id)
                    },
                    onOpenCharacter = { id ->
                        characterBack = screen
                        screen = Screen.Character(id)
                    },
                    manga = manga,
                    onOpenManga = { summary -> screen = Screen.MangaDetail(summary) },
                )
                "manga" -> MangaBrowsePage(
                    catalog = manga,
                    onOpen = { summary -> screen = Screen.MangaDetail(summary) },
                )
                "store" -> ExtensionStoreFeed(
                    catalog = streamServers,
                    onBack = { tab = storeReturnTab },
                )
                "library" -> MySpaceFeed(
                    history = history,
                    onOpenStats = { screen = Screen.Stats },
                    onOpenMangaLibrary = { screen = Screen.MangaLibrary },
                    onOpenManga = { summary -> screen = Screen.MangaDetail(summary) },
                    manga = manga,
                    onOpenHistory = { continueInitialTab = "history"; screen = Screen.Continue },
                    onOpenReminders = { screen = Screen.Reminders },
                    historyDao = historyDao,
                    aniList = aniList,
                    demo = demo,
                    // AniList list mode is retired; the library is Room, synced with MyAnimeList.
                    aniListLinked = false,
                    accessToken = null,
                    storedUserId = 0,
                    accountLabel = accountLabel,
                    syncLabel = syncLabel,
                    pendingPushCount = pendingPushCount,
                    libraryFilter = libraryFilter,
                    onSync = { site.anikitty.app.data.mal.MalAccount.pullNow() },
                    onOpen = { openDetail(it) },
                    onOpenDownload = { id, episode, title ->
                        openDetail(
                            AnimeSummary(
                                id = id,
                                title = title,
                                coverImageUrl = null,
                                episodes = null,
                                format = null,
                                averageScore = null,
                            ),
                            startEpisode = episode,
                            autoPlay = true,
                        )
                    },
                    onOpenAccount = { tab = "profile" },
                    onSeeAllContinue = { continueInitialTab = "progress"; screen = Screen.Continue },
                    onBrowse = { tab = "search" },
                    onSignOut = onSignOut,
                    avatarUrl = profileAvatarUrl,
                    onFinishedEpisode = { anime, finished ->
                        if (!demo) {
                            pushFinishedEpisode(aniList, aniListSync, anime, finished)
                        }
                    },
                )
                "profile" -> SettingsFeed(
                    demo = demo,
                    catalog = streamServers,
                    aniList = aniList,
                    aniListAuth = aniListAuth,
                    aniListSync = aniListSync,
                    anifuseApi = anifuseApi,
                    anifuseStore = anifuseStore,
                    accountLabel = accountLabel,
                    syncLabel = syncLabel,
                    pendingPushCount = pendingPushCount,
                    onSyncLabel = { syncLabel = it },
                    linkStatus = aniLinkStatus,
                    onLinkStatus = { aniLinkStatus = it },
                    linkTick = aniLinkTick,
                    onLinkTick = { aniLinkTick++ },
                    onAccountReady = onAniListReady,
                    onSignOut = onSignOut,
                    onOpenStore = {
                        storeReturnTab = "profile"
                        tab = "store"
                    },
                    onClose = { tab = "home" },
                    onOpenBuilds = { screen = Screen.Builds },
                    onOpenChangelog = { screen = Screen.Changelog },
                    onOpenDiagnostics = { screen = Screen.Diagnostics },
                    onOpenStats = { screen = Screen.Stats },
                    onOpenSnapshots = { screen = Screen.Snapshots },
                    onOpenProviders = { screen = Screen.Providers },
                    onOpenManga = { screen = Screen.Manga },
                    onOpenMangaSources = { screen = Screen.MangaSources },
                    onOpenMangaLibrary = { screen = Screen.MangaLibrary },
                    openAccountTick = openAccountTick,
                    onOpenLibrary = { filter ->
                        libraryFilter = filter
                        screen = Screen.Tabs
                        tab = "library"
                    },
                    onOpenInbox = { screen = Screen.Inbox },
                    onOpenForum = {
                        forumUrl = "https://anikitty.moe/forum.html?ref=settings"
                        screen = Screen.Forum
                    },
                    homeLayout = homeLayout,
                    accountStore = accountStore,
                    accountApi = accountApi,
                    accountSync = accountSync,
                    onAccountSignOut = onAccountSignOut,
                    aniListAutoSync = aniListAutoSync,
                    onAniListAutoSync = { on ->
                        aniListAutoSync = on
                        aniListPrefs.edit().putBoolean("auto_sync", on).apply()
                    },
                    history = history,
                    onResume = { entry -> scope.launch { openHistory(entry, null, autoPlay = true) } },
                    onOpenReminders = { screen = Screen.Reminders },
                    onExportProgress = { shareWatchProgress(context, history) },
                    onImportProgress = import@{ raw ->
                        if (demo) return@import "Import doesn't change the demo library"
                        val file = readWatchProgressBackup(raw)
                            ?: return@import "That file isn't an AniFuse watch backup"
                        val database = (context.applicationContext as AnikittyApp).database
                        val merge = database.withTransaction {
                            applyWatchImport(
                                entries = file.entries,
                                current = { historyDao.get(it) },
                                write = { historyDao.upsert(it) },
                                skip = { DemoLibrary.find(it) != null },
                            )
                        }
                        watchImportSummary(
                            merge.added,
                            merge.updated,
                            merge.kept,
                            file.skipped + merge.skipped,
                        )
                    },
                )
            }
        }
    }

    val reducedMotion = prefersReducedMotion()
    val bounds = BoundsTransform { _, _ ->
        if (reducedMotion) {
            snap()
        } else {
            KittySpring.page()
        }
    }
    var shellSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    Box(modifier = Modifier.fillMaxSize().stagePredictive().onSizeChanged { shellSize = it }) {
        SharedTransitionLayout(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isTelevision() && (screen is Screen.Tabs || screen is Screen.Detail)) {
                        Modifier.stageHazeSource()
                    } else {
                        Modifier
                    },
                ),
        ) {
            val shared = this
            AnimatedContent(
                targetState = screen,
                contentKey = { state ->
                    when (state) {
                        is Screen.Player -> "player-${state.anime.id}-${state.episode}"
                        is Screen.Detail -> "detail-${state.anime.id}"
                        else -> "tabs"
                    }
                },
                transitionSpec = {
                    val sharingArt = targetState is Screen.Detail || initialState is Screen.Detail ||
                        targetState is Screen.Player || initialState is Screen.Player
                    if (sharingArt) {
                        // The poster already springs into the hero. A second slide
                        // fights that flight, so only the surrounding chrome fades.
                        KittyTransition.swap(reducedMotion)
                    } else {
                        KittyTransition.page(
                            forward = screenDepth(targetState) >= screenDepth(initialState),
                            reduced = reducedMotion,
                        )
                    }
                },
                label = "watch",
            ) { current ->
                val animeId = when (current) {
                    is Screen.Player -> current.anime.id
                    is Screen.Detail -> current.anime.id
                    else -> 0
                }
                val artModifier = if (animeId == 0) {
                    Modifier
                } else {
                    with(shared) {
                        Modifier.sharedElement(
                            rememberSharedContentState(key = "art-$animeId"),
                            animatedVisibilityScope = this@AnimatedContent,
                            boundsTransform = bounds,
                        )
                    }
                }
                val posterFlight = remember { PosterFlight() }
                CompositionLocalProvider(
                    LocalPosterMotion provides PosterMotion(
                        scope = shared,
                        visibility = this@AnimatedContent,
                        bounds = bounds,
                    ),
                    LocalPosterFlight provides posterFlight,
                ) {
                    when (current) {
        is Screen.Player -> {
            var resumeMs by remember(current.anime.id, current.episode) { mutableStateOf(0L) }
            var watchedThrough by remember(current.anime.id) {
                mutableIntStateOf(current.anime.listState?.progress ?: 0)
            }
            val historyWrite = remember(current.anime.id) { Mutex() }
            var playerAudio by remember {
                mutableStateOf(
                    context.getSharedPreferences("anikitty_watch", android.content.Context.MODE_PRIVATE)
                        .getString("audio", "sub")?.takeIf { it == "dub" } ?: "sub",
                )
            }
            // Resume route outlives PlayerScreen so the mini bar can reopen theater.
            LaunchedEffect(current.anime.id, current.episode, current.sources, playerAudio) {
                CastNowPlaying.bindResume(
                    CastResumeRoute(
                        anime = current.anime,
                        episode = current.episode,
                        sources = current.sources,
                        audio = playerAudio,
                        isMovie = current.anime.format.equals("MOVIE", ignoreCase = true),
                    ),
                )
            }
            // Last language a resolve actually loaded. Optimistic UI updates
            // must not become the rollback target for an older request.
            var committedAudio by remember { mutableStateOf(playerAudio) }
            val audioGeneration = remember { AtomicInteger(0) }
            val audioResolveJob = remember { AtomicReference<Job?>(null) }
            // The resolve runs on the app scope, so leaving this composition
            // does not cancel it. Back and dismiss clear this before the
            // attempt can save a language or reopen the player.
            val playerOpen = remember { AtomicBoolean(true) }
            fun abandonPlayerResolve() {
                playerOpen.set(false)
                audioResolveJob.get()?.cancel()
            }
            DisposableEffect(Unit) {
                onDispose { abandonPlayerResolve() }
            }
            fun openResolved(nextEpisode: Int, nextAudio: String) {
                val request = audioGeneration.incrementAndGet()
                val rollbackTo = committedAudio
                audioResolveJob.get()?.cancel()
                audioResolveJob.set(scope.launch {
                    val watchPrefs = context.getSharedPreferences(
                        "anikitty_watch",
                        android.content.Context.MODE_PRIVATE,
                    )
                    fun persist(audio: String) {
                        watchPrefs.edit().putString("audio", audio).apply()
                        committedAudio = audio
                        playerAudio = audio
                    }
                    playerAudio = nextAudio
                    fun languageToSave(failed: Boolean): String? =
                        site.anikitty.app.data.servers.audioToPersist(
                            request = request,
                            latest = audioGeneration.get(),
                            cancelled = false,
                            failed = failed,
                            requested = nextAudio,
                            committed = rollbackTo,
                            dismissed = !playerOpen.get(),
                        )
                    try {
                        val demoClip = if (demo) {
                            site.anikitty.app.data.demo.DemoLibrary.clip(context, current.anime.id)
                        } else {
                            null
                        }
                        val resolved = if (demoClip != null) {
                            site.anikitty.app.data.servers.ResolveFailoverResult(
                                sources = listOf(demoClip),
                                server = streamServers.resolvers.value.firstOrNull()?.server
                                    ?: site.anikitty.app.data.servers.StreamServer(
                                        id = "demo",
                                        name = "Demo",
                                        description = "Sample clip",
                                    ),
                                usedFallback = false,
                            )
                        } else {
                            val warmed = streamServers.takeProbedLive(
                                anilistId = current.anime.id,
                                episode = nextEpisode,
                                audio = nextAudio,
                            )
                            if (warmed.isNotEmpty()) {
                                val warmServer = runCatching {
                                    streamServers.selectedResolver().server
                                }.getOrElse {
                                    site.anikitty.app.data.servers.StreamServer(
                                        id = "warm-cache",
                                        name = warmed.firstOrNull()?.serverName ?: "Warm",
                                        description = "Prefetched next episode",
                                    )
                                }
                                site.anikitty.app.data.servers.ResolveFailoverResult(
                                    sources = warmed,
                                    server = warmServer,
                                    usedFallback = false,
                                    attempted = listOf("warm-cache: ok"),
                                )
                            } else {
                                streamServers.resolveWithFailover(
                                    anilistId = current.anime.id,
                                    episode = nextEpisode,
                                    audio = nextAudio,
                                    titleHint = current.anime.streamTitleHint(),
                                )
                            }
                        }
                        ensureActive()
                        if (languageToSave(failed = false) == null) return@launch
                        if (!isolated(current.anime.id)) {
                            historyWrite.withLock {
                                val existing = historyDao.get(current.anime.id)
                                val sameEpisode = nextEpisode == current.episode
                                historyDao.upsert(
                                    WatchHistoryEntity(
                                        anilistId = current.anime.id,
                                        title = current.anime.title,
                                        coverImageUrl = current.anime.coverImageUrl,
                                        episode = nextEpisode,
                                        positionMs = if (sameEpisode) existing?.positionMs ?: 0L else 0L,
                                        durationMs = if (sameEpisode) existing?.durationMs ?: 0L else 0L,
                                        updatedAtEpochMs = System.currentTimeMillis(),
                                        listStatus = existing?.listStatus ?: "CURRENT",
                                        malId = current.anime.malId ?: existing?.malId,
                                    ),
                                )
                            }
                        }
                        ensureActive()
                        val commit = languageToSave(failed = false) ?: return@launch
                        site.anikitty.app.data.servers.SourceBadgeCache.remember(
                            context,
                            current.anime.id,
                            nextEpisode,
                            resolved.sources,
                        )
                        if (languageToSave(failed = false) == null) return@launch
                        persist(commit)
                        if (languageToSave(failed = false) == null) return@launch
                        screen = Screen.Player(current.anime, nextEpisode, resolved.sources)
                    } catch (cancelled: CancellationException) {
                        // Cancellation is not a failed switch. A newer request
                        // already owns the choice; leaving the player must not
                        // write the language this attempt captured.
                        if (audioGeneration.get() == request) playerAudio = rollbackTo
                        throw cancelled
                    } catch (_: Exception) {
                        languageToSave(failed = true)?.let(::persist)
                    }
                })
            }
            LaunchedEffect(current.anime.id, current.episode) {
                val entry = if (demo) {
                    null
                } else {
                    historyDao.get(current.anime.id)
                }
                if (entry != null && entry.episode == current.episode && entry.positionMs > 2_000L) {
                    resumeMs = entry.positionMs
                }
                val sample = if (demo) {
                    site.anikitty.app.data.demo.DemoLibrary.history
                        .firstOrNull { it.anilistId == current.anime.id }
                } else {
                    null
                }
                watchedThrough = maxOf(
                    current.anime.listState?.progress ?: 0,
                    ((sample?.episode ?: entry?.episode ?: 1) - 1),
                ).coerceAtLeast(0)
            }
            var reportedEpisode by remember(current.anime.id, current.episode) { mutableStateOf(false) }
            var reportInFlight by remember(current.anime.id, current.episode) { mutableStateOf(false) }
            // Local frontier already moved for this episode, and AniList still needs the same count.
            var localMarked by remember(current.anime.id, current.episode) { mutableStateOf(false) }
            // Real playback time for XP; seeks and scrubs do not count.
            val watchMeter = remember(current.anime.id, current.episode) { site.anikitty.app.data.account.WatchMeter() }
            val warmEpisode: suspend (Int) -> Unit = { episodeNumber ->
                // Captions race the CDN resolve so autoplay opens with dialogue ready.
                coroutineScope {
                    val captions = async {
                        site.anikitty.app.data.servers.SubtitleLibrary.prefetch(
                            current.anime.id,
                            episodeNumber,
                        )
                    }
                    val hint = current.anime.streamTitleHint()
                    val existing = site.anikitty.app.data.servers.PlayableWarmCache.peek(
                        anilistId = current.anime.id,
                        episode = episodeNumber,
                        audio = playerAudio,
                    )
                    val chosen = site.anikitty.app.data.servers.warmPlayable(
                        existing = existing,
                        resolve = {
                            streamServers.resolveWithFailover(
                                anilistId = current.anime.id,
                                episode = episodeNumber,
                                audio = playerAudio,
                                titleHint = hint,
                                warmLead = true,
                            ).sources
                        },
                    )
                    if (chosen.isEmpty()) {
                        site.anikitty.app.data.servers.PlayableWarmCache.drop(
                            anilistId = current.anime.id,
                            episode = episodeNumber,
                            audio = playerAudio,
                        )
                    } else {
                        site.anikitty.app.data.servers.PlayableWarmCache.put(
                            anilistId = current.anime.id,
                            episode = episodeNumber,
                            audio = playerAudio,
                            sources = chosen,
                        )
                        site.anikitty.app.data.servers.StreamWarmPrefetch.touch(chosen.first())
                        site.anikitty.app.data.servers.SourceBadgeCache.remember(
                            context,
                            current.anime.id,
                            episodeNumber,
                            chosen,
                        )
                    }
                    captions.await()
                }
            }
            PlayerScreen(
                title = current.anime.title,
                episode = current.episode,
                sources = current.sources,
                onReport = { url ->
                    forumUrl = url
                    screen = Screen.Forum
                },
                onRefreshSources = { ctx ->
                    if (demo || site.anikitty.app.data.demo.DemoLibrary.find(current.anime.id) != null) {
                        emptyList()
                    } else {
                        val resolved = streamServers.resolveWithFailover(
                            anilistId = current.anime.id,
                            episode = current.episode,
                            audio = playerAudio,
                            titleHint = current.anime.streamTitleHint(),
                            // Avoid the dead playing host during the race, but
                            // we still write LANE_LIVE below — avoidHost would
                            // otherwise leave takeProbedLive on the zombie CDN.
                            avoidHost = ctx.playingHost.takeIf { it.isNotEmpty() },
                        ).sources
                        val blocked = site.anikitty.app.ui.player.refreshBlockedHosts(
                            ctx.playingHost,
                            ctx.deadHosts,
                        )
                        val filtered = site.anikitty.app.data.servers.rankPlayableByHostHealth(
                            site.anikitty.app.data.servers.sourcesExcludingHosts(
                                resolved,
                                blocked,
                            ),
                        )
                        if (filtered.isEmpty()) {
                            emptyList()
                        } else {
                            // Promote the recovered playlist into LIVE so leave/reopen
                            // does not revive the previous dead CDN via takeProbedLive.
                            // Rank by Race-dock health so SoftReplace opens on the hottest peer.
                            site.anikitty.app.data.servers.PlayableWarmCache.put(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_LIVE,
                                sources = filtered,
                            )
                            streamServers.rememberLane(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                sources = filtered,
                                lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_LIVE,
                            )
                            site.anikitty.app.data.servers.SourceBadgeCache.remember(
                                context,
                                current.anime.id,
                                current.episode,
                                filtered,
                            )
                            // Probe + shadow persist off the recovery critical path —
                            // recoverExhausted awaits this callback under a 45s budget.
                            // Exclude the NEW live lead (filtered[0]), not the dead
                            // playing host — filtered already dropped that host, so
                            // creditsStandby(filtered, deadHost) would copy LANE_LIVE.
                            val shadowEpisode = current.episode
                            val shadowAnimeId = current.anime.id
                            val shadowAudio = playerAudio
                            val liveLeadHost = site.anikitty.app.ui.player.playbackHost(
                                filtered.first().url,
                            )
                            val liveUrls = filtered.map { it.url }
                            scope.launch {
                                val runnerUp = site.anikitty.app.data.servers.refreshShadowStandby(
                                    filtered,
                                    liveLeadHost,
                                )
                                if (runnerUp.isEmpty()) return@launch
                                val aliveRunnerUp =
                                    site.anikitty.app.data.servers.PlayableWarmProbe.filterAlive(runnerUp)
                                val existing = site.anikitty.app.data.servers.PlayableWarmCache.peek(
                                    anilistId = shadowAnimeId,
                                    episode = shadowEpisode,
                                    audio = shadowAudio,
                                    lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_SHADOW,
                                )
                                if (
                                    !site.anikitty.app.data.servers.refreshShadowShouldPersist(
                                        candidate = aliveRunnerUp,
                                        liveUrls = liveUrls,
                                        existingShadow = existing,
                                    )
                                ) {
                                    return@launch
                                }
                                site.anikitty.app.data.servers.PlayableWarmCache.put(
                                    anilistId = shadowAnimeId,
                                    episode = shadowEpisode,
                                    audio = shadowAudio,
                                    lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_SHADOW,
                                    sources = aliveRunnerUp,
                                )
                                streamServers.rememberLane(
                                    anilistId = shadowAnimeId,
                                    episode = shadowEpisode,
                                    audio = shadowAudio,
                                    sources = aliveRunnerUp,
                                    lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_SHADOW,
                                )
                                site.anikitty.app.data.servers.StreamWarmPrefetch.touch(aliveRunnerUp.first())
                            }
                            filtered
                        }
                    }
                },
                accountStore = accountStore,
                accountApi = accountApi,
                accountSync = accountSync,
                anilistId = current.anime.id,
                titleHint = current.anime.streamTitleHint(),
                loadAniSkip = streamServers::aniSkipStamps,
                startPositionMs = resumeMs,
                onClose = {
                    // Drop an in-flight resolve before leaving, or it can save
                    // the language and open the player again.
                    abandonPlayerResolve()
                    val castingAway = CastNowPlaying.snapshot != null ||
                        site.anikitty.app.cast.CastLifetime.current()?.casting == true ||
                        site.anikitty.app.cast.CastLifetime.current()?.isLoadInFlight() == true
                    if (castingAway) {
                        // Browse Home while the TV keeps playing — mini bar is the remote.
                        KittyDock.shown = true
                        detailBackStack = emptyList()
                        tab = "home"
                        screen = Screen.Tabs
                    } else {
                        // Return to detail for this title without wiping related back-stack.
                        screen = Screen.Detail(
                            anime = current.anime,
                            startEpisode = current.episode,
                            openComments = true,
                        )
                    }
                },
                onDismiss = {
                    abandonPlayerResolve()
                    screen = Screen.Tabs
                },
                onToggleWatched = { number ->
                    if (!isolated(current.anime.id)) scope.launch {
                        val finished = historyWrite.withLock {
                            historyDao.markEpisode(current.anime, number)
                        } ?: return@launch
                        accountSync?.schedulePush(600L)
                        watchedThrough = maxOf(
                            current.anime.listState?.progress ?: 0,
                            finished,
                        )
                        if (!demo) {
                            aniListSync.pushProgress(
                                anilistId = current.anime.id,
                                episode = finished,
                                totalEpisodes = current.anime.episodes,
                            )
                        }
                    }
                },
                onProgress = { pos, dur, skip ->
                    if (!demo && !isolated(current.anime.id)) {
                        val before = watchMeter.watchedMs
                        watchMeter.sample(pos, System.currentTimeMillis())
                        site.anikitty.app.data.account.AccountLevels.addWatched(
                            current.anime.id.toLong(),
                            current.episode,
                            watchMeter.watchedMs - before,
                        )
                    }
                    if (!isolated(current.anime.id)) scope.launch {
                        val existing = historyWrite.withLock {
                            val row = historyDao.get(current.anime.id)
                            // A watched toggle already moved this row to a later
                            // episode. The playhead for the episode on screen
                            // must not pull that frontier back.
                            if ((row?.episode ?: 0) > current.episode) {
                                row
                            } else {
                                val written = WatchHistoryEntity(
                                    anilistId = current.anime.id,
                                    title = current.anime.title,
                                    coverImageUrl = current.anime.coverImageUrl
                                        ?: row?.coverImageUrl,
                                    episode = current.episode,
                                    positionMs = pos,
                                    durationMs = dur,
                                    updatedAtEpochMs = System.currentTimeMillis(),
                                    listStatus = row?.listStatus ?: "CURRENT",
                                    malId = current.anime.malId ?: row?.malId,
                                )
                                historyDao.upsert(written)
                                accountSync?.schedulePush()
                                written
                            }
                        }
                        ContinueHidden.reveal(context, current.anime.id)
                        val stored = existing?.episode ?: 0
                        // Retry only while the row is still the next episode. A later
                        // mark, or an unwatch that put it back, owns AniList.
                        val decision = autoMarkDecision(stored, current.episode, localMarked)
                        val due = decision == AutoMarkDecision.RetryPush ||
                            shouldMarkWatched(pos, dur, skip)
                        if (!reportedEpisode && !reportInFlight && decision != AutoMarkDecision.Stop && due) {
                            reportInFlight = true
                            val saved = try {
                                val completed = historyWrite.withLock {
                                    val nowStored = historyDao.get(current.anime.id)?.episode ?: 0
                                    when (autoMarkDecision(nowStored, current.episode, localMarked)) {
                                        AutoMarkDecision.Stop -> null
                                        AutoMarkDecision.RetryPush -> current.episode
                                        AutoMarkDecision.MarkLocal ->
                                            historyDao.markEpisode(current.anime, current.episode)
                                                ?.also {
                                                    if (!demo) {
                                                        site.anikitty.app.data.account.AccountLevels.episodeFinished(
                                                            mediaId = current.anime.id.toLong(),
                                                            episode = current.episode,
                                                            durationMs = dur,
                                                            totalEpisodes = current.anime.episodes,
                                                        )
                                                    }
                                                }
                                    }
                                }
                                if (completed != null) localMarked = true
                                when {
                                    completed == null -> false
                                    !demo -> aniListSync.pushProgress(
                                        anilistId = current.anime.id,
                                        episode = completed,
                                        totalEpisodes = current.anime.episodes,
                                    )
                                    else -> true
                                }
                            } finally {
                                reportInFlight = false
                            }
                            if (saved) reportedEpisode = true
                        }
                    }
                },
                onNextEpisode = run {
                    val released = current.anime.releasedEpisodeCount()
                    val hasNext = released <= 0 || current.episode < released
                    if (!hasNext) null else {
                        { openResolved(current.episode + 1, playerAudio) }
                    }
                },
                onWarmNextEpisode = run {
                    val released = current.anime.releasedEpisodeCount()
                    val hasNext = released <= 0 || current.episode < released
                    if (!hasNext || demo || site.anikitty.app.data.demo.DemoLibrary.find(current.anime.id) != null) {
                        null
                    } else {
                        suspend { warmEpisode(current.episode + 1) }
                    }
                },
                onArmCredits = if (demo || site.anikitty.app.data.demo.DemoLibrary.find(current.anime.id) != null) {
                    null
                } else {
                    { playingHost ->
                        val released = current.anime.releasedEpisodeCount()
                        val hasNext = released <= 0 || current.episode < released
                        if (hasNext) warmEpisode(current.episode + 1)
                        val cached = site.anikitty.app.data.servers.PlayableWarmCache.peek(
                            anilistId = current.anime.id,
                            episode = current.episode,
                            audio = playerAudio,
                            lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_SHADOW,
                        )
                        val readyStandby = site.anikitty.app.data.servers.creditsStandby(cached.orEmpty(), playingHost)
                        if (readyStandby.isNotEmpty()) {
                            site.anikitty.app.data.servers.PlayableWarmCache.put(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_STANDBY,
                                sources = readyStandby,
                            )
                            streamServers.rememberLane(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                sources = readyStandby,
                                lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_STANDBY,
                            )
                        } else {
                            val raced = streamServers.resolveWithFailover(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                titleHint = current.anime.streamTitleHint(),
                                avoidHost = playingHost,
                            ).sources
                            val standby = site.anikitty.app.data.servers.creditsStandby(raced, playingHost)
                            val alive = site.anikitty.app.data.servers.PlayableWarmProbe.filterAlive(standby)
                            if (alive.isNotEmpty()) {
                                site.anikitty.app.data.servers.PlayableWarmCache.put(
                                    anilistId = current.anime.id,
                                    episode = current.episode,
                                    audio = playerAudio,
                                    lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_STANDBY,
                                    sources = alive,
                                )
                                streamServers.rememberLane(
                                    anilistId = current.anime.id,
                                    episode = current.episode,
                                    audio = playerAudio,
                                    sources = alive,
                                    lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_STANDBY,
                                )
                                site.anikitty.app.data.servers.StreamWarmPrefetch.touch(alive.first())
                            }
                        }
                    }
                },
                onArmShadow = if (demo || site.anikitty.app.data.demo.DemoLibrary.find(current.anime.id) != null) {
                    null
                } else {
                    { playingHost, known ->
                        val armed = site.anikitty.app.data.servers.armLiveShadow(
                            known = known,
                            playingHost = playingHost,
                            affinityHosts = streamServers.shadowAffinityHosts(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                playingHost = playingHost,
                            ),
                            resolve = {
                                streamServers.resolveWithFailover(
                                    anilistId = current.anime.id,
                                    episode = current.episode,
                                    audio = playerAudio,
                                    titleHint = current.anime.streamTitleHint(),
                                    avoidHost = playingHost,
                                ).sources
                            },
                        )
                        if (armed.isNotEmpty()) {
                            streamServers.rememberLane(
                                anilistId = current.anime.id,
                                episode = current.episode,
                                audio = playerAudio,
                                sources = armed,
                                lane = site.anikitty.app.data.servers.PlayableWarmCache.LANE_SHADOW,
                            )
                        }
                        armed
                    }
                },
                onSeedShadow = if (demo || site.anikitty.app.data.demo.DemoLibrary.find(current.anime.id) != null) {
                    null
                } else {
                    {
                        streamServers.takeProbedShadow(
                            anilistId = current.anime.id,
                            episode = current.episode,
                            audio = playerAudio,
                        )
                    }
                },
                totalEpisodes = current.anime.releasedEpisodeCount().coerceAtLeast(current.episode),
                watchedThrough = watchedThrough,
                audio = playerAudio,
                isMovie = current.anime.format.equals("MOVIE", ignoreCase = true),
                onPickEpisode = { picked ->
                    if (picked != current.episode) openResolved(picked, playerAudio)
                },
                onPickAudio = { picked ->
                    if (picked != playerAudio) openResolved(current.episode, picked)
                },
                episodeSlides = current.anime.episodeItems().map { item ->
                    EpisodeSlide(
                        number = item.number,
                        title = item.title,
                        imageUrl = item.thumbnailUrl?.takeIf { url ->
                            url.isNotBlank() && url != current.anime.coverImageUrl
                        },
                        marker = item.marker,
                    )
                },
                fallbackArt = current.anime.bannerImageUrl ?: current.anime.coverImageUrl,
                stageModifier = artModifier,
                affinitySeedHosts = { streamServers.affinitySeedHosts() },
                affinitySeedProviders = { streamServers.affinitySeedProviders() },
            )
        }
        is Screen.Person -> {
            WideColumn {
                PersonPage(
                    malId = current.malId,
                    aniList = aniList,
                    historyDao = historyDao,
                    onBack = { screen = peopleBack(peopleTrail, screen, personBack, characterBack, tmdbPersonBack) },
                    onOpenAnime = { anime -> openDetail(anime) },
                    onOpenMalTitle = { openMalTitle(it) },
                    onOpenPerson = { id ->
                        peopleTrail.add(screen)
                        screen = Screen.Person(id)
                    },
                    onOpenCharacter = { id ->
                        peopleTrail.add(screen)
                        screen = Screen.Character(id)
                    },
                    onOpenTmdbPerson = { id ->
                        peopleTrail.add(screen)
                        screen = Screen.TmdbPerson(id)
                    },
                )
            }
        }
        is Screen.TmdbPerson -> {
            WideColumn {
                TmdbPersonPage(
                    tmdbId = current.tmdbId,
                    aniList = aniList,
                    historyDao = historyDao,
                    onBack = { screen = peopleBack(peopleTrail, screen, personBack, characterBack, tmdbPersonBack) },
                    onOpenAnime = { anime -> openDetail(anime) },
                    onOpenPerson = { id ->
                        peopleTrail.add(screen)
                        screen = Screen.Person(id)
                    },
                )
            }
        }
        Screen.PeopleSearch -> {
            WideColumn {
                PeopleSearchPage(
                    onBack = { screen = Screen.Tabs },
                    onOpenPerson = { malId ->
                        personBack = Screen.PeopleSearch
                        screen = Screen.Person(malId)
                    },
                )
            }
        }
        is Screen.Browse -> {
            BrowsePage(
                chart = current.chart,
                aniList = aniList,
                onBack = { screen = browseBack },
                onOpen = { anime -> openDetail(anime) },
            )
        }
        is Screen.Character -> {
            WideColumn {
                CharacterPage(
                    malId = current.malId,
                    aniList = aniList,
                    historyDao = historyDao,
                    onBack = { screen = peopleBack(peopleTrail, screen, personBack, characterBack, tmdbPersonBack) },
                    onOpenAnime = { anime -> openDetail(anime) },
                    onOpenMalTitle = { openMalTitle(it) },
                    onOpenPerson = { personId ->
                        peopleTrail.add(screen)
                        screen = Screen.Person(personId)
                    },
                )
            }
        }
        is Screen.Detail -> {
            TitleDetailScreen(
                anime = current.anime,
                initialEpisode = current.startEpisode,
                autoPlay = current.autoPlay,
                openComments = current.openComments,
                streamServers = streamServers,
                historyDao = historyDao,
                aniList = aniList,
                onBack = { popDetailOrTabs() },
                onChangeSource = {
                    detailBackStack = emptyList()
                    screen = Screen.Tabs
                    storeReturnTab = "home"
                    tab = "store"
                },
                onOpenRelated = { related ->
                    openDetail(related, pushCurrent = true)
                },
                onOpenPerson = { malId ->
                    personBack = screen
                    screen = Screen.Person(malId)
                },
                onOpenMalTitle = { openMalTitle(it) },
                onOpenCharacter = { malId ->
                    characterBack = screen
                    screen = Screen.Character(malId)
                },
                onOpenTmdbPerson = { tmdbId ->
                    tmdbPersonBack = screen
                    screen = Screen.TmdbPerson(tmdbId)
                },
                onOpenGenre = { genre ->
                    searchGenre = genre
                    detailBackStack = emptyList()
                    screen = Screen.Tabs
                    tab = "search"
                },
                aniListAuth = aniListAuth,
                aniListSync = aniListSync,
                accountStore = accountStore,
                accountApi = accountApi,
                accountSync = accountSync,
                onPlay = { episode, sources, resolvedAnime ->
                    screen = Screen.Player(resolvedAnime, episode, sources)
                },
                posterModifier = artModifier,
            )
        }
        else -> {
            if (isTelevision()) {
                if (tab == "store") {
                    ExtensionStoreFeed(
                        catalog = streamServers,
                        onBack = {
                            tab = "home"
                            tvSettings = true
                        },
                    )
                } else if (tvSettings) {
                    SettingsFeed(
                        demo = demo,
                        catalog = streamServers,
                        aniList = aniList,
                        aniListAuth = aniListAuth,
                        aniListSync = aniListSync,
                        anifuseApi = anifuseApi,
                        anifuseStore = anifuseStore,
                        accountLabel = accountLabel,
                        syncLabel = syncLabel,
                        pendingPushCount = pendingPushCount,
                        onSyncLabel = { syncLabel = it },
                        linkStatus = aniLinkStatus,
                        onLinkStatus = { aniLinkStatus = it },
                        linkTick = aniLinkTick,
                        onLinkTick = { aniLinkTick++ },
                        onAccountReady = onAniListReady,
                        onSignOut = onSignOut,
                        onOpenStore = { tab = "store" },
                        onClose = { tvSettings = false },
                        onOpenBuilds = { screen = Screen.Builds },
                        onOpenProviders = { screen = Screen.Providers },
                        openAccountTick = openAccountTick,
                        onOpenLibrary = { filter ->
                            libraryFilter = filter
                            tvSettings = false
                            screen = Screen.Tabs
                            tab = "library"
                        },
                        onOpenInbox = {
                            tvSettings = false
                            screen = Screen.Inbox
                        },
                        homeLayout = homeLayout,
                        accountStore = accountStore,
                        accountApi = accountApi,
                        accountSync = accountSync,
                        onAccountSignOut = onAccountSignOut,
                    aniListAutoSync = aniListAutoSync,
                    onAniListAutoSync = { on ->
                        aniListAutoSync = on
                        aniListPrefs.edit().putBoolean("auto_sync", on).apply()
                    },
                        onExportProgress = { shareWatchProgress(context, history) },
                        onImportProgress = import@{ raw ->
                            if (demo) return@import "Import doesn't change the demo library"
                            val file = readWatchProgressBackup(raw)
                                ?: return@import "That file isn't an AniFuse watch backup"
                            val database = (context.applicationContext as AnikittyApp).database
                            val merge = database.withTransaction {
                                applyWatchImport(
                                    entries = file.entries,
                                    current = { historyDao.get(it) },
                                    write = { historyDao.upsert(it) },
                                    skip = { DemoLibrary.find(it) != null },
                                )
                            }
                            watchImportSummary(
                                merge.added,
                                merge.updated,
                                merge.kept,
                                file.skipped + merge.skipped,
                            )
                        },
                    )
                } else {
                TvShell(
                    aniList = aniList,
                    demo = demo,
                    history = history,
                    accountLabel = accountLabel,
                    signedIn = site.anikitty.app.data.mal.MalAccount.isConnected && !demo,
                    onOpen = { anime -> openDetail(anime, null) },
                    onPlay = { anime, episode -> openDetail(anime, episode, autoPlay = true) },
                    onResume = { entry, episode ->
                        scope.launch { openHistory(entry, episode, autoPlay = true) }
                    },
                    onSignOut = onSignOut,
                    onOpenSettings = { tvSettings = true },
                )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    KittyAtmosphere()
                    PhoneTabs(Modifier.fillMaxSize())
                }
            }
        }
                }

                }
            }
        }
        val television = isTelevision()
        var chatOpen by remember { mutableStateOf(false) }
        // Unread messages in the community chat, refreshed whenever the chat
        // is closed and when it closes again.
        var chatUnread by remember { mutableIntStateOf(0) }
        LaunchedEffect(accountStore?.sessionToken, chatOpen) {
            val token = accountStore?.sessionToken
            val api = accountApi
            if (api == null || token.isNullOrBlank() || chatOpen) {
                chatUnread = 0
                return@LaunchedEffect
            }
            chatUnread = runCatchingCancellable {
                api.getRoom(token, site.anikitty.app.data.account.GLOBAL_ROOM_ID).unread?.toInt() ?: 0
            }.getOrDefault(0)
        }
        // Where the reader dragged the chat bubble. Null until they move it.
        val bubblePrefs = remember(context) {
            context.getSharedPreferences("anikitty_chat_bubble", android.content.Context.MODE_PRIVATE)
        }
        var bubblePos by remember {
            mutableStateOf(
                if (bubblePrefs.contains("x")) {
                    androidx.compose.ui.geometry.Offset(
                        bubblePrefs.getFloat("x", 0f),
                        bubblePrefs.getFloat("y", 0f),
                    )
                } else {
                    null
                },
            )
        }
        val settingsOpen = tvSettings || (screen is Screen.Tabs && tab == "profile")
        val dockUp = !television && (screen is Screen.Tabs || screen is Screen.Detail)
        if (!television && (screen is Screen.Tabs || screen is Screen.Detail)) {
            DockOverlay(
                tabs = tabs,
                // Keep the dock honest: Store is a profile subflow, so leave no
                // tab selected instead of painting Profile as active.
                selectedId = if (tab == "store") "" else tab,
                profileImageUrl = profileAvatarUrl,
                onSelect = { id ->
                    if (screen is Screen.Detail) {
                        detailBackStack = emptyList()
                        screen = Screen.Tabs
                    }
                    tab = id
                },
                onExpandCast = { reopenCastTheater() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        val showChatBubble = screen !is Screen.Player && !settingsOpen && !chatOpen
        if (showChatBubble && shellSize != androidx.compose.ui.unit.IntSize.Zero) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val bubblePx = with(density) { 48.dp.toPx() }
            val bottomInset = with(density) { (if (dockUp) 86.dp else 16.dp).toPx() } +
                WindowInsets.navigationBars.getBottom(density)
            val maxX = (shellSize.width - bubblePx).coerceAtLeast(0f)
            val maxY = (shellSize.height - bubblePx).coerceAtLeast(0f)
            // Until it is dragged, the bubble sits centred above the dock.
            val home = androidx.compose.ui.geometry.Offset(
                x = (shellSize.width - bubblePx) / 2f,
                y = shellSize.height - bubblePx - bottomInset,
            )
            val current = (bubblePos ?: home).let {
                androidx.compose.ui.geometry.Offset(
                    it.x.coerceIn(0f, maxX),
                    it.y.coerceIn(0f, maxY),
                )
            }
            ShellChatBubble(
                onClick = { chatOpen = true },
                unread = chatUnread,
                modifier = Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(current.x.roundToInt(), current.y.roundToInt()) }
                    .pointerInput(shellSize, dockUp) {
                        detectDragGestures(
                            onDragEnd = {
                                val now = bubblePos ?: home
                                bubblePrefs.edit().putFloat("x", now.x).putFloat("y", now.y).apply()
                            },
                        ) { change, amount ->
                            change.consume()
                            // Read the live position, not the one captured when
                            // the gesture started.
                            val from = bubblePos ?: home
                            bubblePos = androidx.compose.ui.geometry.Offset(
                                (from.x + amount.x).coerceIn(0f, maxX),
                                (from.y + amount.y).coerceIn(0f, maxY),
                            )
                        }
                    },
            )
        }
        if (!television && screen !is Screen.Player) {
            // Clears the floating dock on tab screens; hugs the edge elsewhere.
            UndoBarHost(
                bottomInset = if (screen is Screen.Tabs || screen is Screen.Detail) 92.dp else 16.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        if (!demo) LevelMomentHost(suppressed = television || screen is Screen.Player)
        // Last in the shell, so the chat covers the page, the dock and the
        // undo bar. A separate window left the page showing above it and cut
        // the message box off at the bottom.
        if (chatOpen && screen !is Screen.Player && !settingsOpen) {
            Box(Modifier.fillMaxSize().background(KittyMono.Black)) {
                TitleChatScreen(
                    roomId = site.anikitty.app.data.account.GLOBAL_ROOM_ID,
                    title = "Community chat",
                    accountStore = accountStore,
                    accountApi = accountApi,
                    onBack = { chatOpen = false },
                    onOpenAccount = {
                        chatOpen = false
                        screen = Screen.Tabs
                        tab = "profile"
                    },
                )
            }
        }
    }
    }
    }
}

/**
 * Small chat bubble, centered above the dock. It is drawn in the dock's own
 * glass so it reads as part of the bar, and the 36dp circle sits inside a
 * 48dp hit area.
 */
@Composable
private fun ShellChatBubble(onClick: () -> Unit, unread: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(48.dp).spacePress(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .stageDockGlass(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                FluentuiSystemIconsChatOutline,
                contentDescription = if (unread > 0) "Chat, $unread unread" else "Chat",
                tint = KittyMono.White,
                modifier = Modifier.size(16.dp),
            )
        }
        if (unread > 0) {
            Text(
                text = if (unread > 99) "99+" else "$unread",
                style = KittyType.meta,
                color = KittyMono.Black,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(999.dp))
                    .background(KittyMono.White)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun DockOverlay(
    tabs: List<KittyNavTab>,
    selectedId: String,
    profileImageUrl: String?,
    onSelect: (String) -> Unit,
    onExpandCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val castSnapshot = CastNowPlaying.snapshot
    val showCastBar = CastNowPlaying.miniBarVisible(playerOpen = false)
    // UI v3: the dock is glass that floats over the page and never hides on
    // scroll — it only leaves in fullscreen playback. No plate behind it, so
    // shelves scroll under the blur.
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CastMiniControllerHost(
                visible = showCastBar || castSnapshot != null,
                onExpand = onExpandCast,
            )
            OfflinePill()
            KittyBottomNav(
                tabs = tabs,
                selectedId = selectedId,
                profileTabId = "profile",
                profileImageUrl = profileImageUrl,
                onSelect = onSelect,
            )
        }
    }
}

/** Cast remote on shell screens that do not mount KittyDock. */
@Composable
private fun CastAwayChrome(
    onExpandCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CastMiniControllerHost(
        visible = CastNowPlaying.snapshot != null,
        onExpand = onExpandCast,
        modifier = modifier,
    )
}

@Composable
private fun HomeFeed(
    aniList: AniListClient,
    aniListAuth: AniListAuthStore,
    aniListSync: AniListSync,
    demo: Boolean = false,
    history: List<WatchHistoryEntity>,
    historyDao: WatchHistoryDao,
    streamServers: ServerCatalog,
    anifuseApi: AnifuseApi,
    onOpen: (AnimeSummary, Int?) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDiscover: () -> Unit = {},
    onOpenChart: (String) -> Unit = {},
    onOpenGenre: (String) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onSeeAllContinue: () -> Unit,
    onOpenUpcoming: () -> Unit = {},
    homeLayout: HomeLayoutStore,
    shelfName: String,
    onShelfName: (String) -> Unit,
    topWindowName: String,
    onTopWindowName: (String) -> Unit,
    homeListState: LazyListState,
    releasedEpisodes: Map<Int, Int> = emptyMap(),
    onResumeContinue: (WatchHistoryEntity, Int) -> Unit,
    onOpenContinueTitle: (WatchHistoryEntity) -> Unit,
    onFinishedEpisode: suspend (AnimeSummary, Int) -> Unit = { _, _ -> },
    onOpenBuilds: () -> Unit = {},
    manga: MangaCatalog,
    onOpenManga: (MangaSummary) -> Unit = {},
    onOpenMangaBrowse: () -> Unit = {},
    profileAvatarUrl: String? = null,
    viewerName: String? = null,
) {
    val context = LocalContext.current
    if (!demo) HomeShelfMemory.hydrate(context.filesDir)
    val warmShelves = !demo && HomeShelfMemory.trending.isNotEmpty()
    var loading by remember { mutableStateOf(!warmShelves) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var trending by remember { mutableStateOf(if (demo) emptyList() else HomeShelfMemory.trending) }
    var seasonal by remember { mutableStateOf(if (demo) emptyList() else HomeShelfMemory.seasonal) }
    val scope = rememberCoroutineScope()
    var catalogJob by remember { mutableStateOf<Job?>(null) }
    val catalogBusy = loading || refreshing
    var airingToday by remember { mutableStateOf<List<AiringSlot>>(emptyList()) }
    var latestDub by remember { mutableStateOf<List<AiringSlot>>(emptyList()) }
    var ledgerSubById by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var ledgerDubById by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var latestTick by remember { mutableIntStateOf(0) }
    var latestLoading by remember { mutableStateOf(!demo) }
    var latestFailed by remember { mutableStateOf(false) }
    var latestProvidersDown by remember { mutableStateOf(false) }
    val seasonPicks = remember { recentHomeSeasons(3) }
    var selectedSeasonKey by rememberSaveable {
        mutableStateOf(seasonPicks.firstOrNull()?.let { "${it.season}:${it.year}" }.orEmpty())
    }
    val selectedSeason = remember(selectedSeasonKey, seasonPicks) {
        seasonPicks.firstOrNull { "${it.season}:${it.year}" == selectedSeasonKey }
            ?: seasonPicks.first()
    }
    var seasonRail by remember { mutableStateOf(if (demo) emptyList() else HomeShelfMemory.seasonal) }
    var seasonRailLoading by remember { mutableStateOf(false) }
    // Warm remote/provider-down cache so the next Watch Now race skips dead CDNs.
    LaunchedEffect(demo) {
        if (demo) return@LaunchedEffect
        runCatching { anifuseApi.providers() }
    }
    LaunchedEffect(demo, latestTick) {
        if (demo) {
            latestLoading = false
            latestFailed = false
            val now = System.currentTimeMillis() / 1000L
            val demoSlots = site.anikitty.app.data.demo.DemoLibrary.airing(now)
            airingToday = demoSlots
            latestDub = demoSlots.filter { (it.dubEpisodes ?: 0) > 0 }.map { slot ->
                slot.copy(episode = slot.dubEpisodes ?: slot.episode)
            }
            ledgerSubById = demoSlots.associate { it.anime.id to (it.subEpisodes ?: it.episode) }
                .filterValues { it > 0 }
            ledgerDubById = demoSlots.mapNotNull { slot ->
                val n = slot.dubEpisodes?.takeIf { it > 0 } ?: return@mapNotNull null
                slot.anime.id to n
            }.toMap()
            return@LaunchedEffect
        }
        val known = (trending + seasonal).associateBy { it.id }
        // Parallel fan-out across EVERY provider + Anikoto scrape; merge max
        // Sub/Dub per AniList id so Seasonal pills show the true hosted counts.
        if (airingToday.isEmpty() && latestDub.isEmpty()) {
            // Paint the last good snapshot right away; the network pass below refreshes it.
            site.anikitty.app.data.anifuse.LatestSubDubLedger.peek()?.let { warm ->
                airingToday = warm.subSlots
                latestDub = warm.dubSlots
                ledgerSubById = warm.subById
                ledgerDubById = warm.dubById
            }
        }
        latestLoading = airingToday.isEmpty() && latestDub.isEmpty()
        latestFailed = false
        val snapshot = runCatchingCancellable {
            site.anikitty.app.data.anifuse.LatestSubDubLedger.collectCached(
                api = anifuseApi,
                aniList = aniList,
                anikotoLatest = { streamServers.anikotoLatestUpdates(kind = "all") },
                known = known,
            )
        }.getOrNull()
        if (snapshot != null && !snapshot.isEmpty) {
            airingToday = snapshot.subSlots
            latestDub = snapshot.dubSlots
            ledgerSubById = snapshot.subById
            ledgerDubById = snapshot.dubById
            latestProvidersDown = snapshot.providersDown
            latestFailed = false
        } else {
            val now = System.currentTimeMillis() / 1000L
            val fallback = runCatchingCancellable {
                aniList.airingSchedule(now - 36 * 60 * 60, now, newestFirst = true)
            }
            val rows = fallback.getOrDefault(emptyList())
            if (fallback.isSuccess && rows.isNotEmpty()) {
                airingToday = rows
                latestDub = emptyList()
                ledgerSubById = emptyMap()
                ledgerDubById = emptyMap()
                latestFailed = false
            } else if (fallback.isFailure && airingToday.isEmpty() && latestDub.isEmpty()) {
                // A successful empty schedule is a quiet feed, not a crash.
                latestFailed = true
            }
        }
        latestLoading = false
    }
    val seasonSubById = remember(airingToday, ledgerSubById) {
        buildMap {
            putAll(ledgerSubById)
            for (slot in airingToday) {
                val n = slot.subEpisodes ?: slot.episode
                if (n > 0) put(slot.anime.id, maxOf(n, this[slot.anime.id] ?: 0))
            }
        }
    }
    val seasonDubById = remember(airingToday, latestDub, ledgerDubById) {
        buildMap {
            putAll(ledgerDubById)
            for (slot in airingToday) {
                slot.dubEpisodes?.takeIf { it > 0 }?.let {
                    put(slot.anime.id, maxOf(it, this[slot.anime.id] ?: 0))
                }
            }
            for (slot in latestDub) {
                val n = slot.dubEpisodes ?: slot.episode
                if (n > 0) put(slot.anime.id, maxOf(n, this[slot.anime.id] ?: 0))
            }
        }
    }
    LaunchedEffect(selectedSeason, demo, seasonal) {
        val current = seasonPicks.firstOrNull()
        if (demo) {
            seasonRail = site.anikitty.app.data.demo.DemoLibrary.seasonal
            seasonRailLoading = false
            return@LaunchedEffect
        }
        if (current != null &&
            selectedSeason.season == current.season &&
            selectedSeason.year == current.year &&
            seasonal.isNotEmpty()
        ) {
            seasonRail = seasonal
            seasonRailLoading = false
            return@LaunchedEffect
        }
        seasonRailLoading = true
        val loaded = runCatchingCancellable {
            aniList.seasonal(
                season = selectedSeason.season,
                seasonYear = selectedSeason.year,
                forceRefresh = false,
                perPage = 24,
            )
        }.getOrDefault(emptyList())
        seasonRail = loaded
        seasonRailLoading = false
    }
    // Miruro Home shows every shelf; the old shelf filter chips are gone.
    val shelf = HomeShelf.All
    val topWindow = HomeTopWindow.entries.firstOrNull { it.name == topWindowName } ?: HomeTopWindow.Season
    val hiddenContinue = ContinueHidden.ids
    val continueWatching = remember(history, hiddenContinue, releasedEpisodes) {
        continueQueue(history, hiddenContinue, releasedEpisodes).take(12)
    }
    // Manga you were reading joins the same Continue row, newest first. The
    // anime half is the very queue above, so its cards land exactly as before.
    val mangaProgress by manga.visibleProgress.collectAsStateWithLifecycle()
    val resumeContinueNow by androidx.compose.runtime.rememberUpdatedState(onResumeContinue)
    val openContinueTitleNow by androidx.compose.runtime.rememberUpdatedState(onOpenContinueTitle)
    val openMangaNow by androidx.compose.runtime.rememberUpdatedState(onOpenManga)
    val continueItems = remember(continueWatching, mangaProgress, releasedEpisodes, hiddenContinue) {
        homeContinueItems(
            anime = continueWatching,
            manga = mangaProgress,
            onOpenEpisode = { entry, episode -> resumeContinueNow(entry, episode) },
            onOpenManga = { summary -> openMangaNow(summary) },
            onOpenAnimeTitle = { entry -> openContinueTitleNow(entry) },
            onRemoveAnime = { entry ->
                ContinueHidden.hide(context, entry.anilistId)
                UndoBar.show(continueUndoMessage(entry.title)) {
                    ContinueHidden.reveal(context, entry.anilistId)
                }
            },
            onMarkAnimeWatched = { entry, episode ->
                scope.launch {
                    val anime = summaryFrom(entry)
                    val finished = historyDao.markEpisode(anime, episode) ?: return@launch
                    if (!demo) onFinishedEpisode(anime, finished)
                }
            },
            releasedEpisodes = releasedEpisodes,
            hiddenAnimeIds = hiddenContinue,
        )
    }
    // History starts as an empty list until Room's first emission; wait for it so
    // the Continue empty state never flashes on launch.
    val historyReady by produceState(initialValue = demo) {
        runCatchingCancellable { historyDao.observeAll().first() }
        value = true
    }
    val planToWatch = remember(history) {
        history.filter { it.listStatus.equals("PLANNING", ignoreCase = true) }.take(12)
    }
    var topTen by remember { mutableStateOf(if (demo) emptyList() else HomeShelfMemory.topTen) }
    var popular by remember { mutableStateOf(if (demo) emptyList() else HomeShelfMemory.popular) }
    var upcoming by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var upcomingDates by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var topRated by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var hiddenGems by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var recentlyAdded by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var because by remember { mutableStateOf<Pair<String, List<AnimeSummary>>?>(null) }
    var networkRow by remember { mutableStateOf<Triple<String, String?, List<AnimeSummary>>?>(null) }
    var heroLogos by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var collection by remember { mutableStateOf<Pair<String, List<AnimeSummary>>?>(null) }
    var forYou by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var forYouFrom by remember { mutableStateOf<String?>(null) }
    val forYouSpots = continueWatching.take(3)
    val forYouKey = forYouSpots.joinToString("|") { it.anilistId.toString() }
    LaunchedEffect(demo, forYouKey) {
        if (demo) {
            val spot = site.anikitty.app.data.demo.DemoLibrary.harbor
            forYouFrom = forYouBecause(listOf(spot.title))
            forYou = spot.recommendations.filter { it.id != spot.id }
            return@LaunchedEffect
        }
        if (forYouSpots.isEmpty()) {
            forYou = emptyList()
            forYouFrom = null
            return@LaunchedEffect
        }
        val loaded = coroutineScope {
            forYouSpots.map { spot ->
                async {
                    spot to runCatchingCancellable { aniList.media(spot.anilistId) }.getOrNull()
                }
            }.awaitAll()
        }
        val seen = forYouSpots.map { it.anilistId }.toMutableSet()
        val picked = mutableListOf<AnimeSummary>()
        for ((_, full) in loaded) {
            for (rec in full?.recommendations.orEmpty()) {
                if (!seen.add(rec.id)) continue
                picked.add(rec)
            }
        }
        forYouFrom = forYouBecause(loaded.map { (spot, full) -> full?.title ?: spot.title })
        forYou = picked.take(12)
    }

    fun reload(fromPull: Boolean = false, silent: Boolean = false) {
        if (demo) {
            trending = site.anikitty.app.data.demo.DemoLibrary.featured
            seasonal = site.anikitty.app.data.demo.DemoLibrary.seasonal
            popular = site.anikitty.app.data.demo.DemoLibrary.featured
            airingToday = site.anikitty.app.data.demo.DemoLibrary.airing(System.currentTimeMillis() / 1000L)
            val film = site.anikitty.app.data.demo.DemoLibrary.catalog.firstOrNull { it.format == "MOVIE" }
            upcoming = listOfNotNull(film)
            upcomingDates = film?.let { mapOf(it.id to "2026") }.orEmpty()
            site.anikitty.app.data.demo.DemoLibrary.catalog.forEach { anime ->
                val clip = site.anikitty.app.data.demo.DemoLibrary.clip(context, anime.id) ?: return@forEach
                site.anikitty.app.data.servers.SourceBadgeCache.remember(context, anime.id, 0, listOf(clip))
                anime.episodeItems().forEach { item ->
                    site.anikitty.app.data.servers.SourceBadgeCache.remember(
                        context,
                        anime.id,
                        item.number,
                        listOf(clip),
                    )
                }
            }
            prefetchCovers(context, trending)
            loading = false
            refreshing = false
            error = null
            return
        }
        if (fromPull) latestTick++
        if (catalogJob?.isActive == true) {
            if (!fromPull) return
            catalogJob?.cancel()
        }
        catalogJob = scope.launch {
            if (fromPull) refreshing = true else if (!silent) loading = true
            error = null
            runCatchingCancellable {
                if (fromPull) aniList.invalidateCache()
                coroutineScope {
                    val t = async { aniList.trending(forceRefresh = fromPull) }
                    val s = async { aniList.seasonal(forceRefresh = fromPull) }
                    val p = async { aniList.popular(forceRefresh = fromPull) }
                    val seasonTop = async {
                        val now = java.util.Calendar.getInstance()
                        val season = when (now.get(java.util.Calendar.MONTH)) {
                            in 0..2 -> "WINTER"
                            in 3..5 -> "SPRING"
                            in 6..8 -> "SUMMER"
                            else -> "FALL"
                        }
                        runCatchingCancellable {
                            aniList.browse(
                                season = season,
                                seasonYear = now.get(java.util.Calendar.YEAR),
                                sort = "TRENDING_DESC",
                                perPage = 12,
                            )
                        }.getOrDefault(emptyList())
                    }
                    trending = t.await()
                    seasonal = s.await()
                    topTen = seasonTop.await().ifEmpty { trending }.take(10)
                    popular = p.await()
                    HomeShelfMemory.bind(context.filesDir)
                    HomeShelfMemory.save(trending, seasonal, popular, topTen)
                    prefetchCovers(context, trending + seasonal + topTen + popular)
                }
            }.onFailure {
                if (it is CancellationException) throw it
                error = friendlyFailure(it.message)
            }
            loading = false
            refreshing = false
            if (error != null && trending.isEmpty()) return@launch
            runCatchingCancellable {
                val shown = trending + seasonal + topTen
                val catalog = TmdbCatalog.shared(context)
                val heroes = trending.take(5).map { it.id }
                val art = runCatchingCancellable { withContext(Dispatchers.IO) { catalog.heroArt(heroes) } }.getOrDefault(emptyMap())
                if (art.isNotEmpty()) {
                    heroLogos = art.mapNotNull { (id, pair) -> pair.first?.let { id to it } }.toMap()
                    trending = trending.map { anime ->
                        val backdrop = art[anime.id]?.second
                        if (backdrop != null) anime.copy(bannerImageUrl = backdrop) else anime
                    }
                }
                suspend fun showsFor(ids: List<Int>): List<AnimeSummary> {
                    return ids.take(8).mapNotNull { id ->
                        shown.firstOrNull { it.id == id } ?: runCatchingCancellable { aniList.media(id) }.getOrNull()
                    }
                }
                val dated = runCatchingCancellable { withContext(Dispatchers.IO) { catalog.upcomingTitles() } }.getOrDefault(emptyList())
                val upcomingShows = dated.mapNotNull { item ->
                    showsFor(listOf(item.anilistId)).firstOrNull()?.let { it to item.dateLabel }
                }
                upcoming = upcomingShows.map { it.first }
                upcomingDates = upcomingShows.associate { it.first.id to it.second }
                topRated = showsFor(runCatchingCancellable { withContext(Dispatchers.IO) { catalog.topRatedIds() } }.getOrDefault(emptyList()))
                hiddenGems = runCatchingCancellable { hiddenGemTitles(aniList) }.getOrDefault(emptyList())
                recentlyAdded = runCatchingCancellable { aniList.browse(sort = "ID_DESC", perPage = 12) }.getOrDefault(emptyList())
                val watched = continueWatching.firstOrNull()
                if (watched != null) {
                    val related = showsFor(
                        runCatchingCancellable { withContext(Dispatchers.IO) { catalog.becauseYouWatched(watched.anilistId) } }
                            .getOrDefault(emptyList()),
                    )
                    because = if (related.isNotEmpty()) watched.title to related else null
                }
                val shelf = trending.firstOrNull()?.let { anime ->
                    runCatchingCancellable { withContext(Dispatchers.IO) { catalog.networkShelf(anime.id) } }.getOrNull()
                }
                if (shelf != null) {
                    val onNetwork = showsFor(shelf.anilistIds)
                    networkRow = if (onNetwork.isNotEmpty()) Triple(shelf.name, shelf.logoUrl, onNetwork) else null
                }
                val seed = continueWatching.firstOrNull()?.anilistId ?: trending.firstOrNull()?.id
                if (seed != null) {
                    val group = runCatchingCancellable { withContext(Dispatchers.IO) { catalog.collection(seed) } }.getOrNull()
                    val shows = group?.second.orEmpty().mapNotNull { id ->
                        shown.firstOrNull { it.id == id }
                            ?: trending.firstOrNull { it.id == id }
                            ?: runCatchingCancellable { aniList.media(id) }.getOrNull()
                    }
                    collection = if (group != null && shows.isNotEmpty()) group.first to shows else null
                }
            }.onFailure {
                if (it is CancellationException) throw it
            }
        }
    }

    LaunchedEffect(Unit) { reload(silent = !demo && HomeShelfMemory.fresh()) }

    val openCatalog: (AnimeSummary) -> Unit = { anime ->
        val known = site.anikitty.app.data.demo.DemoLibrary.find(anime.id)
        if (!demo && known == null) {
            scope.launch { historyDao.touchFromCatalog(anime) }
        }
        onOpen(known ?: anime, null)
    }
    val shuffleCatalog = {
        val pool = (trending + seasonal).filter { it.onShelf(shelf) }.distinctBy { it.id }
        if (pool.isNotEmpty()) openCatalog(pool.random())
    }

    val nowSec = System.currentTimeMillis() / 1000L
    val latestSlots = airingToday.filter { it.onHomeShelf(shelf, nowSec) }
    val latestDubSlots = latestDub.filter { it.onHomeShelf(shelf, nowSec) }
    val heroItems = trending.filter { it.onShelf(shelf) }
    val rankedSource = if (topWindow == HomeTopWindow.Trending) {
        trending
    } else {
        topTen.ifEmpty { trending }
    }
    val pageBrush = kittyPageBrush(LookState.look != "amoled")
    Box(modifier = Modifier.fillMaxSize().background(pageBrush)) {
        when {
            loading && trending.isEmpty() -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    HomeBar(
                        onOpenAccount = onOpenAccount,
                        avatarUrl = profileAvatarUrl,
                    )
                    // Home v2 skeleton: the exact hero, section head and card shapes,
                    // so nothing jumps when data lands. ShimmerBox holds still under reduced motion.
                    val skeleton = rememberHomeAdaptive()
                    ShimmerBox(
                        modifier = Modifier
                            .padding(start = skeleton.gutter, end = skeleton.gutter, top = 4.dp)
                            .fillMaxWidth()
                            .height(skeleton.heroHeight)
                            .clip(RoundedCornerShape(KittyRadius.xs)),
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .padding(start = skeleton.gutter, top = 36.dp, bottom = 20.dp)
                            .width(160.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                    ProvideHomeAdaptive(skeleton.maxWidth) {
                        ContinueSkeletonRow()
                    }
                }
            }
            error != null && trending.isEmpty() -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HomeBar(
                        onOpenAccount = onOpenAccount,
                        avatarUrl = profileAvatarUrl,
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    KittyEmptyState(
                        title = "Couldn't load the catalog",
                        body = error ?: "Check your connection and try again.",
                        actionLabel = "Retry",
                        onAction = { reload() },
                    )
                }
            }
            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val homeAdaptive = homeAdaptiveFor(maxWidth)
                val topAiringItems = (seasonal + trending)
                    .filter { it.status.equals("RELEASING", ignoreCase = true) && it.onShelf(shelf) }
                    .distinctBy { it.id }
                    .take(homeAdaptive.shelfTake)
                // Upcoming moved to its own screen; the home shelves stay playable.
                val upcomingItems = upcoming
                val listedIds = history.mapNotNull { entry ->
                    entry.anilistId.takeIf { !entry.listStatus.isNullOrBlank() }
                }.toSet()
                var listedExtra by remember { mutableStateOf(setOf<Int>()) }
                val savedIds = listedIds + listedExtra
                val resumeById = remember(history) {
                    history
                        .filter { it.episodesFinished() > 0 || it.positionMs > 0L }
                        .associate { it.anilistId to it.episode.coerceAtLeast(1) }
                }
                fun addToPlan(anime: AnimeSummary) {
                    if (anime.id in savedIds) return
                    listedExtra = listedExtra + anime.id
                    if (demo || site.anikitty.app.data.demo.DemoLibrary.find(anime.id) != null) return
                    scope.launch {
                        val existing = historyDao.get(anime.id)
                        val episode = existing?.episode ?: 1
                        historyDao.upsert(
                            WatchHistoryEntity(
                                anilistId = anime.id,
                                title = anime.title,
                                coverImageUrl = anime.coverImageUrl ?: existing?.coverImageUrl,
                                episode = episode,
                                positionMs = existing?.positionMs ?: 0L,
                                durationMs = existing?.durationMs ?: 0L,
                                updatedAtEpochMs = System.currentTimeMillis(),
                                listStatus = "PLANNING",
                                malId = anime.malId ?: existing?.malId,
                            ),
                        )
                        if (!demo) {
                            aniListSync.pushListStatus(
                                anilistId = anime.id,
                                status = "PLANNING",
                                episode = episode,
                                totalEpisodes = anime.episodes,
                            )
                        }
                    }
                }
                val openAt: (AnimeSummary, Int?) -> Unit = { anime, episode ->
                    val known = site.anikitty.app.data.demo.DemoLibrary.find(anime.id)
                    if (!demo && known == null) {
                        scope.launch { historyDao.touchFromCatalog(anime) }
                    }
                    onOpen(known ?: anime, episode)
                }
                fun watchEpisode(anime: AnimeSummary): Int {
                    val entry = history.firstOrNull { it.anilistId == anime.id } ?: return 1
                    val cap = releasedEpisodes[anime.id]
                    val raw = continueCue(entry, cap)?.episode ?: entry.episode.coerceAtLeast(1)
                    return if (cap != null && cap > 0) raw.coerceAtMost(cap) else raw
                }
                fun railEntries(items: List<AnimeSummary>, dates: Map<Int, String> = emptyMap()) =
                    items.map { anime ->
                        HomeRailEntry(
                            id = anime.id,
                            title = anime.title,
                            imageUrl = anime.coverImageUrl,
                            meta = homeRailMeta(anime, dates[anime.id]),
                            live = anime.status.equals("RELEASING", ignoreCase = true),
                            onClick = { openAt(anime, null) },
                        )
                    }
                ProvideHomeAdaptive(maxWidth) {
                // The spec bar carries no refresh icon; pulling the feed refreshes it.
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { reload(fromPull = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                LazyColumn(
                    state = homeListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = homeAdaptive.contentMaxWidth)
                        .align(Alignment.TopCenter)
                        .nestedScroll(rememberDockScroll()),
                    contentPadding = PaddingValues(bottom = homeAdaptive.bottomPad),
                ) {
                    val enabledSections = homeLayout.sections().filter { it.enabled }
                    val enabledIds = enabledSections.map { it.id }.toSet()
                    val showHero = "featured" in enabledIds && heroItems.isNotEmpty()
                    val resumeFirst = "continue" in enabledIds && continueItems.isNotEmpty()

                    // home.jpg: the brand bar, then the hero as an inset card
                    // under it (not full-bleed behind the bar).
                    item(key = "hero", contentType = "hero") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HomeBar(
                                onOpenAccount = onOpenAccount,
                                avatarUrl = profileAvatarUrl,
                            )
                            HomeGreeting(
                                greeting = homeGreeting(
                                    java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                                    viewerName,
                                ),
                                line = homeGreetingLine(continueWatching.size, airingToday.size),
                                onSurprise = shuffleCatalog.takeIf { trending.isNotEmpty() || seasonal.isNotEmpty() },
                                level = rememberLevel(),
                                onLevel = onOpenAccount,
                            )
                            // One-time: AniList sync ended, connect MyAnimeList.
                            MalMovedNotice(Modifier.padding(top = 6.dp, bottom = 6.dp))
                            if (resumeFirst) {
                                HomeBlock(
                                    title = "Continue watching",
                                    subtitle = "${continueItems.size}",
                                    note = "in progress",
                                    onMore = onSeeAllContinue,
                                ) {
                                    HomeContinueMixedRow(continueItems)
                                }
                            }
                            if (showHero) {
                                HomeFeatured(
                                    items = heroItems,
                                    onOpen = { openAt(it, null) },
                                    onWatch = { anime -> openAt(anime, watchEpisode(anime)) },
                                    onAdd = ::addToPlan,
                                    savedIds = savedIds,
                                    resumeById = resumeById,
                                    logos = heroLogos,
                                    inset = true,
                                    heading = if (airingToday.isNotEmpty()) "Fresh today" else "Spotlight",
                                    short = resumeFirst,
                                )
                            }
                        }
                    }
                    if (!demo) {
                        item(key = "update", contentType = "update") {
                            SideloadUpdateBanner(onOpen = onOpenBuilds)
                        }
                    }
                    enabledSections.forEach { section ->
                        if (section.id == "featured") return@forEach
                        when (section.id) {
                            "continue" -> {
                                if (continueWatching.isNotEmpty() && LookState.abandonedReminders) {
                                    val stale = continueWatching.firstOrNull {
                                        System.currentTimeMillis() - it.updatedAtEpochMs >
                                            14L * 24 * 60 * 60 * 1000
                                    }
                                    if (stale != null) item(key = "stale", contentType = "note") {
                                        val episode = (
                                            continueCue(stale, releasedEpisodes[stale.anilistId])?.episode
                                                ?: stale.episode
                                            ).coerceAtLeast(1)
                                        Text(
                                            "You left ${stale.title} a while ago. Tap to resume episode $episode.",
                                            color = LocalKittyPalette.current.muted,
                                            fontSize = 13.sp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clickable { onResumeContinue(stale, episode) }
                                                .padding(horizontal = 16.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                // Empty state for a first run: say what lands here and offer one way in.
                                if (historyReady && continueWatching.isEmpty() && continueItems.isEmpty() &&
                                    !demo && trending.isNotEmpty()
                                ) {
                                    item(key = "continue-empty", contentType = "note") {
                                        HomeBlock(title = "Continue watching") {
                                            KittyEmptyState(
                                                title = "Nothing in progress",
                                                body = "Start an episode and it shows up here, right where you stopped.",
                                                actionLabel = "Browse trending",
                                                onAction = onOpenDiscover,
                                                modifier = Modifier.padding(horizontal = homeAdaptive.gutter),
                                            )
                                        }
                                    }
                                }
                                if (!resumeFirst && continueItems.isNotEmpty()) item(key = "continue", contentType = "continue") {
                                    HomeBlock(
                                        title = "Continue watching",
                                        subtitle = "${continueItems.size}",
                                        note = "in progress",
                                        onMore = onSeeAllContinue,
                                    ) {
                                        HomeContinueMixedRow(continueItems)
                                    }
                                }
                            }
                            "fresh" -> {
                                val showLatest = latestSlots.isNotEmpty() ||
                                    latestDubSlots.isNotEmpty() ||
                                    latestLoading ||
                                    latestFailed
                                if (showLatest) {
                                    item(key = "fresh", contentType = "fresh") {
                                        HomeLatestEpisodes(
                                            slots = latestSlots,
                                            dubSlots = latestDubSlots,
                                            onOpen = { slot -> openAt(slot.anime, slot.episode) },
                                            onSeeAll = onOpenSchedule,
                                            loading = latestLoading,
                                            failed = latestFailed,
                                            onRetry = { latestTick++ },
                                            providersDown = latestProvidersDown,
                                        )
                                    }
                                }
                            }
                            "manga" -> item(key = "manga", contentType = "manga") {
                                HomeMangaShelf(
                                    catalog = manga,
                                    onOpen = onOpenManga,
                                    onSeeAll = onOpenMangaBrowse,
                                )
                            }
                            "airing" -> {
                                // Home v2: a dense list with real air times breaks up the poster strips.
                                val airingNowSec = System.currentTimeMillis() / 1000L
                                if (homeAiringToday(airingToday, airingNowSec).isNotEmpty()) {
                                    item(key = "airing-today", contentType = "airing-today") {
                                        HomeBlock(title = "Airing today", onMore = onOpenSchedule) {
                                            HomeAiringTodayList(
                                                slots = airingToday,
                                                nowSec = airingNowSec,
                                                onOpen = { slot -> openAt(slot.anime, null) },
                                                onMore = onOpenSchedule,
                                            )
                                        }
                                    }
                                }
                                if (topAiringItems.isNotEmpty()) item(key = "airing", contentType = "airing") {
                                    HomeBlock(
                                        title = "Top Airing",
                                        subtitle = "${topAiringItems.size}",
                                        note = "releasing now",
                                        onMore = onOpenSchedule,
                                    ) {
                                        HomePosterRow(
                                            items = topAiringItems,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                                if (upcomingItems.isNotEmpty()) item(key = "upcoming", contentType = "posters") {
                                    HomeBlock(
                                        title = "Upcoming",
                                        subtitle = "${upcomingItems.size}",
                                        note = "not aired yet",
                                        onMore = onOpenUpcoming,
                                    ) {
                                        HomePosterRow(
                                            items = upcomingItems,
                                            onOpen = openCatalog,
                                            captions = upcomingDates,
                                        )
                                    }
                                }
                            }
                            "trending" -> {
                                val shownTrending = trending.filter { it.onShelf(shelf) }
                                if (shownTrending.isNotEmpty()) item(key = "trending", contentType = "posters") {
                                    HomeBlock(
                                        title = "Trending Now",
                                        subtitle = "${shownTrending.size}",
                                        note = "shows rising today",
                                        onMore = onOpenSearch,
                                    ) {
                                        HomePosterRow(
                                            items = shownTrending,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "popular" -> {
                                val shownPopular = popular.filter { it.onShelf(shelf) }
                                if (shownPopular.isNotEmpty()) item(key = "popular", contentType = "posters") {
                                    HomeBlock(
                                        title = "Popular Anime",
                                        subtitle = "All-time favorites on AniList",
                                        onMore = onOpenSearch,
                                    ) {
                                        HomePosterRow(
                                            items = shownPopular,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "rated" -> {
                                val shownRated = topRated.filter { it.onShelf(shelf) }
                                if (shownRated.isNotEmpty()) item(key = "rated", contentType = "rated") {
                                    HomeBlock(
                                        title = "Top Rated",
                                        subtitle = "${shownRated.size}",
                                        note = "highest scored",
                                        onMore = onOpenSearch,
                                    ) {
                                        HomePosterRow(
                                            items = shownRated,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "recent" -> {
                                val shown = recentlyAdded.filter { it.onShelf(shelf) }
                                if (shown.isNotEmpty()) item(key = "recent", contentType = "posters") {
                                    HomeBlock(
                                        title = "Recently Added",
                                        subtitle = "${shown.size}",
                                        note = "new on the catalog",
                                        onMore = onOpenSearch,
                                    ) {
                                        HomePosterRow(
                                            items = shown,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "season" -> {
                                val shownSeason = seasonRail.filter { it.onShelf(shelf) }
                                if (shownSeason.isNotEmpty() || seasonRailLoading) {
                                    item(key = "season", contentType = "seasonal") {
                                        HomeSeasonalSection(
                                            seasons = seasonPicks,
                                            selected = selectedSeason,
                                            onSelectSeason = {
                                                selectedSeasonKey = "${it.season}:${it.year}"
                                            },
                                            items = shownSeason,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                            loading = seasonRailLoading,
                                            onOpen = openCatalog,
                                            onMore = onOpenSchedule,
                                        )
                                    }
                                }
                            }
                            "foryou" -> {
                                val shownForYou = forYou.filter { it.onShelf(shelf) }
                                if (shownForYou.isNotEmpty()) item(key = "foryou", contentType = "posters") {
                                    HomeBlock(
                                        title = "Recommended For You",
                                        subtitle = "${shownForYou.size}",
                                        note = forYouFrom,
                                    ) {
                                        HomePosterRow(
                                            items = shownForYou,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "because" -> because?.let { (title, shows) ->
                                val shownBecause = shows.filter { it.onShelf(shelf) }
                                if (shownBecause.isNotEmpty()) item(key = "because", contentType = "because") {
                                    HomeBlock(
                                        title = "Because You Watched",
                                        subtitle = "${shownBecause.size}",
                                        note = title,
                                    ) {
                                        HomePosterRow(
                                            items = shownBecause,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "gems" -> {
                                val shown = hiddenGems.filter { it.onShelf(shelf) }
                                if (shown.size >= 4) item(key = "gems", contentType = "posters") {
                                    HomeBlock(
                                        title = "Hidden Gems",
                                        subtitle = "${shown.size} picks",
                                        note = "high scores, smaller audiences",
                                        onMore = onOpenDiscover,
                                    ) {
                                        HomePosterRow(
                                            items = shown,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "top" -> {
                                val ranked = rankedSource.filter { it.onShelf(shelf) }
                                if (ranked.isNotEmpty()) item(key = "top10", contentType = "rank") {
                                    HomeBlock(
                                        title = "Top 10",
                                        subtitle = topWindow.label,
                                        onMore = onOpenDiscover,
                                    ) {
                                        HomeTopWindowChips(
                                            selected = topWindow,
                                            onSelect = { onTopWindowName(it.name) },
                                        )
                                        HomeRankRow(items = ranked, onOpen = openCatalog)
                                    }
                                }
                            }
                            "plan" -> if (planToWatch.isNotEmpty()) item(key = "plan", contentType = "posters") {
                                HomeBlock(
                                    title = "Plan to watch",
                                    subtitle = "${planToWatch.size}",
                                    note = "waiting for you",
                                ) {
                                    HomePosterRow(
                                        items = planToWatch.map { entry ->
                                            AnimeSummary(
                                                id = entry.anilistId,
                                                title = entry.title,
                                                coverImageUrl = entry.coverImageUrl,
                                                episodes = null,
                                                format = null,
                                                averageScore = null,
                                                malId = entry.malId,
                                            )
                                        },
                                        onOpen = { anime ->
                                            scope.launch {
                                                val known = site.anikitty.app.data.demo.DemoLibrary.find(anime.id)
                                                onOpen(known ?: aniList.media(anime.id) ?: anime, null)
                                            }
                                        },
                                    )
                                }
                            }
                            "network" -> networkRow?.let { (name, logo, shows) ->
                                val shownNetwork = shows.filter { it.onShelf(shelf) }
                                if (shownNetwork.isEmpty()) return@let
                                item(key = "network", contentType = "network") {
                                    HomeBlock(title = name, subtitle = "Same network") {
                                        if (!logo.isNullOrBlank()) {
                                            coil.compose.AsyncImage(
                                                model = logo,
                                                contentDescription = name,
                                                modifier = Modifier
                                                    .padding(horizontal = 16.dp)
                                                    .padding(bottom = 8.dp)
                                                    .height(28.dp),
                                            )
                                        }
                                        HomePosterRow(
                                            items = shownNetwork,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "collection" -> collection?.let { (name, shows) ->
                                val shownCollection = shows.filter { it.onShelf(shelf) }
                                if (shownCollection.isNotEmpty()) item(key = "collection", contentType = "collection") {
                                    HomeBlock(title = name, subtitle = "Same collection") {
                                        HomePosterRow(
                                            items = shownCollection,
                                            onOpen = openCatalog,
                                            subById = seasonSubById,
                                            dubById = seasonDubById,
                                            releasedById = releasedEpisodes,
                                        )
                                    }
                                }
                            }
                            "genres" -> item(key = "genres", contentType = "chips") {
                                HomeBlock(title = "Genres") {
                                    HomeGenreRow(
                                        names = listOf(
                                            "Action",
                                            "Romance",
                                            "Fantasy",
                                            "Comedy",
                                            "Drama",
                                            "Adventure",
                                            "Mystery",
                                            "Slice of Life",
                                        ),
                                        onOpen = onOpenGenre,
                                    )
                                }
                            }
                        }
                    }
                    if (enabledSections.isEmpty()) {
                        item(key = "empty-home", contentType = "note") {
                            Text(
                                "Every home row is turned off. Turn them back on in Settings.",
                                color = LocalKittyPalette.current.muted,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                        }
                    }
                    if (!demo) {
                        item(key = "discord", contentType = "discord") {
                            HomeDiscordBanner()
                        }
                    }
                    item(key = "security-note", contentType = "note") {
                        HomeSecurityNote(onOpen = onOpenBuilds)
                    }
                }
                }
                }
                }
            }
        }
    }
}

private fun prefetchCovers(context: android.content.Context, animes: List<AnimeSummary>) {
    val loader = coil.Coil.imageLoader(context)
    animes.take(24).mapNotNull { it.coverImageUrl }.distinct().forEach { url ->
        val key = site.anikitty.app.ui.components.coverCacheKey(url, 360, 540)
        loader.enqueue(
            coil.request.ImageRequest.Builder(context)
                .data(url)
                .size(360, 540)
                .memoryCacheKey(key)
                .diskCacheKey(key)
                .build(),
        )
    }
    animes.take(8).mapNotNull { it.bannerImageUrl }.distinct().forEach { url ->
        val key = site.anikitty.app.ui.components.coverCacheKey(url, 1280, 720)
        loader.enqueue(
            coil.request.ImageRequest.Builder(context)
                .data(url)
                .size(1280, 720)
                .memoryCacheKey(key)
                .diskCacheKey(key)
                .build(),
        )
    }
}

/** Subtitle for the home row built from the shows someone is still watching. */
internal fun forYouBecause(titles: List<String>): String? {
    val names = titles.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (names.isEmpty()) return null
    val joined = when (names.size) {
        1 -> names[0]
        2 -> "${names[0]} and ${names[1]}"
        else -> names.dropLast(1).joinToString(", ") + ", and " + names.last()
    }
    return "Because you watch $joined"
}

/**
 * Send a finished-episode count to AniList. Demo titles stay on the phone.
 * When the summary has no episode total, look it up so the last episode can
 * complete the list.
 */
/**
 * Sends the finished count to AniList.
 * Returns the list status that was saved, or null when nothing was saved.
 * The title page uses that status so the My List chip matches the list.
 */
private suspend fun pushFinishedEpisode(
    aniList: AniListClient,
    aniListSync: AniListSync,
    anime: AnimeSummary,
    finished: Int,
): String? {
    if (site.anikitty.app.data.demo.DemoLibrary.find(anime.id) != null) return null
    val total = anime.episodes?.takeIf { it > 0 }
        ?: runCatchingCancellable { aniList.media(anime.id)?.episodes?.takeIf { it > 0 } }.getOrNull()
    val saved = aniListSync.pushProgress(
        anilistId = anime.id,
        episode = finished,
        totalEpisodes = total,
    )
    if (!saved) return null
    // Room already holds the status the mark implied (COMPLETED, CURRENT, or a kept REPEATING).
    return aniListSync.localListStatus(anime.id)
        ?: if (total != null && finished >= total) "COMPLETED" else "CURRENT"
}

internal fun summaryFrom(entry: WatchHistoryEntity) = AnimeSummary(
    id = entry.anilistId,
    title = entry.title,
    coverImageUrl = entry.coverImageUrl,
    episodes = null,
    format = null,
    averageScore = null,
    malId = entry.malId,
)

private fun listStatusBadge(status: String?): String? = when (status?.uppercase()) {
    "CURRENT", "REPEATING" -> "Watching"
    "COMPLETED" -> "Done"
    "PLANNING" -> "Plan"
    "PAUSED" -> "Paused"
    "DROPPED" -> "Dropped"
    else -> null
}

@Composable
private fun TitleDetailScreen(
    anime: AnimeSummary,
    initialEpisode: Int?,
    autoPlay: Boolean = false,
    openComments: Boolean = false,
    streamServers: ServerCatalog,
    historyDao: WatchHistoryDao,
    aniList: AniListClient,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenRelated: (AnimeSummary) -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenMalTitle: (Int) -> Unit,
    onOpenCharacter: (Int) -> Unit,
    onOpenTmdbPerson: (Int) -> Unit = {},
    onOpenGenre: (String) -> Unit,
    aniListAuth: AniListAuthStore,
    aniListSync: AniListSync,
    onPlay: (episode: Int, sources: List<PlayableSource>, anime: AnimeSummary) -> Unit,
    posterModifier: Modifier = Modifier,
    accountStore: site.anikitty.app.data.account.AccountStore? = null,
    accountApi: site.anikitty.app.data.account.AccountApi? = null,
    accountSync: site.anikitty.app.data.account.AccountSync? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val selectedId by streamServers.selectedId.collectAsStateWithLifecycle()
    val resolvers by streamServers.resolvers.collectAsStateWithLifecycle()
    val activeServer = remember(selectedId, resolvers) {
        resolvers.firstOrNull { it.server.id == selectedId }?.server
            ?: resolvers.firstOrNull()?.server
    }
    // Keyed by anime.id so related/season navigation never reuses prior episode/audio/comments.
    var detail by remember(anime.id) {
        mutableStateOf(site.anikitty.app.data.demo.DemoLibrary.find(anime.id) ?: anime)
    }
    // Tenrai (MAL) fills only what AniList left empty; silent when Tenrai is down.
    // Re-merges into whatever `detail` is now, so a late AniList Media(id) never loses it.
    LaunchedEffect(detail.id, detail.malId, detail.tenraiMerged) {
        if (detail.tenraiMerged) return@LaunchedEffect
        val malId = detail.malId?.takeIf { it > 0 } ?: return@LaunchedEffect
        val meta = runCatchingCancellable {
            site.anikitty.app.data.tenrai.TenraiAnimeStore.load(malId)
        }.getOrNull() ?: return@LaunchedEffect
        detail = detail.withTenrai(meta)
    }
    var episode by remember(anime.id) { mutableIntStateOf(initialEpisode ?: 1) }
    var epJump by remember(anime.id) { mutableStateOf("") }
    val watchPrefs = remember {
        context.getSharedPreferences("anikitty_watch", android.content.Context.MODE_PRIVATE)
    }
    // Sub or dub is remembered per show, falling back to the last choice made
    // anywhere else.
    var audio by remember(anime.id) {
        mutableStateOf(
            (watchPrefs.getString("audio_${anime.id}", null) ?: watchPrefs.getString("audio", "sub"))
                ?.takeIf { it == "dub" } ?: "sub",
        )
    }
    var resolving by remember(anime.id) { mutableStateOf(false) }
    var status by remember(anime.id) { mutableStateOf<String?>(null) }
    var listBadge by remember(anime.id) { mutableStateOf<String?>(null) }
    var listStatus by remember(anime.id) { mutableStateOf<String?>(null) }
    var listScore by remember(anime.id) { mutableIntStateOf(0) }
    var favourite by remember(anime.id) { mutableStateOf(anime.isFavourite) }
    var listBusy by remember(anime.id) { mutableStateOf(false) }
    var lastWatchedEp by remember(anime.id) { mutableIntStateOf(0) }
    var resumeAtMs by remember(anime.id) { mutableLongStateOf(0L) }
    var resumeEpisode by remember(anime.id) { mutableIntStateOf(0) }
    var resumeDurationMs by remember(anime.id) { mutableLongStateOf(0L) }
    var detailLoading by remember(anime.id) { mutableStateOf(!anime.detailLoaded) }
    var episodeList by remember(anime.id) { mutableStateOf(anime.episodeItems()) }
    val maxEp = episodeList.maxOfOrNull { it.number }?.coerceAtLeast(1) ?: 1
    val episodePageSize = 100
    val rangeCount = ((maxEp + episodePageSize - 1) / episodePageSize).coerceAtLeast(1)
    var browseRange by remember(anime.id) { mutableIntStateOf(0) }
    val seasonTabs = remember(detail) { detail.seasonEntries() }
    val shownEpisodeCount = detail.releasedEpisodeCount().takeIf { it > 0 }
        ?: maxEp.takeIf {
            detail.detailLoaded && (detail.streamingEpisodes.isNotEmpty() || maxEp > 1)
        }

    LaunchedEffect(detail) {
        episodeList = detail.episodeItems()
    }
    LaunchedEffect(anime.id, episode, rangeCount) {
        browseRange = ((episode - 1) / episodePageSize).coerceIn(0, (rangeCount - 1).coerceAtLeast(0))
    }

    LaunchedEffect(anime.id, initialEpisode) {
        detail = anime
        detailLoading = !anime.detailLoaded
        resolving = false
        status = null
        val sampleHistory = site.anikitty.app.data.demo.DemoLibrary.history
            .firstOrNull { it.anilistId == anime.id }
        val history = sampleHistory ?: historyDao.get(anime.id)
        val cue = history?.let { continueCue(it) }
        lastWatchedEp = history?.episode ?: 0
        if (history != null && cue != null && !cue.next) {
            resumeAtMs = history.positionMs
            resumeEpisode = cue.episode
            resumeDurationMs = history.durationMs
        } else {
            resumeAtMs = 0L
            resumeEpisode = 0
            resumeDurationMs = 0L
        }
        episode = when {
            initialEpisode != null -> initialEpisode.coerceAtLeast(1)
            cue != null -> cue.episode
            else -> 1
        }
        audio = (watchPrefs.getString("audio_${anime.id}", null) ?: watchPrefs.getString("audio", "sub"))
            ?.takeIf { it == "dub" } ?: "sub"
        // Pending unlist must seed before media() — a stale listEntry body
        // must not snap the chip back while SYNC · N still owns the delete.
        val pendingDeleteSeed = aniListSync.isPendingDelete(anime.id)
        if (pendingDeleteSeed) {
            listStatus = null
            listBadge = null
        } else {
            listStatus = history?.listStatus
            listBadge = listStatusBadge(history?.listStatus)
        }
        // Room owns offline stars until AniList media confirms (or pending drains).
        listScore = history?.listScore ?: 0
        // Pending heart must seed before media() — a failed/skipped fetch must
        // not snap back to stale catalog isFavourite while SYNC · N still owns it.
        val pendingFavSeed = aniListSync.pendingFavourite(anime.id)
        favourite = aniListFavouriteOptimistic(
            baseFavourite = anime.isFavourite,
            pendingDesired = pendingFavSeed,
        )
        if (sampleHistory != null) {
            detailLoading = false
        } else if (!anime.detailLoaded || aniListAuth.isLinked) {
            runCatchingCancellable { aniList.media(anime.id, aniListAuth.accessToken) }
                .onSuccess { full ->
                    if (full != null) {
                        detail = full
                        // Pending heart still in the offline queue wins over a
                        // stale Media isFavourite body.
                        val pendingFav = aniListSync.pendingFavourite(anime.id)
                        favourite = aniListFavouriteOptimistic(
                            baseFavourite = full.isFavourite,
                            pendingDesired = pendingFav,
                        )
                        val pendingDelete = aniListSync.isPendingDelete(anime.id)
                        if (pendingDelete) {
                            listStatus = null
                            listBadge = null
                        } else {
                            full.listState?.let { entry ->
                                listStatus = entry.status
                                listBadge = listStatusBadge(entry.status)
                                // Pending score still in the offline queue wins over
                                // a stale Media listEntry body. Room covers the
                                // offline-no-media path via the seed above.
                                val pendingScore = aniListSync.pendingScore(anime.id)
                                listScore = pendingScore ?: entry.score
                            }
                        }
                        val freshMax = full.episodeItems().size.coerceAtLeast(1)
                        val requested = initialEpisode?.coerceAtLeast(1)
                        val watched = history?.episode?.coerceAtLeast(0) ?: 0
                        val hasPlayback = history != null &&
                            (history.positionMs > 0L || history.durationMs > 0L)
                        val cap = when {
                            requested != null -> maxOf(freshMax, requested)
                            cue == null || cue.episode <= freshMax -> freshMax
                            // Still inside an episode the shelf does not list yet.
                            !cue.next -> cue.episode
                            // Finished that episode: stay on it, not one past the shelf.
                            hasPlayback && watched > freshMax -> watched
                            // Mark-watched and an AniList frontier store the next
                            // episode with no playback. Don't select it if it is not out.
                            else -> freshMax
                        }
                        episode = episode.coerceIn(1, cap)
                    }
                }
            detailLoading = false
        } else {
            detailLoading = false
        }
    }

    fun rememberListLocally(status: String, progress: Int) {
        if (site.anikitty.app.data.demo.DemoLibrary.find(detail.id) != null) return
        scope.launch {
            val existing = historyDao.get(detail.id)
            val now = System.currentTimeMillis()
            if (existing != null) {
                historyDao.upsert(
                    existing.copy(
                        listStatus = status,
                        title = detail.title,
                        coverImageUrl = detail.coverImageUrl ?: existing.coverImageUrl,
                        updatedAtEpochMs = now,
                    ),
                )
            } else {
                historyDao.upsert(
                    WatchHistoryEntity(
                        anilistId = detail.id,
                        title = detail.title,
                        coverImageUrl = detail.coverImageUrl,
                        episode = progress.coerceAtLeast(1),
                        positionMs = 0L,
                        durationMs = 0L,
                        updatedAtEpochMs = now,
                        listStatus = status,
                        malId = detail.malId,
                    ),
                )
            }
        }
    }

    fun removeFromList() {
        if (site.anikitty.app.data.demo.DemoLibrary.find(detail.id) != null) {
            listStatus = null
            listBadge = null
            return
        }
        if (listBusy) return
        listBusy = true
        listStatus = null
        listBadge = null
        scope.launch {
            // Local-first — Room owns the cleared chip before AniList answers.
            historyDao.get(detail.id)?.let { existing ->
                historyDao.upsert(
                    existing.copy(
                        listStatus = null,
                        updatedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
            }
            // Pending after drain is offline success — SYNC · N owns it.
            // Never restore the chip on a network miss.
            aniListSync.pushDelete(detail.id)
            listBusy = false
        }
    }

    fun applyListStatus(next: String) {
        if (site.anikitty.app.data.demo.DemoLibrary.find(detail.id) != null) {
            if (listStatus.equals(next, ignoreCase = true)) {
                listStatus = null
                listBadge = null
            } else {
                listStatus = next
                listBadge = listStatusBadge(next)
            }
            return
        }
        if (listBusy) return
        listBusy = true
        listStatus = next
        listBadge = listStatusBadge(next)
        scope.launch {
            // Resolve a real series total before inventing COMPLETED progress —
            // airing titles leave episodes null; lastWatchedEp as total would
            // complete AniList at 1 and rewind a higher remote count.
            val known = detail.episodes?.takeIf { it > 0 }
                ?: if (next == "COMPLETED") {
                    runCatchingCancellable {
                        aniList.media(detail.id)?.episodes?.takeIf { it > 0 }
                    }.getOrNull()
                } else {
                    null
                }
            val localProgress = if (next == "COMPLETED") {
                site.anikitty.app.data.anilist.titleCompletedLocalProgress(known, lastWatchedEp)
            } else {
                lastWatchedEp
            }
            // Local-first — Room owns the chip before AniList answers.
            val existing = historyDao.get(detail.id)
            val now = System.currentTimeMillis()
            suspend fun writeLocal(status: String?) {
                val row = historyDao.get(detail.id) ?: existing
                if (row != null) {
                    historyDao.upsert(
                        row.copy(
                            listStatus = status,
                            title = detail.title,
                            coverImageUrl = detail.coverImageUrl ?: row.coverImageUrl,
                            episode = if (status == "COMPLETED") {
                                localProgress
                            } else {
                                row.episode
                            },
                            updatedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                } else if (status != null) {
                    historyDao.upsert(
                        WatchHistoryEntity(
                            anilistId = detail.id,
                            title = detail.title,
                            coverImageUrl = detail.coverImageUrl,
                            episode = localProgress.coerceAtLeast(1),
                            positionMs = 0L,
                            durationMs = 0L,
                            updatedAtEpochMs = now,
                            listStatus = status,
                            malId = detail.malId,
                        ),
                    )
                }
            }
            writeLocal(next)
            if (next == "COMPLETED" &&
                site.anikitty.app.data.anilist.titleCompletedMayPushProgress(known)
            ) {
                val plan = site.anikitty.app.data.anilist.completedListPushPlan(known!!)
                // Pending after drain is offline success — SYNC · N owns it.
                aniListSync.pushProgress(detail.id, plan.episode, plan.totalEpisodes)
            } else {
                // PAUSED / DROPPED / PLANNING / airing Done — queue status
                // offline-first. Never roll Room back on a network miss.
                val row = historyDao.get(detail.id)
                aniListSync.pushListStatus(
                    anilistId = detail.id,
                    status = next,
                    episode = row?.episode ?: localProgress,
                    totalEpisodes = known,
                )
            }
            listBusy = false
        }
    }

    fun applyScore(point: Int) {
        if (site.anikitty.app.data.demo.DemoLibrary.find(detail.id) != null) {
            listScore = site.anikitty.app.data.anilist.titleScoreToggle(listScore, point)
            return
        }
        if (listBusy) return
        val nextScore = site.anikitty.app.data.anilist.titleScoreToggle(listScore, point)
        listBusy = true
        listScore = nextScore
        scope.launch {
            // Local-first — Room owns the stars before AniList answers.
            val existing = historyDao.get(detail.id)
            val now = System.currentTimeMillis()
            if (existing != null) {
                historyDao.upsert(
                    existing.copy(
                        listScore = nextScore,
                        title = detail.title,
                        coverImageUrl = detail.coverImageUrl ?: existing.coverImageUrl,
                        updatedAtEpochMs = now,
                    ),
                )
            } else {
                historyDao.upsert(
                    WatchHistoryEntity(
                        anilistId = detail.id,
                        title = detail.title,
                        coverImageUrl = detail.coverImageUrl,
                        episode = lastWatchedEp.coerceAtLeast(1),
                        positionMs = 0L,
                        durationMs = 0L,
                        updatedAtEpochMs = now,
                        listStatus = listStatus,
                        malId = detail.malId,
                        listScore = nextScore,
                    ),
                )
            }
            // Pending after drain is offline success — SYNC · N owns it.
            // Never roll stars back on a network miss.
            aniListSync.pushScore(detail.id, nextScore)
            if (nextScore > 0) site.anikitty.app.data.account.AccountLevels.rated(detail.id.toLong(), nextScore)
            listBusy = false
        }
    }

    fun toggleFavourite() {
        if (site.anikitty.app.data.demo.DemoLibrary.find(detail.id) != null) {
            favourite = !favourite
            return
        }
        if (aniListAuth.accessToken.isNullOrBlank()) return
        val next = !favourite
        favourite = next
        scope.launch {
            // Pending after drain is offline success — SYNC · N owns it.
            // Never roll the heart back on a network miss.
            aniListSync.pushFavourite(
                anilistId = detail.id,
                desiredFavourite = next,
                title = detail.title,
                coverImageUrl = detail.coverImageUrl,
                malId = detail.malId,
            )
        }
    }

    fun playSelected(number: Int = episode) {
        val playEpisode = number.coerceAtLeast(1)
        episode = playEpisode
        scope.launch {
            resolving = true
            status = "Getting stream…"
            val sample = site.anikitty.app.data.demo.DemoLibrary.clip(context, detail.id)
            if (sample != null) {
                site.anikitty.app.data.servers.SourceBadgeCache.remember(
                    context,
                    detail.id,
                    playEpisode,
                    listOf(sample),
                )
                onPlay(playEpisode, listOf(sample), detail)
                status = null
                resolving = false
                return@launch
            }
            runCatchingCancellable {
                historyDao.touchFromCatalog(detail)
                val warmed = streamServers.takeProbedLive(
                    anilistId = detail.id,
                    episode = playEpisode,
                    audio = audio,
                )
                val resolved = if (warmed.isNotEmpty()) {
                    status = "Opening warm stream…"
                    val warmServer = runCatching {
                        streamServers.selectedResolver().server
                    }.getOrElse {
                        site.anikitty.app.data.servers.StreamServer(
                            id = "warm-cache",
                            name = warmed.firstOrNull()?.serverName ?: "Warm",
                            description = "Live reopen",
                        )
                    }
                    site.anikitty.app.data.servers.ResolveFailoverResult(
                        sources = warmed,
                        server = warmServer,
                        usedFallback = false,
                        attempted = listOf("warm-live: ok"),
                    )
                } else {
                    streamServers.resolveWithFailover(
                        anilistId = detail.id,
                        episode = playEpisode,
                        audio = audio,
                        titleHint = detail.streamTitleHint(),
                        onAttempt = { name, index, total ->
                            status = if (total <= 1) {
                                "Getting stream via $name…"
                            } else {
                                "Trying $name (${index + 1}/$total)…"
                            }
                        },
                    )
                }
                historyDao.get(detail.id)?.let {
                    val sameEpisode = it.episode == playEpisode
                    historyDao.upsert(
                        it.copy(
                            episode = playEpisode,
                            positionMs = if (sameEpisode) it.positionMs else 0L,
                            durationMs = if (sameEpisode) it.durationMs else 0L,
                            updatedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                }
                lastWatchedEp = playEpisode
                site.anikitty.app.data.servers.SourceBadgeCache.remember(
                    context,
                    detail.id,
                    playEpisode,
                    resolved.sources,
                )
                // Warm captions in the background — never gate Play on the library.
                scope.launch {
                    site.anikitty.app.data.servers.SubtitleLibrary.prefetch(detail.id, playEpisode)
                }
                onPlay(playEpisode, resolved.sources, detail)
                status = if (resolved.usedFallback) {
                    "Playing via ${resolved.server.name}"
                } else {
                    null
                }
            }.onFailure {
                status = friendlyFailure(it.message ?: "All installed providers failed")
            }
            resolving = false
        }
    }

    LaunchedEffect(anime.id, autoPlay) {
        if (autoPlay) playSelected(initialEpisode ?: episode)
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val finishedThrough = maxOf(
        detail.listState?.progress ?: 0,
        (lastWatchedEp - 1).coerceAtLeast(0),
    )
    val rangeStart = browseRange * episodePageSize + 1
    val rangeEnd = minOf(maxEp, rangeStart + episodePageSize - 1)
    val episodeSlides = episodeList
        .filter { it.number in rangeStart..rangeEnd }
        .map { item ->
            EpisodeSlide(
                number = item.number,
                title = item.title,
                imageUrl = item.thumbnailUrl?.takeIf { it.isNotBlank() },
                marker = item.marker,
            )
        }
    val sampleTitle = site.anikitty.app.data.demo.DemoLibrary.find(detail.id) != null
    TitleStage(
        detail = detail,
        posterModifier = posterModifier,
        detailLoading = detailLoading,
        episode = episode,
        maxEp = maxEp,
        audio = audio,
        onAudio = { next ->
            audio = next
            // Kept per show, and as the default for shows with no choice yet.
            watchPrefs.edit()
                .putString("audio_${anime.id}", next)
                .putString("audio", next)
                .apply()
        },
        resumeEpisode = resumeEpisode,
        resumeAtMs = resumeAtMs,
        resumeDurationMs = resumeDurationMs,
        lastWatchedEp = lastWatchedEp,
        watchedThrough = finishedThrough,
        resolving = resolving,
        status = status,
        listStatus = listStatus,
        listScore = listScore,
        favourite = favourite,
        // Local-first: the list lives on this phone and syncs to MyAnimeList when connected.
        canEditList = true,
        activeServer = activeServer,
        episodeSlides = episodeSlides,
        rangeCount = rangeCount,
        browseRange = browseRange,
        episodePageSize = episodePageSize,
        seasonTabs = seasonTabs,
        epJump = epJump,
        onEpJump = { epJump = it },
        onJumpCommit = {
            val ep = epJump.toIntOrNull()
            when {
                ep == null -> status = "Type an episode number"
                ep !in 1..maxEp -> status = "Episodes only go to $maxEp"
                else -> {
                    episode = ep
                    epJump = ""
                    status = null
                }
            }
        },
        onBrowseRange = { browseRange = it },
        onPickEpisode = { episode = it },
        onPlayEpisode = { playSelected(it) },
        onToggleWatched = { number ->
            if (!sampleTitle) {
                scope.launch {
                    val finished = historyDao.markEpisode(detail, number)
                    lastWatchedEp = historyDao.get(detail.id)?.episode ?: lastWatchedEp
                    if (finished != null) {
                        val savedStatus = pushFinishedEpisode(aniList, aniListSync, detail, finished)
                        if (savedStatus != null) {
                            listStatus = savedStatus
                            listBadge = listStatusBadge(savedStatus)
                        }
                    }
                }
            }
        },
        onPlay = { playSelected() },
        onBack = onBack,
        accountStore = accountStore,
        accountApi = accountApi,
        accountSync = accountSync,
        openCommentsTab = openComments,
        onMyList = {
            if (listStatus == null) applyListStatus("PLANNING") else removeFromList()
        },
        onListStatus = { applyListStatus(it) },
        onRemoveFromList = { removeFromList() },
        onScore = { applyScore(it) },
        // Favourites were AniList-only; MyAnimeList has no API for them. Sample titles keep the demo heart.
        onFavourite = if (sampleTitle) ({ toggleFavourite() }) else null,
        onShare = { shareTitle(context, detail) },
        onTrailer = when {
            detail.trailer?.watchUrl() != null -> {
                val watch = detail.trailer?.watchUrl()
                if (watch != null) {
                    { openUrl(watch) }
                } else {
                    null
                }
            }
            sampleTitle -> {
                { playSelected() }
            }
            else -> null
        },
        onSources = onChangeSource,
        onOpenUrl = { openUrl(it) },
        onOpenPerson = onOpenPerson,
        onOpenMalTitle = onOpenMalTitle,
        onOpenCharacter = onOpenCharacter,
        onOpenTmdbPerson = onOpenTmdbPerson,
        onOpenRelated = onOpenRelated,
        onOpenRelation = { season ->
            onOpenRelated(
                AnimeSummary(
                    id = season.id,
                    title = season.title,
                    coverImageUrl = season.coverImageUrl,
                    episodes = season.episodes,
                    format = season.format,
                    averageScore = null,
                    season = season.season,
                    seasonYear = season.seasonYear,
                ),
            )
        },
        onOpenGenre = onOpenGenre,
        loadAudioAvailability = if (sampleTitle) {
            null
        } else {
            { title ->
                streamServers.anikotoAudioAvailability(title.id, title.streamTitleHint())
            }
        },
    )
}

@Composable
private fun EpisodeTool(
    label: String,
    enabled: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val filled = selected
    val background by animateColorAsState(
        targetValue = if (filled) palette.accent else palette.surface,
        animationSpec = kittyStateSpec(),
        label = "toolBg",
    )
    val tint = when {
        filled -> palette.onAccent
        enabled -> palette.text.copy(alpha = 0.85f)
        else -> palette.text.copy(alpha = 0.3f)
    }
    Box(
        modifier = Modifier
            .height(36.dp)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(
                0.5.dp,
                if (filled) palette.accent else palette.hairline,
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

@Composable
private fun KittySearchRow(
    anime: AnimeSummary,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF101010))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = anime.coverImageUrl,
            contentDescription = anime.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(72.dp)
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF151515)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                anime.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                mediaFormatLabel(anime.format),
                anime.seasonYear?.toString(),
                anime.episodes?.let(::episodeCountLabel),
                anime.scoreLabel(),
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(meta, color = Color.White.copy(alpha = 0.45f), fontSize = 11.sp, maxLines = 1)
            }
            if (!badge.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    badge,
                    color = KittyOnAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyAccent)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun SeasonRangeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.06f),
        animationSpec = kittyStateSpec(),
        label = "rangeBg",
    )
    val text by animateColorAsState(
        targetValue = if (selected) Color.Black else Color.White.copy(alpha = 0.75f),
        animationSpec = kittyStateSpec(),
        label = "rangeText",
    )
    Text(
        label,
        color = text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .spacePress(onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun KittyEpisodeCard(
    episode: AnimeEpisodeItem,
    selected: Boolean,
    watched: Boolean,
    continueEp: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val border = when {
        selected -> KittyAccent
        continueEp -> KittyAccent
        else -> KittyOutlineSoft
    }
    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.border(2.dp, border, shape)
                } else {
                    Modifier.border(1.dp, border, shape)
                },
            )
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(KittySurface),
        ) {
            AsyncImage(
                model = episode.thumbnailUrl,
                contentDescription = episode.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
            )
            Text(
                "E${episode.number}",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            selected -> KittyAccent
                            continueEp -> KittyAccent
                            watched -> KittySurfaceElevated
                            else -> KittySurface
                        },
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected || continueEp) KittyOnAccent else KittyText,
                fontWeight = FontWeight.Bold,
            )
            if (continueEp && !selected) {
                Text(
                    "CONTINUE",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(KittyAccent)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = KittyOnAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) KittySurfaceElevated else KittySurface)
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            Text(
                episode.title,
                style = MaterialTheme.typography.labelLarge,
                color = KittyText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
            )
            episode.site?.takeIf { it.isNotBlank() }?.let { site ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    site,
                    style = MaterialTheme.typography.labelSmall,
                    color = KittyFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EpisodeCell(
    number: Int,
    selected: Boolean,
    watched: Boolean,
    continueEp: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        selected -> KittyAccent
        continueEp -> KittyAccent.copy(alpha = 0.22f)
        watched -> KittySurfaceElevated
        else -> KittySurface
    }
    val fg = when {
        selected -> KittyOnAccent
        continueEp -> KittyText
        watched -> KittyFaint
        else -> KittyText.copy(alpha = 0.9f)
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(bg)
            .border(
                width = 1.dp,
                color = when {
                    selected -> KittyAccent
                    continueEp -> KittyAccent
                    else -> KittyOutlineSoft
                },
                shape = shape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (watched && !selected && !continueEp) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                "$number",
                color = fg,
                fontWeight = if (selected || continueEp) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun EpisodeLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
                .border(1.dp, KittyOutlineSoft, RoundedCornerShape(3.dp)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, color = KittyFaint, fontSize = 11.sp)
    }
}

@Composable
private fun PersonRow(title: String, people: List<site.anikitty.app.data.anilist.AnimePerson>) {
    Column {
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = (-0.2).sp,
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            lazyItems(people, key = { "$title-${it.id}-${it.role}" }) { person ->
                Column(modifier = Modifier.width(84.dp)) {
                    AsyncImage(
                        model = person.imageUrl,
                        contentDescription = person.name,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1C1C1C))
                            .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        person.name,
                        color = KittyText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    person.role?.let { role ->
                        Text(
                            role,
                            color = KittyFaint,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun formatAiring(epochSec: Long): String {
    val fmt = java.text.SimpleDateFormat("EEE, MMM d · h:mm a", java.util.Locale.getDefault())
    return fmt.format(java.util.Date(epochSec * 1000L))
}

@Composable
internal fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    SpaceChip(label = label, selected = selected, onClick = onClick)
}

/** Back from a people page: the trail first, then where the first people page was opened from. */
private fun peopleBack(
    trail: MutableList<Screen>,
    current: Screen,
    personBack: Screen,
    characterBack: Screen,
    tmdbPersonBack: Screen,
): Screen {
    if (trail.isNotEmpty()) return trail.removeAt(trail.lastIndex)
    return when (current) {
        is Screen.Character -> characterBack
        is Screen.TmdbPerson -> tmdbPersonBack
        else -> personBack
    }
}
