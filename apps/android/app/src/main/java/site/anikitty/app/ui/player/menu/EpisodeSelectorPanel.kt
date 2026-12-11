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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.prefersReducedMotion

private const val EpisodePageSize = 50
private const val EpisodeGridColumns = 4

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
    showNowPlaying: Boolean = true,
    /** Watch page tab: no now-playing rail, but the same Rows / List / Grid switcher and saved choice. */
    layoutSwitcher: Boolean = false,
) {
    val total = totalEpisodes.coerceAtLeast(1)
    val rangeCount = ((total + EpisodePageSize - 1) / EpisodePageSize).coerceAtLeast(1)
    var browseRange by remember(total) {
        mutableIntStateOf(((episode - 1) / EpisodePageSize).coerceIn(0, rangeCount - 1))
    }
    LaunchedEffect(episode, total) {
        browseRange = ((episode - 1) / EpisodePageSize).coerceIn(0, rangeCount - 1)
    }
    var jump by remember { mutableStateOf("") }
    val jumpFocus = remember { FocusRequester() }
    var hideFiller by remember { mutableStateOf(false) }
    var showStills by remember { mutableStateOf(false) }
    // Phone sheet: Rows / List / Grid like the title page, remembered across episodes.
    val context = androidx.compose.ui.platform.LocalContext.current
    val television = site.anikitty.app.ui.tv.isTelevision()
    val threeLayouts = episodeLayoutSwitchShown(showNowPlaying, layoutSwitcher, television)
    val layoutPrefs = remember(context) {
        context.getSharedPreferences(EPISODE_LAYOUT_PREFS, android.content.Context.MODE_PRIVATE)
    }
    var layout by remember {
        mutableStateOf(parseEpisodeLayout(layoutPrefs.getString(EPISODE_LAYOUT_KEY, null)))
    }
    var filtersOpen by remember { mutableStateOf(requestJumpFocus) }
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
            .padding(
                horizontal = if (showNowPlaying) 14.dp else 16.dp,
                vertical = if (showNowPlaying) 8.dp else 0.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showNowPlaying) {
        val dockShape = RoundedCornerShape(22.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .kittyGlassRail(shape = dockShape, elevation = 0.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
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
                    val track = RoundedCornerShape(999.dp)
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(track)
                            .background(Color.Black)
                            .border(0.5.dp, Color.White.copy(alpha = 0.16f), track),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(positionFraction.coerceIn(0f, 1f))
                                .background(Color.White),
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
        }

        if (!showNowPlaying && !threeLayouts) {
            // Watch-page spec: "Episodes" left, range picker right. Grid /
            // stills / filler filters stay in the fullscreen Episodes panel.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Episodes",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    modifier = Modifier.weight(1f),
                )
                if (rangeCount > 1) {
                    val start = browseRange * EpisodePageSize + 1
                    val end = minOf(total, start + EpisodePageSize - 1)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { browseRange = (browseRange + 1) % rangeCount }
                            .padding(vertical = 6.dp),
                    ) {
                        Text("Episodes $start–$end", color = Color.White, fontSize = 14.sp)
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Next range",
                            tint = Color.White,
                            modifier = Modifier.padding(start = 4.dp).size(20.dp),
                        )
                    }
                }
            }
        } else if (threeLayouts) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EpisodeLayouts.forEach { key ->
                    PlayerFilterChip(
                        label = episodeLayoutLabel(key),
                        selected = layout == key,
                        onClick = {
                            layout = key
                            layoutPrefs.edit().putString(EPISODE_LAYOUT_KEY, key).apply()
                        },
                        icon = episodeLayoutIcon(key),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                PlayerFilterChip(
                    label = when {
                        filtersOpen -> "Done"
                        hideFiller -> "Filters 1"
                        else -> "Filters"
                    },
                    selected = filtersOpen || hideFiller,
                    onClick = { filtersOpen = !filtersOpen },
                    icon = Icons.Outlined.Tune,
                )
            }
            Text(
                episodeLayoutCountLabel(
                    total = total,
                    watchedThrough = watchedThrough,
                    range = if (rangeCount > 1) rangeStart..rangeEnd else null,
                ),
                color = PlayerChrome.Faint,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        } else {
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
            val jumpShape = RoundedCornerShape(999.dp)
            BasicTextField(
                value = jump,
                onValueChange = { next -> if (next.all(Char::isDigit) && next.length <= 4) jump = next },
                textStyle = TextStyle(
                    color = PlayerChrome.Paper,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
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
                    .heightIn(min = 40.dp)
                    .playerFocusCue(jumpShape)
                    .clip(jumpShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), jumpShape)
                    .focusRequester(jumpFocus),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (jump.isEmpty()) {
                            Text(
                                "Episode",
                                color = Color.White.copy(alpha = 0.42f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        inner()
                    }
                },
            )
            val goShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .playerFocusCue(goShape)
                    .clip(goShape)
                    .background(PlayerChrome.Accent)
                    .border(0.5.dp, Color.White.copy(alpha = 0.55f), goShape)
                    .clickable(onClick = ::commitJump)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Go",
                    color = PlayerChrome.Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
        }
        }

        if ((showNowPlaying || threeLayouts) && rangeCount > 1) {
            EpisodeRangeRow(
                total = total,
                rangeCount = rangeCount,
                browseRange = browseRange,
                onSelect = { browseRange = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (threeLayouts && layout != "grid") {
            val byNumber = remember(markedRangeSlides) { markedRangeSlides.associateBy { it.number } }
            if (numbers.isEmpty()) {
                Text(
                    "No episodes in this range.",
                    color = PlayerChrome.Faint,
                    fontSize = 13.sp,
                )
            } else {
                Column {
                    numbers.forEachIndexed { index, number ->
                        if (index > 0 && layout == "list") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(site.anikitty.app.ui.theme.KittyMono.Line),
                            )
                        }
                        PlayerEpisodeRow(
                            number = number,
                            slide = byNumber[number],
                            thumbnails = layout == "rows",
                            current = episode,
                            watchedThrough = watchedThrough,
                            positionFraction = positionFraction,
                            minutesLeft = minutesLeft,
                            filler = number in fillerEpisodes,
                            fallbackArt = fallbackArt,
                            onPick = onPick,
                            onToggleWatched = onToggleWatched,
                        )
                    }
                }
            }
        } else if (!showStills || threeLayouts) {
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
        if (!showNowPlaying && episode < total) {
            val next = resolvedSlides.firstOrNull { it.number == episode + 1 }
            UpNextCard(
                number = episode + 1,
                title = next?.title?.trim()
                    ?.takeUnless { it.isEmpty() || it.equals("Episode ${episode + 1}", ignoreCase = true) },
                imageUrl = next?.imageUrl ?: fallbackArt,
                runtimeMinutes = next?.runtimeMinutes,
                onClick = { onPick(episode + 1) },
            )
        }
    }
}

/** Watch-page "next episode" card (spec): still, number, title, runtime · Next episode. */
@Composable
private fun UpNextCard(
    number: Int,
    title: String?,
    imageUrl: String?,
    runtimeMinutes: Int?,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(site.anikitty.app.ui.theme.KittySurfaces.card)
            .border(1.dp, site.anikitty.app.ui.theme.KittySurfaces.hairline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 121.dp, height = 79.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(site.anikitty.app.ui.theme.KittySurfaces.raised),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                site.anikitty.app.ui.components.KittyImage(
                    url = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    widthPx = 360,
                    heightPx = 236,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Text("Episode $number", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            if (title != null) {
                Text(
                    title,
                    color = site.anikitty.app.ui.theme.KittyMono.Silver,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Row(modifier = Modifier.padding(top = 6.dp)) {
                if (runtimeMinutes != null && runtimeMinutes > 0) {
                    Text(
                        "${runtimeMinutes}m · ",
                        color = site.anikitty.app.ui.theme.KittyMono.Silver,
                        fontSize = 13.sp,
                    )
                }
                Text("Next episode", color = site.anikitty.app.ui.theme.KittyGreen, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PlayerDockSegment(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (key, label) ->
            PlayerFilterChip(
                label = label,
                selected = selected == key,
                onClick = { onSelect(key) },
            )
        }
    }
}



@Composable
private fun EpisodeRangeRow(
    total: Int,
    rangeCount: Int,
    browseRange: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val rangeListState = rememberLazyListState()
    LaunchedEffect(browseRange, rangeCount) {
        rangeListState.animateScrollToItem(
            browseRange.coerceIn(0, (rangeCount - 1).coerceAtLeast(0)),
        )
    }
    LazyRow(
        state = rangeListState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        items(count = rangeCount, key = { it }) { index ->
            val start = index * EpisodePageSize + 1
            val end = minOf(total, start + EpisodePageSize - 1)
            PlayerFilterChip(
                label = "$start–$end",
                selected = browseRange == index,
                onClick = { onSelect(index) },
                compact = compact,
            )
        }
    }
}

@Composable
private fun PlayerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    val ink = if (selected) PlayerChrome.Ink else PlayerChrome.Paper
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = if (compact) 32.dp else 40.dp)
            .playerFocusCue(shape)
            .clip(shape)
            .background(if (selected) PlayerChrome.Accent else Color.White.copy(alpha = 0.08f))
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (selected) 0.55f else 0.16f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 4.dp else 8.dp,
            ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.padding(end = 6.dp).size(16.dp))
        }
        Text(
            label,
            color = ink,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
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
                        // A finished episode stays marked while it plays: the
                        // marker says "done", the white cell says "on now".
                        watched = watchedThrough > 0 && number <= watchedThrough,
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
    // v3 episode cell: 10dp radius, 36dp high, white when playing, a 2% white
    // wash on a #292929 edge otherwise.
    val shape = RoundedCornerShape(10.dp)
    val background by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.02f),
        animationSpec = site.anikitty.app.ui.theme.kittyStateSpec(),
        label = "epCellBg",
    )
    val border = if (selected) Color.White else site.anikitty.app.ui.theme.KittyMono.Line
    val foreground = when {
        selected -> Color.Black
        filler -> PlayerChrome.Faint
        else -> site.anikitty.app.ui.theme.KittyMono.Silver
    }
    Box(
        modifier = modifier
            .height(36.dp)
            .menuInitialFocus(enabled = selected)
            .playerFocusCue(shape)
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = episodeCellDescription(number, selected, watched)
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Watched dot: green on the dark cell, a darker green on the white
            // playing cell so a finished episode still reads as finished.
            if (watched) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (selected) {
                                Color(0xFF1E8E3E)
                            } else {
                                site.anikitty.app.ui.theme.KittyGreen
                            },
                        ),
                )
            }
            Text(
                "EP $number",
                color = foreground,
                fontWeight = if (selected) FontWeight(750) else FontWeight(650),
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        // Rows and List show a green progress line on the playing episode; Grid
        // showed only a white pill, so the current episode looked 0% watched.
        if (progress > 0.02f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF292929)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .background(site.anikitty.app.ui.theme.KittyGreen),
                )
            }
        }
    }
}

