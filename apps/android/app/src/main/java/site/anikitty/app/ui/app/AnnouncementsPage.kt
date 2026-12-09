// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import site.anikitty.app.ui.components.ButtonLeadingIcon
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AnnPollDto
import site.anikitty.app.data.account.AnnouncementDto
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.data.account.announcementBody
import site.anikitty.app.data.account.shortAge
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.data.net.runCatchingCancellable

// Team news: posts from the AniFuse team with an optional poll and likes.
// Opening the list marks everything read. The admin can post, pin and
// delete here; the server checks the role on every call.

// UI v3: cards are 12dp on a #292929 edge; thumbnails and icons stay at 8dp.
private val NewsShape = RoundedCornerShape(KittyRadius.sm)

@Composable
internal fun AnnouncementsPage(
    accountApi: AccountApi,
    token: String?,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onUnreadCleared: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        SpacePageHeader(
            title = "Team news",
            subtitle = "Updates, polls and plans from the AniFuse team.",
            onBack = onBack,
            eyebrow = "NEWS",
        )
        AnnouncementsFeed(
            accountApi = accountApi,
            token = token,
            isAdmin = isAdmin,
            modifier = Modifier.padding(horizontal = 20.dp),
            onUnreadCleared = onUnreadCleared,
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** The list itself, also used compactly in the notification center ([limit]). */
@Composable
internal fun AnnouncementsFeed(
    accountApi: AccountApi,
    token: String?,
    isAdmin: Boolean,
    modifier: Modifier = Modifier,
    limit: Int? = null,
    onUnreadCleared: () -> Unit = {},
    /** Compact mode label, shown only when there is something to show. */
    header: String? = null,
) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<AnnouncementDto>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf<AnnouncementDto?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val signedIn = !token.isNullOrBlank()
    LaunchedEffect(reload, token) {
        failed = false
        val got = runCatchingCancellable { accountApi.announcements(token) }.getOrNull()
        failed = got == null
        if (got != null) {
            items = got.items
            if (signedIn && got.unread > 0 && token != null) {
                if (runCatchingCancellable { accountApi.markAnnouncementsRead(token) }.isSuccess) onUnreadCleared()
            }
        }
    }
    fun replace(next: AnnouncementDto) {
        items = items?.map { if (it.id == next.id) next else it }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isAdmin && signedIn && limit == null && token != null) {
            NewsComposer(onPost = { title, body, pinned, question, options ->
                scope.launch {
                    val ok = runCatchingCancellable {
                        accountApi.staffPost(token, "/v1/admin/announcements", announcementBody(title, body, pinned, question, options))
                    }.isSuccess
                    notice = if (ok) "Posted." else "Could not post. Check the title, text and poll options."
                    if (ok) reload++
                }
                true
            })
        }
        notice?.let { Text(it, style = KittyType.meta, color = KittyMono.Silver) }
        val list = items
        if (limit != null) {
            // Compact: quiet unless there is a post.
            val shown = list.orEmpty().take(limit)
            if (shown.isNotEmpty() && header != null) Text(header, style = KittyType.label, color = KittyMono.Ash)
        }
        when {
            limit != null && (list == null || list.isEmpty()) -> Unit
            list == null && failed -> {
                Text("Team news could not be loaded.", style = KittyType.meta, color = KittyMono.Silver)
                MonoOutlinePill("Try again", icon = Icons.Outlined.Refresh) { reload++ }
            }
            list == null -> repeat(if (limit != null) 1 else 3) {
                Box(Modifier.fillMaxWidth().height(96.dp).clip(NewsShape).background(KittyMono.Coal))
            }
            list.isEmpty() -> Text("No team news yet.", style = KittyType.meta, color = KittyMono.Silver)
            else -> (if (limit != null) list.take(limit) else list).forEach { a ->
                AnnouncementCard(
                    a = a,
                    signedIn = signedIn,
                    isAdmin = isAdmin && limit == null,
                    onLike = {
                        val t = token ?: return@AnnouncementCard
                        scope.launch {
                            runCatchingCancellable { accountApi.likeAnnouncement(t, a.id) }.getOrNull()?.let { (liked, likes) ->
                                replace(a.copy(liked = liked, likes = likes))
                            }
                        }
                    },
                    onVote = { optionId ->
                        val t = token ?: return@AnnouncementCard
                        scope.launch {
                            runCatchingCancellable { accountApi.voteAnnouncement(t, a.id, optionId) }.getOrNull()?.let { poll ->
                                replace(a.copy(poll = poll))
                            }
                        }
                    },
                    onPin = {
                        val t = token ?: return@AnnouncementCard
                        scope.launch {
                            val ok = runCatchingCancellable {
                                accountApi.staffPost(t, "/v1/admin/announcements/${a.id}/pin", org.json.JSONObject().put("pinned", !a.pinned))
                            }.isSuccess
                            if (ok) reload++
                        }
                    },
                    onDelete = { confirmDelete = a },
                )
            }
        }
    }
    confirmDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = KittyMono.Coal,
            title = { Text("Delete post?", color = KittyMono.White, fontWeight = FontWeight.Bold) },
            text = { Text("\"${a.title}\" will be hidden for everyone.", color = KittyMono.Silver) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    val t = token ?: return@TextButton
                    scope.launch {
                        val ok = runCatchingCancellable { accountApi.staffDelete(t, "/v1/admin/announcements/${a.id}") }.isSuccess
                        if (ok) items = items?.filterNot { it.id == a.id }
                    }
                }) { ButtonLeadingIcon(Icons.Outlined.Delete); Text("Delete", color = KittyMono.White) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { ButtonLeadingIcon(Icons.Outlined.Close); Text("Cancel", color = KittyMono.Silver) } },
        )
    }
}

