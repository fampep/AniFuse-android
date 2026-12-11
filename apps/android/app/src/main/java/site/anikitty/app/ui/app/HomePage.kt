// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Refresh
import site.anikitty.app.ui.components.IconTextAction
import site.anikitty.app.ui.components.KittyMenu
import site.anikitty.app.ui.components.KittyMenuEntry
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import site.anikitty.app.ui.icons.FluentuiSystemIconsCalendarClockOutline
import site.anikitty.app.ui.icons.FluentuiSystemIconsMoviesAndTvOutline
import androidx.compose.ui.graphics.vector.ImageVector
import site.anikitty.app.ui.icons.FluentuiSystemIconsSearchSparkleOutline
import site.anikitty.app.ui.icons.V3Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import site.anikitty.app.R
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittySurfaces
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.stateDescription
import site.anikitty.app.ui.theme.KittyType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow

import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    onOpenAccount: () -> Unit,
    avatarUrl: String?,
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
        // UI v3 top bar: the diamond mark, the AniFuse wordmark at 21/800 and
        // the 32dp avatar on a #3A3A3A ring. Nothing else.
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrismMark(modifier = Modifier.size(16.dp), glow = false)
            Spacer(Modifier.width(8.dp))
            Text(
                "AniFuse",
                color = ink,
                fontWeight = FontWeight(800),
                fontSize = 21.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.7).sp,
                maxLines = 1,
            )
        }
        ProfileMark(
            imageUrl = avatarUrl,
            size = 32.dp,
            modifier = Modifier
                .spacePress(onOpenAccount)
                .border(1.dp, Color(0xFF3A3A3A), CircleShape),
        )
    }
}

/** Every release APK is scanned on VirusTotal before it is published. */
internal const val ANIFUSE_VIRUSTOTAL_URL = "https://www.virustotal.com/gui/home/upload"

/** Quiet trust line at the bottom of the Home feed, links to the VirusTotal scan. */
@Composable
internal fun HomeSecurityNote(
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .spacePress {
                if (onOpen != null) {
                    onOpen()
                } else {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(ANIFUSE_VIRUSTOTAL_URL),
                            ),
                        )
                    }
                }
            }
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.VerifiedUser,
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            "Open updates",
            color = palette.muted,
            fontSize = 12.sp,
        )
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
            .background(palette.surface)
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
                style = KittyType.button,
            )
            Text(
                text = detail,
                color = palette.muted,
                style = KittyType.meta,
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
    short: Boolean = false,
) {
    val pages = items.take(8)
    if (pages.isEmpty()) return
    val context = LocalContext.current
    val homeAdaptive = LocalHomeAdaptive.current
    val compact = homeAdaptive.maxWidth < 600.dp
    val heroAutoplay = context.getSharedPreferences("anikitty_home", android.content.Context.MODE_PRIVATE)
        .getBoolean(HomeLayoutStore.KEY_HERO_AUTOPLAY, true)
    // UI v3 hero: a 14dp card on a #292929 hairline. Text sits bottom-left over
    // a left-to-right scrim; the page index stays top right.
    val stageShape = RoundedCornerShape(if (inset) KittyRadius.md else 0.dp)
    val heroHeight = if (short) minOf(homeAdaptive.heroHeight, 280.dp) else homeAdaptive.heroHeight
    StageSlider(
        pageCount = pages.size,
        autoAdvanceMillis = if (heroAutoplay) 7_000L else 0L,
        showIndex = true,
        indexInset = 14.dp,
        indexAlignment = Alignment.TopEnd,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (inset) homeAdaptive.gutter else 0.dp,
                top = if (inset) 2.dp else 0.dp,
                end = if (inset) homeAdaptive.gutter else 0.dp,
            )
            .height(heroHeight)
            .clip(stageShape)
            .then(if (inset) Modifier.border(1.dp, Color(0xFF292929), stageShape) else Modifier),
    ) { page ->
        val anime = pages[page]
        val saved = anime.id in savedIds
        val resumeEp = resumeById[anime.id]?.takeIf { it > 0 }
        val logo = logos[anime.id]
        // Spec hero: tap the card for details; the white pill plays.
        Box(modifier = Modifier.fillMaxSize().spacePress { onOpen(anime) }) {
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
            // v3 scrim: a 97deg sweep so the left third carries the copy, plus a
            // bottom fade so the pills always sit on black.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color(0xFF080808).copy(alpha = 0.86f),
                            0.32f to Color(0xFF080808).copy(alpha = 0.52f),
                            0.62f to Color(0xFF080808).copy(alpha = 0.12f),
                            1f to Color(0xFF080808).copy(alpha = 0.04f),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xFF080808).copy(alpha = 0.5f),
                            0.26f to Color.Transparent,
                            0.80f to Color(0xFF080808).copy(alpha = 0.72f),
                            1f to Color(0xFF080808).copy(alpha = 0.96f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 13.dp),
            ) {
                val airingEp = anime.nextAiring?.episode?.takeIf { it > 0 }
                HeroKicker(anime = anime, resumeEp = resumeEp, airingEp = airingEp, heading = heading)
                if (!logo.isNullOrBlank()) {
                    AsyncImage(
                        model = logo,
                        contentDescription = anime.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .height(if (compact) 40.dp else 56.dp)
                            .fillMaxWidth(0.82f),
                    )
                } else {
                    Text(
                        anime.title,
                        color = Color.White,
                        fontWeight = FontWeight(800),
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.55).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 7.dp),
                    )
                }
                // v3 meta line under the title: "TV · Ep 8 · 2024 · ★ 8.7".
                Text(
                    heroCardMeta(anime),
                    color = Color(0xFFC3C3C3),
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp),
                )
                // The short description, three lines, above the actions.
                plainSynopsis(anime.description)?.let { synopsis ->
                    Text(
                        synopsis,
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val watchEp = resumeEp ?: airingEp?.minus(1)?.takeIf { it > 0 }
                    // One primary action per card: the solid white pill. v3 draws a
                    // 34dp pill; the row around it keeps the 48dp touch target.
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .spacePress { onWatch(anime) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(KittyRadius.pill))
                                .background(Color.White)
                                .padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                V3Icons.Play,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (watchEp != null) "Watch EP $watchEp" else "Watch now",
                                color = Color.Black,
                                style = KittyType.button,
                            )
                        }
                    }
                    // Details: the quiet plate, beside the primary pill.
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .spacePress { onOpen(anime) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(KittyRadius.pill))
                                .background(Color(0xFF0A0A0A).copy(alpha = 0.55f))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = 0.22f),
                                    RoundedCornerShape(KittyRadius.pill),
                                )
                                .padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Details",
                                color = Color.White,
                                style = KittyType.button,
                            )
                        }
                    }
                    // Add to the list: a square button, a tick once it is saved.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .spacePress { onAdd(anime) }
                            .semantics {
                                contentDescription = if (saved) "On My List" else "Add to My List"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(KittyRadius.sm))
                                .background(Color(0xFF0A0A0A).copy(alpha = 0.55f))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = 0.22f),
                                    RoundedCornerShape(KittyRadius.sm),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (saved) Icons.Rounded.Check else V3Icons.Plus,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hero fact line, AniList-style: what the show is doing, then format and year.
 * "● Airing" is an active state, so it takes the one muted green.
 */
