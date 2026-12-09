// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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

    private val bundled: List<MangaSource> = listOf(MangaDotSource(), ComixSource(context), MangaFireSource(context), ToonkotsuSource())

    init {
        bundled.forEach { it.includeAdult = store.adult.value }
        scope.launch {
            store.adult.collect { adult -> bundled.forEach { it.includeAdult = adult } }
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
