// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.Login
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySurfaces

/** Rooms tabs from the approved preview. */
internal enum class RoomsTab(val label: String) { Joined("Joined"), Discover("Discover"), Seasonal("Seasonal") }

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
    /** Backend room id: "global" or "anime-<AniList id>". */
    val id: String = "global",
    /** Joined rooms show under Joined; the rest under Discover. */
    val joined: Boolean = true,
)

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

/**
 * Rooms landing page (spec-v2/rooms.jpg). Joined lists the community room
 * plus every title room this account joined (with unread badges from the
 * backend); Discover lists title rooms the account has not joined yet;
 * Seasonal has no backend yet and says so. Counts only show when known.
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
    onBack: () -> Unit,
    onOpenRoom: (RoomSummary) -> Unit,
    onSignIn: () -> Unit,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onStartParty: (() -> Unit)? = null,
    onJoinParty: (() -> Unit)? = null,
) {
    val tabRooms = when (tab) {
        RoomsTab.Discover -> rooms.filter { !it.joined }
        else -> rooms.filter { it.joined }
    }
    val featured = tabRooms.firstOrNull { it.live }
    val shown = filterRooms(tabRooms, query)
    val onlineTotal = rooms.mapNotNull { it.online }.takeIf { it.isNotEmpty() }?.sum()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KittySurfaces.page),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item("head") {
            Column {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .spacePress(onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    "Rooms",
                    color = Color.White,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                )
                Text(
                    if (signedIn) roomsSubtitle(rooms.count { it.joined }, onlineTotal) else "Sign in to join rooms",
                    color = KittyMono.Silver,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
            }
        }
        item("search") {
            // Spec search: 40dp, #101010, #292929 hairline, 8dp radius.
            val shape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(shape)
                    .background(KittySurfaces.card)
                    .border(1.dp, KittyMono.Line, shape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search rooms", color = KittyMono.Silver, fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = onQuery,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(KittyGreen),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (signedIn && (onStartParty != null || onJoinParty != null)) {
            item("party") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onStartParty?.let { MonoOutlinePill("Start a watch party", onClick = it, icon = Icons.Outlined.Add) }
                    onJoinParty?.let { MonoOutlinePill("Join a party", onClick = it, icon = Icons.Outlined.Groups) }
                }
            }
        }
        item("tabs") {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RoomsTab.entries.forEach { t ->
                    val selected = t == tab
                    val shape = RoundedCornerShape(999.dp)
                    Text(
                        t.label,
                        color = if (selected) Color.Black else Color.White,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .spacePress { onTab(t) }
                            .clip(shape)
                            .then(
                                if (selected) {
                                    Modifier.background(Color.White)
                                } else {
                                    Modifier.border(1.dp, KittyMono.Ash, shape)
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                    )
                }
            }
        }
        when {
            !signedIn -> item("signin") {
                KittyEmptyState(
                    title = "Rooms are for signed-in accounts",
                    body = "Sign in from Profile to chat with everyone watching.",
                    actionLabel = "Sign in",
                    onAction = onSignIn,
                )
            }
            tab == RoomsTab.Seasonal -> item("soon") {
                KittyEmptyState(
                    title = "Seasonal rooms are coming",
                    body = "Title rooms you join show under Joined; other title rooms under Discover.",
                    actionLabel = "Show joined",
                    onAction = { onTab(RoomsTab.Joined) },
                )
            }
            tab == RoomsTab.Discover && tabRooms.isEmpty() -> item("discover-empty") {
                KittyEmptyState(
                    title = "No other rooms yet",
                    body = "Open a title and tap Join room under its comments to start one.",
                    actionLabel = "Show joined",
                    onAction = { onTab(RoomsTab.Joined) },
                )
            }
            else -> {
                if (featured != null && query.isBlank()) {
                    item("live") { LiveNowCard(featured, featured.artworkUrl ?: artworkUrl) { onOpenRoom(featured) } }
                }
                if (shown.isEmpty()) {
                    item("empty") {
                        KittyEmptyState(
                            title = "No rooms match",
                            body = "Nothing called \"${query.trim()}\". Try another word.",
                            actionLabel = "Clear search",
                            onAction = { onQuery("") },
                        )
                    }
                } else {
                    shown.forEach { room ->
                        item("room-${room.id}") { RoomRow(room, room.artworkUrl ?: artworkUrl) { onOpenRoom(room) } }
                    }
                }
                if (onRetry != null) {
                    item("offline") {
                        Text(
                            "$statusLine · Retry",
                            color = KittyMono.Silver,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .spacePress(onRetry)
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveNowCard(room: RoomSummary, artworkUrl: String?, onJoin: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(0.5.dp, KittyMono.Line, shape)
            .spacePress(onJoin),
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            KittyImage(
                url = artworkUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                widthPx = 960,
                heightPx = 400,
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to KittyMono.Black,
                            0.45f to KittyMono.Black.copy(alpha = 0.85f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }
        Column(Modifier.fillMaxSize().padding(start = 11.dp, end = 9.dp, top = 11.dp, bottom = 9.dp)) {
            // Spec chip: white LIVE on the muted green, 4dp radius.
            Text(
                "LIVE",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(KittyGreen.copy(alpha = 0.42f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text("Live now", color = Color.White, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
            Text(room.name, color = KittyMono.Silver, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (room.online != null) {
                    OnlineCount(room.online)
                }
                Spacer(Modifier.weight(1f))
                IconTextAction(
                    Icons.AutoMirrored.Outlined.Login,
                    modifier = Modifier
                        .spacePress(onJoin)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                        .background(KittyMono.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    tint = Color.White,
                ) {
                    Text(
                        "Join",
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomRow(room: RoomSummary, artworkUrl: String?, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittySurfaces.card)
            .border(0.5.dp, KittyMono.Line, shape)
            .spacePress(onOpen)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 62.dp, height = 65.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(KittySurfaces.raised),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                KittyImage(url = artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), widthPx = 186, heightPx = 196)
            } else {
                Icon(Icons.Outlined.Forum, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f).padding(end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    room.name,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                room.lastTime?.let { Text(it, color = KittyMono.Silver, fontSize = 12.sp) }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Spec: bold author, then the message, in one grey line.
                Text(
                    buildAnnotatedString {
                        if (room.lastMessage != null && room.lastAuthor != null) {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color(0xFFA1A1A1))) {
                                append("${room.lastAuthor}: ")
                            }
                            append(room.lastMessage)
                        } else {
                            append(room.lastMessage ?: "No messages yet")
                        }
                    },
                    color = KittyMono.Silver,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (room.online != null) {
                    Spacer(Modifier.width(8.dp))
                    OnlineCount(room.online)
                }
                val unread = room.unread
                if (unread != null && unread > 0) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(21.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (unread > 99) "99+" else "$unread",
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineCount(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(KittyGreen))
        Spacer(Modifier.width(6.dp))
        Text("$count online", color = KittyMono.Silver, fontSize = 13.sp)
    }
}
