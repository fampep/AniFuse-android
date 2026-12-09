// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.tenrai.MalRelation
import site.anikitty.app.data.tenrai.TenraiCharacter
import site.anikitty.app.data.tenrai.TenraiNews
import site.anikitty.app.data.tenrai.TenraiStack
import site.anikitty.app.data.tenrai.TenraiStaffEntry
import site.anikitty.app.data.tenrai.TenraiStaffGroup
import site.anikitty.app.data.tenrai.TenraiTrend
import site.anikitty.app.data.tenrai.tenraiDubLanguages
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import java.util.Locale
import kotlin.math.abs

/*
 * Metadata sections added with the Tenrai (public MAL data) + TMDB pass.
 * Every section takes data that is already loaded and draws nothing when it
 * is empty, so a failed or missing reader simply hides its section.
 */

private val MetaCardShape = RoundedCornerShape(KittyRadius.sm)
private val MetaPillShape = RoundedCornerShape(KittyRadius.pill)

/** Hairline card: #101010 fill, #292929 edge, 6dp radius. */
private fun Modifier.metaCard(): Modifier = this
    .clip(MetaCardShape)
    .background(KittyMono.Coal)
    .border(1.dp, KittyMono.Line, MetaCardShape)

/** Outline pill used for info-only labels (not buttons). */
@Composable
private fun MetaTag(text: String, strong: Boolean = false) {
    val palette = LocalKittyPalette.current
    Text(
        text,
        style = KittyType.chip,
        color = if (strong) Color.Black else palette.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(MetaPillShape)
            .then(
                if (strong) {
                    Modifier.background(Color.White)
                } else {
                    Modifier.border(1.dp, KittyMono.Line, MetaPillShape)
                },
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** White pill button with a monochrome leading icon. */
@Composable
private fun MetaPillButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(MetaPillShape)
            .background(Color.White)
            .spacePress(onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
        Text(label, style = KittyType.chip, color = Color.Black, maxLines = 1)
    }
}

private fun compactNumber(value: Int): String {
    val a = abs(value)
    return when {
        a >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        a >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }
}

// ---------------------------------------------------------------- 02 Details

/** 30-day MAL trend: score, rank and members with their change, plus a members line. */
@Composable
internal fun InfoTrendCard(trend: TenraiTrend) {
    if (!trend.usable) return
    val palette = LocalKittyPalette.current
    val members = remember(trend) { trend.points.mapNotNull { it.members?.toDouble() } }
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Last 30 days")
        Column(
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .fillMaxWidth()
                .metaCard()
                .padding(KittySpace.smd),
            verticalArrangement = Arrangement.spacedBy(KittySpace.smd),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                TrendCell(
                    label = "Score",
                    value = trend.score?.let { String.format(Locale.US, "%.2f", it) },
                    delta = trend.scoreDelta?.takeIf { abs(it) >= 0.005 }?.let {
                        (if (it > 0) "+" else "−") + String.format(Locale.US, "%.2f", abs(it))
                    },
                    up = (trend.scoreDelta ?: 0.0) > 0,
                    modifier = Modifier.weight(1f),
                )
                TrendCell(
                    label = "Rank",
                    value = trend.rank?.let { "#$it" },
                    delta = trend.rankDelta?.takeIf { it != 0 }?.let { (if (it > 0) "▲ " else "▼ ") + abs(it) },
                    up = (trend.rankDelta ?: 0) > 0,
                    modifier = Modifier.weight(1f),
                )
                TrendCell(
                    label = "Members",
                    value = trend.members?.let { compactNumber(it) },
                    delta = trend.membersDelta?.takeIf { it != 0 }?.let { (if (it > 0) "+" else "−") + compactNumber(abs(it)) },
                    up = (trend.membersDelta ?: 0) > 0,
                    modifier = Modifier.weight(1f),
                )
            }
            if (members.size >= 2) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .semantics { contentDescription = "Members over the last 30 days" },
                ) {
                    val min = members.minOrNull() ?: return@Canvas
                    val max = members.maxOrNull() ?: return@Canvas
                    val span = (max - min).takeIf { it > 0.0 } ?: 1.0
                    val path = Path()
                    members.forEachIndexed { index, value ->
                        val x = size.width * index / (members.size - 1)
                        val y = size.height - ((value - min) / span * size.height).toFloat()
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, Color.White, style = Stroke(width = 1.5.dp.toPx()))
                }
            }
            Text(
                "${trend.points.first().date} – ${trend.points.last().date} · MyAnimeList",
                style = KittyType.meta,
                color = palette.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TrendCell(label: String, value: String?, delta: String?, up: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalKittyPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = KittyType.meta, color = palette.muted, maxLines = 1)
        Text(value ?: "—", style = KittyType.cardTitle, color = palette.text, maxLines = 1)
        if (delta != null) {
            Text(delta, style = KittyType.meta, color = if (up) KittyGreen else KittyMono.Silver, maxLines = 1)
        }
    }
}

