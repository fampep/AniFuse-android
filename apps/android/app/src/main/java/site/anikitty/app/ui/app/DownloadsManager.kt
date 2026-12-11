// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.data.download.DownloadPhase
import site.anikitty.app.data.download.DownloadQuality
import site.anikitty.app.data.download.DownloadSettings
import site.anikitty.app.data.download.EpisodeDownloadEntity
import site.anikitty.app.data.download.EpisodeDownloads
import site.anikitty.app.data.download.downloadHoldReason
import site.anikitty.app.data.download.downloadNetworkUnmetered
import site.anikitty.app.data.download.downloadSavedBytes
import site.anikitty.app.data.download.downloadShelfSubtitle
import site.anikitty.app.data.download.formatDownloadBytes
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/** "Auto-delete after watching": removes saved episodes once they are watched. */
internal object DownloadPrefs {
    private const val PREFS = "anifuse_downloads"
    private const val KEY_AUTO_DELETE = "auto_delete_watched"

    fun autoDelete(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_DELETE, false)

    fun setAutoDelete(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_DELETE, on).apply()
    }
}

/** Saved episodes the user has already watched (only READY rows count). */
internal fun watchedDownloads(rows: List<EpisodeDownloadEntity>, finished: Map<Int, Int>): List<EpisodeDownloadEntity> =
    rows.filter { it.phase == DownloadPhase.READY.name && it.episode <= (finished[it.anilistId] ?: 0) }

/** Bar shares (downloads not yet watched, watched downloads, free) that add up to 1. */
internal fun downloadStorageSplit(downloadBytes: Long, watchedBytes: Long, freeBytes: Long): Triple<Float, Float, Float> {
    val watched = watchedBytes.coerceIn(0L, downloadBytes.coerceAtLeast(0L))
    val unwatched = (downloadBytes - watched).coerceAtLeast(0L)
    val free = freeBytes.coerceAtLeast(0L)
    val total = (unwatched + watched + free).toDouble()
    if (total <= 0.0) return Triple(0f, 0f, 1f)
    val a = (unwatched / total).toFloat()
    val b = (watched / total).toFloat()
    return Triple(a, b, (1f - a - b).coerceAtLeast(0f))
}

internal fun downloadRowBytes(row: EpisodeDownloadEntity): Long {
    val path = row.localPath?.takeIf { it.isNotBlank() } ?: return 0L
    return runCatching { java.io.File(path).length().coerceAtLeast(0L) }.getOrDefault(0L)
}

/** One show in the "delete a show" picker. */
private data class DownloadShow(val anilistId: Int, val title: String, val count: Int)

/** The show name, without the " · " suffix a row title can carry. */
private fun downloadShowTitle(row: EpisodeDownloadEntity): String =
    row.title.substringBefore(" · ").ifBlank { "Show ${row.anilistId}" }

