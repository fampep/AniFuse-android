// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.episodeCountLabel
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.KittyAccent
import site.anikitty.app.ui.theme.KittyAccentGlow
import site.anikitty.app.ui.theme.KittyFaint
import site.anikitty.app.ui.theme.KittyGlass
import site.anikitty.app.ui.theme.KittyGlassShape
import site.anikitty.app.ui.theme.KittyInk
import site.anikitty.app.ui.theme.KittyMotion
import site.anikitty.app.ui.theme.kittyStateSpec
import site.anikitty.app.ui.theme.KittyMuted
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.KittyOnAccent
import site.anikitty.app.ui.theme.KittyOutlineSoft
import site.anikitty.app.ui.theme.KittyText
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.app.sectionHeading

@Composable
fun KittyPageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = site.anikitty.app.ui.theme.KittyType.title,
                color = palette.text,
                modifier = Modifier.sectionHeading(),
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = site.anikitty.app.ui.theme.KittyType.body,
                    color = palette.muted,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun KittyEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    KittyStateCard(
        title = title,
        body = body,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction,
        error = false,
    )
}

/** Same card as [KittyEmptyState], for a failed load. The retry is the one action. */
@Composable
fun KittyErrorState(
    title: String = "Couldn't load this",
    body: String = "Check your connection and try again.",
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    KittyStateCard(
        title = title,
        body = body,
        modifier = modifier,
        actionLabel = if (onRetry != null) "Try again" else null,
        onAction = onRetry,
        error = true,
    )
}

/**
 * Flat #101010 card with a #292929 hairline, the mascot, a tight Miro-style
 * title, a muted body and one white pill action that springs on press.
 */
@Composable
private fun KittyStateCard(
    title: String,
    body: String,
    modifier: Modifier,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    error: Boolean,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(site.anikitty.app.ui.theme.KittyRadius.xs)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(site.anikitty.app.ui.theme.KittySurfaces.card)
            .border(1.dp, site.anikitty.app.ui.theme.KittySurfaces.hairline, shape)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        KittyFace(
            modifier = Modifier.size(56.dp),
            waving = !error,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            title,
            color = palette.text,
            style = site.anikitty.app.ui.theme.KittyType.heading,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            body,
            color = palette.muted,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                actionLabel,
                color = site.anikitty.app.ui.theme.KittyMono.Black,
                style = site.anikitty.app.ui.theme.KittyType.chip.copy(fontSize = 14.sp, lineHeight = 18.sp),
                modifier = Modifier
                    .spacePress(onAction)
                    .clip(RoundedCornerShape(999.dp))
                    .background(site.anikitty.app.ui.theme.KittyMono.White)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}

/** Skeleton block: flat #151515 with a soft grey sweep. Still when motion is reduced. */
@Composable
fun KittyShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
) {
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    val base = modifier
        .clip(shape)
        .background(site.anikitty.app.ui.theme.KittySurfaces.raised)
    if (reduced) {
        Box(base)
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerShift",
    )
    Box(
        modifier = base.drawWithCache {
            onDrawBehind {
                val x = size.width * shift
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            site.anikitty.app.ui.theme.KittySurfaces.pressed,
                            Color.Transparent,
                        ),
                        startX = x - size.width * 0.35f,
                        endX = x + size.width * 0.35f,
                    ),
                )
            }
        },
    )
}

@Composable
fun KittySectionHeading(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    padded: Boolean = true,
    onMore: (() -> Unit)? = null,
    /** Shown on the subtitle line when it fits, otherwise on a quieter line under it. */
    note: String? = null,
    /** UI v3 dropped the white mark bar in front of a section title. */
    mark: Boolean = false,
    /** Home shelves put See all on the count line so the title does not lose width. */
    moreBesideSubtitle: Boolean = false,
) {
    val openMore = onMore
    val moreOnSubtitle = moreBesideSubtitle &&
        openMore != null &&
        (!subtitle.isNullOrBlank() || !note.isNullOrBlank())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (padded) Modifier.padding(horizontal = 16.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark) {
            Box(
                modifier = Modifier
                    .padding(end = 11.dp)
                    .size(width = 3.dp, height = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.92f)),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = site.anikitty.app.ui.theme.KittyType.section,
                color = LocalKittyPalette.current.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank() || !note.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (note.isNullOrBlank()) {
                            Text(
                                subtitle.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = LocalKittyPalette.current.muted,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            FittingSubtitle(primary = subtitle.orEmpty(), note = note)
                        }
                    }
                    openMore?.takeIf { moreOnSubtitle }?.let { more ->
                        SeeAllAction(title = title, onMore = more)
                    }
                }
            }
        }
        if (openMore != null && !moreOnSubtitle) {
            SeeAllAction(title = title, onMore = openMore)
        }
    }
}

