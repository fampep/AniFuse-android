// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.data.pair.DiscoveredTv
import site.anikitty.app.data.pair.PhoneRemoteGate
import site.anikitty.app.data.pair.RemoteCommand
import site.anikitty.app.data.pair.RemoteNow
import site.anikitty.app.data.pair.discoverTvs
import site.anikitty.app.data.pair.postRemoteCommand
import site.anikitty.app.data.pair.postRemoteNow
import site.anikitty.app.data.pair.postRemotePlay
import site.anikitty.app.data.pair.remoteClock
import site.anikitty.app.data.pair.thisDeviceName

/**
 * Phone remote for an AniFuse TV on the same Wi-Fi. Finds the TV app, shows
 * what it is playing, and can send the episode open on this phone.
 */
@Composable
fun PhoneTvRemote(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val phoneName = remember(context) { thisDeviceName(context) }
    var tvs by remember { mutableStateOf<List<DiscoveredTv>>(emptyList()) }
    var selected by remember { mutableStateOf<DiscoveredTv?>(null) }
    var now by remember { mutableStateOf<RemoteNow?>(null) }
    var note by remember { mutableStateOf("Looking for the TV app…") }
    var busy by remember { mutableStateOf(false) }
    BackHandler(onBack = onDismiss)

    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) { discoverTvs(context) }
        tvs = found
        selected = found.singleOrNull() ?: found.firstOrNull()
        note = when {
            found.isEmpty() -> "Open AniFuse on the TV. Same Wi-Fi."
            found.size > 1 -> "Pick a TV."
            else -> found.first().name
        }
    }
    val tv = selected
    LaunchedEffect(tv?.host, tv?.port) {
        val target = tv ?: return@LaunchedEffect
        while (isActive) {
            val reply = withContext(Dispatchers.IO) { postRemoteNow(target.host, target.port) }
            if (reply.ok) {
                now = reply.now
                if (reply.now == null) note = "${target.name} · nothing playing"
            } else if (now == null) {
                note = reply.error ?: "Could not reach ${target.name}"
            }
            delay(2000)
        }
    }

    fun send(action: String, deltaMs: Long = 0L) {
        val target = selected ?: return
        if (busy) return
        busy = true
        scope.launch {
            val reply = withContext(Dispatchers.IO) {
                postRemoteCommand(target.host, target.port, RemoteCommand(action, deltaMs, phoneName))
            }
            busy = false
            if (reply.ok) {
                now = reply.now ?: now
                note = target.name
            } else {
                note = reply.error ?: "The TV did not take that"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "TV remote",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                note,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (tvs.size > 1) {
                Spacer(Modifier.height(12.dp))
                tvs.forEach { item ->
                    RemoteKey(
                        label = item.name,
                        filled = item == selected,
                        onClick = { selected = item },
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            val playing = now
            Text(
                playing?.title ?: "Nothing playing",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (playing != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "EP ${playing.episode} · ${remoteClock(playing.positionMs)} / ${remoteClock(playing.durationMs)}",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            RemoteKey(
                label = if (playing?.playing == true) "Pause" else "Play",
                icon = if (playing?.playing == true) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                filled = true,
                onClick = { send("toggle") },
                modifier = Modifier.fillMaxWidth(0.72f),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RemoteKey(label = "−10s", onClick = { send("seekBy", -10_000L) }, modifier = Modifier.weight(1f))
                RemoteKey(label = "+10s", onClick = { send("seekBy", 10_000L) }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RemoteKey(
                    label = "Previous",
                    icon = Icons.Outlined.SkipPrevious,
                    onClick = { send("previous") },
                    modifier = Modifier.weight(1f),
                )
                RemoteKey(
                    label = "Next",
                    icon = Icons.Outlined.SkipNext,
                    onClick = { send("next") },
                    modifier = Modifier.weight(1f),
                )
            }
            val local = PhoneRemoteGate.local
            if (local != null && local.anilistId > 0) {
                Spacer(Modifier.height(18.dp))
                RemoteKey(
                    label = "Play this on TV",
                    filled = true,
                    onClick = {
                        val target = selected ?: return@RemoteKey
                        scope.launch {
                            note = "Sending ${local.title.ifBlank { "this episode" }}…"
                            val reply = withContext(Dispatchers.IO) {
                                postRemotePlay(
                                    target.host,
                                    target.port,
                                    local.copy(deviceName = phoneName),
                                )
                            }
                            note = if (reply.ok) "Playing on ${target.name}" else reply.error ?: "Could not start it"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(18.dp))
            RemoteKey(label = "Close", onClick = onDismiss, modifier = Modifier.fillMaxWidth(0.5f))
        }
    }
}

@Composable
private fun RemoteKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .height(52.dp)
            .spacePress(onClick)
            .then(
                if (filled) {
                    Modifier.background(Color.White, shape)
                } else {
                    Modifier.border(1.dp, Color.White, shape)
                },
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (filled) Color.Black else Color.White)
            Spacer(Modifier.padding(4.dp))
        }
        Text(
            label,
            color = if (filled) Color.Black else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
