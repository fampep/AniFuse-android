// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import site.anikitty.app.data.search.CatalogFilter
import site.anikitty.app.data.tenrai.TENRAI_DUBS
import site.anikitty.app.data.tenrai.TENRAI_RATINGS
import site.anikitty.app.data.tenrai.TENRAI_SOURCES
import site.anikitty.app.data.tenrai.TENRAI_STUDIOS
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import kotlin.math.roundToInt

internal val CATALOG_GENRES = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror",
    "Mahou Shoujo", "Mecha", "Music", "Mystery", "Psychological", "Romance",
    "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
)

internal val CATALOG_TAGS = listOf(
    "Isekai", "School", "Reincarnation", "Magic", "Military", "Historical",
    "Martial Arts", "Super Power", "Time Travel", "Survival", "Cyberpunk",
    "Coming of Age", "Ensemble Cast", "Tragedy", "Vampire", "Demons",
    "Space", "Video Game", "Post-Apocalyptic",
)

private const val YEAR_FLOOR = 1970

/**
 * The one filter sheet, used by Search and Discover. Edits a draft; the white
 * "Show N results" pill applies it. The count is live (one small request per
 * change, after 400 ms) from AniList, or from MAL when a MAL filter is on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogFilterSheet(
    initial: CatalogFilter,
    onDismiss: () -> Unit,
    onApply: (CatalogFilter) -> Unit,
    count: suspend (CatalogFilter) -> Int?,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var total by remember { mutableStateOf<Int?>(null) }
    var counting by remember { mutableStateOf(false) }
    LaunchedEffect(draft) {
        counting = true
        delay(400)
        total = try {
            count(draft)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        counting = false
    }
    val yearNow = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1 }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KittyMono.Coal,
        contentColor = KittyMono.White,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 8.dp, bottom = 2.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(KittyMono.Line),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Filters", style = KittyType.heading, color = KittyMono.White)
                val n = draft.activeCount()
                if (n > 0) {
                    Text(" · $n active", style = KittyType.meta, color = KittyMono.Ash)
                }
                Spacer(Modifier.weight(1f))
                LinePill("Reset", Icons.Outlined.RestartAlt, { draft = CatalogFilter() }, height = 30.dp)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(KittyMono.Carbon)
                        .spacePress(onDismiss)
                        .semantics {
                            contentDescription = "Close filters"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(17.dp))
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                FilterSection("Sort") {
                    ChoiceRow(
                        listOf("POPULARITY_DESC", "SCORE_DESC", "TRENDING_DESC", "START_DATE_DESC", "ID_DESC")
                            .map { CatalogFilter.sortName(it) to it },
                        draft.sort,
                        allowAny = false,
                    ) { draft = draft.copy(sort = it ?: CatalogFilter.DEFAULT_SORT) }
                }
                FilterSection("Format") {
                    ChoiceRow(listOf("TV", "TV_SHORT", "MOVIE", "OVA", "ONA", "SPECIAL").map { CatalogFilter.formatName(it) to it }, draft.format) {
                        draft = draft.copy(format = it)
                    }
                }
                FilterSection("Status") {
                    ChoiceRow(listOf("RELEASING", "FINISHED", "NOT_YET_RELEASED").map { CatalogFilter.statusName(it) to it }, draft.status) {
                        draft = draft.copy(status = it)
                    }
                }
                FilterSection("Season & year") {
                    ChoiceRow(listOf("WINTER", "SPRING", "SUMMER", "FALL").map { it.lowercase().replaceFirstChar { c -> c.uppercase() } to it }, draft.season) {
                        draft = draft.copy(season = it)
                    }
                    YearRange(
                        from = draft.yearFrom ?: YEAR_FLOOR,
                        to = draft.yearTo ?: yearNow,
                        ceiling = yearNow,
                    ) { a, b ->
                        draft = draft.copy(yearFrom = a.takeIf { it > YEAR_FLOOR }, yearTo = b.takeIf { it < yearNow })
                    }
                }
                FilterSection("Genres") {
                    ToggleFlow(CATALOG_GENRES, draft.genres) { name ->
                        draft = draft.copy(genres = if (name in draft.genres) draft.genres - name else draft.genres + name)
                    }
                }
                FilterSection("Minimum score") {
                    ChoiceRow(listOf(60, 70, 75, 80, 85).map { "$it+" to it.toString() }, draft.minScore?.toString()) {
                        draft = draft.copy(minScore = it?.toIntOrNull())
                    }
                }
                MalNote()
                FilterSection("Studio", tag = "MAL") {
                    val studios = TENRAI_STUDIOS.map { it.first to it.second.toString() }.let { list ->
                        val custom = draft.studioId?.takeIf { id -> TENRAI_STUDIOS.none { it.second == id } }
                        if (custom != null) listOf((draft.studioName ?: "Studio") to custom.toString()) + list else list
                    }
                    ChoiceRow(studios, draft.studioId?.toString()) { value ->
                        val id = value?.toIntOrNull()
                        draft = draft.copy(
                            studioId = id,
                            studioName = studios.firstOrNull { it.second == value }?.first,
                        )
                    }
                }
                FilterSection("Age rating", tag = "MAL") {
                    ChoiceRow(TENRAI_RATINGS, draft.rating) { draft = draft.copy(rating = it) }
                }
                FilterSection("Source", tag = "MAL") {
                    ChoiceRow(TENRAI_SOURCES, draft.source) { draft = draft.copy(source = it) }
                }
                FilterSection("Dub language", tag = "MAL") {
                    ChoiceRow(TENRAI_DUBS, draft.dub) { draft = draft.copy(dub = it) }
                }
                val paused = draft.malOnly()
                FilterSection("Tags", paused = paused) {
                    ToggleFlow(CATALOG_TAGS, draft.tags, enabled = !paused) { name ->
                        draft = draft.copy(tags = if (name in draft.tags) draft.tags - name else draft.tags + name)
                    }
                }
                FilterSection("Country", paused = paused) {
                    ChoiceRow(CatalogFilter.COUNTRIES.map { it.value to it.key }, draft.country, enabled = !paused) {
                        draft = draft.copy(country = it)
                    }
                }
                FilterSection("Episodes", paused = paused) {
                    ChoiceRow(
                        listOf("1–12" to "1-12", "13–26" to "13-26", "27–60" to "27-60", "60+" to "60-"),
                        rangeKey(draft.episodesFrom, draft.episodesTo),
                        enabled = !paused,
                    ) { key ->
                        val (a, b) = parseRange(key)
                        draft = draft.copy(episodesFrom = a, episodesTo = b)
                    }
                }
                FilterSection("Duration", paused = paused) {
                    ChoiceRow(
                        listOf("Under 15 min" to "1-15", "15–30 min" to "15-30", "Over 30 min" to "30-"),
                        rangeKey(draft.durationFrom, draft.durationTo),
                        enabled = !paused,
                    ) { key ->
                        val (a, b) = parseRange(key)
                        draft = draft.copy(durationFrom = a, durationTo = b)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
                val label = when {
                    counting || total == null -> "Show results"
                    total == 0 -> "No matches. Widen the filters."
                    total == 1 -> "Show 1 result"
                    else -> "Show ${"%,d".format(total)} results"
                }
                SolidPill(label, Icons.Outlined.FilterList, { onApply(draft) }, modifier = Modifier.fillMaxWidth(), height = 46.dp)
                Text(
                    if (draft.malOnly()) "Count from MyAnimeList, updates as you pick" else "Count from AniList, updates as you pick",
                    style = KittyType.label,
                    color = KittyMono.Ash,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
                )
            }
        }
    }
}

private fun rangeKey(from: Int?, to: Int?): String? =
    if (from == null && to == null) null else "${from ?: 1}-${to?.toString().orEmpty()}"

private fun parseRange(key: String?): Pair<Int?, Int?> {
    if (key == null) return null to null
    val parts = key.split('-')
    return parts.getOrNull(0)?.toIntOrNull() to parts.getOrNull(1)?.toIntOrNull()
}

@Composable
private fun FilterSection(
    title: String,
    tag: String? = null,
    paused: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.padding(top = 12.dp).then(if (paused) Modifier.alpha(0.4f) else Modifier)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            Text(title.uppercase(), style = KittyType.label, color = KittyMono.Silver)
            if (tag != null) {
                Spacer(Modifier.width(6.dp))
                SourceTag(tag)
            }
            if (paused) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                SearchFlag("Paused")
            }
        }
        content()
    }
}

@Composable
internal fun SourceTag(text: String) {
    Text(
        text,
        style = KittyType.label,
        color = KittyMono.Ash,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

@Composable
private fun MalNote() {
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(SearchCardShape)
            .background(KittyMono.Carbon)
            .border(1.dp, KittyMono.Line, SearchCardShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Language, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("MAL filters", style = KittyType.cardTitle, color = KittyMono.White)
            Spacer(Modifier.width(7.dp))
            SourceTag("TENRAI")
        }
        Text(
            "Studio, age rating, source and dub run on MyAnimeList data. They work with your text too. Tags, country, episodes and duration pause while one is on.",
            style = KittyType.meta,
            color = KittyMono.Silver,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}

@Composable
private fun ChoiceRow(
    options: List<Pair<String, String>>,
    selected: String?,
    allowAny: Boolean = true,
    enabled: Boolean = true,
    onPick: (String?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (allowAny) SpaceChip(label = "Any", selected = selected == null, onClick = { if (enabled) onPick(null) })
        options.forEach { (label, value) ->
            SpaceChip(label = label, selected = selected == value, onClick = {
                if (enabled) onPick(if (allowAny && selected == value) null else value)
            })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToggleFlow(values: List<String>, selected: Set<String>, enabled: Boolean = true, onToggle: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        values.forEach { value ->
            SpaceChip(label = value, selected = value in selected, onClick = { if (enabled) onToggle(value) })
        }
    }
}

@Composable
private fun YearRange(from: Int, to: Int, ceiling: Int, onChange: (Int, Int) -> Unit) {
    var local by remember(from, to) { mutableStateOf(from.toFloat()..to.toFloat()) }
    Column(Modifier.padding(top = 4.dp)) {
        RangeSlider(
            value = local,
            onValueChange = { local = it },
            valueRange = YEAR_FLOOR.toFloat()..ceiling.toFloat(),
            onValueChangeFinished = { onChange(local.start.roundToInt(), local.endInclusive.roundToInt()) },
            colors = SliderDefaults.colors(
                thumbColor = KittyMono.White,
                activeTrackColor = KittyMono.White,
                inactiveTrackColor = KittyMono.Line,
            ),
        )
        Row(Modifier.fillMaxWidth()) {
            Text("$YEAR_FLOOR", style = KittyType.meta, color = KittyMono.Ash)
            Spacer(Modifier.weight(1f))
            Text("${local.start.roundToInt()} — ${local.endInclusive.roundToInt()}", style = KittyType.chip, color = KittyMono.White)
            Spacer(Modifier.weight(1f))
            Text("$ceiling", style = KittyType.meta, color = KittyMono.Ash)
        }
    }
}
