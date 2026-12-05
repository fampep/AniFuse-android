// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import site.anikitty.app.ui.components.IconTextAction
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsBookmarkOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsHeartFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsHeartOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsPlayFilled
import site.anikitty.app.ui.icons.FluentuiSystemIconsShareOutline
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.episodeCountLabel
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.data.anilist.AnimePerson
import site.anikitty.app.data.anilist.AnimeRelation
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.anilist.MediaRank
import site.anikitty.app.data.filler.FillerCatalog
import site.anikitty.app.data.tmdb.EpisodeDetail
import site.anikitty.app.data.tmdb.PersonProfile
import site.anikitty.app.data.tmdb.TitleArt
import site.anikitty.app.data.tmdb.TmdbCatalog
import site.anikitty.app.data.tmdb.tmdbEpisodeNumber
import site.anikitty.app.data.tmdb.transparentLogo
import site.anikitty.app.data.tmdb.VideoClip
import site.anikitty.app.data.servers.AnipmAvailability
import site.anikitty.app.data.servers.AnipmEpisodeAvailability
import site.anikitty.app.data.servers.EpisodeArtCatalog
import site.anikitty.app.data.servers.SiteEpisodeArt
import site.anikitty.app.data.servers.StreamServer
import site.anikitty.app.data.tenrai.TenraiAnime
import site.anikitty.app.data.tenrai.TenraiAnimeStore
import site.anikitty.app.data.tenrai.TenraiArc
import site.anikitty.app.data.tenrai.TenraiCharacter
import site.anikitty.app.data.tenrai.TenraiCharacters
import site.anikitty.app.data.tenrai.TenraiCharacterFull
import site.anikitty.app.data.tenrai.TenraiExtras
import site.anikitty.app.data.tenrai.TenraiExtrasStore
import site.anikitty.app.data.tenrai.TenraiStats
import site.anikitty.app.data.tenrai.TenraiThemes
import site.anikitty.app.data.tenrai.TenraiLink
import site.anikitty.app.data.tenrai.TenraiVideo
import site.anikitty.app.data.tenrai.TenraiCommunityStore
import site.anikitty.app.data.tenrai.TenraiNews
import site.anikitty.app.data.tenrai.TenraiStack
import site.anikitty.app.data.tenrai.TenraiTrend
import site.anikitty.app.data.tenrai.tenraiKeyStaff
import site.anikitty.app.data.tenrai.isStreamingCdnImage
import site.anikitty.app.data.animethemes.AnimeThemeClip
import site.anikitty.app.data.animethemes.AnimeThemesClient
import site.anikitty.app.data.tenrai.TenraiReview
import site.anikitty.app.data.tenrai.TenraiReviews
import site.anikitty.app.data.tenrai.TenraiVoiceActor
import site.anikitty.app.data.tenrai.TenraiEpisodeSet
import site.anikitty.app.data.tenrai.TenraiEpisodes
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.ui.components.EpisodeCardRow
import site.anikitty.app.ui.components.EpisodeCardSkeletonRow
import site.anikitty.app.ui.components.EpisodeNumberGrid
import site.anikitty.app.ui.components.EpisodeSearchField
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.components.HeroBanner
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.components.StageSlider
import site.anikitty.app.ui.components.enrichEpisodeSlides
import site.anikitty.app.ui.components.rememberDockScroll
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyMenu
import site.anikitty.app.ui.components.KittyMenuEntry
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.components.QualityMarks
import site.anikitty.app.ui.components.sharedPoster
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.prefersReducedMotion
import java.util.Locale

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun TitleStage(
    detail: AnimeSummary,
    posterModifier: Modifier,
    detailLoading: Boolean,
    episode: Int,
    maxEp: Int,
    audio: String,
    onAudio: (String) -> Unit,
    resumeEpisode: Int,
    resumeAtMs: Long,
    resumeDurationMs: Long,
    lastWatchedEp: Int,
    watchedThrough: Int,
    resolving: Boolean,
    status: String?,
    listStatus: String?,
    listScore: Int,
    favourite: Boolean,
    canEditList: Boolean,
    activeServer: StreamServer?,
    episodeSlides: List<EpisodeSlide>,
    rangeCount: Int,
    browseRange: Int,
    episodePageSize: Int,
    seasonTabs: List<AnimeRelation>,
    epJump: String,
    onEpJump: (String) -> Unit,
    onJumpCommit: () -> Unit,
    onBrowseRange: (Int) -> Unit,
    onPickEpisode: (Int) -> Unit,
    onPlayEpisode: (Int) -> Unit = onPickEpisode,
    onToggleWatched: (Int) -> Unit,
    onPlay: () -> Unit,
    onBack: () -> Unit,
    onMyList: () -> Unit,
    onListStatus: (String) -> Unit,
    onRemoveFromList: () -> Unit = {},
    onScore: (Int) -> Unit,
    onFavourite: () -> Unit = {},
    onShare: () -> Unit,
    onTrailer: (() -> Unit)?,
    onSources: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenPerson: ((Int) -> Unit)? = null,
    onOpenMalTitle: (Int) -> Unit = {},
    onOpenCharacter: ((Int) -> Unit)? = null,
    onOpenTmdbPerson: ((Int) -> Unit)? = null,
    onOpenRelated: (AnimeSummary) -> Unit,
    onOpenRelation: (AnimeRelation) -> Unit,
    onOpenGenre: (String) -> Unit,
    loadAudioAvailability: (suspend (AnimeSummary) -> site.anikitty.app.data.servers.AnikotoAudioAvailability?)? = null,
    accountStore: site.anikitty.app.data.account.AccountStore? = null,
    accountApi: site.anikitty.app.data.account.AccountApi? = null,
    accountSync: site.anikitty.app.data.account.AccountSync? = null,
    openCommentsTab: Boolean = false,
) {
    val palette = LocalKittyPalette.current
    val reduced = prefersReducedMotion()
    val context = LocalContext.current
    val tmdb = remember { TmdbCatalog.shared(context) }
    val siteArtCatalog = remember { EpisodeArtCatalog.shared(context) }
    var art by remember(detail.id) { mutableStateOf<TitleArt?>(null) }
    var siteArt by remember(detail.id) { mutableStateOf<Map<Int, SiteEpisodeArt>>(emptyMap()) }
    var backdropIndex by remember(detail.id) { mutableStateOf(0) }
    var episodeSheet by remember(detail.id) { mutableStateOf<EpisodeSlide?>(null) }
    var listSheet by remember(detail.id) { mutableStateOf(false) }
    var detailTab by rememberSaveable(detail.id) {
        mutableStateOf("episodes")
    }
    // Phone title page tabs (Overview / Episodes / Details / More).
    var infoTab by rememberSaveable(detail.id) {
        mutableStateOf(if (openCommentsTab) TitleInfoTab.Episodes else TitleInfoTab.Overview)
    }
    var posterOpen by remember(detail.id) { mutableStateOf(false) }
    // Rows view "comments" button: scope the thread to that episode, then jump to it.
    var commentEpisode by remember(detail.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(episode) { commentEpisode = null }
    LaunchedEffect(openCommentsTab, detail.id) {
        if (openCommentsTab) {
            detailTab = "episodes"
            infoTab = TitleInfoTab.Episodes
        }
    }
    var episodeDetail by remember(detail.id) { mutableStateOf<EpisodeDetail?>(null) }
    var tmdbPersonId by remember(detail.id) { mutableStateOf<Int?>(null) }
    var personProfile by remember(detail.id) { mutableStateOf<PersonProfile?>(null) }
    var personFailed by remember(detail.id) { mutableStateOf(false) }
    var personAttempt by remember(detail.id) { mutableIntStateOf(0) }
    var showCast by remember(detail.id) { mutableStateOf(false) }
    var audioAvailability by remember(detail.id) {
        mutableStateOf<site.anikitty.app.data.servers.AnikotoAudioAvailability?>(null)
    }
    LaunchedEffect(detail.id, detail.streamTitleHint(), loadAudioAvailability) {
        audioAvailability = null
        val loader = loadAudioAvailability ?: return@LaunchedEffect
        audioAvailability = runCatching { loader(detail) }.getOrNull()
    }
    LaunchedEffect(detail.id, detail.title, detail.seasonYear, detail.format, detail.detailLoaded) {
        art = withContext(Dispatchers.IO) { tmdb.load(detail) }
    }
    LaunchedEffect(detail.id) {
        siteArt = withContext(Dispatchers.IO) { siteArtCatalog.load(detail.id) }
    }
    LaunchedEffect(episodeSheet?.number, art?.tmdbId, art?.seasonNumber, art?.episodeOffset) {
        val slide = episodeSheet ?: return@LaunchedEffect
        val current = art ?: return@LaunchedEffect
        if (current.tmdbId <= 0) return@LaunchedEffect
        val season = current.seasonNumber ?: return@LaunchedEffect
        val number = tmdbEpisodeNumber(slide.number, current.episodeOffset)
        episodeDetail = withContext(Dispatchers.IO) { tmdb.episodeDetail(current.tmdbId, season, number) }
    }
    LaunchedEffect(tmdbPersonId, personAttempt) {
        val id = tmdbPersonId ?: return@LaunchedEffect
        // A full person page replaces the small sheet when the host can show one.
        val openFull = onOpenTmdbPerson
        if (openFull != null) {
            tmdbPersonId = null
            openFull(id)
            return@LaunchedEffect
        }
        personFailed = false
        val loaded = withContext(Dispatchers.IO) { tmdb.person(id) }
        if (tmdbPersonId != id) return@LaunchedEffect
        personProfile = loaded
        personFailed = loaded == null
    }
    // Site stills (AniGato / AniZip) first, then AniList streaming, then TMDB.
    val slides = remember(episodeSlides, art, siteArt, detail.coverImageUrl) {
        enrichEpisodeSlides(
            slides = episodeSlides,
            art = art,
            siteArt = siteArt,
            seriesCoverUrl = detail.coverImageUrl,
        )
    }
    // Tenrai (Jikan/MAL) fills episode titles, synopses, filler/recap flags
    // and saga/arc footers that AniList does not expose.
    var tenrai by remember(detail.id) { mutableStateOf<TenraiEpisodeSet?>(null) }
    var tenraiAnime by remember(detail.id) { mutableStateOf<TenraiAnime?>(null) }
    var tenraiCharacters by remember(detail.id) {
        mutableStateOf<List<TenraiCharacter>>(emptyList())
    }
    var tenraiReviews by remember(detail.id) {
        mutableStateOf<List<TenraiReview>?>(null)
    }
    var reviewsLoading by remember(detail.id) { mutableStateOf(false) }
    LaunchedEffect(detail.id, detail.malId) {
        val malId = detail.malId ?: return@LaunchedEffect
        val finished = detail.status.equals("FINISHED", ignoreCase = true)
        tenrai = runCatching { TenraiEpisodes.load(malId, finished = finished) }.getOrNull()
    }
    LaunchedEffect(detail.id, detail.malId) {
        val malId = detail.malId ?: return@LaunchedEffect
        tenraiAnime = runCatching { TenraiAnimeStore.load(malId) }.getOrNull()
    }
    var tenraiExtras by remember(detail.id) { mutableStateOf<TenraiExtras?>(null) }
    LaunchedEffect(detail.id, detailTab, detail.malId) {
        if (detailTab != "info") return@LaunchedEffect
        if (tenraiExtras != null) return@LaunchedEffect
        val malId = detail.malId ?: return@LaunchedEffect
        tenraiExtras = runCatching { TenraiExtrasStore.load(malId) }.getOrNull()
    }
    // Community extras (public Tenrai): 30-day trend on Details, stacks and
    // news on More. Each loads once when its tab opens and hides when empty.
    var tenraiTrend by remember(detail.id) { mutableStateOf<TenraiTrend?>(null) }
    var tenraiStacks by remember(detail.id) { mutableStateOf<List<TenraiStack>>(emptyList()) }
    var tenraiNews by remember(detail.id) { mutableStateOf<List<TenraiNews>>(emptyList()) }
    var themeClips by remember(detail.id) { mutableStateOf<List<AnimeThemeClip>>(emptyList()) }
    var themeTried by remember(detail.id) { mutableStateOf(false) }
    var playingTheme by remember(detail.id) { mutableStateOf<AnimeThemeClip?>(null) }
    LaunchedEffect(detail.id, detailTab, detail.malId) {
        if (detailTab != "info" || themeTried) return@LaunchedEffect
        val malId = detail.malId ?: return@LaunchedEffect
        themeTried = true
        themeClips = runCatching { AnimeThemesClient.themes(malId) }.getOrDefault(emptyList())
    }
    LaunchedEffect(detail.id, detailTab, detail.malId) {
        if (detailTab != "info" || tenraiCharacters.isNotEmpty()) {
            return@LaunchedEffect
        }
        val malId = detail.malId ?: return@LaunchedEffect
        tenraiCharacters = runCatching { TenraiCharacters.load(malId) }
            .getOrDefault(emptyList())
    }
    LaunchedEffect(detail.id, detailTab, detail.malId) {
        if (detailTab != "info" || tenraiReviews != null || reviewsLoading) {
            return@LaunchedEffect
        }
        val malId = detail.malId ?: return@LaunchedEffect
        reviewsLoading = true
        tenraiReviews = runCatching { TenraiReviews.load(malId) }
            .getOrDefault(emptyList())
        reviewsLoading = false
    }
    // ani.pm core carries the per-episode Sub/Dub availability MAL lacks.
    var anipmAudio by remember(detail.id) {
        mutableStateOf<AnipmEpisodeAvailability?>(null)
    }
    LaunchedEffect(detail.id) {
        anipmAudio = runCatching { AnipmAvailability.load(detail.id) }.getOrNull()
    }
    val metaSlides = remember(slides, tenrai, art) {
        val meta = tenrai?.byNumber.orEmpty()
        val stills = art?.episodes.orEmpty()
        slides.map { slide ->
            val episode = meta[slide.number]
            // Stills: TMDB first, then any non-streaming-CDN art, then MAL; the poster fills the rest.
            val still = stills[slide.number]?.stillUrl?.takeIf { it.startsWith("http") }
                ?: slide.imageUrl?.takeUnless { isStreamingCdnImage(it) }
                ?: episode?.imageUrl
            if (episode == null) {
                slide.copy(imageUrl = still)
            } else {
                slide.copy(
                    title = episode.title.ifBlank { slide.title },
                    // Overview: TMDB first (already on the slide), MAL synopsis fills gaps.
                    overview = slide.overview?.takeIf { it.isNotBlank() } ?: episode.synopsis,
                    subtitle = episode.titleRomaji
                        ?.takeIf { romaji -> !romaji.equals(episode.title, ignoreCase = true) }
                        ?: slide.subtitle,
                    runtimeMinutes = episode.durationSeconds
                        ?.let { (it + 59) / 60 }
                        ?: slide.runtimeMinutes,
                    airLabel = episode.aired?.take(10) ?: slide.airLabel,
                    marker = when {
                        episode.recap -> "RECAP"
                        episode.filler -> "FILLER"
                        else -> slide.marker
                    },
                    imageUrl = still,
                    score = episode.score ?: slide.score,
                )
            }
        }
    }
    // Built-in filler list + the user's own corrections, applied as a chip.
    var fillerVersion by remember(detail.id) { mutableIntStateOf(0) }
    val fillerEpisodes = remember(detail.id, fillerVersion) {
        FillerCatalog.fillerSet(context, detail.id)
    }
    val displaySlides = remember(metaSlides, fillerEpisodes) {
        metaSlides.map { slide ->
            if (slide.number in fillerEpisodes && slide.marker.isNullOrBlank()) {
                slide.copy(marker = "FILLER")
            } else {
                slide
            }
        }
    }
    val storyArcs = tenrai?.arcs.orEmpty()
    var selectedArc by rememberSaveable(detail.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(storyArcs) {
        if (selectedArc != null && storyArcs.none { it.name == selectedArc }) {
            selectedArc = null
        }
    }
    val arcSlides = remember(displaySlides, storyArcs, selectedArc) {
        val arc = storyArcs.firstOrNull { it.name == selectedArc } ?: return@remember displaySlides
        displaySlides.filter { it.number in arc.from..arc.to }
    }
    val cast = remember(detail.characters, art) {
        detail.characters.map { person ->
            val photo = tmdb.photoFor(person, art)
            if (photo == person.imageUrl) person else person.copy(imageUrl = photo)
        }
    }
    val castWithVoice = remember(cast, tenraiCharacters) {
        if (tenraiCharacters.isEmpty()) {
            cast
        } else {
            fun keys(name: String): List<String> {
                val base = name.trim()
                val straight = base.lowercase(Locale.US).filter { it.isLetterOrDigit() }
                val reordered = if (',' in base) {
                    (base.substringAfter(',').trim() + " " + base.substringBefore(',').trim())
                        .lowercase(Locale.US)
                        .filter { it.isLetterOrDigit() }
                } else {
                    straight
                }
                return if (reordered == straight) listOf(straight) else listOf(straight, reordered)
            }
            val byName = HashMap<String, TenraiVoiceActor>()
            val charIdByName = HashMap<String, Int>()
            tenraiCharacters.forEach { character ->
                if (character.malId > 0) {
                    keys(character.name).forEach { key -> charIdByName.putIfAbsent(key, character.malId) }
                }
                val actor = character.japaneseVoiceActor ?: return@forEach
                keys(character.name).forEach { key -> byName.putIfAbsent(key, actor) }
            }
            cast.map { person ->
                val actor = keys(person.name).firstNotNullOfOrNull { byName[it] }
                val characterId = keys(person.name).firstNotNullOfOrNull { charIdByName[it] }
                if (actor == null && characterId == null) {
                    person
                } else {
                    person.copy(
                        voiceActor = actor?.name,
                        voiceActorId = actor?.malId?.takeIf { it > 0 },
                        voiceActorImageUrl = actor?.imageUrl,
                        characterMalId = characterId,
                    )
                }
            }
        }
    }
    val synopsis = detail.description?.trim()?.takeIf { it.isNotEmpty() } ?: art?.overview
    val television = isTelevision()
    val trailerClick = onTrailer ?: art?.youtubeId?.let { id ->
        { onOpenUrl("https://www.youtube.com/watch?v=$id") }
    }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val density = LocalDensity.current
    var pendingTabJump by remember(detail.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(openCommentsTab, detail.id) {
        if (openCommentsTab) pendingTabJump = "comments"
    }
    LaunchedEffect(pendingTabJump, detailTab, television) {
        val target = pendingTabJump ?: return@LaunchedEffect
        if (target == "comments") {
            pendingTabJump = null
            repeat(8) {
                val count = listState.layoutInfo.totalItemsCount
                if (count > 4) {
                    listState.animateScrollToItem(count - 1)
                    return@LaunchedEffect
                }
                delay(40)
            }
            return@LaunchedEffect
        }
        if (target != detailTab) return@LaunchedEffect
        pendingTabJump = null
        // Items before the tab bar: hero, play, overview (phone only).
        val index = if (television) 1 else 3
        runCatching { listState.animateScrollToItem(index) }
    }
    // Hero, head, then the tab dock at index 2 on the phone layout.
    val dockPassed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }
    val stuck by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120
        }
    }
    val heroCollapse by remember {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> (listState.firstVisibleItemScrollOffset / with(density) { 420.dp.toPx() })
                    .coerceIn(0f, 1f)
            }
        }
    }
    val heroScale by animateFloatAsState(
        targetValue = 1f + 0.06f * (1f - heroCollapse),
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.92f, stiffness = 280f),
        label = "heroScale",
    )
    val heroMetaAlpha by animateFloatAsState(
        targetValue = (1f - heroCollapse * 1.35f).coerceIn(0f, 1f),
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.9f, stiffness = 320f),
        label = "heroMetaAlpha",
    )
    val movie = detail.format.equals("MOVIE", true)
    val heroStatus = when (detail.status?.uppercase()) {
        "RELEASING" -> "Airing"
        "FINISHED" -> "Finished"
        "NOT_YET_RELEASED" -> "Upcoming"
        "CANCELLED" -> "Cancelled"
        "HIATUS" -> "Hiatus"
        else -> null
    }
    val total = detail.releasedEpisodeCount().takeIf { it > 0 } ?: maxEp
    val seriesFraction = if (total > 0 && watchedThrough > 0) {
        (watchedThrough.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val episodeFraction = if (
        resumeEpisode == episode &&
        resumeDurationMs > 0L &&
        resumeAtMs > 0L
    ) {
        (resumeAtMs.toFloat() / resumeDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val playLabel = if (resumeEpisode == episode && resumeAtMs > 2_000L) {
        if (movie) "Resume Watching" else "Resume Watching · E$episode"
    } else {
        "Watch Now"
    }
    var person by remember { mutableStateOf<Pair<AnimePerson, String>?>(null) }
    val related = remember(detail) { detail.relatedOutsideSeasons() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(palette.page)) {
        site.anikitty.app.ui.theme.KittyAtmosphere(modifier = Modifier.fillMaxSize())
        // Landscape/tablet needs a shorter, horizontal hero; the stacked phone
        // layout overflows and clips the poster on a 360dp-tall window.
        val wideHero = !television && (maxWidth > maxHeight || maxWidth >= 700.dp)
        // Keep tablet content readable instead of stretching rows edge to edge.
        val contentGutter = if (wideHero) {
            ((maxWidth - 760.dp) / 2).coerceAtLeast(16.dp)
        } else {
            16.dp
        }
        val bannerHeight = if (television) {
            (maxHeight * 0.42f).coerceIn(240.dp, 300.dp)
        } else if (wideHero) {
            (maxHeight * 0.84f).coerceIn(280.dp, 460.dp)
        } else {
            val byWidth = maxWidth * 0.94f
            val byHeight = maxHeight * 0.48f
            minOf(byWidth, byHeight).coerceIn(300.dp, 430.dp)
        }
        // Phone portrait: the single-scroll "spine" from the approved detail previews.
        // Tablet, landscape and TV keep the wide hero and the Episodes / Info tabs.
        val spine = !television && !wideHero
        val spineBannerHeight = (maxWidth * 0.56f).coerceIn(200.dp, 300.dp)
        val spineBanner = detail.bannerImageUrl?.takeIf { it.isNotBlank() }
            ?: art?.backdrops?.firstOrNull()
            ?: tenraiExtras?.pictures?.firstOrNull()
            ?: tenraiAnime?.coverUrl?.takeIf { it != detail.coverImageUrl }
        val resumingThis = resumeEpisode == episode && resumeAtMs > 2_000L
        val shownEpisode = episode.coerceAtLeast(1)
        val spineLabel = when {
            movie -> if (resumingThis) "Continue" else "Watch"
            resumingThis || watchedThrough > 0 || lastWatchedEp > 0 -> "Continue EP $shownEpisode"
            else -> "Watch EP $shownEpisode"
        }
        val spineMeta = remember(detail, total, movie, art?.runtimeMinutes) {
            listOfNotNull(
                (detail.seasonYear ?: detail.startYear)?.toString(),
                if (movie) {
                    (detail.durationMinutes ?: art?.runtimeMinutes)?.takeIf { it > 0 }?.let { "$it min" }
                } else {
                    total.takeIf { it > 0 }?.let { "$it EPS" }
                },
                detail.statusLabel(),
            )
        }
        // Romaji and Japanese under the title (MAL first, AniList fills).
        val spineSubtitle = remember(detail.title, detail.romajiTitle, detail.nativeTitle, tenraiAnime) {
            listOfNotNull(
                tenraiAnime?.titleRomaji ?: detail.romajiTitle,
                tenraiAnime?.titleJapanese ?: detail.nativeTitle,
            )
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(detail.title, ignoreCase = true) }
                .distinct()
                .joinToString(" · ")
                .takeIf { it.isNotBlank() }
        }
        val spineRuntime = detail.durationMinutes ?: art?.runtimeMinutes
        val spinePills = remember(detail, total, spineRuntime, tenraiAnime) {
            infoStatPills(detail, total, spineRuntime, tenraiAnime)
        }
        val spineSubline = infoWatchSubline(
            movie = movie,
            episode = shownEpisode,
            resumingThis = resumingThis,
            resumeAtMs = resumeAtMs,
            resumeDurationMs = resumeDurationMs,
            watchedThrough = watchedThrough,
            runtimeMinutes = spineRuntime,
        )
        val spineFranchise = remember(detail.id, detail.relations) { franchiseOrder(detail) }
        // MAL first (Tenrai), AniList fills the gaps. Display only; sync still reads AniList.
        val spineFacts = remember(detail, total, spineRuntime, tenraiAnime) {
            malDetailFacts(detail, tenraiAnime, total, spineRuntime)
        }
        val spineStats = remember(detail, tenraiAnime) { malStatCallouts(detail, tenraiAnime) }
        val factsOn = if (spine) infoTab == TitleInfoTab.Details else detailTab == "info"
        val mediaOn = if (spine) infoTab == TitleInfoTab.More else detailTab == "info"
        // Lazy community reads: the trend when Details opens, stacks/news when More opens.
        LaunchedEffect(detail.id, factsOn, detail.malId) {
            if (!factsOn || tenraiTrend != null) return@LaunchedEffect
            val malId = detail.malId ?: return@LaunchedEffect
            tenraiTrend = runCatching { TenraiCommunityStore.trend(malId) }.getOrNull()
        }
        LaunchedEffect(detail.id, mediaOn, detail.malId) {
            if (!mediaOn || tenraiStacks.isNotEmpty() || tenraiNews.isNotEmpty()) return@LaunchedEffect
            val malId = detail.malId ?: return@LaunchedEffect
            tenraiStacks = runCatching { TenraiCommunityStore.stacks(malId) }.getOrDefault(emptyList())
            tenraiNews = runCatching { TenraiCommunityStore.news(malId) }.getOrDefault(emptyList())
        }
        var shownTab by remember(detail.id) { mutableStateOf(infoTab) }
        LaunchedEffect(infoTab, spine) {
            if (!spine) return@LaunchedEffect
            // Overview, Details and More all read the Tenrai/AnimeThemes extras.
            detailTab = if (infoTab == TitleInfoTab.Episodes) "episodes" else "info"
            // Keep the dock in view when a tab swaps content under it (not on restore).
            if (shownTab != infoTab) {
                shownTab = infoTab
                // Land just under the dock so the sticky copy stays on screen.
                if (listState.firstVisibleItemIndex > 3) runCatching { listState.scrollToItem(3) }
            }
        }
        // Same rule as the Library "New episode" line: more has aired than the list progress.
        val listProgress = maxOf(watchedThrough, detail.listState?.progress ?: 0)
        val freshEpisode = libraryHasNewEpisode(
            progress = listProgress,
            nextAiringEpisode = detail.nextAiring?.episode,
            status = detail.status,
            total = detail.episodes,
        )
        val airedNow = (detail.nextAiring?.episode ?: 0) - 1
        val freshLine = if (freshEpisode && airedNow > listProgress) {
            val behind = airedNow - listProgress
            if (behind > 1) "New episodes · EP $airedNow is out · $behind to catch up" else "New episode · EP $airedNow is out"
        } else {
            null
        }
        val spineSchedule = remember(detail.upcomingAiring, detail.nextAiring) {
            val now = System.currentTimeMillis() / 1000L
            detail.upcomingAiring
                .ifEmpty { listOfNotNull(detail.nextAiring) }
                .filter { it.airingAtEpochSec > now }
                .take(4)
        }
        // "Fri 23:00 JST · Fri 15:00 your time" while the show is airing.
        val spineBroadcast = remember(tenraiAnime, detail.status) {
            if (!detail.status.equals("RELEASING", ignoreCase = true)) {
                null
            } else {
                tenraiAnime?.broadcastSlot?.line(java.time.ZonedDateTime.now())
                    ?: tenraiAnime?.broadcast?.takeIf { it.isNotBlank() && !it.startsWith("Unknown") }
            }
        }
        val spineCrew = remember(detail.staff, detail.studios) { spineCrewFacts(detail) }
        val spineThemes = remember(detail.malThemes, detail.tags, detail.genres) { spineThemeLabels(detail) }
        val spineRelated = remember(related, detail.malRelations, onOpenRelation, onOpenMalTitle) {
            if (related.isNotEmpty()) {
                related.map { rel ->
                    SpinePoster(rel.id, rel.title, rel.coverImageUrl, rel.relationType) { onOpenRelation(rel) }
                }
            } else {
                // MAL ids never collide with an AniList shared-element key.
                detail.malRelations.map { rel ->
                    SpinePoster(-rel.malId, rel.title, rel.imageUrl, rel.relation) { onOpenMalTitle(rel.malId) }
                }
            }
        }
        // MAL user recommendations lead; AniList's own picks fill in when MAL has none.
        val spineMalRecs = tenraiExtras?.recommendations.orEmpty()
        val spineRecs = remember(detail.recommendations, spineMalRecs, onOpenRelated, onOpenMalTitle) {
            if (spineMalRecs.isNotEmpty()) {
                spineMalRecs.map { rec ->
                    // Negative ids keep MAL keys apart from AniList shared-element keys.
                    SpinePoster(-rec.malId, rec.title, rec.imageUrl, rec.votes?.let { "$it recs" } ?: "MAL") {
                        onOpenMalTitle(rec.malId)
                    }
                }
            } else {
                detail.recommendations.filter { it.id != detail.id }.map { rec ->
                    val caption = listOfNotNull(formatName(rec.format), rec.scoreLabel()?.let { "★ $it" })
                        .joinToString(" · ")
                    SpinePoster(rec.id, rec.title, rec.coverImageUrl, caption) { onOpenRelated(rec) }
                }
            }
        }
        val spineAbout = remember(detail, tenraiAnime) {
            // Every alt title: MAL English / romaji / Japanese / synonyms first, then AniList.
            val alt = (
                listOfNotNull(
                    tenraiAnime?.titleEnglish,
                    tenraiAnime?.titleRomaji,
                    tenraiAnime?.titleJapanese,
                ) + tenraiAnime?.titleSynonyms.orEmpty() +
                    detail.altTitles.ifEmpty { listOfNotNull(detail.romajiTitle, detail.nativeTitle) }
                )
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(detail.title, ignoreCase = true) }
                .distinctBy { it.lowercase(Locale.US) }
            listOfNotNull(
                alt.take(6).joinToString(" · ").takeIf { it.isNotBlank() }
                    ?.let { SpineFact("Also known as", it) },
                formatName(detail.format)?.let { SpineFact("Format", it) },
                tenraiAnime?.source?.takeIf { it.isNotBlank() }?.let { SpineFact("Source", it) },
                detail.seasonLabel()?.let { SpineFact("Season", it) },
                detail.airedRangeLabel()?.let { SpineFact("Aired", it) },
                detail.studios.filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }
                    ?.let { SpineFact("Studios", it) },
                (detail.malScore ?: tenraiAnime?.score)?.let { score ->
                    val rank = detail.malRank ?: tenraiAnime?.rank
                    SpineFact(
                        "MAL score",
                        String.format(Locale.US, "%.2f", score) + (rank?.let { " · Rank #$it" } ?: ""),
                    )
                },
            )
        }
        // Tenrai characters stay a fallback: only when AniList sent no voice actors at all.
        LaunchedEffect(detail.id, detail.malId, spine, detail.detailLoaded) {
            if (!spine || !detail.detailLoaded || tenraiCharacters.isNotEmpty()) return@LaunchedEffect
            if (detail.characters.isEmpty()) return@LaunchedEffect
            if (detail.characters.any { !it.voiceActor.isNullOrBlank() }) return@LaunchedEffect
            val malId = detail.malId ?: return@LaunchedEffect
            tenraiCharacters = runCatching { TenraiCharacters.load(malId) }.getOrDefault(emptyList())
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.nestedScroll(rememberDockScroll()),
            contentPadding = PaddingValues(bottom = when { television -> 64.dp; wideHero -> 164.dp; else -> 120.dp }),
        ) {
            if (spine) {
                item(key = "spine-hero", contentType = "hero") {
                    InfoHero(
                        detail = detail,
                        bannerUrl = spineBanner,
                        bannerHeight = spineBannerHeight,
                        posterModifier = posterModifier,
                        pills = spinePills,
                        onPosterClick = { if (!detail.coverImageUrl.isNullOrBlank()) posterOpen = true },
                        logoUrl = transparentLogo(art?.logoUrl),
                        subtitle = spineSubtitle,
                    )
                }
                item(key = "spine-head", contentType = "copy") {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KittySpace.md)
                                .padding(top = KittySpace.mdl),
                            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfoWatchButton(
                                label = spineLabel,
                                subline = spineSubline,
                                fraction = if (episodeFraction > 0f) episodeFraction else seriesFraction,
                                busy = resolving,
                                busyLabel = status?.takeIf { resolving },
                                onClick = onPlay,
                                modifier = Modifier.weight(1f),
                            )
                            if (trailerClick != null) {
                                InfoSecondaryButton(
                                    label = "Trailer",
                                    icon = FluentuiSystemIconsPlayFilled,
                                    onClick = trailerClick,
                                )
                            }
                        }
                        if (status != null && !resolving) {
                            Text(
                                status,
                                style = KittyType.meta,
                                color = palette.muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KittySpace.md)
                                    .padding(top = KittySpace.sm),
                            )
                        }
                        freshLine?.let { SpineNewEpisodeLine(it) }
                    }
                }
                item(key = "spine-tabs", contentType = "tabs") {
                    InfoTabDock(
                        selected = infoTab,
                        onSelect = { infoTab = it },
                        modifier = Modifier.padding(top = KittySpace.mdl, bottom = KittySpace.xs),
                    )
                }
                if (infoTab == TitleInfoTab.Overview) {
                    item(key = "spine-storyline", contentType = "copy") {
                        if (detailLoading && synopsis.isNullOrBlank()) {
                            Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.lg)) {
                                repeat(3) {
                                    ShimmerBox(
                                        Modifier
                                            .padding(bottom = KittySpace.sm)
                                            .fillMaxWidth(if (it == 2) 0.55f else 1f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(KittyRadius.xs)),
                                    )
                                }
                            }
                        } else if (!synopsis.isNullOrBlank()) {
                            InfoStoryline(synopsis, maxLines = 4) { infoTab = TitleInfoTab.Details }
                        }
                    }
                    val tagline = art?.tagline?.trim()?.takeIf { it.isNotEmpty() }
                    if (tagline != null) {
                        item(key = "spine-tagline", contentType = "copy") {
                            Text(
                                "“$tagline”",
                                style = KittyType.body,
                                color = palette.muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KittySpace.md)
                                    .padding(top = KittySpace.sm),
                            )
                        }
                    }
                    val genres = detail.genres.filter { it.isNotBlank() }
                    if (genres.isNotEmpty()) {
                        item(key = "spine-genres", contentType = "tags") {
                            InfoChipFlow("Genres", genres, onOpenGenre)
                        }
                    }
                    val keywords = art?.keywords.orEmpty().filter { it.isNotBlank() }.take(12)
                    if (keywords.isNotEmpty()) {
                        item(key = "spine-keywords", contentType = "tags") {
                            InfoChipFlow("Keywords", keywords, null)
                        }
                    }
                }
            } else {
            item(key = "hero", contentType = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerHeight)
                        .clipToBounds(),
                ) {
                    val artScale = Modifier.graphicsLayer {
                        scaleX = heroScale
                        scaleY = heroScale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    }
                    val gallery = art?.backdrops.orEmpty()
                    val pickedBackdrop = gallery.getOrNull(backdropIndex.coerceIn(0, (gallery.size - 1).coerceAtLeast(0)))
                    val localArt = detail.bannerImageUrl?.startsWith("android.resource://") == true ||
                        detail.coverImageUrl?.startsWith("android.resource://") == true
                    val drift = Modifier.graphicsLayer {
                        translationY = if (reduced || listState.firstVisibleItemIndex > 0) {
                            0f
                        } else {
                            listState.firstVisibleItemScrollOffset * 0.34f
                        }
                    }
                    if (!television && gallery.size > 1) {
                        StageSlider(
                            pageCount = gallery.size,
                            selected = backdropIndex.coerceIn(0, gallery.lastIndex),
                            showIndex = true,
                            indexInset = 28.dp,
                            onPageSettled = { backdropIndex = it },
                            modifier = posterModifier.matchParentSize().then(drift).then(artScale),
                        ) { page ->
                            HeroBanner(
                                anilistId = detail.id,
                                bannerUrl = gallery[page],
                                coverUrl = detail.coverImageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                title = detail.title,
                                year = detail.seasonYear,
                                movie = movie,
                                locked = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        HeroBanner(
                            anilistId = detail.id,
                            bannerUrl = pickedBackdrop ?: if (localArt) detail.coverImageUrl else detail.bannerImageUrl,
                            coverUrl = detail.coverImageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            title = detail.title,
                            year = detail.seasonYear,
                            movie = movie,
                            locked = pickedBackdrop != null,
                            modifier = posterModifier.matchParentSize().then(drift).then(artScale),
                        )
                    }
                    if (television) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0f to Color.Black.copy(alpha = 0.62f),
                                        0.46f to Color.Black.copy(alpha = 0.18f),
                                        0.78f to Color.Transparent,
                                    ),
                                ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = if (television) 0.45f else 0.18f),
                                    0.22f to Color.Black.copy(alpha = 0.0f),
                                    0.52f to Color.Black.copy(alpha = if (television) 0.35f else 0.52f),
                                    0.72f to Color.Black.copy(alpha = 0.88f),
                                    1f to Color.Black,
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(
                                if (!television && !wideHero) Alignment.TopStart else Alignment.BottomStart,
                            )
                            .padding(horizontal = if (television) 48.dp else KittySpace.md)
                            .then(
                                if (!television && !wideHero) {
                                    Modifier
                                        .windowInsetsPadding(WindowInsets.statusBars)
                                        .padding(top = 50.dp)
                                } else {
                                    Modifier.padding(bottom = if (television) 28.dp else 20.dp)
                                },
                            )
                            .fillMaxWidth(if (television) 0.5f else 1f)
                            .graphicsLayer { alpha = heroMetaAlpha },
                        horizontalAlignment = Alignment.Start,
                    ) {
                        val logo = transparentLogo(art?.logoUrl)
                        if (!television && !wideHero) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (!detail.coverImageUrl.isNullOrBlank()) {
                                    val posterShape = RoundedCornerShape(16.dp)
                                    Box {
                                        AsyncImage(
                                            model = detail.coverImageUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(112.dp)
                                                .height(164.dp)
                                                .kittyFloatingChrome(shape = posterShape, elevation = 14.dp),
                                        )
                                        detail.scoreLabel()?.let { score ->
                                            Text(
                                                "★ $score",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color.Black.copy(alpha = 0.62f))
                                                    .border(
                                                        0.5.dp,
                                                        Color.White.copy(alpha = 0.28f),
                                                        RoundedCornerShape(999.dp),
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    if (logo != null) {
                                        AsyncImage(
                                            model = logo,
                                            contentDescription = detail.title,
                                            contentScale = ContentScale.Fit,
                                            alignment = Alignment.CenterStart,
                                            modifier = Modifier
                                                .fillMaxWidth(0.94f)
                                                .height(48.dp),
                                        )
                                    } else {
                                        Text(
                                            detail.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 25.sp,
                                            lineHeight = 28.sp,
                                            letterSpacing = (-0.6).sp,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(
                                                shadow = Shadow(Color.Black, Offset(0f, 2f), 16f),
                                            ),
                                        )
                                    }
                                    val alt = listOfNotNull(detail.romajiTitle, detail.nativeTitle)
                                        .distinct()
                                        .joinToString("  ·  ")
                                    if (alt.isNotBlank()) {
                                        Text(
                                            alt,
                                            color = Color.White.copy(alpha = 0.64f),
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 3.dp),
                                        )
                                    }
                                    if (watchedThrough > 0 && total > 0) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.94f),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            StageProgressBar(
                                                fraction = seriesFraction,
                                                barHeight = 3.dp,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "$watchedThrough / $total",
                                                color = Color.White.copy(alpha = 0.8f),
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (!television && wideHero) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val heroEyebrow =
                                        formatName(detail.format)?.uppercase() ?: "DETAILS"
                                    SpaceHeaderChrome {
                                        SpaceChromeAction(heroEyebrow)
                                        heroStatus?.let { SpaceChromeAction(it) }
                                        listStatus?.let { status ->
                                            SpaceChromeAction(listBadge(status))
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    if (logo != null) {
                                        AsyncImage(
                                            model = logo,
                                            contentDescription = detail.title,
                                            contentScale = ContentScale.Fit,
                                            alignment = Alignment.CenterStart,
                                            modifier = Modifier
                                                .fillMaxWidth(0.62f)
                                                .height(46.dp),
                                        )
                                    } else {
                                        Text(
                                            detail.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 26.sp,
                                            lineHeight = 29.sp,
                                            letterSpacing = (-0.7).sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(
                                                shadow = Shadow(Color.Black, Offset(0f, 2f), 18f),
                                            ),
                                        )
                                    }
                                    val alt = listOfNotNull(detail.romajiTitle, detail.nativeTitle)
                                        .distinct()
                                        .joinToString("  ·  ")
                                    if (alt.isNotBlank()) {
                                        Text(
                                            alt,
                                            color = Color.White.copy(alpha = 0.62f),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 3.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(7.dp))
                                    MetaLine(detail, movie, total, art)
                                    if (watchedThrough > 0 && total > 0) {
                                        Spacer(Modifier.height(7.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.7f),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            StageProgressBar(
                                                fraction = seriesFraction,
                                                barHeight = 3.dp,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                "$watchedThrough / $total",
                                                color = Color.White.copy(alpha = 0.78f),
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                                if (!detail.coverImageUrl.isNullOrBlank()) {
                                    Box {
                                        AsyncImage(
                                            model = detail.coverImageUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(92.dp)
                                                .height(132.dp)
                                                .kittyFloatingChrome(
                                                    shape = RoundedCornerShape(18.dp),
                                                    elevation = 16.dp,
                                                ),
                                        )
                                        detail.scoreLabel()?.let { score ->
                                            Text(
                                                "★ $score",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color.Black.copy(alpha = 0.62f))
                                                    .border(
                                                        0.5.dp,
                                                        Color.White.copy(alpha = 0.28f),
                                                        RoundedCornerShape(999.dp),
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (television) {
                        if (logo != null) {
                            AsyncImage(
                                model = logo,
                                contentDescription = detail.title,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth(if (television) 0.55f else 0.78f)
                                    .height(if (television) 44.dp else 72.dp),
                            )
                        } else {
                            Text(
                                detail.title,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = if (television) 28.sp else 32.sp,
                                lineHeight = if (television) 32.sp else 37.sp,
                                letterSpacing = if (television) (-0.3).sp else (-0.9).sp,
                                maxLines = if (television) 2 else 3,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                                style = TextStyle(
                                    shadow = Shadow(Color.Black, Offset(0f, 2f), 18f),
                                ),
                            )
                        }
                        val alt = listOfNotNull(detail.romajiTitle, detail.nativeTitle)
                            .distinct()
                            .joinToString("  ·  ")
                        if (alt.isNotBlank()) {
                            Text(
                                alt,
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .fillMaxWidth(),
                            )
                        }
                        art?.tagline?.let { line ->
                            Text(
                                line,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(KittySpace.sm))
                        MetaLine(detail, movie, total, art)
                        if (!television && watchedThrough > 0 && total > 0) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StageProgressBar(
                                    fraction = seriesFraction,
                                    barHeight = 3.dp,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "$watchedThrough / $total",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        }
                        if (television) {
                        val marks = art?.networks?.filter { !it.logoUrl.isNullOrBlank() }.orEmpty().take(3)
                        if (marks.isNotEmpty()) {
                            Spacer(Modifier.height(KittySpace.sm))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(KittySpace.md),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                marks.forEach { mark ->
                                    AsyncImage(
                                        model = mark.logoUrl,
                                        contentDescription = mark.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.height(22.dp),
                                    )
                                }
                            }
                        }
                        }
                        if (television) {
                            if (!synopsis.isNullOrBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    synopsis,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayButton(
                                    label = playLabel,
                                    busy = resolving,
                                    fraction = if (episodeFraction > 0f) episodeFraction else seriesFraction,
                                    onClick = onPlay,
                                    compact = true,
                                )
                                TvTitleIcon(
                                    icon = if (favourite) FluentuiSystemIconsHeartFilled else FluentuiSystemIconsHeartOutline,
                                    label = "Favourite",
                                    onClick = onFavourite,
                                )
                                TvTitleIcon(
                                    icon = if (listStatus != null) {
                                        FluentuiSystemIconsBookmarkFilled
                                    } else {
                                        FluentuiSystemIconsBookmarkOutline
                                    },
                                    label = "My List",
                                    onClick = { if (canEditList) listSheet = true else onMyList() },
                                )
                            }
                        }
                    }
                }
            }
            }
            if (!television && !spine) {
            item(key = "play", contentType = "play") {
                val picked = displaySlides.firstOrNull { it.number == episode }
                val pickedTitle = picked?.title?.trim()?.takeIf { title ->
                    title.isNotEmpty() && !title.equals("Episode $episode", ignoreCase = true)
                }
                Column(
                    modifier = Modifier.padding(
                        horizontal = contentGutter,
                        vertical = KittySpace.md,
                    ),
                ) {
                    // Miruro-style hero actions: one bright Watch, one dark
                    // Add to list, then quiet text actions underneath.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayButton(
                            label = playLabel,
                            busy = resolving,
                            busyLabel = status?.takeIf { resolving },
                            fraction = if (episodeFraction > 0f) episodeFraction else seriesFraction,
                            onClick = onPlay,
                            modifier = Modifier.weight(1.35f),
                            light = true,
                        )
                        HeroListButton(
                            icon = if (listStatus != null) {
                                FluentuiSystemIconsBookmarkFilled
                            } else {
                                FluentuiSystemIconsBookmarkOutline
                            },
                            label = if (listStatus != null) "On list" else "Add to list",
                            onClick = { if (canEditList) listSheet = true else onMyList() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TitleTextAction(
                            icon = FluentuiSystemIconsShareOutline,
                            label = "Share",
                            onClick = onShare,
                        )
                        if (trailerClick != null) {
                            TitleTextAction(
                                icon = FluentuiSystemIconsPlayFilled,
                                label = "Trailer",
                                onClick = trailerClick,
                            )
                        }
                        TitleTextAction(
                            icon = Icons.Outlined.Extension,
                            label = "Sources",
                            onClick = onSources,
                        )
                    }
                    if (!movie && pickedTitle != null) {
                        Text(
                            "E$episode  ·  $pickedTitle",
                            color = palette.text,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Spacer(Modifier.height(KittySpace.md))
                    if (status != null && !resolving) {
                        Text(
                            status,
                            color = palette.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(top = KittySpace.sm)
                                .kittyGlassRail(
                                    shape = RoundedCornerShape(999.dp),
                                    elevation = 4.dp,
                                )
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            item(key = "overview", contentType = "copy") {
                TitleInfoFacts(
                    detail = detail,
                    episodeCount = maxEp,
                    availability = anipmAudio,
                    alreadyOnHero = wideHero,
                    modifier = Modifier
                        .padding(horizontal = contentGutter)
                        .padding(top = 4.dp, bottom = 6.dp),
                )
                if (detailLoading && detail.description.isNullOrBlank()) {
                    Column(Modifier.padding(KittySpace.md)) {
                        repeat(3) {
                            ShimmerBox(
                                Modifier
                                    .padding(bottom = 8.dp)
                                    .fillMaxWidth(if (it == 2) 0.55f else 1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                } else if (!synopsis.isNullOrBlank()) {
                    Synopsis(synopsis)
                }
                detail.nextAiring?.let { next ->
                    Text(
                        "Episode ${next.episode}  ·  ${airCountdown(next.airingAtEpochSec)}",
                        color = palette.muted,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .padding(horizontal = contentGutter)
                            .padding(bottom = 8.dp),
                    )
                }
            }
            }
            if (!spine) item(key = "detail-tabs", contentType = "tabs") {
                Column(Modifier.fillMaxWidth()) {
                    TitleSectionTabs(
                        selected = detailTab,
                        onSelect = {
                            if (it != detailTab) pendingTabJump = it
                            detailTab = it
                        },
                        episodeCount = maxEp,
                    )
                    if (!movie && seriesFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.accent.copy(alpha = 0.18f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(seriesFraction.coerceIn(0.02f, 1f))
                                    .background(palette.accent),
                            )
                        }
                    }
                }
            }
            if (if (spine) infoTab == TitleInfoTab.Episodes else detailTab != "info") item(key = "episodes", contentType = "episodes") {
                if (detailLoading && episodeSlides.size <= 1 && detail.streamingEpisodes.isEmpty()) {
                    Column {
                        KittySectionHeading(title = "Episodes")
                        Spacer(Modifier.height(KittySpace.sm))
                        EpisodeCardSkeletonRow()
                    }
                } else {
                    EpisodeBlock(
                        detail = detail,
                        episode = episode,
                        maxEp = maxEp,
                        audio = audio,
                        onAudio = onAudio,
                        slides = arcSlides,
                        watchedThrough = watchedThrough,
                        episodeFraction = episodeFraction,
                        rangeCount = rangeCount,
                        browseRange = browseRange,
                        episodePageSize = episodePageSize,
                        seasonTabs = seasonTabs,
                        epJump = epJump,
                        onEpJump = onEpJump,
                        onJumpCommit = onJumpCommit,
                        onBrowseRange = onBrowseRange,
                        onPickEpisode = onPickEpisode,
                        onPlayEpisode = onPlayEpisode,
                        onToggleWatched = onToggleWatched,
                        onOpenRelation = onOpenRelation,
                        activeServer = activeServer,
                        episodeNote = displaySlides.firstOrNull { it.number == episode }?.overview,
                        onInspect = { episodeSheet = it },
                        fallbackArt = art?.backdrops?.firstOrNull()
                            ?: detail.bannerImageUrl
                            ?: detail.coverImageUrl,
                        arcs = storyArcs,
                        selectedArc = selectedArc,
                        onSelectArc = { selectedArc = it },
                        audioAvailability = anipmAudio,
                        thumbRows = spine,
                        onEpisodeComments = { number ->
                            commentEpisode = number
                            pendingTabJump = "comments"
                        },
                    )
                }
            }
            if (spine && infoTab == TitleInfoTab.Overview) {
                if (spineSchedule.isNotEmpty() || spineBroadcast != null) {
                    item(key = "spine-schedule", contentType = "schedule") {
                        SpineSchedule(spineSchedule, spineBroadcast)
                    }
                }
                if (spineFranchise.size > 1) {
                    item(key = "spine-franchise", contentType = "posters") {
                        FranchiseLane(spineFranchise, onOpenRelation)
                    }
                }
                val themeFallback = tenraiExtras?.themes?.let { themes ->
                    themes.openings.map { "OP" to it } + themes.endings.map { "ED" to it }
                }.orEmpty()
                if (themeClips.isNotEmpty() || themeFallback.isNotEmpty()) {
                    item(key = "spine-theme-preview", contentType = "themes") {
                        InfoThemePreview(
                            clips = themeClips,
                            fallback = themeFallback,
                            onPlay = { playingTheme = it },
                            onViewAll = { infoTab = TitleInfoTab.More },
                        )
                    }
                }
                if (castWithVoice.isNotEmpty()) {
                    item(key = "spine-cast", contentType = "people") {
                        SpineCastRow(castWithVoice) { person = it to "character" }
                    }
                } else if (detailLoading && !detail.detailLoaded) {
                    item(key = "spine-cast-loading", contentType = "people") {
                        Column {
                            SpineSectionHead("Cast")
                            ShimmerBox(
                                Modifier
                                    .padding(horizontal = KittySpace.md)
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clip(RoundedCornerShape(KittyRadius.xs)),
                            )
                        }
                    }
                }
                val franchiseIds = spineFranchise.map { it.id }.toSet()
                val otherRelated = spineRelated.filter { it.id !in franchiseIds }
                if (otherRelated.isNotEmpty()) {
                    item(key = "spine-related", contentType = "posters") {
                        SpinePosterRow(if (spineFranchise.size > 1) "More from this world" else "Related", otherRelated)
                    }
                }
                if (spineRecs.isNotEmpty()) {
                    item(key = "spine-recs", contentType = "posters") {
                        SpinePosterRow("You might also like", spineRecs)
                    }
                }
            }
            if (spine && infoTab == TitleInfoTab.Details) {
                if (spineStats.isNotEmpty()) {
                    item(key = "spine-stats", contentType = "stats") {
                        InfoStatCallouts(spineStats)
                    }
                }
                val trend = tenraiTrend
                if (trend != null && trend.usable) {
                    item(key = "spine-trend", contentType = "stats") {
                        InfoTrendCard(trend)
                    }
                }
                if (spineFacts.isNotEmpty()) {
                    item(key = "spine-facts", contentType = "facts") {
                        InfoFactGrid("Details", spineFacts)
                    }
                }
                if (!synopsis.isNullOrBlank()) {
                    item(key = "spine-synopsis-full", contentType = "copy") {
                        InfoStoryline(synopsis, maxLines = Int.MAX_VALUE, onReadMore = null)
                    }
                }
                val malBackground = tenraiAnime?.background?.trim()?.takeIf { it.isNotEmpty() }
                if (malBackground != null) {
                    item(key = "spine-background", contentType = "copy") {
                        InfoBackgroundCard(malBackground)
                    }
                }
                if (spineCrew.isNotEmpty()) {
                    item(key = "spine-crew", contentType = "facts") {
                        SpineFactCard("Crew", spineCrew)
                    }
                }
                val spineAlso = spineAbout.filter { it.label == "Also known as" || it.label == "Studios" || it.label == "MAL score" }
                if (spineAlso.isNotEmpty()) {
                    item(key = "spine-about", contentType = "facts") {
                        SpineFactCard("Also", spineAlso)
                    }
                }
                val services = tenraiAnime?.officialServices.orEmpty()
                if (services.isNotEmpty()) {
                    item(key = "spine-official", contentType = "tags") {
                        InfoOfficiallyOn(services)
                    }
                }
                if (spineThemes.isNotEmpty()) {
                    item(key = "spine-themes", contentType = "tags") {
                        InfoChipFlow("Themes", spineThemes, null)
                    }
                }
            }
            if (!spine && detailTab != "info") {
                val likeThis = detail.recommendations.filter { it.id != detail.id }.take(12)
                if (related.isNotEmpty()) {
                    item(key = "episodes-related", contentType = "posters") {
                        PosterLane(
                            title = "Related",
                            cards = related.take(8).map { rel ->
                                LaneCard(rel.id, rel.title, rel.coverImageUrl, rel.relationType.uppercase()) {
                                    onOpenRelation(rel)
                                }
                            },
                        )
                    }
                }
                if (likeThis.isNotEmpty()) {
                    item(key = "episodes-like", contentType = "posters") {
                        PosterLane(
                            title = "More like this",
                            cards = likeThis.map { rec ->
                                LaneCard(rec.id, rec.title, rec.coverImageUrl, rec.seasonLabel()) {
                                    onOpenRelated(rec)
                                }
                            },
                        )
                    }
                }
                item(key = "comments", contentType = "comments") {
                    CommentsSection(
                        anilistId = detail.id.toLong(),
                        episode = episode.takeIf { it > 0 },
                        accountStore = accountStore,
                        accountApi = accountApi,
                        accountSync = accountSync,
                        preferEpisodeScope = true,
                        roomTitle = detail.title,
                        roomCoverUrl = detail.coverImageUrl,
                    )
                }
            }
            if (!spine && detailTab == "info") item(key = "characters", contentType = "people") {
                TitleCharacterGrid(
                    people = castWithVoice,
                    loading = detailLoading,
                    onOpen = { person = it to "character" },
                    onOpenVoiceActor = onOpenPerson,
                )
            }
            if (factsOn || mediaOn) {
            if (!spine) item(key = "about", contentType = "about") {
                if (detailLoading && !detail.detailLoaded) {
                    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.md)) {
                        ShimmerBox(
                            Modifier
                                .padding(bottom = 12.dp)
                                .fillMaxWidth(0.45f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        repeat(4) {
                            ShimmerBox(
                                Modifier
                                    .padding(bottom = 10.dp)
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }
                    }
                } else {
                    AboutAnimeBlock(detail, onOpenGenre, tenraiAnime)
                }
            }
            val tenraiThemes = tenraiExtras?.themes
            if (mediaOn && tenraiThemes != null) {
                item(key = "themes", contentType = "themes") {
                    ThemeSection(tenraiThemes, themeClips) { playingTheme = it }
                }
            }
            val malVideos = tenraiExtras?.videos.orEmpty()
            if (mediaOn && malVideos.isNotEmpty()) {
                item(key = "mal-videos", contentType = "videos") {
                    MalVideoRow(malVideos, onOpenUrl)
                }
            }
            val malPictures = tenraiExtras?.pictures.orEmpty()
            if (mediaOn && malPictures.isNotEmpty()) {
                item(key = "mal-pictures", contentType = "gallery") {
                    MalPictureStrip(malPictures, onOpenUrl)
                }
            }
            val gallery = galleryTiles(art)
            if (mediaOn && gallery.size > 1) {
                item(key = "gallery", contentType = "gallery") {
                    BackdropStrip(
                        tiles = gallery,
                        selected = backdropIndex,
                        onSelect = { backdropIndex = it },
                    )
                }
            }
            if (!spine && factsOn && detail.tags.isNotEmpty()) {
                item(key = "tags", contentType = "tags") {
                    KeywordRow(detail.tags)
                }
            }
            }
            if (mediaOn && !art?.clips.isNullOrEmpty()) {
                item(key = "trailers", contentType = "trailers") {
                    TrailerRow(art?.clips.orEmpty(), onOpenUrl)
                }
            }
            val malStaff = tenraiExtras?.staff.orEmpty()
            if (factsOn && tenraiCharacters.isNotEmpty()) {
                item(key = "mal-voices", contentType = "people") {
                    CastVoicesSection(tenraiCharacters, onOpenPerson)
                }
            }
            if (factsOn && malStaff.isNotEmpty()) {
                item(key = "mal-staff", contentType = "people") {
                    val keyStaff = remember(malStaff) { tenraiKeyStaff(malStaff) }
                    KeyStaffSection(keyStaff, malStaff, onOpenPerson)
                }
            }
            val production = art?.networks.orEmpty().map { it.name }.filter { it.isNotBlank() }.distinct()
            if (factsOn && production.isNotEmpty()) {
                item(key = "production", contentType = "tags") {
                    InfoProductionChips(production)
                }
            }
            if (
                factsOn &&
                !detailLoading &&
                detail.staff.isNotEmpty() &&
                tenraiExtras?.staff.isNullOrEmpty()
            ) {
                item(key = "staff", contentType = "people") {
                    PeopleRow("Staff", detail.staff) { person = it to "staff" }
                }
            }
            if (factsOn && !art?.crew.isNullOrEmpty()) {
                item(key = "crew", contentType = "people") {
                    PeopleRow(
                        "Crew",
                        art?.crew.orEmpty().map { credit ->
                            AnimePerson(id = credit.personId, name = credit.name, imageUrl = credit.photoUrl, role = credit.job)
                        },
                    ) { if (it.id > 0) tmdbPersonId = it.id }
                }
            }
            val tmdbCast = art?.castList.orEmpty()
            if (factsOn && tmdbCast.isNotEmpty()) {
                item(key = "cast", contentType = "people") {
                    PeopleRow(
                        "Cast",
                        tmdbCast.map { credit ->
                            AnimePerson(credit.personId, credit.name, credit.photoUrl, credit.role)
                        },
                    ) { if (it.id > 0) tmdbPersonId = it.id }
                    Spacer(Modifier.height(KittySpace.sm))
                    Row(
                        modifier = Modifier.padding(horizontal = KittySpace.md),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SpaceChip(
                            label = "Full cast & crew",
                            selected = false,
                            onClick = { showCast = true },
                        )
                    }
                }
            } else if (!spine && factsOn && !detailLoading && cast.isNotEmpty()) {
                item(key = "cast", contentType = "people") {
                    PeopleRow("Cast", castWithVoice) { person = it to "character" }
                }
            }
            if (factsOn && !art?.providers.isNullOrEmpty()) {
                item(key = "watch", contentType = "watch") {
                    ProviderRow(art?.providers.orEmpty(), art?.providerLink, onOpenUrl)
                }
            }
            if (mediaOn && !art?.collectionName.isNullOrBlank() && !art?.collectionItems.isNullOrEmpty()) {
                item(key = "collection", contentType = "posters") {
                    PosterLane(
                        title = art?.collectionName ?: "Collection",
                        cards = art?.collectionItems.orEmpty().map { rec ->
                            LaneCard(rec.anilistId, rec.title, rec.posterUrl, "Collection") {
                                if (rec.anilistId > 0) {
                                    onOpenRelated(
                                        AnimeSummary(
                                            id = rec.anilistId,
                                            title = rec.title,
                                            coverImageUrl = rec.posterUrl,
                                            episodes = null,
                                            format = null,
                                            averageScore = null,
                                        ),
                                    )
                                }
                            }
                        },
                    )
                }
            }
            if (!spine && detailTab == "info" && related.isNotEmpty()) {
                item(key = "related", contentType = "posters") {
                    PosterLane(
                        title = "Related",
                        cards = related.map { rel ->
                            LaneCard(rel.id, rel.title, rel.coverImageUrl, rel.relationType.uppercase()) {
                                onOpenRelation(rel)
                            }
                        },
                    )
                }
            }
            // MAL sequels/prequels (Tenrai) only when AniList has none of its own.
            if (!spine && detailTab == "info" && related.isEmpty() && detail.malRelations.isNotEmpty()) {
                item(key = "mal-related", contentType = "posters") {
                    PosterLane(
                        title = "Related",
                        cards = detail.malRelations.map { rel ->
                            LaneCard(rel.malId, rel.title, rel.imageUrl, rel.relation.uppercase()) {
                                onOpenMalTitle(rel.malId)
                            }
                        },
                    )
                }
            }
            val picks = detail.recommendations.filter { it.id != detail.id }
            val fromTmdb = art?.suggestions.orEmpty().filter { suggestion ->
                suggestion.anilistId != detail.id && picks.none { it.id == suggestion.anilistId }
            }
            if (mediaOn && (fromTmdb.isNotEmpty() || (!spine && picks.isNotEmpty()))) {
                item(key = "recs", contentType = "posters") {
                    PosterLane(
                        title = "More like this",
                        cards = (if (spine) emptyList() else picks).map { rec ->
                            LaneCard(rec.id, rec.title, rec.coverImageUrl, rec.seasonLabel()) {
                                onOpenRelated(rec)
                            }
                        } + fromTmdb.map { rec ->
                            LaneCard(rec.anilistId, rec.title, rec.posterUrl, "TMDB") {
                                onOpenRelated(
                                    AnimeSummary(
                                        id = rec.anilistId,
                                        title = rec.title,
                                        coverImageUrl = rec.posterUrl,
                                        episodes = null,
                                        format = null,
                                        averageScore = null,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
            val malRecs = tenraiExtras?.recommendations.orEmpty()
            // The phone spine already leads its "You might also like" row with these.
            if (mediaOn && !spine && malRecs.isNotEmpty()) {
                item(key = "mal-recs", contentType = "posters") {
                    PosterLane(
                        title = "MAL users recommend",
                        cards = malRecs.map { rec ->
                            LaneCard(
                                rec.malId,
                                rec.title,
                                rec.imageUrl,
                                rec.votes?.let { "$it votes" } ?: "MAL",
                            ) {
                                onOpenMalTitle(rec.malId)
                            }
                        },
                    )
                }
            }
            val sourceWorks = tenraiAnime?.sourceWorks.orEmpty().filter { it.url != null }
            if (mediaOn && sourceWorks.isNotEmpty()) {
                item(key = "source-works", contentType = "source") {
                    SourceWorkCard(sourceWorks, onOpenUrl)
                }
            }
            if (mediaOn && tenraiStacks.isNotEmpty()) {
                item(key = "mal-stacks", contentType = "stacks") {
                    StacksSection(tenraiStacks, onOpenUrl)
                }
            }
            if (mediaOn && tenraiNews.isNotEmpty()) {
                item(key = "mal-news", contentType = "news") {
                    NewsSection(tenraiNews, onOpenUrl)
                }
            }
            if (
                mediaOn &&
                related.isEmpty() &&
                art?.collectionItems.isNullOrEmpty() &&
                detail.recommendations.none { it.id != detail.id } &&
                art?.suggestions.isNullOrEmpty() &&
                tenraiExtras?.recommendations.isNullOrEmpty()
            ) {
                item(key = "recs-empty", contentType = "note") {
                    Text(
                        "No recommendations yet.",
                        color = palette.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.md),
                    )
                }
            }
            if (
                factsOn &&
                tenraiExtras?.stats == null &&
                (detail.scoreDistribution.isNotEmpty() || detail.rankings.isNotEmpty())
            ) {
                item(key = "stats", contentType = "stats") {
                    ScoreBreakdown(detail)
                }
            }
            val malStats = tenraiExtras?.stats
            if (factsOn && malStats != null) {
                item(key = "mal-stats", contentType = "stats") {
                    MalCommunitySection(malStats)
                }
            }
            if (factsOn) item(key = "links", contentType = "links") {
                LinkRow(
                    detail = detail,
                    art = art,
                    onOpenUrl = onOpenUrl,
                    external = tenraiExtras?.links.orEmpty(),
                )
            }
            if (factsOn) item(key = "reviews", contentType = "reviews") {
                TenraiReviewList(
                    reviews = tenraiReviews,
                    loading = reviewsLoading,
                    onOpen = onOpenUrl,
                )
            }
            // Phone spine: comments close the page, under every section (ReAnimate order).
            if (spine && (infoTab == TitleInfoTab.Overview || infoTab == TitleInfoTab.Episodes)) item(key = "spine-comments", contentType = "comments") {
                CommentsSection(
                    anilistId = detail.id.toLong(),
                    episode = (commentEpisode ?: episode).takeIf { it > 0 },
                    accountStore = accountStore,
                    accountApi = accountApi,
                    accountSync = accountSync,
                    preferEpisodeScope = true,
                    roomTitle = detail.title,
                    roomCoverUrl = detail.coverImageUrl,
                )
            }
        }

        // Status-bar scrim: scrolled page content should not run under the
        // clock/battery without a readable backing.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(116.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.page.copy(alpha = 0.94f),
                            palette.page.copy(alpha = 0.52f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        AnimatedVisibility(
            visible = stuck,
            enter = if (reduced) {
                fadeIn(tween(0))
            } else {
                fadeIn(tween(160)) + slideInVertically(tween(200)) { -it / 3 }
            },
            exit = if (reduced) {
                fadeOut(tween(0))
            } else {
                fadeOut(tween(120)) + slideOutVertically(tween(140)) { -it / 4 }
            },
        ) {
            Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 14.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderIcon(onBack, "Back", onDark = true)
                if (!detail.coverImageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = detail.coverImageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (!movie && episode > 0) "${detail.title} · E$episode" else detail.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                HeaderIcon(onPlay, "Play", onDark = true)
            }
            // Sticky tab dock: once the in-page dock scrolls away, it rides under the bar.
            AnimatedVisibility(
                visible = spine && dockPassed,
                enter = if (reduced) fadeIn(tween(0)) else fadeIn(tween(140)),
                exit = if (reduced) fadeOut(tween(0)) else fadeOut(tween(100)),
            ) {
                InfoTabDock(
                    selected = infoTab,
                    onSelect = { infoTab = it },
                    modifier = Modifier
                        .background(palette.page)
                        .padding(vertical = KittySpace.xs),
                )
            }
            }
        }
        if (!stuck) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderIcon(onClick = onBack, description = "Back")
                if (spine) {
                    Text(
                        detail.title.uppercase(Locale.getDefault()),
                        style = KittyType.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White.copy(alpha = heroMetaAlpha),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = KittySpace.sm),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                        InfoCircleButton(FluentuiSystemIconsShareOutline, "Share", onShare)
                        InfoCircleButton(Icons.Outlined.Extension, "Sources", onSources)
                        InfoCircleButton(
                            icon = if (listStatus != null) FluentuiSystemIconsBookmarkFilled else FluentuiSystemIconsBookmarkOutline,
                            description = if (listStatus != null) "On your list" else "Add to list",
                            onClick = { if (canEditList) listSheet = true else onMyList() },
                            active = listStatus != null,
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (!spine && !television) {
                    HeaderIcon(
                        onClick = { if (canEditList) listSheet = true else onMyList() },
                        description = "Watchlist",
                        icon = if (listStatus != null) {
                            FluentuiSystemIconsBookmarkFilled
                        } else {
                            FluentuiSystemIconsBookmarkOutline
                        },
                    )
                    HeaderIcon(
                        // Was "details", a tab that does not exist, so More did nothing.
                        onClick = {
                            pendingTabJump = "info"
                            detailTab = "info"
                        },
                        description = "More",
                        icon = Icons.Outlined.MoreVert,
                    )
                }
            }
        }
    }

    if (posterOpen) {
        val posterUrl = detail.coverImageUrl
        if (!posterUrl.isNullOrBlank()) {
            PosterPreview(url = posterUrl, title = detail.title, onDismiss = { posterOpen = false })
        }
    }

    if (listSheet) {
        KittyBottomSheet(title = "Your list", onDismiss = { listSheet = false }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress(onFavourite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (favourite) FluentuiSystemIconsHeartFilled else FluentuiSystemIconsHeartOutline,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    if (favourite) "Favourited" else "Favourite",
                    color = palette.text,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = KittySpace.sm),
                )
            }
            Spacer(Modifier.height(KittySpace.md))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .kittyFloatingChrome(
                        shape = RoundedCornerShape(22.dp),
                        elevation = 14.dp,
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "STATUS",
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    listOf(
                        "CURRENT" to "Watching",
                        "PLANNING" to "Plan",
                        "PAUSED" to "Paused",
                        "COMPLETED" to "Done",
                        "DROPPED" to "Dropped",
                    ).forEach { (value, label) ->
                        SpaceChip(
                            label = label,
                            selected = listStatus.equals(value, ignoreCase = true),
                            onClick = { onListStatus(value) },
                        )
                    }
                }
                Text(
                    if (listScore > 0) "Your score ${listScore / 10}" else "Your score",
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (1..10).forEach { point ->
                        SpaceChip(
                            label = point.toString(),
                            selected = listScore / 10 == point,
                            onClick = { onScore(point) },
                        )
                    }
                }
            }
            if (listStatus != null) {
                Spacer(Modifier.height(KittySpace.md))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .spacePress {
                            onRemoveFromList()
                            listSheet = false
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.BookmarkRemove,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        "Remove from list",
                        color = palette.text,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = KittySpace.sm),
                    )
                }
            }
        }
    }

    person?.let { (who, kind) ->
        KittyBottomSheet(title = who.name, onDismiss = { person = null }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KittyImage(
                    url = who.imageUrl,
                    contentDescription = null,
                    widthPx = 240,
                    heightPx = 240,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                )
                Column(Modifier.padding(start = KittySpace.md)) {
                    who.role?.let { role ->
                        Text(role, color = palette.muted, fontSize = 13.sp)
                    }
                    Text(
                        if (kind == "staff") "Staff" else "Voice cast",
                        color = palette.text,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(KittySpace.md))
            val characterMalId = who.characterMalId
            if (kind == "character" && characterMalId != null) {
                CharacterMalSheet(
                    malId = characterMalId,
                    onOpenPerson = onOpenPerson,
                    onOpenMalTitle = onOpenMalTitle,
                )
                Spacer(Modifier.height(KittySpace.sm))
                val openCharacter = onOpenCharacter
                if (openCharacter != null) {
                    SpaceChip(
                        label = "Full profile",
                        selected = false,
                        onClick = {
                            person = null
                            openCharacter(characterMalId)
                        },
                    )
                    Spacer(Modifier.height(KittySpace.sm))
                }
            }
            SpaceChip(
                label = "AniList",
                selected = false,
                onClick = {
                    val path = if (kind == "staff") "staff" else "character"
                    onOpenUrl("https://anilist.co/$path/${who.id}")
                    person = null
                },
            )
        }
    }

    playingTheme?.let { clip ->
        ThemePlayerDialog(clip = clip, onDismiss = { playingTheme = null })
    }

    episodeSheet?.let { slide ->
        val requested = tmdbEpisodeNumber(slide.number, art?.episodeOffset ?: 0)
        val shown = episodeDetail?.takeIf { it.number == requested || it.number == slide.number }
        val sheetTitle = slide.title.trim().let { title ->
            if (title.isEmpty() || title.equals("Episode ${slide.number}", ignoreCase = true)) {
                "E${slide.number}"
            } else {
                "E${slide.number} · $title"
            }
        }
        KittyBottomSheet(title = sheetTitle, onDismiss = { episodeSheet = null }) {
            val still = shown?.stillUrl ?: slide.imageUrl
            if (!still.isNullOrBlank()) {
                AsyncImage(
                    model = still,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(KittyRadius.md)),
                )
                Spacer(Modifier.height(KittySpace.sm))
            }
            val meta = listOfNotNull(
                shown?.airLabel ?: slide.airLabel,
                shown?.runtimeMinutes?.let { "$it min" },
            )
            if (meta.isNotEmpty()) {
                Text(meta.joinToString("  ·  "), color = palette.muted, fontSize = 13.sp)
            }
            val fillerNow = slide.number in fillerEpisodes
            Text(
                if (fillerNow) "Filler episode" else "Canon episode",
                color = if (fillerNow) palette.text else palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
            SpaceChip(
                label = if (fillerNow) "Mark as canon" else "Mark as filler",
                selected = false,
                onClick = {
                    FillerCatalog.setFiller(context, detail.id, slide.number, !fillerNow)
                    fillerVersion++
                },
            )
            val overview = shown?.overview ?: slide.overview
            if (!overview.isNullOrBlank()) {
                Text(
                    overview,
                    color = palette.text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(top = KittySpace.sm),
                )
            }
            if (!shown?.guests.isNullOrEmpty()) {
                Spacer(Modifier.height(KittySpace.md))
                Text("Guest stars", fontWeight = FontWeight.SemiBold, color = palette.text)
                shown?.guests.orEmpty().forEach { guest ->
                    Text(
                        listOf(guest.name, guest.role).filter { it.isNotBlank() }.joinToString(" · "),
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .spacePress { if (guest.personId > 0) tmdbPersonId = guest.personId },
                    )
                }
            }
            if (!shown?.crew.isNullOrEmpty()) {
                Spacer(Modifier.height(KittySpace.md))
                Text("Crew", fontWeight = FontWeight.SemiBold, color = palette.text)
                shown?.crew.orEmpty().forEach { member ->
                    Text(
                        "${member.name} · ${member.job}",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .spacePress { if (member.personId > 0) tmdbPersonId = member.personId },
                    )
                }
            }
            Spacer(Modifier.height(KittySpace.md))
            val sheetSeen = watchedThrough > 0 && slide.number <= watchedThrough
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpaceChip(
                    label = "Play episode ${slide.number}",
                    selected = true,
                    onClick = {
                        onPlayEpisode(slide.number)
                        episodeSheet = null
                    },
                )
                SpaceChip(
                    label = if (sheetSeen) "Mark unwatched" else "Mark watched",
                    selected = sheetSeen,
                    onClick = {
                        onToggleWatched(slide.number)
                        episodeSheet = null
                    },
                )
            }
        }
    }

    if (showCast) {
        KittyBottomSheet(title = "Cast & crew", onDismiss = { showCast = false }) {
            val people = art?.castList.orEmpty().map { it.personId to "${it.name} · ${it.role}" } +
                art?.crew.orEmpty().map { it.personId to "${it.name} · ${it.job}" }
            people.forEach { (id, label) ->
                Text(
                    label,
                    color = palette.text,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .spacePress {
                            showCast = false
                            if (id > 0) tmdbPersonId = id
                        },
                )
            }
        }
    }

    tmdbPersonId?.takeIf { onOpenTmdbPerson == null }?.let { id ->
        val profile = personProfile?.takeIf { it.id == id }
        KittyBottomSheet(title = profile?.name ?: "Person", onDismiss = {
            tmdbPersonId = null
            personProfile = null
        }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (profile?.photoUrl != null) {
                    AsyncImage(
                        model = profile.photoUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                    )
                }
                Text(
                    profile?.name ?: if (personFailed) "Couldn't load this person" else "Loading",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(start = KittySpace.md),
                )
            }
            if (personFailed && profile == null) {
                Spacer(Modifier.height(KittySpace.md))
                SpaceChip(label = "Try again", selected = false, icon = Icons.Outlined.Refresh, onClick = { personAttempt++ })
            }
            profile?.bio?.let { bio ->
                Text(
                    bio,
                    color = palette.muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(top = KittySpace.md),
                )
            }
            if (!profile?.knownFor.isNullOrEmpty()) {
                Spacer(Modifier.height(KittySpace.md))
                Text("Known for", fontWeight = FontWeight.SemiBold, color = palette.text)
                profile?.knownFor.orEmpty().forEach { known ->
                    Text(
                        known.title,
                        color = palette.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .spacePress {
                                if (known.anilistId > 0) {
                                    tmdbPersonId = null
                                    onOpenRelated(
                                        AnimeSummary(
                                            id = known.anilistId,
                                            title = known.title,
                                            coverImageUrl = known.posterUrl,
                                            episodes = null,
                                            format = null,
                                            averageScore = null,
                                        ),
                                    )
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaLine(detail: AnimeSummary, movie: Boolean, total: Int, art: TitleArt?) {
    val season = detail.season?.lowercase()?.replaceFirstChar { it.titlecase() }
    val year = detail.seasonYear?.toString()
    val whenLabel = listOfNotNull(season, year).joinToString(" ").takeIf { it.isNotBlank() }
    val runtime = detail.durationMinutes ?: art?.runtimeMinutes
    val score = detail.scoreLabel()
    val factBits = listOfNotNull(
        whenLabel,
        if (movie) runtime?.let { "$it min" } else episodeCountLabel(total),
        if (!movie) runtime?.let { "$it min" } else null,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (score != null) {
            HeroGlassPill(label = "★ $score", emphasized = true)
        }
        factBits.forEach { bit ->
            HeroGlassPill(label = bit)
        }
    }
    QualityMarks(
        badge = site.anikitty.app.data.servers.SourceBadgeCache.title(
            LocalContext.current,
            detail.id,
        ),
        onDark = true,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun HeroGlassPill(label: String, emphasized: Boolean = false) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (emphasized) palette.onAccent else palette.text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .then(
                if (emphasized) {
                    Modifier
                        .clip(shape)
                        .background(palette.accent)
                        .border(0.5.dp, palette.accent.copy(alpha = 0.55f), shape)
                } else {
                    Modifier.kittyGlassRail(shape = shape, elevation = 6.dp)
                },
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
    )
}

@Composable
private fun PlayButton(
    label: String,
    busy: Boolean,
    fraction: Float,
    onClick: () -> Unit,
    compact: Boolean = false,
    busyLabel: String? = null,
    modifier: Modifier = Modifier,
    light: Boolean = false,
) {
    if (compact) {
        val compactPalette = LocalKittyPalette.current
        Column {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(compactPalette.accent)
                    .spacePress(onClick, grabFocus = true)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(22.dp)
                            .semantics { contentDescription = busyLabel ?: label },
                        strokeWidth = 2.dp,
                        color = compactPalette.onAccent,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        busyLabel ?: "Opening…",
                        color = compactPalette.onAccent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = compactPalette.onAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        color = compactPalette.onAccent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }
            }
            if (fraction > 0f) {
                StageProgressBar(
                    fraction = fraction.coerceIn(0.04f, 1f),
                    barHeight = 3.dp,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .width(220.dp),
                )
            }
        }
        return
    }
    val palette = LocalKittyPalette.current
    val playShape = RoundedCornerShape(18.dp)
    val fill = if (light) Color.White else palette.accent
    val ink = if (light) Color.Black else palette.onAccent
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(playShape)
            .background(fill)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (light) 0f else 0.22f),
                        Color.Transparent,
                    ),
                ),
            )
            .border(
                0.5.dp,
                if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.35f),
                playShape,
            )
            // spacePress already fires Confirm — do not stack a second pulse here.
            .spacePress(onClick = { if (!busy) onClick() }, grabFocus = isTelevision()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(20.dp)
                            .semantics { contentDescription = busyLabel ?: label },
                        strokeWidth = 2.dp,
                        color = ink,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        busyLabel ?: "Finding a live source…",
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ink)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        label,
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (fraction > 0f && !busy) {
            StageProgressBar(
                fraction = fraction.coerceIn(0.04f, 1f),
                barHeight = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TvTitleIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .kittyGlassRail(shape = RoundedCornerShape(12.dp), elevation = 8.dp)
            .spacePress(onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun HeroListButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 54.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.5.dp, Color.White.copy(alpha = 0.22f), shape)
            .spacePress(onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TitleTextAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .spacePress(onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.muted, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            color = palette.muted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun Synopsis(text: String) {
    var open by remember(text) { mutableStateOf(false) }
    var canExpand by remember(text) { mutableStateOf(false) }
    val palette = LocalKittyPalette.current
    Column(
        Modifier
            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
    ) {
        Text(
            "Synopsis",
            color = palette.text,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.padding(bottom = 7.dp),
        )
        Text(
            text,
            color = palette.text.copy(alpha = 0.78f),
            fontSize = 14.sp,
            lineHeight = 21.sp,
            maxLines = if (open) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (result.hasVisualOverflow) canExpand = true
            },
        )
        if (canExpand || open) {
            IconTextAction(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .padding(top = 6.dp)
                    .spacePress { open = !open },
                tint = palette.text,
                trailing = true,
            ) {
                Text(
                    if (open) "Show less" else "Read more",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

/** Compact meta chips under the synopsis: score, year, episodes, format, genres. */
@Composable
private fun TitleInfoFacts(
    detail: AnimeSummary,
    episodeCount: Int,
    availability: AnipmEpisodeAvailability?,
    alreadyOnHero: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val season = detail.season?.lowercase()?.replaceFirstChar { it.titlecase() }
    val whenLabel = listOfNotNull(season, detail.seasonYear?.toString())
        .joinToString(" ")
        .takeIf { it.isNotBlank() }
    val chips = buildList {
        if (!alreadyOnHero) {
            (detail.averageScore?.takeIf { it > 0 }?.let { it / 10.0 }).let { score ->
                if (score != null) add("★ %.1f".format(java.util.Locale.US, score))
            }
            whenLabel?.let { add(it) }
            episodeCount.takeIf { it > 0 }?.let { add("$it Episodes") }
            detail.durationMinutes?.takeIf { it > 0 }?.let { add("$it min") }
            formatName(detail.format)?.let { add(it) }
            detail.status?.takeIf { it.isNotBlank() }?.let { status ->
                add(status.replace('_', ' ').lowercase().replaceFirstChar { it.titlecase() })
            }
        }
        availability?.subCount?.takeIf { it > 0 }?.let { add("Subbed $it") }
        availability?.dubCount?.takeIf { it > 0 }?.let { add("Dubbed $it") }
        detail.studios.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
        detail.genres.filter { it.isNotBlank() }.take(3).forEach { add(it) }
        val extraGenres = detail.genres.count { it.isNotBlank() } - 3
        if (extraGenres > 0) add("+$extraGenres")
    }
    if (chips.isEmpty()) return
    val chipShape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { label ->
            val scoreChip = label.startsWith("★")
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .background(if (scoreChip) Color.White else Color.White.copy(alpha = 0.08f))
                    .border(
                        0.5.dp,
                        Color.White.copy(alpha = if (scoreChip) 0.55f else 0.18f),
                        chipShape,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    label,
                    color = if (scoreChip) Color.Black else palette.text,
                    fontSize = 11.5.sp,
                    fontWeight = if (scoreChip) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class SeasonChoice(
    val label: String,
    val selected: Boolean,
    val relation: AnimeRelation? = null,
)/**
 * AniList season switcher only: PREQUEL/SEQUEL TV/ONA chain from [seasonTabs].
 * TMDB season lists are never shown here — TMDB stays for banner / logo / stills.
 */
private fun seasonChoices(
    detail: AnimeSummary,
    seasonTabs: List<AnimeRelation>,
): List<SeasonChoice> {
    if (seasonTabs.size <= 1) return emptyList()
    return seasonTabs.map { tab ->
        SeasonChoice(
            label = tab.seriesSwitcherLabel(),
            selected = tab.id == detail.id,
            relation = tab.takeIf { it.id != detail.id },
        )
    }
}

@Composable
private fun TrailerRow(clips: List<VideoClip>, onOpenUrl: (String) -> Unit) {
    if (clips.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column {
        KittySectionHeading(title = "Trailers")
        Spacer(Modifier.height(KittySpace.sm))
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(clips, key = { it.youtubeId }) { clip ->
                Column(
                    modifier = Modifier
                        .width(232.dp)
                        .spacePress { onOpenUrl("https://www.youtube.com/watch?v=${clip.youtubeId}") },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .kittyFloatingChrome(
                                shape = RoundedCornerShape(KittyRadius.md),
                                elevation = 10.dp,
                            ),
                    ) {
                        AsyncImage(
                            model = "https://i.ytimg.com/vi/${clip.youtubeId}/hqdefault.jpg",
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(KittySpace.sm))
                    Text(
                        clip.name,
                        color = palette.text,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        clip.type,
                        color = palette.muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeBlock(
    detail: AnimeSummary,
    episode: Int,
    maxEp: Int,
    audio: String,
    onAudio: (String) -> Unit,
    slides: List<EpisodeSlide>,
    watchedThrough: Int,
    episodeFraction: Float,
    rangeCount: Int,
    browseRange: Int,
    episodePageSize: Int,
    seasonTabs: List<AnimeRelation>,
    epJump: String,
    onEpJump: (String) -> Unit,
    onJumpCommit: () -> Unit,
    onBrowseRange: (Int) -> Unit,
    onPickEpisode: (Int) -> Unit,
    onPlayEpisode: (Int) -> Unit = onPickEpisode,
    onToggleWatched: (Int) -> Unit,
    onOpenRelation: (AnimeRelation) -> Unit,
    activeServer: StreamServer?,
    episodeNote: String? = null,
    onInspect: (EpisodeSlide) -> Unit = {},
    fallbackArt: String? = null,
    arcs: List<TenraiArc> = emptyList(),
    selectedArc: String? = null,
    onSelectArc: (String?) -> Unit = {},
    audioAvailability: AnipmEpisodeAvailability? = null,
    thumbRows: Boolean = false,
    onEpisodeComments: ((Int) -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    var hideFiller by rememberSaveable(detail.id) { mutableStateOf(false) }
    var episodeView by rememberSaveable(detail.id) { mutableStateOf(if (thumbRows) "rows" else "grid") }
    var filtersOpen by rememberSaveable(detail.id) { mutableStateOf(false) }
    var episodeQuery by rememberSaveable(detail.id) { mutableStateOf("") }
    var newestFirst by rememberSaveable(detail.id) { mutableStateOf(false) }
    var unwatchedOnly by rememberSaveable(detail.id) { mutableStateOf(false) }
    var audioFilter by rememberSaveable(detail.id) { mutableStateOf("all") }
    val subAudioEpisodes = remember(audioAvailability) {
        audioAvailability?.episodes?.filterValues { it.sub }?.keys.orEmpty()
    }
    val dubAudioEpisodes = remember(audioAvailability) {
        audioAvailability?.episodes?.filterValues { it.dub }?.keys.orEmpty()
    }
    val shownSlides = remember(
        slides,
        hideFiller,
        episode,
        episodeQuery,
        newestFirst,
        audioAvailability,
        audioFilter,
        unwatchedOnly,
        watchedThrough,
    ) {
        var rows = if (hideFiller) {
            slides.filter { it.number == episode || it.marker != "FILLER" }
        } else {
            slides
        }
        if (unwatchedOnly && watchedThrough > 0) {
            rows = rows.filter { it.number == episode || it.number > watchedThrough }
        }
        if (audioAvailability != null) {
            rows = rows.filter { slide ->
                when (audioFilter) {
                    "sub" -> audioAvailability.hasSub(slide.number)
                    "dub" -> audioAvailability.hasDub(slide.number)
                    else -> true
                }
            }
        }
        val query = episodeQuery.trim()
        if (query.isNotEmpty()) {
            rows = rows.filter { slide ->
                slide.number.toString().contains(query, ignoreCase = true) ||
                    slide.title.contains(query, ignoreCase = true)
            }
        }
        if (newestFirst) {
            rows.sortedByDescending { it.number }
        } else {
            rows.sortedBy { it.number }
        }
    }
    val choices = remember(detail.id, seasonTabs) {
        seasonChoices(detail, seasonTabs)
    }
    val fillerCount = slides.count { it.marker == "FILLER" }
    val fillerSuffix = if (fillerCount > 0) " · $fillerCount filler" else ""
    val audioSuffix = buildList {
        if (subAudioEpisodes.isNotEmpty()) add("S sub")
        if (dubAudioEpisodes.isNotEmpty()) add("D dub")
    }.joinToString(" · ").let { if (it.isEmpty()) "" else " · $it" }
    val watchedSuffix = if (watchedThrough > 0) " · $watchedThrough watched" else ""
    val matchSuffix = if (episodeQuery.isNotBlank()) {
        " · ${shownSlides.size} ${if (shownSlides.size == 1) "match" else "matches"}"
    } else {
        ""
    }
    val currentLabel = choices.firstOrNull { it.selected }?.label
        ?: choices.firstOrNull()?.label
        ?: detail.seasonLabel()
    val episodeFacts = when {
        !currentLabel.isNullOrBlank() ->
            "$currentLabel · $maxEp$audioSuffix$fillerSuffix$watchedSuffix$matchSuffix"
        else -> "$maxEp$audioSuffix$fillerSuffix$watchedSuffix$matchSuffix"
    }
    Column {
        KittySectionHeading(
            title = "Episodes",
            subtitle = episodeFacts,
            note = activeServer?.name?.takeIf { it.isNotBlank() },
        )
        // One dock, then the numbers. Search, jump, and rare filters stay behind Filters.
        Spacer(Modifier.height(KittySpace.sm))
        val filterCount = listOf(
            newestFirst,
            unwatchedOnly,
            hideFiller,
            audioFilter != "all",
            episodeQuery.isNotBlank(),
            selectedArc != null,
        ).count { it }
        Column(
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TitleSegment(
                    options = listOf("sub" to "Sub", "dub" to "Dub"),
                    selected = audio,
                    onSelect = onAudio,
                )
                TitleSegment(
                    options = if (thumbRows) {
                        listOf("rows" to "Rows", "grid" to "Grid", "list" to "List")
                    } else {
                        listOf("grid" to "Grid", "list" to "List", "cards" to "Cards")
                    },
                    selected = episodeView,
                    onSelect = { episodeView = it },
                )
                TitleDockPill(
                    label = when {
                        filtersOpen -> "Done"
                        filterCount > 0 -> "Filters $filterCount"
                        else -> "Filters"
                    },
                    selected = filtersOpen || filterCount > 0,
                    onClick = { filtersOpen = !filtersOpen },
                )
            }
            if (choices.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    choices.forEach { choice ->
                        TitleDockPill(
                            label = choice.label,
                            selected = choice.selected,
                            onClick = { choice.relation?.let(onOpenRelation) },
                        )
                    }
                }
            }
            if (rangeCount > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (index in 0 until rangeCount) {
                        val start = index * episodePageSize + 1
                        val end = minOf(maxEp, start + episodePageSize - 1)
                        TitleDockPill(
                            label = "$start–$end",
                            selected = browseRange == index,
                            onClick = { onBrowseRange(index) },
                        )
                    }
                }
            }
            if (filtersOpen) {
                EpisodeSearchField(
                    query = episodeQuery,
                    onQueryChange = { episodeQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TitleDockPill(
                        label = if (newestFirst) "Newest" else "Oldest",
                        selected = newestFirst,
                        onClick = { newestFirst = !newestFirst },
                    )
                    if (watchedThrough > 0) {
                        TitleDockPill(
                            label = "Unwatched",
                            selected = unwatchedOnly,
                            onClick = { unwatchedOnly = !unwatchedOnly },
                        )
                    }
                    if (slides.any { it.marker == "FILLER" }) {
                        TitleDockPill(
                            label = if (hideFiller) "Show filler" else "Hide filler",
                            selected = hideFiller,
                            onClick = { hideFiller = !hideFiller },
                        )
                    }
                    if (episode < maxEp) {
                        TitleDockPill(
                            label = "Next",
                            selected = false,
                            onClick = { onPickEpisode(episode + 1) },
                        )
                    }
                    if (arcs.isNotEmpty()) {
                        ArcMenuChip(
                            arcs = arcs,
                            selected = selectedArc,
                            onSelect = onSelectArc,
                        )
                    }
                    if (audioAvailability != null) {
                        val subCount = audioAvailability.subCount
                        val dubCount = audioAvailability.dubCount
                        if (subCount > 0) {
                            TitleDockPill(
                                label = "Sub only $subCount",
                                selected = audioFilter == "sub",
                                onClick = {
                                    audioFilter = if (audioFilter == "sub") "all" else "sub"
                                },
                            )
                        }
                        if (dubCount > 0) {
                            TitleDockPill(
                                label = "Dub only $dubCount",
                                selected = audioFilter == "dub",
                                onClick = {
                                    audioFilter = if (audioFilter == "dub") "all" else "dub"
                                },
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JumpField(epJump, onEpJump, onJumpCommit)
                    TitleDockPill(label = "Go", selected = false, onClick = onJumpCommit)
                }
            }
        }
        Spacer(Modifier.height(KittySpace.sm))
        if (shownSlides.isNotEmpty()) {
            if (episodeView == "rows") {
                EpisodeThumbRows(
                    slides = shownSlides,
                    current = episode,
                    watchedThrough = watchedThrough,
                    currentProgress = episodeFraction,
                    fallbackArt = fallbackArt ?: detail.bannerImageUrl ?: detail.coverImageUrl,
                    onPlay = onPlayEpisode,
                    onDetails = { number -> slides.firstOrNull { it.number == number }?.let(onInspect) },
                    onComments = onEpisodeComments,
                    upcoming = if (episodeQuery.isBlank() && !newestFirst && audioFilter == "all") {
                        upcomingEpisodeRows(
                            nextEpisode = detail.nextAiring?.episode,
                            nextAiringAtSec = detail.nextAiring?.airingAtEpochSec,
                            total = detail.episodes,
                            releasedThrough = maxOf(maxEp, slides.maxOfOrNull { it.number } ?: 0),
                        )
                    } else {
                        emptyList()
                    },
                    showId = detail.id,
                    totalEpisodes = detail.episodes ?: 0,
                )
            } else if (episodeView == "list") {
                EpisodeListColumn(
                    slides = shownSlides,
                    current = episode,
                    watchedThrough = watchedThrough,
                    currentProgress = episodeFraction,
                    onPlay = onPlayEpisode,
                )
            } else if (episodeView == "grid") {
                EpisodeNumberGrid(
                    slides = shownSlides,
                    current = episode,
                    watchedThrough = watchedThrough,
                    onPick = onPlayEpisode,
                    subEpisodes = subAudioEpisodes,
                    dubEpisodes = dubAudioEpisodes,
                )
            } else {
                EpisodeCardRow(
                    slides = shownSlides,
                    current = episode,
                    watchedThrough = watchedThrough,
                    currentProgress = episodeFraction,
                    fallbackArt = fallbackArt ?: detail.bannerImageUrl ?: detail.coverImageUrl,
                    onPick = onPlayEpisode,
                    onPlay = onPlayEpisode,
                    onDetails = { number ->
                        slides.firstOrNull { it.number == number }?.let(onInspect)
                    },
                    onToggleWatched = onToggleWatched,
                )
            }
        } else if (episodeQuery.isNotBlank() || audioFilter != "all") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (episodeQuery.isNotBlank()) {
                        "No episodes match \"${episodeQuery.trim()}\""
                    } else {
                        "No episodes for this audio filter"
                    },
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                TitleDockPill(
                    label = "Clear",
                    selected = false,
                    onClick = {
                        episodeQuery = ""
                        audioFilter = "all"
                    },
                )
            }
        } else if (selectedArc != null) {
            Text(
                "No episodes in this arc",
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
            )
        }
        if (!episodeNote.isNullOrBlank()) {
            Text(
                episodeNote,
                color = palette.muted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = KittySpace.md, vertical = KittySpace.sm)
                    .kittyGlassRail(shape = RoundedCornerShape(16.dp), elevation = 4.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

private data class GalleryTile(val url: String, val wide: Boolean, val backdropIndex: Int?)

@Composable
private fun EpisodeListColumn(
    slides: List<EpisodeSlide>,
    current: Int,
    watchedThrough: Int,
    currentProgress: Float,
    onPlay: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        slides.forEach { slide ->
            val isCurrent = slide.number == current
            val watched = watchedThrough > 0 && slide.number <= watchedThrough
            val progress = when {
                isCurrent -> currentProgress.coerceIn(0f, 1f)
                watched -> 1f
                else -> 0f
            }
            val palette = LocalKittyPalette.current
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (isCurrent) {
                            palette.accent.copy(alpha = 0.13f)
                        } else {
                            Color.White.copy(alpha = 0.04f)
                        },
                    )
                    .border(
                        0.8.dp,
                        if (isCurrent) {
                            palette.accent.copy(alpha = 0.45f)
                        } else {
                            Color.White.copy(alpha = 0.10f)
                        },
                        shape,
                    )
                    .spacePress { onPlay(slide.number) }
                    .padding(end = 12.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isCurrent) palette.accent else Color.Transparent),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${slide.number}",
                        color = if (isCurrent) palette.accent else palette.muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        slide.title.ifBlank { "Episode ${slide.number}" },
                        color = if (isCurrent) palette.text else palette.text.copy(alpha = 0.82f),
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progress > 0f) {
                        Spacer(Modifier.height(5.dp))
                        StageProgressBar(
                            fraction = progress,
                            barHeight = 2.dp,
                            modifier = Modifier.fillMaxWidth(0.9f),
                        )
                    }
                }
                if (!slide.marker.isNullOrBlank()) {
                    Text(
                        slide.marker,
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
                if (watched) {
                    Text(
                        "✓",
                        color = palette.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

private fun galleryTiles(art: TitleArt?): List<GalleryTile> {
    if (art == null) return emptyList()
    return buildList {
        art.backdrops.forEachIndexed { index, url ->
            add(GalleryTile(url, wide = true, backdropIndex = index))
        }
        art.posters.forEach { url -> add(GalleryTile(url, wide = false, backdropIndex = null)) }
        art.logoGallery.drop(1).forEach { url -> add(GalleryTile(url, wide = true, backdropIndex = null)) }
    }
}

@Composable
private fun BackdropStrip(tiles: List<GalleryTile>, selected: Int, onSelect: (Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = KittySpace.md, vertical = KittySpace.sm),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tiles.size, key = { tiles[it].url }, contentType = { _ -> "still" }) { index ->
            val tile = tiles[index]
            val shape = RoundedCornerShape(10.dp)
            val picked = tile.backdropIndex == selected
            AsyncImage(
                model = tile.url,
                contentDescription = if (tile.wide) "Image ${index + 1}" else "Poster ${index + 1}",
                contentScale = if (tile.backdropIndex == null && tile.wide) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .width(if (tile.wide) 168.dp else 78.dp)
                    .height(94.dp)
                    .kittyFloatingChrome(
                        shape = shape,
                        elevation = if (picked) 12.dp else 8.dp,
                    )
                    .then(
                        if (picked) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                        } else {
                            Modifier
                        },
                    )
                    .spacePress { tile.backdropIndex?.let(onSelect) },
            )
        }
    }
}

@Composable
private fun FactLine(art: TitleArt) {
    val palette = LocalKittyPalette.current
    val bits = listOfNotNull(
        art.originalLanguage,
        art.originCountry,
        art.status,
        art.firstAir?.let { "From $it" },
        art.lastAir?.let { "Until $it" },
        art.nextAir?.let { "Next $it" },
    )
    if (bits.isEmpty()) return
    Text(
        bits.joinToString("   ·   "),
        color = palette.muted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
    )
}

@Composable
private fun ProviderRow(
    offers: List<site.anikitty.app.data.tmdb.WatchOffer>,
    link: String?,
    onOpenUrl: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(top = KittySpace.md)) {
        KittySectionHeading(title = "Where to watch", padded = true)
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            offers.forEach { offer ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (offer.logoUrl != null) {
                        AsyncImage(
                            model = offer.logoUrl,
                            contentDescription = offer.name,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }
                    Text(offer.name, color = palette.muted, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        Text(
            "Streaming data by JustWatch",
            color = palette.muted,
            fontSize = 12.sp,
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .spacePress { onOpenUrl(link ?: "https://www.justwatch.com") },
        )
    }
}

@Composable
private fun KeywordRow(words: List<String>) {
    val palette = LocalKittyPalette.current
    if (words.isEmpty()) return
    Column(
        modifier = Modifier
            .padding(horizontal = KittySpace.md)
            .padding(bottom = KittySpace.sm)
            .fillMaxWidth()
            .kittyFloatingChrome(
                shape = RoundedCornerShape(22.dp),
                elevation = 14.dp,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "TAGS",
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                modifier = Modifier.padding(end = 2.dp),
            )
            words.take(16).forEach { word ->
                SpaceChip(label = word, selected = false, onClick = {})
            }
        }
    }
}

@Composable
private fun TitleDockPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (selected) palette.onAccent else palette.text,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(if (selected) palette.accent else Color.White.copy(alpha = 0.08f))
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (selected) 0.55f else 0.16f),
                shape,
            )
            .spacePress(onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun TitleSegment(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (key, label) ->
            val on = selected == key
            Text(
                label,
                color = if (on) palette.onAccent else palette.muted,
                fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) palette.accent else Color.Transparent)
                    .spacePress { onSelect(key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ArcMenuChip(
    arcs: List<TenraiArc>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TitleDockPill(
            label = selected?.substringAfterLast(" ·")?.takeIf { it.isNotBlank() }
                ?: "All arcs",
            selected = selected != null,
            onClick = { open = true },
        )
        KittyMenu(
            expanded = open,
            onDismiss = { open = false },
            entries = buildList {
                add(KittyMenuEntry("All arcs") { onSelect(null) })
                arcs.forEach { arc ->
                    add(KittyMenuEntry(arc.name) { onSelect(arc.name) })
                }
            },
        )
    }
}

@Composable
private fun JumpField(value: String, onValue: (String) -> Unit, onGo: () -> Unit) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(999.dp)
    BasicTextField(
        value = value,
        onValueChange = { next ->
            if (next.length <= 4 && next.all { it.isDigit() }) onValue(next)
        },
        textStyle = TextStyle(
            color = palette.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        singleLine = true,
        modifier = Modifier
            .width(84.dp)
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), shape),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text("Ep", color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                inner()
            }
        },
    )
}

private data class LaneCard(
    val id: Int,
    val title: String,
    val image: String?,
    val caption: String?,
    val onClick: () -> Unit,
)

@Composable
private fun PosterLane(title: String, cards: List<LaneCard>) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(top = KittySpace.lg)) {
        KittySectionHeading(
            title = title,
            padded = false,
            modifier = Modifier.padding(horizontal = KittySpace.md),
        )
        Spacer(Modifier.height(KittySpace.sm))
        Column(
            modifier = Modifier.padding(horizontal = KittySpace.md),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            cards.forEach { card ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .spacePress(card.onClick)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KittyImage(
                        url = card.image,
                        contentDescription = null,
                        widthPx = 180,
                        heightPx = 250,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .sharedPoster(card.id)
                            .width(46.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(9.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            card.title,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        card.caption?.let { caption ->
                            Text(
                                caption,
                                color = palette.muted,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.faint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleCharacterGrid(
    people: List<AnimePerson>,
    loading: Boolean,
    onOpen: (AnimePerson) -> Unit,
    onOpenVoiceActor: ((Int) -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(top = KittySpace.lg)) {
        KittySectionHeading(
            title = "Characters",
            padded = false,
            modifier = Modifier.padding(horizontal = KittySpace.md),
        )
        Spacer(Modifier.height(KittySpace.sm))
        when {
            loading && people.isEmpty() -> {
                ShimmerBox(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KittySpace.md)
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
            people.isEmpty() -> {
                Text(
                    "No characters listed yet.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
                )
            }
            else -> {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = KittySpace.md)) {
                    val columns = when {
                        maxWidth >= 840.dp -> 6
                        maxWidth >= 600.dp -> 5
                        else -> 3
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        people.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { character ->
                                    CharacterCard(
                                        character = character,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpen(character) },
                                        onOpenVoiceActor = onOpenVoiceActor,
                                    )
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterCard(
    character: AnimePerson,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onOpenVoiceActor: ((Int) -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val role = characterRoleLabel(character.role)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.74f)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.hairline)
            .spacePress(onClick),
    ) {
        KittyImage(
            url = character.imageUrl,
            contentDescription = character.name,
            widthPx = 320,
            heightPx = 430,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.10f),
                            Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
                ),
        )
        if (role != null) {
            Text(
                role,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                character.name,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            character.voiceActor?.trim()?.takeIf { it.isNotEmpty() }?.let { actor ->
                val actorId = character.voiceActorId
                Text(
                    "CV $actor",
                    color = Color.White.copy(alpha = 0.72f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(
                            if (actorId != null && onOpenVoiceActor != null) {
                                Modifier.spacePress { onOpenVoiceActor(actorId) }
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 1.dp),
                )
            }
        }
    }
}

private fun characterRoleLabel(role: String?): String? = when (role?.uppercase()) {
    "MAIN" -> "Main"
    "SUPPORTING" -> "Supporting"
    else -> role?.trim()?.takeIf { it.isNotEmpty() }
}

@Composable
private fun PeopleRow(title: String, people: List<AnimePerson>, onOpen: (AnimePerson) -> Unit) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(top = KittySpace.md)) {
        KittySectionHeading(
            title = title,
            padded = false,
            mark = false,
            modifier = Modifier.padding(horizontal = KittySpace.md),
        )
        Spacer(Modifier.height(KittySpace.sm))
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(people, key = { "${it.id}-${it.role}" }, contentType = { "person" }) { person ->
                Column(
                    modifier = Modifier
                        .width(76.dp)
                        .spacePress { onOpen(person) },
                ) {
                    KittyImage(
                        url = person.imageUrl,
                        contentDescription = null,
                        widthPx = 200,
                        heightPx = 200,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape),
                    )
                    Text(
                        person.name,
                        color = palette.text,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    person.role?.let { role ->
                        Text(role, color = palette.muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutAnimeBlock(
    detail: AnimeSummary,
    onOpenGenre: (String) -> Unit = {},
    tenrai: TenraiAnime? = null,
) {
    val palette = LocalKittyPalette.current
    val compact = listOfNotNull(
        tenrai?.score?.let { "Score" to String.format(Locale.US, "%.2f", it) }
            ?: detail.scoreLabel()?.let { "Score" to it },
        detail.airedRangeLabel()?.let { "Aired" to it },
        tenrai?.broadcast?.let { "Broadcast" to it },
        (tenrai?.popularity ?: detail.popularity)?.takeIf { it > 0 }?.let {
            "Popularity" to "%,d".format(it)
        },
        tenrai?.rank?.let { "Rank" to "#$it" },
        (tenrai?.favorites ?: detail.favourites)?.takeIf { it > 0 }?.let {
            "Favorites" to compactCount(it)
        },
        tenrai?.members?.let { "Members" to compactCount(it) },
        tenrai?.source?.let { "Source" to it },
        tenrai?.rating?.let { "Rating" to it.substringBefore(" -") },
    )
    val wide = listOfNotNull(
        detail.nativeTitle?.takeIf { it.isNotBlank() }?.let { "Native" to it },
        // MAL alternate titles and themes (via Tenrai). Quiet text facts, not chips.
        detail.altTitles.takeIf { it.isNotEmpty() }?.let { "Also known as" to it.take(3).joinToString(" · ") },
        detail.malThemes.takeIf { it.isNotEmpty() }?.let { "Themes" to it.take(6).joinToString(" · ") },
    )
    if (compact.isEmpty() && wide.isEmpty() && detail.genres.isEmpty()) return
    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.sm)) {
        KittySectionHeading(title = "About this anime", padded = false)
        Spacer(Modifier.height(KittySpace.md))
        compact.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                pair.forEach { (label, value) ->
                    AboutFact(
                        label = label,
                        value = value,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        wide.forEach { (label, value) ->
            AboutFact(
                label = label,
                value = value,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            )
        }
        tenrai?.background?.takeIf { it.isNotBlank() }?.let { background ->
            Text(
                "Background",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
            Text(
                background,
                color = palette.text.copy(alpha = 0.76f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(bottom = 14.dp),
            )
        }
        if (detail.genres.isNotEmpty()) {
            Text(
                "Genres",
                color = palette.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                detail.genres.forEach { genre ->
                    SpaceChip(
                        label = genre,
                        selected = false,
                        onClick = { onOpenGenre(genre) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutFact(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    Column(modifier = modifier) {
        Text(
            label,
            color = palette.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            color = palette.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 20.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScoreBreakdown(detail: AnimeSummary) {
    val palette = LocalKittyPalette.current
    val max = detail.scoreDistribution.maxOfOrNull { it.amount }?.coerceAtLeast(1) ?: 1
    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.lg)) {
        KittySectionHeading(title = "Score breakdown", padded = false)
        Spacer(Modifier.height(KittySpace.sm))
        if (detail.rankings.isNotEmpty()) {
            detail.rankings.take(4).forEach { rank ->
                Text(
                    rank.line(),
                    color = palette.text,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(KittySpace.md))
        }
        detail.scoreDistribution.forEach { bucket ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${bucket.score}",
                    color = palette.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.width(28.dp),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(palette.text.copy(alpha = 0.08f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(bucket.amount.toFloat() / max)
                            .height(6.dp)
                            .background(palette.text),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ThemeSection(
    themes: TenraiThemes,
    clips: List<AnimeThemeClip> = emptyList(),
    onPlay: (AnimeThemeClip) -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.lg)) {
        KittySectionHeading(title = "Themes", padded = false)
        Spacer(Modifier.height(KittySpace.sm))
        if (clips.isNotEmpty()) {
            clips.forEach { clip -> ThemeClipRow(clip, onPlay) }
            Spacer(Modifier.height(4.dp))
            Text(
                "Tap a theme to play · AnimeThemes.moe",
                color = palette.muted.copy(alpha = 0.7f),
                fontSize = 10.sp,
            )
        } else {
            themes.openings.take(8).forEach { line -> ThemeLine("OP", line) }
            if (themes.openings.size > 8) {
                Text(
                    "+${themes.openings.size - 8} more openings",
                    color = palette.muted,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(start = 34.dp, top = 2.dp),
                )
            }
            themes.endings.take(8).forEach { line -> ThemeLine("ED", line) }
            if (themes.endings.size > 8) {
                Text(
                    "+${themes.endings.size - 8} more endings",
                    color = palette.muted,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(start = 34.dp, top = 2.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "Openings and endings · MyAnimeList",
                color = palette.muted.copy(alpha = 0.7f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun ThemeClipRow(clip: AnimeThemeClip, onPlay: (AnimeThemeClip) -> Unit) {
    val palette = LocalKittyPalette.current
    val video = clip.bestVideo
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (video != null) Modifier.spacePress { onPlay(clip) } else Modifier,
            )
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(KittyRadius.pill))
                .background(palette.accent.copy(alpha = 0.16f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                clip.label,
                color = palette.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                clip.songTitle ?: "Theme",
                color = palette.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                clip.artist,
                clip.entries.firstOrNull { !it.nsfw }?.episodes?.let { "eps $it" },
                video?.resolution?.let { "${it}p" },
                video?.takeIf { it.creditless }?.let { "NC" },
            ).joinToString("  ·  ")
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    color = palette.muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (video != null) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = "Play ${clip.label}",
                tint = palette.accent,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                "no clip",
                color = palette.muted,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun MalVideoRow(videos: List<TenraiVideo>, onOpenUrl: (String) -> Unit) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.lg)) {
        KittySectionHeading(title = "Videos", padded = false)
        Spacer(Modifier.height(KittySpace.sm))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            videos.forEach { video ->
                val url = video.url ?: return@forEach
                Column(
                    modifier = Modifier
                        .width(148.dp)
                        .spacePress { onOpenUrl(url) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.text.copy(alpha = 0.06f)),
                    ) {
                        val thumb = video.youtubeId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
                        if (thumb != null) {
                            AsyncImage(
                                model = thumb,
                                contentDescription = video.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Text(
                            "▶ ${video.kind}",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(KittyRadius.pill))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        video.title,
                        color = palette.text,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        Text(
            "Promos and music videos · MyAnimeList",
            color = palette.muted.copy(alpha = 0.7f),
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun MalPictureStrip(pictures: List<String>, onOpenUrl: (String) -> Unit) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.lg)) {
        KittySectionHeading(title = "Pictures", padded = false)
        Spacer(Modifier.height(KittySpace.sm))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pictures.forEach { url ->
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(140.dp)
                        .height(84.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .spacePress { onOpenUrl(url) },
                )
            }
        }
        Text(
            "Artwork · MyAnimeList",
            color = palette.muted.copy(alpha = 0.7f),
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ThemeLine(label: String, text: String) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(KittyRadius.pill))
                .background(palette.accent.copy(alpha = 0.16f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                label,
                color = palette.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            color = palette.text.copy(alpha = 0.84f),
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MalCommunitySection(stats: TenraiStats) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.lg)) {
        KittySectionHeading(title = "MAL community", padded = false)
        Spacer(Modifier.height(KittySpace.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MalStatCell("Watching", stats.watching, Modifier.weight(1f))
            MalStatCell("Completed", stats.completed, Modifier.weight(1f))
            MalStatCell("On hold", stats.onHold, Modifier.weight(1f))
            MalStatCell("Dropped", stats.dropped, Modifier.weight(1f))
            MalStatCell("Planning", stats.planToWatch, Modifier.weight(1f))
        }
        if (stats.buckets.isNotEmpty()) {
            Spacer(Modifier.height(KittySpace.md))
            val max = stats.buckets.maxOfOrNull { it.votes }?.coerceAtLeast(1) ?: 1
            stats.buckets.forEach { bucket ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${bucket.score}",
                        color = palette.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.width(28.dp),
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(KittyRadius.pill))
                            .background(palette.text.copy(alpha = 0.08f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(bucket.votes.toFloat() / max)
                                .height(6.dp)
                                .background(palette.accent.copy(alpha = 0.85f)),
                        )
                    }
                    Text(
                        compactCount(bucket.votes),
                        color = palette.muted,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .width(44.dp)
                            .padding(start = 6.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
            val scored = stats.buckets.sumOf { it.votes }
            Text(
                "${compactCount(stats.total)} members · ${compactCount(scored)} scored",
                color = palette.muted.copy(alpha = 0.75f),
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun MalStatCell(label: String, value: Int, modifier: Modifier = Modifier) {
    val palette = LocalKittyPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.text.copy(alpha = 0.05f))
            .padding(horizontal = 6.dp, vertical = 7.dp),
    ) {
        Text(
            compactCount(value),
            color = palette.text,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
        )
        Text(
            label,
            color = palette.muted,
            fontSize = 9.sp,
            maxLines = 1,
        )
    }
}

/** MAL character detail: bio, animeography and every credited voice actor. */
@Composable
private fun CharacterMalSheet(
    malId: Int,
    onOpenPerson: ((Int) -> Unit)?,
    onOpenMalTitle: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var info by remember(malId) { mutableStateOf<TenraiCharacterFull?>(null) }
    LaunchedEffect(malId) {
        info = runCatching { TenraiCharacters.full(malId) }.getOrNull()
    }
    val current = info
    if (current == null) {
        Text(
            "Loading MAL profile…",
            color = palette.muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        return
    }
    Column(
        modifier = Modifier
            .heightIn(max = 480.dp)
            .verticalScroll(rememberScrollState()),
    ) {
    if (current.kanji != null || current.nicknames.isNotEmpty()) {
        Text(
            listOfNotNull(
                current.kanji,
                current.nicknames.take(3).joinToString(" · ").takeIf { it.isNotBlank() },
            ).joinToString("  ·  "),
            color = palette.muted,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
    }
    current.favorites?.let { favorites ->
        Text(
            "★ ${compactCount(favorites)} favorites on MAL",
            color = palette.muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
    current.about?.let { about ->
        Text(
            about,
            color = palette.text.copy(alpha = 0.8f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(KittySpace.md))
    }
    if (current.animeography.isNotEmpty()) {
        Text(
            "Animeography · ${current.animeography.size}",
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(6.dp))
        current.animeography.take(8).forEach { role ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .spacePress { onOpenMalTitle(role.animeMalId) }
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KittyImage(
                    url = role.animeImageUrl,
                    contentDescription = null,
                    widthPx = 120,
                    heightPx = 180,
                    modifier = Modifier
                        .width(34.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        role.animeTitle,
                        color = palette.text,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (role.role.isNotBlank()) {
                        Text(
                            role.role,
                            color = palette.muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (current.animeography.size > 8) {
            Text(
                "+${current.animeography.size - 8} more roles",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 44.dp, top = 2.dp),
            )
        }
        Spacer(Modifier.height(KittySpace.md))
    }
    if (current.voices.isNotEmpty()) {
        Text(
            "Voice actors · ${current.voices.size}",
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(6.dp))
        current.voices.take(8).forEach { va ->
            val open = onOpenPerson
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (open != null && va.personMalId > 0) {
                            Modifier.spacePress { open(va.personMalId) }
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        va.personName,
                        color = palette.text,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            va.language.takeIf { it.isNotBlank() },
                            va.animeTitle,
                        ).joinToString("  ·  "),
                        color = palette.muted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (current.voices.size > 8) {
            Text(
                "+${current.voices.size - 8} more",
                color = palette.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
    }
}

@Composable
private fun LinkRow(
    detail: AnimeSummary,
    art: TitleArt?,
    onOpenUrl: (String) -> Unit,
    external: List<TenraiLink> = emptyList(),
) {
    val palette = LocalKittyPalette.current
    val mal = detail.malId?.takeIf { it > 0 } ?: art?.malId?.takeIf { it > 0 }
    Column(
        modifier = Modifier
            .padding(horizontal = KittySpace.md, vertical = KittySpace.lg)
            .fillMaxWidth()
            .kittyFloatingChrome(
                shape = RoundedCornerShape(22.dp),
                elevation = 14.dp,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "LINKS",
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                modifier = Modifier.padding(end = 2.dp),
            )
            SpaceChip(
                label = "AniList",
                selected = false,
                onClick = { onOpenUrl("https://anilist.co/anime/${detail.id}") },
            )
            mal?.let { id ->
                SpaceChip(
                    label = "MyAnimeList",
                    selected = false,
                    onClick = { onOpenUrl("https://myanimelist.net/anime/$id") },
                )
            }
            external.forEach { link ->
                SpaceChip(
                    label = link.name.take(22),
                    selected = false,
                    onClick = { onOpenUrl(link.url) },
                )
            }
            art?.tmdbId?.takeIf { it > 0 }?.let { id ->
                val path = if (art.movie) "movie" else "tv"
                SpaceChip(
                    label = "TMDB",
                    selected = false,
                    onClick = { onOpenUrl("https://www.themoviedb.org/$path/$id") },
                )
            }
            art?.tvdbId?.takeIf { it > 0 }?.let { id ->
                SpaceChip(
                    label = "TVDB",
                    selected = false,
                    onClick = { onOpenUrl("https://www.thetvdb.com/dereferrer/series/$id") },
                )
            }
            art?.kitsuId?.takeIf { it > 0 }?.let { id ->
                SpaceChip(
                    label = "Kitsu",
                    selected = false,
                    onClick = { onOpenUrl("https://kitsu.io/anime/$id") },
                )
            }
            detail.externalLinks
                .filter { it.site !in setOf("AniList", "MyAnimeList") }
                .take(4)
                .forEach { link ->
                    SpaceChip(
                        label = link.site,
                        selected = false,
                        onClick = { onOpenUrl(link.url) },
                    )
                }
        }
    }
}

@Composable
private fun TenraiReviewList(
    reviews: List<TenraiReview>?,
    loading: Boolean,
    onOpen: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(Modifier.padding(top = KittySpace.lg)) {
        KittySectionHeading(
            title = "Reviews",
            padded = false,
            modifier = Modifier.padding(horizontal = KittySpace.md),
        )
        Spacer(Modifier.height(KittySpace.sm))
        when {
            loading && reviews == null -> {
                ShimmerBox(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KittySpace.md)
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
            reviews.isNullOrEmpty() -> {
                Text(
                    "No MAL reviews yet.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
                )
            }
            else -> {
                Column(
                    modifier = Modifier.padding(horizontal = KittySpace.md),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    reviews.orEmpty().take(12).forEach { review ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .kittyGlassRail(shape = RoundedCornerShape(16.dp), elevation = 0.dp)
                                .padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    review.author,
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (review.spoiler) {
                                    Text(
                                        "Spoiler",
                                        color = palette.muted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.text.copy(alpha = 0.08f))
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                                review.score?.let { score ->
                                    Text(
                                        "$score/10",
                                        color = palette.accent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                            }
                            review.date?.let { date ->
                                Text(
                                    date.take(10),
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(
                                cleanReviewText(review.text),
                                color = palette.text.copy(alpha = 0.80f),
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                maxLines = 7,
                                overflow = TextOverflow.Ellipsis,
                            )
                            review.url?.let { url ->
                                Spacer(Modifier.height(8.dp))
                                IconTextAction(
                                    Icons.AutoMirrored.Outlined.OpenInNew,
                                    modifier = Modifier.spacePress { onOpen(url) },
                                    tint = palette.accent,
                                    trailing = true,
                                ) {
                                    Text(
                                        "Read on MAL",
                                        color = palette.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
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

private fun cleanReviewText(raw: String): String =
    raw.replace(Regex("<[^>]+>"), " ")
        .replace(Regex("\\[/?[a-zA-Z][^\\]]*\\]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

@Composable
private fun TitleSectionTabs(
    selected: String,
    onSelect: (String) -> Unit,
    episodeCount: Int = 0,
) {
    val palette = LocalKittyPalette.current
    val tabs = listOf(
        "episodes" to "Episodes",
        "info" to "Info",
    )
    val selectedIndex = tabs.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val rowState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        runCatching { rowState.animateScrollToItem(selectedIndex) }
    }
    LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tabs, key = { it.first }, contentType = { "tab" }) { (id, label) ->
            val active = selected == id
            val shown = if (id == "episodes" && episodeCount > 0) {
                "$label $episodeCount"
            } else {
                label
            }
            val shape = RoundedCornerShape(999.dp)
            Text(
                shown,
                color = if (active) palette.onAccent else palette.text,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(shape)
                    .background(if (active) palette.accent else Color.White.copy(alpha = 0.08f))
                    .border(
                        0.5.dp,
                        Color.White.copy(alpha = if (active) 0.55f else 0.16f),
                        shape,
                    )
                    .spacePress { onSelect(id) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun HeaderIcon(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    onDark: Boolean = true,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val palette = LocalKittyPalette.current
    val shown = icon ?: when (description) {
        "Play" -> Icons.Filled.PlayArrow
        else -> Icons.AutoMirrored.Rounded.ArrowBack
    }
    Box(
        modifier = modifier
            .size(46.dp)
            .then(
                if (onDark) {
                    Modifier.kittyGlassRail(shape = CircleShape, elevation = 12.dp)
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(palette.surface)
                        .border(0.5.dp, palette.hairline, CircleShape)
                },
            )
            .spacePress(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            shown,
            contentDescription = description,
            tint = if (onDark) Color.White else palette.text,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun formatName(format: String?): String? = mediaFormatLabel(format)

private fun listBadge(status: String?): String = when (status?.uppercase()) {
    "CURRENT" -> "Watching"
    "PLANNING" -> "Plan"
    "COMPLETED" -> "Done"
    "PAUSED" -> "Paused"
    "DROPPED" -> "Dropped"
    "REPEATING" -> "Rewatch"
    else -> "My List"
}

private fun airCountdown(epochSec: Long): String {
    val left = (epochSec - System.currentTimeMillis() / 1000L).coerceAtLeast(0L)
    val days = left / 86_400
    val hours = (left % 86_400) / 3_600
    val mins = (left % 3_600) / 60
    return when {
        days > 0 -> "in ${days}d ${hours}h"
        hours > 0 -> "in ${hours}h ${mins}m"
        else -> "in ${mins}m"
    }
}

private fun compactCount(value: Int): String = when {
    value >= 1_000_000 -> "%.1fm".format(value / 1_000_000f)
    value >= 1_000 -> "%.1fk".format(value / 1_000f)
    else -> value.toString()
}

private fun MediaRank.line(): String {
    val kind = when (type.uppercase()) {
        "RATED" -> "Rated"
        "POPULAR" -> "Popular"
        else -> type.lowercase().replaceFirstChar { it.titlecase() }
    }
    val where = if (allTime) {
        "all time"
    } else {
        listOfNotNull(
            season?.lowercase()?.replaceFirstChar { it.titlecase() },
            year?.toString(),
        ).joinToString(" ").ifBlank { context.lowercase() }
    }
    return "#$rank $kind · $where"
}

internal fun shareTitle(context: android.content.Context, detail: AnimeSummary) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "${detail.title}\nhttps://anilist.co/anime/${detail.id}")
    }
    context.startActivity(Intent.createChooser(send, detail.title))
}
