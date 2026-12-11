// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.mediaFormatLabel
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyErrorState

/**
 * Everything announced but not aired yet. Lives outside Home so the home
 * shelves stay about what you can watch right now.
 */
@Composable
fun UpcomingPage(
    load: suspend () -> List<Pair<AnimeSummary, String>>,
    onOpen: (AnimeSummary) -> Unit,
    onPlan: (AnimeSummary) -> Unit = {},
    plannedIds: Set<Int> = emptySet(),
    onBack: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    var items by remember { mutableStateOf<List<Pair<AnimeSummary, String>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var planned by remember(plannedIds) { mutableStateOf(plannedIds) }
    var formatFilter by remember { mutableStateOf("all") }

    LaunchedEffect(reloadKey) {
        items = null
        val result = runCatching { load() }
        failed = result.isFailure
        items = result.getOrDefault(emptyList())
    }

    val visible = remember(items, formatFilter) {
        val all = items.orEmpty()
        if (formatFilter == "all") {
            all
        } else {
            all.filter { it.first.format.equals(formatFilter, ignoreCase = true) }
        }
    }
    val groups = remember(visible) { groupUpcoming(visible) }
    val formatCounts = remember(items) {
        items.orEmpty()
            .groupingBy { it.first.format?.uppercase().orEmpty() }
            .eachCount()
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 1000.dp)
            .background(palette.page),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        item(key = "upcoming-header") {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                SpacePageHeader(
                    title = "Upcoming",
                    subtitle = "Announced and not aired yet",
                    onBack = onBack,
                    eyebrow = "NEXT",
                )
            }
        }
        item(key = "upcoming-filters") {
            val total = items.orEmpty().size
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "all" to "All $total",
                    "TV" to "TV ${formatCounts["TV"] ?: 0}",
                    "MOVIE" to "Movies ${formatCounts["MOVIE"] ?: 0}",
                    "ONA" to "ONA ${formatCounts["ONA"] ?: 0}",
                ).forEach { (value, label) ->
                    SpaceChip(
                        label = label,
                        selected = formatFilter.equals(value, ignoreCase = true),
                        onClick = { formatFilter = value },
                    )
                }
            }
        }

        when {
            items == null -> item(key = "upcoming-loading") {
                UpcomingNote("Checking what has been announced…")
            }

            groups.isEmpty() -> item(key = "upcoming-empty") {
                if (failed) {
                    KittyErrorState(
                        title = "Couldn't reach the catalog",
                        body = "Check your connection and try again.",
                        onRetry = { reloadKey++ },
                    )
                } else if (formatFilter != "all") {
                    KittyEmptyState(
                        title = "Nothing in this format",
                        body = "Nothing announced in this format yet.",
                        actionLabel = "Show all",
                        onAction = { formatFilter = "all" },
                    )
                } else {
                    KittyEmptyState(
                        title = "Nothing announced yet",
                        body = "New seasons appear here first.",
                    )
                }
            }

            else -> groups.forEach { (month, rows) ->
                item(key = "month-$month") {
                    UpcomingMonthHeader(month, rows.size)
                }
                items(rows.distinctBy { it.first.id }, key = { it.first.id }) { entry ->
                    UpcomingRow(
                        anime = entry.first,
                        date = entry.second,
                        planned = entry.first.id in planned,
                        onOpen = onOpen,
                        onPlan = { anime ->
                            if (anime.id !in planned) {
                                planned = planned + anime.id
                                onPlan(anime)
                            }
                        },
                    )
                }
            }
        }
    }
    }
}

private val upcomingMonths = mapOf(
    "Jan" to "January",
    "Feb" to "February",
    "Mar" to "March",
    "Apr" to "April",
    "May" to "May",
    "Jun" to "June",
    "Jul" to "July",
    "Aug" to "August",
    "Sep" to "September",
    "Oct" to "October",
    "Nov" to "November",
    "Dec" to "December",
)

