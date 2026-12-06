// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.LeaderRowDto
import site.anikitty.app.data.account.LeaderboardDto
import site.anikitty.app.data.account.xpToPass
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.data.net.runCatchingCancellable

// The XP leaderboard: this week or all time. A podium for the top three,
// a card with your own place, then one hairline list. Tags match comments
// and chat; only the podium uses the animated glow (three items).

private fun xpText(n: Long): String = "%,d".format(n)

@Composable
internal fun LeaderboardPage(
    accountApi: AccountApi,
    token: String?,
    myUsername: String?,
    onBack: () -> Unit,
    myAvatarUrl: String? = null,
    myLevel: Int? = null,
    myStaffRole: String? = null,
) {
    var period by remember { mutableStateOf("week") }
    var board by remember { mutableStateOf<LeaderboardDto?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var cardUser by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(period, reload) {
        failed = false
        val got = runCatchingCancellable { accountApi.leaderboard(period, token) }.getOrNull()
        failed = got == null
        if (got != null) {
            board = got
        }
    }
    fun isMe(name: String) = myUsername != null && name.equals(myUsername, ignoreCase = true)
    Column(Modifier.fillMaxWidth()) {
        SpacePageHeader(
            title = "Leaderboard",
            subtitle = if (period == "week") "XP earned in the last 7 days." else "Total XP since day one.",
            onBack = onBack,
            eyebrow = "LEVELS",
        )
        PeriodSwitch(period) { next ->
            if (next != period) {
                board = null
                period = next
            }
        }
        val b = board?.takeIf { it.period == period }
        val users = b?.users
        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                users == null && failed -> {
                    Spacer(Modifier.height(8.dp))
                    Text("The leaderboard could not be loaded.", style = KittyType.meta, color = KittyMono.Silver)
                    MonoOutlinePill("Try again", icon = Icons.Outlined.Refresh) { reload++ }
                }
                users == null -> LeaderSkeleton()
                users.isEmpty() -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (period == "week") "Nobody has earned XP this week yet." else "Nobody is on the board yet.",
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                    )
                }
                else -> {
                    Podium(users.take(3), ::isMe) { cardUser = it }
                    MonoHairline()
                    if (b != null && !token.isNullOrBlank()) {
                        MyRankCard(
                            board = b,
                            name = myUsername,
                            avatarUrl = myAvatarUrl ?: users.firstOrNull { isMe(it.username) }?.avatarUrl,
                            level = myLevel ?: users.firstOrNull { isMe(it.username) }?.level,
                            staffRole = myStaffRole,
                            week = period == "week",
                        )
                    }
                    val rest = users.drop(3)
                    if (rest.isNotEmpty()) {
                        MonoCard {
                            rest.forEachIndexed { i, row ->
                                if (i > 0) MonoHairline()
                                LeaderListRow(row, mine = isMe(row.username)) { cardUser = row.username }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    cardUser?.let { name ->
        UserCardSheet(username = name, accountApi = accountApi, token = token, onDismiss = { cardUser = null })
    }
}

/** Two-way switch: a #101010 track with a solid white pill on the active side. */
@Composable
private fun PeriodSwitch(period: String, onPick: (String) -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .padding(3.dp),
    ) {
        PeriodTab("This week", period == "week") { onPick("week") }
        PeriodTab("All time", period == "all") { onPick("all") }
    }
}

@Composable
private fun RowScope.PeriodTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .weight(1f)
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) KittyMono.White else Color.Transparent)
            .spacePress(onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = KittyType.chip.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
            color = if (selected) KittyMono.Black else KittyMono.Silver,
        )
    }
}

@Composable
private fun Podium(top: List<LeaderRowDto>, isMe: (String) -> Boolean, onOpen: (String) -> Unit) {
    // Second, first, third so the winner stands in the middle.
    val order = listOfNotNull(top.getOrNull(1), top.getOrNull(0), top.getOrNull(2))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        order.forEach { row ->
            PodiumSpot(row, mine = isMe(row.username), modifier = Modifier.weight(1f)) { onOpen(row.username) }
        }
    }
}

