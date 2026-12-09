// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.account.ChatMessageDto
import site.anikitty.app.data.account.mediaKind
import site.anikitty.app.data.account.mediaUrl
import site.anikitty.app.data.account.ChatReplyDto
import site.anikitty.app.data.account.ChatRow
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.data.account.PinnedMessageDto
import site.anikitty.app.data.account.RoomMember
import site.anikitty.app.data.account.slowModeLabel
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType

/** UI v3 card used by the pinned bar, slow mode banner, bubbles and sheets: 12dp on a #292929 edge. */
internal val RoomCardShape = RoundedCornerShape(KittyRadius.sm)

/** UI v3 thumbnail and avatar plate: 8dp. */
internal val RoomThumbShape = RoundedCornerShape(KittyRadius.xs)

internal fun Modifier.roomCard(): Modifier =
    this.clip(RoomCardShape).background(KittyMono.Coal).border(1.dp, KittyMono.Line, RoomCardShape)

/** Reactions offered on a message. */
internal val ROOM_REACTIONS = listOf("😂", "🔥", "👏", "✨", "👀")

/** Quick emoji row under the composer. */
internal val ROOM_EMOJI = listOf("😂", "❤️", "🔥", "👏", "✨", "👀", "😭", "🙏")

/**
 * Name tags next to a person: staff get their solid badge; everyone else the
 * glowing title pill plus a small "Lv N" chip in the same per-level hue.
 */
@Composable
internal fun ChatNameTags(level: Int, role: String?, modifier: Modifier = Modifier) {
    val staff = LevelRules.staffFor(role)
    if (staff == null && level <= 0) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (staff != null) {
            StaffPill(staff)
        } else {
            val title = LevelRules.titleFor(level).first
            val color = LevelRules.levelColor(level)
            RolePill(title.icon, color, title.name, description = "Level $level, ${title.name}", glow = LevelRules.glowTier(level))
            val c = Color(color)
            Text(
                "Lv $level",
                color = c,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .clip(MonoPillShape)
                    .border(1.dp, c.copy(alpha = 0.55f), MonoPillShape)
                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
            )
        }
    }
}