/** MAL "Background" notes (production history, awards). */
@Composable
internal fun InfoBackgroundCard(text: String) {
    if (text.isBlank()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Background")
        Text(
            text.trim(),
            style = KittyType.body,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = KittySpace.md),
        )
    }
}

/** Official services MAL lists. Names only: never a link, never a source. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InfoOfficiallyOn(names: List<String>) {
    if (names.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Officially on")
        FlowRow(
            modifier = Modifier.padding(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            names.forEach { MetaTag(it) }
        }
        Row(
            modifier = Modifier.padding(horizontal = KittySpace.md).padding(top = KittySpace.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.Info, contentDescription = null, tint = palette.muted, modifier = Modifier.size(12.dp))
            Text("Info only · where it streams officially", style = KittyType.meta, color = palette.muted)
        }
    }
}

// ------------------------------------------------------- 04 Cast and staff

/** MAL characters with a dub-language switcher (Japanese first). */
@Composable
internal fun CastVoicesSection(
    characters: List<TenraiCharacter>,
    onOpenPerson: ((Int) -> Unit)?,
) {
    if (characters.isEmpty()) return
    val palette = LocalKittyPalette.current
    val languages = remember(characters) { tenraiDubLanguages(characters) }
    var language by rememberSaveable(languages) { mutableStateOf(languages.firstOrNull() ?: "Japanese") }
    val shown = remember(characters) { characters.take(24) }
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Characters & voices")
        if (languages.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = KittySpace.md),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = KittySpace.smd),
            ) {
                items(languages.distinct(), key = { it }) { lang ->
                    SpaceChip(label = lang, selected = lang == language, onClick = { language = lang })
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(shown.distinctBy { "${it.malId}-${it.name}" }, key = { "${it.malId}-${it.name}" }, contentType = { "character" }) { character ->
                val voice = character.voiceIn(language)
                val open = onOpenPerson
                Column(
                    modifier = Modifier
                        .width(104.dp)
                        .metaCard()
                        .then(
                            if (open != null && voice != null && voice.malId > 0) {
                                Modifier.spacePress { open(voice.malId) }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    KittyImage(
                        url = character.imageUrl,
                        contentDescription = character.name,
                        widthPx = 220,
                        heightPx = 320,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp),
                    )
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            character.name,
                            style = KittyType.chip,
                            color = palette.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (voice?.imageUrl != null) {
                                KittyImage(
                                    url = voice.imageUrl,
                                    contentDescription = null,
                                    widthPx = 64,
                                    heightPx = 64,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                            }
                            Text(
                                voice?.name ?: "No $language credit",
                                style = KittyType.meta,
                                color = palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Creative leads grouped by role, with the full MAL staff list behind "All". */
@Composable
internal fun KeyStaffSection(
    groups: List<TenraiStaffGroup>,
    staff: List<TenraiStaffEntry>,
    onOpenPerson: ((Int) -> Unit)?,
) {
    if (groups.isEmpty() && staff.isEmpty()) return
    val palette = LocalKittyPalette.current
    var all by rememberSaveable(staff.size) { mutableStateOf(groups.isEmpty()) }
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Key staff")
        Column(
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .fillMaxWidth()
                .metaCard(),
        ) {
            val rows: List<Pair<String, List<TenraiStaffEntry>>> = if (all) {
                staff.map { it.positions to listOf(it) }
            } else {
                groups.map { it.role to it.people }
            }
            rows.forEachIndexed { index, (role, people) ->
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
                        .padding(horizontal = KittySpace.smd, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
                ) {
                    Text(
                        role,
                        style = KittyType.meta,
                        color = palette.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(120.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        people.forEach { entry ->
                            val open = onOpenPerson
                            Row(
                                modifier = if (open != null && entry.personMalId > 0) {
                                    Modifier.spacePress { open(entry.personMalId) }
                                } else {
                                    Modifier
                                },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                            ) {
                                KittyImage(
                                    url = entry.imageUrl,
                                    contentDescription = null,
                                    widthPx = 80,
                                    heightPx = 80,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape),
                                )
                                Text(
                                    entry.name,
                                    style = KittyType.cardTitle,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (groups.isNotEmpty() && staff.size > groups.sumOf { it.people.size }) {
            Row(Modifier.padding(horizontal = KittySpace.md).padding(top = KittySpace.sm)) {
                MetaPillButton(
                    label = if (all) "Key staff only" else "All ${staff.size} staff",
                    icon = if (all) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    onClick = { all = !all },
                )
            }
        }
    }
}

/** TMDB networks and production companies as plain labels. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InfoProductionChips(names: List<String>) {
    if (names.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Networks & production")
        FlowRow(
            modifier = Modifier.padding(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            names.forEach { MetaTag(it) }
        }
    }
}

// ------------------------------------------------- 05 Related and community

/** Manga / novel the show adapts. An info card with a MAL link-out, never a watch page. */
@Composable
internal fun SourceWorkCard(works: List<MalRelation>, onOpenUrl: (String) -> Unit) {
    if (works.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Source material")
        Column(
            modifier = Modifier.padding(horizontal = KittySpace.md),
            verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            works.take(3).forEach { work ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .metaCard()
                        .padding(KittySpace.smd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
                ) {
                    if (!work.imageUrl.isNullOrBlank()) {
                        KittyImage(
                            url = work.imageUrl,
                            contentDescription = work.title,
                            widthPx = 140,
                            heightPx = 200,
                            modifier = Modifier
                                .width(48.dp)
                                .height(68.dp)
                                .clip(MetaCardShape),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MetaTag(work.relation.uppercase(Locale.US), strong = true)
                            (work.mediaType ?: work.kind.replaceFirstChar { it.titlecase(Locale.US) })
                                .takeIf { it.isNotBlank() }
                                ?.let { MetaTag(it) }
                        }
                        Text(
                            work.title,
                            style = KittyType.cardTitle,
                            color = palette.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val url = work.url
                    if (url != null) {
                        MetaPillButton(label = "MAL", icon = Icons.AutoMirrored.Outlined.OpenInNew, onClick = { onOpenUrl(url) })
                    }
                }
            }
        }
    }
}

/** Public MAL stacks (fan lists) the title is in. */
@Composable
internal fun StacksSection(stacks: List<TenraiStack>, onOpenUrl: (String) -> Unit) {
    if (stacks.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Appears in lists")
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            items(stacks.distinctBy { it.url }, key = { it.url }, contentType = { "stack" }) { stack ->
                Column(
                    modifier = Modifier
                        .width(188.dp)
                        .metaCard()
                        .spacePress { onOpenUrl(stack.url) }
                        .padding(KittySpace.smd),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        stack.title,
                        style = KittyType.cardTitle,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            stack.entries?.let { "$it titles" },
                            stack.author?.let { "by $it" },
                        ).joinToString(" · "),
                        style = KittyType.meta,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** MAL news about the title, newest first, opening on MAL. */
@Composable
internal fun NewsSection(news: List<TenraiNews>, onOpenUrl: (String) -> Unit) {
    if (news.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("News")
        Column(
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .fillMaxWidth()
                .metaCard(),
        ) {
            news.forEachIndexed { index, item ->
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
                        .spacePress { onOpenUrl(item.url) }
                        .padding(KittySpace.smd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
                ) {
                    if (!item.imageUrl.isNullOrBlank()) {
                        KittyImage(
                            url = item.imageUrl,
                            contentDescription = null,
                            widthPx = 160,
                            heightPx = 160,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MetaCardShape),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            item.title,
                            style = KittyType.cardTitle,
                            color = palette.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(item.date, item.comments?.let { "$it comments" }).joinToString(" · "),
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Open on MyAnimeList",
                        tint = palette.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
