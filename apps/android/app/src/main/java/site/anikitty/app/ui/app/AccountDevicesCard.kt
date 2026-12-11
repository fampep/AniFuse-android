// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import site.anikitty.app.ui.components.ButtonLeadingIcon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountSessionDto
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/**
 * Devices & sessions: every phone/TV signed into the AniFuse account, with the
 * IP and client it last used. Any row can be revoked; one tap signs every other
 * device out. The account API only returns rows owned by the current user.
 */
@Composable
internal fun AccountDevicesCard(
    accountStore: AccountStore,
    accountApi: AccountApi,
    accountSync: AccountSync,
    onSignedOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<AccountSessionDto>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val signedIn = accountStore.signedIn

    LaunchedEffect(signedIn, tick) {
        if (!signedIn) {
            sessions = emptyList()
            return@LaunchedEffect
        }
        val token = accountStore.sessionToken ?: return@LaunchedEffect
        loading = true
        runCatchingCancellable { accountApi.listSessions(token) }
            .onSuccess {
                sessions = it
                note = null
            }
            .onFailure { note = userFailure(it, "Could not load devices") }
        loading = false
    }

    fun signOutThisDevice() {
        if (busy) return
        val token = accountStore.sessionToken ?: return
        val currentId = sessions.firstOrNull { it.current }?.id
        busy = true
        scope.launch {
            if (currentId != null) {
                runCatchingCancellable { accountApi.revokeSession(token, currentId) }
            }
            accountSync.clearProfile()
            accountStore.clear()
            onSignedOut()
            busy = false
        }
    }

    fun revoke(session: AccountSessionDto) {
        if (busy) return
        val token = accountStore.sessionToken ?: return
        busy = true
        scope.launch {
            val result = runCatchingCancellable { accountApi.revokeSession(token, session.id) }
            if (result.isSuccess) {
                if (session.current || result.getOrDefault(false)) {
                    accountSync.clearProfile()
                    accountStore.clear()
                    onSignedOut()
                } else {
                    note = "Signed out that device."
                    tick++
                }
            } else {
                note = result.exceptionOrNull()?.message ?: "Could not sign that device out"
            }
            busy = false
        }
    }

    fun revokeOthers() {
        if (busy) return
        val token = accountStore.sessionToken ?: return
        busy = true
        scope.launch {
            val result = runCatchingCancellable { accountApi.revokeOtherSessions(token) }
            if (result.isSuccess) {
                val n = result.getOrDefault(0L)
                note = if (n == 0L) "This phone was the only one signed in." else "Signed out $n other device${if (n == 1L) "" else "s"}."
                tick++
            } else {
                note = result.exceptionOrNull()?.message ?: "Could not sign other devices out"
            }
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpaceLabel("SIGNED-IN DEVICES")
        Text(
            "Every place this AniFuse account is signed in. The IP is the last address the account API saw.",
            style = KittyType.caption,
            color = KittyMono.Silver,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        if (!signedIn) {
            SpaceCard {
                Text(
                    "Sign in to see and remove devices.",
                    style = KittyType.bodySmall,
                    color = KittyMono.White,
                )
            }
            return@Column
        }

        if (loading && sessions.isEmpty()) {
            SpaceCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = KittyMono.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Loading devices…", style = KittyType.meta, color = KittyMono.Ash)
                }
            }
        }

        sessions.forEach { session ->
            SpaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (session.current) "This device" else deviceName(session),
                                style = KittyType.button,
                                color = KittyMono.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (session.current) {
                                Spacer(Modifier.width(8.dp))
                                // The one accent-free state pill: solid white, ink label.
                                Text(
                                    "CURRENT",
                                    style = KittyType.label,
                                    color = KittyMono.Black,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(KittyRadius.pill))
                                        .background(KittyMono.White)
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            if (session.ip.isBlank()) "IP not recorded" else session.ip,
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                        )
                        session.userAgent.takeIf { it.isNotBlank() && it != deviceName(session) }?.let {
                            Text(
                                it,
                                style = KittyType.caption,
                                color = KittyMono.Ash,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            "Last seen ${relativeTime(session.lastSeenAt)} · signed in ${shortDate(session.createdAt)}",
                            style = KittyType.caption,
                            color = KittyMono.Ash,
                        )
                    }
                    // Ghost pill: 1dp #292929, 12.5/650 Silver label, 48dp floor.
                    IconTextAction(
                        Icons.AutoMirrored.Outlined.Logout,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(KittyRadius.pill))
                            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                            .clickable(enabled = !busy) { revoke(session) }
                            .padding(horizontal = 10.dp),
                        tint = KittyMono.Silver,
                        iconSize = 14.dp,
                    ) {
                        Text(
                            "Sign out",
                            style = KittyType.button,
                            color = KittyMono.Silver,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (sessions.size > 1) {
            OutlinedButton(
                onClick = { revokeOthers() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                border = BorderStroke(1.dp, KittyMono.Line),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
            ) {
                ButtonLeadingIcon(Icons.AutoMirrored.Outlined.Logout)
                Text("Sign out all other devices", style = KittyType.button)
            }
        }

        OutlinedButton(
            onClick = { signOutThisDevice() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(KittyRadius.pill),
            border = BorderStroke(1.dp, KittyMono.Line),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
        ) {
            ButtonLeadingIcon(Icons.AutoMirrored.Outlined.Logout)
            Text("Sign out this device", style = KittyType.button)
        }

        note?.let { SpaceStatusChip(it) }
    }
}

private fun deviceName(session: AccountSessionDto): String =
    session.platform.takeIf { it.isNotBlank() } ?: "Android device"

private fun relativeTime(iso: String): String {
    val instant = runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
        ?: return "unknown"
    val minutes = Duration.between(instant, Instant.now()).toMinutes()
    return when {
        minutes <= 0 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 24 * 60 -> "${minutes / 60}h ago"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)}d ago"
        else -> shortDate(iso)
    }
}

private fun shortDate(iso: String): String {
    val instant = runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
        ?: return "—"
    return DateTimeFormatter.ofPattern("d MMM yyyy").withZone(java.time.ZoneId.systemDefault()).format(instant)
}
