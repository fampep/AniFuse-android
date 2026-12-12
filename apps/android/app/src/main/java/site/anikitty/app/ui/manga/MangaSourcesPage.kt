// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.manga

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.extensions.ProviderIcons
import site.anikitty.app.data.manga.MangaCatalog
import site.anikitty.app.data.manga.MangaEntry
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.ui.app.ExtensionHealth
import site.anikitty.app.ui.app.ExtensionOrderRow
import site.anikitty.app.ui.app.ExtensionTextAction
import site.anikitty.app.ui.app.SpacePageHeader
import site.anikitty.app.ui.app.SpaceStatusChip
import site.anikitty.app.ui.app.extensionRowKey
import site.anikitty.app.ui.app.rememberExtensionDragState
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * The manga extensions page.
 *
 * Manga keeps its own order, its own toggles and its own adult switch: this
 * page never reads or writes the streaming source store, so dragging a manga
 * source cannot move an anime source.
 */
@Composable
fun MangaSourcesPage(
    catalog: MangaCatalog,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries by catalog.entries.collectAsStateWithLifecycle()
    val adult by catalog.store.adult.collectAsStateWithLifecycle()
    val customOrder by catalog.store.customOrder.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var status by remember { mutableStateOf<String?>(null) }

    fun move(entry: MangaEntry, delta: Int) {
        val ids = entries.map { it.source.info.id }.toMutableList()
        val from = ids.indexOf(entry.source.info.id)
        val to = from + delta
        if (from < 0 || to !in ids.indices) return
        val moved = ids.removeAt(from)
        ids.add(to, moved)
        catalog.store.setOrder(ids)
        status = "${entry.source.info.name} moved to position ${to + 1}"
    }

    val drag = rememberExtensionDragState(
        listState = listState,
        onSwap = { draggedId, targetId ->
            val ids = entries.map { it.source.info.id }.toMutableList()
            val from = ids.indexOf(draggedId)
            val to = ids.indexOf(targetId)
            if (from >= 0 && to >= 0) {
                val moved = ids.removeAt(from)
                ids.add(to, moved)
                catalog.store.setOrder(ids)
                status = "Lookup order saved"
            }
        },
        onCommit = {},
    )

    val enabledCount = entries.count { it.enabled }

    // Health: ask every source that is on for its first page once. A source
    // that does not answer is shown as unreachable, with a retry.
    var health by remember { mutableStateOf<Map<String, ExtensionHealth>>(emptyMap()) }
    var probeTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(entries, probeTick) {
        val checked = mutableMapOf<String, ExtensionHealth>()
        entries.filter { it.enabled }.forEach { entry ->
            val answered = runCatchingCancellable { entry.source.browse(1) }.isSuccess
            checked[entry.source.info.id] =
                if (answered) ExtensionHealth.Healthy else ExtensionHealth.Unreachable
        }
        health = checked
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 96.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "header") {
            SpacePageHeader(
                title = "Manga sources",
                subtitle = "${entries.size} sources · $enabledCount on",
                onBack = onBack,
                eyebrow = "MANGA",
            )
        }

        if (status != null) {
            item(key = "status") { SpaceStatusChip(status!!) }
        }

        item(key = "adult") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Adult titles", style = KittyType.button, color = KittyMono.White)
                    Text(
                        text = if (adult) {
                            "18+ series are included in manga search and browse."
                        } else {
                            "18+ series stay out of manga search and browse."
                        },
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                    )
                }
                KittySwitch(
                    checked = adult,
                    onCheckedChange = { catalog.store.setAdult(it) },
                )
            }
        }

        item(key = "order-hint") {
            Text(
                text = "Drag to set lookup order. Top is checked first.",
                style = KittyType.meta,
                color = KittyMono.Ash,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }

        items(items = entries, key = { extensionRowKey(it.source.info.id) }) { entry ->
            val rowHealth = when {
                !entry.enabled -> ExtensionHealth.Off
                else -> health[entry.source.info.id] ?: ExtensionHealth.Healthy
            }
            ExtensionOrderRow(
                id = entry.source.info.id,
                name = entry.source.info.name,
                iconUrl = ProviderIcons.prefer(entry.source.info.id, entry.source.info.iconUrl),
                kind = "Manga source",
                version = null,
                position = entry.position,
                count = entries.size,
                health = rowHealth,
                drag = drag,
                dragEnabled = entries.size > 1,
                onToggle = { enabled ->
                    catalog.store.setEnabled(entry.source.info.id, enabled)
                    status = if (enabled) {
                        "${entry.source.info.name} is back in the lookup"
                    } else {
                        "${entry.source.info.name} won't be checked until you enable it again"
                    }
                },
                onMoveUp = if (entry.position > 1) ({ move(entry, -1) }) else null,
                onMoveDown = if (entry.position < entries.size) ({ move(entry, 1) }) else null,
                onUninstall = null,
                onRetry = if (rowHealth == ExtensionHealth.Unreachable) ({ probeTick++ }) else null,
            )
        }

        item(key = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExtensionTextAction("Enable all", icon = Icons.Outlined.DoneAll) {
                    catalog.store.enableAll()
                    status = "Every manga source is back in the lookup"
                }
                if (customOrder) {
                    ExtensionTextAction("Reset order", icon = Icons.Outlined.RestartAlt) {
                        catalog.store.resetOrder()
                        status = "Lookup order is back to the default"
                    }
                }
            }
        }
    }
}