internal const val EPISODE_LAYOUT_PREFS = "anikitty_player"
internal const val EPISODE_LAYOUT_KEY = "episode_layout"

/** In-player episode layouts, in switcher order (same three as the title page). */
internal val EpisodeLayouts = listOf("rows", "list", "grid")

/** Saved layout key, falling back to rows for anything unknown. */
internal fun parseEpisodeLayout(raw: String?): String =
    raw?.trim()?.lowercase()?.takeIf { it in EpisodeLayouts } ?: "rows"

internal fun episodeLayoutLabel(key: String): String = when (key) {
    "list" -> "List"
    "grid" -> "Grid"
    else -> "Rows"
}

private fun episodeLayoutIcon(key: String): androidx.compose.ui.graphics.vector.ImageVector = when (key) {
    "list" -> Icons.AutoMirrored.Outlined.ViewList
    "grid" -> Icons.Outlined.GridView
    else -> Icons.Outlined.ViewAgenda
}

/** "24 EPISODES · 7 WATCHED", plus the visible range when the show is split into pages. */
internal fun episodeLayoutCountLabel(total: Int, watchedThrough: Int, range: IntRange?): String {
    val parts = mutableListOf(if (total == 1) "1 EPISODE" else "$total EPISODES")
    if (watchedThrough > 0) parts += "${watchedThrough.coerceAtMost(total)} WATCHED"
    if (range != null) parts += "${range.first}–${range.last}"
    return parts.joinToString(" · ")
}

