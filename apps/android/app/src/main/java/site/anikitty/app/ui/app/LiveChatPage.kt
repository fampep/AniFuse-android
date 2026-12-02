// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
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
import site.anikitty.app.data.account.GifDto
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.kittyPageBrush
import site.anikitty.app.ui.theme.LookState
import java.util.concurrent.TimeUnit

private enum class ChatState { SignedOut, Connecting, Live, Offline }

@Composable
internal fun LiveChatPage(
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var state by remember {
        mutableStateOf(
            if (accountStore?.signedIn == true) ChatState.Connecting else ChatState.SignedOut,
        )
    }
    var statusLine by remember {
        mutableStateOf(if (accountStore?.signedIn == true) "Connecting…" else "Sign in to join the room")
    }
    var retryTick by remember { mutableIntStateOf(0) }
    var socket by remember { mutableStateOf<WebSocket?>(null) }
    var gifOpen by remember { mutableStateOf(false) }
    var gifs by remember { mutableStateOf<List<GifDto>>(emptyList()) }
    val client = remember {
        OkHttpClient.Builder().pingInterval(40, TimeUnit.SECONDS).build()
    }

    LaunchedEffect(accountApi, retryTick) {
        if (accountApi == null) return@LaunchedEffect
        messages = runCatching { accountApi.chatHistory() }.getOrElse { emptyList() }
    }

    DisposableEffect(accountStore?.sessionToken, retryTick) {
        val token = accountStore?.sessionToken
        if (token.isNullOrBlank()) {
            state = ChatState.SignedOut
            statusLine = "Sign in to join the room"
            onDispose { }
        } else {
            state = ChatState.Connecting
            statusLine = "Connecting…"
            val wsUrl = ACCOUNT_API_ORIGIN
                .replace("https://", "wss://")
                .replace("http://", "ws://") +
                "/v1/chat/ws?token=${java.net.URLEncoder.encode(token, Charsets.UTF_8.name())}"
            val ws = client.newWebSocket(
                Request.Builder().url(wsUrl).build(),
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        scope.launch {
                            state = ChatState.Live
                            statusLine = "Live"
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val msg = runCatching {
                            val o = JSONObject(text)
                            ChatMessageDto(
                                id = o.optLong("id"),
                                userId = o.optLong("user_id"),
                                username = o.optString("username").ifBlank { "guest" },
                                body = o.optString("body"),
                                createdAt = o.optString("created_at"),
                                avatarUrl = o.optString("avatar_url"),
                                gifUrl = o.optString("gif_url"),
                            )
                        }.getOrNull() ?: return
                        scope.launch {
                            messages = (messages + msg).distinctBy {
                                if (it.id > 0) {
                                    "id:${it.id}"
                                } else {
                                    "tmp:${it.createdAt}:${it.userId}:${it.body.hashCode()}"
                                }
                            }
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        scope.launch {
                            state = ChatState.Offline
                            statusLine = t.message?.take(80) ?: "Offline"
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        scope.launch {
                            if (state == ChatState.Live) {
                                state = ChatState.Offline
                                statusLine = "Disconnected"
                            }
                        }
                    }
                },
            )
            socket = ws
            onDispose {
                ws.close(1000, "bye")
                socket = null
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(gifOpen) {
        if (!gifOpen || gifs.isNotEmpty()) return@LaunchedEffect
        gifs = runCatching { accountApi?.searchGifs("").orEmpty() }.getOrDefault(emptyList())
    }

    fun send() {
        val body = draft.trim()
        if (body.isEmpty()) return
        if (socket?.send(JSONObject().put("body", body).toString()) == true) {
            draft = ""
        } else {
            statusLine = "Not connected — retry"
            state = ChatState.Offline
        }
    }

    fun sendGif(url: String) {
        if (url.isBlank()) return
        if (socket?.send(JSONObject().put("gif_url", url).toString()) == true) {
            gifOpen = false
        } else {
            statusLine = "Not connected — retry"
            state = ChatState.Offline
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(kittyPageBrush(LookState.look != "amoled"))
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        SpacePageHeader(
            title = "Community",
            subtitle = when {
                state == ChatState.Live -> "Live room · ${messages.size} messages"
                state == ChatState.SignedOut -> "Sign in to join the room"
                else -> "Live room"
            },
            onBack = onBack,
            eyebrow = "CHAT",
            trailing = {
                SpaceHeaderChrome {
                    SpaceChromeAction(
                        when (state) {
                            ChatState.Live -> "LIVE"
                            ChatState.Connecting -> "…"
                            ChatState.Offline -> "RETRY"
                            ChatState.SignedOut -> "SIGN IN"
                        },
                        selected = state == ChatState.Live,
                        onClick = {
                            when (state) {
                                ChatState.Offline -> retryTick++
                                ChatState.SignedOut -> onOpenAccount()
                                else -> Unit
                            }
                        },
                    )
                }
            },
        )

        when (state) {
            ChatState.SignedOut -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "The live room is for signed-in accounts.",
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                    Text(
                        "Sign in from Profile, then come back.",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        "Open profile",
                        color = palette.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(top = 18.dp)
                            .spacePress(onOpenAccount)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (messages.isEmpty()) {
                        item(key = "empty") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 64.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    if (state == ChatState.Connecting) "Joining the room…" else "No messages yet.",
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    "Say hello. Keep it friendly.",
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageRow(
                            msg = msg,
                            own = msg.userId == accountStore?.userId,
                        )
                    }
                }

                if (state == ChatState.Offline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            statusLine,
                            color = palette.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "Reconnect",
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .spacePress { retryTick++ }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("😂", "❤️", "🔥", "👏", "😭", "✨", "👀").forEach { emoji ->
                        Text(
                            emoji,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .spacePress { if (draft.length < 500) draft += emoji }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 500) draft = it },
                        textStyle = TextStyle(color = palette.text, fontSize = 14.sp),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp, max = 112.dp)
                            .kittyGlassRail(shape = RoundedCornerShape(16.dp), elevation = 4.dp)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        decorationBox = { inner ->
                            if (draft.isEmpty()) {
                                Text("Message the room…", color = palette.muted, fontSize = 14.sp)
                            }
                            inner()
                        },
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "GIF",
                            color = palette.muted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .spacePress { gifOpen = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                        Text(
                            "Send",
                            color = if (draft.isBlank()) palette.muted else palette.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .spacePress { send() }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                        if (draft.isNotEmpty()) {
                            Text(
                                "${draft.length}/500",
                                color = palette.faint,
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }
        }
    }

    if (gifOpen) {
        KittyBottomSheet(title = "GIFs", onDismiss = { gifOpen = false }) {
            if (gifs.isEmpty()) {
                Text(
                    "Loading trending GIFs…",
                    color = palette.muted,
                    fontSize = 13.sp,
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
                                contentDescription = null,
                                widthPx = 320,
                                heightPx = 220,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 72.dp, max = 112.dp)
                                    .clip(RoundedCornerShape(10.dp))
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

@Composable
private fun ChatMessageRow(msg: ChatMessageDto, own: Boolean) {
    val palette = LocalKittyPalette.current
    val name = msg.username.ifBlank { "guest" }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!own) {
            ChatAvatar(name, msg.avatarUrl)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth(if (own) 0.82f else 0.86f)
                .kittyGlassRail(shape = RoundedCornerShape(14.dp), elevation = 2.dp)
                .padding(horizontal = 11.dp, vertical = 9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (own) "You" else "@$name",
                    color = if (own) palette.accent else palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    chatClock(msg.createdAt),
                    color = palette.faint,
                    fontSize = 9.sp,
                )
            }
            if (msg.body.isNotBlank()) {
                Text(
                    msg.body,
                    color = palette.text.copy(alpha = 0.92f),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (msg.gifUrl.isNotBlank()) {
                KittyImage(
                    url = msg.gifUrl,
                    contentDescription = "GIF",
                    widthPx = 480,
                    heightPx = 320,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .heightIn(max = 180.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
        }
        if (own) {
            Spacer(Modifier.width(8.dp))
            ChatAvatar(name, msg.avatarUrl)
        }
    }
}

@Composable
private fun ChatAvatar(name: String, avatarUrl: String) {
    val palette = LocalKittyPalette.current
    val color = remember(name) {
        val colors = listOf(
            Color(0xFFE07A5F), Color(0xFF3D8B8B), Color(0xFF6C7A89),
            Color(0xFFB56576), Color(0xFF5B8C5A), Color(0xFF9A6FB0),
        )
        colors[(name.hashCode() and 0x7fffffff) % colors.size]
    }
    if (avatarUrl.isNotBlank()) {
        KittyImage(
            url = avatarUrl,
            contentDescription = null,
            widthPx = 96,
            heightPx = 96,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(30.dp).clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.take(1).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
            )
        }
    }
}

private fun chatClock(raw: String): String {
    val t = raw.substringAfter('T', "")
    if (t.length >= 5) return t.take(5)
    return raw.takeLast(5)
}
