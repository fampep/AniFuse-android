// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyAccentSoft
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType

/** Lobby chips. Seasonal only shows when the server has the seasonal list. */
internal enum class RoomsTab(val label: String) { Yours("Yours"), Live("Live"), Seasonal("Seasonal") }

/** What the backend really knows about a room. Null = unknown, never faked. */
internal data class RoomSummary(
    val name: String,
    val lastAuthor: String?,
    val lastMessage: String?,
    val lastTime: String?,
    val online: Int?,
    val live: Boolean,
    /** Room artwork from the backend; null falls back to the page artwork. */
    val artworkUrl: String? = null,
    /** Unread messages for this account; null (signed out / never joined) hides the badge. */
    val unread: Int? = null,
    /** Backend room id: "global", "anime-<AniList id>" or "party-…". */
    val id: String = "global",
    /** Joined rooms show under Your rooms; the rest under Discover. */
    val joined: Boolean = true,
    /** Watch parties: the episode on, for "Watching EP n". */
    val partyEpisode: Int? = null,
) {
    val isParty: Boolean get() = id.startsWith("party-")
}

/** Rooms matching the search text (name or last message), case-insensitive. */
internal fun filterRooms(rooms: List<RoomSummary>, query: String): List<RoomSummary> {
    val q = query.trim()
    if (q.isEmpty()) return rooms
    return rooms.filter {
        it.name.contains(q, ignoreCase = true) ||
            it.lastMessage?.contains(q, ignoreCase = true) == true
    }
}

/** "1 joined · 12 online" — the online part only when the socket reported it. */
internal fun roomsSubtitle(joined: Int, online: Int?): String = buildString {
    append("$joined joined")
    if (online != null) append(" · $online online")
}

/** Rooms for a chip: Yours = joined; Live = anything with people in it, busiest first. */
internal fun lobbyRooms(rooms: List<RoomSummary>, tab: RoomsTab): List<RoomSummary> = when (tab) {
    RoomsTab.Yours -> rooms.filter { it.joined }
    RoomsTab.Live -> rooms.filter { it.live || (it.online ?: 0) > 0 }.sortedByDescending { it.online ?: 0 }
    RoomsTab.Seasonal -> emptyList()
}

/** The hero: the busiest live room among [rooms], if any has people. */
internal fun liveHero(rooms: List<RoomSummary>): RoomSummary? =
    rooms.filter { it.live || (it.online ?: 0) > 0 }.maxByOrNull { (it.online ?: 0) + if (it.isParty) 1000 else 0 }

/**
 * Rooms lobby: header, search, Watch together (start / join with a code),
 * chips, the live hero, your rooms, rooms to discover and This season.
 * [seasonal] null = the server has no seasonal list (chip and strip hidden).
 */