/** Second line of an episode row: "EP 8 · 14 min left", "EP 6 · 24m · Watched", … */
internal fun playerEpisodeRowMeta(
    number: Int,
    current: Int,
    watchedThrough: Int,
    minutesLeft: Int?,
    runtimeMinutes: Int?,
    airLabel: String?,
    filler: Boolean,
): String {
    val parts = mutableListOf("EP $number")
    val finished = watchedThrough > 0 && number <= watchedThrough
    when {
        number == current -> {
            parts += minutesLeft?.takeIf { it > 0 }?.let { "$it min left" } ?: "Now playing"
            // A finished episode stays marked while it plays.
            if (finished) parts += "Watched"
        }
        finished -> {
            runtimeMinutes?.takeIf { it > 0 }?.let { parts += "${it}m" }
            parts += "Watched"
        }
        !airLabel.isNullOrBlank() -> parts += airLabel.trim()
        else -> runtimeMinutes?.takeIf { it > 0 }?.let { parts += "${it}m" }
    }
    if (filler) parts += "Filler"
    return parts.joinToString(" · ")
}

/** Row title: the episode's own name, or "Episode n" when the catalog has none. */
internal fun playerEpisodeRowTitle(number: Int, title: String?): String =
    title?.trim()?.takeIf { it.isNotEmpty() } ?: "Episode $number"

