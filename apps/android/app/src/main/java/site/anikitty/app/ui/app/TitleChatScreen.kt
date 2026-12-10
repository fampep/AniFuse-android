// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import site.anikitty.app.data.account.ACCOUNT_API_ORIGIN
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.ChatMessageDto
import site.anikitty.app.data.account.ChatReplyDto
import site.anikitty.app.data.account.GifDto
import site.anikitty.app.data.account.PinnedMessageDto
import site.anikitty.app.data.account.asReply
import site.anikitty.app.data.account.chatAttachmentFrame
import site.anikitty.app.data.account.chatSendFrame
import site.anikitty.app.data.account.mediaUrl
import site.anikitty.app.data.account.parseChatMessage
import site.anikitty.app.data.account.roomSocketUrl
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import java.util.concurrent.TimeUnit

private val MentionBlue = Color(0xFF6EA8FF)
private val StaffName = Color(0xFFFF8A65)
private val OnlineGreen = Color(0xFF4ADE80)
private val EMOJI = listOf("😂", "😭", "🔥", "👍", "❤️", "🙏", "😮", "😡")

/**
 * The chat for one title. Text and GIFs; a GIF is sent as an attachment so an
 * image can use the same field later. Replies stay a quote on the message.
 */
@Composable
internal fun TitleChatScreen(
    anilistId: Long,
    title: String,
    coverUrl: String?,
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var statusLine by remember { mutableStateOf(if (accountStore?.signedIn == true) "Opening the room…" else "Sign in to chat") }
    var live by remember { mutableStateOf(false) }
    var online by remember { mutableIntStateOf(0) }
    var pinned by remember { mutableStateOf<PinnedMessageDto?>(null) }
    var socket by remember { mutableStateOf<WebSocket?>(null) }
    var roomId by remember { mutableStateOf<String?>(null) }
    var replyTo by remember { mutableStateOf<ChatReplyDto?>(null) }
    var gifOpen by remember { mutableStateOf(false) }
    var emojiOpen by remember { mutableStateOf(false) }
    var gifs by remember { mutableStateOf<List<GifDto>>(emptyList()) }
    var typingUsers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var typingJob by remember { mutableStateOf<Job?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    val me = accountStore?.userId?.takeIf { it > 0 }

    val client = remember {
        OkHttpClient.Builder().pingInterval(40, TimeUnit.SECONDS).build()
    }
    DisposableEffect(client) {
        onDispose {
            client.dispatcher.cancelAll()
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        }
    }

    BackHandler(onBack = onBack)

    LaunchedEffect(accountApi, accountStore?.sessionToken, anilistId, retryTick) {
        val api = accountApi
        val token = accountStore?.sessionToken
        if (api == null || token.isNullOrBlank() || anilistId <= 0) {
            live = false
            roomId = null
            statusLine = "Sign in to chat about this title"
            return@LaunchedEffect
        }
        statusLine = "Opening the room…"
        val room = runCatchingCancellable {
            api.openAnimeRoom(token, anilistId, title, coverUrl)
        }.getOrElse {
            statusLine = userFailure(it, "Could not open this title's chat")
            live = false
            return@LaunchedEffect
        }
        roomId = room.id
        online = room.online
        pinned = room.pinned
        messages = runCatchingCancellable { api.chatHistory(room.id) }.getOrElse { emptyList() }
        runCatchingCancellable { api.getRoom(token, room.id) }.getOrNull()?.let { fresh ->
            online = fresh.online
            pinned = fresh.pinned
        }
    }

    DisposableEffect(roomId, accountStore?.sessionToken, retryTick) {
        val token = accountStore?.sessionToken
        val id = roomId
        if (token.isNullOrBlank() || id.isNullOrBlank()) {
            onDispose { }
        } else {
            val ws = client.newWebSocket(
                Request.Builder().url(roomSocketUrl(ACCOUNT_API_ORIGIN, id, token)).build(),
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        scope.launch {
                            live = true
                            statusLine = "Live"
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val root = runCatching { JSONObject(text) }.getOrNull() ?: return
                        val frameRoom = root.optString("room_id")
                        if (frameRoom.isNotEmpty() && frameRoom != id) return
                        when (root.optString("type").lowercase()) {
                            "typing" -> {
                                val name = root.optString("username").trim()
                                if (name.isEmpty() || name == accountStore?.username) return
                                val typing = root.optBoolean("typing")
                                scope.launch {
                                    typingUsers = if (typing) typingUsers + name else typingUsers - name
                                    if (typing) {
                                        delay(4500)
                                        typingUsers = typingUsers - name
                                    }
                                }
                            }
                            "presence" -> {
                                val count = root.optJSONArray("users")?.length() ?: return
                                scope.launch { online = count }
                            }
                            "" -> {
                                val msg = runCatching { parseChatMessage(root) }.getOrNull() ?: return
                                scope.launch {
                                    messages = (messages + msg).distinctBy { row ->
                                        if (row.id > 0) "id:${row.id}" else "tmp:${row.createdAt}:${row.userId}:${row.body}"
                                    }
                                }
                            }
                            "deleted" -> {
                                val dropped = root.optLong("message_id")
                                if (dropped <= 0) return
                                scope.launch { messages = messages.filterNot { it.id == dropped } }
                            }
                            "pin" -> {
                                val pin = root.optJSONObject("pinned")
                                scope.launch { pinned = if (pin == null) null else parsePinned(pin) }
                            }
                            "error" -> {
                                val why = root.optString("error").take(160)
                                if (why.isNotBlank()) scope.launch { statusLine = why }
                            }
                            else -> Unit
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        scope.launch {
                            live = false
                            statusLine = t.message?.take(80) ?: "Offline"
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        scope.launch {
                            if (live) {
                                live = false
                                statusLine = "Disconnected"
                            }
                        }
                    }
                },
            )
            socket = ws
            onDispose {
                typingJob?.cancel()
                typingJob = null
                if (!ws.close(1000, "bye")) ws.cancel()
                socket = null
                live = false
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(gifOpen) {
        if (!gifOpen || gifs.isNotEmpty() || accountApi == null) return@LaunchedEffect
        gifs = withContext(Dispatchers.IO) {
            runCatchingCancellable { accountApi.searchGifs("") }.getOrDefault(emptyList())
        }
    }

    fun sendText() {
        val body = draft.trim()
        if (body.isEmpty() || !live) return
        val frame = chatSendFrame(body, replyTo, mentionFallback = false)
        if (socket?.send(frame) == true) {
            draft = ""
            replyTo = null
            emojiOpen = false
            typingJob?.cancel()
            socket?.send(JSONObject().put("type", "typing").put("typing", false).toString())
        } else {
            statusLine = "Not connected"
            live = false
        }
    }

    fun sendGif(url: String) {
        if (url.isBlank() || !live) return
        val frame = chatAttachmentFrame("gif", url, replyTo)
        if (socket?.send(frame) == true) {
            gifOpen = false
            replyTo = null
        } else {
            statusLine = "Not connected"
            live = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            .statusBarsPadding()
            // The keyboard lifts the whole screen, and the bottom inset is the
            // larger of the keyboard and the navigation bar, never both.
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
    ) {
        // Header: title, who is here, and a close button.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = KittyType.section,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (live) OnlineGreen else KittyMono.Ash),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            live && online > 0 -> "$online chatting now"
                            live -> "Live"
                            else -> statusLine
                        },
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier.size(48.dp).spacePress(onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = KittyMono.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))

        pinned?.let { pin ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KittyMono.Coal)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = MentionBlue,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${pin.username}  ${pin.body}",
                    style = KittyType.bodySmall,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            if (messages.isEmpty()) {
                item("empty") {
                    Text(
                        if (accountStore?.signedIn == true) "No messages yet. Say hi." else "Sign in to read and join this title's chat.",
                        style = KittyType.body,
                        color = KittyMono.Silver,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                    )
                }
            }
            items(messages, key = { m ->
                if (m.id > 0) "id:${m.id}" else "tmp:${m.createdAt}:${m.userId}:${m.body.hashCode()}"
            }) { msg ->
                ChatLine(
                    message = msg,
                    own = me != null && msg.userId == me,
                    onReply = { replyTo = msg.asReply() },
                )
            }
        }

        TypingLine(typingUsers)

        if (accountStore?.signedIn != true) {
            Text(
                "Sign in",
                style = KittyType.button,
                color = KittyMono.Black,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(KittyMono.White)
                    .spacePress(onOpenAccount)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        } else {
            if (replyTo != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Reply,
                        contentDescription = null,
                        tint = KittyMono.Silver,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "@${replyTo?.username.orEmpty()}  ${replyTo?.body.orEmpty()}",
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier.size(36.dp).spacePress { replyTo = null },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel reply", tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (emojiOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EMOJI.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .spacePress { draft = (draft + emoji).take(500) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(48.dp).spacePress { emojiOpen = !emojiOpen },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Mood, contentDescription = "Emoji", tint = KittyMono.White, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier.size(48.dp).spacePress { gifOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Gif, contentDescription = "GIF", tint = KittyMono.White, modifier = Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(KittyRadius.search))
                        .background(KittyMono.Coal)
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.search))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            "Message about $title",
                            style = KittyType.body,
                            color = KittyMono.Ash,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { next ->
                            draft = next.take(500)
                            val liveSocket = socket
                            if (live && liveSocket != null) {
                                liveSocket.send(JSONObject().put("type", "typing").put("typing", true).toString())
                                typingJob?.cancel()
                                typingJob = scope.launch {
                                    delay(1600)
                                    liveSocket.send(JSONObject().put("type", "typing").put("typing", false).toString())
                                }
                            }
                        },
                        enabled = live,
                        textStyle = KittyType.body.copy(color = KittyMono.White),
                        cursorBrush = SolidColor(KittyMono.White),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendText() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(8.dp))
                val canSend = live && draft.isNotBlank()
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (canSend) KittyMono.White else KittyMono.Graphite)
                        .spacePress { if (canSend) sendText() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send",
                        tint = if (canSend) KittyMono.Black else KittyMono.Ash,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (gifOpen) {
        KittyBottomSheet(title = "GIFs", onDismiss = { gifOpen = false }) {
            if (gifs.isEmpty()) {
                Text(
                    "Loading trending GIFs…",
                    style = KittyType.body,
                    color = KittyMono.Silver,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                gifs.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { gif ->
                            KittyImage(
                                url = gif.preview.ifBlank { gif.url },
                                contentDescription = "GIF",
                                widthPx = 320,
                                heightPx = 220,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(KittyRadius.xs))
                                    .spacePress { sendGif(gif.url) },
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * One message: avatar, name, level and time on one line, the quoted message
 * above the text when it is a reply, and any attachment under it. A long press
 * quotes it.
 */
@Composable
private fun ChatLine(
    message: ChatMessageDto,
    own: Boolean,
    onReply: () -> Unit,
) {
    val name = message.username.ifBlank { "guest" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress(onClick = {}, onLongClick = onReply)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (message.avatarUrl.isNotBlank()) {
                KittyImage(
                    url = message.avatarUrl,
                    contentDescription = null,
                    widthPx = 96,
                    heightPx = 96,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                )
            } else {
                Text(
                    text = name.take(1).uppercase(),
                    style = KittyType.button,
                    color = KittyMono.White,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (own) "You" else name,
                    style = KittyType.button,
                    color = if (message.authorRole != null) StaffName else KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (message.authorLevel > 0) {
                    Text(
                        text = "LV ${message.authorLevel}",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                Text(
                    text = roomClock(message.createdAt),
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            message.replyTo?.let { quote ->
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Reply,
                        contentDescription = null,
                        tint = KittyMono.Ash,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "@${quote.username}",
                        style = KittyType.meta,
                        color = MentionBlue,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = quote.body,
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (message.body.isNotBlank()) {
                Text(
                    text = mentionText(message.body),
                    style = KittyType.body,
                    color = KittyMono.White,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            val media = message.mediaUrl()
            if (media.isNotBlank()) {
                KittyImage(
                    url = media,
                    contentDescription = "GIF",
                    widthPx = 480,
                    heightPx = 320,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .height(160.dp)
                        .fillMaxWidth(0.8f)
                        .clip(RoundedCornerShape(KittyRadius.xs)),
                )
            }
        }
    }
}

/** Paints @mentions in the mention colour and leaves the rest alone. */
private fun mentionText(body: String) = buildAnnotatedString {
    var index = 0
    val pattern = Regex("""@\S+""")
    pattern.findAll(body).forEach { match ->
        append(body.substring(index, match.range.first))
        withStyle(SpanStyle(color = MentionBlue)) { append(match.value) }
        index = match.range.last + 1
    }
    append(body.substring(index))
}

private fun parsePinned(o: JSONObject): PinnedMessageDto? {
    val id = o.optLong("id")
    if (id <= 0) return null
    return PinnedMessageDto(
        id = id,
        username = o.optString("username"),
        body = o.optString("body"),
        gif = o.optBoolean("gif"),
        pinnedBy = o.optString("pinned_by").takeIf { it.isNotEmpty() },
    )
}
