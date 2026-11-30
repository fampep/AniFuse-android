// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome

/**
 * AniFuse cloud account — Argon2id register/login, sealed vault sync,
 * AniList linkable through [AccountSync].
 */
@Composable
internal fun AniFuseAccountCard(
    accountStore: AccountStore,
    accountApi: AccountApi,
    accountSync: AccountSync,
    aniListLinked: Boolean,
    modifier: Modifier = Modifier,
    onSignOut: () -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(accountStore.email.orEmpty()) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val signedIn = accountStore.signedIn

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .kittyFloatingChrome(shape = RoundedCornerShape(18.dp), elevation = 12.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "ANIFUSE ACCOUNT",
            color = palette.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
        if (signedIn) {
            Text(
                accountStore.username ?: "Signed in",
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
            )
            Text(
                accountStore.email.orEmpty(),
                color = palette.muted,
                fontSize = 13.sp,
            )
            Text(
                if (aniListLinked) "AniList linked · vault encrypted at rest"
                else "Sign into AniList to link it to this account",
                color = palette.muted,
                fontSize = 12.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (busy) "Syncing…" else "Sync now",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .weight(1f)
                        .spacePress {
                            if (busy) return@spacePress
                            busy = true
                            scope.launch {
                                status = runCatching { accountSync.pushAndPull() }
                                    .getOrElse { it.message ?: "Sync failed" }
                                busy = false
                            }
                        }
                        .padding(vertical = 12.dp),
                )
                Text(
                    "Sign out",
                    color = palette.muted,
                    modifier = Modifier
                        .spacePress {
                            if (busy) return@spacePress
                            busy = true
                            scope.launch {
                                accountStore.sessionToken?.let { accountApi.logout(it) }
                                accountStore.clear()
                                busy = false
                                onSignOut()
                            }
                        }
                        .padding(vertical = 12.dp),
                )
            }
        } else {
            Text(
                "Create a secure account to sync watch history across devices. Passwords use Argon2id; vault data is AES-GCM sealed on the server.",
                color = palette.muted,
                fontSize = 13.sp,
            )
            fieldColors().let { colors ->
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Email") },
                    colors = colors,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Username (create)") },
                    colors = colors,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Password (10+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    colors = colors,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (busy) "…" else "Create",
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .spacePress {
                            if (busy) return@spacePress
                            busy = true
                            scope.launch {
                                status = runCatching {
                                    val (token, user) = accountApi.register(email, username, password)
                                    accountStore.saveSession(token, user)
                                    accountSync.pushAndPull()
                                }.getOrElse { it.message ?: "Create failed" }
                                busy = false
                            }
                        }
                        .padding(vertical = 12.dp),
                )
                Text(
                    if (busy) "…" else "Sign in",
                    color = palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .spacePress {
                            if (busy) return@spacePress
                            busy = true
                            scope.launch {
                                status = runCatching {
                                    val (token, user) = accountApi.login(email, password)
                                    accountStore.saveSession(token, user)
                                    accountSync.pushAndPull()
                                }.getOrElse { it.message ?: "Sign-in failed" }
                                busy = false
                            }
                        }
                        .padding(vertical = 12.dp),
                )
            }
        }
        if (!status.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(status.orEmpty(), color = palette.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LocalKittyPalette.current.text,
    unfocusedTextColor = LocalKittyPalette.current.text,
    focusedBorderColor = LocalKittyPalette.current.accent,
    unfocusedBorderColor = LocalKittyPalette.current.hairline,
    focusedLabelColor = LocalKittyPalette.current.muted,
    unfocusedLabelColor = LocalKittyPalette.current.muted,
)
