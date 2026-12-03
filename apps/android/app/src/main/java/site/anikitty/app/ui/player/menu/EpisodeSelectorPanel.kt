// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.app.SpaceChromeIcon
import site.anikitty.app.ui.components.EpisodeCarousel
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.prefersReducedMotion

private const val EpisodePageSize = 50
private const val EpisodeGridColumns = 5

/**
 * Episode sheet in AniFuse glass: now-playing header, then the same dock as
 * the title page. Grid or Stills stays up front. Jump and filler sit behind Filters.
 */
@Composable
internal fun EpisodeSelectorPanel(
    episode: Int,
    totalEpisodes: Int,
    watchedThrough: Int,
    positionFraction: Float,
    slides: List<EpisodeSlide>,
    fallbackArt: String?,
    minutesLeft: Int?,
    anilistId: Int,
    onPick: (Int) -> Unit,
    onToggleWatched: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    requestJumpFocus: Boolean = false,
    fillerEpisodes: Set<Int> = emptySet(),
) {
    val total = totalEpisodes.coerceAtLeast(1)
    val reduced = prefersReducedMotion()
    val rangeCount = ((total + EpisodePageSize - 1) / EpisodePageSize).coerceAtLeast(1)
    var browseRange by remember(total) {
        mutableIntStateOf(((episode - 1) / EpisodePageSize).coerceIn(0, rangeCount - 1))
    }
    LaunchedEffect(episode, total) {
        browseRange = ((episode - 1) / EpisodePageSize).coerceIn(0, rangeCount - 1)
    }
    var jump by remember { mutableStateOf("") }
    val jumpFocus = remember { FocusRequester() }
    LaunchedEffect(requestJumpFocus) {
        if (requestJumpFocus) filtersOpen = true
    }
    LaunchedEffect(requestJumpFocus, filtersOpen) {
        if (requestJumpFocus && filtersOpen) {
            runCatching { jumpFocus.requestFocus() }
        }
    }

    val rangeStart = browseRange * EpisodePageSize + 1
    val rangeEnd = minOf(total, rangeStart + EpisodePageSize - 1)
    val numbers = remember(rangeStart, rangeEnd, hideFiller, fillerEpisodes, episode) {
        val span = (rangeStart..rangeEnd).toList()
        if (!hideFiller) {
            span
        } else {
            span.filter { it == episode || it !in fillerEpisodes }
        }
    }
    val resolvedSlides = remember(slides, total) {
        if (slides.isNotEmpty()) {
            slides
        } else {
            (1..total).map { number -> EpisodeSlide(number, "Episode $number", null) }
        }
    }
    val rangeSlides = remember(resolvedSlides, rangeStart, rangeEnd) {
        resolvedSlides.filter { it.number in rangeStart..rangeEnd }
    }
    val markedRangeSlides = remember(rangeSlides, fillerEpisodes) {
        rangeSlides.map { slide ->
            if (slide.number in fillerEpisodes && slide.marker.isNullOrBlank()) {
                slide.copy(marker = "FILLER")
            } else {
                slide
            }
        }
    }
    val currentSlide = resolvedSlides.firstOrNull { it.number == episode }
    var hideFiller by remember { mutableStateOf(false) }
    var showStills by remember { mutableStateOf(false) }
    var filtersOpen by remember { mutableStateOf(requestJumpFocus) }
    val carouselSlides = remember(markedRangeSlides, hideFiller, episode) {
        if (hideFiller) {
            markedRangeSlides.filter { it.number == episode || it.marker != "FILLER" }
        } else {
            markedRangeSlides
        }
    }
    val currentTitle = currentSlide?.title?.trim().orEmpty().let { title ->
        when {
            title.isEmpty() -> "Episode $episode"
            title.equals("Episode $episode", ignoreCase = true) -> title
            else -> "E$episode · $title"
        }
    }
    val canPrev = episode > 1
    val canNext = episode < total

    fun commitJump() {
        val picked = jump.toIntOrNull()
        if (picked != null && picked in 1..total) {
            onPick(picked)
            jump = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Now-playing strip — Space floating glass + SpaceChromeIcon skip peers.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 14.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpaceChromeIcon(
                onClick = {
                    if (!canPrev) return@SpaceChromeIcon
                    onPick(episode - 1)
                },
                size = 40.dp,
                selected = canPrev,
            ) {
                Icon(
                    Icons.Outlined.SkipPrevious,
                    contentDescription = "Previous episode",
                    // Selected disc is white — invert the glyph (same as primary Play).
                    tint = episodeSkipDiscIconTint(enabled = canPrev),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    "Now playing",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                )
                Text(
                    currentTitle,
                    color = PlayerChrome.Paper,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.2).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    episodeSelectorMetaLine(total, watchedThrough, minutesLeft) +
                        (if (episode in fillerEpisodes) " · Filler" else ""),
                    color = PlayerChrome.Faint,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (positionFraction > 0.02f) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(positionFraction.coerceIn(0.04f, 1f))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.55f)),
                                    ),
                                ),
                        )
                    }
                }
            }
            SpaceChromeIcon(
                onClick = {
                    if (!canNext) return@SpaceChromeIcon
                    onPick(episode + 1)
                },
                size = 40.dp,
                selected = canNext,
            ) {
                Icon(
                    Icons.Outlined.SkipNext,
                    contentDescription = "Next episode",
                    tint = episodeSkipDiscIconTint(enabled = canNext),
                )
            }
        }

        Text(
            "Episodes",
            color = PlayerChrome.Paper,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerDockSegment(
                options = listOf("grid" to "Grid", "stills" to "Stills"),
                selected = if (showStills) "stills" else "grid",
                onSelect = { showStills = it == "stills" },
            )
            PlayerFilterChip(
                label = when {
                    filtersOpen -> "Done"
                    hideFiller -> "Filters 1"
                    else -> "Filters"
                },
                selected = filtersOpen || hideFiller,
                onClick = { filtersOpen = !filtersOpen },
            )
        }
        if (filtersOpen) {
            if (fillerEpisodes.isNotEmpty()) {
                PlayerFilterChip(
                    label = if (hideFiller) "Show filler" else "Hide filler",
                    selected = hideFiller,
                    onClick = { hideFiller = !hideFiller },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            val jumpShape = RoundedCornerShape(14.dp)
            BasicTextField(
                value = jump,
                onValueChange = { next -> if (next.all(Char::isDigit) && next.length <= 4) jump = next },
                textStyle = TextStyle(
                    color = PlayerChrome.Paper,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(PlayerChrome.Paper),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { commitJump() }),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .playerFocusCue(jumpShape)
                    .clip(jumpShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), jumpShape)
                    .focusRequester(jumpFocus),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (jump.isEmpty()) {
                            Text(
                                "Jump to episode",
                                color = Color.White.copy(alpha = 0.35f),
                                fontSize = 14.sp,
                            )
                        }
                        inner()
                    }
                },
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .playerFocusCue(RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(PlayerChrome.Accent)
                    .clickable(onClick = ::commitJump)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Go",
                    color = PlayerChrome.Ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
        }
        }

        if (rangeCount > 1) {
            val rangeListState = rememberLazyListState()
            LaunchedEffect(browseRange, rangeCount) {
                rangeListState.animateScrollToItem(
                    browseRange.coerceIn(0, (rangeCount - 1).coerceAtLeast(0)),
                )
            }
            LazyRow(
                state = rangeListState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    count = rangeCount,
                    key = { it },
                ) { index ->
                    val start = index * EpisodePageSize + 1
                    val end = minOf(total, start + EpisodePageSize - 1)
                    val selected = browseRange == index
                    val background by animateColorAsState(
                        if (selected) PlayerChrome.Accent else Color.White.copy(alpha = 0.08f),
                        if (reduced) snap() else tween(180),
                        label = "rangeBg",
                    )
                    val text by animateColorAsState(
                        if (selected) PlayerChrome.Ink else PlayerChrome.Paper.copy(alpha = 0.8f),
                        if (reduced) snap() else tween(180),
                        label = "rangeText",
                    )
                    Text(
                        "$start–$end",
                        color = text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .playerFocusCue(RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(background)
                            .clickable { browseRange = index }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (!showStills) {
            if (numbers.isEmpty()) {
                Text(
                    "No episodes in this range.",
                    color = PlayerChrome.Faint,
                    fontSize = 13.sp,
                )
            } else {
                EpisodeNumberGrid(
                    numbers = numbers,
                    current = episode,
                    watchedThrough = watchedThrough,
                    positionFraction = positionFraction,
                    onPick = onPick,
                    fillerEpisodes = fillerEpisodes,
                )
            }
        } else if (carouselSlides.isNotEmpty()) {
            EpisodeCarousel(
                slides = carouselSlides,
                current = episode,
                watchedThrough = watchedThrough,
                currentProgress = positionFraction,
                fallbackArt = fallbackArt,
                onPick = onPick,
                onDark = true,
                minutesLeft = minutesLeft,
                onToggleWatched = onToggleWatched,
                anilistId = anilistId,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                "No stills in this range.",
                color = PlayerChrome.Faint,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun PlayerDockSegment(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .kittyGlassRail(shape = shape, elevation = 0.dp)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (key, label) ->
            val on = selected == key
            Text(
                label,
                color = if (on) PlayerChrome.Ink else PlayerChrome.Faint,
                fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .playerFocusCue(shape)
                    .clip(shape)
                    .background(if (on) PlayerChrome.Accent else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PlayerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (selected) PlayerChrome.Ink else PlayerChrome.Paper,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .playerFocusCue(shape)
            .clip(shape)
            .background(if (selected) PlayerChrome.Accent else Color.White.copy(alpha = 0.08f))
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (selected) 0.55f else 0.16f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** Selected SpaceChromeIcon is white — enabled glyphs must invert to black. */
internal fun episodeSkipDiscIconTint(enabled: Boolean): Color =
    if (enabled) Color.Black else Color.White.copy(alpha = 0.28f)

internal fun episodeSelectorMetaLine(
    total: Int,
    watchedThrough: Int,
    minutesLeft: Int?,
): String {
    val base = if (watchedThrough > 0) {
        "$total episodes · watched through E$watchedThrough"
    } else {
        "$total episodes"
    }
    val left = minutesLeft?.takeIf { it >= 0 } ?: return base
    return "$base · ${left}m left"
}

@Composable
private fun EpisodeNumberGrid(
    numbers: List<Int>,
    current: Int,
    watchedThrough: Int,
    positionFraction: Float,
    onPick: (Int) -> Unit,
    fillerEpisodes: Set<Int>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        numbers.chunked(EpisodeGridColumns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { number ->
                    EpisodeNumberCell(
                        number = number,
                        selected = number == current,
                        watched = watchedThrough > 0 && number <= watchedThrough && number != current,
                        progress = if (number == current) positionFraction.coerceIn(0f, 1f) else 0f,
                        filler = number in fillerEpisodes,
                        onClick = { onPick(number) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(EpisodeGridColumns - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EpisodeNumberCell(
    number: Int,
    selected: Boolean,
    watched: Boolean,
    progress: Float,
    filler: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val reduced = prefersReducedMotion()
    val background by animateColorAsState(
        when {
            selected -> PlayerChrome.Accent
            watched -> Color.White.copy(alpha = 0.04f)
            else -> Color.White.copy(alpha = 0.08f)
        },
        if (reduced) snap() else tween(160),
        label = "epCellBg",
    )
    val border = when {
        selected -> Color.White.copy(alpha = 0.55f)
        watched -> Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val foreground = when {
        selected -> PlayerChrome.Ink
        watched -> PlayerChrome.Faint
        else -> PlayerChrome.Paper.copy(alpha = 0.92f)
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .menuInitialFocus(enabled = selected)
            .playerFocusCue(shape)
            .clip(shape)
            .background(background)
            .border(0.5.dp, border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = episodeCellDescription(number, selected, watched)
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (watched && !selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                "$number",
                color = foreground,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp,
            )
            if (filler) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    "F",
                    color = foreground.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                )
            }
        }
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(PlayerChrome.Ink.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                        .background(PlayerChrome.Ink),
                )
            }
        }
    }
}
