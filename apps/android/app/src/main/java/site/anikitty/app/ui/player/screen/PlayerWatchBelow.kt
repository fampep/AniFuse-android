// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.InstallIdentity
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import site.anikitty.app.data.ratings.EpisodeRatings
import site.anikitty.app.data.tenrai.TenraiAnime
import site.anikitty.app.data.tenrai.TenraiAnimeStore
import site.anikitty.app.ui.app.CommentComposerHost
import site.anikitty.app.ui.app.CommentComposerSlot
import site.anikitty.app.ui.app.CommentsSection
import site.anikitty.app.ui.app.ReminderToggle
import site.anikitty.app.ui.app.rememberReminderToggle
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.data.net.runCatchingCancellable

/** Watch page tabs, in order. */
internal const val WATCH_TAB_EPISODES = "episodes"
internal const val WATCH_TAB_COMMENTS = "comments"
internal const val WATCH_TAB_INFO = "info"

/**
 * The phone watch page under (portrait) or beside (sideways split) the 16:9
 * stage: MAL title block, action row, then Episodes / Comments / Info tabs.
 * The comment composer is pinned at the bottom while Comments is open.
 */
@Composable
internal fun PlayerWatchBelow(
    title: String,
    episode: Int,
    totalEpisodes: Int,
    watchedThrough: Int,
    positionFraction: Float,
    slides: List<EpisodeSlide>,
    fallbackArt: String?,
    minutesLeft: Int?,
    anilistId: Int,
    isMovie: Boolean,
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    accountSync: AccountSync?,
    onPickEpisode: ((Int) -> Unit)?,
    onToggleWatched: ((Int) -> Unit)?,
    @Suppress("UNUSED_PARAMETER") onExpandTheater: () -> Unit,
    modifier: Modifier = Modifier,
    downloadLabel: String? = null,
    onDownload: (() -> Unit)? = null,
    malId: Int = 0,
    /** Sideways: the title lives in the left column; tabs stay fixed on top. */
    split: Boolean = false,
    qualityLabel: String = "Auto",
    audioLabel: String = "Sub",
    speedLabel: String = "1×",
    onQuality: (() -> Unit)? = null,
    onAudio: (() -> Unit)? = null,
    onSubtitles: (() -> Unit)? = null,
    onSpeed: (() -> Unit)? = null,
    /** Hoisted tab, so rotating between stacked and split keeps it. */
    selectedTab: String? = null,
    onSelectTab: ((String) -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val total = totalEpisodes.coerceAtLeast(1)
    val meta = rememberMalMeta(malId)
    val hasEpisodes = !isMovie && onPickEpisode != null
    val tabs = watchTabs(hasEpisodes)
    var pickedTab by rememberSaveable(anilistId) { mutableStateOf(selectedTab ?: tabs.first()) }
    val wanted = selectedTab ?: pickedTab
    val tab = if (wanted in tabs) wanted else tabs.first()
    // One reminder toggle for the action row and the Up next bell.
    val reminder = if (anilistId > 0) rememberReminderToggle(anilistId) else null
    var commentCount by remember(anilistId, episode) { mutableIntStateOf(-1) }
    // Count for the tab label before the Comments tab has been opened.
    LaunchedEffect(anilistId, episode, accountApi) {
        val api = accountApi ?: return@LaunchedEffect
        if (commentCount >= 0) return@LaunchedEffect
        val loaded = runCatchingCancellable {
            api.listComments(
                anilistId = anilistId.toLong(),
                episode = episode.takeIf { !isMovie },
                token = accountStore?.sessionToken,
            ).size
        }.getOrNull()
        if (loaded != null && commentCount < 0) commentCount = loaded
    }
    val composerHost = remember { CommentComposerHost() }
    val scroll = rememberScrollState()
    val runtime = slides.firstOrNull { it.number == episode }?.runtimeMinutes?.takeIf { it > 0 }
        ?: meta?.durationMinutes?.takeIf { it > 0 }

    // How many installs have this title open right now. The heartbeat answers
    // with the count, so one request every 30 seconds does both jobs.
    var watching by remember(anilistId) { mutableIntStateOf(0) }
    LaunchedEffect(anilistId) {
        if (anilistId <= 0) return@LaunchedEffect
        val api = accountApi ?: AccountApi()
        val install = InstallIdentity.installId(context)
        while (isActive) {
            api.watchingTouch(install, anilistId)?.let { watching = it }
            delay(30_000)
        }
    }

    val actions: @Composable () -> Unit = {
        WatchActionRow(
            facts = watchFactsLine(isMovie, episode, totalEpisodes, runtime, minutesLeft),
            watching = watching,
            title = title,
            episode = episode,
            anilistId = anilistId,
            isMovie = isMovie,
            watched = episode <= watchedThrough,
            reminder = reminder,
            downloadLabel = downloadLabel,
            onDownload = onDownload,
            onToggleWatched = onToggleWatched,
            share = {
                val link = site.anikitty.app.ui.app.titleShareLink(anilistId, malId)
                val text = if (isMovie) "$title — $link" else "$title · Episode $episode — $link"
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching { context.startActivity(Intent.createChooser(send, "Share")) }
            },
        )
    }
    val tabRow: @Composable () -> Unit = {
        WatchTabs(tabs = tabs, selected = tab, commentCount = commentCount, onSelect = {
                pickedTab = it
                onSelectTab?.invoke(it)
            })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.page)
            .navigationBarsPadding(),
    ) {
        if (split) tabRow()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(bottom = 20.dp),
        ) {
            if (split) {
                Box(Modifier.padding(top = 10.dp)) { actions() }
            } else {
                WatchNoticeStrip(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
                Box(Modifier.padding(top = 8.dp)) { actions() }
                WatchNowHeading(
                    episode = episode,
                    isMovie = isMovie,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
                )
                WatchServerRows(
                    audioLabel = audioLabel,
                    qualityLabel = qualityLabel,
                    onQuality = onQuality,
                    onAudio = onAudio,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
                Spacer(Modifier.height(12.dp))
                tabRow()
            }
            Spacer(Modifier.height(10.dp))
            when (tab) {
                WATCH_TAB_EPISODES -> if (onPickEpisode != null) {
                    EpisodeSelectorPanel(
                        episode = episode,
                        totalEpisodes = total,
                        watchedThrough = watchedThrough,
                        positionFraction = positionFraction,
                        slides = slides,
                        fallbackArt = fallbackArt,
                        minutesLeft = minutesLeft,
                        anilistId = anilistId,
                        onPick = { picked ->
                            if (picked != episode) onPickEpisode.invoke(picked)
                        },
                        onToggleWatched = onToggleWatched,
                        fillerEpisodes = remember(anilistId) {
                            site.anikitty.app.data.filler.FillerCatalog.fillerSet(context, anilistId)
                        },
                        showNowPlaying = false,
                        layoutSwitcher = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                WATCH_TAB_COMMENTS -> CommentsSection(
                    anilistId = anilistId.toLong(),
                    episode = episode.takeIf { !isMovie },
                    accountStore = accountStore,
                    accountApi = accountApi,
                    accountSync = accountSync,
                    preferEpisodeScope = true,
                    showScopeChips = true,
                    quoteReplies = true,
                    onCount = { commentCount = it },
                    composerHost = composerHost,
                )
                else -> WatchInfoTab(
                    title = title,
                    episode = episode,
                    totalEpisodes = total,
                    isMovie = isMovie,
                    slides = slides,
                    fallbackArt = fallbackArt,
                    meta = meta,
                    malId = malId,
                    reminder = reminder,
                    onPickEpisode = onPickEpisode,
                    qualityLabel = qualityLabel,
                    audioLabel = audioLabel,
                    speedLabel = speedLabel,
                    onQuality = onQuality,
                    onAudio = onAudio,
                    onSubtitles = onSubtitles,
                    onSpeed = onSpeed,
                )
            }
        }
        if (tab == WATCH_TAB_COMMENTS) {
            CommentComposerSlot(composerHost, Modifier.fillMaxWidth().imePadding())
        }
    }
}

/** Sideways split: compact title under the dock in the left column. */
@Composable
internal fun WatchSplitTitle(
    title: String,
    episode: Int,
    totalEpisodes: Int,
    isMovie: Boolean,
    slides: List<EpisodeSlide>,
    malId: Int,
) {
    WatchTitleBlock(
        title = title,
        episode = episode,
        totalEpisodes = totalEpisodes,
        isMovie = isMovie,
        slides = slides,
        meta = rememberMalMeta(malId),
        minutesLeft = null,
        compact = true,
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp),
    )
}

@Composable
private fun rememberMalMeta(malId: Int): TenraiAnime? {
    val meta by produceState<TenraiAnime?>(null, malId) {
        if (malId <= 0) return@produceState
        value = runCatchingCancellable { TenraiAnimeStore.cached(malId) ?: TenraiAnimeStore.load(malId) }.getOrNull()
    }
    return meta
}

@Composable
private fun WatchTitleBlock(
    title: String,
    episode: Int,
    totalEpisodes: Int,
    isMovie: Boolean,
    slides: List<EpisodeSlide>,
    meta: TenraiAnime?,
    minutesLeft: Int?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val slide = slides.firstOrNull { it.number == episode }
    val episodeTitle = watchEpisodeTitle(slide?.title, episode, isMovie)
    val runtime = slide?.runtimeMinutes?.takeIf { it > 0 } ?: meta?.durationMinutes?.takeIf { it > 0 }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            episodeTitle ?: title,
            color = Color.White,
            fontSize = if (compact) 17.sp else 19.sp,
            lineHeight = if (compact) 21.sp else 24.sp,
            fontWeight = FontWeight(800),
            letterSpacing = (-0.5).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (episodeTitle != null) {
            Text(
                title,
                color = KittyMono.Silver,
                fontSize = 11.5.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Text(
            watchFactsLine(isMovie, episode, totalEpisodes, runtime, minutesLeft),
            color = KittyMono.Ash,
            fontSize = 11.sp,
            fontWeight = FontWeight(600),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        val malParts = malMetaParts(meta)
        if (meta?.score != null || malParts.isNotEmpty()) {
            Text(
                buildAnnotatedString {
                    meta?.score?.let { score ->
                        withStyle(SpanStyle(color = KittyGreen, fontWeight = FontWeight.Bold)) {
                            append("★ ${formatMalScore(score)}")
                        }
                        append("  ")
                    }
                    append(malParts.joinToString(" · "))
                },
                color = KittyMono.Ash,
                fontSize = 11.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/** Accent-tinted note under the video: what to do when a server will not play. */
@Composable
private fun WatchNoticeStrip(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyGreen.copy(alpha = 0.12f))
            .border(1.dp, KittyGreen.copy(alpha = 0.28f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Flag,
            contentDescription = null,
            tint = KittyGreen,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            "If this episode will not play, switch server below.",
            color = Color.White,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
    }
}

/** "You are watching Episode 2", centred, with the number in the accent. */
@Composable
private fun WatchNowHeading(episode: Int, isMovie: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            buildAnnotatedString {
                append("You are watching ")
                withStyle(SpanStyle(color = KittyGreen)) {
                    append(if (isMovie) "this movie" else "Episode $episode")
                }
            },
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight(700),
            textAlign = TextAlign.Center,
        )
        Text(
            "If the current server is not working, try another one below.",
            color = KittyMono.Silver,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** One row per audio: the playing server, or a switch to the other audio. */
@Composable
private fun WatchServerRows(
    audioLabel: String,
    qualityLabel: String,
    onQuality: (() -> Unit)?,
    onAudio: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val dubActive = audioLabel.equals("Dub", ignoreCase = true)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WatchServerRow(
            icon = Icons.Outlined.ClosedCaption,
            label = "SUB",
            active = !dubActive,
            buttonLabel = if (dubActive) "Switch to sub" else qualityLabel.ifBlank { "Auto" },
            onClick = if (dubActive) onAudio else onQuality,
        )
        WatchServerRow(
            icon = Icons.Outlined.Mic,
            label = "DUB",
            active = dubActive,
            buttonLabel = if (dubActive) qualityLabel.ifBlank { "Auto" } else "Switch to dub",
            onClick = if (dubActive) onQuality else onAudio,
        )
    }
}

@Composable
private fun WatchServerRow(
    icon: ImageVector,
    label: String,
    active: Boolean,
    buttonLabel: String,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = KittyMono.Silver,
            fontSize = 13.sp,
            fontWeight = FontWeight(700),
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
                .clip(shape)
                .then(
                    if (active) {
                        Modifier.background(KittyGreen)
                    } else {
                        Modifier.background(KittyMono.Coal).border(1.dp, KittyMono.Line, shape)
                    },
                )
                .then(if (onClick != null) Modifier.spacePress(onClick) else Modifier)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                buttonLabel,
                color = if (active) KittyMono.Black else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight(700),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The facts on the left, the episode actions as icons on the right. */
@Composable
private fun WatchActionRow(
    facts: String,
    watching: Int,
    title: String,
    episode: Int,
    anilistId: Int,
    isMovie: Boolean,
    watched: Boolean,
    reminder: ReminderToggle?,
    downloadLabel: String?,
    onDownload: (() -> Unit)?,
    onToggleWatched: ((Int) -> Unit)?,
    share: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (watching > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(KittyGreen),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        watchingCountLabel(watching),
                        color = KittyGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight(800),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "WATCHING",
                        color = KittyMono.Silver,
                        fontSize = 11.sp,
                        fontWeight = FontWeight(700),
                        letterSpacing = 1.sp,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(120.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(listOf(KittyGreen, Color.Transparent)),
                        ),
                )
                Spacer(Modifier.height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(KittyGreen),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    facts.uppercase(),
                    color = KittyMono.Silver,
                    fontSize = 11.sp,
                    fontWeight = FontWeight(700),
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onDownload != null && !isMovie) {
            WatchIconButton(Icons.Outlined.Download, downloadLabel ?: "Download", onDownload)
        }
        WatchIconButton(Icons.Outlined.Share, "Share", share)
        if (reminder != null) {
            WatchIconButton(
                icon = if (reminder.on) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                description = if (reminder.on) "Reminding" else "Remind",
                onClick = { reminder.toggle() },
                tint = if (reminder.on) KittyGreen else Color.White,
            )
        }
        if (onToggleWatched != null && !isMovie) {
            WatchIconButton(
                icon = if (watched) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                description = if (watched) "Watched" else "Mark watched",
                onClick = { onToggleWatched(episode) },
                tint = if (watched) KittyGreen else Color.White,
            )
        }
        if (anilistId > 0) {
            var stars by remember(anilistId, episode) {
                mutableIntStateOf(EpisodeRatings.get(context, anilistId, episode))
            }
            var open by remember { mutableStateOf(false) }
            Box {
                WatchIconButton(
                    icon = if (stars > 0) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    description = "Rate ${if (isMovie) title else "episode $episode"}",
                    onClick = { open = true },
                    tint = if (stars > 0) KittyGreen else Color.White,
                )
                DropdownMenu(
                    expanded = open,
                    onDismissRequest = { open = false },
                    containerColor = KittyMono.Coal,
                    border = androidx.compose.foundation.BorderStroke(1.dp, KittyMono.Line),
                ) {
                    Row(Modifier.padding(horizontal = 8.dp)) {
                        (1..5).forEach { n ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .spacePress {
                                        val next = if (stars == n) 0 else n
                                        EpisodeRatings.set(context, anilistId, episode, next)
                                        stars = next
                                        open = false
                                    }
                                    .semantics { contentDescription = "$n stars" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (n <= stars) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                    contentDescription = null,
                                    tint = if (n <= stars) KittyGreen else Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .spacePress(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun WatchTabs(
    tabs: List<String>,
    selected: String,
    commentCount: Int,
    onSelect: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 8.dp)) {
            tabs.forEach { key ->
                val on = key == selected
                Column(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .spacePress { onSelect(key) }
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        watchTabLabel(key, commentCount),
                        color = if (on) Color.White else KittyMono.Silver,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight(650),
                        modifier = Modifier.padding(vertical = 11.dp),
                    )
                    Box(
                        Modifier
                            .height(2.dp)
                            .width(if (on) 28.dp else 0.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(Color.White),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatchInfoTab(
    title: String,
    episode: Int,
    totalEpisodes: Int,
    isMovie: Boolean,
    slides: List<EpisodeSlide>,
    fallbackArt: String?,
    meta: TenraiAnime?,
    malId: Int,
    reminder: ReminderToggle?,
    onPickEpisode: ((Int) -> Unit)?,
    qualityLabel: String,
    audioLabel: String,
    speedLabel: String,
    onQuality: (() -> Unit)?,
    onAudio: (() -> Unit)?,
    onSubtitles: (() -> Unit)?,
    onSpeed: (() -> Unit)?,
) {
    val palette = LocalKittyPalette.current
    val slide = slides.firstOrNull { it.number == episode }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The show card: poster, name, and the facts that are really known.
        val cardShape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, cardShape)
                .padding(12.dp),
        ) {
            AsyncImage(
                model = meta?.coverUrl ?: fallbackArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(104.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(KittyMono.Graphite),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight(800),
                    letterSpacing = (-0.3).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    if (!isMovie && totalEpisodes > 1) {
                        WatchChip("$totalEpisodes eps")
                    }
                    meta?.status?.takeIf { it.isNotBlank() }?.let { WatchChip(it.uppercase()) }
                    meta?.score?.let { score ->
                        WatchChip("★ ${formatMalScore(score)}")
                    }
                }
                meta?.let { details ->
                    val line = listOfNotNull(
                        details.studios.firstOrNull()?.takeIf { it.isNotBlank() },
                        details.year?.toString(),
                    ).joinToString(" · ")
                    if (line.isNotEmpty()) {
                        Text(
                            line,
                            color = KittyMono.Silver,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        InfoLabel(if (isMovie) "SYNOPSIS" else "THIS EPISODE")
        Text(
            slide?.overview?.trim()?.takeIf { it.isNotEmpty() } ?: "No synopsis for this episode yet.",
            color = palette.text.copy(alpha = 0.9f),
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        slide?.airLabel?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = palette.muted, fontSize = 12.sp)
        }

        if (!isMovie && episode < totalEpisodes) {
            val next = slides.firstOrNull { it.number == episode + 1 }
            InfoLabel("UP NEXT")
            val shape = RoundedCornerShape(6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, shape)
                    .then(
                        if (onPickEpisode != null) Modifier.spacePress { onPickEpisode(episode + 1) } else Modifier,
                    )
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = next?.imageUrl ?: fallbackArt,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(96.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(KittyMono.Graphite),
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        "EP ${episode + 1} · " + (watchEpisodeTitle(next?.title, episode + 1, false) ?: "Episode ${episode + 1}"),
                        color = palette.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        next?.airLabel?.takeIf { it.isNotBlank() }
                            ?: next?.runtimeMinutes?.takeIf { it > 0 }?.let { "$it min" }
                            ?: "Play next",
                        color = KittyGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (onPickEpisode != null) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = "Play next episode",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (reminder != null) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .border(1.dp, KittyMono.Line, CircleShape)
                            .spacePress { reminder.toggle() }
                            .semantics {
                                contentDescription = if (reminder.on) "Reminder on" else "Remind me"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (reminder.on) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        val details = malDetailRows(meta)
        if (malId > 0 && (meta == null || details.isNotEmpty())) {
            InfoLabel("DETAILS")
            val shape = RoundedCornerShape(6.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, shape)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                if (meta == null) {
                    Text("Loading MAL details…", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 10.dp))
                }
                details.forEachIndexed { index, (label, value) ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text(label, color = palette.muted, fontSize = 13.sp, modifier = Modifier.width(96.dp))
                        Text(
                            value,
                            color = if (label == "MAL score") KittyGreen else palette.text,
                            fontWeight = if (label == "MAL score") FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        val genres = meta?.let { (it.genres + it.themes).distinct() }.orEmpty()
        if (genres.isNotEmpty()) {
            InfoLabel("GENRES")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                genres.forEach { WatchChip(label = it) }
            }
        }

        InfoLabel("PLAYBACK")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WatchChip(qualityLabel.ifBlank { "Auto" }, Icons.Outlined.Tune, onQuality)
            WatchChip(audioLabel, site.anikitty.app.ui.components.audioTrackIcon(audioLabel) ?: Icons.Outlined.Audiotrack, onAudio)
            WatchChip("Subtitles", Icons.Outlined.ClosedCaption, onSubtitles)
            WatchChip(speedLabel, Icons.Outlined.Speed, onSpeed)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun InfoLabel(text: String) {
    Text(
        text,
        color = LocalKittyPalette.current.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** Hairline pill; tappable when [onClick] is set. */
@Composable
private fun WatchChip(label: String, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.02f))
            .border(1.dp, KittyMono.Line, shape)
            .then(
                if (onClick != null) {
                    Modifier.defaultMinSize(minHeight = 48.dp).spacePress(onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            label,
            color = KittyMono.Silver,
            fontSize = 11.sp,
            fontWeight = FontWeight(600),
        )
    }
}

/** Outlined action pill under the watch title: #292929 hairline, white label, springs on press. */
@Composable
private fun WatchActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    description: String? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    // v3 action pill: a 32dp visual inside a 48dp touch row, 1dp #292929 edge,
    // 12sp Silver label — the same grammar as the title page's action row.
    Row(
        modifier = Modifier
            .height(48.dp)
            .spacePress(onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.03f))
                .border(1.dp, KittyMono.Line, shape)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(14.dp))
            Text(
                label,
                color = KittyMono.Silver,
                fontSize = 12.sp,
                fontWeight = FontWeight(650),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Tabs the watch page shows; a movie or a title without an episode list has no Episodes tab. */
internal fun watchTabs(hasEpisodes: Boolean): List<String> =
    if (hasEpisodes) listOf(WATCH_TAB_EPISODES, WATCH_TAB_COMMENTS, WATCH_TAB_INFO) else listOf(WATCH_TAB_COMMENTS, WATCH_TAB_INFO)

internal fun watchTabLabel(tab: String, commentCount: Int): String = when (tab) {
    WATCH_TAB_EPISODES -> "Episodes"
    WATCH_TAB_COMMENTS -> if (commentCount > 0) "Comments $commentCount" else "Comments"
    else -> "Info"
}

/** A real episode title, or null when the source only has "Episode 8". */
internal fun watchEpisodeTitle(raw: String?, episode: Int, isMovie: Boolean): String? {
    if (isMovie) return null
    val t = raw?.trim().orEmpty()
    if (t.isEmpty()) return null
    if (t.equals("Episode $episode", ignoreCase = true) || t.equals("EP $episode", ignoreCase = true)) return null
    return t
}

/** "37", "2.1K", "1.2M" — the live viewer count, kept short. */
internal fun watchingCountLabel(count: Int): String = when {
    count < 1_000 -> count.toString()
    count < 1_000_000 -> {
        val thousands = count / 1_000.0
        if (thousands >= 100) "${thousands.toInt()}K" else "${"%.1f".format(java.util.Locale.US, thousands).trimEnd('0').trimEnd('.')}K"
    }
    else -> "${"%.1f".format(java.util.Locale.US, count / 1_000_000.0).trimEnd('0').trimEnd('.')}M"
}

/** "EP 8 of 24 · 24m". Season is never guessed: AniList entries are per season. */
internal fun watchFactsLine(isMovie: Boolean, episode: Int, totalEpisodes: Int, runtimeMinutes: Int?, minutesLeft: Int?): String =
    listOfNotNull(
        when {
            isMovie -> "Movie"
            totalEpisodes > 1 -> "EP $episode of $totalEpisodes"
            else -> "EP $episode"
        },
        runtimeMinutes?.takeIf { it > 0 }?.let { "${it}m" },
        minutesLeft?.takeIf { it >= 0 }?.let { "${it}m left" },
    ).joinToString(" · ")

/** "MAL · Studio · Fall 2024" after the green score. */
internal fun malMetaParts(meta: TenraiAnime?): List<String> {
    if (meta == null) return emptyList()
    return listOfNotNull(
        "MAL",
        meta.studios.firstOrNull()?.takeIf { it.isNotBlank() },
        malSeasonLabel(meta.season, meta.year),
    )
}

internal fun malSeasonLabel(season: String?, year: Int?): String? {
    val s = season?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()?.replaceFirstChar { it.uppercase() }
    return when {
        s != null && year != null -> "$s $year"
        year != null -> "$year"
        else -> s
    }
}

internal fun formatMalScore(score: Double): String = String.format(java.util.Locale.US, "%.2f", score).trimEnd('0').trimEnd('.')

/** Rows for the Info tab's DETAILS card, only those MAL has. */
internal fun malDetailRows(meta: TenraiAnime?): List<Pair<String, String>> {
    if (meta == null) return emptyList()
    return listOfNotNull(
        meta.score?.let { score ->
            "MAL score" to (formatMalScore(score) + (meta.rank?.let { "  ·  #$it" } ?: ""))
        },
        meta.studios.takeIf { it.isNotEmpty() }?.let { "Studio" to it.joinToString(", ") },
        malSeasonLabel(meta.season, meta.year)?.let { "Season" to it },
        meta.source?.takeIf { it.isNotBlank() }?.let { "Source" to it },
        meta.status?.takeIf { it.isNotBlank() }?.let { "Status" to it },
    )
}

/** Speed for the playback chip: "1×", "1.25×". */
internal fun watchSpeedLabel(speed: Float): String {
    val text = String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    return "$text×"
}
