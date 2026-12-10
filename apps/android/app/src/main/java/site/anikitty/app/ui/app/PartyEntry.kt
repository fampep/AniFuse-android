// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Close
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import site.anikitty.app.AnikittyApp
import site.anikitty.app.MainActivity
import site.anikitty.app.data.account.partyInviteCode
import site.anikitty.app.data.account.partyRoomIdFromCode
import site.anikitty.app.data.alerts.followedForAlerts
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.kittySheetIn

/** Opens the title at an episode, the same way a new-episode alert does. */
internal fun openPartyEpisode(context: Context, anilistId: Int, episode: Int) {
    context.startActivity(
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TITLE_ID, anilistId)
            putExtra(MainActivity.EXTRA_EPISODE, episode)
        },
    )
}

internal fun sharePartyInvite(context: Context, name: String?, roomId: String) {
    val code = partyInviteCode(roomId)
    val text = buildString {
        append("Join my AniFuse watch party")
        if (!name.isNullOrBlank()) append(": ").append(name)
        append("\nRooms › Join a party › code ").append(code)
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Invite to watch party").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun MonoDialogFrame(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .kittySheetIn()
                .fillMaxWidth()
                .clip(MonoCardShape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, MonoCardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = KittyType.heading, color = KittyMono.White)
            content()
        }
    }
}

/** Pick a show from Continue watching; the party starts on its next episode. */
@Composable
internal fun StartPartyDialog(
    onDismiss: () -> Unit,
    onPick: (anilistId: Int, episode: Int, title: String, cover: String?) -> Unit,
) {
    val context = LocalContext.current
    var shows by remember { mutableStateOf<List<WatchHistoryEntity>?>(null) }
    LaunchedEffect(Unit) {
        val app = context.applicationContext as? AnikittyApp
        shows = runCatching { followedForAlerts(app?.database?.watchHistoryDao()?.getAll().orEmpty()).take(12) }
            .getOrDefault(emptyList())
    }
    MonoDialogFrame("Start a watch party", onDismiss) {
        val list = shows
        when {
            list == null -> Text("Loading your shows…", style = KittyType.meta, color = KittyMono.Silver)
            list.isEmpty() -> Text(
                "Watch something first; parties start from Continue watching.",
                style = KittyType.meta,
                color = KittyMono.Silver,
            )
            else -> LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(list.distinctBy { it.anilistId }, key = { it.anilistId }) { show ->
                    val next = (show.episodesFinished() + 1).let { ep ->
                        show.totalEpisodes?.takeIf { it > 0 }?.let { ep.coerceAtMost(it) } ?: ep
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .spacePress { onPick(show.anilistId, next, show.title, show.coverImageUrl) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KittyImage(
                            url = show.coverImageUrl,
                            contentDescription = null,
                            widthPx = 120,
                            heightPx = 180,
                            modifier = Modifier.width(36.dp).height(52.dp).clip(RoundedCornerShape(4.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(show.title, style = KittyType.cardTitle, color = KittyMono.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("EP $next", style = KittyType.meta, color = KittyMono.Silver)
                        }
                    }
                }
            }
        }
        MonoOutlinePill("Cancel", onClick = onDismiss, icon = Icons.Outlined.Close)
    }
}

@Composable
internal fun JoinPartyDialog(
    onDismiss: () -> Unit,
    onJoin: (roomId: String, onError: (String) -> Unit) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    MonoDialogFrame("Join a party", onDismiss) {
        Text("Paste the code from the invite.", style = KittyType.meta, color = KittyMono.Silver)
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(KittyMono.Black)
                .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (code.isEmpty()) Text("abcde-fghij", style = KittyType.mono, color = KittyMono.Ash)
            BasicTextField(
                value = code,
                onValueChange = {
                    code = it.take(120)
                    error = null
                },
                singleLine = true,
                textStyle = KittyType.mono.copy(color = KittyMono.White),
                cursorBrush = SolidColor(KittyMono.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        error?.let { Text(it, style = KittyType.meta, color = KittyMono.Silver) }
        val roomId = partyRoomIdFromCode(code)
        MonoWhitePill("Join", modifier = Modifier.fillMaxWidth(), enabled = roomId != null, icon = Icons.AutoMirrored.Outlined.Login) {
            if (roomId != null) onJoin(roomId) { error = it }
        }
    }
}
