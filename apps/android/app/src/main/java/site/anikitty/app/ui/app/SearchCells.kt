// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.search.CatalogFilter
import site.anikitty.app.data.tenrai.TenraiCharacterHit
import site.anikitty.app.data.tenrai.TenraiPersonHit
import site.anikitty.app.data.tenrai.TenraiStudioHit
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.sharedPoster
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.ShimmerBox

/** Rows (dense poster rows), List (densest) or Grid (posters). */
internal enum class SearchLayout(val label: String) { ROWS("Rows"), LIST("List"), GRID("Grid") }

internal val SearchCardShape = RoundedCornerShape(12.dp)

/** Hairline 6dp card edge used by every search surface. */
internal fun Modifier.searchHairline(shape: androidx.compose.ui.graphics.Shape = SearchCardShape): Modifier =
    this.clip(shape).border(1.dp, KittyMono.Line, shape)

/** White MAL/AniList score pill: black fill, hairline edge, white star. */
@Composable
internal fun SearchScore(anime: AnimeSummary, modifier: Modifier = Modifier) {
    val label = anime.scoreLabel() ?: return
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(KittyMono.Black)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
            .padding(start = 5.dp, end = 7.dp, top = 2.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Score $label" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, style = KittyType.meta, color = KittyMono.White)
    }
}

