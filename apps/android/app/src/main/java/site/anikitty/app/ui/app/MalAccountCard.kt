// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.mal.MalAccount
import site.anikitty.app.data.mal.MalSyncMode
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

private val CardShape = RoundedCornerShape(6.dp)

/**
 * MyAnimeList connection. The link is stored on the AniFuse account, so it follows
 * you to every device; Disconnect removes it from the account everywhere. Also holds
 * the sync mode, the first-connect choice and Reset watch history.
 */
@Composable
internal fun MalAccountCard(
    modifier: Modifier = Modifier,
    accountStore: AccountStore? = null,
    accountSync: AccountSync? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by MalAccount.state.collectAsStateWithLifecycle()
    val pending by MalAccount.pendingCount.collectAsStateWithLifecycle()
    val notices by MalAccount.notices.collectAsStateWithLifecycle()
    val onAccount = accountStore?.signedIn == true
    var confirmDisconnect by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var resetNote by remember { mutableStateOf<String?>(null) }

    if (!MalAccount.isConfigured()) {
        MalHairline(modifier) {
            Text("MyAnimeList", style = KittyType.section, color = KittyMono.White)
            Spacer(Modifier.height(6.dp))
            Text(
                "This build has no MyAnimeList key, so list sync is off. Your library stays on this phone.",
                style = KittyType.caption,
                color = KittyMono.Silver,
            )
            if (accountSync != null) {
                Spacer(Modifier.height(16.dp))
                ResetSection(resetting) { confirmReset = true }
            }
        }
        ResetDialog(
            show = confirmReset,
            rebuilds = false,
            onConfirm = {
                confirmReset = false
                resetting = true
                scope.launch {
                    resetNote = accountSync?.resetWatchHistory()
                    resetting = false
                }
            },
            onDismiss = { confirmReset = false },
        )
        resetNote?.let { Note(it) }
        return
    }

    MalHairline(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.connected) {
                ProfileMark(imageUrl = state.picture, size = 48.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, KittyMono.Line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.connected) "@${state.name ?: "MyAnimeList"}" else "MyAnimeList",
                    style = KittyType.section,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        !state.connected -> "Not connected"
                        onAccount -> "Connected to your AniFuse account"
                        else -> "Connected on this phone only"
                    },
                    style = KittyType.caption,
                    color = KittyMono.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            when {
                !state.connected && onAccount ->
                    "Connect once and it stays linked to your AniFuse account. Every device you sign in on syncs the same list."
                !state.connected ->
                    "Sign in to AniFuse to keep MyAnimeList on all your devices. Without an account it stays on this phone."
                pending > 0 ->
                    "$pending ${if (pending == 1) "change is" else "changes are"} waiting to send. They go out when you are online."
                onAccount -> "Progress, status and scores sync. Other devices pick this up the next time they sync."
                else -> "Progress, status and scores sync. Sign in to AniFuse to use it on your other devices too."
            },
            style = KittyType.caption,
            color = KittyMono.Silver,
        )

        Spacer(Modifier.height(16.dp))
        if (state.connected) {
            SolidPill(
                if (state.busy) "Syncing…" else "Sync now",
                Icons.Outlined.Sync,
                { if (!state.busy) MalAccount.pullNow() },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
            Spacer(Modifier.height(8.dp))
            LinePill(
                "Disconnect",
                Icons.Outlined.LinkOff,
                { confirmDisconnect = true },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
        } else {
            SolidPill(
                if (state.busy) "Connecting…" else "Connect MyAnimeList",
                Icons.Outlined.Link,
                { if (!state.busy) MalAccount.connect(context) },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
        }

        state.message?.let { Note(it) }

        if (state.connected && !notices.libraryOffered) {
            Spacer(Modifier.height(24.dp))
            Eyebrow("FIRST TIME")
            Spacer(Modifier.height(8.dp))
            Text(
                "Which list should win? Sending adds this phone's titles to MyAnimeList; higher progress wins and titles without a MyAnimeList id are skipped. Replacing makes this phone match your MyAnimeList list.",
                style = KittyType.caption,
                color = KittyMono.Silver,
            )
            Spacer(Modifier.height(12.dp))
            SolidPill(
                "Send my library",
                Icons.Outlined.CloudUpload,
                { if (!state.busy) MalAccount.sendLibrary() },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
            Spacer(Modifier.height(8.dp))
            LinePill(
                "Replace with my MyAnimeList list",
                Icons.Outlined.CloudDownload,
                { if (!state.busy) MalAccount.replaceWithMal() },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = { MalAccount.dismissLibraryOffer() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Not now", color = KittyMono.Silver, style = KittyType.button) }
        }

        if (state.connected) {
            Spacer(Modifier.height(24.dp))
            Eyebrow("AUTOMATIC SYNC")
            Spacer(Modifier.height(8.dp))
            ModeRow(
                title = "Merge",
                detail = "Every 15 minutes. Higher progress wins and nothing is removed.",
                selected = notices.autoMode == MalSyncMode.MERGE,
            ) { MalAccount.setAutoMode(MalSyncMode.MERGE) }
            Spacer(Modifier.height(8.dp))
            ModeRow(
                title = "MyAnimeList as-is",
                detail = "Every 15 minutes. Changes here go first, then progress, status and scores are set to MyAnimeList's, even if lower. Nothing is removed without asking.",
                selected = notices.autoMode == MalSyncMode.OVERWRITE,
            ) { MalAccount.setAutoMode(MalSyncMode.OVERWRITE) }
            Spacer(Modifier.height(8.dp))
            LinePill(
                "Use MyAnimeList as-is once",
                Icons.Outlined.CloudDownload,
                { if (!state.busy) MalAccount.startOverwrite() },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
        }

        if (accountSync != null) {
            Spacer(Modifier.height(24.dp))
            ResetSection(resetting) { confirmReset = true }
            resetNote?.let { Note(it) }
        }
        MalOverwriteDialog()
    }

    DisconnectDialog(
        show = confirmDisconnect,
        onAccount = onAccount,
        onConfirm = {
            confirmDisconnect = false
            MalAccount.disconnect()
        },
        onDismiss = { confirmDisconnect = false },
    )
    ResetDialog(
        show = confirmReset,
        rebuilds = state.connected,
        onConfirm = {
            confirmReset = false
            resetting = true
            resetNote = null
            scope.launch {
                resetNote = accountSync?.resetWatchHistory()
                resetting = false
                if (MalAccount.isConnected) MalAccount.pullNow()
            }
        },
        onDismiss = { confirmReset = false },
    )
}

@Composable
private fun ResetSection(resetting: Boolean, onClick: () -> Unit) {
    Eyebrow("START OVER")
    Spacer(Modifier.height(8.dp))
    Text(
        "Clears your library, progress, watch stats and Continue watching on this phone and your AniFuse account. Your other devices clear theirs the next time they sync. Your MyAnimeList list is not changed.",
        style = KittyType.caption,
        color = KittyMono.Silver,
    )
    Spacer(Modifier.height(12.dp))
    LinePill(
        if (resetting) "Resetting…" else "Reset watch history",
        Icons.Outlined.WarningAmber,
        { if (!resetting) onClick() },
        modifier = Modifier.fillMaxWidth(),
        height = 48.dp,
    )
}

@Composable
private fun DisconnectDialog(show: Boolean, onAccount: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    if (!show) return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KittyMono.Coal,
        title = { Text("Disconnect MyAnimeList?", color = KittyMono.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (onAccount) {
                        "It is removed from your AniFuse account, so your other devices disconnect too the next time they sync."
                    } else {
                        "It is removed from this phone."
                    },
                    style = KittyType.caption,
                    color = KittyMono.Silver,
                )
                Text(
                    "Changes not sent yet are dropped. Your library and your MyAnimeList list stay as they are. You can connect again any time.",
                    style = KittyType.caption,
                    color = KittyMono.Silver,
                )
                Spacer(Modifier.height(4.dp))
                SolidPill("Disconnect", Icons.Outlined.LinkOff, onConfirm, modifier = Modifier.fillMaxWidth(), height = 48.dp)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = KittyMono.Silver, style = KittyType.button)
            }
        },
    )
}

@Composable
private fun ResetDialog(show: Boolean, rebuilds: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    if (!show) return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KittyMono.Coal,
        title = { Text("Reset watch history?", color = KittyMono.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "This clears your library, progress, watch stats and Continue watching on this phone and on your AniFuse account. Other devices clear theirs the next time they sync.",
                    style = KittyType.caption,
                    color = KittyMono.Silver,
                )
                Text(
                    if (rebuilds) {
                        "Then your library is rebuilt from your MyAnimeList list, which also shows that the connection works. Your MyAnimeList list is not changed."
                    } else {
                        "Your MyAnimeList list, if you have one, is not changed."
                    },
                    style = KittyType.caption,
                    color = KittyMono.Silver,
                )
                Text("This cannot be undone.", style = KittyType.caption, color = KittyMono.White)
                Spacer(Modifier.height(4.dp))
                LinePill("Reset history", Icons.Outlined.WarningAmber, onConfirm, modifier = Modifier.fillMaxWidth(), height = 48.dp)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = KittyMono.Silver, style = KittyType.button)
            }
        },
    )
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
        Text("Sync moved to MyAnimeList", style = KittyType.section, color = KittyMono.White)
        Spacer(Modifier.height(6.dp))
        Text(
            "AniList sync has ended. Your library on this phone is untouched. Connect MyAnimeList to keep your progress in sync.",
            style = KittyType.caption,
            color = KittyMono.Silver,
        )
        Spacer(Modifier.height(12.dp))
        SolidPill("Connect", Icons.Outlined.Link, { MalAccount.connect(context) }, modifier = Modifier.fillMaxWidth(), height = 48.dp)
        Spacer(Modifier.height(8.dp))
        LinePill("Not now", Icons.Outlined.Close, { MalAccount.dismissMovedNotice() }, modifier = Modifier.fillMaxWidth(), height = 48.dp)
    }
}