@Composable
private fun SeeAllAction(title: String, onMore: () -> Unit) {
    // UI v3 "See all" link: 12/600 in silver with a 13dp chevron, quiet and
    // right-aligned, springing on press.
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clearAndSetSemantics { contentDescription = "See all $title" }
            .spacePress(onMore)
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "See all",
            color = LocalKittyPalette.current.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight(600),
        )
        Spacer(Modifier.width(3.dp))
        Icon(
            site.anikitty.app.ui.icons.V3Icons.ChevronRight,
            contentDescription = null,
            tint = LocalKittyPalette.current.muted,
            modifier = Modifier.size(13.dp),
        )
    }
}

/**
 * One subtitle line when [note] fits beside [primary]. Otherwise [primary] stays
 * on the first line and [note] drops to a quieter second line.
 */
@Composable
private fun FittingSubtitle(primary: String, note: String) {
    val palette = LocalKittyPalette.current
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.roundToPx() }
        val fits = remember(primary, note, widthPx, style) {
            if (widthPx <= 0) return@remember true
            val layout = measurer.measure(
                text = "$primary · $note",
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                constraints = Constraints(maxWidth = widthPx),
            )
            !layout.hasVisualOverflow && !layout.didOverflowWidth
        }
        Column(
            Modifier.clearAndSetSemantics { contentDescription = "$primary. $note" },
        ) {
            Text(
                if (fits) "$primary · $note" else primary,
                style = style,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!fits) {
                Text(
                    note,
                    color = palette.muted.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KittyPosterCard(
    anime: AnimeSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 128.dp,
    subtitle: String? = null,
) {
    val shape = RoundedCornerShape(site.anikitty.app.ui.theme.KittyRadius.poster)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) site.anikitty.app.ui.theme.KittyMotion.pressScale else 1f,
        animationSpec = site.anikitty.app.ui.theme.KittySpring.press(),
        label = "posterPress",
    )
    var menu by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    Column(
        modifier = modifier
            .width(width)
            .scale(scale)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    menu = true
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(site.anikitty.app.ui.theme.KittySurfaces.raised)
                .border(1.dp, site.anikitty.app.ui.theme.KittySurfaces.hairline, shape),
        ) {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier.fillMaxSize().sharedPoster(anime.id),
            )
            val badge = site.anikitty.app.data.servers.SourceBadgeCache.title(
                androidx.compose.ui.platform.LocalContext.current,
                anime.id,
            )
            QualityMarks(
                badge = badge,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            )
            KittyMenu(
                expanded = menu,
                onDismiss = { menu = false },
                entries = listOf(
                    KittyMenuEntry("Open", onClick),
                    KittyMenuEntry("Copy title") {
                        clipboard.setText(AnnotatedString(anime.title))
                    },
                ),
            )
            anime.shownScore?.let { score ->
                KittyScoreBadge(
                    score = score,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
        }
        // AniList density: two-line title, then "TV • 12 eps" on one quiet line.
        Text(
            anime.title,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = site.anikitty.app.ui.theme.KittyType.cardTitle,
            color = KittyText,
        )
        val facts = subtitle?.takeIf { it.isNotBlank() } ?: posterFacts(anime)
        if (facts.isNotBlank()) {
            Text(
                facts,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = site.anikitty.app.ui.theme.KittyType.meta,
                color = KittyFaint,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
            )
        }
    }
}

/** "TV • 12 eps" from AniList's format and episode count. */
internal fun posterFacts(anime: AnimeSummary): String {
    val format = anime.format?.replace('_', ' ')?.let { raw ->
        when (raw.uppercase()) {
            "TV", "OVA", "ONA" -> raw.uppercase()
            "TV SHORT" -> "TV Short"
            else -> raw.lowercase().replaceFirstChar { it.uppercase() }
        }
    }
    val eps = anime.episodes?.takeIf { it > 0 }?.let { if (it == 1) "1 ep" else "$it eps" }
    return listOfNotNull(format, eps).joinToString(" • ")
}

@Composable
fun KittyPosterSkeletonRow(title: String = "Loading") {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        KittySectionHeading(title = title, subtitle = "Loading titles…")
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
        ) {
            items(6) {
                // Same footprint as KittyPosterCard: poster, two title lines, facts.
                Column(modifier = Modifier.width(118.dp)) {
                    KittyShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f),
                        shape = RoundedCornerShape(site.anikitty.app.ui.theme.KittyRadius.poster),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    KittyShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(10.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    KittyShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(10.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    KittyShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(8.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun KittyTopTenRow(
    title: String,
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    subtitle: String? = "Most watched right now",
) {
    val ranked = items.take(10)
    if (ranked.isEmpty()) return
    Column(modifier = Modifier.padding(top = 26.dp)) {
        KittySectionHeading(title = title, subtitle = subtitle)
        Spacer(modifier = Modifier.height(16.dp))
        val open by rememberUpdatedState(onOpen)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(ranked.distinctBy { anime -> anime.id }, key = { _, anime -> anime.id }, contentType = { _, _ -> "rank" }) { index, anime ->
                val openAnime = remember(anime.id) { { open(anime) } }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${index + 1}",
                        color = Color.White.copy(alpha = 0.92f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 36.sp,
                        letterSpacing = (-1.2).sp,
                        modifier = Modifier.padding(end = 2.dp, bottom = 28.dp),
                    )
                    KittyPosterCard(
                        anime = anime,
                        onClick = openAnime,
                        width = 108.dp,
                    )
                }
            }
        }
    }
}

@Composable
fun KittyGlassHeroPager(
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
) {
    val pages = items.take(5)
    if (pages.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { pages.size })
    LaunchedEffect(pages.size) {
        if (pages.size < 2) return@LaunchedEffect
        while (true) {
            delay(5000)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % pages.size
                pagerState.animateScrollToPage(next)
            }
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
        ) { page ->
            val anime = pages[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .spacePress { onOpen(anime) },
            ) {
                AsyncImage(
                    model = anime.bannerImageUrl ?: anime.coverImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.15f),
                                0.35f to Color.Transparent,
                                0.62f to Color.Black.copy(alpha = 0.55f),
                                1f to Color.Black,
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
                        .fillMaxWidth(),
                ) {
                    Text(
                        (anime.format ?: "SERIES").uppercase(),
                        color = Color.White.copy(alpha = 0.7f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        anime.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        letterSpacing = (-0.4).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (anime.genres.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            anime.genres.take(3).joinToString("  ·  "),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(LocalKittyPalette.current.accent)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(pages.size) { index ->
                val selected = pagerState.currentPage == index
                val width by animateDpAsState(
                    targetValue = if (selected) 18.dp else 5.dp,
                    animationSpec = kittyStateSpec(),
                    label = "dot",
                )
                Box(
                    modifier = Modifier
                        .height(4.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.28f)),
                )
            }
        }
    }
}

@Composable
fun KittyGenreTiles(
    genres: List<Pair<String, String?>>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    if (genres.isEmpty()) return
    Column(modifier = Modifier.padding(top = 22.dp)) {
        Text(
            "Genres",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = (-0.3).sp,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            "Jump into a genre",
            color = Color.White.copy(alpha = 0.45f),
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(genres, key = { it.first }, contentType = { "genre" }) { (name, image) ->
                val shape = RoundedCornerShape(12.dp)
                val picked = selected == name
                val stroke by animateColorAsState(
                    targetValue = if (picked) Color.White else Color.White.copy(alpha = 0.08f),
                    animationSpec = kittyStateSpec(),
                    label = "genreStroke",
                )
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .aspectRatio(16f / 9f)
                        .spacePress { onSelect(name) }
                        .kittyFloatingChrome(shape = shape, elevation = if (picked) 14.dp else 10.dp)
                        .then(
                            if (picked) Modifier.border(1.5.dp, stroke, shape) else Modifier,
                        ),
                ) {
                    if (!image.isNullOrBlank()) {
                        AsyncImage(
                            model = image,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.75f)),
                                ),
                            ),
                    )
                    Text(
                        name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun KittyPosterRow(
    title: String,
    items: List<AnimeSummary>,
    onOpen: (AnimeSummary) -> Unit,
    subtitle: String? = null,
    subtitleFor: ((AnimeSummary) -> String?)? = null,
    onMore: (() -> Unit)? = null,
) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.padding(top = 26.dp)) {
        KittySectionHeading(title = title, subtitle = subtitle, onMore = onMore)
        Spacer(modifier = Modifier.height(16.dp))
        val open by rememberUpdatedState(onOpen)
        val captionFor by rememberUpdatedState(subtitleFor)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items.distinctBy { it.id }, key = { it.id }, contentType = { "poster" }) { anime ->
                val openAnime = remember(anime.id) { { open(anime) } }
                KittyPosterCard(
                    anime = anime,
                    onClick = openAnime,
                    width = 118.dp,
                    subtitle = captionFor?.invoke(anime),
                )
            }
        }
    }
}

@Composable
fun KittyHero(
    anime: AnimeSummary,
    eyebrow: String = "Featured",
    cta: String = "Play",
    onOpen: () -> Unit,
    onMoreInfo: (() -> Unit)? = null,
    topOverlay: (@Composable () -> Unit)? = null,
) {
    // Cinematic first viewport — denser art plane, soft edge dissolve into the page.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(540.dp),
    ) {
        AsyncImage(
            model = anime.bannerImageUrl ?: anime.coverImageUrl,
            contentDescription = anime.title,
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onOpen),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to KittyInk.copy(alpha = 0.42f),
                        0.18f to Color.Transparent,
                        0.48f to KittyInk.copy(alpha = 0.28f),
                        0.78f to KittyInk.copy(alpha = 0.88f),
                        1f to KittyInk,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to KittyInk.copy(alpha = 0.62f),
                        0.42f to KittyInk.copy(alpha = 0.18f),
                        0.78f to Color.Transparent,
                    ),
                ),
        )
        // Soft ice glow at the bottom for glass depth.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(180.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            KittyAccentGlow.copy(alpha = 0.12f),
                        ),
                    ),
                ),
        )
        if (topOverlay != null) {
            Box(modifier = Modifier.align(Alignment.TopStart)) {
                topOverlay()
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.96f)
                .padding(horizontal = 18.dp, vertical = 26.dp),
        ) {
            Text(
                eyebrow.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = KittyAccent,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                anime.title,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 38.sp),
                fontWeight = FontWeight.Black,
                color = KittyText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                anime.scoreLabel()?.let { "★ $it" },
                mediaFormatLabel(anime.format),
                anime.episodes?.let(::episodeCountLabel),
            )
            if (meta.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                KittyMetaChips(items = meta)
            }
            val blurb = anime.description?.trim()?.takeIf { it.isNotEmpty() }
            if (!blurb.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    blurb,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KittyMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onOpen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KittyAccent,
                        contentColor = KittyOnAccent,
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 26.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(cta, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                if (onMoreInfo != null) {
                    OutlinedButton(
                        onClick = onMoreInfo,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, KittyAccent.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyText),
                        modifier = Modifier
                            .size(48.dp)
                            .kittyGlassRail(shape = CircleShape, elevation = 6.dp)
                            .border(1.dp, KittyAccent.copy(alpha = 0.35f), CircleShape),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = "Info", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun KittyContinueCard(
    title: String,
    coverUrl: String?,
    episode: Int,
    onClick: () -> Unit,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
    wide: Boolean = true,
    badge: String? = null,
) {
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val shape = RoundedCornerShape(12.dp)
    if (wide) {
        Row(
            modifier = Modifier
                .width(280.dp)
                .height(108.dp)
                .spacePress(onClick)
                .kittyFloatingChrome(shape = shape, elevation = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(96.dp),
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Text(
                    "EP $episode",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall,
                        color = KittyText,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp,
                    )
                    if (!badge.isNullOrBlank()) {
                        Text(
                            badge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = KittyFaint,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    } else {
                        Text(
                            "Episode $episode",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall,
                            color = KittyFaint,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                if (durationMs > 0L) {
                    Column {
                        Text(
                            "${(progress * 100f).toInt()}% watched",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.45f),
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .height(2.dp)
                                    .background(LocalKittyPalette.current.accent),
                            )
                        }
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .kittyFloatingChrome(shape = RoundedCornerShape(12.dp), elevation = 12.dp)
                .clickable(onClick = onClick)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp)),
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    listOfNotNull(badge?.takeIf { it.isNotBlank() }, "Episode $episode").joinToString(" · "),
                    maxLines = 1,
                    color = KittyMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyOutlineSoft),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(KittyAccent),
                    )
                }
            }
        }
    }
}
