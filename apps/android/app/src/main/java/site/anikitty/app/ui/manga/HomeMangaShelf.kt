// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaSummary
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.app.HomeBlock
import site.anikitty.app.ui.app.LocalHomeAdaptive
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * The manga shelf on Home.
 *
 * Same grammar as the anime poster rows — a section head with "See all", then
 * a horizontal rail of covers at the same poster width — so the two halves of
 * Home read as one page.
 *
 * The shelf hides itself when no manga source is on or the source cannot be
 * reached: an empty rail is worse than no rail.
 */
@Composable
fun HomeMangaShelf(
    catalog: MangaCatalog,
    onOpen: (MangaSummary) -> Unit,
    onSeeAll: () -> Unit,
) {
    val entries by catalog.entries.collectAsStateWithLifecycle()
    val adult by catalog.adult.collectAsStateWithLifecycle()
    val source = remember(entries) { entries.firstOrNull { it.enabled }?.source }
    var results by remember { mutableStateOf<List<MangaSummary>>(emptyList()) }

    LaunchedEffect(source?.info?.id, adult) {
        val active = source ?: return@LaunchedEffect
        results = emptyList()
        runCatchingCancellable { active.browse(1) }
            .onSuccess { results = it.items }
            .onFailure { results = emptyList() }
    }

    if (source == null || results.isEmpty()) return

    val homeAdaptive = LocalHomeAdaptive.current
    HomeBlock(
        title = "Manga",
        subtitle = "${results.size}",
        note = source.info.name,
        onMore = onSeeAll,
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = homeAdaptive.gutter),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items = results, key = { "${it.sourceId}:${it.id}" }) { manga ->
                MangaHomePoster(
                    manga = manga,
                    onOpen = onOpen,
                    modifier = Modifier.width(homeAdaptive.posterWidth),
                )
            }
        }
    }
}

@Composable
private fun MangaHomePoster(
    manga: MangaSummary,
    onOpen: (MangaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    Column(modifier = modifier.spacePress { onOpen(manga) }) {
        Box {
            KittyImage(
                url = manga.coverUrl,
                contentDescription = null,
                widthPx = 360,
                heightPx = 540,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(KittyRadius.xs))
                    .background(KittyMono.Graphite)
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
            )
            val latest = manga.latestChapter?.takeIf { it > 0.0 }
            if (latest != null) {
                Text(
                    text = if (latest % 1.0 == 0.0) "Ch.${latest.toInt()}" else "Ch.$latest",
                    color = KittyMono.White,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    modifier = Modifier
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(KittyMono.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = manga.title,
            color = palette.text,
            style = KittyType.cardTitle.copy(fontSize = 11.sp, lineHeight = 14.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}
