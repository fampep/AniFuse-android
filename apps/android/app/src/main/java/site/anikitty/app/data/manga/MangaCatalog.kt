// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row on the manga extensions page. */
data class MangaEntry(
    val source: MangaSource,
    val enabled: Boolean,
    val position: Int,
)

/**
 * Every manga source on the phone, in the reader's own order.
 *
 * This is the manga twin of the streaming `ServerCatalog`, and it stays
 * separate on purpose: manga sources have their own extensions page, their own
 * lookup order and their own toggles.
 *
 * Every source handed out here is wrapped, so a catalogue or search call never
 * returns a 16+ title while the 18+ switch is off, whichever page asked.
 */
class MangaCatalog(
    context: Context,
    database: site.anikitty.app.data.local.AppDatabase =
        site.anikitty.app.data.local.AppDatabase.create(context),
    sync: MangaProgressSync? = null,
) {
    val store = MangaSourceStore(context)
    val progress = MangaProgressStore(database.mangaProgressDao()) { sync?.onProgressSaved() }
    val readerPrefs = MangaReaderPrefs(context)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val raw: List<MangaSource> = listOf(MangaDotSource(), ComixSource(context), MangaFireSource(context), ToonkotsuSource())

    private val bundled: List<MangaSource> = raw.map { source ->
        AdultFilterSource(source) { store.adult.value }
    }

    init {
        raw.forEach { it.includeAdult = store.adult.value }
        scope.launch {
            store.adult.collect { adult -> raw.forEach { it.includeAdult = adult } }
        }
        // One pull at start; the reader pushes as pages are saved.
        sync?.syncNow()
    }

    val entries: StateFlow<List<MangaEntry>> = combine(
        store.order,
        store.disabled,
        store.customOrder,
    ) { order, disabled, custom ->
        buildEntries(order, disabled, custom)
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = buildEntries(
            store.order.value,
            store.disabled.value,
            store.customOrder.value,
        ),
    )

    /** The 18+ switch, for pages that reload when it changes. */
    val adult: StateFlow<Boolean> = store.adult

    /** Library rows with 16+ titles taken out while the switch is off. */
    val visibleProgress: StateFlow<List<MangaProgress>> = combine(
        progress.rows,
        store.adult,
    ) { rows, adultOn ->
        if (adultOn) rows else rows.filterNot { it.isMature }
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = progress.rows.value.filterNot { it.isMature },
    )

    fun source(id: String): MangaSource? = bundled.firstOrNull { it.info.id == id }

    /** Enabled sources, top of the lookup order first. */
    fun activeSources(): List<MangaSource> = entries.value.filter { it.enabled }.map { it.source }

    private fun buildEntries(
        order: List<String>,
        disabled: Set<String>,
        custom: Boolean,
    ): List<MangaEntry> {
        val ids = bundled.map { it.info.id }
        val ordered = if (custom) {
            val saved = order.filter { it in ids }
            saved + ids.filterNot { it in saved }
        } else {
            ids
        }
        return ordered.mapIndexedNotNull { index, id ->
            bundled.firstOrNull { it.info.id == id }?.let { source ->
                MangaEntry(source = source, enabled = id !in disabled, position = index + 1)
            }
        }
    }
}

/** Drops 16+ titles from every listing while the switch is off. Detail and chapters pass through. */
private class AdultFilterSource(
    private val inner: MangaSource,
    private val adultAllowed: () -> Boolean,
) : MangaSource by inner {
    override suspend fun browse(page: Int): MangaPageResult = inner.browse(page).withoutMature()

    override suspend fun search(query: String, page: Int): MangaPageResult =
        inner.search(query, page).withoutMature()

    private fun MangaPageResult.withoutMature(): MangaPageResult =
        if (adultAllowed()) this else copy(items = items.filterNot { it.isMature })
}
