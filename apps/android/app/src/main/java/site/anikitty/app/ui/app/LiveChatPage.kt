// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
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
import site.anikitty.app.data.account.GLOBAL_ROOM_ID
import site.anikitty.app.data.account.GifDto
import site.anikitty.app.data.account.PartySync
import site.anikitty.app.data.account.PinnedMessageDto
import site.anikitty.app.data.account.RoomDto
import site.anikitty.app.data.account.RoomMember
import site.anikitty.app.data.account.SharedWatch
import site.anikitty.app.data.account.asReply
import site.anikitty.app.data.account.chatSendFrame
import site.anikitty.app.data.account.groupChat
import site.anikitty.app.data.account.parseChatMessage
import site.anikitty.app.data.account.parsePinned
import site.anikitty.app.data.account.parsePresence
import site.anikitty.app.data.account.parseSlowModeRefusal
import site.anikitty.app.data.account.presenceFrame
import site.anikitty.app.data.account.roomSocketUrl
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import java.util.concurrent.TimeUnit
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

private enum class ChatState { SignedOut, Connecting, Live, Offline }

private const val ROOM_PREFS = "anifuse_rooms"
private const val PREF_SHARE_WATCHING = "share_watching"

private fun Context.roomPrefs() = getSharedPreferences(ROOM_PREFS, Context.MODE_PRIVATE)

/**
 * Rooms: the lobby (a tab) and, once a room is open, the live chat — grouped
 * messages with role and level tags, quoted replies, reactions, a pinned bar,
 * slow mode, typing and an icon composer. Watch parties use the same chat with
 * the watch-together card on top. Pins, slow mode and the seasonal list only
 * show when the server supports them.
 *
 * [nowWatching] is offered to the room only when the person turns on
 * "Share what I'm watching" in the people sheet.
 */
