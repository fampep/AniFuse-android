// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.tenrai.TenraiAnime
import site.anikitty.app.data.tenrai.TenraiEnricher
import site.anikitty.app.data.tenrai.withTenrai

/**
 * Poster cards and library rows with MAL metadata folded in, AniList first.
 *
 * Reads the Tenrai disk cache only: a shelf never fires a request per card.
 * With [warm] set, a few cards that really lack a cover or genres (capped per
 * call and per hour) are fetched once and then served from cache. The list
 * always renders immediately from [items]; enrichment arrives as a quiet fill.
 */
@Composable
internal fun rememberTenraiCards(items: List<AnimeSummary>, warm: Boolean = false): List<AnimeSummary> {
    var meta by remember { mutableStateOf<Map<Int, TenraiAnime>>(emptyMap()) }
    val malIds = remember(items) { items.mapNotNull { it.malId?.takeIf { id -> id > 0 } }.distinct() }
    LaunchedEffect(malIds) {
        if (malIds.isEmpty()) return@LaunchedEffect
        if (warm) TenraiEnricher.warm(items)
        val missing = malIds.filter { it !in meta }
        if (missing.isEmpty()) return@LaunchedEffect
        val found = TenraiEnricher.cachedMeta(missing)
        if (found.isNotEmpty()) meta = meta + found
    }
    return remember(items, meta) {
        if (meta.isEmpty()) {
            items
        } else {
            items.map { anime ->
                anime.malId?.let { meta[it] }?.let { anime.withTenrai(it, card = true) } ?: anime
            }
        }
    }
}
