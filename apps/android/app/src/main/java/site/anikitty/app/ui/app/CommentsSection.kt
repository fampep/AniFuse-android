// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.outlined.FilterAlt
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
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import java.time.Duration
import java.time.OffsetDateTime
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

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
    /** Title name for this title's chat room; null hides "Join room". */
    roomTitle: String? = null,
    roomCoverUrl: String? = null,
    modifier: Modifier = Modifier,
    /** Watch page: visible This episode / All chips instead of the "Comments" title and funnel. */
    showScopeChips: Boolean = false,
    /** Watch page: replies carry a quote of the comment they answer. */
    quoteReplies: Boolean = false,
    /** Reports how many comments are loaded (for a tab label). */
    onCount: ((Int) -> Unit)? = null,
    /** When set, the composer renders pinned in this host instead of inline. */
    composerHost: CommentComposerHost? = null,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var comments by remember(anilistId, episode) { mutableStateOf<List<CommentDto>>(emptyList()) }
    var draft by remember(anilistId, episode) { mutableStateOf("") }
    var spoiler by remember(anilistId, episode) { mutableStateOf(false) }
    var status by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var busy by remember(anilistId, episode) { mutableStateOf(false) }
    // Root comment the draft replies to (sent as parent_id).
    var replyTo by remember(anilistId, episode) { mutableStateOf<CommentDto?>(null) }
    // Staff only: the comment a moderation sheet is open for.
    var modTarget by remember(anilistId, episode) { mutableStateOf<StaffTarget?>(null) }
    // Whose public card is open.
    var cardUser by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var roomJoined by remember(anilistId) { mutableStateOf(false) }
    LaunchedEffect(draft) { if (draft.isBlank()) replyTo = null }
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
    var filtersOpen by remember(anilistId) { mutableStateOf(false) }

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
        comments = runCatchingCancellable {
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
    val latestOnCount by androidx.compose.runtime.rememberUpdatedState(onCount)
    LaunchedEffect(comments.size, loading) {
        if (!loading) latestOnCount?.invoke(comments.size)
    }

    // One post path for the inline and the pinned composer.
    fun postDraft() {
        val api = accountApi ?: return
        val token = accountStore?.sessionToken
        val text = draft.trim()
        if (text.isEmpty() || busy) return
        val postEpisode = filterEpisode
        busy = true
        scope.launch {
            runCatchingCancellable {
                if (token.isNullOrBlank()) error("Sign in required")
                val created = api.postComment(
                    token = token,
                    anilistId = anilistId,
                    body = text,
                    episode = postEpisode,
                    spoiler = spoiler,
                    parentId = replyTo?.id,
                )
                comments = comments + created
                site.anikitty.app.data.account.AccountLevels.commented()
                replyTo = null
                draft = ""
                spoiler = false
                status = null
            }.onFailure { e ->
                if (e is site.anikitty.app.data.account.AccountForbiddenException) {
                    // Timed out or banned: the server said why; nothing is queued.
                    status = e.message
                    busy = false
                    return@launch
                }
                accountSync?.enqueueComment(
                    anilistId = anilistId,
                    body = text,
                    episode = postEpisode,
                    spoiler = spoiler,
                )
                draft = ""
                status = "Queued offline — will sync"
            }
            busy = false
        }
    }

    if (composerHost != null) {
        val pinned: @Composable () -> Unit = {
            PinnedCommentComposer(
                draft = draft,
                onDraft = { if (it.length <= 2000) draft = it },
                replyTo = replyTo,
                onCancelReply = {
                    val target = replyTo
                    replyTo = null
                    if (target != null) draft = stripReplyMention(draft, target.username)
                },
                spoiler = spoiler,
                onSpoiler = { spoiler = it },
                avatarUrl = accountStore?.avatarUrl,
                signedIn = accountStore?.signedIn == true && accountApi != null,
                busy = busy,
                placeholder = composerPlaceholder(accountStore?.signedIn == true, filterEpisode),
                mentionNames = comments.map { it.username },
                selfName = accountStore?.username,
                onPost = { postDraft() },
            )
        }
        val latestPinned by androidx.compose.runtime.rememberUpdatedState(pinned)
        androidx.compose.runtime.DisposableEffect(composerHost) {
            composerHost.content = { latestPinned() }
            onDispose { composerHost.content = null }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Spec header: "Comments 248" with the Top / Newest sort pill.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          if (showScopeChips && episode != null) {
            // Watch page: the scope is always visible.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScopeChip(label = "This episode", selected = !scopeAll, onClick = { scopeAll = false })
                ScopeChip(label = "All", selected = scopeAll, onClick = { scopeAll = true })
            }
          } else {
            // v3 head: "Comments" at 16/750 with the count beside it.
            Text(
                "Comments",
                style = KittyType.section,
                color = palette.text,
            )
            if (comments.isNotEmpty()) {
                Text(
                    "${comments.size}",
                    style = KittyType.section,
                    color = palette.muted,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
          }
            Spacer(Modifier.weight(1f))
            if (roomTitle != null && accountApi != null && accountStore?.signedIn == true) {
                Text(
                    if (roomJoined) "In room" else "Join room",
                    color = palette.text,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                        .spacePress {
                            val token = accountStore?.sessionToken ?: return@spacePress
                            if (roomJoined) return@spacePress
                            scope.launch {
                                runCatchingCancellable {
                                    accountApi.openAnimeRoom(token, anilistId, roomTitle, roomCoverUrl)
                                }.onSuccess {
                                    roomJoined = true
                                    status = "Joined the ${it.name} room — find it under Rooms"
                                }.onFailure {
                                    status = userFailure(it, "Could not open the room")
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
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
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    if (commentSort == "top") "Top" else "Newest",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Icon(
                    V3Icons.ChevronDown,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(16.dp),
                )
            }
            // Filter (funnel): the real filter the API has is episode vs
            // whole title. A green dot marks a non-default filter.
            if (episode != null && !showScopeChips) {
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .spacePress { filtersOpen = !filtersOpen }
                        .semantics { contentDescription = "Filter comments" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.FilterAlt,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(20.dp),
                    )
                    if (scopeAll != !preferEpisodeScope) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(site.anikitty.app.ui.theme.KittyGreen),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(site.anikitty.app.ui.theme.KittyMono.LineSoft))
        if (episode != null && filtersOpen && !showScopeChips) {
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

        StandingNotice(accountApi, accountStore?.takeIf { it.signedIn }?.sessionToken)
        if (composerHost == null) Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val mentionNames = remember(comments) { comments.map { it.username } }
          val suggestions = mentionCandidates(draft, mentionNames, accountStore?.username)
          if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.forEach { name ->
                    Text(
                        "@$name",
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                            .spacePress { draft = applyMention(draft, name) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileMark(imageUrl = accountStore?.avatarUrl, size = 40.dp)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 2000) draft = it },
                enabled = accountStore?.signedIn == true && accountApi != null && !busy,
                textStyle = TextStyle(
                    color = palette.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                ),
                cursorBrush = SolidColor(site.anikitty.app.ui.theme.KittyGreen),
                modifier = Modifier
                    .weight(1f)
                    // v3 field: 13dp radius on a #101010 fill with a #292929 edge.
                    .clip(RoundedCornerShape(13.dp))
                    .background(site.anikitty.app.ui.theme.KittyMono.Coal)
                    .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, RoundedCornerShape(13.dp))
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text(
                            if (accountStore?.signedIn == true) "Add a comment…" else "Sign in to join the thread",
                            color = palette.muted,
                            fontSize = 14.sp,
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
                        .height(30.dp)
                        .padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        "Spoiler",
                        color = palette.text,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 6.dp, end = 8.dp),
                    )
                    site.anikitty.app.ui.components.KittySwitch(
                        checked = spoiler,
                        onCheckedChange = { spoiler = it },
                    )
                }
                val canPost = draft.isNotBlank() && accountStore?.signedIn == true && !busy
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (canPost) Color.White else Color(0xFF1C1C1C))
                        .semantics { contentDescription = if (busy) "Posting" else "Post comment" }
                        .spacePress { postDraft() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = if (canPost) Color.Black else Color(0xFF707070),
                        modifier = Modifier.size(16.dp).padding(start = 1.dp),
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
        // Client-side threads: a comment that starts with "@name" (what
        // Reply writes) hangs under that person's latest earlier comment.
        // No API field is involved; without a match it stays top level.
        val threads = remember(shownComments) { threadComments(shownComments) }
        val staffRole = rememberLevel()?.staffRole
        val card: @Composable (CommentDto, Boolean, CommentDto?) -> Unit = { comment, isReply, quoted ->
            val showBody = !comment.spoiler || comment.id in revealed ||
                accountStore?.userId == comment.userId
            CommentCard(
                comment = comment,
                isReply = isReply,
                quote = quoted?.let { q ->
                    val hidden = q.spoiler && q.id !in revealed && accountStore?.userId != q.userId
                    q.username to if (hidden) "Spoiler" else quoteSnippet(q.body)
                },
                actionIcons = quoteReplies,
                showBody = showBody,
                mine = accountStore?.userId == comment.userId,
                canInteract = accountStore?.signedIn == true && accountApi != null,
                onReveal = { revealed = revealed + comment.id },
                onReply = {
                    val prefix = if (draft.isBlank()) "" else draft.trimEnd() + " "
                    draft = prefix + "@${comment.username} "
                    // Replies to replies attach to the thread root (the
                    // server does the same).
                    replyTo = comment.parentId?.let { pid -> comments.firstOrNull { it.id == pid } } ?: comment
                    status = null
                },
                onLike = {
                    val api = accountApi ?: return@CommentCard
                    val token = accountStore?.sessionToken
                    scope.launch {
                        if (token.isNullOrBlank()) return@launch
                        runCatchingCancellable {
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
                        runCatchingCancellable {
                            api.reportComment(token, comment.id, "spam")
                            status = "Reported"
                        }.onFailure {
                            status = "Report failed — try again later"
                        }
                    }
                },
                onOpenUser = if (accountApi != null && comment.username.isNotBlank()) {
                    { cardUser = comment.username }
                } else {
                    null
                },
                onModerate = if (isStaff(staffRole) && accountApi != null && accountStore?.userId != comment.userId) {
                    {
                        modTarget = StaffTarget(comment.userId, comment.username, commentId = comment.id)
                    }
                } else {
                    null
                },
                onDelete = {
                    val api = accountApi ?: return@CommentCard
                    val token = accountStore?.sessionToken ?: return@CommentCard
                    scope.launch {
                        runCatchingCancellable {
                            api.deleteComment(token, comment.id)
                            comments = comments.filterNot { it.id == comment.id }
                        }.onFailure {
                            status = userFailure(it, "Delete failed")
                        }
                    }
                },
            )
                }
        threads.forEach { (parent, replies) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (replies.isEmpty()) {
                            Modifier
                        } else {
                            // #292929 thread line from under the parent avatar.
                            Modifier.drawBehind {
                                val x = 18.dp.toPx()
                                drawLine(
                                    color = Color(0xFF292929),
                                    start = Offset(x, 44.dp.toPx()),
                                    end = Offset(x, size.height),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                        },
                    ),
            ) {
                card(parent, false, null)
                replies.forEach { reply ->
                    Box(Modifier.padding(start = 36.dp)) {
                        card(reply, true, if (quoteReplies) quotedComment(reply, parent, replies) else null)
                    }
                }
            }
        }
        cardUser?.let { name ->
            if (accountApi != null) {
                val viewerIsStaff = isStaff(staffRole)
                UserCardSheet(
                    username = name,
                    accountApi = accountApi,
                    token = accountStore?.sessionToken,
                    onDismiss = { cardUser = null },
                    onModerate = if (viewerIsStaff && name != accountStore?.username) {
                        { uid ->
                            cardUser = null
                            modTarget = StaffTarget(uid, name)
                        }
                    } else {
                        null
                    },
                    onMention = if (accountStore?.signedIn == true && name != accountStore.username) {
                        {
                            val mention = "@$name "
                            if (!draft.contains(mention)) draft = (draft.trimEnd() + " " + mention).trimStart()
                        }
                    } else {
                        null
                    },
                )
            }
        }
        val target = modTarget
        val modToken = accountStore?.sessionToken
        if (target != null && accountApi != null && !modToken.isNullOrBlank()) {
            StaffActionSheet(
                target = target,
                accountApi = accountApi,
                token = modToken,
                onDismiss = { modTarget = null },
                onHidden = { comments = comments.filterNot { it.id == target.commentId } },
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
 * Report or Delete. Replies are @mentions; threadByMention groups them under
 * the mentioned comment with a #292929 line (the API has no parent id).
 */
@Composable
private fun CommentCard(
    comment: CommentDto,
    isReply: Boolean = false,
    /** Name and snippet of the comment this reply answers. */
    quote: Pair<String, String>? = null,
    actionIcons: Boolean = false,
    showBody: Boolean,
    mine: Boolean,
    canInteract: Boolean,
    onReveal: () -> Unit,
    onLike: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onReply: () -> Unit,
    onModerate: (() -> Unit)? = null,
    onOpenUser: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        ProfileMark(
            imageUrl = comment.avatarUrl,
            size = if (isReply) 32.dp else 36.dp,
            modifier = Modifier.nameGestures("avatar-${comment.id}", onOpenUser, null),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    comment.username,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        // Tap: their card. Staff: long-press for moderation.
                        .nameGestures(comment.id, onOpenUser, onModerate),
                )
                RoleTags(comment.authorLevel, comment.authorRole, modifier = Modifier.padding(start = 6.dp))
                Text(
                    listOfNotNull(
                        commentAge(comment.createdAt),
                        comment.episode?.let { "EP $it" },
                    ).joinToString(" · ", prefix = " · "),
                    color = palette.muted,
                    fontSize = 13.sp,
                )
            }
            quote?.let { (name, text) -> ReplyQuote(name, text) }
            if (showBody) {
                CommentBody(comment.body)
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, end = 16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF292929))
                        .spacePress(onReveal)
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        "Spoiler · tap to reveal",
                        color = palette.text,
                        fontSize = 13.sp,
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
                horizontalArrangement = Arrangement.spacedBy(16.dp),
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
                        tint = if (comment.liked) site.anikitty.app.ui.theme.KittyGreen else palette.text,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        "${comment.likes}",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                if (canInteract && !mine) {
                    CommentAction("Reply", onReply, if (actionIcons) Icons.AutoMirrored.Outlined.Reply else null)
                    CommentAction("Report", onReport, if (actionIcons) Icons.Outlined.Flag else null)
                }
                if (mine && canInteract) {
                    CommentAction("Delete", onDelete, if (actionIcons) Icons.Outlined.DeleteOutline else null)
                }
                if (showBody && comment.body.isNotBlank()) {
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    CommentAction(
                        label = "Copy",
                        onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(comment.body)) },
                        icon = if (actionIcons) Icons.Outlined.ContentCopy else null,
                    )
                }
                if (onModerate != null) {
                    CommentAction("Moderate", onModerate, if (actionIcons) Icons.Outlined.Gavel else null)
                }
            }
        }
    }
}

@Composable
private fun CommentAction(
    label: String,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val muted = LocalKittyPalette.current.muted
    Row(
        modifier = Modifier
            .spacePress(onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = muted, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** Quote of the answered comment: hairline on the left, name, one line of text. */
@Composable
private fun ReplyQuote(name: String, text: String) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .padding(top = 2.dp, end = 12.dp)
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
    ) {
        Box(
            Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(1.dp))
                .background(Color(0xFF707070)),
        )
        Column(Modifier.padding(start = 8.dp, top = 1.dp, bottom = 1.dp)) {
            Text(name, color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                text,
                color = palette.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Holds the pinned composer a [CommentsSection] hands to its host (the watch
 * page draws it at the bottom, outside the scrolling list).
 */
@androidx.compose.runtime.Stable
internal class CommentComposerHost {
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
}

/** Draws whatever composer is parked in [host]; its own scope, so typing never recomposes the list. */
@Composable
internal fun CommentComposerSlot(host: CommentComposerHost, modifier: Modifier = Modifier) {
    val content = host.content ?: return
    Box(modifier) { content() }
}

/** Compact pinned composer: reply quote with ×, avatar, field, spoiler toggle, send. */
@Composable
private fun PinnedCommentComposer(
    draft: String,
    onDraft: (String) -> Unit,
    replyTo: CommentDto?,
    onCancelReply: () -> Unit,
    spoiler: Boolean,
    onSpoiler: (Boolean) -> Unit,
    avatarUrl: String?,
    signedIn: Boolean,
    busy: Boolean,
    placeholder: String,
    mentionNames: List<String>,
    selfName: String?,
    onPost: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF080808))
            .drawBehind {
                drawLine(Color(0xFF292929), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val suggestions = mentionCandidates(draft, mentionNames.distinct(), selfName)
        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.forEach { name ->
                    Text(
                        "@$name",
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                            .spacePress { onDraft(applyMention(draft, name)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
        if (replyTo != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ReplyQuote("Replying to ${replyTo.username}", if (replyTo.spoiler) "Spoiler" else quoteSnippet(replyTo.body))
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .spacePress(onCancelReply)
                        .semantics { contentDescription = "Cancel reply" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = palette.text, modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileMark(imageUrl = avatarUrl, size = 32.dp)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = draft,
                onValueChange = onDraft,
                enabled = signedIn && !busy,
                maxLines = 4,
                textStyle = TextStyle(color = palette.text, fontSize = 14.sp),
                cursorBrush = SolidColor(site.anikitty.app.ui.theme.KittyGreen),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0xFF292929), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) Text(placeholder, color = palette.muted, fontSize = 14.sp, maxLines = 1)
                    inner()
                },
            )
            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .spacePress { if (signedIn) onSpoiler(!spoiler) }
                    .semantics { contentDescription = if (spoiler) "Spoiler on" else "Mark as spoiler" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (spoiler) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = if (spoiler) Color.White else palette.muted,
                    modifier = Modifier.size(20.dp),
                )
            }
            val canPost = draft.isNotBlank() && signedIn && !busy
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (canPost) Color.White else Color(0xFF1C1C1C))
                    .semantics { contentDescription = if (busy) "Posting" else "Post comment" }
                    .spacePress { if (canPost) onPost() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    tint = if (canPost) Color.Black else Color(0xFF707070),
                    modifier = Modifier.size(17.dp).padding(start = 1.dp),
                )
            }
        }
    }
}

/** Placeholder for the pinned composer: scoped to the episode when the list is. */
internal fun composerPlaceholder(signedIn: Boolean, episode: Int?): String = when {
    !signedIn -> "Sign in to join the thread"
    episode != null -> "Comment on EP $episode…"
    else -> "Add a comment…"
}

/** One quiet line of a quoted comment: the leading @mention dropped, whitespace folded. */
internal fun quoteSnippet(body: String, max: Int = 90): String {
    val folded = body.trim().replace(Regex("""^@[A-Za-z0-9_]{2,32}\s*"""), "").replace(Regex("""\s+"""), " ").trim()
    return if (folded.length <= max) folded else folded.take(max - 1).trimEnd() + "…"
}

/**
 * The comment a reply answers: the latest earlier reply in the thread by the
 * person it @mentions, else the thread root (parent_id is always the root).
 */
internal fun quotedComment(reply: CommentDto, root: CommentDto, replies: List<CommentDto>): CommentDto {
    val name = Regex("""^@([A-Za-z0-9_]{2,32})\b""").find(reply.body.trimStart())?.groupValues?.get(1)
        ?: return root
    if (root.username.equals(name, ignoreCase = true)) return root
    val chrono = compareBy<CommentDto> { it.createdAt }.thenBy { it.id }
    return replies
        .filter { it.id != reply.id && it.username.equals(name, ignoreCase = true) && chrono.compare(it, reply) < 0 }
        .maxWithOrNull(chrono) ?: root
}

/** Cancelling a reply drops the "@name " Reply wrote at the start of the draft. */
internal fun stripReplyMention(draft: String, username: String): String {
    val prefix = "@$username "
    return if (draft.startsWith(prefix)) draft.removePrefix(prefix) else draft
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
        lineHeight = 19.sp,
    )
}

/**
 * Threads from the backend's parent_id (one level: the server attaches
 * replies-to-replies to the root). Comments without a parent_id (older
 * posts, older servers) still group by @mention via [threadByMention].
 * A reply whose root is not in the list (deleted, other page) stays top level.
 */
internal fun threadComments(ordered: List<CommentDto>): List<Pair<CommentDto, List<CommentDto>>> {
    val ids = ordered.mapTo(HashSet()) { it.id }
    val linked = ordered.filter { it.parentId != null && it.parentId in ids && it.parentId != it.id }
    if (linked.isEmpty()) return threadByMention(ordered)
    val linkedIds = linked.mapTo(HashSet()) { it.id }
    val base = threadByMention(ordered.filter { it.id !in linkedIds })
    val chrono = compareBy<CommentDto> { it.createdAt }.thenBy { it.id }
    val byParent = linked.groupBy { it.parentId!! }
    // A parent_id root may itself sit under an @mention thread; attach its
    // replies to whichever thread holds it.
    return base.map { (root, replies) ->
        val extra = (listOf(root) + replies).flatMap { byParent[it.id].orEmpty() }
        root to (replies + extra).sortedWith(chrono)
    }
}

/**
 * One-level threads from @mentions: a comment whose text starts with
 * "@name" attaches to [name]'s most recent earlier top-level comment.
 * Pure client-side grouping of what the API returns; no parent id.
 */
internal fun threadByMention(ordered: List<CommentDto>): List<Pair<CommentDto, List<CommentDto>>> {
    val mention = Regex("""^@([A-Za-z0-9_]{2,32})\b""")
    val parentOf = HashMap<Long, Long>()
    val byTime = ordered.sortedWith(compareBy<CommentDto> { it.createdAt }.thenBy { it.id })
    val topLevel = ArrayList<CommentDto>()
    for (c in byTime) {
        val name = mention.find(c.body.trimStart())?.groupValues?.get(1)
        val parent = name?.let { n ->
            topLevel.lastOrNull { it.username.equals(n, ignoreCase = true) && it.id != c.id }
        }
        if (parent != null) parentOf[c.id] = parent.id else topLevel.add(c)
    }
    val replies = byTime.filter { it.id in parentOf }.groupBy { parentOf.getValue(it.id) }
    return ordered.filter { it.id !in parentOf }.map { it to replies[it.id].orEmpty() }
}

/** Tap and (for staff) long-press on a name. */
internal fun Modifier.nameGestures(key: Any, onTap: (() -> Unit)?, onLongPress: (() -> Unit)?): Modifier =
    if (onTap == null && onLongPress == null) {
        this
    } else {
        this.pointerInput(key, onTap != null, onLongPress != null) {
            detectTapGestures(
                onTap = onTap?.let { f -> { _: Offset -> f() } },
                onLongPress = onLongPress?.let { f -> { _: Offset -> f() } },
            )
        }
    }