@Composable
internal fun LiveChatPage(
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    bottomInset: Dp = 0.dp,
    asTab: Boolean = false,
    nowWatching: SharedWatch? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var state by remember {
        mutableStateOf(if (accountStore?.signedIn == true) ChatState.Connecting else ChatState.SignedOut)
    }
    var statusLine by remember {
        mutableStateOf(if (accountStore?.signedIn == true) "Connecting…" else "Sign in to join the room")
    }
    var retryTick by remember { mutableIntStateOf(0) }
    var socket by remember { mutableStateOf<WebSocket?>(null) }
    var gifOpen by remember { mutableStateOf(false) }
    var gifs by remember { mutableStateOf<List<GifDto>>(emptyList()) }
    var members by remember { mutableStateOf<List<RoomMember>>(emptyList()) }
    var typingUsers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reactions by remember { mutableStateOf<Map<Long, Map<String, Int>>>(emptyMap()) }
    var actionTarget by remember { mutableStateOf<ChatMessageDto?>(null) }
    var modTarget by remember { mutableStateOf<StaffTarget?>(null) }
    var cardUser by remember { mutableStateOf<String?>(null) }
    var showMembers by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showEmoji by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<ChatReplyDto?>(null) }
    var lastSent by remember { mutableStateOf("") }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val staffRole = rememberLevel()?.staffRole
    val staff = isStaff(staffRole)
    var typingJob by remember { mutableStateOf<Job?>(null) }
    // Which backend room the socket and history follow ("global" = the
    // original community room the legacy endpoints serve).
    var roomId by rememberSaveable { mutableStateOf(GLOBAL_ROOM_ID) }
    var inRoom by rememberSaveable { mutableStateOf(false) }
    var rooms by remember { mutableStateOf<List<RoomDto>>(emptyList()) }
    // The open room as the server describes it (pin, slow mode, party info).
    var currentRoom by remember { mutableStateOf<RoomDto?>(null) }
    var pinned by remember { mutableStateOf<PinnedMessageDto?>(null) }
    var slowMode by remember { mutableIntStateOf(0) }
    var roomTools by remember { mutableStateOf(false) }
    var slowUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var partySync by remember { mutableStateOf<PartySync?>(null) }
    var partyDialog by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(context.roomPrefs().getBoolean(PREF_SHARE_WATCHING, false)) }
    // Null until loaded, and stays null when the server has no seasonal list.
    var seasonal by remember { mutableStateOf<List<RoomDto>?>(null) }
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
        replyTo = null
        slowUntil = 0L
        val listed = rooms.firstOrNull { it.id == roomId }
        currentRoom = listed
        pinned = listed?.pinned
        slowMode = listed?.slowModeSeconds ?: 0
        roomTools = listed?.roomTools ?: false
        reactions = emptyMap()
        typingUsers = emptySet()
        messages = runCatchingCancellable { accountApi.chatHistory(roomId) }.getOrElse { emptyList() }
        val fetched = runCatchingCancellable { accountApi.getRoom(accountStore?.sessionToken, roomId) }.getOrNull()
        if (fetched != null) {
            currentRoom = fetched
            pinned = fetched.pinned
            slowMode = fetched.slowModeSeconds
            roomTools = fetched.roomTools
        }
    }

    // Room list with per-account unread counts; refreshed whenever the
    // lobby shows again so badges drop after reading.
    LaunchedEffect(accountApi, accountStore?.sessionToken, retryTick, inRoom) {
        if (accountApi == null || inRoom) return@LaunchedEffect
        rooms = runCatchingCancellable { accountApi.listRooms(accountStore?.sessionToken) }.getOrElse { rooms }
    }

    // This season's title rooms. Any failure (old server) hides the chip.
    val appContext = context.applicationContext
    LaunchedEffect(accountApi, retryTick) {
        if (accountApi == null) return@LaunchedEffect
        val ids = withContext(Dispatchers.IO) {
            runCatching {
                HomeShelfMemory.hydrate(appContext.filesDir)
                HomeShelfMemory.seasonal.map { it.id }
            }.getOrDefault(emptyList())
        }
        seasonal = runCatchingCancellable { accountApi.seasonalRooms(accountStore?.sessionToken, ids) }.getOrNull()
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
                                val parsed = PartySync.parse(root, System.currentTimeMillis()) ?: return
                                scope.launch { partySync = parsed }
                            }
                            "presence" -> {
                                val users = parsePresence(root)
                                scope.launch { members = users }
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
                            // A moderator pinned or unpinned a message.
                            "pin" -> {
                                val p = parsePinned(root.optJSONObject("pinned"))
                                scope.launch {
                                    pinned = p
                                    roomTools = true
                                }
                            }
                            "slow_mode" -> {
                                val seconds = root.optInt("seconds").coerceAtLeast(0)
                                scope.launch {
                                    slowMode = seconds
                                    roomTools = true
                                    if (seconds == 0) slowUntil = 0L
                                }
                            }
                            "" -> {
                                val msg = runCatching { parseChatMessage(root) }.getOrNull() ?: return
                                val named = if (msg.username.isBlank()) msg.copy(username = "guest") else msg
                                scope.launch {
                                    messages = (messages + named).distinctBy {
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
                                scope.launch {
                                    messages = messages.filterNot { it.id == id }
                                    if (pinned?.id == id) pinned = null
                                }
                            }
                            // The server refused our message (slow mode, timeout or ban): say why.
                            "error" -> {
                                val refusal = parseSlowModeRefusal(root)
                                val why = root.optString("error").take(160)
                                scope.launch {
                                    if (refusal != null) {
                                        slowUntil = System.currentTimeMillis() + refusal.retryAfter * 1000L
                                        if (refusal.seconds > 0) slowMode = refusal.seconds
                                        roomTools = true
                                        if (draft.isBlank()) draft = lastSent
                                    }
                                    if (why.isNotBlank()) statusLine = why
                                }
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

    // One clock for the slow mode countdown and the party position.
    val ticking = slowUntil > now || partySync?.playing == true
    LaunchedEffect(ticking, slowUntil, partySync) {
        now = System.currentTimeMillis()
        while (slowUntil > now || partySync?.playing == true) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }
    val waitLeft = if (staff) 0 else ((slowUntil - now + 999L) / 1000L).toInt().coerceAtLeast(0)

    val isParty = roomId.startsWith("party-")
    val partyEpisode = partySync?.episode?.takeIf { it > 0 } ?: currentRoom?.partyEpisode ?: 1
    val partyPosition = partySync?.positionAt(now) ?: 0L
    val myUserId = accountStore?.userId?.takeIf { it > 0 }
    val isHost = currentRoom?.hostId != null && currentRoom?.hostId == myUserId

    // Opt-in presence: what this person is watching (the party when in one).
    val shared: SharedWatch? = when {
        !sharing -> null
        isParty && currentRoom != null -> SharedWatch(
            title = currentRoom?.partyTitle().orEmpty().ifBlank { "Watch party" },
            anilistId = currentRoom?.partyAnilistId ?: 0L,
            episode = partyEpisode,
            positionMs = partyPosition / 30_000L * 30_000L,
        )
        else -> nowWatching
    }
    LaunchedEffect(state, sharing, shared, roomId) {
        if (state != ChatState.Live) return@LaunchedEffect
        val live = socket ?: return@LaunchedEffect
        if (sharing && shared != null) {
            live.send(presenceFrame(shared))
        } else if (!sharing) {
            live.send(presenceFrame(null))
        }
    }

    LaunchedEffect(messages.size, inRoom) {
        if (inRoom && messages.isNotEmpty()) {
            listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
        }
    }

    LaunchedEffect(gifOpen) {
        if (!gifOpen || gifs.isNotEmpty()) return@LaunchedEffect
        gifs = runCatchingCancellable { accountApi?.searchGifs("").orEmpty() }.getOrDefault(emptyList())
    }

    fun send() {
        val body = draft.trim()
        if (body.isEmpty() || waitLeft > 0) return
        val frame = chatSendFrame(body, replyTo, mentionFallback = !roomTools)
        if (socket?.send(frame) == true) {
            lastSent = body
            draft = ""
            replyTo = null
            showEmoji = false
            typingJob?.cancel()
            socket?.send(JSONObject().put("type", "typing").put("typing", false).toString())
            if (slowMode > 0 && !staff) slowUntil = System.currentTimeMillis() + slowMode * 1000L
        } else {
            statusLine = "Not connected — retry"
            state = ChatState.Offline
        }
    }

    fun sendGif(url: String) {
        if (url.isBlank() || waitLeft > 0) return
        if (socket?.send(JSONObject().put("gif_url", url).toString()) == true) {
            gifOpen = false
            if (slowMode > 0 && !staff) slowUntil = System.currentTimeMillis() + slowMode * 1000L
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

    fun setSharing(on: Boolean) {
        sharing = on
        context.roomPrefs().edit().putBoolean(PREF_SHARE_WATCHING, on).apply()
    }

    fun staffCall(label: String, block: suspend (token: String) -> Unit) {
        val token = accountStore?.sessionToken
        if (accountApi == null || token.isNullOrBlank()) return
        scope.launch {
            runCatching { block(token) }
                .onSuccess { statusLine = label }
                .onFailure { statusLine = it.message?.take(120) ?: "That didn't work" }
        }
    }

    // ---- Lobby ----
    var roomQuery by rememberSaveable { mutableStateOf("") }
    var roomTab by remember { mutableStateOf(RoomsTab.Yours) }
    var roomArt by remember { mutableStateOf<String?>(null) }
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
        val liveOnline = members.size.takeIf { state == ChatState.Live && it > 0 }
        val summaries = roomSummaries(
            rooms = rooms,
            connectedRoomId = roomId,
            connectedLast = last,
            connectedOnline = liveOnline,
            connectedLive = state == ChatState.Live,
        )
        val seasonSummaries = seasonal?.let { list ->
            if (list.isEmpty()) emptyList() else roomSummaries(list, roomId, null, null, false)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KittyMono.Black)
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
                onBack = if (asTab) null else onBack,
                onOpenRoom = { picked ->
                    roomId = picked.id
                    inRoom = true
                    val token = accountStore?.sessionToken
                    if (accountApi != null && !token.isNullOrBlank()) {
                        scope.launch { runCatchingCancellable { accountApi.markRoomRead(token, picked.id) } }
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
                seasonal = seasonSummaries,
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
                            runCatchingCancellable { accountApi.createParty(token, anilistId.toLong(), episode, title, cover) }
                                .onSuccess { created ->
                                    partyDialog = null
                                    rooms = listOf(created) + rooms
                                    roomId = created.id
                                    inRoom = true
                                }
                                .onFailure { statusLine = userFailure(it, "Couldn't start the party") }
                        }
                    }
                },
            )
            "join" -> JoinPartyDialog(
                onDismiss = { partyDialog = null },
                onJoin = { id, onError ->
                    if (accountApi != null) {
                        scope.launch {
                            runCatchingCancellable { accountApi.getRoom(accountStore?.sessionToken, id) }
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

    // ---- Room ----
    val roomName = currentRoom?.name?.takeIf { it.isNotBlank() }
        ?: rooms.firstOrNull { it.id == roomId }?.name?.takeIf { it.isNotBlank() }
        ?: if (isParty) "Watch party" else "AniFuse Community"
    val kindLabel = when {
        isParty -> "Watch party"
        roomId == GLOBAL_ROOM_ID -> "Community"
        else -> "Title room"
    }
    val link = when (state) {
        ChatState.Live -> RoomLink.Live
        ChatState.Connecting -> RoomLink.Connecting
        ChatState.Offline -> RoomLink.Offline
        ChatState.SignedOut -> RoomLink.SignedOut
    }
    val myName = accountStore?.username
    val rows = remember(messages) { groupChat(messages) }
    val today = remember { java.time.LocalDate.now() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets(bottom = bottomInset))),
    ) {
        RoomChatHeader(
            title = roomName,
            subtitle = when (state) {
                ChatState.Live -> if (members.isNotEmpty()) "$kindLabel · ${members.size} online" else kindLabel
                ChatState.SignedOut -> "Sign in to chat"
                else -> statusLine
            },
            link = link,
            members = members,
            onlineCount = members.size,
            onBack = { inRoom = false },
            onLink = {
                when (state) {
                    ChatState.Offline -> retryTick++
                    ChatState.SignedOut -> onOpenAccount()
                    else -> Unit
                }
            },
            onMembers = { showMembers = true },
            onMore = { showMenu = true },
        )
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isParty) {
                WatchTogetherBanner(
                    room = currentRoom,
                    sync = partySync,
                    positionMs = partyPosition,
                    durationMs = null,
                    here = members.size,
                    isHost = isHost,
                    live = state == ChatState.Live,
                    onSync = { frame -> socket?.send(frame) },
                    onWatch = { anilistId, episode -> openPartyEpisode(context, anilistId, episode) },
                    onInvite = { sharePartyInvite(context, currentRoom?.name, roomId) },
                    onMembers = { showMembers = true },
                )
            }
            if (roomTools) {
                pinned?.let { p ->
                    PinnedBar(
                        pinned = p,
                        onOpen = {
                            val idx = rows.indexOfFirst { it.message.id == p.id }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        },
                        onUnpin = if (staff) {
                            { staffCall("Unpinned") { t -> accountApi?.unpinMessage(t, roomId); pinned = null } }
                        } else {
                            null
                        },
                    )
                }
                if (slowMode > 0) SlowModeBanner(slowMode, waitLeft)
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (rows.isEmpty()) {
                item("empty") {
                    Text(
                        if (state == ChatState.SignedOut) "Sign in to read and join the room." else "No messages yet. Say hi.",
                        style = KittyType.body,
                        color = KittyMono.Silver,
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            itemsIndexed(rows, key = { i, r -> if (r.message.id > 0) "m${r.message.id}" else "t$i" }) { i, row ->
                val label = roomDayLabel(row.message.createdAt, rows.getOrNull(i - 1)?.message?.createdAt, today)
                Column {
                    if (label != null) RoomDayLabel(label)
                    RoomMessageRow(
                        row = if (label != null) row.copy(continued = false) else row,
                        own = myUserId != null && row.message.userId == myUserId,
                        reactions = reactions[row.message.id].orEmpty(),
                        onActions = { actionTarget = row.message },
                        onAuthor = { if (accountApi != null) cardUser = row.message.username },
                        onReact = { e -> sendReaction(row.message.id, e) },
                    )
                }
            }
        }
        TypingLine(typingUsers)
        StandingNotice(
            accountApi,
            accountStore?.takeIf { it.signedIn }?.sessionToken,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        if (state == ChatState.SignedOut) {
            MonoWhitePill(
                "Sign in to chat",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                icon = Icons.AutoMirrored.Outlined.Login,
                onClick = onOpenAccount,
            )
        } else {
            if (showEmoji) {
                RoomEmojiRow { e ->
                    draft = (draft + e).take(500)
                    notifyTyping()
                }
            }
            RoomComposer(
                draft = draft,
                onDraft = {
                    draft = it
                    if (it.isNotBlank()) notifyTyping()
                },
                replyTo = replyTo,
                onCancelReply = { replyTo = null },
                enabled = state == ChatState.Live,
                waitLeft = waitLeft,
                placeholder = if (state == ChatState.Live) "Message the room…" else statusLine,
                onMood = { showEmoji = !showEmoji },
                onGif = { gifOpen = true },
                onSend = ::send,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
        }
    }

    // ---- Sheets ----
    actionTarget?.let { msg ->
        val own = myUserId != null && msg.userId == myUserId
        MessageActionsSheet(
            message = msg,
            own = own,
            canReply = state == ChatState.Live,
            staff = staff,
            canPin = staff && roomTools,
            isPinned = pinned?.id == msg.id,
            onReact = { e ->
                sendReaction(msg.id, e)
                actionTarget = null
            },
            onReply = {
                replyTo = msg.asReply()
                actionTarget = null
            },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.body))
                actionTarget = null
            },
            onMention = if (accountStore?.signedIn == true) {
                {
                    val mention = "@${msg.username} "
                    if (!draft.startsWith(mention)) draft = mention + draft
                    actionTarget = null
                }
            } else {
                null
            },
            onProfile = {
                actionTarget = null
                if (accountApi != null) cardUser = msg.username
            },
            onStaff = { action ->
                actionTarget = null
                when (action) {
                    StaffMessageAction.Pin -> staffCall("Pinned") { t ->
                        val p = accountApi?.pinMessage(t, roomId, msg.id)
                        pinned = p ?: PinnedMessageDto(msg.id, msg.username, msg.body, msg.gifUrl.isNotBlank(), myName)
                    }
                    StaffMessageAction.Unpin -> staffCall("Unpinned") { t ->
                        accountApi?.unpinMessage(t, roomId)
                        pinned = null
                    }
                    StaffMessageAction.Hide,
                    StaffMessageAction.Timeout,
                    StaffMessageAction.Warn,
                    StaffMessageAction.Ban,
                    -> modTarget = StaffTarget(msg.userId, msg.username, chatId = msg.id)
                }
            },
            onDismiss = { actionTarget = null },
        )
    }
    if (showMembers) {
        RoomMembersSheet(
            members = members,
            myName = myName,
            sharing = sharing,
            canShare = state != ChatState.SignedOut,
            onShare = ::setSharing,
            onPick = { m ->
                showMembers = false
                if (accountApi != null) cardUser = m.username
            },
            onDismiss = { showMembers = false },
        )
    }
    if (showMenu) {
        RoomMenuSheet(
            roomName = roomName,
            slowModeSeconds = slowMode,
            canSlowMode = staff && roomTools,
            onSlowMode = { s ->
                showMenu = false
                staffCall(if (s == 0) "Slow mode off" else "Slow mode on") { t ->
                    accountApi?.setSlowMode(t, roomId, s)
                    slowMode = s
                }
            },
            onMembers = {
                showMenu = false
                showMembers = true
            },
            onInvite = if (isParty) {
                {
                    showMenu = false
                    sharePartyInvite(context, currentRoom?.name, roomId)
                }
            } else {
                null
            },
            onDismiss = { showMenu = false },
        )
    }
    cardUser?.let { name ->
        if (accountApi != null) {
            UserCardSheet(
                username = name,
                accountApi = accountApi,
                token = accountStore?.sessionToken,
                onDismiss = { cardUser = null },
                onModerate = if (staff && name != myName) {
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
                onHidden = {
                    messages = messages.filterNot { it.id == mt.chatId }
                    if (pinned?.id == mt.chatId) pinned = null
                },
            )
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
                                contentDescription = null,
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

/** "TODAY", "YESTERDAY" or "3 DEC" when the day changes between two messages. */
internal fun roomDayLabel(raw: String, previous: String?, today: java.time.LocalDate): String? {
    fun day(s: String?): java.time.LocalDate? = s?.let {
        runCatching {
            java.time.OffsetDateTime.parse(it).atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDate()
        }.getOrNull()
    }
    val d = day(raw) ?: return null
    if (previous != null && day(previous) == d) return null
    return when (d) {
        today -> "TODAY"
        today.minusDays(1) -> "YESTERDAY"
        else -> "${d.dayOfMonth} ${d.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH).uppercase()}"
    }
}

private fun chatClock(raw: String): String = roomClock(raw)

/** What a history entry offers the room when the person opts in to sharing. */
internal fun site.anikitty.app.data.local.WatchHistoryEntity.toSharedWatch(): SharedWatch? =
    title.trim().takeIf { it.isNotEmpty() }?.let {
        SharedWatch(
            title = it,
            anilistId = anilistId.toLong().coerceAtLeast(0L),
            episode = episode.coerceAtLeast(0),
            positionMs = positionMs.coerceAtLeast(0L),
        )
    }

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
            partyEpisode = r.partyEpisode.takeIf { r.isParty },
        )
    }
}
