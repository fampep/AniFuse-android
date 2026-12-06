// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import site.anikitty.app.data.mal.MalSyncMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.anikitty.app.data.mal.MalAccount
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * MyAnimeList connection: avatar + @name when connected, Sync now / Disconnect,
 * the one-time "Send my library" offer after the first connect, and the
 * status line (queued changes, last result). Monochrome hairline card.
 */
@Composable
internal fun MalAccountCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by MalAccount.state.collectAsStateWithLifecycle()
    val pending by MalAccount.pendingCount.collectAsStateWithLifecycle()
    val notices by MalAccount.notices.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(6.dp)
    if (!MalAccount.isConfigured()) {
        MalHairline(modifier) {
            Text("MyAnimeList", style = KittyType.cardTitle, color = KittyMono.White)
            Spacer(Modifier.height(4.dp))
            Text(
                "This build has no MyAnimeList key, so list sync is off. Your library stays on this phone.",
                style = KittyType.label,
                color = KittyMono.Ash,
            )
        }
        return
    }
    Column(
        modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .border(1.dp, KittyMono.Line, shape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileMark(imageUrl = state.picture.takeIf { state.connected }, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.connected) "@${state.name ?: "MyAnimeList"}" else "MyAnimeList",
                    style = KittyType.cardTitle,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        !state.connected -> "Not connected"
                        pending > 0 -> "Connected · $pending ${if (pending == 1) "change" else "changes"} waiting to send"
                        else -> "Connected · progress, status and scores sync"
                    },
                    style = KittyType.label,
                    color = KittyMono.Ash,
                    maxLines = 2,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.connected) {
                SolidPill(
                    if (state.busy) "Syncing…" else "Sync now",
                    Icons.Outlined.Sync,
                    { if (!state.busy) MalAccount.pullNow() },
                    height = 36.dp,
                )
                LinePill("Use MAL as-is", Icons.Outlined.CloudDownload, { if (!state.busy) MalAccount.startOverwrite() }, height = 36.dp)
            } else {
                SolidPill(
                    if (state.busy) "Connecting…" else "Connect",
                    Icons.Outlined.Link,
                    { if (!state.busy) MalAccount.connect(context) },
                    height = 36.dp,
                )
            }
        }
        if (state.connected && !notices.libraryOffered) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Which list should win? Send my library adds this phone's titles to MyAnimeList (higher progress wins, titles without a MyAnimeList id are skipped). Replace makes this phone match your MAL list exactly.",
                style = KittyType.label,
                color = KittyMono.Silver,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolidPill("Send my library", Icons.Outlined.CloudUpload, { if (!state.busy) MalAccount.sendLibrary() }, height = 36.dp)
                LinePill("Replace with my MAL list", Icons.Outlined.CloudDownload, { if (!state.busy) MalAccount.replaceWithMal() }, height = 36.dp)
                LinePill("Not now", Icons.Outlined.Close, { MalAccount.dismissLibraryOffer() }, height = 36.dp)
            }
        }
        if (state.connected) {
            Spacer(Modifier.height(12.dp))
            Text("AUTOMATIC SYNC", style = KittyType.label, color = KittyMono.Ash)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModePill("Merge", notices.autoMode == MalSyncMode.MERGE) { MalAccount.setAutoMode(MalSyncMode.MERGE) }
                ModePill("MyAnimeList as-is", notices.autoMode == MalSyncMode.OVERWRITE) { MalAccount.setAutoMode(MalSyncMode.OVERWRITE) }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (notices.autoMode == MalSyncMode.MERGE) {
                    "On start and every 15 minutes: higher progress wins, nothing is removed."
                } else {
                    "On start and every 15 minutes: changes here are sent first, then progress, status and scores are set to MyAnimeList's, even lower. Nothing is removed without asking."
                },
                style = KittyType.label,
                color = KittyMono.Ash,
            )
        }
        state.message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = KittyType.meta, color = KittyMono.Silver)
        }
        MalOverwriteDialog()
        Spacer(Modifier.height(10.dp))
        Text(
            "MyAnimeList is the only list sync. Changes save on this phone first and are sent when you are online. A sync never lowers progress or removes anything.",
            style = KittyType.label,
            color = KittyMono.Ash,
        )
    }
}

/**
 * One-time notice for people who had AniList linked before sync moved to
 * MyAnimeList. Hidden once they connect MAL or tap Not now.
 */
@Composable
internal fun MalMovedNotice(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notices by MalAccount.notices.collectAsStateWithLifecycle()
    val state by MalAccount.state.collectAsStateWithLifecycle()
    if (!notices.movedFromAniList || state.connected || !MalAccount.isConfigured()) return
    MalHairline(modifier) {
        Text("Sync moved to MyAnimeList", style = KittyType.cardTitle, color = KittyMono.White)
        Spacer(Modifier.height(4.dp))
        Text(
            "AniList sync has ended. Your library on this phone is untouched. Connect MyAnimeList to keep your progress in sync.",
            style = KittyType.label,
            color = KittyMono.Ash,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SolidPill("Connect", Icons.Outlined.Link, { MalAccount.connect(context) }, height = 36.dp)
            LinePill("Not now", Icons.Outlined.Close, { MalAccount.dismissMovedNotice() }, height = 36.dp)
        }
    }
}

@Composable
private fun ModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        SolidPill(label, Icons.Outlined.Check, onClick, height = 32.dp)
    } else {
        LinePill(label, Icons.Outlined.RadioButtonUnchecked, onClick, height = 32.dp)
    }
}

/**
 * Confirm for "Use MyAnimeList as-is". States every count; removing titles
 * that are only on the AniFuse list is its own, clearly marked choice.
 */
@Composable
internal fun MalOverwriteDialog() {
    val ask by MalAccount.overwriteAsk.collectAsStateWithLifecycle()
    val a = ask ?: return
    AlertDialog(
        onDismissRequest = { MalAccount.cancelOverwrite() },
        containerColor = KittyMono.Coal,
        title = { Text("Replace with MyAnimeList?", color = KittyMono.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    buildString {
                        append("${a.updated} ${plural(a.updated, "title")} will be set exactly to MyAnimeList")
                        if (a.lowered > 0) append(", ${a.lowered} with lower progress than now")
                        append(". ${a.added} will be added.")
                        if (a.unsent > 0) append(" ${a.unsent} unsent ${plural(a.unsent, "change")} on this phone will be dropped.")
                    },
                    color = KittyMono.Silver,
                )
                if (a.localOnly > 0) {
                    Text(
                        "${a.localOnly} ${plural(a.localOnly, "title is", "titles are")} on your AniFuse list but not on MyAnimeList. Keep them, or take them off your list (watch history stays). Removing cannot be undone.",
                        color = KittyMono.Silver,
                    )
                }
                Spacer(Modifier.height(4.dp))
                SolidPill("Replace, keep the ${a.localOnly}".takeIf { a.localOnly > 0 } ?: "Replace", Icons.Outlined.Check, { MalAccount.confirmOverwrite(removeLocalOnly = false) }, height = 36.dp)
                if (a.localOnly > 0) {
                    // Danger, monochrome: outlined white with a warning mark and the count.
                    LinePill("Replace and remove ${a.localOnly}", Icons.Outlined.WarningAmber, { MalAccount.confirmOverwrite(removeLocalOnly = true) }, height = 36.dp)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = { MalAccount.cancelOverwrite() }) { Text("Cancel", color = KittyMono.Silver) }
        },
    )
}

private fun plural(n: Int, one: String, many: String = one + "s") = if (n == 1) one else many

@Composable
private fun MalHairline(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .padding(14.dp),
    ) { content() }
}
