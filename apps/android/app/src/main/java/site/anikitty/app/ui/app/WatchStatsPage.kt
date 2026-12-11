// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.ratings.EpisodeRatings
import site.anikitty.app.data.ratings.SavedEpisodeRating
import site.anikitty.app.data.stats.ACTIVITY_DAYS
import site.anikitty.app.data.stats.WatchStats
import site.anikitty.app.data.stats.computeWatchStats
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import java.util.Locale

/**
 * Local watch statistics. Everything here comes from the history table, so it
 * works offline and always agrees with the Library counts.
 */
@Composable
fun WatchStatsPage(
    history: List<WatchHistoryEntity>,
    onBack: () -> Unit,
    /** Episode ledger for a time range; enables the year story. */
    loadEvents: (suspend (fromMs: Long, toMs: Long) -> List<site.anikitty.app.data.local.WatchEventEntity>)? = null,
) {
    val palette = LocalKittyPalette.current
    val stats = remember(history) { computeWatchStats(history) }
    val context = LocalContext.current
    val ratings = remember(history) { EpisodeRatings.all(context) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 960.dp)
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SpacePageHeader(
                    title = "Watch stats",
                    subtitle = "Everything tracked on this phone",
                    onBack = onBack,
                    eyebrow = "LIBRARY",
                )
            }
            if (history.isEmpty()) {
                item {
                    KittyEmptyState(
                        title = "No history yet",
                        body = "Watch an episode and your hours, streak, and top shows appear here.",
                    )
                }
                return@LazyColumn
            }
            item { StatsHero(stats) }
            if (loadEvents != null) {
                item(key = "year-recap") { YearRecapCard(history, loadEvents) }
            }
            item { StatsGrid(stats) }
            if (ratings.isNotEmpty()) {
                item { RatingsCard(ratings) }
            }
            item { ActivityCard(stats) }
            item { StatusCard(stats) }
            item { GenresCard(stats) }
            item { TopShowsCard(stats) }
            item { RecentCard(stats.recent) }
        }
    }
}

