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
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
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
 * MyAnimeList connection: avatar + @name when connected, Connect / Disconnect,
 * and a one-way "Sync from MAL" import. Monochrome like the AniList card.
 */
@Composable
internal fun MalAccountCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by MalAccount.state.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(6.dp)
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
                    if (state.connected) "Connected · progress, status and scores go to MAL too" else "Not connected",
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
                    if (state.busy) "Syncing…" else "Sync from MAL",
                    Icons.Outlined.CloudDownload,
                    { if (!state.busy) MalAccount.importFromMal() },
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
        state.message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = KittyType.meta, color = KittyMono.Silver)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "AniList stays your main list. Sync from MAL only raises progress and fills gaps; it never removes anything.",
            style = KittyType.label,
            color = KittyMono.Ash,
        )
    }
}
