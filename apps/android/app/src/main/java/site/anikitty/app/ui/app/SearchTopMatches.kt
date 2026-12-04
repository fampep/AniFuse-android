// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * Where the typed words land in [title], case-insensitive. Each word of the
 * query is matched on its own (first hit), ranges are merged and sorted.
 */
internal fun searchMatchRanges(title: String, query: String): List<IntRange> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
    if (words.isEmpty()) return emptyList()
    val lower = title.lowercase()
    val hits = words.mapNotNull { word ->
        val at = lower.indexOf(word)
        if (at < 0) null else at until at + word.length
    }.sortedBy { it.first }
    val merged = ArrayList<IntRange>()
    for (hit in hits) {
        val last = merged.lastOrNull()
        if (last != null && hit.first <= last.last + 1) {
            merged[merged.lastIndex] = last.first..maxOf(last.last, hit.last)
        } else {
            merged += hit
        }
    }
    return merged
}

/** Title with the matched words in white bold; the rest stays silver. */
internal fun highlightedTitle(title: String, query: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (range in searchMatchRanges(title, query)) {
        if (range.first > cursor) append(title.substring(cursor, range.first))
        withStyle(SpanStyle(color = KittyMono.White, fontWeight = FontWeight.Bold)) {
            append(title.substring(range.first, range.last + 1))
        }
        cursor = range.last + 1
    }
    if (cursor < title.length) append(title.substring(cursor))
}

/** "TV · 2024 · ★ 8.6" for a match row. */
internal fun searchMatchMeta(anime: AnimeSummary): String = listOfNotNull(
    infoFormatLabel(anime.format),
    anime.seasonYear?.toString() ?: anime.startYear?.toString(),
    anime.episodes?.takeIf { it > 0 && !anime.format.equals("MOVIE", true) }?.let { if (it == 1) "1 ep" else "$it eps" },
    anime.scoreLabel()?.let { "★ $it" },
).joinToString(" · ")

/** Top few results as rows while typing: tiny poster, highlighted title, one meta line. */
@Composable
internal fun SearchTopMatches(
    matches: List<AnimeSummary>,
    query: String,
    onOpen: (AnimeSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (matches.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("TOP MATCHES", style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.padding(bottom = 4.dp))
        matches.forEach { anime ->
            val meta = searchMatchMeta(anime)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .spacePress { onOpen(anime) }
                    .semantics { contentDescription = listOf(anime.title, meta).filter { it.isNotBlank() }.joinToString(", ") }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KittyImage(
                    url = anime.coverImageUrl,
                    contentDescription = null,
                    widthPx = 120,
                    heightPx = 180,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(36.dp)
                        .height(52.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                ) {
                    Text(
                        highlightedTitle(anime.title, query),
                        style = KittyType.cardTitle,
                        color = KittyMono.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meta.isNotBlank()) {
                        Text(meta, style = KittyType.meta, color = KittyMono.Ash, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}
