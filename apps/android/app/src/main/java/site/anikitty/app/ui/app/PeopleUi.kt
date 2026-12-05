// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.tenrai.PersonFact
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.ShimmerBox

/*
 * Building blocks shared by the person, character and TMDB person pages:
 * black page, hairline 6dp cards with a #292929 edge, white pills and
 * monochrome icons. Every block hides itself when it has nothing to show.
 */

internal enum class RoleLayout { Rows, List, Grid }

private val cardShape = RoundedCornerShape(KittyRadius.xs)

internal fun Modifier.peopleCard(): Modifier =
    this.clip(cardShape)
        .background(KittyMono.Coal)
        .border(1.dp, KittyMono.Line, cardShape)

/** Circle back button plus a title (and optional small avatar) for people pages. */
@Composable
internal fun PeopleTopBar(
    title: String,
    subtitle: String? = null,
    avatarUrl: String? = null,
    onBack: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = KittySpace.smd, vertical = KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PeopleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
        Spacer(Modifier.width(KittySpace.smd))
        if (avatarUrl != null) {
            KittyImage(
                url = avatarUrl,
                contentDescription = null,
                widthPx = 96,
                heightPx = 96,
                modifier = Modifier.size(32.dp).clip(CircleShape),
            )
            Spacer(Modifier.width(KittySpace.sm))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = KittyType.section, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = KittyType.meta, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun PeopleIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .border(1.dp, KittyMono.Line, CircleShape)
            .spacePress(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(20.dp))
    }
}

/** A tag in the hero: the first is a filled white pill, the rest are outlines. */
internal data class PeopleTag(val label: String, val icon: ImageVector? = null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeopleHero(
    photoUrl: String?,
    name: String,
    nativeName: String?,
    secondaryName: String?,
    tags: List<PeopleTag>,
    portrait: Boolean = true,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
        verticalAlignment = Alignment.Top,
    ) {
        KittyImage(
            url = photoUrl,
            contentDescription = name,
            widthPx = 336,
            heightPx = 450,
            modifier = Modifier
                .width(112.dp)
                .height(if (portrait) 150.dp else 112.dp)
                .clip(cardShape)
                .border(1.dp, KittyMono.Line, cardShape),
        )
        Spacer(Modifier.width(KittySpace.md))
        Column(Modifier.weight(1f)) {
            Text(name, style = KittyType.heading, color = palette.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (!nativeName.isNullOrBlank()) {
                Text(nativeName, style = KittyType.body, color = palette.text, modifier = Modifier.padding(top = KittySpace.xs))
            }
            if (!secondaryName.isNullOrBlank() && secondaryName != name) {
                Text(secondaryName, style = KittyType.meta, color = palette.muted, modifier = Modifier.padding(top = KittySpace.xxs))
            }
            if (tags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = KittySpace.smd),
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                    verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
                ) {
                    tags.forEachIndexed { index, tag -> PeoplePill(tag.label, tag.icon, filled = index == 0) }
                }
            }
        }
    }
}

@Composable
internal fun PeoplePill(
    label: String,
    icon: ImageVector? = null,
    filled: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.pill)
    val base = Modifier
        .clip(shape)
        .then(if (filled) Modifier.background(KittyMono.White) else Modifier.border(1.dp, KittyMono.Line, shape))
        .then(if (onClick != null) Modifier.spacePress(onClick) else Modifier)
        .padding(horizontal = KittySpace.smd, vertical = 6.dp)
    Row(base, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (filled) KittyMono.Black else palette.text, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = KittyType.chip, color = if (filled) KittyMono.Black else palette.text, maxLines = 1)
    }
}