/**
 * One episode in the Rows (still + text) or List (number tile + text) layout.
 * The playing episode gets a white outline, a green progress line and a play disc.
 */
@Composable
private fun PlayerEpisodeRow(
    number: Int,
    slide: EpisodeSlide?,
    thumbnails: Boolean,
    current: Int,
    watchedThrough: Int,
    positionFraction: Float,
    minutesLeft: Int?,
    filler: Boolean,
    fallbackArt: String?,
    onPick: (Int) -> Unit,
    onToggleWatched: ((Int) -> Unit)?,
) {
    val playing = number == current
    // A finished episode stays marked while it plays — the row keeps its play
    // disc and outline, and the meta line gains "Watched".
    val watched = watchedThrough > 0 && number <= watchedThrough
    if (thumbnails) {
        PlayerEpisodeCard(
            number = number,
            slide = slide,
            playing = playing,
            watched = watched,
            positionFraction = positionFraction,
            filler = filler,
            fallbackArt = fallbackArt,
            onPick = onPick,
            onToggleWatched = onToggleWatched,
        )
        return
    }
    val shape = RoundedCornerShape(6.dp)
    val green = site.anikitty.app.ui.theme.KittyGreen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (thumbnails) 5.dp else 2.dp)
            .playerFocusCue(shape)
            .clip(shape)
            .then(
                if (playing) {
                    Modifier
                        .background(Color(0xFF101010))
                        .border(1.5.dp, Color.White, shape)
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button) { onPick(number) }
            .padding(horizontal = if (playing) 10.dp else 0.dp, vertical = if (thumbnails) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnails) {
            site.anikitty.app.ui.components.KittyImage(
                url = slide?.imageUrl ?: fallbackArt,
                contentDescription = null,
                widthPx = 320,
                heightPx = 180,
                modifier = Modifier
                    .width(108.dp)
                    .height(61.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF151515)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF101010))
                    .border(1.dp, Color(0xFF292929), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    number.toString(),
                    color = if (playing) green else PlayerChrome.Paper,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                playerEpisodeRowTitle(number, slide?.title),
                color = if (filler && !playing) PlayerChrome.Faint else PlayerChrome.Paper,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                playerEpisodeRowMeta(
                    number = number,
                    current = current,
                    watchedThrough = watchedThrough,
                    minutesLeft = minutesLeft,
                    runtimeMinutes = slide?.runtimeMinutes,
                    airLabel = slide?.airLabel,
                    filler = filler,
                ),
                color = if (playing) green else PlayerChrome.Faint,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (playing && positionFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF292929)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(positionFraction.coerceIn(0f, 1f))
                            .background(green),
                    )
                }
            }
        }
        when {
            playing -> Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Playing", tint = Color.Black, modifier = Modifier.size(20.dp))
                }
            }
            onToggleWatched != null -> Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.Checkbox) { onToggleWatched(number) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = if (watched) "Mark episode $number unwatched" else "Mark episode $number watched",
                    tint = if (watched) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.size(20.dp),
                )
            }
            watched -> Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = "Watched",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * One episode as a card: the still with a play mark, "01. Title", the short
 * description, then the chips and the date. The playing one is tinted and
 * outlined in the accent.
 */