/** Small uppercase flag: solid white for the user's own list state, outline otherwise. */
@Composable
internal fun SearchFlag(text: String, solid: Boolean = false) {
    val shape = RoundedCornerShape(3.dp)
    Text(
        text.uppercase(),
        style = KittyType.label,
        color = if (solid) KittyMono.Black else KittyMono.White,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .then(if (solid) Modifier.background(KittyMono.White) else Modifier.border(1.dp, KittyMono.Silver, shape))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** "TV · 24 eps · Fall 2025 · Studio" */
internal fun searchRowMeta(anime: AnimeSummary): String = listOfNotNull(
    anime.format?.let { CatalogFilter.formatName(it) },
    anime.episodes?.takeIf { it > 0 && !anime.format.equals("MOVIE", true) }?.let { if (it == 1) "1 ep" else "$it eps" },
    when {
        anime.season != null && anime.seasonYear != null ->
            anime.season.lowercase().replaceFirstChar { it.titlecase() } + " " + anime.seasonYear
        else -> (anime.seasonYear ?: anime.startYear)?.toString()
    },
    anime.studios.firstOrNull(),
).joinToString(" · ")

private fun isOwnListMark(mark: String?) = mark != null && mark != "Continue"

/** Rows layout: poster, highlighted title, romaji, meta, two genres, list mark. */
@Composable
internal fun SearchResultRow(anime: AnimeSummary, query: String, mark: String?, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = searchResultDescription(anime.title, anime.airedLabel(), anime.format, anime.status == "RELEASING", mark)
            }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        KittyImage(
            url = anime.coverImageUrl,
            contentDescription = null,
            widthPx = 180,
            heightPx = 260,
            modifier = Modifier
                .width(62.dp)
                .height(88.dp)
                .sharedPoster(anime.id)
                .searchHairline(),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        highlightedTitle(anime.title, query),
                        style = KittyType.cardTitle,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val alt = anime.romajiTitle?.takeIf { !it.equals(anime.title, ignoreCase = true) }
                    if (alt != null) {
                        Text(alt, style = KittyType.meta, color = palette.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(6.dp))
                SearchScore(anime)
            }
            val meta = searchRowMeta(anime)
            if (meta.isNotEmpty()) {
                Text(meta, style = KittyType.meta, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            if (anime.genres.isNotEmpty()) {
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    anime.genres.take(2).forEach { genre ->
                        Text(
                            genre,
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (mark != null) {
                Row(Modifier.padding(top = 6.dp)) { SearchFlag(mark, solid = isOwnListMark(mark)) }
            }
        }
    }
}

/** List layout: small thumb, highlighted title, one meta line, score. */
@Composable
internal fun SearchResultLine(anime: AnimeSummary, query: String, mark: String?, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = searchResultDescription(anime.title, anime.airedLabel(), anime.format, anime.status == "RELEASING", mark)
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = anime.coverImageUrl,
            contentDescription = null,
            widthPx = 90,
            heightPx = 120,
            modifier = Modifier.width(30.dp).height(40.dp).searchHairline(RoundedCornerShape(4.dp)),
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(highlightedTitle(anime.title, query), style = KittyType.cardTitle, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(searchRowMeta(anime).takeIf { it.isNotEmpty() }, mark).joinToString(" · "),
                style = KittyType.meta,
                color = palette.faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        SearchScore(anime)
    }
}

/** Grid layout: poster with score, title in two lines. */
@Composable
internal fun SearchResultPoster(anime: AnimeSummary, query: String, mark: String?, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    Column(
        Modifier
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = searchResultDescription(anime.title, anime.airedLabel(), anime.format, anime.status == "RELEASING", mark)
            },
    ) {
        Box {
            KittyImage(
                url = anime.coverImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                widthPx = 300,
                heightPx = 450,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .sharedPoster(anime.id)
                    .searchHairline(),
            )
            SearchScore(anime, Modifier.align(Alignment.TopEnd).padding(5.dp))
            if (mark != null) {
                Box(Modifier.align(Alignment.BottomStart).padding(5.dp)) { SearchFlag(mark, solid = isOwnListMark(mark)) }
            }
        }
        Text(
            highlightedTitle(anime.title, query),
            style = KittyType.cardTitle,
            color = palette.muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp).clearAndSetSemantics { },
        )
    }
}

/** Skeleton shaped like the chosen layout, so nothing jumps when results land. */
@Composable
internal fun SearchSkeleton(layout: SearchLayout) {
    when (layout) {
        SearchLayout.ROWS -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            ShimmerBox(Modifier.width(62.dp).height(88.dp).clip(SearchCardShape))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                ShimmerBox(Modifier.fillMaxWidth(0.7f).height(13.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(8.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.5f).height(10.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(10.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.35f).height(18.dp).clip(RoundedCornerShape(999.dp)))
            }
        }
        SearchLayout.LIST -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(Modifier.width(30.dp).height(40.dp).clip(RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                ShimmerBox(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(6.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.35f).height(9.dp).clip(RoundedCornerShape(4.dp)))
            }
        }
        SearchLayout.GRID -> Column {
            ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(SearchCardShape))
            Spacer(Modifier.height(6.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.8f).height(11.dp).clip(RoundedCornerShape(4.dp)))
        }
    }
}

/** Entity row skeleton (characters, people, studios). */
@Composable
internal fun EntitySkeleton(circle: Boolean = true) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        ShimmerBox(Modifier.size(42.dp).clip(if (circle) CircleShape else SearchCardShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            ShimmerBox(Modifier.fillMaxWidth(0.45f).height(12.dp).clip(RoundedCornerShape(4.dp)))
            Spacer(Modifier.height(6.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.3f).height(9.dp).clip(RoundedCornerShape(4.dp)))
        }
    }
}

private fun compactCount(n: Int): String = when {
    n >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000f)
    n >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", n / 1_000f).replace(".0K", "K")
    else -> n.toString()
}

@Composable
private fun EntityRow(
    imageUrl: String?,
    circle: Boolean,
    title: String,
    query: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
    description: String,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
            }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = if (circle) CircleShape else SearchCardShape
        KittyImage(
            url = imageUrl,
            contentDescription = null,
            widthPx = 140,
            heightPx = 140,
            modifier = Modifier.size(46.dp).clip(shape).border(1.dp, KittyMono.Line, shape),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(highlightedTitle(title, query), style = KittyType.cardTitle, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = KittyType.meta, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun Favourites(count: Int?) {
    val palette = LocalKittyPalette.current
    if (count == null || count <= 0) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = palette.muted, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(compactCount(count), style = KittyType.meta, color = palette.muted)
    }
}

@Composable
internal fun CharacterResultRow(hit: TenraiCharacterHit, query: String, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    EntityRow(
        imageUrl = hit.imageUrl,
        circle = true,
        title = hit.name,
        query = query,
        subtitle = listOfNotNull(hit.nameKanji, hit.nicknames.firstOrNull()?.let { "“$it”" }, "Character").joinToString(" · "),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Favourites(hit.favorites)
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = palette.faint, modifier = Modifier.size(18.dp))
            }
        },
        description = "Character ${hit.name}",
        onClick = onClick,
    )
}