@Composable
private fun ModeRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress(onClick)
            .clip(CardShape)
            .border(1.dp, if (selected) KittyMono.White else KittyMono.Line, CardShape)
            .semantics { this.selected = selected }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (selected) Icons.Outlined.Check else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) KittyMono.White else KittyMono.Silver,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = KittyType.cardTitle, color = KittyMono.White)
            Text(detail, style = KittyType.caption, color = KittyMono.Silver)
        }
    }
}

@Composable
private fun Eyebrow(text: String) {
    Text(text, style = KittyType.label, color = KittyMono.Silver)
}

@Composable
private fun Note(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text, style = KittyType.caption, color = KittyMono.White)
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
                    style = KittyType.caption,
                    color = KittyMono.Silver,
                )
                if (a.localOnly > 0) {
                    Text(
                        "${a.localOnly} ${plural(a.localOnly, "title is", "titles are")} on your AniFuse list but not on MyAnimeList. Keep them, or take them off your list (watch history stays). Removing cannot be undone.",
                        style = KittyType.caption,
                        color = KittyMono.Silver,
                    )
                }
                Spacer(Modifier.height(4.dp))
                SolidPill(
                    "Replace, keep the ${a.localOnly}".takeIf { a.localOnly > 0 } ?: "Replace",
                    Icons.Outlined.Check,
                    { MalAccount.confirmOverwrite(removeLocalOnly = false) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                )
                if (a.localOnly > 0) {
                    // Danger, monochrome: outlined white with a warning mark and the count.
                    LinePill(
                        "Replace and remove ${a.localOnly}",
                        Icons.Outlined.WarningAmber,
                        { MalAccount.confirmOverwrite(removeLocalOnly = true) },
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = { MalAccount.cancelOverwrite() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = KittyMono.Silver, style = KittyType.button)
            }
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
            .clip(CardShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, CardShape)
            .padding(16.dp),
    ) { content() }
}
