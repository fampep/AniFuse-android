// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.account.ChatMessageDto
import site.anikitty.app.data.account.RoomMember
import site.anikitty.app.data.account.SLOW_MODE_CHOICES
import site.anikitty.app.data.account.memberSections
import site.anikitty.app.data.account.slowModeLabel
import site.anikitty.app.data.account.watchLine
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono

/** Black sheet with a hairline handle; no eyebrow, the content brings its own heading. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = KittyMono.Black,
        contentColor = KittyMono.White,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(MonoPillShape)
                    .background(KittyMono.Line),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 12.dp)) {
            content()
        }
    }
}

@Composable
private fun SheetSection(label: String) {
    Text(
        label,
        color = KittyMono.Ash,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.3.sp,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

/** One row inside a hairline action group: icon, label, optional hint. */
@Composable
private fun ActionRow(icon: ImageVector, label: String, hint: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .spacePress { if (enabled) onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) KittyMono.White else KittyMono.Ash, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = if (enabled) KittyMono.White else KittyMono.Ash, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (hint != null) Text(hint, color = KittyMono.Silver, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ActionGroup(rows: List<@Composable () -> Unit>) {
    Column(Modifier.fillMaxWidth().roomCard()) {
        rows.forEachIndexed { i, row ->
            if (i > 0) MonoHairline(Modifier.padding(horizontal = 14.dp))
            row()
        }
    }
}

/** Staff choices from the long-press sheet. Time out / Warn / Ban open the existing moderation sheet. */
internal enum class StaffMessageAction { Pin, Unpin, Hide, Timeout, Warn, Ban }

/**
 * Long-press on a message: the quoted message, quick reactions, everyday
 * actions and — for staff on someone else's message — the STAFF block.
 */
@Composable
internal fun MessageActionsSheet(
    message: ChatMessageDto,
    own: Boolean,
    canReply: Boolean,
    staff: Boolean,
    canPin: Boolean,
    isPinned: Boolean,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onMention: (() -> Unit)?,
    onProfile: () -> Unit,
    onStaff: (StaffMessageAction) -> Unit,
    onDismiss: () -> Unit,
) {
    RoomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().roomCard().padding(12.dp), verticalAlignment = Alignment.Top) {
                RoomAvatar(message.username, message.avatarUrl, size = 34.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(message.username, color = KittyMono.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                        ChatNameTags(message.authorLevel, message.authorRole, Modifier.padding(start = 6.dp))
                        Spacer(Modifier.weight(1f))
                        Text(roomClock(message.createdAt), color = KittyMono.Ash, fontSize = 11.sp)
                    }
                    Text(message.previewText(), color = KittyMono.White.copy(alpha = 0.9f), fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            if (canReply && message.id > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ROOM_REACTIONS.forEach { e ->
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(1.dp, KittyMono.Line, CircleShape)
                                .spacePress { onReact(e) }
                                .semantics { contentDescription = "React $e" },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 20.sp) }
                    }
                }
            } else {
                Spacer(Modifier.size(12.dp))
            }
            val everyday = buildList<@Composable () -> Unit> {
                if (canReply && message.id > 0) add { ActionRow(Icons.AutoMirrored.Outlined.Reply, "Reply", "Quote this message in the composer", onClick = onReply) }
                if (message.body.isNotBlank()) add { ActionRow(Icons.Outlined.ContentCopy, "Copy", onClick = onCopy) }
                if (onMention != null && !own) add { ActionRow(Icons.Outlined.AlternateEmail, "Mention ${message.username}", onClick = onMention) }
                add { ActionRow(Icons.Outlined.Person, "View profile", onClick = onProfile) }
            }
            ActionGroup(everyday)
            if (staff && message.id > 0) {
                SheetSection("STAFF")
                val rows = buildList<@Composable () -> Unit> {
                    if (canPin) {
                        if (isPinned) {
                            add { ActionRow(Icons.Outlined.PushPin, "Unpin", "Removes it from the top of the room") { onStaff(StaffMessageAction.Unpin) } }
                        } else {
                            add { ActionRow(Icons.Outlined.PushPin, "Pin in this room", "Replaces the current pinned message") { onStaff(StaffMessageAction.Pin) } }
                        }
                    }
                    if (!own) {
                        add { ActionRow(Icons.Outlined.VisibilityOff, "Hide this message") { onStaff(StaffMessageAction.Hide) } }
                        add { ActionRow(Icons.Outlined.Timer, "Time out", "10 min, 1 hour or 24 hours") { onStaff(StaffMessageAction.Timeout) } }
                        add { ActionRow(Icons.Outlined.WarningAmber, "Warn", "Needs a reason") { onStaff(StaffMessageAction.Warn) } }
                        add { ActionRow(Icons.Outlined.Block, "Ban from community", "Needs a reason") { onStaff(StaffMessageAction.Ban) } }
                    }
                }
                if (rows.isNotEmpty()) ActionGroup(rows)
            }
        }
    }
}