@Composable
private fun PodiumSpot(row: LeaderRowDto, mine: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val first = row.rank == 1
    val avatar: Dp = if (first) 72.dp else 58.dp
    val block: Dp = when (row.rank) {
        1 -> 78.dp
        2 -> 54.dp
        else -> 40.dp
    }
    val ring = when (row.rank) {
        1 -> KittyMono.White
        2 -> KittyMono.Silver
        else -> KittyMono.Ash
    }
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .spacePress(onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Rank ${row.rank}, ${row.username}, level ${row.level}, ${row.xp} XP"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (first) {
            Icon(Icons.Rounded.WorkspacePremium, null, tint = KittyMono.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(2.dp))
        } else {
            Spacer(Modifier.height(20.dp))
        }
        Box(
            Modifier
                .size(avatar)
                .clip(CircleShape)
                .border(2.dp, ring, CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.Center,
        ) {
            ProfileMark(imageUrl = row.avatarUrl.ifBlank { null }, size = avatar - 6.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            row.username,
            style = KittyType.chip.copy(fontWeight = FontWeight.Bold),
            color = KittyMono.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(5.dp))
        RoleTags(row.level, row.staffRole, rich = true)
        Spacer(Modifier.height(5.dp))
        Text("${xpText(row.xp)} XP", style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        val top = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(block)
                .clip(top)
                .background(KittyMono.Coal)
                .border(1.dp, if (mine) KittyMono.White else KittyMono.Line, top),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                "${row.rank}",
                style = (if (first) KittyType.title else KittyType.heading).copy(fontWeight = FontWeight.Black),
                color = if (first) KittyMono.White else KittyMono.Silver,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun MyRankCard(
    board: LeaderboardDto,
    name: String?,
    avatarUrl: String?,
    level: Int?,
    staffRole: String?,
    week: Boolean,
) {
    val rank = board.myRank ?: 0
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.White, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 46.dp)) {
            Text("RANK", style = KittyType.label, color = KittyMono.Ash)
            Text(
                if (rank > 0) "$rank" else "–",
                style = KittyType.heading.copy(fontWeight = FontWeight.Black),
                color = KittyMono.White,
            )
        }
        ProfileMark(imageUrl = avatarUrl?.ifBlank { null }, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                name?.let { "You · $it" } ?: "You",
                style = KittyType.chip.copy(fontWeight = FontWeight.Bold),
                color = KittyMono.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (level != null && level > 0) RoleTags(level, staffRole, showName = true, rich = true)
            val gap = xpToPass(board)
            Text(
                when {
                    rank == 1 -> "You're on top. Keep it up."
                    rank <= 0 -> if (week) "Watch an episode to get on this week's board." else "Earn XP to get on the board."
                    gap != null -> "${xpText(gap)} XP to pass #${rank - 1}"
                    else -> "Keep watching to climb."
                },
                style = KittyType.meta,
                color = KittyMono.Silver,
                maxLines = 2,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                xpText(board.myXp ?: 0L),
                style = KittyType.section.copy(fontWeight = FontWeight.ExtraBold),
                color = KittyMono.White,
                maxLines = 1,
            )
            Text(if (week) "XP this week" else "XP total", style = KittyType.meta, color = KittyMono.Ash, maxLines = 1)
        }
    }
}

@Composable
private fun LeaderListRow(row: LeaderRowDto, mine: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (mine) KittyMono.Graphite else Color.Transparent)
            .spacePress(onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Rank ${row.rank}, ${row.username}, level ${row.level}, ${row.xp} XP"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${row.rank}",
            style = KittyType.chip.copy(fontWeight = FontWeight.Bold),
            color = if (mine) KittyMono.White else KittyMono.Silver,
            modifier = Modifier.widthIn(min = 30.dp),
        )
        ProfileMark(imageUrl = row.avatarUrl.ifBlank { null }, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                row.username,
                style = KittyType.body.copy(fontWeight = FontWeight.SemiBold),
                color = KittyMono.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            RoleTags(row.level, row.staffRole, showName = true)
        }
        Spacer(Modifier.width(8.dp))
        Text("${xpText(row.xp)} XP", style = KittyType.chip, color = KittyMono.Silver, maxLines = 1)
    }
}

@Composable
private fun LeaderSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            listOf(54.dp, 78.dp, 40.dp).forEach { h ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(58.dp).clip(CircleShape).background(KittyMono.Carbon))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.width(56.dp).height(10.dp).clip(RoundedCornerShape(999.dp)).background(KittyMono.Carbon))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(KittyMono.Coal))
                }
            }
        }
        repeat(4) {
            Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(6.dp)).background(KittyMono.Coal))
        }
    }
}