@Composable
internal fun PersonSearchRow(hit: TenraiPersonHit, query: String, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    EntityRow(
        imageUrl = hit.imageUrl,
        circle = true,
        title = hit.name,
        query = query,
        subtitle = listOfNotNull(hit.nativeName, hit.birthYear?.let { "b. $it" }).joinToString(" · ").ifEmpty { "Person" },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Favourites(hit.favorites)
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = palette.faint, modifier = Modifier.size(18.dp))
            }
        },
        description = "Person ${hit.name}",
        onClick = onClick,
    )
}

@Composable
internal fun StudioResultRow(hit: TenraiStudioHit, query: String, onFilter: () -> Unit) {
    EntityRow(
        imageUrl = hit.imageUrl,
        circle = false,
        title = hit.name,
        query = query,
        subtitle = listOfNotNull(
            hit.established?.let { "Est. $it" },
            hit.titles?.let { "$it titles" },
            hit.favorites?.takeIf { it > 0 }?.let { "${compactCount(it)} favourites" },
        ).joinToString(" · "),
        trailing = { SolidPill("Filter", Icons.Outlined.FilterAlt, onFilter) },
        description = "Studio ${hit.name}. Filter titles by this studio",
        onClick = onFilter,
    )
}

/** Solid white pill button with a monochrome icon. */
@Composable
internal fun SolidPill(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 30.dp) {
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(KittyMono.White)
            .spacePress(onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = KittyMono.Black, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = KittyType.chip, color = KittyMono.Black, maxLines = 1)
    }
}

/** Outline pill button with a monochrome icon. */
@Composable
internal fun LinePill(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 34.dp) {
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, KittyMono.Silver, RoundedCornerShape(999.dp))
            .spacePress(onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = KittyType.chip, color = KittyMono.White, maxLines = 1)
    }
}

/** Rows / List / Grid switch: the picked one is a white pill with its label. */
@Composable
internal fun SearchLayoutSwitch(layout: SearchLayout, onPick: (SearchLayout) -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchLayout.entries.forEach { option ->
            val icon = when (option) {
                SearchLayout.ROWS -> Icons.Outlined.ViewAgenda
                SearchLayout.LIST -> Icons.AutoMirrored.Outlined.ViewList
                SearchLayout.GRID -> Icons.Outlined.GridView
            }
            val on = option == layout
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .then(if (on) Modifier.background(KittyMono.White) else Modifier)
                    .spacePress { onPick(option) }
                    .semantics {
                        contentDescription = "${option.label} layout"
                        selected = on
                        role = Role.Tab
                    }
                    .padding(horizontal = if (on) 11.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = if (on) KittyMono.Black else KittyMono.Silver, modifier = Modifier.size(17.dp))
                if (on) {
                    Spacer(Modifier.width(5.dp))
                    Text(option.label, style = KittyType.chip, color = KittyMono.Black)
                }
            }
        }
    }
}

/** Removable white filter pills plus "Clear all". */
@Composable
internal fun FilterPillsRow(filter: CatalogFilter, onRemove: (String) -> Unit, onClearAll: () -> Unit) {
    val pills = remember(filter) { filter.pills() }
    if (pills.isEmpty()) return
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pills.forEach { pill ->
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(KittyMono.White)
                    .spacePress { onRemove(pill.key) }
                    .semantics { contentDescription = "Remove ${pill.label}" }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(pill.label, style = KittyType.chip, color = KittyMono.Black, maxLines = 1)
                Spacer(Modifier.width(5.dp))
                Icon(Icons.Filled.Close, contentDescription = null, tint = KittyMono.Black, modifier = Modifier.size(13.dp))
            }
        }
        Text(
            "Clear all",
            style = KittyType.chip,
            color = palette.muted,
            modifier = Modifier
                .spacePress(onClearAll)
                .semantics { role = Role.Button }
                .padding(horizontal = 6.dp, vertical = 6.dp),
        )
    }
}
