// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import site.anikitty.app.ui.icons.FluentuiSystemIconsCalendarClockOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvOutline
import androidx.compose.ui.graphics.vector.ImageVector
import site.anikitty.app.ui.icons.FluentuiSystemIconsAlertOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowSync
import site.anikitty.app.ui.icons.FluentuiSystemIconsSearchSparkleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.episodeCountLabel
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.data.watchedAgo
import site.anikitty.app.ui.components.HeroBanner
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.components.stageArrive
import site.anikitty.app.ui.components.stageFrosted
import site.anikitty.app.ui.components.StageSlider
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.PrismMark
import site.anikitty.app.ui.components.sharedPoster
import androidx.compose.ui.platform.LocalView
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail

private val Hairline = Color.White.copy(alpha = 0.14f)

@Composable
internal fun HomeBar(
    onRefresh: () -> Unit,
    refreshBusy: Boolean,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit,
    avatarUrl: String?,
    onShuffle: (() -> Unit)? = null,
    onOpenNotifications: () -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val ink = palette.text
    val homeAdaptive = LocalHomeAdaptive.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = homeAdaptive.gutter, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Brand is the hero; "Tonight" is the supporting beat.
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            PrismMark(
                modifier = Modifier.size(26.dp),
                glow = false,
                contentDescription = null,
            )
            Spacer(Modifier.size(8.dp))
            Column(modifier = Modifier.weight(1f)) {
            Text(
                "ANIFUSE",
                color = ink,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val today = remember {
                java.time.LocalDate.now()
                    .format(
                        java.time.format.DateTimeFormatter
                            .ofPattern("EEE d MMM")
                            .withLocale(java.util.Locale.getDefault()),
                    )
                    .uppercase(java.util.Locale.getDefault())
            }
            Text(
                "TONIGHT · $today",
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
            }
        }
        // Brand + SpaceHeaderChrome cluster — same floating grammar as Search / Title / Settings.
        SpaceHeaderChrome {
            SpaceChromeIcon(onClick = onOpenSearch, size = 40.dp) {
                Icon(
                    FluentuiSystemIconsSearchSparkleOutline,
                    contentDescription = "Search",
                    tint = ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            SpaceChromeIcon(onClick = onOpenNotifications, size = 40.dp) {
                Icon(
                    FluentuiSystemIconsAlertOutline,
                    contentDescription = "Notifications",
                    tint = ink,
                    modifier = Modifier.size(20.dp),
                )
            }
            SpaceChromeIcon(onClick = onRefresh, size = 40.dp) {
                if (refreshBusy) {
                    site.anikitty.app.ui.components.KittyFace(
                        modifier = Modifier.size(16.dp),
                        waving = true,
                        contentDescription = "Refreshing",
                    )
                } else {
                    Icon(
                        FluentuiSystemIconsArrowSync,
                        contentDescription = "Refresh",
                        tint = ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            ProfileMark(
                imageUrl = avatarUrl,
                size = 30.dp,
                modifier = Modifier.padding(start = 2.dp, end = 2.dp).spacePress(onOpenAccount),
            )
        }
    }
}

/**
 * Two compact doors under the shelf chips: Upcoming has its own page now,
 * and Schedule stays one tap from Home.
 */
@Composable
internal fun HomeQuickLinks(
    onOpenUpcoming: () -> Unit,
    onOpenSchedule: () -> Unit,
    upcomingCount: Int = 0,
    airingCount: Int = 0,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        HomeQuickLink(
            icon = FluentuiSystemIconsCalendarClockOutline,
            label = "Upcoming",
            detail = if (upcomingCount > 0) {
                "$upcomingCount announced"
            } else {
                "Not aired yet"
            },
            onClick = onOpenUpcoming,
            modifier = Modifier.weight(1f),
        )
        HomeQuickLink(
            icon = FluentuiSystemIconsMoviesAndTvOutline,
            label = "Schedule",
            detail = if (airingCount > 0) {
                "$airingCount airing today"
            } else {
                "Airing this week"
            },
            onClick = onOpenSchedule,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HomeQuickLink(
    icon: ImageVector,
    label: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.button)
    Row(
        modifier = modifier
            .clip(shape)
            .background(palette.surface.copy(alpha = 0.55f))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f),
                        androidx.compose.ui.graphics.Color.Transparent,
                    ),
                ),
            )
            .border(0.8.dp, palette.hairline, shape)
            .spacePress(onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.text.copy(alpha = 0.08f))
                .border(0.6.dp, palette.text.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = palette.text,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                letterSpacing = (-0.1).sp,
            )
            Text(
                text = detail,
                color = palette.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.faint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun HomeFeatured(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    onWatch: (AnimeSummary) -> Unit,
    onAdd: (AnimeSummary) -> Unit,
    savedIds: Set<Int> = emptySet(),
    resumeById: Map<Int, Int> = emptyMap(),
    logos: Map<Int, String> = emptyMap(),
    inset: Boolean = true,
    onViewAll: (() -> Unit)? = null,
    heading: String = "Today released",
) {
    val pages = items.take(8)
    if (pages.isEmpty()) return
    val context = LocalContext.current
    val homeAdaptive = LocalHomeAdaptive.current
    val compact = homeAdaptive.maxWidth < 600.dp
    val heroAutoplay = context.getSharedPreferences("anikitty_home", android.content.Context.MODE_PRIVATE)
        .getBoolean(HomeLayoutStore.KEY_HERO_AUTOPLAY, true)
    val stageShape = RoundedCornerShape(if (inset) 28.dp else 0.dp)
    val heroHeight = if (inset) homeAdaptive.heroHeight + 22.dp else homeAdaptive.heroHeight
    StageSlider(
        pageCount = pages.size,
        autoAdvanceMillis = if (heroAutoplay) 4_000L else 0L,
        showIndex = false,
        indexInset = if (compact) 104.dp else 118.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (inset) homeAdaptive.gutter else 0.dp,
                top = if (inset) 8.dp else 0.dp,
                end = if (inset) homeAdaptive.gutter else 0.dp,
            )
            .height(heroHeight)
            .clip(stageShape),
    ) { page ->
        val anime = pages[page]
        val saved = anime.id in savedIds
        val resumeEp = resumeById[anime.id]?.takeIf { it > 0 }
        val logo = logos[anime.id]
        Box(modifier = Modifier.fillMaxSize().spacePress { onWatch(anime) }) {
            HeroBanner(
                anilistId = anime.id,
                bannerUrl = anime.bannerImageUrl,
                coverUrl = anime.coverImageUrl,
                contentDescription = null,
                title = anime.title,
                year = anime.seasonYear,
                movie = anime.format.equals("MOVIE", true),
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (compact) 0.22f else 0.36f),
                            0.28f to Color.Transparent,
                            0.58f to Color.Black.copy(alpha = 0.18f),
                            0.78f to Color.Black.copy(alpha = 0.62f),
                            1f to Color(0xFF05070B),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        bottom = if (compact) 18.dp else 24.dp,
                    ),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        heading.uppercase(),
                        color = Color.White.copy(alpha = 0.62f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        modifier = Modifier.weight(1f),
                    )
                    val score = anime.averageScore?.takeIf { it > 0 }
                    if (score != null) {
                        HeroPill("★ %.1f".format(java.util.Locale.US, score / 10.0))
                    }
                    mediaFormatLabel(anime.format)?.let { HeroPill(it) }
                    anime.seasonYear?.let { HeroPill(it.toString()) }
                }
                if (!logo.isNullOrBlank()) {
                    AsyncImage(
                        model = logo,
                        contentDescription = anime.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .padding(top = if (compact) 4.dp else 6.dp)
                            .height(if (compact) 42.dp else 54.dp)
                            .fillMaxWidth(0.82f),
                    )
                } else {
                    Text(
                        anime.title,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = if (compact) 28.sp else 34.sp,
                        lineHeight = if (compact) 31.sp else 37.sp,
                        letterSpacing = (-0.8).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                val episodeCount = anime.episodes?.takeIf { it > 0 }
                val genres = if (compact) emptyList() else anime.genres.take(2)
                if (episodeCount != null || genres.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        episodeCount?.let { HeroPill("$it Episodes") }
                        genres.forEach { genre -> HeroPill(genre) }
                    }
                }
                val synopsis = plainSynopsis(anime.description)
                if (!synopsis.isNullOrBlank()) {
                    Text(
                        synopsis,
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = if (compact) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .spacePress { onWatch(anime) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (resumeEp != null) "Continue E$resumeEp" else "Watch Now",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .border(
                                0.8.dp,
                                Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(999.dp),
                            )
                            .spacePress { onOpen(anime) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Details",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .spacePress { onAdd(anime) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (saved) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (saved) "On Watchlist" else "Add to Watchlist",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Episode / season line on Animo-style hero cards. */
private fun heroCardMeta(anime: AnimeSummary): String {
    val ep = anime.nextAiring?.episode?.takeIf { it > 0 }?.let { "Ep $it" }
        ?: anime.episodes?.takeIf { it > 0 }?.let { "$it eps" }
    val format = anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) }
    val year = anime.seasonYear?.toString()
    val score = anime.averageScore?.takeIf { it > 0 }?.let { "★ $it" }
    return listOfNotNull(format, ep, year, score).joinToString(" · ").ifBlank { heroMeta(anime) }
}

@Composable
private fun HeroPill(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.92f),
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.38f))
            .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

/** Instagram-style circular reels strip — monochrome ring, colour in the art. */
@Composable
internal fun HomeTrendingReels(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    onViewAll: (() -> Unit)? = null,
) {
    if (items.isEmpty()) return
    val palette = LocalKittyPalette.current
    val ring = listOf(items.take(12)).first()
    Column(modifier = Modifier.fillMaxWidth().padding(top = KittySpace.md)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Trending reels",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.weight(1f),
            )
            if (onViewAll != null) {
                Text(
                    "View all",
                    color = palette.text.copy(alpha = 0.72f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .spacePress(onViewAll)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(ring, key = { it.id }) { anime ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(78.dp)
                        .spacePress { onOpen(anime) },
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .kittyFloatingChrome(shape = CircleShape, elevation = 12.dp)
                            .border(1.5.dp, Color.White.copy(alpha = 0.88f), CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        KittyImage(
                            url = anime.coverImageUrl,
                            contentDescription = null,
                            widthPx = 220,
                            heightPx = 220,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        anime.title,
                        color = palette.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Small caps line on the hero, like the reference badge. */
private fun heroBadge(anime: AnimeSummary): String {
    val format = anime.format?.takeIf { it.isNotBlank() }?.let { raw ->
        when (raw.uppercase()) {
            "TV_SHORT" -> "TV SHORT"
            "ONA" -> "ONA"
            else -> raw.uppercase()
        }
    }
    val state = when {
        anime.status.equals("RELEASING", ignoreCase = true) -> "ONGOING"
        anime.status.equals("FINISHED", ignoreCase = true) -> "FINISHED"
        else -> null
    }
    return listOfNotNull("SPOTLIGHT", format, state).joinToString(" \u2022 ")
}

private val synopsisBreak = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val synopsisTags = Regex("<[^>]+>")
private val synopsisSpace = Regex("\\s+")

/** Short plain-text blurb for hero cards. AniList descriptions arrive as HTML. */
internal fun plainSynopsis(raw: String?): String? {
    val text = raw
        ?.replace(synopsisBreak, " ")
        ?.replace(synopsisTags, " ")
        ?.replace("&quot;", "\"")
        ?.replace("&#039;", "'")
        ?.replace("&apos;", "'")
        ?.replace("&amp;", "&")
        ?.replace("&lt;", "<")
        ?.replace("&gt;", ">")
        ?.replace(synopsisSpace, " ")
        ?.trim()
    return text?.takeIf { it.isNotEmpty() }
}

/** Year, episode count and two genres, dot separated, like the reference. */
private fun heroMeta(anime: AnimeSummary): String {
    val episodes = anime.episodes?.takeIf { it > 0 }?.let { "$it Eps" }
    val year = anime.seasonYear?.toString()
    return listOfNotNull(year, episodes)
        .plus(anime.genres.take(2))
        .joinToString(" \u2022 ")
}

@Composable
internal fun HomeBlock(
    title: String,
    subtitle: String? = null,
    note: String? = null,
    onMore: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(top = KittySpace.lg)) {
        KittySectionHeading(
            title = title,
            subtitle = subtitle,
            note = note,
            onMore = onMore,
            mark = false,
            moreBesideSubtitle = true,
        )
        Spacer(modifier = Modifier.height(KittySpace.sm))
        content()
    }
}

internal fun posterColumns(maxWidth: androidx.compose.ui.unit.Dp): Int = when {
    maxWidth >= 1000.dp -> 6
    maxWidth >= 840.dp -> 5
    maxWidth >= 600.dp -> 4
    else -> 2
}

@Composable
internal fun HomePosterLine(
    row: List<AnimeSummary>,
    columns: Int,
    onOpen: (AnimeSummary) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        row.forEach { anime ->
            HomePosterCell(
                anime = anime,
                onOpen = onOpen,
                modifier = Modifier.weight(1f),
            )
        }
        repeat(columns - row.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/** @deprecated Prefer [HomePosterRow] — Home never stacks posters into a grid. */
@Composable
internal fun HomePosterGrid(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
) {
    HomePosterRow(items = items, onOpen = onOpen)
}

@Composable
internal fun HomePosterRow(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    captions: Map<Int, String> = emptyMap(),
    subById: Map<Int, Int> = emptyMap(),
    dubById: Map<Int, Int> = emptyMap(),
    releasedById: Map<Int, Int> = emptyMap(),
) {
    val open by rememberUpdatedState(onOpen)
    val homeAdaptive = LocalHomeAdaptive.current
    val showCounts = subById.isNotEmpty() || dubById.isNotEmpty() || releasedById.isNotEmpty()
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.id }, contentType = { "poster" }) { anime ->
            val openAnime = remember(anime.id) { { clicked: AnimeSummary -> open(clicked) } }
            if (showCounts) {
                HomeSeasonalPoster(
                    anime = anime,
                    subCount = seasonalSubCount(
                        animeId = anime.id,
                        nextAiringEpisode = anime.nextAiring?.episode,
                        totalEpisodes = anime.episodes,
                        status = anime.status,
                        latestSub = subById[anime.id],
                        released = releasedById[anime.id],
                    ),
                    dubCount = seasonalDubCount(dubById[anime.id]),
                    onOpen = openAnime,
                )
            } else {
                HomePosterCell(
                    anime = anime,
                    onOpen = openAnime,
                    caption = captions[anime.id],
                    modifier = Modifier.width(homeAdaptive.posterWidth),
                )
            }
        }
    }
}

/** Monochrome glass ink — artwork carries color; Sub/Dub stay AniFuse B/W. */
private val SeasonalDubInk = Color.White.copy(alpha = 0.78f)

/**
 * Flagship Seasonal rail: season pills + horizontal poster scroller with
 * SUB / DUB episode counts (and total eps) under each cover — not a poster grid.
 */
@Composable
internal fun HomeSeasonalSection(
    seasons: List<HomeSeasonPick>,
    selected: HomeSeasonPick,
    onSelectSeason: (HomeSeasonPick) -> Unit,
    items: List<AnimeSummary>,
    subById: Map<Int, Int>,
    dubById: Map<Int, Int>,
    releasedById: Map<Int, Int> = emptyMap(),
    loading: Boolean = false,
    onOpen: (AnimeSummary) -> Unit,
    onMore: (() -> Unit)? = null,
) {
    if (seasons.isEmpty()) return
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.padding(top = KittySpace.lg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Seasonal",
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(12.dp))
            LazyRow(
                modifier = Modifier
                    .weight(1f)
                    .stageFrosted(RoundedCornerShape(999.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(seasons, key = { "${it.season}:${it.year}" }) { pick ->
                    val active = pick == selected
                    Text(
                        pick.label(),
                        color = if (active) Color.Black else Color.White.copy(alpha = 0.72f),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = if (active) 0.1.sp else 0.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) Color.White else Color.Transparent)
                            .then(
                                if (active) {
                                    Modifier.border(
                                        0.5.dp,
                                        Color.White.copy(alpha = 0.55f),
                                        RoundedCornerShape(999.dp),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .spacePress {
                                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                                onSelectSeason(pick)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (onMore != null) {
                Text(
                    "See all",
                    color = palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .spacePress {
                            KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                            onMore()
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
            SeasonalScrollDisc(
                enabled = listState.canScrollBackward,
                left = true,
                onClick = {
                    scope.launch {
                        val target = (listState.firstVisibleItemIndex - 2).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                },
            )
            Spacer(modifier = Modifier.width(4.dp))
            SeasonalScrollDisc(
                enabled = listState.canScrollForward,
                left = false,
                onClick = {
                    scope.launch {
                        val target = (listState.firstVisibleItemIndex + 2)
                            .coerceAtMost((items.size - 1).coerceAtLeast(0))
                        listState.animateScrollToItem(target)
                    }
                },
            )
        }
        Spacer(modifier = Modifier.height(KittySpace.sm))
        when {
            loading && items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = palette.text,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            items.isEmpty() -> {
                Text(
                    "No titles for ${selected.label()} yet.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            else -> {
                val open by rememberUpdatedState(onOpen)
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items, key = { it.id }, contentType = { "seasonal" }) { anime ->
                        HomeSeasonalPoster(
                            anime = anime,
                            subCount = seasonalSubCount(
                                animeId = anime.id,
                                nextAiringEpisode = anime.nextAiring?.episode,
                                totalEpisodes = anime.episodes,
                                status = anime.status,
                                latestSub = subById[anime.id],
                                released = releasedById[anime.id],
                            ),
                            dubCount = seasonalDubCount(dubById[anime.id]),
                            onOpen = open,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonalScrollDisc(
    enabled: Boolean,
    left: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .stageFrosted(CircleShape)
            .then(
                if (enabled) {
                    Modifier.spacePress {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        onClick()
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (left) Icons.AutoMirrored.Rounded.KeyboardArrowLeft
            else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = if (left) "Scroll left" else "Scroll right",
            tint = if (enabled) palette.text else palette.faint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun HomeSeasonalPoster(
    anime: AnimeSummary,
    subCount: Int?,
    dubCount: Int?,
    onOpen: (AnimeSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    val homeAdaptive = LocalHomeAdaptive.current
    Column(
        modifier = Modifier
            .width(homeAdaptive.posterWidth)
            .spacePress {
                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                onOpen(anime)
            },
    ) {
        KittyImage(
            url = anime.coverImageUrl,
            contentDescription = null,
            widthPx = 360,
            heightPx = 540,
            modifier = Modifier
                .sharedPoster(anime.id)
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .kittyFloatingChrome(shape = RoundedCornerShape(14.dp), elevation = 12.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (subCount != null && subCount > 0) {
                SeasonalAudioPill(label = "SUB $subCount", emphasized = true)
            }
            if (dubCount != null && dubCount > 0) {
                SeasonalAudioPill(label = "DUB $dubCount", emphasized = false)
            }
            val total = anime.episodes?.takeIf { it > 0 }
            if (total != null) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    episodeCountLabel(total),
                    color = palette.faint,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
        Text(
            anime.title,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SeasonalAudioPill(label: String, emphasized: Boolean) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (emphasized) Color.Black else SeasonalDubInk,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(if (emphasized) Color.White else Color.White.copy(alpha = 0.10f))
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (emphasized) 0.9f else 0.22f),
                shape,
            )
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun HomePosterCell(
    anime: AnimeSummary,
    onOpen: (AnimeSummary) -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    val palette = LocalKittyPalette.current
    val view = androidx.compose.ui.platform.LocalView.current
    Column(
        modifier = modifier.spacePress {
            KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
            onOpen(anime)
        },
    ) {
        Box {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier
                    .sharedPoster(anime.id)
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .kittyFloatingChrome(shape = RoundedCornerShape(16.dp), elevation = 12.dp),
            )
            val score = anime.averageScore?.takeIf { it > 0 }
            if (score != null) {
                Text(
                    "★ %.1f".format(java.util.Locale.US, score / 10.0),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            anime.title,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        val meta = caption ?: listOfNotNull(
            anime.airedLabel(),
            anime.format?.takeIf { it.isNotBlank() }?.let(::mediaFormatLabel),
        ).joinToString(" · ")
        if (meta.isNotEmpty() || anime.status.equals("RELEASING", true)) {
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        color = palette.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (anime.status.equals("RELEASING", true)) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(5.dp)
                            .clip(CircleShape)
                            .background(palette.text),
                    )
                }
            }
        }
    }
}

internal data class HomeContinueCard(
    val id: Int,
    val title: String,
    val imageUrl: String?,
    val label: String,
    val progress: Float,
    val onClick: () -> Unit,
)

@Composable
internal fun HomeContinueRow(cards: List<HomeContinueCard>) {
    if (cards.isEmpty()) return
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        items(cards, key = { it.id }, contentType = { "still" }) { card ->
            Column(
                modifier = Modifier
                    .width(248.dp)
                    .animateItem()
                    .spacePress {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        card.onClick()
                    },
            ) {
                ContinueArt(card)
                Text(
                    card.label,
                    color = palette.muted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = KittySpace.sm),
                )
            }
        }
    }
}

@Composable
private fun ContinueArt(card: HomeContinueCard) {
    val shape = RoundedCornerShape(KittyRadius.md)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .kittyFloatingChrome(shape = shape, elevation = 18.dp),
    ) {
        KittyImage(
            url = card.imageUrl,
            contentDescription = null,
            widthPx = 640,
            heightPx = 360,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize().sharedPoster(card.id),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.78f),
                    ),
                ),
        )
        // Parent row owns the press; this mark is chrome only.
        SpaceChromeIcon(
            onClick = {},
            modifier = Modifier.align(Alignment.Center),
            selected = true,
            size = 52.dp,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(26.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                    ),
                )
                .padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
        ) {
            Text(
                card.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (card.progress > 0f) {
            StageProgressBar(
                fraction = continueRailProgress(card.progress),
                barHeight = 3.5.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(),
            )
        }
    }
}

/** Clamp continue-row progress for the glass rail. */
internal fun continueRailProgress(progress: Float): Float = progress.coerceIn(0f, 1f)

internal data class HomeAiringCard(
    val key: String,
    val title: String,
    val imageUrl: String?,
    val whenLabel: String,
    val episodeLabel: String,
    val onClick: () -> Unit,
)

@Composable
internal fun HomeAiringRow(cards: List<HomeAiringCard>) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        cards.forEach { card ->
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .spacePress(card.onClick)
                    .kittyGlassRail(shape = shape, elevation = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KittyImage(
                    url = card.imageUrl,
                    contentDescription = null,
                    widthPx = 140,
                    heightPx = 200,
                    modifier = Modifier
                        .width(56.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                ) {
                    Text(
                        card.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${card.whenLabel}  ·  ${card.episodeLabel}",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeGenreRow(
    names: List<String>,
    onOpen: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(names, key = { it }, contentType = { "genre" }) { name ->
            Text(
                name,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 6.dp)
                    .spacePress { onOpen(name) }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
internal fun HomeRankRow(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
) {
    val shown = items.take(10)
    if (shown.isEmpty()) return
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(shown.size, key = { shown[it].id }, contentType = { "rank" }) { index ->
            val anime = shown[index]
            Column(
                modifier = Modifier
                    .width(homeAdaptive.railPosterWidth)
                    .spacePress { onOpen(anime) },
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    KittyImage(
                        url = anime.coverImageUrl,
                        contentDescription = null,
                        widthPx = 360,
                        heightPx = 540,
                        modifier = Modifier
                            .padding(start = 20.dp)
                            .sharedPoster(anime.id)
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .kittyFloatingChrome(shape = RoundedCornerShape(8.dp), elevation = 10.dp),
                    )
                    Text(
                        "${index + 1}",
                        color = palette.text,
                        fontWeight = FontWeight.Black,
                        fontSize = 48.sp,
                        letterSpacing = (-2.0).sp,
                        style = TextStyle(
                            shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 10f),
                        ),
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                }
                Text(
                    anime.title,
                    color = palette.text,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 20.dp, top = 6.dp),
                )
            }
        }
    }
}

private val LiveGreen = Color.White

@Composable
internal fun HomeLatestEpisodes(
    slots: List<AiringSlot>,
    onOpen: (AiringSlot) -> Unit,
    inset: Boolean = true,
    /** When set, Sub / Dub switches between true scrape-site lists. */
    dubSlots: List<AiringSlot> = emptyList(),
    onSeeAll: (() -> Unit)? = null,
    loading: Boolean = false,
    failed: Boolean = false,
    onRetry: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("anikitty_watch", android.content.Context.MODE_PRIVATE)
    }
    var audioPref by remember {
        mutableStateOf(prefs.getString("audio", "sub")?.takeIf { it == "dub" } ?: "sub")
    }
    var showAll by remember { mutableStateOf(false) }
    val audio = when {
        showAll -> "all"
        audioPref == "dub" && dubSlots.isEmpty() -> "sub"
        else -> audioPref
    }
    val active = when (audio) {
        "dub" -> dubSlots
        "all" -> mergeLatest(slots, dubSlots)
        else -> slots
    }
    if (slots.isEmpty() && dubSlots.isEmpty() && !loading && !failed) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (inset) 16.dp else 0.dp)
            .padding(top = 22.dp)
            .stageArrive(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Latest Episodes",
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onSeeAll != null) {
                Text(
                    "See all",
                    color = palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .spacePress(onSeeAll)
                        .padding(vertical = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .stageFrosted(RoundedCornerShape(999.dp))
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeAudioChip(label = "All", selected = audio == "all") {
                    showAll = true
                }
                HomeAudioChip(label = "Sub", selected = audio == "sub") {
                    showAll = false
                    audioPref = "sub"
                    prefs.edit().putString("audio", "sub").apply()
                }
                HomeAudioChip(
                    label = "Dub",
                    selected = audio == "dub",
                    enabled = dubSlots.isNotEmpty(),
                ) {
                    showAll = false
                    audioPref = "dub"
                    prefs.edit().putString("audio", "dub").apply()
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (loading && active.isEmpty()) {
            Text(
                "Checking what just aired…",
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else if (failed && active.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                Text(
                    "Couldn't load the latest episodes.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onRetry != null) {
                    Text(
                        "Retry",
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .spacePress(onRetry)
                            .padding(vertical = 6.dp),
                    )
                }
            }
        } else if (active.isEmpty()) {
            Text(
                if (audio == "dub") "No dubbed episodes yet."
                else "No recent episodes yet.",
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            LazyRow(
                contentPadding = if (inset) PaddingValues(0.dp) else PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(active, key = { "${it.anime.id}:${it.episode}:${audio}" }, contentType = { "latest" }) { slot ->
                    HomeLatestCell(
                        slot = slot.forAudio(audio),
                        audio = audio,
                        onOpen = onOpen,
                        modifier = Modifier.width(156.dp),
                    )
                }
            }
        }
    }
}

private fun mergeLatest(sub: List<AiringSlot>, dub: List<AiringSlot>): List<AiringSlot> {
    val byId = LinkedHashMap<Int, AiringSlot>()
    (sub + dub).forEach { slot ->
        val current = byId[slot.anime.id]
        if (current == null || slot.episode > current.episode) byId[slot.anime.id] = slot
    }
    return byId.values.sortedByDescending { it.airingAtEpochSec }
}

private fun AiringSlot.forAudio(audio: String): AiringSlot {
    val dub = audio.equals("dub", ignoreCase = true)
    val preferred = if (dub) dubEpisodes else subEpisodes
    return if (preferred != null && preferred > 0 && preferred != episode) {
        copy(episode = preferred)
    } else {
        this
    }
}

@Composable
private fun HomeAudioChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Text(
        label,
        color = when {
            selected -> Color.Black
            enabled -> Color.White.copy(alpha = 0.78f)
            else -> palette.faint
        },
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 12.sp,
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun LatestOverlayChip(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun HomePagerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) palette.text else palette.faint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun HomeLatestCell(
    slot: AiringSlot,
    onOpen: (AiringSlot) -> Unit,
    modifier: Modifier = Modifier,
    audio: String = "sub",
) {
    val palette = LocalKittyPalette.current
    val anime = slot.anime
    val ago = watchedAgo(slot.airingAtEpochSec * 1000L)
    val dub = audio.equals("dub", true)
    val subCount = slot.subEpisodes?.takeIf { it > 0 } ?: slot.episode.takeIf { !dub && it > 0 }
    val dubCount = slot.dubEpisodes?.takeIf { it > 0 } ?: slot.episode.takeIf { dub && it > 0 }
    val score = anime.averageScore?.takeIf { it > 0 }
    val format = anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) }
    val runtime = anime.durationMinutes?.takeIf { it > 0 }?.let { "${it}m" }
    val meta = listOfNotNull(format, runtime).joinToString(" · ")
    val total = anime.episodes?.takeIf { it > 0 }
    Column(
        modifier = modifier
            .spacePress { onOpen(slot) }
            .semantics {
                contentDescription = latestEpisodeDescription(anime.title, slot.episode, dub, ago)
            },
    ) {
        val posterShape = RoundedCornerShape(14.dp)
        Box(modifier = Modifier.fillMaxWidth()) {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .kittyFloatingChrome(shape = posterShape, elevation = 12.dp)
                    .sharedPoster(anime.id),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(posterShape),
            ) {
            if (score != null) {
                LatestOverlayChip(
                    label = "★ %.1f".format(java.util.Locale.US, score / 10.0),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                )
            }
            LatestOverlayChip(
                label = "EP ${slot.episode}",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .drawBehind {
                        drawLine(
                            color = Color.White.copy(alpha = 0.16f),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "S ${subCount ?: "–"}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text("·", color = Color.White.copy(alpha = 0.45f), fontSize = 10.sp)
                Text(
                    "D ${dubCount ?: "–"}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (total != null) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        "$total",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            }
        }
        Text(
            anime.title,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp).clearAndSetSemantics { },
        )
        if (meta.isNotBlank() || ago.isNotBlank()) {
            Text(
                listOf(meta, ago).filter { it.isNotBlank() }.joinToString(" · "),
                color = palette.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics { },
            )
        }
    }
}

internal data class HomeRailEntry(
    val id: Int,
    val title: String,
    val imageUrl: String?,
    val meta: String,
    val live: Boolean,
    val onClick: () -> Unit,
)

@Composable
internal fun HomeRail(
    title: String,
    entries: List<HomeRailEntry>,
    inset: Boolean = true,
) {
    if (entries.isEmpty()) return
    val palette = LocalKittyPalette.current
    var expanded by rememberSaveable(title) { mutableStateOf(true) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .padding(horizontal = if (inset) 16.dp else 0.dp)
            .padding(top = if (inset) 18.dp else 0.dp)
            .fillMaxWidth()
            .kittyFloatingChrome(shape = shape, elevation = 10.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .spacePress { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title.uppercase(),
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = palette.muted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(entries, key = { it.id }, contentType = { "rail" }) { entry ->
                    HomeRailPoster(entry)
                }
            }
        }
    }
}

@Composable
private fun HomeRailPoster(entry: HomeRailEntry) {
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    val homeAdaptive = LocalHomeAdaptive.current
    Column(
        modifier = Modifier
            .width(homeAdaptive.railPosterWidth)
            .spacePress {
                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                entry.onClick()
            },
    ) {
        Box {
            KittyImage(
                url = entry.imageUrl,
                contentDescription = null,
                widthPx = 280,
                heightPx = 420,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .kittyFloatingChrome(shape = RoundedCornerShape(14.dp), elevation = 12.dp)
                    .sharedPoster(entry.id),
            )
            if (entry.live) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LiveGreen),
                )
            }
        }
        if (entry.meta.isNotEmpty()) {
            Text(
                entry.meta,
                color = palette.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Text(
            entry.title,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
internal fun HomeMiruroStage(
    hero: List<AnimeSummary>,
    showHero: Boolean,
    latest: List<AiringSlot>,
    showLatest: Boolean,
    airing: List<HomeRailEntry>,
    showAiring: Boolean,
    upcoming: List<HomeRailEntry>,
    showUpcoming: Boolean,
    logos: Map<Int, String>,
    savedIds: Set<Int>,
    resumeById: Map<Int, Int> = emptyMap(),
    onOpen: (AnimeSummary) -> Unit,
    onWatch: (AnimeSummary) -> Unit,
    onAdd: (AnimeSummary) -> Unit,
    onLatest: (AiringSlot) -> Unit,
    latestDub: List<AiringSlot> = emptyList(),
) {
    val hasLatest = latest.isNotEmpty() || latestDub.isNotEmpty()
    val showLeft = (showHero && hero.isNotEmpty()) || (showLatest && hasLatest)
    val showRight = (showAiring && airing.isNotEmpty()) || (showUpcoming && upcoming.isNotEmpty())
    if (!showLeft && !showRight) return
    val homeAdaptive = LocalHomeAdaptive.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = homeAdaptive.gutter)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showLeft) {
            Column(modifier = Modifier.weight(1f)) {
                if (showHero && hero.isNotEmpty()) {
                    HomeFeatured(
                        items = hero,
                        onOpen = onOpen,
                        onWatch = onWatch,
                        onAdd = onAdd,
                        savedIds = savedIds,
                        resumeById = resumeById,
                        logos = logos,
                        inset = false,
                    )
                }
                if (showLatest && hasLatest) {
                    HomeLatestEpisodes(
                        slots = latest,
                        dubSlots = latestDub,
                        onOpen = onLatest,
                        inset = false,
                    )
                }
            }
        }
        if (showRight) {
            Column(
                modifier = if (showLeft) {
                    Modifier.width(homeAdaptive.miruroSideWidth)
                } else {
                    Modifier.weight(1f)
                },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showAiring) {
                    HomeRail(title = "Top airing", entries = airing, inset = false)
                }
                if (showUpcoming) {
                    HomeRail(title = "Upcoming", entries = upcoming, inset = false)
                }
            }
        }
    }
}

/** Home shelves copied from the kotoplay chip bar, using the AniList fields we already have. */
internal enum class HomeShelf(val label: String) {
    All("All"),
    Movies("Movies"),
    Airing("Ongoing"),
    Finished("Finished"),
}

internal enum class HomeTopWindow(val label: String) {
    Season("This season"),
    Trending("Trending"),
}

internal fun AnimeSummary.onShelf(shelf: HomeShelf): Boolean = when (shelf) {
    HomeShelf.All -> true
    HomeShelf.Movies -> format.equals("MOVIE", ignoreCase = true)
    HomeShelf.Airing -> status.equals("RELEASING", ignoreCase = true)
    HomeShelf.Finished -> status.equals("FINISHED", ignoreCase = true)
}

/** Aired slots follow the same shelf as posters. A future airing does not count. */
internal fun AiringSlot.onHomeShelf(shelf: HomeShelf, nowSec: Long): Boolean {
    val aired = airingAtEpochSec <= 0L || airingAtEpochSec <= nowSec
    return aired && anime.onShelf(shelf)
}

@Composable
internal fun HomeShelfChips(
    selected: HomeShelf,
    onSelect: (HomeShelf) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    // Keep clear air under the pill bar and above the hero so chips never sit on the art.
    LazyRow(
        contentPadding = PaddingValues(
            start = homeAdaptive.gutter,
            end = homeAdaptive.gutter,
            top = 4.dp,
            bottom = 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(HomeShelf.entries, key = { it.name }, contentType = { "shelf" }) { shelf ->
            val on = shelf == selected
            Column(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress { onSelect(shelf) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    shelf.label,
                    color = if (on) palette.text else palette.muted,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .height(2.dp)
                        .width(if (on) 22.dp else 0.dp)
                        .clip(CircleShape)
                        .background(if (on) Color.White else Color.Transparent),
                )
            }
        }
    }
}

@Composable
internal fun HomeTopWindowChips(
    selected: HomeTopWindow,
    onSelect: (HomeTopWindow) -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeTopWindow.entries.forEach { window ->
            val on = window == selected
            Text(
                window.label,
                color = if (on) palette.text else palette.muted,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .spacePress { onSelect(window) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}

private fun homeFormatShort(fmt: String) = mediaFormatLabel(fmt) ?: fmt

internal fun homeRailMeta(anime: AnimeSummary, extra: String? = null): String = listOfNotNull(
    anime.format?.takeIf { it.isNotBlank() }?.let(::homeFormatShort),
    extra?.takeIf { it.isNotBlank() } ?: anime.seasonYear?.toString(),
    anime.episodes?.takeIf { it > 0 }?.let(::episodeCountLabel),
    anime.scoreLabel(),
).joinToString("  ·  ")

internal fun latestEpisodeDescription(title: String, episode: Int, dub: Boolean, ago: String): String =
    buildString {
        append(title.trim())
        append(". Episode ")
        append(episode)
        append(if (dub) ". Dub" else ". Sub")
        if (ago.isNotBlank()) {
            append(". ")
            append(ago.trim())
        }
    }