/**
 * "In this room": search, then Watching now / Staff / In chat. The switch at
 * the bottom shares what you're watching (off by default).
 */
@Composable
internal fun RoomMembersSheet(
    members: List<RoomMember>,
    myName: String?,
    sharing: Boolean,
    canShare: Boolean,
    onShare: (Boolean) -> Unit,
    onPick: (RoomMember) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val sections = memberSections(members, query)
    RoomSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(KittyGreen))
            Spacer(Modifier.width(10.dp))
            Text("In this room", color = KittyMono.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${members.size} online", color = KittyMono.Silver, fontSize = 13.sp)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(MonoPillShape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, MonoPillShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search people", color = KittyMono.Ash, fontSize = 15.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it.take(40) },
                    singleLine = true,
                    textStyle = TextStyle(color = KittyMono.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(KittyMono.White),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search people" },
                )
            }
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
            fun section(label: String, list: List<RoomMember>, line: (RoomMember) -> String) {
                if (list.isEmpty()) return
                item("h-$label") { SheetSection(label) }
                items(list.distinctBy { it.username }, key = { "$label-${it.username}" }) { m ->
                    MemberRow(m, line(m), own = myName != null && m.username.equals(myName, ignoreCase = true)) { onPick(m) }
                }
            }
            section("WATCHING NOW", sections.watching) { m -> m.watching?.let(::watchLine).orEmpty() }
            section("STAFF", sections.staff) { "In chat" }
            section("IN CHAT", sections.inChat) { "Online" }
            if (sections.total == 0) {
                item("empty") {
                    Text(
                        if (query.isBlank()) "Nobody else is here yet." else "No one called \"${query.trim()}\" here.",
                        color = KittyMono.Silver,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }
            }
        }
        if (canShare) {
            MonoHairline(Modifier.padding(top = 10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .spacePress { onShare(!sharing) }
                    .semantics { contentDescription = if (sharing) "Stop sharing what I'm watching" else "Share what I'm watching" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Tv, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Share what I'm watching", color = KittyMono.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Title and episode, only in rooms you open", color = KittyMono.Silver, fontSize = 12.sp)
                }
                RoomSwitch(sharing)
            }
        }
    }
}

@Composable
private fun MemberRow(m: RoomMember, line: String, own: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(6.dp))
            .spacePress(onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoomAvatar(m.username, m.avatarUrl, size = 42.dp, ring = KittyGreen.copy(alpha = 0.8f))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (own) "${m.username} (you)" else m.username,
                    color = KittyMono.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                ChatNameTags(m.level, m.role, Modifier.padding(start = 8.dp))
            }
            if (line.isNotBlank()) {
                Text(line, color = KittyMono.Silver, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = KittyMono.Ash)
    }
}

/** White-on-black switch (no accent colour). */
@Composable
private fun RoomSwitch(on: Boolean) {
    Box(
        Modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(MonoPillShape)
            .background(if (on) KittyMono.White else Color.Transparent)
            .border(1.dp, if (on) KittyMono.White else KittyMono.Ash, MonoPillShape)
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(if (on) KittyMono.Black else KittyMono.Ash))
    }
}

/**
 * The ⋮ menu: people, invite (parties), share toggle, and for staff the slow
 * mode choices (only when the server supports room tools).
 */
@Composable
internal fun RoomMenuSheet(
    roomName: String,
    slowModeSeconds: Int,
    canSlowMode: Boolean,
    onSlowMode: (Int) -> Unit,
    onMembers: () -> Unit,
    onInvite: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    RoomSheet(onDismiss) {
        Text(roomName, color = KittyMono.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.size(12.dp))
        val rows = buildList<@Composable () -> Unit> {
            add { ActionRow(Icons.Outlined.Groups, "People in this room", onClick = onMembers) }
            if (onInvite != null) add { ActionRow(Icons.Outlined.Share, "Share invite", "Send the party code to friends", onClick = onInvite) }
        }
        ActionGroup(rows)
        if (canSlowMode) {
            SheetSection("STAFF · SLOW MODE")
            ActionGroup(
                SLOW_MODE_CHOICES.map<Int, @Composable () -> Unit> { s ->
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                ActionRow(
                                    if (s == 0) Icons.Outlined.HourglassEmpty else Icons.Outlined.Timer,
                                    if (s == 0) "Off" else slowModeLabel(s),
                                    if (s == 0) "Anyone can send freely" else "Between messages, staff excluded",
                                ) { onSlowMode(s) }
                            }
                            if (s == slowModeSeconds) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = "Current",
                                    tint = KittyMono.White,
                                    modifier = Modifier.padding(end = 14.dp).size(20.dp),
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}
