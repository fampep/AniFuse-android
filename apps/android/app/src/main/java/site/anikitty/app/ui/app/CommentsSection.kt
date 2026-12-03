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

    LaunchedEffect(anilistId, filterEpisode, accountStore?.sessionToken) {
        if (accountApi == null) {
            status = "Comments unavailable"
            return@LaunchedEffect
        }
        status = null
        comments = runCatching {
            accountApi.listComments(
                anilistId = anilistId,
                episode = filterEpisode,
                token = accountStore?.sessionToken,
            )
        }.getOrElse {
            status = it.message ?: "Could not load comments"
            emptyList()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KittySectionHeading(
            title = (if (filterEpisode != null) "Episode $filterEpisode comments" else "Comments") +
                (if (comments.isEmpty()) "" else " · ${comments.size}"),
            padded = false,
        )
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
            modifier = Modifier
                .fillMaxWidth()
                .kittyGlassRail(shape = RoundedCornerShape(18.dp), elevation = 0.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (accountStore?.signedIn == true) {
                    "Post as @${accountStore.username.orEmpty()}"
                } else {
                    "Sign in to your AniFuse account to join the thread"
                },
                color = palette.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 2000) draft = it },
                enabled = accountStore?.signedIn == true && accountApi != null && !busy,
                textStyle = TextStyle(
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .kittyGlassRail(shape = RoundedCornerShape(14.dp), elevation = 0.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text(
                            "Share a take… mark spoilers below",
                            color = palette.muted.copy(alpha = 0.7f),
                            fontSize = 15.sp,
                        )
                    }
                    inner()
                },
            )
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
                Text(
                    if (spoiler) "Spoiler on" else "Spoiler off",
                    color = if (spoiler) palette.text else palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .spacePress { spoiler = !spoiler }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                )
                Text(
                    if (busy) "Posting…" else "Post",
                    color = if (draft.isBlank() || accountStore?.signedIn != true) {
                        palette.muted
                    } else {
                        palette.text
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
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
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }

        if (!status.isNullOrBlank()) {
            Text(status.orEmpty(), color = palette.muted, fontSize = 12.sp)
        }

        if (comments.isEmpty() && status == null) {
            Text(
                "No comments yet — start the thread.",
                color = palette.muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        if (comments.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScopeChip(
                    label = "Newest",
                    selected = commentSort == "new",
                    onClick = {
                        commentSort = "new"
                        sortPrefs.edit().putString("sort_$anilistId", "new").apply()
                    },
                )
                ScopeChip(
                    label = "Top",
                    selected = commentSort == "top",
                    onClick = {
                        commentSort = "top"
                        sortPrefs.edit().putString("sort_$anilistId", "top").apply()
                    },
                )
            }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .kittyFloatingChrome(shape = RoundedCornerShape(16.dp), elevation = 8.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileMark(imageUrl = comment.avatarUrl, size = 28.dp)
                Text(
                    "@${comment.username}",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (comment.spoiler) {
                    Text("SPOILER", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                comment.episode?.let { ep ->
                    Text("Ep $ep", color = palette.muted, fontSize = 11.sp)
                }
                Text(
                    commentAge(comment.createdAt),
                    color = palette.muted,
                    fontSize = 11.sp,
                )
            }
        }
        if (showBody) {
            CommentBody(comment.body)
        } else {
            Text(
                "Spoiler hidden — tap to reveal",
                color = palette.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .spacePress(onReveal)
                    .padding(vertical = 6.dp),
            )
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
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(12.dp)),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (comment.liked) "♥ ${comment.likes}" else "♡ ${comment.likes}",
                color = if (comment.liked) palette.text else palette.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier
                    .then(if (canInteract) Modifier.spacePress(onLike) else Modifier)
                    .padding(vertical = 4.dp),
            )
            if (canInteract && !mine) {
                Text(
                    "Reply",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .spacePress(onReply)
                        .padding(vertical = 4.dp),
                )
                Text(
                    "Report",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .spacePress(onReport)
                        .padding(vertical = 4.dp),
                )
            }
            if (mine && canInteract) {
                Text(
                    "Delete",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .spacePress(onDelete)
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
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
