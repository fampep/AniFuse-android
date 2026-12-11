// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restore
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.VaultRevisionDto
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Server-kept sealed snapshots of watch history. Restoring merges the snapshot
 * into this phone; newer local rows always win, so it cannot roll playback back
 * by accident.
 */
@Composable
fun VaultSnapshotsPage(
    accountStore: AccountStore,
    accountSync: AccountSync,
    onBack: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var revisions by remember { mutableStateOf<List<VaultRevisionDto>?>(null) }
    var busyId by remember { mutableStateOf<Long?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(accountStore.sessionToken, reload) {
        revisions = if (accountStore.sessionToken.isNullOrBlank()) {
            emptyList()
        } else {
            accountSync.listRevisions()
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 860.dp)
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SpacePageHeader(
                    title = "Cloud snapshots",
                    subtitle = "Encrypted copies of your progress",
                    onBack = onBack,
                    eyebrow = "ACCOUNT",
                )
            }
            item {
                Text(
                    "AniFuse keeps the last 20 sealed snapshots of your watch history. " +
                        "Restoring merges a snapshot into this phone; newer local progress is kept.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            note?.let { text ->
                item {
                    Text(
                        text,
                        color = palette.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            when {
                accountStore.sessionToken.isNullOrBlank() -> item {
                    KittyEmptyState(
                        title = "Sign in first",
                        body = "Snapshot history belongs to your AniFuse account.",
                    )
                }
                revisions == null -> item {
                    Text("Loading snapshots…", color = palette.muted, fontSize = 13.sp)
                }
                revisions!!.isEmpty() -> item {
                    KittyEmptyState(
                        title = "No snapshots yet",
                        body = "Sign in, play an episode, and a snapshot of your progress appears here.",
                    )
                }
                else -> items(revisions!!.distinctBy { it.id }, key = { it.id }) { revision ->
                    SnapshotRow(
                        revision = revision,
                        busy = busyId == revision.id,
                        onRestore = {
                            if (busyId == null) {
                                busyId = revision.id
                                note = null
                                scope.launch {
                                    note = accountSync.restoreRevision(revision.id)
                                    busyId = null
                                    reload += 1
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SnapshotRow(
    revision: VaultRevisionDto,
    busy: Boolean,
    onRestore: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 10.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                snapshotLabel(revision.createdAt),
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Text(
                "${(revision.bytes / 1024).coerceAtLeast(1)} KB · sealed snapshot",
                color = palette.muted,
                fontSize = 11.sp,
            )
        }
        IconTextAction(
            Icons.Outlined.Restore,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(palette.accent.copy(alpha = 0.10f))
                .border(0.6.dp, palette.accent.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
                .clickable(enabled = !busy, onClick = onRestore)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            tint = if (busy) palette.faint else palette.accent,
        ) {
            Text(
                if (busy) "Restoring…" else "Restore",
                color = if (busy) palette.faint else palette.accent,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}

private fun snapshotLabel(raw: String): String = runCatching {
    OffsetDateTime.parse(raw)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm"))
}.getOrDefault(raw)