@Composable
private fun StatsHero(stats: WatchStats) {
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(26.dp), elevation = 20.dp)
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            "TOTAL WATCHED",
            style = KittyType.label,
            color = palette.muted,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${stats.episodes}",
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 46.sp,
                letterSpacing = (-1.8).sp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (stats.episodes == 1) "episode" else "episodes",
                color = palette.muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(bottom = 9.dp),
            )
        }
        Text(
            buildString {
                append("${stats.hours}h")
                if (stats.remainingMinutes > 0) append(" ${stats.remainingMinutes}m")
                append(" across ${stats.shows} show")
                if (stats.shows != 1) append("s")
            },
            color = palette.muted,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun StatsGrid(stats: WatchStats) {
    val tiles = listOf(
        "Watching" to stats.watching,
        "Completed" to stats.completed,
        "Day streak" to stats.streakDays,
        "Planned" to stats.planned,
    )
    // UI v3 stat tile: 12dp on a #1F1F1F edge, a 17/800 value over a caps label.
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { (label, value) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(KittyMono.Coal)
                            .border(1.dp, KittyMono.LineSoft, shape)
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                    ) {
                        // A count is running text, never the accent.
                        Text(
                            "$value",
                            color = KittyMono.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight(800),
                            letterSpacing = (-0.6).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            label.uppercase(),
                            style = KittyType.label,
                            color = KittyMono.Ash,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityCard(stats: WatchStats) {
    val palette = LocalKittyPalette.current
    val peak = stats.activity.maxOrNull()?.coerceAtLeast(1) ?: 1
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 12.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ACTIVITY", style = KittyType.label, color = palette.muted)
            Spacer(Modifier.weight(1f))
            Text("Last 12 weeks", color = palette.faint, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (week in 0 until ACTIVITY_DAYS / 7) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (day in 0 until 7) {
                        val count = stats.activity[week * 7 + day]
                        val alpha = if (count == 0) 0.06f else {
                            (0.18f + 0.62f * (count.toFloat() / peak)).coerceIn(0.18f, 0.85f)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(3.dp))
                                // Density, not progress: neutral white steps, never the accent.
                                .background(KittyMono.White.copy(alpha = alpha)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (stats.streakDays > 0) {
                "${stats.streakDays}-day streak · keep it going"
            } else {
                "Each square is a day with a title updated."
            },
            color = palette.faint,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun StatusCard(stats: WatchStats) {
    val palette = LocalKittyPalette.current
    val rows = listOf(
        "Watching" to stats.watching,
        "Completed" to stats.completed,
        "Planned" to stats.planned,
        "Paused" to stats.paused,
        "Dropped" to stats.dropped,
    ).filter { it.second > 0 }
    if (rows.isEmpty()) return
    val total = rows.sumOf { it.second }.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 12.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("STATUS", style = KittyType.label, color = palette.muted)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp)),
        ) {
            rows.forEachIndexed { index, (_, value) ->
                Box(
                    modifier = Modifier
                        .weight(value.toFloat() / total)
                        .fillMaxHeight()
                        .background(
                            // A status split, not progress: neutral white steps, never the accent.
                            KittyMono.White.copy(alpha = (0.9f - index * 0.15f).coerceAtLeast(0.25f)),
                        ),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        rows.forEach { (label, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = palette.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("$value", color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}


@Composable
private fun GenresCard(stats: WatchStats) {
    val palette = LocalKittyPalette.current
    if (stats.topGenres.isEmpty()) return
    val peak = stats.topGenres.maxOf { it.second }.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 12.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("TOP GENRES", style = KittyType.label, color = palette.muted)
        Spacer(Modifier.height(10.dp))
        stats.topGenres.forEach { (genre, count) ->
            Row(
                modifier = Modifier.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    genre,
                    color = palette.text,
                    fontSize = 12.sp,
                    modifier = Modifier.width(110.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyMono.Graphite),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((count.toFloat() / peak).coerceIn(0.06f, 1f))
                            // Share of the peak, not progress: neutral, never the accent.
                            .background(KittyMono.White),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "$count",
                    color = palette.faint,
                    fontSize = 11.sp,
                    modifier = Modifier.width(28.dp),
                )
            }
        }
    }
}

@Composable
private fun TopShowsCard(stats: WatchStats) {
    val palette = LocalKittyPalette.current
    if (stats.topShows.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 12.dp)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text("MOST WATCHED", style = KittyType.label, color = palette.muted)
        Spacer(Modifier.height(8.dp))
        stats.topShows.forEachIndexed { index, show ->
            Row(
                modifier = Modifier.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${index + 1}",
                    color = if (index == 0) KittyMono.White else KittyMono.Ash,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.width(22.dp),
                )
                KittyImage(
                    url = show.coverUrl,
                    contentDescription = null,
                    widthPx = 96,
                    heightPx = 144,
                    modifier = Modifier
                        .size(width = 34.dp, height = 50.dp)
                        .clip(RoundedCornerShape(7.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    show.title,
                    color = palette.text,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${show.episodes} ep",
                    color = palette.muted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun RecentCard(recent: List<WatchHistoryEntity>) {
    val palette = LocalKittyPalette.current
    if (recent.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "RECENT",
            style = KittyType.label,
            color = palette.muted,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
        )
        recent.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.03f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        entry.title,
                        color = palette.text,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Episode ${entry.episode} · ${watchedAgoLabel(entry.updatedAtEpochMs)}",
                        color = palette.muted,
                        fontSize = 11.sp,
                    )
                }
                Text(
                    entry.listStatus?.lowercase()?.replaceFirstChar { it.titlecase() } ?: "Watching",
                    color = palette.faint,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun RatingsCard(ratings: List<SavedEpisodeRating>) {
    val palette = LocalKittyPalette.current
    val average = ratings.sumOf { it.stars }.toDouble() / ratings.size
    val distribution = IntArray(5)
    ratings.forEach { rating -> distribution[(rating.stars - 1).coerceIn(0, 4)] += 1 }
    val peak = distribution.max().coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 12.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("EPISODE RATINGS", style = KittyType.label, color = palette.muted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                String.format(Locale.US, "%.1f", average),
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 34.sp,
                letterSpacing = (-1.2).sp,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "★ average",
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${ratings.size} rated",
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        for (star in 5 downTo 1) {
            val count = distribution[star - 1]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$star★",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.width(30.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(KittyMono.Graphite),
                ) {
                    if (count > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((count.toFloat() / peak.toFloat()).coerceIn(0.04f, 1f))
                                // A rating histogram, not progress: neutral, never the accent.
                                .background(KittyMono.White),
                        )
                    }
                }
                Text(
                    "$count",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .width(34.dp)
                        .padding(start = 8.dp),
                )
            }
        }
    }
}

private fun watchedAgoLabel(epochMs: Long): String {
    if (epochMs <= 0L) return "not watched"
    val minutes = ((System.currentTimeMillis() - epochMs).coerceAtLeast(0L)) / 60_000L
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 60 * 24 -> "${minutes / 60}h ago"
        else -> "${minutes / (60 * 24)}d ago"
    }
}
