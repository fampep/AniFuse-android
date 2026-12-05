// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import site.anikitty.app.ui.components.IconTextAction
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.ui.theme.KittySurfaces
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.border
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import site.anikitty.app.data.account.GLOBAL_ROOM_ID
import site.anikitty.app.data.account.RoomDto
import site.anikitty.app.data.account.roomSocketUrl
import site.anikitty.app.data.account.GifDto
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyGlassRail
import java.util.concurrent.TimeUnit

private enum class ChatState { SignedOut, Connecting, Live, Offline }

private data class OnlineUser(val username: String, val avatarUrl: String)

@Composable
internal fun LiveChatPage(
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    bottomInset: Dp = 0.dp,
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
    var online by remember { mutableStateOf<List<OnlineUser>>(emptyList()) }
    var typingUsers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reactions by remember { mutableStateOf<Map<Long, Map<String, Int>>>(emptyMap()) }
    var selectedMessage by remember { mutableStateOf<ChatMessageDto?>(null) }
    var modTarget by remember { mutableStateOf<StaffTarget?>(null) }
    var cardUser by remember { mutableStateOf<String?>(null) }
    var showOnline by remember { mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val staffRole = rememberLevel()?.staffRole
    var typingJob by remember { mutableStateOf<Job?>(null) }
    // Which backend room the socket and history follow ("global" = the
    // original community room the legacy endpoints serve).
    var roomId by rememberSaveable { mutableStateOf(GLOBAL_ROOM_ID) }
    var inRoom by rememberSaveable { mutableStateOf(false) }
    var rooms by remember { mutableStateOf<List<RoomDto>>(emptyList()) }
    // Watch party: the room (fetched by id, since invite-only rooms may not
    // be in the list yet) and the host's last playback frame.
    var partyRoom by remember { mutableStateOf<RoomDto?>(null) }
    var partySync by remember { mutableStateOf<site.anikitty.app.data.account.PartySync?>(null) }
    var partyDialog by remember { mutableStateOf<String?>(null) }
    val client = remember {
        OkHttpClient.Builder().pingInterval(40, TimeUnit.SECONDS).build()
    }
    // The page owns this client: shut its dispatcher and pool down when the
    // room closes so no OkHttp threads outlive the screen.
    DisposableEffect(client) {
        onDispose {
            releaseChatClient(client)
        }
    }

    LaunchedEffect(accountApi, retryTick, roomId) {
        if (accountApi == null) return@LaunchedEffect
        partySync = null
        partyRoom = if (roomId.startsWith("party-")) {
            runCatching { accountApi.getRoom(accountStore?.sessionToken, roomId) }.getOrNull()
        } else {
            null
        }
        reactions = emptyMap()
        typingUsers = emptySet()
        messages = runCatching { accountApi.chatHistory(roomId) }.getOrElse { emptyList() }
    }

    // Room list with per-account unread counts; refreshed whenever the
    // landing page shows again so badges drop after reading.
    LaunchedEffect(accountApi, accountStore?.sessionToken, retryTick, inRoom) {
        if (accountApi == null || inRoom) return@LaunchedEffect
        rooms = runCatching { accountApi.listRooms(accountStore?.sessionToken) }.getOrElse { rooms }
    }

    // While a room is open, keep its read marker on the newest message.
    LaunchedEffect(inRoom, roomId, messages.lastOrNull()?.id) {
        if (!inRoom) return@LaunchedEffect
        val last = messages.lastOrNull()?.id ?: return@LaunchedEffect
        if (last <= 0) return@LaunchedEffect
        socket?.send(JSONObject().put("type", "read").put("message_id", last).toString())
    }

    DisposableEffect(accountStore?.sessionToken, retryTick, roomId) {
        val token = accountStore?.sessionToken
        if (token.isNullOrBlank()) {
            state = ChatState.SignedOut
            statusLine = "Sign in to join the room"
            onDispose { }
        } else {
            state = ChatState.Connecting
            statusLine = "Connecting…"
            val socketRoom = roomId
            val wsUrl = roomSocketUrl(ACCOUNT_API_ORIGIN, socketRoom, token)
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
                        val root = runCatching { JSONObject(text) }.getOrNull() ?: return
                        // Frames carry room_id; older servers omit it (global only).
                        val frameRoom = root.optString("room_id")
                        if (frameRoom.isNotEmpty() && frameRoom != socketRoom) return
                        when (root.optString("type").lowercase()) {
                            "sync" -> {
                                val parsed = site.anikitty.app.data.account.PartySync.parse(root, System.currentTimeMillis())
                                    ?: return
                                scope.launch { partySync = parsed }
                            }
                            "presence" -> {
                                val users = ArrayList<OnlineUser>()
                                val arr = root.optJSONArray("users")
                                if (arr != null) {
                                    for (i in 0 until arr.length()) {
                                        val row = arr.optJSONObject(i) ?: continue
                                        val name = row.optString("username").trim()
                                        if (name.isNotEmpty()) {
                                            users += OnlineUser(name, row.optString("avatar_url"))
                                        }
                                    }
                                }
                                scope.launch { online = users }
                            }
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
                            "reaction" -> {
                                val id = root.optLong("message_id")
                                val emoji = root.optString("emoji").trim()
                                if (id <= 0 || emoji.isEmpty()) return
                                scope.launch {
                                    val next = reactions.toMutableMap()
                                    val counts = next[id].orEmpty().toMutableMap()
                                    counts[emoji] = (counts[emoji] ?: 0) + 1
                                    next[id] = counts
                                    reactions = next
                                }
                            }
                            "" -> {
                                val msg = runCatching {
                                    ChatMessageDto(
                                        id = root.optLong("id"),
                                        userId = root.optLong("user_id"),
                                        username = root.optString("username").ifBlank { "guest" },
                                        body = root.optString("body"),
                                        createdAt = root.optString("created_at"),
                                        avatarUrl = root.optString("avatar_url"),
                                        gifUrl = root.optString("gif_url"),
                                        authorLevel = root.optInt("author_level"),
                                        authorRole = root.optString("author_role").takeIf { it.isNotBlank() },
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
                            // A moderator hid a message: drop it for everyone in the room.
                            "deleted" -> {
                                val id = root.optLong("message_id")
                                if (id <= 0) return
                                scope.launch { messages = messages.filterNot { it.id == id } }
                            }
                            // The server refused our message (timeout or ban): say why.
                            "error" -> {
                                val why = root.optString("error").take(160)
                                if (why.isNotBlank()) scope.launch { statusLine = why }
                            }
                            // Frame types this build doesn't know are ignored, never shown as chat.
                            else -> Unit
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
                // Leaving the room (or reconnecting) must not leave the old
                // socket's reader thread or a pending typing job behind.
                releaseChatSocket(ws, typingJob)
                typingJob = null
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
            typingJob?.cancel()
            socket?.send(JSONObject().put("type", "typing").put("typing", false).toString())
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

    fun notifyTyping() {
        val live = socket ?: return
        live.send(JSONObject().put("type", "typing").put("typing", true).toString())
        typingJob?.cancel()
        typingJob = scope.launch {
            delay(1600)
            live.send(JSONObject().put("type", "typing").put("typing", false).toString())
        }
    }

    fun sendReaction(messageId: Long, emoji: String) {
        if (messageId <= 0 || emoji.isBlank()) return
        socket?.send(
            JSONObject()
                .put("type", "reaction")
                .put("message_id", messageId)
                .put("emoji", emoji)
                .toString(),
        )
    }

    // Rooms landing (spec-v2/rooms.jpg) first; the chat opens on Join.
    var roomQuery by rememberSaveable { mutableStateOf("") }
    var roomTab by remember { mutableStateOf(RoomsTab.Joined) }
    var roomArt by remember { mutableStateOf<String?>(null) }
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        roomArt = withContext(Dispatchers.IO) {
            runCatching {
                HomeShelfMemory.hydrate(appContext.filesDir)
                (HomeShelfMemory.trending + HomeShelfMemory.seasonal)
                    .firstNotNullOfOrNull { it.bannerImageUrl ?: it.coverImageUrl }
            }.getOrNull()
        }
    }
    BackHandler(enabled = inRoom) { inRoom = false }
    if (!inRoom) {
        val last = messages.lastOrNull()
        val liveOnline = online.size.takeIf { state == ChatState.Live && it > 0 }
        val summaries = roomSummaries(
            rooms = rooms,
            connectedRoomId = roomId,
            connectedLast = last,
            connectedOnline = liveOnline,
            connectedLive = state == ChatState.Live,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KittySurfaces.page)
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            RoomsDirectory(
                rooms = summaries,
                query = roomQuery,
                onQuery = { roomQuery = it },
                tab = roomTab,
                onTab = { roomTab = it },
                artworkUrl = roomArt,
                signedIn = state != ChatState.SignedOut,
                statusLine = statusLine,
                onBack = onBack,
                onOpenRoom = { picked ->
                    roomId = picked.id
                    inRoom = true
                    val token = accountStore?.sessionToken
                    if (accountApi != null && !token.isNullOrBlank()) {
                        scope.launch { runCatching { accountApi.markRoomRead(token, picked.id) } }
                    }
                },
                onSignIn = onOpenAccount,
                onStartParty = { partyDialog = "start" },
                onJoinParty = { partyDialog = "join" },
                onRetry = if (state == ChatState.Offline) {
                    { retryTick++ }
                } else {
                    null
                },
                modifier = Modifier.padding(bottom = bottomInset),
            )
        }
        when (partyDialog) {
            "start" -> StartPartyDialog(
                onDismiss = { partyDialog = null },
                onPick = { anilistId, episode, title, cover ->
                    val token = accountStore?.sessionToken
                    if (accountApi != null && !token.isNullOrBlank()) {
                        scope.launch {
                            runCatching { accountApi.createParty(token, anilistId.toLong(), episode, title, cover) }
                                .onSuccess { created ->
                                    partyDialog = null
                                    rooms = listOf(created) + rooms
                                    roomId = created.id
                                    inRoom = true
                                }
                                .onFailure { statusLine = it.message ?: "Couldn't start the party" }
                        }
                    }
                },
            )
            "join" -> JoinPartyDialog(
                onDismiss = { partyDialog = null },
                onJoin = { id, onError ->
                    if (accountApi != null) {
                        scope.launch {
                            runCatching { accountApi.getRoom(accountStore?.sessionToken, id) }
                                .onSuccess {
                                    partyDialog = null
                                    roomId = id
                                    inRoom = true
                                }
                                .onFailure { onError("No party with that code") }
                        }
                    }
                },
            )
        }
        return
    }

    if (roomId.startsWith("party-")) {
        val context = LocalContext.current
        WatchPartyPage(
            room = partyRoom,
            roomId = roomId,
            messages = messages,
            online = online.map { it.username to it.avatarUrl },
            myUserId = accountStore?.userId?.takeIf { it > 0 },
            live = state == ChatState.Live,
            statusLine = statusLine,
            sync = partySync,
            onSendText = { body ->
                if (socket?.send(JSONObject().put("body", body).toString()) != true) {
                    statusLine = "Not connected — retry"
                    state = ChatState.Offline
                }
            },
            onSync = { frame -> socket?.send(frame) },
            onWatch = { anilistId, episode -> openPartyEpisode(context, anilistId, episode) },
            onInvite = { sharePartyInvite(context, partyRoom?.name, roomId) },
            onBack = { inRoom = false },
            bottomInset = bottomInset,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KittySurfaces.page)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        SpacePageHeader(
            title = rooms.firstOrNull { it.id == roomId }?.name?.takeIf { it.isNotBlank() } ?: "AniFuse Community",
            subtitle = when {
                state == ChatState.Live -> buildString {
                    if (online.isNotEmpty()) append("${online.size} online · ")
                    append("${messages.size} messages")
                }
                state == ChatState.SignedOut -> "Sign in to join the room"
                else -> "Live room"
            },
            onBack = { inRoom = false },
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

        if (state == ChatState.Live && online.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ONLINE · ${online.size}",
                    color = palette.text,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(999.dp))
                        .spacePress { showOnline = true }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                )
                online.take(24).forEach { user ->
                    OnlineChip(user, onClick = if (accountApi != null) ({ cardUser = user.username }) else null)
                }
            }
        }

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
                    IconTextAction(
                        Icons.Outlined.Person,
                        modifier = Modifier
                            .padding(top = 18.dp)
                            .spacePress(onOpenAccount)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        tint = palette.accent,
                    ) {
                        Text(
                            "Open profile",
                            color = palette.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
                            reactions = reactions[msg.id].orEmpty(),
                            onSelect = { selectedMessage = msg },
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
                        IconTextAction(
                            Icons.Outlined.Refresh,
                            modifier = Modifier
                                .spacePress { retryTick++ }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            tint = palette.accent,
                        ) {
                            Text(
                                "Reconnect",
                                color = palette.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (typingUsers.isNotEmpty()) {
                    Text(
                        typingUsers.take(3).joinToString(", ") { "@$it" } + " typing…",
                        color = palette.muted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                    )
                }

                if (showOnline) {
                    OnlineMembersSheet(
                        users = online.map { it.username to it.avatarUrl },
                        onPick = if (accountApi != null) ({ name: String ->
                            showOnline = false
                            cardUser = name
                        }) else null,
                        onDismiss = { showOnline = false },
                    )
                }
                cardUser?.let { name ->
                    if (accountApi != null) {
                        UserCardSheet(
                            username = name,
                            accountApi = accountApi,
                            token = accountStore?.sessionToken,
                            onDismiss = { cardUser = null },
                            onModerate = if (isStaff(staffRole) && name != accountStore?.username) {
                                { uid ->
                                    cardUser = null
                                    modTarget = StaffTarget(uid, name)
                                }
                            } else {
                                null
                            },
                            onMention = if (accountStore?.signedIn == true) {
                                {
                                    val mention = "@$name "
                                    if (!draft.startsWith(mention)) draft = mention + draft
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
                modTarget?.let { mt ->
                    val modToken = accountStore?.sessionToken
                    if (accountApi != null && !modToken.isNullOrBlank()) {
                        StaffActionSheet(
                            target = mt,
                            accountApi = accountApi,
                            token = modToken,
                            onDismiss = { modTarget = null },
                            onHidden = { messages = messages.filterNot { it.id == mt.chatId } },
                        )
                    }
                }
                selectedMessage?.let { target ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .kittyGlassRail(shape = RoundedCornerShape(14.dp), elevation = 2.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Replying to @${target.username}",
                                color = palette.muted,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconTextAction(
                                Icons.Outlined.Close,
                                modifier = Modifier
                                    .spacePress { selectedMessage = null }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                tint = palette.faint,
                            ) {
                                Text(
                                    "Cancel",
                                    color = palette.faint,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            listOf("😂", "❤️", "🔥", "👏", "✨").forEach { emoji ->
                                Text(
                                    emoji,
                                    fontSize = 16.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .spacePress {
                                            sendReaction(target.id, emoji)
                                            selectedMessage = null
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                            IconTextAction(
                                Icons.AutoMirrored.Outlined.Reply,
                                modifier = Modifier
                                    .weight(1f)
                                    .spacePress {
                                        val mention = "@${target.username} "
                                        if (!draft.startsWith(mention)) draft = mention + draft
                                        selectedMessage = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                tint = palette.accent,
                            ) {
                                Text(
                                    "Reply",
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            if (target.body.isNotBlank()) {
                                IconTextAction(
                                    Icons.Outlined.ContentCopy,
                                    modifier = Modifier
                                        .spacePress {
                                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(target.body))
                                            statusLine = "Copied"
                                            selectedMessage = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    tint = palette.text,
                                ) {
                                    Text(
                                        "Copy",
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (accountApi != null && target.username.isNotBlank()) {
                                IconTextAction(
                                    Icons.Outlined.Person,
                                    modifier = Modifier
                                        .spacePress {
                                            cardUser = target.username
                                            selectedMessage = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    tint = palette.text,
                                ) {
                                    Text(
                                        "Profile",
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (isStaff(staffRole) && target.userId != accountStore?.userId && target.id > 0) {
                                IconTextAction(
                                    Icons.Outlined.Shield,
                                    modifier = Modifier
                                        .spacePress {
                                            modTarget = StaffTarget(target.userId, target.username, chatId = target.id)
                                            selectedMessage = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    tint = palette.text,
                                ) {
                                    Text(
                                        "Moderate",
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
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

                StandingNotice(
                    accountApi,
                    accountStore?.takeIf { it.signedIn }?.sessionToken,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp + bottomInset),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = {
                            if (it.length <= 500) {
                                draft = it
                                if (it.isNotEmpty()) notifyTyping()
                            }
                        },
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
                        IconTextAction(
                            Icons.Outlined.Gif,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .spacePress { gifOpen = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            tint = palette.muted,
                        ) {
                            Text(
                                "GIF",
                                color = palette.muted,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        IconTextAction(
                            Icons.AutoMirrored.Outlined.Send,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .spacePress { send() }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            tint = if (draft.isBlank()) palette.muted else palette.accent,
                        ) {
                            Text(
                                "Send",
                                color = if (draft.isBlank()) palette.muted else palette.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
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
                                    .height(92.dp)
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
private fun OnlineChip(user: OnlineUser, onClick: (() -> Unit)? = null) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
            .then(if (onClick != null) Modifier.spacePress(onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatAvatar(user.username, user.avatarUrl, size = 20.dp)
        Spacer(Modifier.width(5.dp))
        Text(
            "@${user.username}",
            color = palette.text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChatMessageRow(
    msg: ChatMessageDto,
    own: Boolean,
    reactions: Map<String, Int> = emptyMap(),
    onSelect: () -> Unit = {},
) {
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
                .spacePress(onSelect)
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
                    modifier = Modifier.weight(1f, fill = false),
                )
                RoleTags(msg.authorLevel, msg.authorRole, modifier = Modifier.padding(start = 6.dp))
                Spacer(Modifier.weight(1f))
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
                        .heightIn(min = 64.dp, max = 180.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
            if (reactions.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    reactions.entries.take(5).forEach { (emoji, count) ->
                        Text(
                            "$emoji $count",
                            color = palette.muted,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.text.copy(alpha = 0.07f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        if (own) {
            Spacer(Modifier.width(8.dp))
            ChatAvatar(name, msg.avatarUrl)
        }
    }
}

@Composable
private fun ChatAvatar(name: String, avatarUrl: String, size: Dp = 30.dp) {
    val palette = LocalKittyPalette.current
    val color = remember(name) {
        val colors = listOf(
            Color(0xFF1C1C1C), Color(0xFF292929), Color(0xFF151515),
            Color(0xFF292929), Color(0xFF1C1C1C), Color(0xFF151515),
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
            modifier = Modifier.size(size).clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier.size(size).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.take(1).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.4f).sp,
            )
        }
    }
}

private fun chatClock(raw: String): String {
    val t = raw.substringAfter('T', "")
    if (t.length >= 5) return t.take(5)
    return raw.takeLast(5)
}

/**
 * Landing rows from `/v1/rooms`. The connected room uses what the live
 * socket just saw (newest message, online count); every other room shows
 * the backend's numbers. Without a room list (offline, old server) the one
 * global room is built from the socket alone, as before.
 */
internal fun roomSummaries(
    rooms: List<RoomDto>,
    connectedRoomId: String,
    connectedLast: ChatMessageDto?,
    connectedOnline: Int?,
    connectedLive: Boolean,
): List<RoomSummary> {
    fun lastText(m: ChatMessageDto) = m.body.ifBlank { if (m.gifUrl.isNotBlank()) "GIF" else "" }.takeIf { it.isNotBlank() }
    if (rooms.isEmpty()) {
        return listOf(
            RoomSummary(
                id = GLOBAL_ROOM_ID,
                name = "AniFuse Community",
                lastAuthor = connectedLast?.username?.takeIf { it.isNotBlank() },
                lastMessage = connectedLast?.let(::lastText),
                lastTime = connectedLast?.createdAt?.let { chatClock(it) },
                online = connectedOnline,
                live = connectedLive,
                joined = true,
            ),
        )
    }
    return rooms.map { r ->
        val connected = r.id == connectedRoomId
        val socketLast = if (connected) connectedLast else null
        RoomSummary(
            id = r.id,
            name = r.name.ifBlank { if (r.id == GLOBAL_ROOM_ID) "AniFuse Community" else "Room" },
            lastAuthor = socketLast?.username?.takeIf { it.isNotBlank() } ?: r.lastAuthor,
            lastMessage = socketLast?.let(::lastText) ?: r.lastBody,
            lastTime = (socketLast?.createdAt ?: r.lastAt)?.let { chatClock(it) },
            online = if (connected) connectedOnline else r.online.takeIf { it > 0 },
            live = connected && connectedLive,
            artworkUrl = r.coverUrl.takeIf { it.isNotBlank() },
            unread = r.unread?.toInt()?.takeIf { !connected },
            joined = r.joined || r.id == GLOBAL_ROOM_ID,
        )
    }
}