/** 8dp picture plate or initial. */
@Composable
internal fun RoomAvatar(name: String, avatarUrl: String, size: Dp = 34.dp, ring: Color? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoomThumbShape)
            .background(KittyMono.Graphite)
            .then(if (ring != null) Modifier.border(2.dp, ring, RoomThumbShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarUrl.isNotBlank()) {
            KittyImage(
                url = avatarUrl,
                contentDescription = null,
                widthPx = 96,
                heightPx = 96,
                modifier = Modifier.fillMaxSize().clip(RoomThumbShape),
            )
        } else {
            Text(
                name.take(1).uppercase().ifBlank { "?" },
                color = KittyMono.White,
                fontSize = (size.value * 0.38f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Round icon button with a hairline, 48dp touch target. */
@Composable
internal fun RoomIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (filled && enabled) KittyMono.White else Color.Transparent)
            .border(1.dp, if (filled) Color.Transparent else KittyMono.Line, CircleShape)
            .spacePress { if (enabled) onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                filled && enabled -> KittyMono.Black
                enabled -> KittyMono.White
                else -> KittyMono.Ash
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Connection state shown next to the room name. */
internal enum class RoomLink(val label: String) { Live("LIVE"), Connecting("…"), Offline("RETRY"), SignedOut("SIGN IN") }

/** Back · name + LIVE · subtitle · stacked avatars and count · more. */
@Composable
internal fun RoomChatHeader(
    title: String,
    subtitle: String,
    link: RoomLink,
    members: List<RoomMember>,
    onlineCount: Int,
    onBack: () -> Unit,
    onLink: () -> Unit,
    onMembers: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).spacePress(onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(V3Icons.Back, contentDescription = "Back", tint = KittyMono.White, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = KittyType.heading,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                LinkPill(link, onLink)
            }
            Text(subtitle, style = KittyType.meta, color = KittyMono.Silver, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onlineCount > 0) {
            Row(
                modifier = Modifier
                    .clip(MonoPillShape)
                    .spacePress(onMembers)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .semantics { contentDescription = "$onlineCount online, show people" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val shown = members.take(3)
                Box(Modifier.width((22 + 14 * (shown.size - 1).coerceAtLeast(0)).dp).height(22.dp)) {
                    shown.forEachIndexed { i, m ->
                        Box(Modifier.offset(x = (14 * i).dp)) {
                            RoomAvatar(m.username, m.avatarUrl, size = 22.dp, ring = KittyMono.Black)
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text("$onlineCount", style = KittyType.meta, color = KittyMono.White)
            }
        }
        RoomIconButton(Icons.Outlined.MoreVert, "Room options", onClick = onMore)
    }
}

@Composable
private fun LinkPill(link: RoomLink, onClick: () -> Unit) {
    val live = link == RoomLink.Live
    // The accent stays on the live dot only; the pill itself is a 1dp #292929 edge.
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .spacePress(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(MonoPillShape)
                .border(1.dp, KittyMono.Line, MonoPillShape)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (live) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(KittyGreen))
                Spacer(Modifier.width(5.dp))
            } else if (link == RoomLink.Offline) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                link.label,
                style = KittyType.label,
                color = KittyMono.White,
            )
        }
    }
}

/** PINNED · author · text. Staff can long-press to unpin. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PinnedBar(pinned: PinnedMessageDto, onOpen: () -> Unit, onUnpin: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .roomCard()
            .combinedClickable(onClick = onOpen, onLongClick = onUnpin)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.PushPin, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("PINNED", style = KittyType.label, color = KittyMono.Ash)
            Text(
                buildString {
                    append(pinned.username)
                    append(" · ")
                    append(pinned.body.ifBlank { if (pinned.gif) "GIF" else "" })
                },
                style = KittyType.body,
                color = KittyMono.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onUnpin != null) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).spacePress(onUnpin),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Unpin", tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** "Slow mode · 10 seconds between messages" (+ your own countdown). */
@Composable
internal fun SlowModeBanner(seconds: Int, waitLeft: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().roomCard().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "Slow mode · ${slowModeLabel(seconds)} between messages",
            style = KittyType.meta,
            color = KittyMono.Silver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (waitLeft > 0) {
            Text("${waitLeft}s", style = KittyType.button, color = KittyMono.White)
        }
    }
}

/** Quoted message inside a reply or the composer. */
@Composable
internal fun QuoteBlock(reply: ChatReplyDto, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(KittyMono.Ash))
        Column(Modifier.padding(start = 10.dp, top = 2.dp, bottom = 2.dp)) {
            Text(reply.username, style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
            Text(
                reply.body.ifBlank { if (reply.gif) "GIF" else "" },
                style = KittyType.caption,
                color = KittyMono.Ash,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * One chat row. A continued row (same person, within minutes) drops the
 * avatar and name. Tap the avatar or name for the profile; long-press for actions.
 * The body sits in a v3 bubble: 12dp, white with black text for your own
 * messages, #101010 on a #292929 edge for everyone else's.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RoomMessageRow(
    row: ChatRow,
    own: Boolean,
    reactions: Map<String, Int>,
    onActions: () -> Unit,
    onAuthor: () -> Unit,
    onReact: (String) -> Unit,
) {
    val msg = row.message
    val name = msg.username.ifBlank { "guest" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = onActions, onLongClickLabel = "Message actions")
            .padding(horizontal = 16.dp, vertical = if (row.continued) 2.dp else 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (row.continued) {
            Spacer(Modifier.width(60.dp))
        } else {
            // 48dp hit area around the 34dp plate; the gutter matches it on continued rows.
            Box(
                modifier = Modifier.size(48.dp).clip(RoomThumbShape).spacePress(onAuthor),
                contentAlignment = Alignment.Center,
            ) { RoomAvatar(name, msg.avatarUrl) }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            if (!row.continued) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (own) "You" else name,
                        style = KittyType.button,
                        color = KittyMono.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).clip(RoundedCornerShape(4.dp)).spacePress(onAuthor),
                    )
                    ChatNameTags(msg.authorLevel, msg.authorRole, Modifier.padding(start = 6.dp))
                    Spacer(Modifier.weight(1f))
                    Text(roomClock(msg.createdAt), style = KittyType.meta, color = KittyMono.Ash)
                }
            }
            msg.replyTo?.let { QuoteBlock(it, Modifier.padding(top = 6.dp, bottom = 6.dp)) }
            if (msg.body.isNotBlank()) {
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = if (row.continued) 0.dp else 2.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoomCardShape)
                            .background(if (own) KittyMono.White else KittyMono.Coal)
                            .border(1.dp, if (own) KittyMono.White else KittyMono.Line, RoomCardShape)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            msg.body,
                            style = KittyType.body,
                            color = if (own) KittyMono.Black else KittyMono.White,
                        )
                    }
                    if (row.continued) {
                        Text(
                            roomClock(msg.createdAt),
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                            modifier = Modifier.padding(start = 8.dp, top = 2.dp),
                        )
                    }
                }
            }
            val media = msg.mediaUrl()
            if (media.isNotBlank()) {
                KittyImage(
                    url = media,
                    contentDescription = if (msg.mediaKind() == "image") "Image" else "GIF",
                    widthPx = 480,
                    heightPx = 320,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .heightIn(min = 64.dp, max = 180.dp)
                        .fillMaxWidth(0.8f)
                        .clip(RoomThumbShape),
                )
            }
            if (reactions.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    reactions.entries.take(6).forEach { (emoji, count) ->
                        // v3 chip: 11/600 on a 1dp #292929 edge over a 2% white wash.
                        // The 48dp floor is the touch target; the pill stays compact.
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .spacePress { onReact(emoji) }
                                .semantics { contentDescription = "$emoji $count, react" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$emoji $count",
                                style = KittyType.chip,
                                color = KittyMono.White,
                                modifier = Modifier
                                    .clip(MonoPillShape)
                                    .background(KittyMono.White.copy(alpha = 0.02f))
                                    .border(1.dp, KittyMono.Line, MonoPillShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "TODAY" style divider between days. */
@Composable
internal fun RoomDayLabel(label: String) {
    Text(
        label,
        style = KittyType.label,
        color = KittyMono.Ash,
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

/** "mira is typing…", "mira and kai are typing…", "4 people are typing…". */
internal fun typingText(names: Collection<String>): String? {
    val list = names.filter { it.isNotBlank() }.sorted()
    return when (list.size) {
        0 -> null
        1 -> "${list[0]} is typing…"
        2 -> "${list[0]} and ${list[1]} are typing…"
        else -> "${list.size} people are typing…"
    }
}

@Composable
internal fun TypingLine(names: Collection<String>) {
    val text = typingText(names) ?: return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            Box(
                Modifier
                    .padding(end = 3.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (i == 0) KittyMono.Silver else KittyMono.Ash),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(text, style = KittyType.meta, color = KittyMono.Silver, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Quick emoji row toggled from the composer's mood icon. */
@Composable
internal fun RoomEmojiRow(onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ROOM_EMOJI.forEach { e ->
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.dp, KittyMono.Line, CircleShape)
                    .spacePress { onPick(e) }
                    .semantics { contentDescription = "Add $e" },
                contentAlignment = Alignment.Center,
            ) { Text(e, fontSize = 18.sp) }
        }
    }
}

/**
 * v3 field with mood and GIF icons inside and a round send button: 13dp
 * radius, #101010 fill, #292929 edge. While replying, a quote card sits on
 * top; during a slow mode wait the send button shows the seconds left.
 */
@Composable
internal fun RoomComposer(
    draft: String,
    onDraft: (String) -> Unit,
    replyTo: ChatReplyDto?,
    onCancelReply: () -> Unit,
    enabled: Boolean,
    waitLeft: Int,
    placeholder: String,
    /** Null hides the emoji button, for a room that has no emoji row. */
    onMood: (() -> Unit)?,
    onGif: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        if (replyTo != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                    .roomCard()
                    .padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Outlined.Reply, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                QuoteBlock(replyTo, Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).clip(CircleShape).spacePress(onCancelReply),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cancel reply", tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(KittyRadius.search))
                    .background(KittyMono.Coal)
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.search))
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    if (draft.isEmpty()) {
                        Text(
                            placeholder,
                            style = KittyType.body,
                            color = KittyMono.Ash,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { onDraft(it.take(500)) },
                        enabled = enabled,
                        textStyle = KittyType.body.copy(color = KittyMono.White),
                        cursorBrush = SolidColor(KittyMono.White),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSend() }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
                    )
                }
                if (onMood != null) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).spacePress { if (enabled) onMood() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Mood, contentDescription = "Emoji", tint = KittyMono.White, modifier = Modifier.size(22.dp)) }
                }
                Box(
                    Modifier.size(48.dp).clip(CircleShape).spacePress { if (enabled) onGif() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Gif, contentDescription = "GIF", tint = KittyMono.White, modifier = Modifier.size(24.dp)) }
            }
            Spacer(Modifier.width(10.dp))
            val canSend = enabled && waitLeft <= 0 && draft.isNotBlank()
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (canSend) KittyMono.White else KittyMono.Graphite)
                    .spacePress { if (canSend) onSend() }
                    .semantics { contentDescription = if (waitLeft > 0) "Send in $waitLeft seconds" else "Send" },
                contentAlignment = Alignment.Center,
            ) {
                if (waitLeft > 0) {
                    Text("$waitLeft", style = KittyType.button, color = KittyMono.White)
                } else {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = null,
                        tint = if (canSend) KittyMono.Black else KittyMono.Ash,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** "18:03" from the server's RFC 3339 time, in the phone's zone. */
internal fun roomClock(raw: String): String {
    val parsed = runCatching {
        java.time.OffsetDateTime.parse(raw)
            .atZoneSameInstant(java.time.ZoneId.systemDefault())
            .toLocalTime()
    }.getOrNull()
    if (parsed != null) return "%02d:%02d".format(parsed.hour, parsed.minute)
    val t = raw.substringAfter('T', "")
    return if (t.length >= 5) t.take(5) else raw.takeLast(5)
}

/** The quote shown for a message (used by the action sheet header). */
internal fun ChatMessageDto.previewText(): String =
    body.ifBlank {
        when (mediaKind()) {
            "image" -> "Image"
            "gif" -> "GIF"
            else -> ""
        }
    }