@Composable
internal fun RoomsDirectory(
    rooms: List<RoomSummary>,
    query: String,
    onQuery: (String) -> Unit,
    tab: RoomsTab,
    onTab: (RoomsTab) -> Unit,
    artworkUrl: String?,
    signedIn: Boolean,
    statusLine: String,
    onBack: (() -> Unit)?,
    onOpenRoom: (RoomSummary) -> Unit,
    onSignIn: () -> Unit,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onStartParty: (() -> Unit)? = null,
    onJoinParty: (() -> Unit)? = null,
    seasonal: List<RoomSummary>? = null,
) {
    val activeTab = if (tab == RoomsTab.Seasonal && seasonal == null) RoomsTab.Yours else tab
    val chips = RoomsTab.entries.filter { it != RoomsTab.Seasonal || seasonal != null }
    val listRooms = filterRooms(lobbyRooms(rooms, activeTab), query)
    val discover = if (activeTab == RoomsTab.Yours) filterRooms(rooms.filter { !it.joined }, query) else emptyList()
    val hero = if (query.isBlank() && activeTab != RoomsTab.Seasonal) liveHero(rooms) else null
    val onlineTotal = rooms.mapNotNull { it.online }.takeIf { it.isNotEmpty() }?.sum()
    val seasonShown = seasonal?.let { filterRooms(it, query) }.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize().background(KittyMono.Black),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("head") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).spacePress(onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(V3Icons.Back, contentDescription = "Back", tint = KittyMono.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("ROOMS", style = KittyType.label, color = KittyMono.Ash)
                    Text("Rooms", style = KittyType.title, color = KittyMono.White)
                    Text(
                        if (signedIn) roomsSubtitle(rooms.count { it.joined }, onlineTotal) else "Sign in to join rooms",
                        style = KittyType.body,
                        color = KittyMono.Silver,
                    )
                }
                if (onRetry != null) {
                    RoomIconButton(Icons.Outlined.Refresh, "Retry", onClick = onRetry)
                }
            }
        }
        item("search") {
            // v3 field: 13dp radius, #101010 fill, #292929 edge.
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(KittyRadius.search))
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.search))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(V3Icons.Search, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search rooms", style = KittyType.body, color = KittyMono.Ash)
                    BasicTextField(
                        value = query,
                        onValueChange = { onQuery(it.take(60)) },
                        singleLine = true,
                        textStyle = KittyType.body.copy(color = KittyMono.White),
                        cursorBrush = SolidColor(KittyMono.White),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search rooms" },
                    )
                }
            }
        }
        if (!signedIn) {
            item("signin") {
                Row(
                    Modifier.fillMaxWidth().roomCard().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Join the conversation", style = KittyType.button, color = KittyMono.White)
                        Text(statusLine, style = KittyType.meta, color = KittyMono.Ash)
                    }
                    MonoWhitePill("Sign in", modifier = Modifier.height(48.dp).widthIn(min = 108.dp), icon = Icons.AutoMirrored.Outlined.Login, onClick = onSignIn)
                }
            }
        } else if (onStartParty != null || onJoinParty != null) {
            item("party") {
                Row(
                    Modifier.fillMaxWidth().roomCard().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Tv, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Watch together", style = KittyType.button, color = KittyMono.White)
                        Text(
                            "Start a party or join with a code",
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (onStartParty != null) {
                        MonoWhitePill("Start", modifier = Modifier.height(48.dp).widthIn(min = 92.dp), icon = V3Icons.Plus, onClick = onStartParty)
                    }
                    if (onJoinParty != null) {
                        Spacer(Modifier.width(8.dp))
                        RoomIconButton(Icons.AutoMirrored.Outlined.Login, "Join with a code", onClick = onJoinParty)
                    }
                }
            }
        }
        item("chips") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chips.forEach { c ->
                    val on = c == activeTab
                    // v3 chip: white when selected, otherwise a 1dp #292929 edge over a 2% white wash.
                    Text(
                        c.label,
                        style = KittyType.chip,
                        color = if (on) KittyMono.Black else KittyMono.Silver,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(MonoPillShape)
                            .background(if (on) KittyMono.White else KittyMono.White.copy(alpha = 0.02f))
                            .border(1.dp, if (on) KittyMono.White else KittyMono.Line, MonoPillShape)
                            .spacePress { onTab(c) }
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                    )
                }
            }
        }
        if (hero != null) {
            item("hero") { LiveHero(hero, artworkUrl) { onOpenRoom(hero) } }
        }
        if (activeTab == RoomsTab.Seasonal) {
            if (seasonShown.isEmpty()) {
                item("season-empty") { LobbyNote("No title rooms for this season yet.") }
            } else {
                items(seasonShown.distinctBy { it.id }, key = { "season-${it.id}" }) { r -> LobbyRoomRow(r, artworkUrl) { onOpenRoom(r) } }
            }
        } else {
            item("yours-h") { LobbySection(if (activeTab == RoomsTab.Live) "LIVE NOW" else "YOUR ROOMS") }
            if (listRooms.isEmpty()) {
                item("yours-empty") {
                    LobbyNote(
                        when {
                            query.isNotBlank() -> "No rooms match \"${query.trim()}\"."
                            activeTab == RoomsTab.Live -> "Nobody is chatting right now."
                            else -> "Open a title room from any anime page, or start a watch party."
                        },
                    )
                }
            } else {
                items(listRooms.distinctBy { it.id }, key = { "room-${it.id}" }) { r -> LobbyRoomRow(r, artworkUrl) { onOpenRoom(r) } }
            }
            if (discover.isNotEmpty()) {
                item("discover-h") { LobbySection("DISCOVER") }
                items(discover.distinctBy { it.id }, key = { "discover-${it.id}" }) { r -> LobbyRoomRow(r, artworkUrl) { onOpenRoom(r) } }
            }
            if (seasonShown.isNotEmpty() && activeTab == RoomsTab.Yours) {
                item("season-h") { LobbySection("THIS SEASON") }
                item("season") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(seasonShown.distinctBy { it.id }, key = { "strip-${it.id}" }) { r -> SeasonCard(r) { onOpenRoom(r) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbySection(label: String) {
    Text(
        label,
        style = KittyType.label,
        color = KittyMono.Silver,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun LobbyNote(text: String) {
    Row(Modifier.fillMaxWidth().roomCard().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(V3Icons.Chat, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = KittyType.body, color = KittyMono.Silver)
    }
}

@Composable
private fun LiveHero(room: RoomSummary, fallbackArt: String?, onJoin: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .roomCard()
            .spacePress(onJoin),
    ) {
        KittyImage(
            url = room.artworkUrl ?: fallbackArt,
            contentDescription = null,
            widthPx = 960,
            heightPx = 400,
            placeholder = KittyMono.Coal,
            modifier = Modifier.fillMaxSize(),
        )
        // Art scrim so the text stays readable (the one allowed fade).
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(KittyMono.Black.copy(alpha = 0.92f), KittyMono.Black.copy(alpha = 0.35f))),
            ),
        )
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(
                Modifier
                    .clip(MonoPillShape)
                    .background(KittyAccentSoft)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(KittyGreen))
                Spacer(Modifier.width(5.dp))
                Text("LIVE NOW", style = KittyType.label, color = KittyMono.White)
            }
            Text(
                room.name,
                style = KittyType.heading,
                color = KittyMono.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            val sub = room.partyEpisode?.let { "Watch party · EP $it" }
                ?: room.lastMessage?.let { msg -> room.lastAuthor?.let { "$it: $msg" } ?: msg }
            if (sub != null) {
                Text(sub, style = KittyType.body, color = KittyMono.Silver, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                room.online?.let { OnlineDot("$it ${if (room.isParty) "watching" else "online"}", color = KittyMono.Silver) }
                Spacer(Modifier.weight(1f))
                MonoWhitePill("Join", modifier = Modifier.height(48.dp).widthIn(min = 92.dp), icon = Icons.AutoMirrored.Outlined.Login, onClick = onJoin)
            }
        }
    }
}

@Composable
private fun OnlineDot(text: String, color: Color = KittyMono.Ash) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(KittyGreen))
        Spacer(Modifier.width(6.dp))
        Text(text, style = KittyType.meta, color = color)
    }
}

