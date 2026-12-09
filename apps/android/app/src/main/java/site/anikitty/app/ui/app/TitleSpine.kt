// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.anilist.AnimePerson
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.anilist.NextAiring
import site.anikitty.app.ui.components.HeroBanner
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.sharedPoster
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Shared rows for the phone title page. The hero, watch action and tab dock
 * live in TitleInfoTabs.kt; these are the schedule, cast, fact and poster
 * sections the tabs reuse. Every section hides itself when the app has no
 * real data for it.
 */

private val SpineCardShape = RoundedCornerShape(KittyRadius.sm)
private val SpinePill = RoundedCornerShape(KittyRadius.pill)

/** Flat hairline card: #101010 fill, #292929 edge, 6dp radius. */
private fun Modifier.spineCard(): Modifier = this
    .clip(SpineCardShape)
    .background(KittyMono.Coal)
    .border(1.dp, KittyMono.Line, SpineCardShape)

@Immutable
internal data class SpinePoster(
    val id: Int,
    val title: String,
    val image: String?,
    val caption: String?,
    val onClick: () -> Unit,
)

@Immutable
internal data class SpineFact(val label: String, val value: String)

/** Outline pills, centred, scrolling sideways when they overflow. */
@Composable
internal fun SpineChipRow(
    labels: List<String>,
    onClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    centered: Boolean = true,
) {
    if (labels.isEmpty()) return
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEach { label ->
                Text(
                    label,
                    style = KittyType.chip.copy(fontWeight = KittyType.cardTitle.fontWeight),
                    color = palette.text,
                    maxLines = 1,
                    modifier = Modifier
                        .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
                        .defaultMinSize(minHeight = 32.dp)
                        .clip(SpinePill)
                        .border(1.dp, KittyMono.Line, SpinePill)
                        .then(if (onClick != null) Modifier.spacePress { onClick(label) } else Modifier)
                        .padding(horizontal = KittySpace.smd, vertical = 7.dp),
                )
            }
        }
    }
}

/** Subtle "new episode" line: a green dot plus quiet copy, never a banner. */
@Composable
internal fun SpineNewEpisodeLine(text: String) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .padding(top = KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(KittyGreen),
        )
        Spacer(Modifier.width(KittySpace.sm))
        Text(text, style = KittyType.meta, color = palette.text)
    }
}

@Composable
internal fun SpineSectionHead(title: String, trailing: String? = null) {
    val palette = LocalKittyPalette.current
    Column {
        // One hairline per section: the page reads as stacked blocks, not one long scroll.
        Box(
            Modifier
                .padding(horizontal = KittySpace.md)
                .padding(top = KittySpace.lg)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(palette.hairline),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KittySpace.md)
                .padding(top = KittySpace.mdl, bottom = KittySpace.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = KittyType.section, color = palette.text, modifier = Modifier.weight(1f))
            trailing?.let { Text(it, style = KittyType.meta, color = palette.muted) }
        }
    }
}