/** Big white primary action plus an optional outline action, both with icons. */
@Composable
internal fun PeopleActions(
    primary: String?,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
    secondary: String? = null,
    secondaryIcon: ImageVector = Icons.AutoMirrored.Outlined.OpenInNew,
    onSecondary: (() -> Unit)? = null,
) {
    if (primary == null && (secondary == null || onSecondary == null)) return
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.pill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        if (primary != null) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(shape)
                    .background(KittyMono.White)
                    .spacePress(onPrimary),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(primaryIcon, contentDescription = null, tint = KittyMono.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(KittySpace.sm))
                Text(primary, style = KittyType.cardTitle, color = KittyMono.Black)
            }
        }
        if (secondary != null && onSecondary != null) {
            Row(
                modifier = Modifier
                    .then(if (primary == null) Modifier.weight(1f) else Modifier)
                    .height(48.dp)
                    .clip(shape)
                    .border(1.dp, KittyMono.Line, shape)
                    .spacePress(onSecondary)
                    .padding(horizontal = KittySpace.md),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(secondaryIcon, contentDescription = null, tint = palette.text, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(KittySpace.sm))
                Text(secondary, style = KittyType.cardTitle, color = palette.text, maxLines = 1)
            }
        }
    }
}

/** Equal columns of big numbers in one hairline card. */
@Composable
internal fun PeopleStatStrip(stats: List<SpineFact>) {
    if (stats.isEmpty()) return
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm)
            .peopleCard()
            .padding(vertical = KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stats.take(5).forEachIndexed { index, stat ->
            if (index > 0) {
                Box(Modifier.width(1.dp).height(28.dp).background(KittyMono.Line))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stat.value, style = KittyType.section, color = palette.text, maxLines = 1)
                Text(stat.label, style = KittyType.meta, color = palette.muted, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Text tabs with a white underline on the selected one. */
@Composable
internal fun PeopleTabs(tabs: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    if (tabs.size < 2) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = KittySpace.sm),
        ) {
            tabs.forEach { (key, label) ->
                val on = key == selected
                Column(
                    modifier = Modifier
                        .spacePress { onSelect(key) }
                        .padding(horizontal = KittySpace.sm, vertical = KittySpace.smd),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(label, style = KittyType.cardTitle, color = if (on) palette.text else palette.muted)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .width(if (on) 56.dp else 0.dp)
                            .height(2.dp)
                            .background(if (on) KittyMono.White else KittyMono.Black),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
    }
}

/** Two-column label/value grid with hairlines between rows. */
@Composable
internal fun PeopleFactGrid(facts: List<PersonFact>) {
    if (facts.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = KittySpace.md)) {
        facts.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = KittySpace.sm)) {
                pair.forEach { fact ->
                    Column(Modifier.weight(1f).padding(end = KittySpace.sm)) {
                        Text(fact.label.uppercase(), style = KittyType.label, color = palette.muted)
                        Text(
                            fact.value,
                            style = KittyType.cardTitle,
                            color = palette.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = KittySpace.xxs),
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeoplePillFlow(labels: List<String>) {
    if (labels.isEmpty()) return
    FlowRow(
        modifier = Modifier.padding(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        labels.forEach { PeoplePill(it) }
    }
}

/** Prose clamped to [maxLines] with a "Read more" toggle when it overflows. */
@Composable
internal fun PeopleProse(text: String, maxLines: Int = 5) {
    if (text.isBlank()) return
    val palette = LocalKittyPalette.current
    var open by remember(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = KittySpace.md)) {
        Text(
            text,
            style = KittyType.body,
            color = palette.muted,
            maxLines = if (open) Int.MAX_VALUE else maxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow) overflows = true },
        )
        if (overflows || open) {
            Text(
                if (open) "Show less" else "Read more",
                style = KittyType.cardTitle,
                color = palette.text,
                modifier = Modifier
                    .padding(top = KittySpace.sm)
                    .spacePress { open = !open },
            )
        }
    }
}

/** Small status pill for a title's library state, with a monochrome icon. */
@Composable
internal fun LibraryStatePill(label: String, progress: String? = null) {
    val icon = when (label) {
        "Completed" -> Icons.Outlined.Check
        "Planned" -> Icons.Outlined.BookmarkBorder
        else -> Icons.Outlined.PlayArrow
    }
    val text = if (progress != null && (label == "Watching" || label == "Rewatching")) progress else label
    PeoplePill(text, icon, filled = label == "Watching" || label == "Rewatching")
}

/** Rows / List / Grid switch: three monochrome icon buttons in one pill. */
@Composable
internal fun RoleLayoutSwitch(selected: RoleLayout, onSelect: (RoleLayout) -> Unit) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.pill)
    Row(
        modifier = Modifier
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .padding(KittySpace.xs),
    ) {
        listOf(
            RoleLayout.Rows to Icons.Outlined.ViewAgenda,
            RoleLayout.List to Icons.AutoMirrored.Outlined.ViewList,
            RoleLayout.Grid to Icons.Outlined.GridView,
        ).forEach { (layout, icon) ->
            val on = layout == selected
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 32.dp)
                    .clip(shape)
                    .background(if (on) KittyMono.White else KittyMono.Black)
                    .spacePress { onSelect(layout) }
                    .semantics { contentDescription = "${layout.name} layout" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (on) KittyMono.Black else palette.text, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Poster with a round character badge in the corner. */
@Composable
internal fun PosterWithBadge(
    posterUrl: String?,
    badgeUrl: String?,
    width: Dp,
    height: Dp,
    badge: Dp = 36.dp,
    contentDescription: String? = null,
) {
    Box(Modifier.width(width).height(height + badge / 3)) {
        KittyImage(
            url = posterUrl,
            contentDescription = contentDescription,
            widthPx = 300,
            heightPx = 450,
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(cardShape)
                .border(1.dp, KittyMono.Line, cardShape),
        )
        if (badgeUrl != null) {
            KittyImage(
                url = badgeUrl,
                contentDescription = null,
                widthPx = 120,
                heightPx = 120,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-4).dp)
                    .size(badge)
                    .clip(CircleShape)
                    .border(2.dp, KittyMono.Black, CircleShape),
            )
        }
    }
}

/** Small MAIN / SUP flag. */
@Composable
internal fun RoleFlag(role: String?) {
    val label = when {
        role.equals("Main", true) -> "MAIN"
        role.equals("Supporting", true) -> "SUP"
        else -> return
    }
    val main = label == "MAIN"
    val shape = RoundedCornerShape(4.dp)
    Text(
        label,
        style = KittyType.label,
        color = if (main) KittyMono.Black else KittyMono.Silver,
        modifier = Modifier
            .clip(shape)
            .then(if (main) Modifier.background(KittyMono.White) else Modifier.border(1.dp, KittyMono.Line, shape))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** Horizontal bars for "position: count" or "studio: count". */
@Composable
internal fun PeopleCountBars(rows: List<Pair<String, Int>>, unit: String) {
    if (rows.isEmpty()) return
    val palette = LocalKittyPalette.current
    val max = rows.maxOf { it.second }.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .peopleCard()
            .padding(KittySpace.smd),
        verticalArrangement = Arrangement.spacedBy(KittySpace.smd),
    ) {
        rows.forEach { (label, count) ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = KittyType.cardTitle, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("$count $unit", style = KittyType.meta, color = palette.muted)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(KittyMono.Graphite)) {
                    Box(
                        Modifier
                            .fillMaxWidth(count.toFloat() / max)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(KittyMono.White),
                    )
                }
            }
        }
    }
}

/** Titles-per-year bars; tapping a bar selects that year (tap again to clear). */
@Composable
internal fun PeopleYearChart(years: List<Pair<Int, Int>>, selected: Int?, onSelect: (Int?) -> Unit) {
    if (years.size < 2) return
    val palette = LocalKittyPalette.current
    val shown = years.takeLast(30)
    // Scale to the bars on screen, so a busy early decade cut off the left does not flatten the rest.
    val max = shown.maxOf { it.second }.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .peopleCard()
            .padding(KittySpace.smd),
    ) {
        Box(Modifier.fillMaxWidth().height(88.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                shown.forEach { (year, count) ->
                    val on = selected == null || selected == year
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .spacePress { onSelect(if (selected == year) null else year) }
                            .semantics { contentDescription = "$year: $count titles" },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((count.toFloat() / max).coerceAtLeast(if (count > 0) 0.06f else 0.02f))
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(if (on && count > 0) KittyMono.White else KittyMono.Graphite),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = KittySpace.xs)) {
            Text(shown.first().first.toString(), style = KittyType.meta, color = palette.muted, modifier = Modifier.weight(1f))
            if (selected != null) {
                Text("$selected", style = KittyType.meta, color = palette.text, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
            Text(shown.last().first.toString(), style = KittyType.meta, color = palette.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
    }
}

/** Round avatars lane, e.g. "Worked together" or "Voiced by". */
internal data class PeopleFace(val id: Int, val name: String, val imageUrl: String?, val caption: String?)

@Composable
internal fun PeopleFaceLane(faces: List<PeopleFace>, onOpen: (Int) -> Unit) {
    if (faces.isEmpty()) return
    val palette = LocalKittyPalette.current
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
    ) {
        items(faces.distinctBy { it.id }, key = { it.id }) { face ->
            Column(
                modifier = Modifier.width(76.dp).spacePress { onOpen(face.id) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                KittyImage(
                    url = face.imageUrl,
                    contentDescription = face.name,
                    widthPx = 200,
                    heightPx = 200,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(1.dp, KittyMono.Line, CircleShape),
                )
                Text(
                    face.name,
                    style = KittyType.meta,
                    color = palette.text,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = KittySpace.xs),
                )
                if (!face.caption.isNullOrBlank()) {
                    Text(face.caption, style = KittyType.label, color = palette.muted, maxLines = 1)
                }
            }
        }
    }
}

/** Horizontal photo strip; tap opens the photo big. */
@Composable
internal fun PeoplePhotoStrip(urls: List<String>, onOpen: (String) -> Unit) {
    if (urls.isEmpty()) return
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        items(urls.distinct(), key = { it }) { url ->
            KittyImage(
                url = url,
                contentDescription = "Photo",
                widthPx = 300,
                heightPx = 420,
                modifier = Modifier
                    .width(96.dp)
                    .height(132.dp)
                    .clip(cardShape)
                    .border(1.dp, KittyMono.Line, cardShape)
                    .spacePress { onOpen(url) },
            )
        }
    }
}

/** Link-outs card: each row has a label, detail and an open icon. */
internal data class PeopleLinkRow(val label: String, val detail: String, val url: String)

@Composable
internal fun PeopleLinks(links: List<PeopleLinkRow>, onOpenUrl: (String) -> Unit) {
    if (links.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .peopleCard(),
    ) {
        links.forEachIndexed { index, link ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .spacePress { onOpenUrl(link.url) }
                    .padding(horizontal = KittySpace.smd, vertical = KittySpace.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(link.label, style = KittyType.cardTitle, color = palette.text)
                    Text(link.detail, style = KittyType.meta, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open ${link.label}", tint = palette.text, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** One wide hairline card: image, title, subtitle, and an action label. */
@Composable
internal fun PeopleMatchCard(
    imageUrl: String?,
    title: String,
    subtitle: String,
    action: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .peopleCard()
            .spacePress(onClick)
            .padding(KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = imageUrl,
            contentDescription = null,
            widthPx = 144,
            heightPx = 192,
            modifier = Modifier.width(48.dp).height(64.dp).clip(cardShape),
        )
        Spacer(Modifier.width(KittySpace.smd))
        Column(Modifier.weight(1f)) {
            Text(title, style = KittyType.cardTitle, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = KittyType.meta, color = palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(KittySpace.sm))
        PeoplePill(action, icon)
    }
}

/** "Title" poster lane used by Notable roles, Known for and Appears in. */
internal data class PeoplePosterItem(
    val key: String,
    val title: String,
    val caption: String?,
    val posterUrl: String?,
    val badgeUrl: String?,
    val flag: String? = null,
    val onClick: (() -> Unit)?,
)

@Composable
internal fun PeoplePosterLane(items: List<PeoplePosterItem>) {
    if (items.isEmpty()) return
    val palette = LocalKittyPalette.current
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = KittySpace.md),
        horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
    ) {
        items(items.distinctBy { it.key }, key = { it.key }) { item ->
            Column(
                Modifier
                    .width(104.dp)
                    .then(item.onClick?.let { Modifier.spacePress(it) } ?: Modifier),
            ) {
                PosterWithBadge(item.posterUrl, item.badgeUrl, 104.dp, 148.dp, contentDescription = item.title)
                Text(
                    item.title,
                    style = KittyType.meta,
                    color = palette.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = KittySpace.xs),
                )
                if (!item.caption.isNullOrBlank()) {
                    Text(item.caption, style = KittyType.label, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (item.flag != null) {
                    Spacer(Modifier.height(KittySpace.xs))
                    RoleFlag(item.flag)
                }
            }
        }
    }
}

/** Compact counts: 6300 -> "6.3K". */
internal fun peopleCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", value / 1_000_000.0).replace(".0M", "M")
    value >= 10_000 -> "${value / 1_000}K"
    value >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", value / 1_000.0).replace(".0K", "K")
    else -> value.toString()
}

/** "12h 40m" from milliseconds; null under a minute. */
internal fun peopleWatchTime(ms: Long): String? {
    val minutes = ms / 60_000L
    if (minutes <= 0) return null
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

/** "8 Sep 1980" from an ISO date. */
internal fun peopleDate(iso: String?): String? {
    val date = site.anikitty.app.data.tenrai.isoDate(iso) ?: return null
    val month = date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
    return "${date.dayOfMonth} $month ${date.year}"
}

/** Skeleton while a person or character page loads; an error card with Retry when it fails. */
@Composable
internal fun PeoplePageState(loading: Boolean, what: String, onRetry: () -> Unit) {
    if (!loading) {
        KittyEmptyState(
            title = "Couldn't load this $what",
            body = "Check your connection, then try again.",
            actionLabel = "Retry",
            onAction = onRetry,
            modifier = Modifier.padding(KittySpace.md),
        )
        return
    }
    val bar = RoundedCornerShape(KittyRadius.xs)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm)
            .semantics { contentDescription = "Loading $what" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(Modifier.size(96.dp).clip(CircleShape))
            Spacer(Modifier.width(KittySpace.md))
            Column(Modifier.weight(1f)) {
                ShimmerBox(Modifier.fillMaxWidth(0.7f).height(20.dp).clip(bar))
                Spacer(Modifier.height(KittySpace.sm))
                ShimmerBox(Modifier.fillMaxWidth(0.45f).height(12.dp).clip(bar))
            }
        }
        Spacer(Modifier.height(KittySpace.lg))
        repeat(5) {
            PeopleRowSkeleton()
            Spacer(Modifier.height(KittySpace.sm))
        }
    }
}

/** One list row placeholder: square thumb and two text lines, in the hairline card shape. */
@Composable
internal fun PeopleRowSkeleton() {
    val bar = RoundedCornerShape(KittyRadius.xs)
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        ShimmerBox(Modifier.size(44.dp).clip(bar))
        Spacer(Modifier.width(KittySpace.smd))
        Column(Modifier.weight(1f)) {
            ShimmerBox(Modifier.fillMaxWidth(0.55f).height(12.dp).clip(bar))
            Spacer(Modifier.height(KittySpace.sm))
            ShimmerBox(Modifier.fillMaxWidth(0.3f).height(10.dp).clip(bar))
        }
    }
}
