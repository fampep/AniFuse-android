// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Close
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/**
 * AniFuse cloud account — Argon2id register/login, sealed vault sync,
 * AniList linkable through [AccountSync].
 *
 * The banner and avatar are KLIPY GIFs, so they animate wherever Coil's
 * GifDecoder is installed. Profile fields are refreshed from `/v1/me` on
 * composition and after every sync, which is how edits made on
 * anikitty.moe/profile/ reach the app.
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
    var signedIn by remember { mutableStateOf(accountStore.signedIn) }
    var editing by remember { mutableStateOf(false) }
    var discordLinked by remember { mutableStateOf(false) }
    var discordCode by remember { mutableStateOf<String?>(null) }
    // Set when the password was right but the account has two-factor on.
    var challenge by remember { mutableStateOf<String?>(null) }
    challenge?.let { c ->
        TwoFactorLoginDialog(
            accountApi = accountApi,
            challengeToken = c,
            onSignedIn = { token, user ->
                challenge = null
                accountStore.saveSession(token, user)
                accountSync.adoptProfile(user)
                accountSync.pushAndPull()
                signedIn = true
                status = null
            },
            onCancel = { challenge = null },
        )
    }
    val profile by accountSync.profile.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(18.dp)

    // Pick up GIFs set on the website without restarting the app.
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        accountSync.refreshProfile()
        val token = accountStore.sessionToken ?: return@LaunchedEffect
        runCatching { accountApi.discordLinkStatus(token) }
            .onSuccess { (linked, _) -> discordLinked = linked }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .kittyFloatingChrome(shape = shape, elevation = 12.dp),
    ) {
        if (signedIn) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(138.dp),
            ) {
                val banner = profile?.bannerUrl.orEmpty()
                if (banner.isNotBlank()) {
                    AsyncImage(
                        model = banner,
                        contentDescription = "Profile banner",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.30f),
                                    Color.Black.copy(alpha = 0.10f),
                                    Color.Black.copy(alpha = 0.86f),
                                ),
                            ),
                        ),
                )
                Text(
                    "ANIFUSE ACCOUNT",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProfileMark(imageUrl = profile?.avatarUrl, size = 58.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            profile?.username?.takeIf { it.isNotBlank() }
                                ?: accountStore.username.orEmpty().ifBlank { "Signed in" },
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        rememberLevel()?.let { lv ->
                            RoleTags(lv.level, lv.staffRole, showName = true, rich = true, modifier = Modifier.padding(vertical = 3.dp))
                        }
                        Text(
                            profile?.email ?: accountStore.email.orEmpty(),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                profile?.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                    Text(bio, color = palette.text.copy(alpha = 0.85f), fontSize = 13.sp)
                }
                Text(
                    "Vault encrypted at rest · list sync is MyAnimeList",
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
                                    status = runCatchingCancellable { accountSync.pushAndPull() }
                                        .getOrElse { userFailure(it, "Sync failed") }
                                    busy = false
                                }
                            }
                            .padding(vertical = 12.dp),
                    )
                    IconTextAction(
                        Icons.AutoMirrored.Outlined.Logout,
                        modifier = Modifier
                            .spacePress {
                                if (busy) return@spacePress
                                busy = true
                                scope.launch {
                                    accountStore.sessionToken?.let { accountApi.logout(it) }
                                    accountSync.clearProfile()
                                    accountStore.clear()
                                    signedIn = false
                                    busy = false
                                    onSignOut()
                                }
                            }
                            .padding(vertical = 12.dp),
                        tint = palette.muted,
                    ) {
                        Text(
                            "Sign out",
                            color = palette.muted
                        )
                    }
                }
                Text(
                    if (discordLinked) "Discord linked" else "Link Discord",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .spacePress {
                            if (busy || discordLinked) return@spacePress
                            val token = accountStore.sessionToken ?: return@spacePress
                            busy = true
                            scope.launch {
                                status = runCatchingCancellable { accountApi.discordLinkCode(token) }
                                    .onSuccess { discordCode = it }
                                    .exceptionOrNull()
                                    ?.let { userFailure(it, "Could not start Discord link") }
                                busy = false
                            }
                        }
                        .padding(vertical = 4.dp),
                )
                discordCode?.let { code ->
                    Text(
                        code,
                        color = palette.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "In Discord, open #roles and tap Link AniFuse account. The code works once and expires in 8 minutes.",
                        color = palette.muted,
                        fontSize = 12.sp,
                    )
                }
                IconTextAction(
                    Icons.Outlined.Close,
                    modifier = Modifier
                        .spacePress { editing = !editing }
                        .padding(vertical = 4.dp),
                    tint = palette.accent,
                ) {
                    Text(
                        if (editing) "Close profile editor" else "Edit avatar, banner & bio",
                        color = palette.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (editing) {
                    AccountProfileEditor(
                        accountApi = accountApi,
                        accountStore = accountStore,
                        accountSync = accountSync,
                        profile = profile,
                        onClose = { editing = false },
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "ANIFUSE ACCOUNT",
                    color = palette.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        label = { Text("Email") },
                        colors = colors,
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Next),
                        label = { Text("Username (create)") },
                        colors = colors,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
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
                                    status = runCatchingCancellable {
                                        val (token, user) = accountApi.register(email, username, password)
                                        accountStore.saveSession(token, user)
                                        accountSync.adoptProfile(user)
                                        accountSync.pushAndPull()
                                        signedIn = true
                                        null
                                    }.getOrElse { userFailure(it, "Create failed") }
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
                                    status = runCatchingCancellable {
                                        val (token, user) = accountApi.login(email, password)
                                        accountStore.saveSession(token, user)
                                        accountSync.adoptProfile(user)
                                        accountSync.pushAndPull()
                                        signedIn = true
                                        null
                                    }.getOrElse {
                                        if (it is site.anikitty.app.data.account.TwoFactorRequiredException) {
                                            challenge = it.challengeToken
                                            null
                                        } else {
                                            userFailure(it, "Sign-in failed")
                                        }
                                    }
                                    busy = false
                                }
                            }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
        if (!status.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                status.orEmpty(),
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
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
