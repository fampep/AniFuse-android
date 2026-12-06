// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import site.anikitty.app.data.account.AccountStats
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.ChatMessageDto
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import java.util.concurrent.TimeUnit
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/** Live metrics strip — same pulse as anikitty.moe community block. */
@Composable
internal fun AccountPulseCard(
    accountApi: AccountApi,
    accountSync: AccountSync?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    var stats by remember { mutableStateOf<AccountStats?>(null) }
    LaunchedEffect(Unit) {
        stats = runCatchingCancellable { accountApi.stats() }.getOrNull()
    }
    val syncAge = accountSync?.lastSyncLabel
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 10.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "LIVE PULSE",
            color = palette.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Metric("Accounts", stats?.totalUsers?.toString() ?: "—")
            Metric("Installs", stats?.totalInstalls?.toString() ?: "—")
            Metric("Downloads", stats?.totalDownloads?.toString() ?: "—")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Metric("Active 24h", stats?.activeUsers24h?.toString() ?: "—")
            Metric("Active installs", stats?.activeInstalls24h?.toString() ?: "—")
        }
        if (!syncAge.isNullOrBlank()) {
            Text(syncAge, color = palette.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    val palette = LocalKittyPalette.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, color = palette.text, fontWeight = FontWeight.Black, fontSize = 20.sp)
        Text(label, color = palette.muted, fontSize = 11.sp, letterSpacing = 0.4.sp)
    }
}

/** Compact profile card that opens the full live-room page. */
@Composable
internal fun LiveChatEntry(
    accountStore: AccountStore,
    accountApi: AccountApi,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    var last by remember { mutableStateOf<ChatMessageDto?>(null) }
    LaunchedEffect(Unit) {
        last = runCatchingCancellable { accountApi.chatHistory().lastOrNull() }.getOrNull()
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 10.dp)
            .spacePress(onOpen)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "COMMUNITY",
                color = palette.muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Text(
                "Live chat",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
            Text(
                last?.let { "@${it.username}: ${it.body}" } ?: "Join the live room.",
                color = palette.muted,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            if (accountStore.signedIn) "Open" else "Sign in",
            color = palette.accent,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
    }
}

/** In-app live chat — same WS room as the website. */
@Composable
internal fun LiveChatPanel(
    accountStore: AccountStore,
    accountApi: AccountApi,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var socket by remember { mutableStateOf<WebSocket?>(null) }
    var open by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val client = remember {
        OkHttpClient.Builder()
            .pingInterval(45, TimeUnit.SECONDS)
            .build()
    }

    LaunchedEffect(Unit) {
        messages = runCatchingCancellable { accountApi.chatHistory() }.getOrElse { emptyList() }
    }

    DisposableEffect(accountStore.sessionToken) {
        val token = accountStore.sessionToken
        if (token.isNullOrBlank()) {
            status = "Sign in to chat"
            onDispose { }
        } else {
            val wsUrl = ACCOUNT_API_ORIGIN.replace("https://", "wss://").replace("http://", "ws://") +
                "/v1/chat/ws?token=${java.net.URLEncoder.encode(token, Charsets.UTF_8.name())}"
            val req = Request.Builder().url(wsUrl).build()
            val ws = client.newWebSocket(
                req,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        scope.launch { status = "Live" }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val msg = runCatching {
                            val o = JSONObject(text)
                            ChatMessageDto(
                                id = o.optLong("id"),
                                userId = o.optLong("user_id"),
                                username = o.optString("username"),
                                body = o.optString("body"),
                                createdAt = o.optString("created_at"),
                            )
                        }.getOrNull() ?: return
                        scope.launch {
                            messages = messages + msg
                            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        scope.launch { status = userFailure(t, "Disconnected") }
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 12.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .spacePress { open = !open },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "LIVE CHAT",
                color = palette.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(status.orEmpty(), color = palette.muted, fontSize = 11.sp)
                Text(
                    if (open) "Close" else "Open",
                    color = palette.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        if (!open) {
            Text(
                messages.lastOrNull()?.let { "@${it.username}: ${it.body}" }
                    ?: "Tap to open the live room.",
                color = palette.muted,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        if (open) {
            LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages.distinctBy { it.id }, key = { it.id }) { msg ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .kittyGlassRail(shape = RoundedCornerShape(12.dp), elevation = 0.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "@${msg.username}",
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                        RoleTags(msg.authorLevel, msg.authorRole, modifier = Modifier.padding(start = 6.dp))
                    }
                    Text(msg.body, color = palette.text.copy(alpha = 0.9f), fontSize = 13.sp)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 500) draft = it },
                enabled = accountStore.signedIn,
                textStyle = TextStyle(color = palette.text, fontSize = 14.sp),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .weight(1f)
                    .kittyGlassRail(shape = RoundedCornerShape(12.dp), elevation = 0.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text("Say something…", color = palette.muted, fontSize = 14.sp)
                    }
                    inner()
                },
            )
            IconTextAction(
                Icons.AutoMirrored.Outlined.Send,
                modifier = Modifier
                    .spacePress {
                        val body = draft.trim()
                        if (body.isEmpty()) return@spacePress
                        val ok = socket?.send(JSONObject().put("body", body).toString()) == true
                        if (ok) draft = ""
                        else status = "Not connected"
                    }
                    .padding(vertical = 8.dp),
                tint = palette.text,
            ) {
                Text(
                    "Send",
                    color = palette.text,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        }
    }
}
