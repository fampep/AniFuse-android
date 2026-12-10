// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.BackupStatusDto
import site.anikitty.app.data.account.MangaProgressBackup
import site.anikitty.app.data.account.formatBytes
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittyShimmerBox
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Settings > Account & data: the server's nightly backups (kept on the
 * AniFuse server, plus the Proton Drive copy when it is set up), the
 * encrypted vault, and the way to export everything.
 */
@Composable
internal fun AccountDataPage(
    accountApi: AccountApi,
    accountSync: AccountSync?,
    signedIn: Boolean,
    bannerUrl: String?,
    onExport: () -> Unit,
    onBack: () -> Unit,
) {
    var status by remember { mutableStateOf<BackupStatusDto?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var snapshots by remember { mutableStateOf<Int?>(null) }
    var createdAt by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mangaNote by remember { mutableStateOf<String?>(null) }
    var mangaBusy by remember { mutableStateOf(false) }
    val mangaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            mangaBusy = true
            mangaNote = withContext(Dispatchers.IO) { importMangaProgress(context, uri) }
            mangaBusy = false
        }
    }
    LaunchedEffect(reload) {
        failed = false
        runCatchingCancellable { accountApi.backupStatus() }
            .onSuccess { status = it }
            .onFailure { failed = true }
    }
    LaunchedEffect(signedIn) {
        if (signedIn && accountSync != null) snapshots = accountSync.listRevisions().size
    }
    // The public profile is the one place the server says when the account was made.
    LaunchedEffect(signedIn, accountSync) {
        createdAt = null
        if (!signedIn) return@LaunchedEffect
        val username = accountSync?.profile?.value?.username?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        createdAt = runCatchingCancellable { accountApi.publicProfile(username) }.getOrNull()?.createdAt
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MonoSubHeader("Account & data", onBack)
        // Shown only when the server actually said when the account was made.
        accountCreatedLabel(createdAt)?.let { made ->
            MonoCard { MonoValueRow("Account created", made) }
        }
        val current = status
        when {
            current != null -> BackupsCard(current, bannerUrl)
            failed -> MonoCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backups", style = KittyType.heading, color = KittyMono.White)
                    Text(
                        "Couldn't reach the AniFuse server to check backups.",
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                    )
                    MonoOutlinePill("Try again", icon = Icons.Outlined.Refresh) { reload++ }
                }
            }
            else -> KittyShimmerBox(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                shape = RoundedCornerShape(6.dp),
            )
        }
        MonoCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your vault", style = KittyType.heading, color = KittyMono.White)
                Text(
                    "Encrypted on our server. Restorable after a password reset.",
                    style = KittyType.meta,
                    color = KittyMono.Silver,
                )
                if (signedIn) {
                    val synced = accountSync?.lastSyncedAtMs?.takeIf { it > 0 }
                    val parts = listOfNotNull(
                        synced?.let { "This phone last synced ${backupTimeLabel(Instant.ofEpochMilli(it))}" },
                        snapshots?.let { "$it snapshot${if (it == 1) "" else "s"} kept" },
                    )
                    if (parts.isNotEmpty()) {
                        Text(parts.joinToString(" · "), style = KittyType.mono, color = KittyMono.Ash)
                    }
                } else {
                    Text("Sign in to keep a vault on the server.", style = KittyType.meta, color = KittyMono.Ash)
                }
                Spacer(Modifier.height(8.dp))
                MonoWhitePill("Export my data", modifier = Modifier.fillMaxWidth(), onClick = onExport, icon = Icons.Outlined.FileDownload)
            }
        }
        MonoCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reading progress backup", style = KittyType.heading, color = KittyMono.White)
                Text(
                    "Manga chapters and pages, so a new phone keeps both halves of your library. " +
                        "A newer save on this phone stays.",
                    style = KittyType.meta,
                    color = KittyMono.Silver,
                )
                Spacer(Modifier.height(8.dp))
                MonoWhitePill(
                    label = "Export reading progress",
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.FileDownload,
                    onClick = {
                        scope.launch {
                            val rows = withContext(Dispatchers.IO) { mangaProgressRows(context) }
                            if (rows.isEmpty()) {
                                mangaNote = "No reading progress to export yet"
                                return@launch
                            }
                            mangaNote = runCatching { MangaProgressBackup.share(context, rows) }
                                .fold(
                                    onSuccess = { "Reading progress exported" },
                                    onFailure = { "Couldn't open the share sheet" },
                                )
                        }
                    },
                )
                AccountOutlinePill(
                    label = if (mangaBusy) "Importing…" else "Import reading progress",
                    icon = Icons.Outlined.FileUpload,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        mangaPicker.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream"),
                        )
                    },
                )
                mangaNote?.let { Text(it, style = KittyType.mono, color = KittyMono.Ash) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BackupsCard(status: BackupStatusDto, bannerUrl: String?) {
    MonoCard {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Backups", style = KittyType.heading, color = KittyMono.White)
                HealthLine(status.health)
            }
            if (!bannerUrl.isNullOrBlank()) {
                KittyImage(
                    url = bannerUrl,
                    contentDescription = null,
                    widthPx = 480,
                    heightPx = 270,
                    modifier = Modifier
                        .width(132.dp)
                        .height(74.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        MonoValueRow("Last backup", status.lastBackupAt?.let { backupTimeLabel(it) } ?: "None yet")
        MonoHairline()
        MonoValueRow("Where", status.storageLabel)
        MonoHairline()
        MonoValueRow("Off-site", offsiteLabel(status.offsiteState, status.offsiteLastSync), KittyMono.Silver)
        offsiteCopyLabel(status)?.let { copy ->
            MonoHairline()
            MonoValueRow("Off-site copy", copy, KittyMono.Silver)
            Text(
                "Only the newest backup is kept off-site.",
                color = KittyMono.Silver,
                style = KittyType.meta,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        MonoHairline()
        MonoValueRow(
            "Kept on server",
            buildString {
                append("${status.retentionDays} days")
                if (status.kept > 0) append(" · ${status.kept} copies")
            },
        )
        status.diskFreePercent?.let {
            MonoHairline()
            MonoValueRow("Server space free", "$it%", KittyMono.Silver)
        }
        if (status.daily.isNotEmpty()) {
            SizeBars(status.daily)
        }
        if (status.lastBackupBytes > 0) {
            Text(
                "Latest copy ${formatBytes(status.lastBackupBytes)}",
                style = KittyType.mono,
                color = KittyMono.Ash,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun HealthLine(health: String) {
    val (label, filled) = when (health) {
        "healthy" -> "Healthy" to true
        "stale" -> "Late: no backup in 36 hours" to false
        "failed" -> "Last run failed" to false
        else -> "Not reported yet" to false
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .then(
                    if (filled) {
                        Modifier.background(KittyMono.White)
                    } else {
                        Modifier.border(1.5.dp, KittyMono.Silver, CircleShape)
                    },
                ),
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = KittyType.body, color = if (filled) KittyMono.White else KittyMono.Silver)
    }
}

/** One white bar per day; days without a dump show a faint stub. */
@Composable
private fun SizeBars(daily: List<Pair<String, Long>>) {
    val max = daily.maxOf { it.second }.coerceAtLeast(1L)
    val withDumps = daily.count { it.second > 0 }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .semantics { contentDescription = "Daily backup sizes, $withDumps of ${daily.size} days" },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            daily.forEach { (_, bytes) ->
                val fraction = if (bytes > 0) (bytes.toFloat() / max).coerceIn(0.12f, 1f) else 0.04f
                Box(
                    Modifier
                        .width(6.dp)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (bytes > 0) KittyMono.White else KittyMono.Line),
                )
            }
        }
        MonoHairline(Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("${daily.size} days ago", style = KittyType.meta, color = KittyMono.Silver, modifier = Modifier.weight(1f))
            Text("Today", style = KittyType.meta, color = KittyMono.Silver)
        }
    }
}

/** "anifuse-….tar.age · 1.2 MB" when the server keeps a single off-site copy. */
internal fun offsiteCopyLabel(status: BackupStatusDto): String? {
    if (status.offsiteState == "not_configured" || status.offsiteRetentionPolicy != "single_latest") return null
    val size = status.offsiteRemoteBytes.takeIf { it > 0L }?.let { formatBytes(it) }
    return listOfNotNull(status.offsiteRemoteName, size).joinToString(" · ").ifBlank { "Newest backup" }
}

/** "Not set up" is neutral, never an error. */
internal fun offsiteLabel(state: String, lastSync: Instant?, zone: ZoneId = ZoneId.systemDefault()): String = when (state) {
    "ok" -> "Proton Drive · " + (lastSync?.let { backupTimeLabel(it, zone) } ?: "synced")
    "failed" -> "Proton Drive · last sync failed"
    else -> "Not set up"
}

/** "Today 04:30", "Yesterday 04:30", "2 Dec 04:30" in the phone's zone. */
internal fun backupTimeLabel(at: Instant, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String {
    val local = at.atZone(zone)
    val time = local.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    return when (local.toLocalDate()) {
        today -> "Today $time"
        today.minusDays(1) -> "Yesterday $time"
        else -> local.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())) + " " + time
    }
}

/**
 * "30 Nov 2026" from the server's RFC 3339 time, in the phone's zone. Null when
 * the server sent nothing, so the page shows no row instead of a made-up date.
 */
internal fun accountCreatedLabel(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    val local = runCatching { OffsetDateTime.parse(text).atZoneSameInstant(ZoneId.systemDefault()) }.getOrNull()
        ?: return null
    return local.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
}

/** Outline pill at the 48dp touch target the white pill beside it uses. */
@Composable
private fun AccountOutlinePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(48.dp)
            .clip(MonoPillShape)
            .border(1.dp, KittyMono.Ash, MonoPillShape)
            .spacePress(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = KittyType.body, color = KittyMono.White)
        }
    }
}

private const val MANGA_IMPORT_MAX_CHARS = 2_000_000

/** Every reading-progress row on this phone, newest first. */
private suspend fun mangaProgressRows(context: Context): List<site.anikitty.app.data.local.MangaProgressEntity> =
    runCatching {
        (context.applicationContext as AnikittyApp).database.mangaProgressDao().getAll()
    }.getOrDefault(emptyList())

/** Reads at most [MANGA_IMPORT_MAX_CHARS] so a huge file cannot be loaded whole. */
private fun readImportText(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        input.bufferedReader().use { reader ->
            val out = StringBuilder()
            val buf = CharArray(8192)
            while (out.length <= MANGA_IMPORT_MAX_CHARS) {
                val count = reader.read(buf)
                if (count < 0) break
                val room = MANGA_IMPORT_MAX_CHARS + 1 - out.length
                out.append(buf, 0, minOf(count, room))
                if (count > room) break
            }
            out.toString()
        }
    }
}.getOrNull()

/**
 * Merges one reading-progress file into this phone. Rows are written straight
 * to the table the reader observes, so the library repaints on its own; the
 * account keeps whichever copy is newer, so this never rolls the server back.
 */
private suspend fun importMangaProgress(context: Context, uri: Uri): String {
    val text = readImportText(context, uri) ?: return "Couldn't read that file"
    val file = MangaProgressBackup.read(text) ?: return "That file isn't an AniFuse reading backup"
    val dao = runCatching {
        (context.applicationContext as AnikittyApp).database.mangaProgressDao()
    }.getOrNull() ?: return "Couldn't open the library on this phone"
    val merge = MangaProgressBackup.apply(
        entries = file.entries,
        current = { key -> dao.get(key) },
        write = { row -> dao.upsert(row) },
    )
    return MangaProgressBackup.summary(merge.added, merge.updated, merge.kept, file.skipped)
}