/**
 * The Downloads manager: storage card with a split bar, Retry / Clear watched,
 * Delete finished / Delete a show, the auto-delete switch, the remembered save
 * quality, then Downloading, Paused, Ready and Failed sections.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadsManager(
    downloads: List<EpisodeDownloadEntity>,
    covers: Map<Int, String?>,
    finished: Map<Int, Int>,
    usedBytes: Long,
    freeBytes: Long,
    subtitleFor: (EpisodeDownloadEntity) -> String,
    selectedIds: Set<String>,
    selecting: Boolean,
    onRowLongPress: (EpisodeDownloadEntity) -> Unit,
    onRowTapWhileSelecting: (EpisodeDownloadEntity) -> Unit,
    onPlay: (EpisodeDownloadEntity) -> Unit,
    onRetry: (EpisodeDownloadEntity) -> Unit,
    onCancel: (EpisodeDownloadEntity) -> Unit,
    onDelete: (EpisodeDownloadEntity) -> Unit,
    onClearWatched: (List<EpisodeDownloadEntity>) -> Unit,
    /** Removes every finished (READY) row at once — behind the confirm dialog. */
    onDeleteFinished: (List<EpisodeDownloadEntity>) -> Unit,
    onDeleteSelected: (List<EpisodeDownloadEntity>) -> Unit,
    onCancelSelection: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoDelete by remember { mutableStateOf(DownloadPrefs.autoDelete(context)) }
    val watched = watchedDownloads(downloads, finished)
    val watchedBytes = watched.sumOf { downloadRowBytes(it) }
    val active = downloads.filter { it.phase == DownloadPhase.QUEUED.name || it.phase == DownloadPhase.RUNNING.name }
        .sortedBy { it.updatedAtEpochMs }
    val paused = downloads.filter { it.phase == DownloadPhase.PAUSED.name }
        .sortedBy { it.updatedAtEpochMs }
    val ready = downloads.filter { it.phase == DownloadPhase.READY.name }
        .sortedWith(compareByDescending<EpisodeDownloadEntity> { it.updatedAtEpochMs }.thenBy { it.episode })
    val failed = downloads.filter { it.phase == DownloadPhase.FAILED.name }
    val (unwatchedShare, watchedShare, _) = downloadStorageSplit(usedBytes, watchedBytes, freeBytes)
    // One entry per show, for the "delete every download of this show" picker.
    val shows = remember(downloads) {
        downloads.groupBy { it.anilistId }
            .map { (id, rows) -> DownloadShow(id, downloadShowTitle(rows.first()), rows.size) }
            .sortedBy { it.title.lowercase() }
    }

    // Everything saved on this phone, cached HLS segments included. Measured off
    // the main thread because it walks the media cache.
    var savedTotal by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(downloads) {
        savedTotal = withContext(Dispatchers.IO) {
            runCatching { downloadSavedBytes(context, downloads) }.getOrDefault(0L)
        }
    }
    // Wi-Fi only holds a queued save: the row says why until the phone is on Wi-Fi.
    var wifiOnly by remember { mutableStateOf(DownloadSettings.wifiOnly(context)) }
    var unmetered by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            wifiOnly = DownloadSettings.wifiOnly(context)
            unmetered = withContext(Dispatchers.IO) {
                runCatching { downloadNetworkUnmetered(context) }.getOrDefault(true)
            }
            delay(3_000L)
        }
    }
    val held = active.count { row -> downloadHoldReason(row.phase, wifiOnly, unmetered) != null }
    var confirmFinished by remember { mutableStateOf(false) }
    // Remembered quality for the next save, and the two-step delete-a-show flow.
    var quality by remember { mutableStateOf(DownloadSettings.quality(context)) }
    var pickingShow by remember { mutableStateOf(false) }
    var confirmShow by remember { mutableStateOf<DownloadShow?>(null) }

    // Pause / resume / delete-a-show act on the row itself, so they work even
    // when the list is showing an older snapshot. The caller re-reads the table.
    fun pauseRow(row: EpisodeDownloadEntity) {
        scope.launch { runCatching { EpisodeDownloads.pause(context, row) } }
    }

    fun resumeRow(row: EpisodeDownloadEntity) {
        scope.launch { runCatching { EpisodeDownloads.resume(context, row) } }
    }

    Column(Modifier.fillMaxWidth()) {
        ManagerCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Storage on this phone",
                    style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                Text("${formatDownloadBytes(usedBytes)} used", style = KittyType.meta, color = KittyMono.Silver)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(KittyMono.Line),
            ) {
                if (unwatchedShare > 0f) Box(Modifier.weight(unwatchedShare).height(6.dp).background(Color.White))
                if (watchedShare > 0f) Box(Modifier.weight(watchedShare).height(6.dp).background(KittyGreen))
                val rest = (1f - unwatchedShare - watchedShare)
                if (rest > 0.0001f) Spacer(Modifier.weight(rest))
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegendDot(Color.White)
                Text(" Downloads ${formatDownloadBytes(usedBytes)}", style = KittyType.meta, color = KittyMono.Silver)
                Spacer(Modifier.width(14.dp))
                LegendDot(KittyGreen)
                Text(" Watched ${formatDownloadBytes(watchedBytes)}", style = KittyType.meta, color = KittyMono.Silver)
                Spacer(Modifier.weight(1f))
                Text("${formatDownloadBytes(freeBytes)} free", style = KittyType.meta, color = KittyMono.Silver)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Total saved",
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = savedTotal?.let { formatDownloadBytes(it) } ?: "Measuring…",
                    style = KittyType.meta.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (failed.isNotEmpty()) {
                MonoOutlinePill(
                    label = "Retry ${failed.size}",
                    icon = Icons.Outlined.Refresh,
                    onClick = { failed.forEach(onRetry) },
                )
            }
            MonoWhitePill(
                label = if (watched.isEmpty()) "Clear watched" else "Clear ${watched.size} watched",
                enabled = watched.isNotEmpty(),
                icon = Icons.Outlined.DeleteOutline,
                onClick = { onClearWatched(watched) },
            )
        }
        Spacer(Modifier.height(8.dp))
        if (downloads.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeleteFinishedPill(
                    label = if (ready.isEmpty()) "Delete finished" else "Delete ${ready.size} finished",
                    enabled = ready.isNotEmpty(),
                    onClick = { confirmFinished = true },
                )
                DeleteFinishedPill(
                    label = "Delete a show",
                    enabled = shows.isNotEmpty(),
                    onClick = { pickingShow = true },
                )
            }
        }
        if (held > 0) {
            Text(
                text = if (held == 1) {
                    "1 download is waiting for Wi-Fi"
                } else {
                    "$held downloads are waiting for Wi-Fi"
                },
                style = KittyType.meta,
                color = KittyMono.Silver,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-delete after watching", style = KittyType.cardTitle, color = Color.White)
                Text(
                    "Removes a saved episode once you've watched it.",
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                )
            }
            KittySwitch(
                checked = autoDelete,
                onCheckedChange = { on ->
                    autoDelete = on
                    DownloadPrefs.setAutoDelete(context, on)
                    if (on && watched.isNotEmpty()) onClearWatched(watched)
                },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text("Save quality", style = KittyType.cardTitle, color = Color.White)
            Text(
                "Remembered for the next episode you save. A source with one file saves as it streams.",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DownloadQuality.entries.forEach { option ->
                    QualityPill(
                        label = option.label,
                        selected = option == quality,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            quality = option
                            DownloadSettings.setQuality(context, option)
                        },
                    )
                }
            }
        }
        if (downloads.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "No downloads yet",
                    style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Text(
                    "Save an episode from a title page or the player and it lands here.",
                    style = KittyType.meta,
                    color = KittyMono.Silver,
                )
            }
        }
        if (selecting) {
            val selectedRows = downloads.filter { "${it.anilistId}:${it.episode}" in selectedIds }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${selectedIds.size} selected",
                    style = KittyType.cardTitle,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                MonoOutlinePill(
                    label = "Delete",
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = {
                        onDeleteSelected(selectedRows)
                        onCancelSelection()
                    },
                )
                MonoOutlinePill(
                    label = "Cancel",
                    icon = Icons.Outlined.Close,
                    onClick = onCancelSelection,
                )
            }
        }
        val sections = listOf(
            Triple("DOWNLOADING", active, false),
            Triple("PAUSED", paused, false),
            Triple("READY", ready, false),
            Triple("FAILED", failed, true),
        )
        sections.forEach { (label, rows, isFailed) ->
            if (rows.isEmpty()) return@forEach
            SpaceLabel("$label · ${rows.size}")
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp)),
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                    val selected = "${row.anilistId}:${row.episode}" in selectedIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (selected) KittyMono.Graphite else Color.Transparent)
                            .combinedClickable(
                                onClick = {
                                    when {
                                        selecting -> onRowTapWhileSelecting(row)
                                        row.phase == DownloadPhase.READY.name -> onPlay(row)
                                        row.phase == DownloadPhase.FAILED.name -> onRetry(row)
                                        row.phase == DownloadPhase.PAUSED.name -> resumeRow(row)
                                        else -> Unit
                                    }
                                },
                                onLongClick = { onRowLongPress(row) },
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KittyImage(
                            url = covers[row.anilistId],
                            contentDescription = null,
                            widthPx = 160,
                            heightPx = 240,
                            modifier = Modifier
                                .width(44.dp)
                                .height(62.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                row.title.substringBefore(" · ").ifBlank { "Episode ${row.episode}" },
                                style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = if (row.phase == DownloadPhase.READY.name) {
                                val bytes = downloadRowBytes(row)
                                listOfNotNull(
                                    "EP ${row.episode}",
                                    bytes.takeIf { it > 0 }?.let { formatDownloadBytes(it) },
                                    "Ready to play",
                                ).joinToString(" · ")
                            } else if (downloadHoldReason(row.phase, wifiOnly, unmetered) != null) {
                                // Held by the Wi-Fi only switch, not by the queue behind it.
                                "EP ${row.episode} · Waiting for Wi-Fi"
                            } else {
                                subtitleFor(row)
                            }
                            if (isFailed) {
                                // Monochrome failed state: a white alert mark and a plain label,
                                // not a warning colour. The reason stays in the grey line below.
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "Failed",
                                        style = KittyType.meta.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                }
                            }
                            Text(
                                sub,
                                style = KittyType.meta,
                                color = KittyMono.Silver,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (row.phase == DownloadPhase.RUNNING.name || row.phase == DownloadPhase.QUEUED.name) {
                                Box(
                                    Modifier
                                        .padding(top = 6.dp)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(KittyMono.Line),
                                ) {
                                    val f = (row.progressPercent / 100f).coerceIn(0f, 1f)
                                    if (f > 0f) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(f)
                                                .height(3.dp)
                                                .background(KittyGreen),
                                        )
                                    }
                                }
                            }
                        }
                        when (row.phase) {
                            DownloadPhase.READY.name -> {
                                RowCircle(Icons.Outlined.PlayArrow, "Play episode ${row.episode}", filled = true) { onPlay(row) }
                                Spacer(Modifier.width(8.dp))
                                RowCircle(Icons.Outlined.DeleteOutline, "Delete episode ${row.episode}") { onDelete(row) }
                            }
                            DownloadPhase.FAILED.name ->
                                RowCircle(Icons.Outlined.Refresh, "Retry episode ${row.episode}", filled = true) { onRetry(row) }
                            DownloadPhase.PAUSED.name -> {
                                RowCircle(Icons.Outlined.PlayArrow, "Resume episode ${row.episode}", filled = true) { resumeRow(row) }
                                Spacer(Modifier.width(8.dp))
                                RowCircle(Icons.Outlined.Close, "Cancel episode ${row.episode}") { onCancel(row) }
                            }
                            else -> {
                                RowCircle(Icons.Outlined.Pause, "Pause episode ${row.episode}") { pauseRow(row) }
                                Spacer(Modifier.width(8.dp))
                                RowCircle(Icons.Outlined.Close, "Cancel episode ${row.episode}") { onCancel(row) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        if (confirmFinished) {
            AlertDialog(
                onDismissRequest = { confirmFinished = false },
                containerColor = KittyMono.Coal,
                title = {
                    Text("Delete all finished downloads?", color = Color.White, fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        text = "This removes ${ready.size} saved " +
                            (if (ready.size == 1) "episode" else "episodes") +
                            " from this phone. Downloads still saving stay.",
                        color = KittyMono.Silver,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmFinished = false
                            onDeleteFinished(ready)
                        },
                    ) {
                        Text("Delete", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmFinished = false }) {
                        Text("Cancel", color = KittyMono.Silver)
                    }
                },
            )
        }
        if (pickingShow) {
            AlertDialog(
                onDismissRequest = { pickingShow = false },
                containerColor = KittyMono.Coal,
                title = {
                    Text("Delete a show", color = Color.White, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        shows.forEach { show ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .spacePress {
                                        pickingShow = false
                                        confirmShow = show
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    show.title,
                                    style = KittyType.body,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    if (show.count == 1) "1 download" else "${show.count} downloads",
                                    style = KittyType.meta,
                                    color = KittyMono.Silver,
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { pickingShow = false }) {
                        Text("Cancel", color = KittyMono.Silver)
                    }
                },
            )
        }
        confirmShow?.let { show ->
            AlertDialog(
                onDismissRequest = { confirmShow = null },
                containerColor = KittyMono.Coal,
                title = {
                    Text("Delete every download of ${show.title}?", color = Color.White, fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        text = "This removes " +
                            (if (show.count == 1) "1 download" else "${show.count} downloads") +
                            " from this phone, saved episodes included.",
                        color = KittyMono.Silver,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmShow = null
                            scope.launch {
                                runCatching { EpisodeDownloads.removeShow(context, show.anilistId) }
                            }
                        },
                    ) {
                        Text("Delete", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmShow = null }) {
                        Text("Cancel", color = KittyMono.Silver)
                    }
                },
            )
        }
    }
}

@Composable
private fun ManagerCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun LegendDot(color: Color) {
    Box(
        Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * One row action. 48dp so every control in the list is a real touch target;
 * the icon keeps the 19dp size the manager has always drawn.
 */
@Composable
private fun RowCircle(icon: ImageVector, description: String, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.Transparent)
            .border(1.dp, if (filled) Color.White else KittyMono.Line, CircleShape)
            .spacePress(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) Color.Black else Color.White, modifier = Modifier.size(19.dp))
    }
}

/** One of the four save-quality choices: solid white when it is the remembered one. */
@Composable
private fun QualityPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(48.dp)
            .clip(MonoPillShape)
            .background(if (selected) Color.White else Color.Transparent)
            .border(1.dp, if (selected) Color.White else KittyMono.Ash, MonoPillShape)
            .spacePress(onClick)
            .semantics { contentDescription = "Save quality $label" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = KittyType.chip,
            color = if (selected) Color.Black else Color.White,
            maxLines = 1,
        )
    }
}

/** Outline pill at the 48dp touch target the rest of the manager uses. */
@Composable
private fun DeleteFinishedPill(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(48.dp)
            .clip(MonoPillShape)
            .border(1.dp, if (enabled) KittyMono.Ash else KittyMono.Line, MonoPillShape)
            .spacePress { if (enabled) onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = if (enabled) Color.White else KittyMono.Ash,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(label, style = KittyType.chip, color = if (enabled) Color.White else KittyMono.Ash)
        }
    }
}
