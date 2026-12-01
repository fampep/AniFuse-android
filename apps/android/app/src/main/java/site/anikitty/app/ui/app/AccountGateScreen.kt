// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.ui.theme.KittyAtmosphere
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome

/**
 * Mandatory AniFuse cloud account gate — no Home / player until signed in.
 */
@Composable
internal fun AccountGateScreen(
    accountStore: AccountStore,
    accountApi: AccountApi,
    accountSync: AccountSync,
    onSignedIn: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var modeCreate by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.text,
        unfocusedTextColor = palette.text,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.hairline,
        focusedLabelColor = palette.muted,
        unfocusedLabelColor = palette.muted,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        KittyAtmosphere()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "ANIFUSE",
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 36.sp,
                letterSpacing = (-1.2).sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Create an account to continue.\nWatch history and progress sync in a sealed vault.",
                color = palette.muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(Modifier.height(28.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .kittyFloatingChrome(shape = RoundedCornerShape(22.dp), elevation = 16.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (modeCreate) "Create account" else "Sign in",
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Email") },
                    colors = fieldColors,
                )
                if (modeCreate) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Username") },
                        colors = fieldColors,
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (modeCreate) "Password (10+ chars)" else "Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                )
                Text(
                    if (busy) "Please wait…" else if (modeCreate) "Create & enter" else "Sign in & enter",
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .spacePress {
                            if (busy) return@spacePress
                            busy = true
                            scope.launch {
                                status = runCatching {
                                    val (token, user) = if (modeCreate) {
                                        accountApi.register(email, username, password)
                                    } else {
                                        accountApi.login(email, password)
                                    }
                                    accountStore.saveSession(token, user)
                                    accountSync.adoptProfile(user)
                                    // Pull vault before Home paints Continue Watching.
                                    runCatching { accountSync.pullFirst() }
                                    runCatching { accountSync.pushAndPull() }
                                    onSignedIn()
                                    "Welcome, ${user.username}"
                                }.getOrElse { it.message ?: "Failed" }
                                busy = false
                            }
                        }
                        .padding(vertical = 14.dp),
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (modeCreate) "Already have an account? Sign in" else "Need an account? Create one",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .spacePress {
                            modeCreate = !modeCreate
                            status = null
                        }
                        .padding(vertical = 8.dp),
                    textAlign = TextAlign.Center,
                )
                if (!status.isNullOrBlank()) {
                    Text(
                        status.orEmpty(),
                        color = palette.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Passwords use Argon2id. Vault + linked AniList tokens are AES-GCM sealed on account.anikitty.moe.",
                color = palette.faint,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