@Composable
private fun PlayerEpisodeCard(
    number: Int,
    slide: EpisodeSlide?,
    playing: Boolean,
    watched: Boolean,
    positionFraction: Float,
    filler: Boolean,
    fallbackArt: String?,
    onPick: (Int) -> Unit,
    onToggleWatched: ((Int) -> Unit)?,
) {
    val green = site.anikitty.app.ui.theme.KittyGreen
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(if (playing) green.copy(alpha = 0.10f) else Color(0xFF101010))
            .border(1.dp, if (playing) green.copy(alpha = 0.55f) else Color(0xFF292929), shape)
            .clickable(role = Role.Button) { onPick(number) }
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF151515)),
                contentAlignment = Alignment.Center,
            ) {
                site.anikitty.app.ui.components.KittyImage(
                    url = slide?.imageUrl ?: fallbackArt,
                    contentDescription = null,
                    widthPx = 320,
                    heightPx = 180,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = if (playing) green else Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    text = "${number.toString().padStart(2, '0')}. ${playerEpisodeRowTitle(number, slide?.title)}",
                    color = if (playing) green else PlayerChrome.Paper,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val overview = slide?.overview?.trim()?.takeIf { it.isNotEmpty() }
                if (overview != null) {
                    Text(
                        overview,
                        color = PlayerChrome.Faint,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playing) PlayerEpisodeChip("NOW", active = true)
            if (watched) PlayerEpisodeChip("WATCHED", active = false)
            if (filler) PlayerEpisodeChip("FILLER", active = false)
            Spacer(modifier = Modifier.weight(1f))
            slide?.airLabel?.takeIf { it.isNotBlank() }?.let { label ->
                Text(
                    label.uppercase(),
                    color = PlayerChrome.Faint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight(600),
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                )
            }
            if (onToggleWatched != null) {
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Checkbox) { onToggleWatched(number) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = if (watched) {
                            "Mark episode $number unwatched"
                        } else {
                            "Mark episode $number watched"
                        },
                        tint = if (watched) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (playing && positionFraction > 0.02f) {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF292929)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(positionFraction.coerceIn(0f, 1f))
                        .background(green),
                )
            }
        }
    }
}

@Composable
private fun PlayerEpisodeChip(label: String, active: Boolean) {
    Text(
        label,
        color = if (active) Color.Black else PlayerChrome.Paper,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (active) site.anikitty.app.ui.theme.KittyGreen else Color.White.copy(alpha = 0.10f),
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

/** Rows / List / Grid show in the fullscreen sheet and on the watch page tab, never on TV. */
internal fun episodeLayoutSwitchShown(showNowPlaying: Boolean, layoutSwitcher: Boolean, television: Boolean): Boolean =
    (showNowPlaying || layoutSwitcher) && !television
