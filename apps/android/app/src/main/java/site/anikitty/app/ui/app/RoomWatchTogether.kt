// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.account.PartySync
import site.anikitty.app.data.account.RoomDto
import site.anikitty.app.data.account.partyClock
import site.anikitty.app.data.account.partySyncFrame
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono

/** "8 here · nora is hosting" / "You're hosting" / "waiting for the host". */
internal fun partyStatusLine(here: Int, sync: PartySync?, isHost: Boolean): String = buildString {
    append("$here here · ")
    append(
        when {
            isHost -> "you're hosting"
            else -> sync?.host?.takeIf { it.isNotBlank() }?.let { "$it is hosting" } ?: "waiting for the host"
        },
    )
}

/**
 * The in-room watch-together card: art, WATCHING pill, who hosts, the title,
 * the episode and the host's live position; then Open EP, invite and people.
 * The host gets the playback controls underneath.
 */
@Composable
internal fun WatchTogetherBanner(
    room: RoomDto?,
    sync: PartySync?,
    positionMs: Long,
    durationMs: Long?,
    here: Int,
    isHost: Boolean,
    live: Boolean,
    onSync: (String) -> Unit,
    onWatch: (anilistId: Int, episode: Int) -> Unit,
    onInvite: () -> Unit,
    onMembers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val episode = sync?.episode?.takeIf { it > 0 } ?: room?.partyEpisode ?: 1
    val title = room?.partyTitle()?.takeIf { it.isNotBlank() } ?: room?.name?.takeIf { it.isNotBlank() } ?: "Watch party"
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().roomCard().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            KittyImage(
                url = room?.coverUrl?.takeIf { it.isNotBlank() },
                contentDescription = null,
                widthPx = 240,
                heightPx = 180,
                placeholder = KittyMono.Graphite,
                modifier = Modifier.size(width = 76.dp, height = 96.dp).clip(RoomCardShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .clip(MonoPillShape)
                            .border(1.dp, KittyGreen.copy(alpha = 0.6f), MonoPillShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (sync?.playing == true) KittyGreen else KittyMono.Ash))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (sync?.playing == true) "WATCHING" else "PAUSED",
                            color = if (sync?.playing == true) KittyGreen else KittyMono.Silver,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (live) partyStatusLine(here, sync, isHost) else "Reconnecting…",
                        color = KittyMono.Silver,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    title,
                    color = KittyMono.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text("EP $episode", color = KittyMono.Silver, fontSize = 12.5.sp)
                val fraction = durationMs?.takeIf { it > 0 }?.let { (positionMs.toFloat() / it).coerceIn(0f, 1f) }
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(MonoPillShape)
                        .background(KittyMono.Line),
                ) {
                    if (fraction != null) {
                        Box(Modifier.fillMaxWidth(fraction).height(3.dp).background(KittyGreen))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(partyClock(positionMs), color = KittyMono.Silver, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    if (durationMs != null && durationMs > 0) {
                        Text(partyClock(durationMs), color = KittyMono.Silver, fontSize = 11.sp)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val anilistId = room?.partyAnilistId?.toInt()
            if (anilistId != null && anilistId > 0) {
                MonoWhitePill("Open EP $episode", modifier = Modifier.weight(1f), icon = Icons.Outlined.PlayArrow) {
                    onWatch(anilistId, episode)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            RoomIconButton(Icons.Outlined.Share, "Share invite", onClick = onInvite)
            RoomIconButton(Icons.Outlined.Groups, "People watching", onClick = onMembers)
        }
        if (isHost && live) {
            val playing = sync?.playing == true
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoOutlinePill("−10s", icon = Icons.Outlined.Replay10) {
                    onSync(partySyncFrame("seek", (positionMs - 10_000L).coerceAtLeast(0L), episode, playing))
                }
                MonoOutlinePill(if (playing) "Pause" else "Play", icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow) {
                    onSync(partySyncFrame(if (playing) "pause" else "play", positionMs, episode))
                }
                MonoOutlinePill("+10s", icon = Icons.Outlined.Forward10) {
                    onSync(partySyncFrame("seek", positionMs + 10_000L, episode, playing))
                }
                MonoOutlinePill("Next EP", icon = Icons.Outlined.SkipNext) {
                    onSync(partySyncFrame("episode", 0L, episode + 1))
                }
            }
        }
    }
}

/** Party rooms are named after the show; strip a trailing " · EP n" if the server added one. */
internal fun RoomDto.partyTitle(): String = name.replace(Regex("\\s*[·-]\\s*EP\\s*\\d+\\s*$", RegexOption.IGNORE_CASE), "").trim()