@Composable
private fun LobbyRoomRow(room: RoomSummary, fallbackArt: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .roomCard()
            .spacePress(onClick)
            .padding(12.dp)
            .semantics { contentDescription = "Open ${room.name}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = room.artworkUrl ?: fallbackArt,
            contentDescription = null,
            widthPx = 200,
            heightPx = 200,
            placeholder = KittyMono.Graphite,
            modifier = Modifier.size(64.dp).clip(RoomThumbShape),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    room.name,
                    style = KittyType.button,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                room.lastTime?.let { Text(it, style = KittyType.meta, color = KittyMono.Ash) }
            }
            val last = room.lastMessage
            Text(
                when {
                    last == null -> if (room.joined) "No messages yet" else "Tap to join"
                    room.lastAuthor != null -> "${room.lastAuthor}: $last"
                    else -> last
                },
                style = KittyType.body,
                color = KittyMono.Silver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            room.partyEpisode?.let {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(KittyGreen))
                    Spacer(Modifier.width(5.dp))
                    Text("Watching EP $it", style = KittyType.meta, color = KittyMono.Silver)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            room.online?.let { OnlineDot("$it") }
            room.unread?.takeIf { it > 0 }?.let {
                Box(
                    Modifier.heightIn(min = 22.dp).clip(MonoPillShape).background(KittyMono.White).padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (it > 99) "99+" else "$it", style = KittyType.chip, color = KittyMono.Black)
                }
            }
        }
    }
}

@Composable
private fun SeasonCard(room: RoomSummary, onClick: () -> Unit) {
    Column(
        Modifier
            .width(120.dp)
            .clip(RoomCardShape)
            .spacePress(onClick)
            .semantics { contentDescription = "Open ${room.name}" },
    ) {
        KittyImage(
            url = room.artworkUrl,
            contentDescription = null,
            widthPx = 240,
            heightPx = 160,
            placeholder = KittyMono.Graphite,
            modifier = Modifier.fillMaxWidth().height(80.dp).clip(RoomThumbShape).border(1.dp, KittyMono.Line, RoomThumbShape),
        )
        Text(
            room.name,
            style = KittyType.cardTitle,
            color = KittyMono.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            room.online?.takeIf { it > 0 }?.let { "$it online" } ?: "Quiet",
            style = KittyType.meta,
            color = KittyMono.Ash,
        )
    }
}