@Composable
private fun AnnouncementCard(
    a: AnnouncementDto,
    signedIn: Boolean,
    isAdmin: Boolean,
    onLike: () -> Unit,
    onVote: (Long) -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(NewsShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, NewsShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (a.pinned) {
                Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = KittyMono.Silver, modifier = Modifier.size(14.dp))
            }
            Text(a.author, style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
            LevelRules.staffFor(a.authorRole)?.let { StaffPill(it) }
            Spacer(Modifier.weight(1f))
            if (a.unread) {
                // Fresh state is the accent dot; the word itself stays neutral.
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .background(KittyGreen),
                )
                Text("NEW", style = KittyType.label, color = KittyMono.White)
            }
            Text(shortAge(a.createdAt), style = KittyType.meta, color = KittyMono.Ash)
        }
        Text(a.title, style = KittyType.section, color = KittyMono.White)
        Text(a.body, style = KittyType.body, color = KittyMono.Silver)
        a.poll?.let { NewsPoll(it, enabled = signedIn, onVote = onVote) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                    .spacePress { if (signedIn) onLike() }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp)
                    .semantics { contentDescription = if (a.liked) "Unlike, ${a.likes} likes" else "Like, ${a.likes} likes" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (a.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = KittyMono.Silver,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("${a.likes}", style = KittyType.button, color = KittyMono.Silver)
            }
            Spacer(Modifier.weight(1f))
            if (isAdmin) {
                NewsTextPill(if (a.pinned) "Unpin" else "Pin", onPin, icon = Icons.Outlined.PushPin)
                NewsTextPill("Delete", onDelete, icon = Icons.Outlined.Delete)
            }
        }
    }
}

@Composable
private fun NewsPoll(poll: AnnPollDto, enabled: Boolean, onVote: (Long) -> Unit) {
    val voted = poll.myVote != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(poll.question, style = KittyType.button, color = KittyMono.White)
        poll.options.forEach { o ->
            val mine = poll.myVote == o.id
            val share = poll.share(o)
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(NewsShape)
                    .border(1.dp, if (mine) KittyMono.White else KittyMono.Line, NewsShape)
                    .spacePress { if (enabled) onVote(o.id) }
                    .semantics { contentDescription = "${o.text}, ${o.votes} votes" + if (mine) ", your vote" else "" },
            ) {
                if (voted) {
                    Box(Modifier.matchParentSize()) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(share)
                                .background(KittyMono.Graphite),
                        )
                    }
                }
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (mine) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = KittyMono.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(o.text, style = KittyType.body, color = KittyMono.White, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (voted) {
                        Text("${(share * 100).toInt()}%", style = KittyType.meta, color = KittyMono.Silver)
                    }
                }
            }
        }
        Text(
            when {
                !enabled -> "Sign in to vote · ${poll.total} votes"
                voted -> "${poll.total} votes · tap another option to change"
                else -> "${poll.total} votes"
            },
            style = KittyType.meta,
            color = KittyMono.Ash,
        )
    }
}

@Composable
private fun NewsTextPill(label: String, onClick: () -> Unit, icon: ImageVector? = null) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(KittyRadius.pill))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
            .spacePress(onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = KittyType.button, color = KittyMono.Silver)
        }
    }
}

@Composable
private fun NewsField(value: String, onValueChange: (String) -> Unit, placeholder: String, max: Int, singleLine: Boolean = true) {
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(it.take(max)) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        textStyle = KittyType.body.copy(color = KittyMono.White),
        cursorBrush = SolidColor(KittyMono.White),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(NewsShape)
                    .background(KittyMono.Black)
                    .border(1.dp, KittyMono.Line, NewsShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = KittyType.body, color = KittyMono.Ash)
                inner()
            }
        },
    )
}

/** Admin-only form: title, text, pin, optional poll with up to four options. */
@Composable
private fun NewsComposer(onPost: (String, String, Boolean, String, List<String>) -> Boolean) {
    var open by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    var options by remember { mutableStateOf(listOf("", "")) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(NewsShape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, NewsShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .spacePress { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("NEW POST", style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.weight(1f))
            Text(if (open) "Close" else "Write", style = KittyType.chip, color = KittyMono.White)
        }
        if (open) {
            NewsField(title, { title = it }, "Title", max = 120)
            NewsField(body, { body = it }, "What's new?", max = 4000, singleLine = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpaceChip("Pinned", selected = pinned) { pinned = !pinned }
            }
            Text("POLL (OPTIONAL)", style = KittyType.label, color = KittyMono.Ash)
            NewsField(question, { question = it }, "Question", max = 120)
            options.forEachIndexed { i, o ->
                NewsField(o, { v -> options = options.toMutableList().also { it[i] = v } }, "Option ${i + 1}", max = 80)
            }
            if (options.size < 4) {
                NewsTextPill("Add option", onClick = { options = options + "" }, icon = Icons.Outlined.Add)
            }
            val ready = title.isNotBlank() && body.isNotBlank() &&
                (question.isBlank() || options.count { it.isNotBlank() } >= 2)
            MonoWhitePill("Post", modifier = Modifier.fillMaxWidth(), enabled = ready, icon = Icons.AutoMirrored.Outlined.Send) {
                if (onPost(title, body, pinned, question, options)) {
                    title = ""
                    body = ""
                    pinned = false
                    question = ""
                    options = listOf("", "")
                    open = false
                }
            }
        }
    }
}
