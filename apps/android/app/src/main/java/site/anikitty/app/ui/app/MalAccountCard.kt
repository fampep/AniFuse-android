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
import androidx.compose.material3.Text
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
                LinePill("Disconnect", Icons.Outlined.LinkOff, { MalAccount.disconnect() }, height = 36.dp)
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
                "Send my library to MyAnimeList? Titles already on your MAL list keep the higher progress. Titles without a MyAnimeList id are skipped.",
                style = KittyType.label,
                color = KittyMono.Silver,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SolidPill("Send my library", Icons.Outlined.CloudUpload, { if (!state.busy) MalAccount.sendLibrary() }, height = 36.dp)
                LinePill("Not now", Icons.Outlined.Close, { MalAccount.dismissLibraryOffer() }, height = 36.dp)
            }
        }
        state.message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = KittyType.meta, color = KittyMono.Silver)
        }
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
private fun MalHairline(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .padding(14.dp),
    ) { content() }
}
