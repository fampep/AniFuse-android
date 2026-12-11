// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.data.tenrai.TenraiSeasonStore
import site.anikitty.app.data.tenrai.TenraiTopStore
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.sharedPoster
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.data.net.runCatchingCancellable

internal data class MalChartOption(
    val key: String,
    val label: String,
    val title: String,
    val subtitle: String,
)

internal val malChartOptions = listOf(
    MalChartOption("airing", "Airing", "Top airing", "Currently airing · MAL"),
    MalChartOption("upcoming", "Upcoming", "Top upcoming", "Not yet aired · MAL"),
    MalChartOption("bypopularity", "Popular", "Most popular", "By members · MAL"),
    MalChartOption("favorite", "Favorites", "Most favorited", "By favorites · MAL"),
    MalChartOption("movies", "Movies", "Top movies", "By score · MAL"),
    MalChartOption("season", "Season", "This season", "Current season · MAL"),
)

/** MAL top charts and the current season, in one browse screen. */
@Composable
internal fun BrowsePage(
    chart: String,
    aniList: AniListClient,
    onBack: () -> Unit,
    onOpen: (AnimeSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var selected by rememberSaveable(chart) { mutableStateOf(chart) }
    var items by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val thisYear = remember { java.time.LocalDate.now().year }
    val thisSeason = remember {
        when (java.time.LocalDate.now().monthValue) {
            in 1..3 -> "winter"
            in 4..6 -> "spring"
            in 7..9 -> "summer"
            else -> "fall"
        }
    }
    var seasonKey by rememberSaveable { mutableStateOf(thisSeason) }
    var seasonYear by rememberSaveable { mutableIntStateOf(thisYear) }
    var seasonLabel by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }

    LaunchedEffect(selected, reload, seasonKey, seasonYear, page) {
        loading = true
        error = null
        val fresh = runCatchingCancellable {
            val malIds = if (selected == "season") {
                val season = TenraiSeasonStore.load(seasonYear, seasonKey, page)
                    ?: return@runCatchingCancellable emptyList()
                if (page == 1) seasonLabel = season.label
                season.items.map { it.malId }
            } else {
                val rows = if (selected == "movies") {
                    TenraiTopStore.topMovies(25, page)
                } else {
                    TenraiTopStore.chart(selected, 25, page)
                }
                rows.map { it.malId }
            }
            val mapped = aniList.mediaByMalIds(malIds)
            val byMal = mapped.associateBy { it.malId }
            malIds.mapNotNull { byMal[it] }
        }.onFailure { error = "Couldn't load this chart." }.getOrDefault(emptyList())
        items = if (page == 1) fresh else (items + fresh).distinctBy { it.id }
        loading = false
    }

    val option = malChartOptions.firstOrNull { it.key == selected } ?: malChartOptions.first()
    val subtitle = if (selected == "season" && seasonLabel.isNotBlank()) {
        "$seasonLabel · MAL"
    } else {
        option.subtitle
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.page)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        SpacePageHeader(
            title = "MAL charts",
            subtitle = subtitle,
            onBack = onBack,
            eyebrow = "CHARTS",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            malChartOptions.forEach { option ->
                SpaceChip(
                    label = option.label,
                    selected = option.key == selected,
                    onClick = {
                        if (option.key != selected) {
                            selected = option.key
                            page = 1
                        }
                    },
                )
            }
        }
        if (selected == "season") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("winter", "spring", "summer", "fall").forEach { key ->
                    SpaceChip(
                        label = key.replaceFirstChar {
                            if (it.isLowerCase()) it.titlecase(java.util.Locale.US) else it.toString()
                        },
                        selected = key == seasonKey,
                        onClick = {
                            if (key != seasonKey) {
                                seasonKey = key
                                page = 1
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (thisYear downTo thisYear - 12).forEach { year ->
                    SpaceChip(
                        label = "$year",
                        selected = year == seasonYear,
                        onClick = {
                            if (year != seasonYear) {
                                seasonYear = year
                                page = 1
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        when {
            loading && items.isEmpty() -> BrowseNotice("Loading ${option.title.lowercase()}…")
            error != null && items.isEmpty() -> KittyEmptyState(
                title = error ?: "Couldn't load chart",
                body = "The MAL chart request failed. Try again in a moment.",
                actionLabel = "Retry",
                onAction = { reload++ },
                modifier = Modifier.padding(16.dp),
            )
            items.isEmpty() -> BrowseNotice("Nothing on this chart yet. Try another list.")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 108.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items.distinctBy { it.id }, key = { it.id }) { anime ->
                    BrowsePoster(anime) { onOpen(anime) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        SpaceChip(
                            label = if (loading) "Loading…" else "Load more",
                            selected = false,
                            onClick = { if (!loading) page++ },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseNotice(text: String) {
    Text(
        text,
        color = LocalKittyPalette.current.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.md),
    )
}

/**
 * UI v3 poster cell for the chart grid: 8dp art on a 1dp #292929 edge, a
 * 12/650 title and a 10.5sp Ash fact line. The shared search poster keeps the
 * old 14dp plate, so Browse draws its own cell to match the v3 sheet.
 */
@Composable
private fun BrowsePoster(anime: AnimeSummary, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    val artShape = RoundedCornerShape(KittyRadius.poster)
    val releasing = anime.status.equals("RELEASING", true)
    Column(
        modifier = Modifier
            .spacePress(onClick)
            .semantics {
                contentDescription = browsePosterDescription(anime, releasing)
            },
    ) {
        KittyImage(
            url = anime.coverImageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            widthPx = 360,
            heightPx = 540,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .sharedPoster(anime.id)
                .clip(artShape)
                .border(1.dp, KittyMono.Line, artShape),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            anime.title,
            style = KittyType.cardTitle,
            color = palette.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { },
        )
        val facts = listOfNotNull(
            anime.episodes?.takeIf { it > 0 }?.let { "$it ep" },
            anime.format?.takeIf { it.isNotBlank() }?.let { mediaFormatLabel(it) ?: it },
            anime.seasonYear?.toString(),
        ).joinToString(" · ")
        if (facts.isNotBlank()) {
            Text(
                facts,
                style = KittyType.meta,
                color = KittyMono.Ash,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

/** One spoken line per poster cell, so the grid does not read the art and the title twice. */
private fun browsePosterDescription(anime: AnimeSummary, releasing: Boolean): String = buildString {
    append(anime.title.trim())
    anime.airedLabel()?.takeIf { it.isNotBlank() }?.let { append(". $it") }
    mediaFormatLabel(anime.format)?.let { append(". $it") }
    if (releasing) append(". Releasing")
}
