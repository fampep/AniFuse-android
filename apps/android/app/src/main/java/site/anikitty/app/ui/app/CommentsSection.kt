// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.Icons
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyErrorState
import site.anikitty.app.ui.components.KittyShimmerBox
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.CommentDto
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import java.time.Duration
import java.time.OffsetDateTime

/**
 * Title / episode comments — spoiler blur, report, offline queue via [AccountSync].
 */
@Composable
internal fun CommentsSection(
    anilistId: Long,
    episode: Int?,
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    accountSync: AccountSync? = null,
    preferEpisodeScope: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var comments by remember(anilistId, episode) { mutableStateOf<List<CommentDto>>(emptyList()) }
    var draft by remember(anilistId, episode) { mutableStateOf("") }
    var spoiler by remember(anilistId, episode) { mutableStateOf(false) }
    var status by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var busy by remember(anilistId, episode) { mutableStateOf(false) }
    val sortPrefs = remember {
        context.getSharedPreferences("anikitty_comments", Context.MODE_PRIVATE)
    }
    var commentSort by remember(anilistId, episode) {
        mutableStateOf(sortPrefs.getString("sort_$anilistId", "new") ?: "new")
    }
    var revealed by remember(anilistId) { mutableStateOf<Set<Long>>(emptySet()) }
    var scopeAll by remember(anilistId, preferEpisodeScope, episode) {
        mutableStateOf(!(preferEpisodeScope && episode != null))
    }
    val filterEpisode = if (scopeAll) null else episode

    var loading by remember(anilistId, episode) { mutableStateOf(true) }
    var loadFailed by remember(anilistId, episode) { mutableStateOf(false) }
    var reloadTick by remember(anilistId, episode) { mutableStateOf(0) }
    LaunchedEffect(anilistId, filterEpisode, accountStore?.sessionToken, reloadTick) {
        if (accountApi == null) {
            status = "Comments unavailable"
            loading = false
            return@LaunchedEffect
        }
        status = null
        loading = true
        loadFailed = false
        comments = runCatching {
            accountApi.listComments(
                anilistId = anilistId,
                episode = filterEpisode,
                token = accountStore?.sessionToken,
            )
        }.getOrElse {
            loadFailed = true
            emptyList()
        }
        loading = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Spec header: "Comments 248" with the Top / Newest sort pill.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Comments",
                color = palette.text,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                letterSpacing = (-0.5).sp,
            )
            if (comments.isNotEmpty()) {
                Text(
                    "${comments.size}",
                    color = palette.text,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            // Sort pill from the preview: sort icon, label, chevron.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .spacePress {
                        commentSort = if (commentSort == "top") "new" else "top"
                        sortPrefs.edit().putString("sort_$anilistId", commentSort).apply()
                    }
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    if (commentSort == "top") "Top" else "Newest",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF292929)))
        if (episode != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScopeChip(
                    label = "This episode",
                    selected = !scopeAll,
                    onClick = { scopeAll = false },
                )
                ScopeChip(
                    label = "Whole title",
                    selected = scopeAll,
                    onClick = { scopeAll = true },
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileMark(imageUrl = accountStore?.avatarUrl, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 2000) draft = it },
                enabled = accountStore?.signedIn == true && accountApi != null && !busy,
                textStyle = TextStyle(
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(site.anikitty.app.ui.theme.KittyGreen),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF101010))
                    .border(1.dp, Color(0xFF292929), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text(
                            if (accountStore?.signedIn == true) "Add a comment…" else "Sign in to join the thread",
                            color = palette.muted.copy(alpha = 0.7f),
                            fontSize = 15.sp,
                        )
                    }
                    inner()
                },
            )
          }
            if (draft.length >= 1_600) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        "${draft.length}/2000",
                        color = if (draft.length >= 2_000) palette.text else palette.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                        .padding(start = 14.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Spoiler",
                        color = palette.text,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp),
                    )
                    site.anikitty.app.ui.components.KittySwitch(
                        checked = spoiler,
                        onCheckedChange = { spoiler = it },
                    )
                }
                val canPost = draft.isNotBlank() && accountStore?.signedIn == true && !busy
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (canPost) Color.White else Color(0xFF1C1C1C))
                        .semantics { contentDescription = if (busy) "Posting" else "Post comment" }
                        .spacePress {
                            val api = accountApi ?: return@spacePress
                            val token = accountStore?.sessionToken
                            val text = draft.trim()
                            if (text.isEmpty() || busy) return@spacePress
                            busy = true
                            scope.launch {
                                runCatching {
                                    if (token.isNullOrBlank()) error("Sign in required")
                                    val created = api.postComment(
                                        token = token,
                                        anilistId = anilistId,
                                        body = text,
                                        episode = filterEpisode,
                                        spoiler = spoiler,
                                    )
                                    comments = comments + created
                                    draft = ""
                                    spoiler = false
                                    status = null
                                }.onFailure {
                                    accountSync?.enqueueComment(
                                        anilistId = anilistId,
                                        body = text,
                                        episode = filterEpisode,
                                        spoiler = spoiler,
                                    )
                                    draft = ""
                                    status = "Queued offline — will sync"
                                }
                                busy = false
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = if (canPost) Color.Black else Color(0xFF707070),
                        modifier = Modifier.size(20.dp).padding(start = 2.dp),
                    )
                }
            }
        }

        if (!status.isNullOrBlank()) {
            Text(status.orEmpty(), color = palette.muted, fontSize = 12.sp)
        }

        when {
            loading && comments.isEmpty() -> repeat(3) {
                // Skeleton thread row: avatar, name line, two body lines.
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    KittyShimmerBox(Modifier.size(44.dp), shape = RoundedCornerShape(999.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KittyShimmerBox(Modifier.width(140.dp).height(14.dp), shape = RoundedCornerShape(6.dp))
                        KittyShimmerBox(Modifier.fillMaxWidth().height(12.dp), shape = RoundedCornerShape(6.dp))
                        KittyShimmerBox(Modifier.fillMaxWidth(0.7f).height(12.dp), shape = RoundedCornerShape(6.dp))
                    }
                }
            }
            loadFailed && comments.isEmpty() -> KittyErrorState(
                title = "Couldn't load comments",
                body = "Check your connection and try again.",
                onRetry = { reloadTick++ },
            )
            comments.isEmpty() && status == null -> KittyEmptyState(
                title = "No comments yet",
                body = "Start the thread for this episode.",
            )
        }

        val shownComments = when (commentSort) {
            "top" -> comments.sortedWith(
                compareByDescending<CommentDto> { it.likes }.thenByDescending { it.createdAt },
            )
            else -> comments.asReversed()
        }
        shownComments.forEach { comment ->
            val showBody = !comment.spoiler || comment.id in revealed ||
                accountStore?.userId == comment.userId
            CommentCard(
                comment = comment,
                showBody = showBody,
                mine = accountStore?.userId == comment.userId,
                canInteract = accountStore?.signedIn == true && accountApi != null,
                onReveal = { revealed = revealed + comment.id },
                onReply = {
                    val prefix = if (draft.isBlank()) "" else draft.trimEnd() + " "
                    draft = prefix + "@${comment.username} "
                    status = null
                },
                onLike = {
                    val api = accountApi ?: return@CommentCard
                    val token = accountStore?.sessionToken
                    scope.launch {
                        if (token.isNullOrBlank()) return@launch
                        runCatching {
                            val (likes, liked) = api.likeComment(token, comment.id)
                            comments = comments.map {
                                if (it.id == comment.id) it.copy(likes = likes, liked = liked) else it
                            }
                        }.onFailure {
                            accountSync?.enqueueLike(comment.id)
                            status = "Like queued offline"
                        }
                    }
                },
                onReport = {
                    val api = accountApi ?: return@CommentCard
                    val token = accountStore?.sessionToken
                    scope.launch {
                        if (token.isNullOrBlank()) return@launch
                        runCatching {
                            api.reportComment(token, comment.id, "spam")
                            status = "Reported"
                        }.onFailure {
                            status = "Report failed — try again later"
                        }
                    }
                },
                onDelete = {
                    val api = accountApi ?: return@CommentCard
                    val token = accountStore?.sessionToken ?: return@CommentCard
                    scope.launch {
                        runCatching {
                            api.deleteComment(token, comment.id)
                            comments = comments.filterNot { it.id == comment.id }
                        }.onFailure {
                            status = it.message ?: "Delete failed"
                        }
                    }
                },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun commentAge(raw: String): String {
    val parsed = runCatching { OffsetDateTime.parse(raw) }.getOrNull()
        ?: return raw.take(10)
    val minutes = Duration.between(parsed, OffsetDateTime.now()).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m"
        minutes < 24 * 60 -> "${minutes / 60}h"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)}d"
        else -> raw.take(10)
    }
}

