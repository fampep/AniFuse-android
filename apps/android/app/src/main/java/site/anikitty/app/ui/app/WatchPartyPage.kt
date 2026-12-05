// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import site.anikitty.app.data.account.ChatMessageDto
import site.anikitty.app.data.account.PartySync
import site.anikitty.app.data.account.RoomDto
import site.anikitty.app.data.account.partyClock
import site.anikitty.app.data.account.partyInviteCode
import site.anikitty.app.data.account.partySyncFrame
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittyShimmerBox
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * Watch party (mockup 3): banner art, who is here, the host's playback
 * state, chat in pills, and Invite. The host drives play / pause / seek /
 * episode over the room socket; everyone sees the live position and can jump
 * into the episode.
 */
@Composable
internal fun WatchPartyPage(
    room: RoomDto?,
    roomId: String,
    messages: List<ChatMessageDto>,
    online: List<Pair<String, String>>,
    myUserId: Long?,
    live: Boolean,
    statusLine: String,
    sync: PartySync?,
    onSendText: (String) -> Unit,
    onSync: (String) -> Unit,
    onWatch: (anilistId: Int, episode: Int) -> Unit,
    onInvite: () -> Unit,
    onBack: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    val isHost = room?.hostId != null && room.hostId == myUserId
    val episode = sync?.episode?.takeIf { it > 0 } ?: room?.partyEpisode ?: 1
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sync?.playing) {
        while (sync?.playing == true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
        now = System.currentTimeMillis()
    }
    val position = sync?.positionAt(now) ?: 0L
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size + HEADER_ITEMS - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .padding(bottom = bottomInset),
    ) {
        MonoSubHeader(room?.name?.takeIf { it.isNotBlank() } ?: "Watch party", onBack, Modifier.padding(horizontal = 8.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item("art") {
                if (room == null) {
                    KittyShimmerBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(6.dp))
                } else {
                    KittyImage(
                        url = room.coverUrl.takeIf { it.isNotBlank() },
                        contentDescription = null,
                        widthPx = 960,
                        heightPx = 540,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(KittyMono.Coal),
                    )
                }
            }
            item("people") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        online.take(12).forEach { (name, avatar) ->
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, KittyMono.Black, CircleShape)
                                    .background(KittyMono.Graphite),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (avatar.isNotBlank()) {
                                    KittyImage(
                                        url = avatar,
                                        contentDescription = name,
                                        widthPx = 96,
                                        heightPx = 96,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(name.take(1).uppercase(), style = KittyType.chip, color = KittyMono.White)
                                }
                            }
                        }
                    }
                    Text(
                        when {
                            !live -> statusLine
                            sync == null -> "${online.size} here · waiting for the host"
                            else -> "Synced · ${online.size} watching"
                        },
                        style = KittyType.body,
                        color = KittyMono.White,
                    )
                    HostState(sync, episode, position, isHost)
                    if (isHost && live) {
                        HostControls(
                            playing = sync?.playing == true,
                            onPlayPause = {
                                val playing = sync?.playing == true
                                onSync(partySyncFrame(if (playing) "pause" else "play", position, episode))
                            },
                            onBack10 = { onSync(partySyncFrame("seek", (position - 10_000L).coerceAtLeast(0L), episode, sync?.playing == true)) },
                            onFwd10 = { onSync(partySyncFrame("seek", position + 10_000L, episode, sync?.playing == true)) },
                            onNext = { onSync(partySyncFrame("episode", 0L, episode + 1)) },
                        )
                    }
                    val anilistId = room?.partyAnilistId?.toInt()
                    if (anilistId != null && anilistId > 0) {
                        MonoOutlinePill("Open EP $episode", icon = Icons.Outlined.PlayArrow) { onWatch(anilistId, episode) }
                    }
                    MonoHairline(Modifier.padding(top = 4.dp))
                }
            }
            if (messages.isEmpty()) {
                item("empty") {
                    Text(
                        "Say hi. Messages here are only for people with the invite.",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
            items(messages, key = { m -> if (m.id > 0) "m${m.id}" else "t${m.createdAt}${m.body.hashCode()}" }) { msg ->
                ChatPill(msg, mine = myUserId != null && msg.userId == myUserId)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(MonoPillShape)
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, MonoPillShape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (draft.isEmpty()) Text("Message", style = KittyType.body, color = KittyMono.Ash)
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    singleLine = true,
                    enabled = live,
                    textStyle = KittyType.body.copy(color = KittyMono.White),
                    cursorBrush = SolidColor(KittyMono.White),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Send,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank()) {
                                onSendText(draft.trim())
                                draft = ""
                            }
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (draft.isNotBlank()) {
                MonoOutlinePill("Send", icon = Icons.AutoMirrored.Outlined.Send) {
                    onSendText(draft.trim())
                    draft = ""
                }
            }
        }
        MonoWhitePill(
            "Invite · ${partyInviteCode(roomId)}",
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            onClick = onInvite,
            icon = Icons.Outlined.PersonAdd,
        )
    }
}

private const val HEADER_ITEMS = 2

@Composable
private fun HostState(sync: PartySync?, episode: Int, positionMs: Long, isHost: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (sync?.playing == true) KittyGreen else KittyMono.Ash),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            buildString {
                append(if (isHost) "You're hosting" else (sync?.host?.takeIf { it.isNotBlank() }?.let { "$it is hosting" } ?: "Host"))
                append(" · EP $episode · ")
                append(if (sync?.playing == true) "playing" else "paused")
                append(" · ")
                append(partyClock(positionMs))
            },
            style = KittyType.mono,
            color = KittyMono.Silver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HostControls(
    playing: Boolean,
    onPlayPause: () -> Unit,
    onBack10: () -> Unit,
    onFwd10: () -> Unit,
    onNext: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MonoOutlinePill("−10s", onClick = onBack10, icon = Icons.Outlined.Replay10)
        MonoOutlinePill(if (playing) "Pause" else "Play", onClick = onPlayPause, icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow)
        MonoOutlinePill("+10s", onClick = onFwd10, icon = Icons.Outlined.Forward10)
        MonoOutlinePill("Next EP", onClick = onNext, icon = Icons.Outlined.SkipNext)
    }
}

@Composable
private fun ChatPill(msg: ChatMessageDto, mine: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    ) {
        if (!mine) {
            Text(msg.username, style = KittyType.meta, color = KittyMono.Ash, modifier = Modifier.padding(start = 12.dp, bottom = 2.dp))
        }
        val shape = RoundedCornerShape(18.dp)
        Text(
            msg.body.ifBlank { if (msg.gifUrl.isNotBlank()) "GIF" else "" },
            style = KittyType.body,
            color = if (mine) KittyMono.Black else KittyMono.White,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(if (mine) KittyMono.White else KittyMono.Graphite)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
