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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import site.anikitty.app.ui.theme.KittyGreenSoft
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
 * Rooms landing page (spec-v2/rooms.jpg). The backend has one global room,
 * so Joined lists it, Discover and Seasonal explain they are not available
 * yet, and counts appear only when the live socket supplied them. There is
 * no unread count on the backend, so rows carry no unread badge.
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
    onOpenRoom: () -> Unit,
    onSignIn: () -> Unit,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val featured = rooms.firstOrNull { it.live }
    val shown = filterRooms(rooms, query)
    val onlineTotal = rooms.mapNotNull { it.online }.takeIf { it.isNotEmpty() }?.sum()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KittySurfaces.page),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                )
                Text(
                    if (signedIn) roomsSubtitle(rooms.size, onlineTotal) else "Sign in to join rooms",
                    color = KittyMono.Silver,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        item("search") {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search rooms", color = KittyMono.Ash) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = KittyMono.Silver) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = KittyMono.Ash,
                    unfocusedBorderColor = KittySurfaces.hairline,
                    focusedContainerColor = KittySurfaces.card,
                    unfocusedContainerColor = KittySurfaces.card,
                    cursorColor = KittyGreen,
                ),
            )
        }
        item("tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoomsTab.entries.forEach { t ->
                    val selected = t == tab
                    val shape = RoundedCornerShape(999.dp)
                    Text(
                        t.label,
                        color = if (selected) Color.Black else Color.White,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .spacePress { onTab(t) }
                            .clip(shape)
                            .then(
                                if (selected) {
                                    Modifier.background(Color.White)
                                } else {
                                    Modifier.border(1.dp, KittyMono.Line, shape)
                                },
                            )
                            .padding(horizontal = 22.dp, vertical = 10.dp),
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
            tab != RoomsTab.Joined -> item("soon") {
                KittyEmptyState(
                    title = if (tab == RoomsTab.Discover) "Discover is coming" else "Seasonal rooms are coming",
                    body = "Right now there is one community room for everyone. Find it under Joined.",
                    actionLabel = "Show joined",
                    onAction = { onTab(RoomsTab.Joined) },
                )
            }
            else -> {
                if (featured != null && query.isBlank()) {
                    item("live") { LiveNowCard(featured, artworkUrl, onOpenRoom) }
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
                        item("room-${room.name}") { RoomRow(room, artworkUrl, onOpenRoom) }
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
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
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
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "LIVE",
                color = KittyGreen,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(KittyGreenSoft)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text("Live now", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
            Text(room.name, color = KittyMono.Silver, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (room.online != null) {
                    OnlineCount(room.online)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "Join",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                        .background(KittyMono.Black.copy(alpha = 0.5f))
                        .spacePress(onJoin)
                        .padding(horizontal = 22.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun RoomRow(room: RoomSummary, artworkUrl: String?, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittySurfaces.card)
            .border(0.5.dp, KittyMono.Line, shape)
            .spacePress(onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 100.dp, height = 104.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(KittySurfaces.raised),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                KittyImage(url = artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), widthPx = 300, heightPx = 312)
            } else {
                Icon(Icons.Outlined.Forum, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    room.name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                room.lastTime?.let { Text(it, color = KittyMono.Silver, fontSize = 13.sp) }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        room.lastMessage != null && room.lastAuthor != null -> "${room.lastAuthor}: ${room.lastMessage}"
                        room.lastMessage != null -> room.lastMessage
                        else -> "No messages yet"
                    },
                    color = KittyMono.Silver,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (room.online != null) {
                    Spacer(Modifier.width(8.dp))
                    OnlineCount(room.online)
                }
            }
        }
    }
}

@Composable
private fun OnlineCount(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(KittyGreen))
        Spacer(Modifier.width(6.dp))
        Text("$count online", color = KittyMono.Silver, fontSize = 14.sp)
    }
}