@Composable
private fun ScopeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalKittyPalette.current
    Text(
        label,
        color = if (selected) palette.onAccent else palette.text,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.accent else Color.White.copy(alpha = 0.08f))
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (selected) 0.55f else 0.16f),
                RoundedCornerShape(999.dp),
            )
            .spacePress(onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/**
 * Spec comment: avatar, "name · 2h", body (or a #1C1C1C "Spoiler · tap to
 * reveal" block), then a heart that turns green when liked, Reply, and
 * Report or Delete. Replies are @mentions; the backend has no parent id, so
 * there is no nested thread line yet.
 */
@Composable
private fun CommentCard(
    comment: CommentDto,
    showBody: Boolean,
    mine: Boolean,
    canInteract: Boolean,
    onReveal: () -> Unit,
    onLike: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onReply: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        ProfileMark(imageUrl = comment.avatarUrl, size = 40.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    comment.username,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
                Text(
                    listOfNotNull(
                        commentAge(comment.createdAt),
                        comment.episode?.let { "EP $it" },
                    ).joinToString(" · ", prefix = " · "),
                    color = palette.muted,
                    fontSize = 13.sp,
                )
            }
            if (showBody) {
                CommentBody(comment.body)
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1C1C1C))
                        .spacePress(onReveal)
                        .padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        "Spoiler · tap to reveal",
                        color = palette.text,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            if (showBody && comment.gifUrl.isNotBlank()) {
                AsyncImage(
                    model = comment.gifUrl,
                    contentDescription = "Attached GIF",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFF292929), RoundedCornerShape(12.dp)),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .then(if (canInteract) Modifier.spacePress(onLike) else Modifier)
                        .semantics {
                            contentDescription = if (comment.liked) {
                                "Liked, ${comment.likes} likes"
                            } else {
                                "Like, ${comment.likes} likes"
                            }
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (comment.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (comment.liked) site.anikitty.app.ui.theme.KittyGreen else palette.muted,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        "${comment.likes}",
                        color = palette.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                if (canInteract && !mine) {
                    CommentAction("Reply", onReply)
                    CommentAction("Report", onReport)
                }
                if (mine && canInteract) {
                    CommentAction("Delete", onDelete)
                }
            }
        }
    }
}

@Composable
private fun CommentAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = LocalKittyPalette.current.muted,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .spacePress(onClick)
            .padding(vertical = 6.dp),
    )
}

/**
 * Comment text with @mentions lifted out of the muted body so replies read at
 * a glance. Everything else keeps the plain body colour.
 */
@Composable
private fun CommentBody(body: String) {
    val palette = LocalKittyPalette.current
    val styled = remember(body, palette.text) {
        buildAnnotatedString {
            val mention = Regex("@[A-Za-z0-9_]{2,32}")
            var cursor = 0
            for (match in mention.findAll(body)) {
                if (match.range.first > cursor) append(body.substring(cursor, match.range.first))
                withStyle(SpanStyle(color = palette.text, fontWeight = FontWeight.SemiBold)) {
                    append(match.value)
                }
                cursor = match.range.last + 1
            }
            if (cursor < body.length) append(body.substring(cursor))
        }
    }
    Text(
        styled,
        color = palette.text.copy(alpha = 0.92f),
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
}
