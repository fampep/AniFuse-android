// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import site.anikitty.app.ui.app.spacePress
import kotlinx.coroutines.delay
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMotion
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.prefersReducedMotion
import androidx.compose.ui.draw.shadow

data class EpisodeSlide(
    val number: Int,
    val title: String,
    val imageUrl: String?,
    val marker: String? = null,
    val airLabel: String? = null,
    val overview: String? = null,
    val runtimeMinutes: Int? = null,
)

/**
 * Parallax scale for a still centered in the viewport.
 * Stronger falloff makes the focused frame read as hero glass.
 */
internal fun episodeCarouselScale(
    distanceFromCenterPx: Float,
    reduced: Boolean,
    maxDip: Float = 0.14f,
    falloffPx: Float = 720f,
): Float {
    if (reduced) return 1f
    return 1f - (distanceFromCenterPx / falloffPx).coerceIn(0f, maxDip)
}

/**
 * Horizontal episode scrubber. Each cell is that episode's thumbnail,
 * with a progress line and a snap so the row settles on a frame.
 */
@Composable
fun EpisodeCarousel(
    slides: List<EpisodeSlide>,
    current: Int,
    watchedThrough: Int,
    currentProgress: Float,
    fallbackArt: String?,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
    minutesLeft: Int? = null,
    onToggleWatched: ((Int) -> Unit)? = null,
    anilistId: Int = 0,
) {
    if (slides.isEmpty()) return
    val palette = LocalKittyPalette.current
    val reduced = prefersReducedMotion()
    val view = LocalView.current
    val state = rememberLazyListState()
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    var didScroll by remember { mutableStateOf(false) }
    var peekNumber by remember { mutableIntStateOf(-1) }
    var lastPeekAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.isScrollInProgress) {
        if (state.isScrollInProgress) {
            didScroll = true
        } else if (didScroll) {
            didScroll = false
            KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
            if (reduced) return@LaunchedEffect
            val layout = state.layoutInfo
            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
            val nearest = layout.visibleItemsInfo.minByOrNull { info ->
                kotlin.math.abs(info.offset + info.size / 2f - viewportCenter)
            }
            val slide = nearest?.let { slides.getOrNull(it.index) }
            val now = android.os.SystemClock.uptimeMillis()
            if (
                slide != null &&
                watchedThrough > 0 &&
                slide.number <= watchedThrough &&
                slide.number != current &&
                now - lastPeekAt > 900L
            ) {
                lastPeekAt = now
                peekNumber = slide.number
                delay(700)
                if (peekNumber == slide.number) peekNumber = -1
            }
        }
    }
    LaunchedEffect(current, slides.size) {
        val index = slides.indexOfFirst { it.number == current }
        if (index < 0) return@LaunchedEffect
        val visible = state.layoutInfo.visibleItemsInfo.any { it.index == index }
        if (visible && state.firstVisibleItemIndex == index) return@LaunchedEffect
        if (reduced) state.scrollToItem(index) else state.animateScrollToItem(index)
    }
    LazyRow(
        state = state,
        flingBehavior = fling,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(
            slides,
            key = { _, slide -> slide.number },
            contentType = { _, _ -> "episode" },
        ) { index, slide ->
            val selected = slide.number == current
            val progress = when {
                slide.number == current -> currentProgress.coerceIn(0f, 1f)
                watchedThrough > 0 && slide.number <= watchedThrough -> 1f
                else -> 0f
            }
            val layout = state.layoutInfo
            val info = layout.visibleItemsInfo.firstOrNull { it.index == index }
            val scale = if (info == null) {
                1f
            } else {
                val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                val center = info.offset + info.size / 2f
                episodeCarouselScale(
                    distanceFromCenterPx = kotlin.math.abs(center - viewportCenter),
                    reduced = reduced,
                )
            }
            EpisodeThumb(
                slide = slide,
                selected = selected,
                progress = progress,
                fallbackArt = fallbackArt,
                ink = if (onDark || palette.dark) Color.White else palette.text,
                mute = if (onDark) Color.White.copy(alpha = 0.55f) else palette.muted,
                surface = if (onDark) Color(0xFF16161A) else palette.surface,
                scale = scale,
                minutesLeft = if (selected) minutesLeft else null,
                peek = peekNumber == slide.number,
                watched = watchedThrough > 0 && slide.number <= watchedThrough,
                badge = if (anilistId > 0) {
                    site.anikitty.app.data.servers.SourceBadgeCache.episode(
                        androidx.compose.ui.platform.LocalContext.current,
                        anilistId,
                        slide.number,
                    )
                } else {
                    null
                },
                onClick = { onPick(slide.number) },
                onSwipeWatched = onToggleWatched?.let { toggle ->
                    {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Success)
                        toggle(slide.number)
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeThumb(
    slide: EpisodeSlide,
    selected: Boolean,
    progress: Float,
    fallbackArt: String?,
    ink: Color,
    mute: Color,
    surface: Color,
    scale: Float,
    minutesLeft: Int?,
    peek: Boolean,
    watched: Boolean,
    badge: site.anikitty.app.data.servers.SourceBadgeCache.Badge?,
    onClick: () -> Unit,
    onSwipeWatched: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    val shape = RoundedCornerShape(14.dp)
    val lift by animateDpAsState(
        targetValue = when {
            focused || selected -> 12.dp
            else -> 6.dp
        },
        animationSpec = tween(KittyMotion.duration(180)),
        label = "epThumbLift",
    )
    val art = slide.imageUrl?.takeIf { it.isNotBlank() } ?: fallbackArt
    // Flagship monochrome still plate — same ink as EpisodeStillCard.
    val plate = Color(0xFF141416)
    val showWatchedMark = watched && progress >= 1f &&
        minutesLeft == null &&
        !peek &&
        slide.marker.isNullOrBlank()
    Column(
        modifier = Modifier
            .width(168.dp)
            .onFocusChanged { focused = it.hasFocus }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onSwipeWatched == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(slide.number) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (total < -72f) onSwipeWatched()
                                total = 0f
                            },
                            onDragCancel = { total = 0f },
                            onVerticalDrag = { change, drag ->
                                total += drag
                                if (total < -24f) change.consume()
                            },
                        )
                    }
                },
            )
            .combinedClickable(
                onClick = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    onClick()
                },
                onLongClick = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    menu = true
                },
            )
            .semantics {
                // Merge with the click. clearAndSetSemantics here would drop the action.
                contentDescription = buildString {
                    append("Episode ${slide.number}")
                    if (slide.title.isNotBlank()) append(". ${slide.title}")
                    slide.marker?.takeIf { it.isNotBlank() }?.let { append(". $it") }
                    if (badge != null && badge.visible) {
                        listOfNotNull(badge.quality, badge.qualityRating, badge.audio)
                            .distinct()
                            .forEach { append(". $it") }
                    }
                    if (selected) append(". Selected")
                    if (peek && minutesLeft == null) append(". Watched")
                    if (minutesLeft != null) append(". $minutesLeft min left")
                }
                this.selected = selected
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(94.dp)
                .shadow(
                    elevation = lift,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.48f),
                    spotColor = Color.Black.copy(alpha = 0.32f),
                )
                .clip(shape)
                .background(plate)
                .border(
                    width = if (focused || selected) 1.5.dp else 0.5.dp,
                    color = if (focused || selected) {
                        Color.White.copy(alpha = 0.88f)
                    } else {
                        Color.White.copy(alpha = 0.18f)
                    },
                    shape = shape,
                ),
        ) {
            if (art != null) {
                SubcomposeAsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { ShimmerBox(Modifier.fillMaxSize()) },
                    error = {
                        ThumbFallback(slide.number, Color.White.copy(alpha = 0.82f), plate)
                    },
                )
            } else {
                ThumbFallback(slide.number, Color.White.copy(alpha = 0.82f), plate)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.52f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.55f),
                        ),
                    ),
            )
            Text(
                "E${slide.number}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.4.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .clearAndSetSemantics { },
            )
            QualityMarks(
                badge = badge,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clearAndSetSemantics { },
            )
            slide.marker?.let { marker ->
                Text(
                    marker,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .border(0.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clearAndSetSemantics { },
                )
            }
            KittyMenu(
                expanded = menu,
                onDismiss = { menu = false },
                entries = buildList {
                    add(KittyMenuEntry("Play", onClick))
                    if (onSwipeWatched != null) {
                        add(
                            KittyMenuEntry(if (watched) "Mark unwatched" else "Mark watched") {
                                onSwipeWatched()
                            },
                        )
                    }
                },
            )
            if (showWatchedMark) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(0.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            if (peek && minutesLeft == null) {
                KittyFace(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(22.dp),
                    animated = false,
                    contentDescription = null,
                )
            }
            if (minutesLeft != null) {
                Text(
                    "$minutesLeft min left",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .clearAndSetSemantics { },
                )
            }
            if (progress > 0f) {
                StageProgressBar(
                    fraction = progress.coerceIn(0.04f, 1f),
                    barHeight = 3.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 7.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            slide.title.ifBlank { "Episode ${slide.number}" },
            color = if (selected) ink else mute,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        slide.airLabel?.let { air ->
            Text(
                air,
                color = mute,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
    }
}

private val EpisodeCardWidth = 232.dp

@Composable
fun EpisodeCardRow(
    slides: List<EpisodeSlide>,
    current: Int,
    watchedThrough: Int,
    currentProgress: Float,
    fallbackArt: String?,
    onPick: (Int) -> Unit,
    onPlay: ((Int) -> Unit)? = null,
    onDetails: ((Int) -> Unit)? = null,
    onToggleWatched: ((Int) -> Unit)? = null,
) {
    if (slides.isEmpty()) return
    val palette = LocalKittyPalette.current
    val state = rememberLazyListState()
    LaunchedEffect(current, slides.size) {
        val index = slides.indexOfFirst { it.number == current }
        if (index > 0) state.scrollToItem(index)
    }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = site.anikitty.app.ui.theme.KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(site.anikitty.app.ui.theme.KittySpace.sm),
    ) {
        itemsIndexed(slides, key = { _, slide -> slide.number }, contentType = { _, _ -> "episode" }) { _, slide ->
            val watched = watchedThrough > 0 && slide.number < current && slide.number <= watchedThrough
            val progress = when {
                slide.number == current -> currentProgress.coerceIn(0f, 1f)
                watchedThrough > 0 && slide.number <= watchedThrough -> 1f
                else -> 0f
            }
            EpisodeStillCard(
                slide = slide,
                progress = progress,
                watched = watched || (watchedThrough > 0 && slide.number <= watchedThrough && slide.number != current),
                fallbackArt = fallbackArt,
                ink = palette.text,
                mute = palette.muted,
                selected = slide.number == current,
                onClick = { onPick(slide.number) },
                onPlay = { (onPlay ?: onPick)(slide.number) },
                onDetails = onDetails?.let { details -> { details(slide.number) } },
                onToggleWatched = onToggleWatched,
            )
        }
    }
}

@Composable
fun EpisodeCardSkeletonRow() {
    Row(
        modifier = Modifier.padding(horizontal = site.anikitty.app.ui.theme.KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(site.anikitty.app.ui.theme.KittySpace.sm),
    ) {
        repeat(2) {
            Column(modifier = Modifier.width(EpisodeCardWidth)) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp)),
                )
                Spacer(modifier = Modifier.height(site.anikitty.app.ui.theme.KittySpace.sm))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
                Spacer(modifier = Modifier.height(6.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.46f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeStillCard(
    slide: EpisodeSlide,
    progress: Float,
    watched: Boolean,
    fallbackArt: String?,
    ink: Color,
    mute: Color,
    selected: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onDetails: (() -> Unit)?,
    onToggleWatched: ((Int) -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    val reduced = prefersReducedMotion()
    val shape = RoundedCornerShape(16.dp)
    val lift by animateDpAsState(
        targetValue = when {
            focused || selected -> 14.dp
            else -> 8.dp
        },
        animationSpec = tween(KittyMotion.duration(180)),
        label = "epCardLift",
    )
    val art = slide.imageUrl?.takeIf { it.isNotBlank() } ?: fallbackArt
    val title = slide.title.trim()
    val line = if (title.isEmpty() || title.equals("Episode ${slide.number}", ignoreCase = true)) {
        "E${slide.number}"
    } else {
        "E${slide.number} · $title"
    }
    val metaBits = buildList {
        if (watched && progress >= 1f) add("Watched")
        slide.runtimeMinutes?.takeIf { it > 0 }?.let { add("$it min") }
        slide.airLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    Column(
        modifier = Modifier
            .width(EpisodeCardWidth)
            .onFocusChanged { focused = it.hasFocus }
            .graphicsLayer {
                val bump = if (!reduced && (focused || selected)) 1.02f else 1f
                scaleX = bump
                scaleY = bump
            }
            .combinedClickable(
                onClick = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    onClick()
                },
                onLongClick = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    menu = true
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .shadow(
                    elevation = lift,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.48f),
                    spotColor = Color.Black.copy(alpha = 0.32f),
                )
                .clip(shape)
                .background(Color(0xFF141416))
                .border(
                    width = if (focused || selected) 1.5.dp else 0.5.dp,
                    color = if (focused || selected) {
                        Color.White.copy(alpha = 0.88f)
                    } else {
                        Color.White.copy(alpha = 0.18f)
                    },
                    shape = shape,
                ),
        ) {
            if (art != null) {
                SubcomposeAsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { ShimmerBox(Modifier.fillMaxSize()) },
                    error = { ThumbFallback(slide.number, Color.White, Color(0xFF141416)) },
                )
            } else {
                // No still yet — show the episode number glass plate, never an
                // eternal shimmer that looks like a stuck load.
                ThumbFallback(slide.number, Color.White.copy(alpha = 0.82f), Color(0xFF141416))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.52f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.55f),
                        ),
                    ),
            )
            if (art != null) {
                Text(
                    "E${slide.number}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clearAndSetSemantics { },
                )
            }
            if (watched && progress >= 1f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(0.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            KittyMenu(
                expanded = menu,
                onDismiss = { menu = false },
                entries = buildList {
                    add(KittyMenuEntry("Play", onPlay))
                    if (onDetails != null) {
                        add(KittyMenuEntry("About this episode", onDetails))
                    }
                    if (onToggleWatched != null) {
                        add(
                            KittyMenuEntry(if (watched) "Mark unwatched" else "Mark watched") {
                                onToggleWatched(slide.number)
                            },
                        )
                    }
                },
            )
            if (progress > 0f) {
                StageProgressBar(
                    fraction = progress.coerceIn(0.04f, 1f),
                    barHeight = 3.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(site.anikitty.app.ui.theme.KittySpace.sm))
        Text(
            line,
            color = ink,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (metaBits.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                metaBits.forEachIndexed { index, bit ->
                    val watchedMark = index == 0 && watched && progress >= 1f && bit == "Watched"
                    Text(
                        bit,
                        color = if (watchedMark) Color.Black else mute,
                        fontSize = 10.sp,
                        fontWeight = if (watchedMark) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .then(
                                if (watchedMark) {
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White)
                                        .border(
                                            0.5.dp,
                                            Color.White.copy(alpha = 0.55f),
                                            RoundedCornerShape(999.dp),
                                        )
                                } else {
                                    Modifier.kittyGlassRail(
                                        shape = RoundedCornerShape(999.dp),
                                        elevation = 0.dp,
                                    )
                                },
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThumbFallback(number: Int, ink: Color, surface: Color) {
    Box(
        Modifier.fillMaxSize().background(surface).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", color = ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    }
}
