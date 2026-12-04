// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.LeaderRowDto
import site.anikitty.app.data.account.LeaderboardDto
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

// The XP leaderboard: all time or this week. Rows carry the same role tags
// as comments and chat (static here, the list can be long). Tap a row for
// the public card. Your own row has a white edge.

private fun xpText(n: Long): String = "%,d".format(n)

@Composable
internal fun LeaderboardPage(
    accountApi: AccountApi,
    token: String?,
    myUsername: String?,
    onBack: () -> Unit,
) {
    var period by remember { mutableStateOf("week") }
    var board by remember { mutableStateOf<LeaderboardDto?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var cardUser by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(period, reload) {
        failed = false
        val got = runCatching { accountApi.leaderboard(period, token) }.getOrNull()
        if (got != null) {
            board = got
        } else {
            failed = true
        }
    }
    Column(Modifier.fillMaxWidth()) {
        SpacePageHeader(
            title = "Leaderboard",
            subtitle = if (period == "week") "XP earned in the last 7 days." else "Total XP since day one.",
            onBack = onBack,
            eyebrow = "LEVELS",
        )
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpaceChip("This week", selected = period == "week") { if (period != "week") { board = null; period = "week" } }
            SpaceChip("All time", selected = period == "all") { if (period != "all") { board = null; period = "all" } }
        }
        val b = board?.takeIf { it.period == period }
        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val myRank = b?.myRank
            if (b != null && myRank != null && !token.isNullOrBlank()) {
                MonoCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("YOU", style = KittyType.label, color = KittyMono.Ash)
                        Text(
                            if (myRank > 0) "#$myRank · ${xpText(b.myXp ?: 0L)} XP" else
                                if (period == "week") "No XP this week yet. Watch an episode to get on the board." else "No XP yet.",
                            style = KittyType.body,
                            color = KittyMono.White,
                        )
                    }
                }
            }
            val users = b?.users
            when {
                users == null && failed -> {
                    Text("The leaderboard could not be loaded.", style = KittyType.meta, color = KittyMono.Silver)
                    MonoOutlinePill("Try again") { reload++ }
                }
                users == null -> Text("Loading…", style = KittyType.meta, color = KittyMono.Silver)
                users.isEmpty() -> Text(
                    if (period == "week") "Nobody has earned XP this week yet." else "Nobody is on the board yet.",
                    style = KittyType.meta,
                    color = KittyMono.Silver,
                )
                else -> users.forEach { row ->
                    LeaderRow(row, mine = myUsername != null && row.username.equals(myUsername, ignoreCase = true)) {
                        cardUser = row.username
                    }
                }
            }
            Spacer(Modifier.padding(bottom = 16.dp))
        }
    }
    cardUser?.let { name ->
        UserCardSheet(username = name, accountApi = accountApi, token = token, onDismiss = { cardUser = null })
    }
}

@Composable
private fun LeaderRow(row: LeaderRowDto, mine: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, if (mine) KittyMono.White else KittyMono.Line, shape)
            .spacePress(onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "Rank ${row.rank}, ${row.username}, level ${row.level}, ${row.xp} XP" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${row.rank}",
            color = if (row.rank <= 3) KittyMono.White else KittyMono.Silver,
            fontWeight = if (row.rank <= 3) FontWeight.Black else FontWeight.Bold,
            fontSize = if (row.rank <= 3) 18.sp else 14.sp,
            modifier = Modifier.widthIn(min = 30.dp),
        )
        ProfileMark(imageUrl = row.avatarUrl.ifBlank { null }, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(row.username, style = KittyType.chip, color = KittyMono.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            RoleTags(row.level, row.staffRole)
        }
        Spacer(Modifier.width(8.dp))
        Text("${xpText(row.xp)} XP", style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
    }
}