/** Upcoming episodes from AniList's airing schedule, with MAL's broadcast slot as a note. */
@Composable
internal fun SpineSchedule(rows: List<NextAiring>, broadcast: String?) {
    if (rows.isEmpty() && broadcast.isNullOrBlank()) return
    val palette = LocalKittyPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val day = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()) }
    val time = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    Column {
        SpineSectionHead("Schedule")
        Column(
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .fillMaxWidth()
                .spineCard(),
        ) {
            rows.forEachIndexed { index, row ->
                val at = Instant.ofEpochSecond(row.airingAtEpochSec).atZone(zone)
                if (index > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(KittyMono.LineSoft),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KittySpace.smd, vertical = KittySpace.smd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
                ) {
                    Text(
                        "EP ${row.episode}",
                        style = KittyType.chip,
                        color = if (index == 0) Color.Black else palette.text,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(SpinePill)
                            .then(
                                if (index == 0) {
                                    Modifier.background(Color.White)
                                } else {
                                    Modifier.border(1.dp, KittyMono.Line, SpinePill)
                                },
                            )
                            .padding(horizontal = KittySpace.smd, vertical = 6.dp),
                    )
                    Text(
                        "${day.format(at)} · ${time.format(at)}",
                        style = KittyType.cardTitle,
                        color = palette.text,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        spineCountdown(row.airingAtEpochSec),
                        style = KittyType.meta,
                        color = if (index == 0) KittyGreen else palette.muted,
                        maxLines = 1,
                    )
                }
            }
            // Weekly slot from MAL, shown in Japan time and in the viewer's own time.
            if (!broadcast.isNullOrBlank()) {
                if (rows.isNotEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(KittyMono.LineSoft),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KittySpace.smd, vertical = KittySpace.smd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
                ) {
                    Text("Broadcast", style = KittyType.meta, color = palette.muted, maxLines = 1)
                    Text(
                        broadcast,
                        style = KittyType.meta,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Horizontal cast cards: character art, character name, Japanese voice actor in grey. */
@Composable
internal fun SpineCastRow(people: List<AnimePerson>, onOpen: (AnimePerson) -> Unit) {
    if (people.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column {
        SpineSectionHead("Cast")
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(people.distinctBy { "cast-${it.id}-${it.name}" }, key = { "cast-${it.id}-${it.name}" }, contentType = { "cast" }) { person ->
                Column(
                    modifier = Modifier
                        .width(112.dp)
                        .spineCard()
                        .spacePress { onOpen(person) },
                ) {
                    KittyImage(
                        url = person.imageUrl,
                        contentDescription = person.name,
                        widthPx = 300,
                        heightPx = 380,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.8f),
                    )
                    Column(Modifier.padding(horizontal = KittySpace.sm, vertical = KittySpace.sm)) {
                        Text(
                            person.name,
                            style = KittyType.cardTitle,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            person.voiceActor?.trim()?.takeIf { it.isNotEmpty() } ?: "",
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = KittySpace.xxs),
                        )
                    }
                }
            }
        }
    }
}

/** Compact label/value card used by Crew and About. Empty rows never reach it. */
@Composable
internal fun SpineFactCard(title: String, facts: List<SpineFact>, modifier: Modifier = Modifier) {
    if (facts.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(modifier) {
        SpineSectionHead(title)
        Column(
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .fillMaxWidth()
                .spineCard(),
        ) {
            facts.forEachIndexed { index, fact ->
                if (index > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KittySpace.smd)
                            .height(1.dp)
                            .background(KittyMono.LineSoft),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KittySpace.smd, vertical = KittySpace.smd),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        fact.label,
                        style = KittyType.meta,
                        color = palette.muted,
                        maxLines = 1,
                        modifier = Modifier.width(128.dp),
                    )
                    Text(
                        fact.value,
                        style = KittyType.cardTitle,
                        color = palette.text,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Related / recommendation lane: 16:10 art tiles with title and caption, as in the preview. */
@Composable
internal fun SpinePosterRow(title: String, cards: List<SpinePoster>) {
    if (cards.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column {
        SpineSectionHead(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(cards.distinctBy { "${title}-${it.id}" }, key = { "${title}-${it.id}" }, contentType = { "poster" }) { card ->
                Column(
                    modifier = Modifier
                        .width(112.dp)
                        .clip(SpineCardShape)
                        .spacePress(card.onClick),
                ) {
                    KittyImage(
                        url = card.image,
                        contentDescription = card.title,
                        widthPx = 240,
                        heightPx = 340,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .sharedPoster(card.id)
                            .fillMaxWidth()
                            .aspectRatio(0.7f)
                            .clip(SpineCardShape)
                            .border(1.dp, KittyMono.Line, SpineCardShape),
                    )
                    Text(
                        card.title,
                        style = KittyType.cardTitle,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = KittySpace.sm),
                    )
                    card.caption?.takeIf { it.isNotBlank() }?.let { caption ->
                        Text(
                            caption,
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = KittySpace.xxs),
                        )
                    }
                }
            }
        }
    }
}

/** Themes: MAL themes plus AniList tags, as quiet outline pills. */
@Composable
internal fun SpineThemes(labels: List<String>) {
    if (labels.isEmpty()) return
    Column {
        SpineSectionHead("Themes")
        SpineChipRow(labels = labels, onClick = null, centered = false)
    }
}

/**
 * Crew rows from AniList staff roles and main studios. Only "Director" proper
 * (not episode/sound/art directors) and "Series Composition" count.
 */
internal fun spineCrewFacts(detail: AnimeSummary): List<SpineFact> {
    fun rolesOf(match: (String) -> Boolean): String? = detail.staff
        .filter { person ->
            val role = person.role?.substringBefore(" (")?.trim().orEmpty()
            role.isNotEmpty() && match(role)
        }
        .map { it.name }
        .distinct()
        .take(2)
        .joinToString(", ")
        .takeIf { it.isNotBlank() }
    val directorRoles = setOf("director", "chief director", "series director")
    return listOfNotNull(
        detail.studios.filter { it.isNotBlank() }.distinct().take(2).joinToString(", ")
            .takeIf { it.isNotBlank() }?.let { SpineFact("Studio", it) },
        rolesOf { it.lowercase(Locale.US) in directorRoles }?.let { SpineFact("Director", it) },
        rolesOf { it.equals("Series Composition", ignoreCase = true) }?.let { SpineFact("Series composition", it) },
    )
}

/**
 * Themes from the existing matching: MAL themes/demographics already filtered
 * against AniList genres in withTenrai, then AniList tags that are neither a
 * genre nor a MAL theme. Same normalisation as TenraiMerge.
 */
internal fun spineThemeLabels(detail: AnimeSummary, limit: Int = 10): List<String> {
    fun norm(text: String) = text.lowercase(Locale.US).filter { it.isLetterOrDigit() }
    val genreKeys = detail.genres.map(::norm).toSet()
    val seen = HashSet<String>()
    return (detail.malThemes + detail.tags)
        .map { it.trim() }
        .filter { it.isNotEmpty() && norm(it) !in genreKeys && seen.add(norm(it)) }
        .take(limit)
}

internal fun spineCountdown(epochSec: Long): String {
    val left = (epochSec - System.currentTimeMillis() / 1000L).coerceAtLeast(0L)
    val days = left / 86_400
    val hours = (left % 86_400) / 3_600
    val mins = (left % 3_600) / 60
    return when {
        days > 0 -> "in ${days}d ${hours}h"
        hours > 0 -> "in ${hours}h ${mins}m"
        else -> "in ${mins}m"
    }
}

/**
 * Four stat callouts under the watch button: the numbers a page is judged on, big and
 * tight, separated by hairlines. Only real values are passed in, so nothing is invented.
 */
@Composable
internal fun SpineStatRow(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    if (stats.isEmpty()) return
    val palette = LocalKittyPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .padding(top = KittySpace.mdl)
            .clip(RoundedCornerShape(KittyRadius.sm))
            .border(0.5.dp, palette.hairline, RoundedCornerShape(KittyRadius.sm))
            .padding(vertical = KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stats.take(4).forEachIndexed { index, (value, label) ->
            if (index > 0) {
                Box(
                    Modifier
                        .padding(horizontal = KittySpace.smd)
                        .width(0.5.dp)
                        .height(28.dp)
                        .background(palette.hairline),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    value,
                    style = KittyType.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = palette.text,
                    maxLines = 1,
                )
                Text(
                    label.uppercase(),
                    style = KittyType.label,
                    color = palette.muted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