private fun monthLabel(raw: String): String {
    val label = raw.trim()
    if (label.isEmpty()) return "Date to be announced"
    upcomingMonths[label.take(3)]?.let { return it }
    return if (label.equals("Soon", ignoreCase = true)) "Date to be announced" else "Coming soon"
}

internal fun groupUpcoming(
    items: List<Pair<AnimeSummary, String>>,
): List<Pair<String, List<Pair<AnimeSummary, String>>>> {
    if (items.isEmpty()) return emptyList()
    val order = mutableListOf<String>()
    val buckets = linkedMapOf<String, MutableList<Pair<AnimeSummary, String>>>()
    items.forEach { entry ->
        val month = monthLabel(entry.second)
        val bucket = buckets.getOrPut(month) {
            order += month
            mutableListOf()
        }
        bucket += entry
    }
    return order.mapNotNull { month -> buckets[month]?.let { month to it } }
}

internal fun upcomingMetaLine(anime: AnimeSummary): String = listOfNotNull(
    anime.format?.let { mediaFormatLabel(it) ?: it },
    anime.episodes?.takeIf { it > 0 }?.let { "$it episodes" },
    anime.season?.takeIf { it.isNotBlank() }?.let { season ->
        anime.seasonYear?.let { year -> "$season $year" } ?: season
    } ?: anime.seasonYear?.let { "$it" },
    anime.scoreLabel()?.let { "★ $it" },
).joinToString(" · ")

@Composable
private fun UpcomingMonthHeader(month: String, count: Int) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = month.uppercase(),
            color = palette.muted,
            style = KittyType.label,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$count",
            color = palette.faint,
            style = KittyType.label,
        )
    }
}

@Composable
private fun UpcomingRow(
    anime: AnimeSummary,
    date: String,
    planned: Boolean,
    onOpen: (AnimeSummary) -> Unit,
    onPlan: (AnimeSummary) -> Unit,
) {
    val palette = LocalKittyPalette.current
    // UI v3 poster treatment: 8dp art on a 1dp #292929 edge.
    val artShape = RoundedCornerShape(KittyRadius.poster)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onOpen(anime) }
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = anime.coverImageUrl,
            contentDescription = null,
            widthPx = 240,
            heightPx = 340,
            modifier = Modifier
                .size(width = 58.dp, height = 82.dp)
                .clip(artShape)
                .border(1.dp, KittyMono.Line, artShape),
        )
        Spacer(modifier = Modifier.width(KittySpace.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = anime.title,
                color = palette.text,
                style = KittyType.cardTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = upcomingMetaLine(anime)
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    color = KittyMono.Ash,
                    style = KittyType.meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(KittySpace.sm))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = date,
                color = palette.text,
                style = KittyType.label,
            )
            Spacer(modifier = Modifier.height(6.dp))
            UpcomingPlanChip(
                planned = planned,
                onClick = { onPlan(anime) },
            )
        }
    }
}

@Composable
private fun UpcomingPlanChip(planned: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    // UI v3 ghost: 1dp #292929, 12.5/650 Silver label, 48dp target. "Planned" is
    // a state rather than an action, so it only lifts the label to white.
    Text(
        text = if (planned) "Planned" else "+ Plan",
        color = if (planned) KittyMono.White else KittyMono.Silver,
        style = KittyType.button,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .then(if (planned) Modifier else Modifier.spacePress(onClick))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun UpcomingNote(text: String, action: (() -> Unit)? = null, actionLabel: String = "Try again") {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            color = KittyMono.Silver,
            style = KittyType.body,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 32.dp, bottom = 12.dp),
        )
        if (action != null) {
            val shape = RoundedCornerShape(KittyRadius.button)
            Text(
                text = actionLabel,
                color = KittyMono.Silver,
                style = KittyType.button,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(shape)
                    .border(1.dp, KittyMono.Line, shape)
                    .spacePress(action)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