@Composable
private fun HeroKicker(anime: AnimeSummary, resumeEp: Int?, airingEp: Int?, heading: String) {
    val nowSec = System.currentTimeMillis() / 1000L
    val airsAt = anime.nextAiring?.airingAtEpochSec
    val airsToday = airsAt != null && airsAt > nowSec && airsAt - nowSec < 86_400L
    val lead = when {
        resumeEp != null -> "Continue · EP $resumeEp"
        airingEp != null && airsToday -> "EP $airingEp today"
        airingEp != null -> "EP $airingEp next"
        else -> heading
    }
    val facts = listOfNotNull(
        anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) ?: it },
        anime.seasonYear?.toString(),
    )
    // v3 kicker: an accent dot, then the line in caps at 9.5/700.
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(KittyGreen, CircleShape),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            lead.uppercase(),
            color = Color(0xFFCFCFCF),
            style = KittyType.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Episode / season line on Animo-style hero cards. */
private fun heroCardMeta(anime: AnimeSummary): String {
    val ep = anime.nextAiring?.episode?.takeIf { it > 0 }?.let { "Ep $it" }
        ?: anime.episodes?.takeIf { it > 0 }?.let { "$it eps" }
    val format = anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) }
    val year = anime.seasonYear?.toString()
    val score = anime.scoreLabel()?.let { "★ $it" }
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
                style = KittyType.section,
                modifier = Modifier.weight(1f),
            )
            if (onViewAll != null) {
                IconTextAction(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .spacePress(onViewAll)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    tint = palette.text.copy(alpha = 0.72f),
                    trailing = true,
                ) {
                    Text(
                        "View all",
                        color = palette.text.copy(alpha = 0.72f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(ring.distinctBy { it.id }, key = { it.id }) { anime ->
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
                        style = KittyType.meta,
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

/**
 * "Hide this row" control for a Home section header. The choice is persisted by
 * [HomeLayoutStore] in the same `anikitty_home` preferences the layout uses, and
 * a hidden row comes back from the hidden-sections list (the Home greeting pill
 * or Settings → Home). An undo bar keeps a mis-tap cheap.
 */
@Composable
internal fun HomeSectionHideButton(
    sectionId: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val store = remember(context) { sharedHomeLayoutStore(context) }
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .spacePress {
                store.hide(sectionId)
                UndoBar.show("$title hidden from Home") { store.show(sectionId) }
            }
            .semantics {
                contentDescription = "Hide $title from Home"
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.VisibilityOff,
            contentDescription = null,
            tint = palette.faint,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun HomeBlock(
    title: String,
    subtitle: String? = null,
    note: String? = null,
    onMore: (() -> Unit)? = null,
    /** Catalogue row this block is; resolved from [title] when not given. */
    sectionId: String? = null,
    content: @Composable () -> Unit,
) {
    // UI v3 section head: a 16/750 title and a silver "See all" with a 13dp
    // chevron, 16dp above and 5dp to the row.
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    Column(modifier = Modifier.padding(top = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(start = homeAdaptive.gutter, end = homeAdaptive.gutter - 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = palette.text,
                    style = KittyType.section,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sectionHeading(),
                )
                val detail = listOfNotNull(
                    subtitle?.trim()?.takeIf { it.isNotEmpty() },
                    note?.trim()?.takeIf { it.isNotEmpty() },
                ).joinToString(" ")
                if (detail.isNotEmpty()) {
                    Text(
                        detail,
                        color = palette.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight(600),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onMore != null) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .semantics { contentDescription = "See all $title" }
                        .spacePress(onMore)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "See all",
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight(600),
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        V3Icons.ChevronRight,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            // Every catalogue row can be hidden from its own header; rows that are
            // not catalogue rows (a network or collection name) offer nothing.
            val hideId = sectionId ?: homeSectionIdForTitle(title)
            if (hideId != null) {
                HomeSectionHideButton(sectionId = hideId, title = title)
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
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
    // MAL (Tenrai) fills a missing cover or score from the disk cache; AniList stays primary.
    val shownItems = rememberTenraiCards(items, warm = true)
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(shownItems.distinctBy { it.id }, key = { it.id }, contentType = { "poster" }) { anime ->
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

/**
 * A ranked list: the poster, a status dot and the title, then the facts as
 * chips. The row's own art sits faintly behind it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeRankedList(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    captions: Map<Int, String> = emptyMap(),
    subById: Map<Int, Int> = emptyMap(),
    dubById: Map<Int, Int> = emptyMap(),
    limit: Int = 6,
) {
    val palette = LocalKittyPalette.current
    val shown = rememberTenraiCards(items, warm = true).distinctBy { it.id }.take(limit)
    if (shown.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        shown.forEach { anime ->
            val shape = RoundedCornerShape(12.dp)
            val format = anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) }
            val year = anime.seasonYear?.toString()
            val sub = seasonalSubCount(
                animeId = anime.id,
                nextAiringEpisode = anime.nextAiring?.episode,
                totalEpisodes = anime.episodes,
                status = anime.status,
                latestSub = subById[anime.id],
                released = null,
            )
            val dub = seasonalDubCount(dubById[anime.id])
            val score = anime.shownScore
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(site.anikitty.app.ui.theme.KittySurfaces.card)
                    .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, shape)
                    .spacePress { onOpen(anime) },
            ) {
                val banner = anime.bannerImageUrl
                if (!banner.isNullOrBlank()) {
                    KittyImage(
                        url = banner,
                        contentDescription = null,
                        widthPx = 480,
                        heightPx = 270,
                        alignment = Alignment.CenterEnd,
                        modifier = Modifier.matchParentSize().alpha(0.16f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KittyImage(
                        url = anime.coverImageUrl,
                        contentDescription = null,
                        widthPx = 180,
                        heightPx = 270,
                        modifier = Modifier
                            .width(64.dp)
                            .aspectRatio(2f / 3f)
                            .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(site.anikitty.app.ui.theme.KittyGreen),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                anime.title,
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            format?.let { HomeMetaChip(it) }
                            year?.let { HomeMetaChip(it) }
                            captions[anime.id]?.takeIf { it.isNotBlank() }?.let { HomeMetaChip(it) }
                            if (sub != null && sub > 0) HomeMetaChip("CC $sub")
                            if (dub != null && dub > 0) HomeMetaChip("DUB $dub")
                            score?.let { HomeMetaChip("★ $it") }
                        }
                    }
                }
            }
        }
    }
}

/** Monochrome glass ink — artwork carries color; Sub/Dub stay AniFuse B/W. */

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
    Column(modifier = Modifier.padding(top = KittySpace.lg)) {
        KittySectionHeading(
            title = "Seasonal",
            subtitle = if (items.isNotEmpty()) "${items.size}" else null,
            note = if (items.isNotEmpty()) selected.label() else null,
            onMore = onMore,
            mark = false,
            moreBesideSubtitle = true,
        )
        Spacer(modifier = Modifier.height(KittySpace.sm))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(seasons, key = { "${it.season}:${it.year}" }) { pick ->
                    // UI v3 season chip: 11/600, solid white when active, otherwise
                    // a 1dp #292929 outline over a 2% white wash. The visual pill is
                    // small; the 48dp row around it carries the touch target.
                    HomeV3Chip(
                        label = pick.label(),
                        selected = pick == selected,
                        onClick = {
                            KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                            onSelectSeason(pick)
                        },
                    )
                }
            }
            // The season rail is the "This season" row, so it hides like any other.
            HomeSectionHideButton(sectionId = "season", title = "Seasonal")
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
                    style = KittyType.caption,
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
                    items(items.distinctBy { it.id }, key = { it.id }, contentType = { "seasonal" }) { anime ->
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
private fun HomeSeasonalPoster(
    anime: AnimeSummary,
    subCount: Int?,
    dubCount: Int?,
    onOpen: (AnimeSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    val homeAdaptive = LocalHomeAdaptive.current
    // UI v3 poster art: 8dp corners on a 1dp #292929 edge, flat — no floating chrome.
    val posterShape = RoundedCornerShape(KittyRadius.poster)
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
                .clip(posterShape)
                .background(KittySurfaces.raised)
                .border(1.dp, KittyMono.Line, posterShape),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (subCount != null && subCount > 0) {
                site.anikitty.app.ui.components.AudioCountPill(dub = false, count = subCount)
            }
            if (dubCount != null && dubCount > 0) {
                site.anikitty.app.ui.components.AudioCountPill(dub = true, count = dubCount)
            }
            val total = anime.episodes?.takeIf { it > 0 }
            if (total != null) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    episodeCountLabel(total),
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                    maxLines = 1,
                )
            }
        }
        Text(
            anime.title,
            color = palette.text,
            style = KittyType.cardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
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
                    .clip(RoundedCornerShape(KittyRadius.xs))
                    .background(site.anikitty.app.ui.theme.KittySurfaces.raised)
                    .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
            )
            val score = anime.shownScore
            if (score != null) {
                // home.jpg: a flat green plate with "8.7" in white; quieter
                // grey plate below 75 so green keeps meaning "good".
                Text(
                    "%.1f".format(java.util.Locale.US, score / 10.0),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (score >= 75) site.anikitty.app.ui.theme.KittyGreen.copy(alpha = 0.82f)
                            else site.anikitty.app.ui.theme.KittyMono.Line,
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            anime.title,
            color = palette.text,
            style = KittyType.cardTitle.copy(fontSize = 11.sp, lineHeight = 14.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp),
        )
        // Spec meta line is the studio; fall back to year · format.
        val meta = caption ?: anime.studios.firstOrNull()?.takeIf { it.isNotBlank() } ?: listOfNotNull(
            anime.airedLabel(),
            anime.format?.takeIf { it.isNotBlank() }?.let(::mediaFormatLabel),
        ).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        color = palette.faint,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
        // AniList-style second line, "TV · 24 eps". Skipped when the studio line
        // above already fell back to format, or when the show has no episode count.
        val usedStudio = caption == null && anime.studios.firstOrNull()?.isNotBlank() == true
        val shape = homePosterShapeLine(anime)
        if (usedStudio && shape != null) {
            Text(
                shape,
                color = site.anikitty.app.ui.theme.KittyMono.Ash,
                style = KittyType.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

/**
 * Quiet home invite to the AniFuse Discord. Same card language as the update
 * notice: hairline, no fill, one action. Dismiss hides it for good.
 */
@Composable
internal fun HomeDiscordBanner() {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val prefs = remember {
        context.applicationContext.getSharedPreferences("anifuse_home", android.content.Context.MODE_PRIVATE)
    }
    var hidden by remember { mutableStateOf(prefs.getBoolean("discord_banner", false)) }
    if (hidden) return
    val shape = RoundedCornerShape(KittyRadius.sm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, shape)
            .clickable { runCatching { links.openUri(ANIFUSE_DISCORD_URL) } }
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(KittyRadius.xs))
                .background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_discord),
                contentDescription = null,
                tint = KittyMono.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                "AniFuse Discord",
                color = KittyMono.White,
                style = KittyType.button,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Releases, help, and status.",
                color = KittyMono.Ash,
                style = KittyType.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            "Join",
            color = KittyMono.Silver,
            style = KittyType.button,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(KittyRadius.pill))
                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
        IconButton(
            onClick = {
                prefs.edit().putBoolean("discord_banner", true).apply()
                hidden = true
            },
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = KittyMono.Ash)
        }
    }
}

/** "TV · 24 eps", "Movie", or null when the show carries neither. */
internal fun homePosterShapeLine(anime: AnimeSummary): String? {
    val format = anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) ?: it }
    val eps = anime.episodes?.takeIf { it > 1 }?.let { "$it eps" }
    return listOfNotNull(format, eps).joinToString(" · ").ifBlank { null }
}

internal data class HomeContinueCard(
    val id: Int,
    val title: String,
    val imageUrl: String?,
    val label: String,
    val progress: Float,
    val onClick: () -> Unit,
)

/**
 * Spec "Continue watching" card: a #101010 card with a hairline, 16:9 still on
 * top, then "EP n · Xm left", a two-line title and the green progress bar.
 */
@Composable
internal fun HomeContinueRow(cards: List<HomeContinueCard>) {
    if (cards.isEmpty()) return
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    val view = LocalView.current
    val shape = RoundedCornerShape(KittyRadius.md)
    LazyRow(
        contentPadding = PaddingValues(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        items(cards.distinctBy { it.id }, key = { it.id }, contentType = { "still" }) { card ->
            Column(
                modifier = Modifier
                    .width(homeAdaptive.continueWidth)
                    .animateItem()
                    .spacePress {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        card.onClick()
                    }
                    .clip(shape)
                    .background(site.anikitty.app.ui.theme.KittySurfaces.card)
                    .border(1.dp, site.anikitty.app.ui.theme.KittySurfaces.hairline, shape),
            ) {
                ContinueArt(card)
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
                    Text(
                        card.label,
                        color = palette.muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        card.title,
                        color = palette.text,
                        style = KittyType.button,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    StageProgressBar(
                        fraction = continueRailProgress(card.progress),
                        barHeight = 4.dp,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueArt(card: HomeContinueCard) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
    ) {
        KittyImage(
            url = card.imageUrl,
            contentDescription = null,
            widthPx = 480,
            heightPx = 270,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize().sharedPoster(card.id),
        )
    }
}

/** Clamp continue-row progress for the glass rail. */
internal fun continueRailProgress(progress: Float): Float = progress.coerceIn(0f, 1f)

/** Which half of the library a Continue card came from. */
internal enum class HomeContinueKind { ANIME, MANGA }

/**
 * One Continue card, anime or manga, already resolved to where a tap lands:
 * the episode for a show, the series (which resumes the chapter) for manga.
 */
internal data class HomeContinueItem(
    val key: String,
    val kind: HomeContinueKind,
    /** AniList id, or a stable negative id for manga so poster keys never clash. */
    val id: Int,
    val title: String,
    val imageUrl: String?,
    val label: String,
    val progress: Float,
    val updatedAtEpochMs: Long,
    val onOpen: () -> Unit,
    val onOpenTitle: () -> Unit = onOpen,
    val onRemove: (() -> Unit)? = null,
    val onMarkWatched: (() -> Unit)? = null,
)

/** "Episode 12 · 4m left" / "Episode 13 · Up next". */
internal fun animeContinueLabel(episode: Int, minutesLeft: Int?, next: Boolean): String = buildString {
    append("Episode ")
    append(episode)
    when {
        minutesLeft != null -> append(" · ${minutesLeft}m left")
        next -> append(" · Up next")
    }
}

/** "Ch. 12 · 34%" — the chapter last open and how far into it the reader got. */
internal fun mangaContinueLabel(row: site.anikitty.app.data.manga.MangaProgress): String {
    val number = row.chapterNumber
    val chapter = if (number % 1.0 == 0.0) number.toInt().toString() else number.toString()
    val percent = mangaContinueProgress(row).takeIf { it > 0f }?.let { (it * 100).toInt().coerceIn(1, 100) }
    return if (percent != null) "Ch. $chapter · $percent%" else "Ch. $chapter"
}

/** How far through the open chapter the reader is; 0 when the source gave no page count. */
internal fun mangaContinueProgress(row: site.anikitty.app.data.manga.MangaProgress): Float {
    val pages = row.pageCount
    if (pages <= 0) return 0f
    return (row.page.toFloat() / pages.toFloat()).coerceIn(0f, 1f)
}

/** Stable negative id for a manga row, so it can share the poster key space. */
private fun mangaContinueId(sourceId: String, mangaId: String): Int {
    val hash = "$sourceId:$mangaId".hashCode() and 0x7fffffff
    return -(hash + 1)
}

/**
 * Anime you were watching and manga you were reading in one Continue list,
 * newest first. Anime keeps the same cue as the rest of the app ([continueCue]),
 * manga opens its series, and finished or hidden rows stay out.
 */
internal fun homeContinueItems(
    anime: List<site.anikitty.app.data.local.WatchHistoryEntity>,
    manga: List<site.anikitty.app.data.manga.MangaProgress>,
    onOpenEpisode: (site.anikitty.app.data.local.WatchHistoryEntity, Int) -> Unit,
    onOpenManga: (site.anikitty.app.data.manga.MangaSummary) -> Unit,
    onOpenAnimeTitle: (site.anikitty.app.data.local.WatchHistoryEntity) -> Unit = { entry ->
        onOpenEpisode(entry, entry.episode.coerceAtLeast(1))
    },
    onRemoveAnime: (site.anikitty.app.data.local.WatchHistoryEntity) -> Unit = {},
    onMarkAnimeWatched: (site.anikitty.app.data.local.WatchHistoryEntity, Int) -> Unit = { _, _ -> },
    releasedEpisodes: Map<Int, Int> = emptyMap(),
    hiddenAnimeIds: Set<Int> = emptySet(),
    showMatureManga: Boolean = true,
    limit: Int = 24,
): List<HomeContinueItem> {
    val items = ArrayList<HomeContinueItem>(anime.size + manga.size)
    anime.forEach { entry ->
        if (entry.anilistId in hiddenAnimeIds) return@forEach
        val cue = site.anikitty.app.data.local.continueCue(entry, releasedEpisodes[entry.anilistId])
            ?: return@forEach
        items += HomeContinueItem(
            key = "anime-${entry.anilistId}",
            kind = HomeContinueKind.ANIME,
            id = entry.anilistId,
            title = entry.title,
            imageUrl = entry.bannerImageUrl ?: entry.coverImageUrl,
            label = animeContinueLabel(cue.episode, cue.minutesLeft, cue.next),
            progress = cue.progress,
            updatedAtEpochMs = entry.updatedAtEpochMs,
            onOpen = { onOpenEpisode(entry, cue.episode) },
            onOpenTitle = { onOpenAnimeTitle(entry) },
            onRemove = { onRemoveAnime(entry) },
            onMarkWatched = { onMarkAnimeWatched(entry, cue.episode) },
        )
    }
    manga.forEach { row ->
        if (!showMatureManga && row.isMature) return@forEach
        items += HomeContinueItem(
            key = "manga-${row.sourceId}:${row.mangaId}",
            kind = HomeContinueKind.MANGA,
            id = mangaContinueId(row.sourceId, row.mangaId),
            title = row.title,
            imageUrl = row.coverUrl,
            label = mangaContinueLabel(row),
            progress = mangaContinueProgress(row),
            updatedAtEpochMs = row.updatedAtMs,
            onOpen = { onOpenManga(row.toSummary()) },
            onOpenTitle = { onOpenManga(row.toSummary()) },
        )
    }
    return items
        .sortedByDescending { it.updatedAtEpochMs }
        .distinctBy { it.key }
        .take(limit)
}

/** Spoken line for one Continue card: what it is, where it is, and where a tap lands. */
internal fun homeContinueDescription(item: HomeContinueItem): String = buildString {
    append(if (item.kind == HomeContinueKind.MANGA) "Manga. " else "Anime. ")
    append(item.title.trim())
    append(". ")
    append(item.label)
}

/**
 * Continue rail for both halves of the library: a 16:9 still with a small
 * ANIME / MANGA flag, the "EP n · Xm left" line, the title and the green bar.
 * A tap resumes. A long press can remove the card, mark the episode watched, or open the title.
 */
@Composable
internal fun HomeContinueMixedRow(entries: List<HomeContinueItem>) {
    if (entries.isEmpty()) return
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    val shape = RoundedCornerShape(KittyRadius.md)
    val mixed = entries.any { it.kind == HomeContinueKind.ANIME } &&
        entries.any { it.kind == HomeContinueKind.MANGA }
    LazyRow(
        contentPadding = PaddingValues(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        items(entries, key = { it.key }, contentType = { it.kind.name }) { item ->
            var menu by remember(item.key) { mutableStateOf(false) }
            val menuEntries = buildList {
                item.onRemove?.let { add(KittyMenuEntry("Remove from row", it)) }
                item.onMarkWatched?.let { add(KittyMenuEntry("Mark watched", it)) }
                add(KittyMenuEntry("Go to title") { item.onOpenTitle() })
            }
            Column(
                modifier = Modifier
                    .width(homeAdaptive.continueWidth)
                    .clip(shape)
                    .background(site.anikitty.app.ui.theme.KittySurfaces.card)
                    .border(1.dp, site.anikitty.app.ui.theme.KittySurfaces.hairline, shape)
                    .spacePress(
                        onClick = { item.onOpen() },
                        onLongClick = {
                            if (item.onRemove == null && item.onMarkWatched == null) item.onOpenTitle()
                            else menu = true
                        },
                    )
                    .semantics { contentDescription = homeContinueDescription(item) },
            ) {
                KittyMenu(expanded = menu, onDismiss = { menu = false }, entries = menuEntries)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
                ) {
                    KittyImage(
                        url = item.imageUrl,
                        contentDescription = null,
                        widthPx = 480,
                        heightPx = 270,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize().sharedPoster(item.id),
                    )
                    // A scrim along the bottom so the pills read on bright art.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(64.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                                ),
                            ),
                    )
                    if (item.onRemove != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable(role = Role.Button) { item.onRemove?.invoke() }
                                .semantics {
                                    contentDescription = "Remove ${item.title} from Continue watching"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (mixed) {
                        Text(
                            if (item.kind == HomeContinueKind.MANGA) "MANGA" else "ANIME",
                            color = Color.White,
                            style = KittyType.label,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    // Where you were, on the art.
                    Text(
                        item.label,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                    // Progress along the bottom edge of the still.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.18f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(continueRailProgress(item.progress))
                                .background(site.anikitty.app.ui.theme.KittyGreen),
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 5.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(site.anikitty.app.ui.theme.KittyGreen),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        item.title,
                        color = palette.text,
                        style = KittyType.button,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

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
                        style = KittyType.button,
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

/**
 * UI v3 "Airing today": a 12dp #101010 card on a #292929 edge instead of another
 * poster strip, rows split by #1F1F1F dividers. Each row is an 8dp poster thumb,
 * the title at 12.5/650, "EP n · Studio" in 10.5 Ash, and the real local air time
 * on the right in 11.5/750 Silver with a quiet countdown under it.
 * Only episodes still to air today.
 */
@Composable
internal fun HomeAiringTodayList(
    slots: List<AiringSlot>,
    onOpen: (AiringSlot) -> Unit,
    nowSec: Long,
    limit: Int = 4,
    onMore: (() -> Unit)? = null,
) {
    val today = remember(slots, nowSec / 60) { homeAiringToday(slots, nowSec) }
    val upcoming = today.take(limit)
    val more = (today.size - upcoming.size).coerceAtLeast(0)
    if (upcoming.isEmpty()) return
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    val shape = RoundedCornerShape(KittyRadius.sm)
    val thumbShape = RoundedCornerShape(KittyRadius.xs)
    val timeFormat = remember {
        java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = homeAdaptive.gutter)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, shape),
    ) {
        upcoming.forEachIndexed { index, slot ->
            if (index > 0) {
                // Dividers inside a card are #1F1F1F, never the #292929 card edge.
                Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.LineSoft))
            }
            val clock = remember(slot.airingAtEpochSec) {
                java.time.Instant.ofEpochSecond(slot.airingAtEpochSec)
                    .atZone(java.time.ZoneId.systemDefault())
                    .format(timeFormat)
            }
            val countdown = "in " + airingCountdownLabel(slot.airingAtEpochSec - nowSec)
            val studio = slot.anime.studios.firstOrNull()?.takeIf { it.isNotBlank() }
            val detail = listOfNotNull("EP ${slot.episode}", studio).joinToString(" · ")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .spacePress { onOpen(slot) }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${slot.anime.title}, $detail, airs at $clock, $countdown"
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KittyImage(
                    url = slot.anime.coverImageUrl,
                    contentDescription = null,
                    widthPx = 120,
                    heightPx = 168,
                    modifier = Modifier
                        .width(40.dp)
                        .aspectRatio(2f / 3f)
                        .clip(thumbShape)
                        .background(KittySurfaces.raised),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        slot.anime.title,
                        color = palette.text,
                        style = KittyType.button,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        detail,
                        color = KittyMono.Ash,
                        style = KittyType.meta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        clock,
                        color = KittyMono.Silver,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight(750),
                        maxLines = 1,
                    )
                    Text(
                        countdown,
                        color = KittyMono.Ash,
                        style = KittyType.meta,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        if (more > 0 && onMore != null) {
            Text(
                if (more == 1) "1 more today" else "$more more today",
                color = palette.muted,
                style = KittyType.button,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress(onMore)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
        }
    }
}

/** Slots still to air in the next 24 hours, soonest first, one per show. */
internal fun homeAiringToday(slots: List<AiringSlot>, nowSec: Long): List<AiringSlot> =
    slots.asSequence()
        .filter { it.airingAtEpochSec > nowSec && it.airingAtEpochSec - nowSec <= 86_400L }
        .sortedBy { it.airingAtEpochSec }
        .distinctBy { it.anime.id }
        .toList()

@Composable
internal fun HomeGenreRow(
    names: List<String>,
    onOpen: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        items(names, key = { it }, contentType = { "genre" }) { name ->
            // UI v3 chip: 11/600 on a 1dp #292929 outline, white 2% behind it.
            Text(
                name,
                color = palette.text,
                style = KittyType.chip,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.02f))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                    .spacePress { onOpen(name) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
internal fun HomeRankRow(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
) {
    val shown = rememberTenraiCards(items, warm = true).take(10)
    if (shown.isEmpty()) return
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
    // UI v3 poster art: 8dp corners on a 1dp #292929 edge.
    val posterShape = RoundedCornerShape(KittyRadius.poster)
    LazyRow(
        contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(shown.size, key = { shown[it].id }, contentType = { "rank" }) { index ->
            val anime = shown[index]
            Column(
                modifier = Modifier
                    .width(homeAdaptive.railPosterWidth)
                    .spacePress { onOpen(anime) }
                    // The numeral is decorative; TalkBack hears the rank here instead.
                    .semantics(mergeDescendants = true) { stateDescription = "Number ${index + 1}" },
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
                            .clip(posterShape)
                            .background(KittySurfaces.raised)
                            .border(1.dp, KittyMono.Line, posterShape),
                    )
                    // UI v3 numeral: 19/850, tight and quiet, no shadow.
                    Text(
                        "${index + 1}",
                        color = Color(0xFF5F5F5F),
                        fontWeight = FontWeight(850),
                        fontSize = 19.sp,
                        letterSpacing = (-1.2).sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .clearAndSetSemantics { },
                    )
                }
                Text(
                    anime.title,
                    color = palette.text,
                    style = KittyType.cardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 20.dp, top = 6.dp),
                )
                anime.studios.firstOrNull()?.takeIf { it.isNotBlank() }?.let { studio ->
                    Text(
                        studio,
                        color = KittyMono.Ash,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 20.dp, top = 2.dp),
                    )
                }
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
    /** Every resolver feed failed; the rows came from the schedule fallback. */
    providersDown: Boolean = false,
) {
    val palette = LocalKittyPalette.current
    val homeAdaptive = LocalHomeAdaptive.current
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
            .padding(horizontal = if (inset) homeAdaptive.gutter else 0.dp)
            .padding(top = KittySpace.lg)
            .stageArrive(),
    ) {
        KittySectionHeading(
            title = "Latest Episodes",
            subtitle = if (active.isNotEmpty()) "${active.size} just out" else null,
            onMore = onSeeAll,
            padded = false,
            mark = false,
            moreBesideSubtitle = true,
        )
        Spacer(modifier = Modifier.height(KittySpace.sm))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                // "Latest Episodes" is the fresh row, hidden like any other.
                HomeSectionHideButton(sectionId = "fresh", title = "Latest Episodes")
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (providersDown && active.isNotEmpty()) {
            Text(
                "The episode sites didn't answer. This list is the airing schedule instead.",
                color = palette.muted,
                style = KittyType.meta,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        if (loading && active.isEmpty()) {
            Text(
                "Checking what just aired…",
                color = palette.muted,
                style = KittyType.caption,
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
                    style = KittyType.caption,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onRetry != null) {
                    IconTextAction(
                        Icons.Outlined.Refresh,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .spacePress(onRetry)
                            .padding(vertical = 6.dp),
                        tint = palette.text,
                    ) {
                        Text(
                            "Retry",
                            color = palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else if (active.isEmpty()) {
            Text(
                if (audio == "dub") "No dubbed episodes yet. Sub may still have them."
                else "No new episodes in this list yet.",
                color = palette.muted,
                style = KittyType.caption,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            // A three-up poster grid: the episode and the time on the art, the
            // counts and the year as chips, then the title.
            val shown = active.distinctBy { "${it.anime.id}:${it.episode}" }.take(9)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                shown.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { slot ->
                            HomeLatestPosterCell(
                                slot = slot.forAudio(audio),
                                audio = audio,
                                onOpen = onOpen,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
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
    val shape = RoundedCornerShape(999.dp)
    site.anikitty.app.ui.components.AudioTrackLabel(
        label = label,
        color = when {
            selected -> Color.Black
            enabled -> Color.White
            else -> palette.faint
        },
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 12.sp,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(
                when {
                    selected -> Color.White
                    enabled -> Color.White.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.04f)
                },
            )
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (selected) 0.55f else 0.16f),
                shape,
            )
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .semantics { role = Role.RadioButton; this.selected = selected }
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

/**
 * UI v3 "Latest episodes" row: a 12dp #101010 card on a soft hairline, a 68x39
 * still, the title, then "NEW" in the accent plus the episode line, the runtime
 * on the right and a quiet chevron.
 */
@Composable
private fun HomeLatestRow(
    slot: AiringSlot,
    onOpen: (AiringSlot) -> Unit,
    audio: String = "sub",
) {
    val palette = LocalKittyPalette.current
    val anime = slot.anime
    val ago = watchedAgo(slot.airingAtEpochSec * 1000L)
    val runtime = anime.durationMinutes?.takeIf { it > 0 }?.let { "${it}m" }
    val shape = RoundedCornerShape(KittyRadius.sm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress { onOpen(slot) }
            .clip(shape)
            .background(site.anikitty.app.ui.theme.KittySurfaces.card)
            .border(1.dp, site.anikitty.app.ui.theme.KittyMono.LineSoft, shape)
            .padding(7.dp)
            .semantics {
                contentDescription = latestEpisodeDescription(
                    anime.title,
                    slot.episode,
                    audio.equals("dub", true),
                    ago,
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KittyImage(
            url = anime.bannerImageUrl ?: anime.coverImageUrl,
            contentDescription = null,
            widthPx = 272,
            heightPx = 156,
            modifier = Modifier
                .size(width = 68.dp, height = 39.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                anime.title,
                color = palette.text,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight(650),
                letterSpacing = (-0.15).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "NEW",
                    color = site.anikitty.app.ui.theme.KittyGreen,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight(700),
                    letterSpacing = 0.4.sp,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    listOfNotNull("EP ${slot.episode}", ago.takeIf { it.isNotBlank() })
                        .joinToString(" · "),
                    color = palette.faint,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight(600),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (runtime != null) {
            Text(
                runtime,
                color = palette.text,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight(700),
                letterSpacing = (-0.2).sp,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp),
            )
        }
        Icon(
            V3Icons.ChevronRight,
            contentDescription = null,
            tint = Color(0xFF5E5E5E),
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun HomeLatestPosterCell(
    slot: AiringSlot,
    audio: String,
    onOpen: (AiringSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val anime = slot.anime
    val ago = watchedAgo(slot.airingAtEpochSec * 1000L)
    val dub = audio.equals("dub", true)
    val subCount = slot.subEpisodes?.takeIf { it > 0 } ?: slot.episode.takeIf { !dub && it > 0 }
    val dubCount = slot.dubEpisodes?.takeIf { it > 0 } ?: slot.episode.takeIf { dub && it > 0 }
    val format = anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) }
    val year = anime.seasonYear?.toString()
    val posterShape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .spacePress { onOpen(slot) }
            .semantics {
                contentDescription = latestEpisodeDescription(anime.title, slot.episode, dub, ago)
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(posterShape)
                .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
        ) {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier.fillMaxSize().sharedPoster(anime.id),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                        ),
                    ),
            )
            Text(
                "EP ${slot.episode}",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 7.dp, bottom = 7.dp),
            )
            if (ago.isNotBlank()) {
                Text(
                    ago,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 7.dp, bottom = 7.dp),
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            site.anikitty.app.ui.components.AudioCountPill(dub = false, count = subCount)
            site.anikitty.app.ui.components.AudioCountPill(dub = true, count = dubCount)
        }
        if (format != null || year != null) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                format?.let { HomeMetaChip(it) }
                year?.let { HomeMetaChip(it) }
            }
        }
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(site.anikitty.app.ui.theme.KittyGreen),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                anime.title,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

/** A small fact chip: format, year, an episode count or a score. */
@Composable
private fun HomeMetaChip(label: String) {
    Text(
        label,
        color = Color.White.copy(alpha = 0.86f),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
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
    val score = anime.shownScore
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
                site.anikitty.app.ui.components.AudioCountPill(dub = false, count = subCount)
                site.anikitty.app.ui.components.AudioCountPill(dub = true, count = dubCount)
                if (total != null) {
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    total?.let { "$it eps" } ?: "",
                    color = Color.White.copy(alpha = 0.8f),
                    style = site.anikitty.app.ui.theme.KittyType.label,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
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
                items(entries.distinctBy { it.id }, key = { it.id }, contentType = { "rail" }) { entry ->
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
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeTopWindow.entries.forEach { window ->
            HomeV3Chip(
                label = window.label,
                selected = window == selected,
                onClick = { onSelect(window) },
            )
        }
    }
}

/**
 * UI v3 chip: 11/600, solid white with ink when selected, otherwise a 1dp
 * #292929 outline over a 2% white wash. The pill is the visual only — the 48dp
 * clickable row around it carries the touch target.
 */
@Composable
private fun HomeV3Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    // Read the flag into a local first: inside the semantics block the receiver
    // carries its own `selected` property, which would shadow the parameter.
    val selectedState = selected
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .spacePress(onClick)
            .semantics { role = Role.RadioButton; this.selected = selectedState },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) KittyMono.Black else KittyMono.White,
            style = KittyType.chip,
            maxLines = 1,
            modifier = Modifier
                .clip(shape)
                .background(if (selected) KittyMono.White else Color.White.copy(alpha = 0.02f))
                .border(1.dp, KittyMono.Line, shape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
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
