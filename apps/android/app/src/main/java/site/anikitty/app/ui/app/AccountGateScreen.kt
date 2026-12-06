// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Email
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyType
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/**
 * Mandatory AniFuse cloud account gate — no Home / player until signed in.
 *
 * Layout follows the approved sign-in preview: an artwork collage that fades
 * into #080808, the big AniFuse wordmark and tagline, a white primary pill and
 * an outlined secondary pill, a green-dot sync caption and the fine print. The
 * email form opens in a flat #101010 card under the pills. AniList is linked
 * after sign-in from Settings → Linked accounts, so there is no AniList-first
 * button here, and there is no guest mode because the gate is mandatory.
 */
@Composable
internal fun AccountGateScreen(
    accountStore: AccountStore,
    accountApi: AccountApi,
    accountSync: AccountSync,
    onSignedIn: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var formOpen by remember { mutableStateOf(false) }
    var modeCreate by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var collage by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        collage = withContext(Dispatchers.IO) {
            runCatching {
                HomeShelfMemory.hydrate(context.filesDir)
                (HomeShelfMemory.trending + HomeShelfMemory.seasonal + HomeShelfMemory.popular)
                    .distinctBy { it.id }
                    .mapNotNull { it.bannerImageUrl ?: it.coverImageUrl }
                    .take(9)
            }.getOrDefault(emptyList())
        }
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.text,
        unfocusedTextColor = palette.text,
        focusedBorderColor = KittyMono.White,
        unfocusedBorderColor = KittyMono.Line,
        focusedLabelColor = palette.muted,
        unfocusedLabelColor = palette.faint,
        cursorColor = KittyGreen,
        focusedContainerColor = KittySurfaces.raised,
        unfocusedContainerColor = KittySurfaces.raised,
    )
    var challenge by remember { mutableStateOf<String?>(null) }
    suspend fun finish(token: String, user: site.anikitty.app.data.account.AccountUser): String {
        accountStore.saveSession(token, user)
        accountSync.adoptProfile(user)
        // Pull vault before Home paints Continue Watching.
        runCatchingCancellable { accountSync.pullFirst() }
        runCatchingCancellable { accountSync.pushAndPull() }
        onSignedIn()
        return "Welcome, ${user.username}"
    }
    fun submit() {
        if (busy) return
        busy = true
        scope.launch {
            status = runCatchingCancellable {
                val (token, user) = if (modeCreate) {
                    accountApi.register(email, username, password)
                } else {
                    accountApi.login(email, password)
                }
                finish(token, user)
            }.getOrElse {
                if (it is site.anikitty.app.data.account.TwoFactorRequiredException) {
                    challenge = it.challengeToken
                    null
                } else {
                    userFailure(it, "Failed")
                }
            }
            busy = false
        }
    }
    challenge?.let { c ->
        TwoFactorLoginDialog(
            accountApi = accountApi,
            challengeToken = c,
            onSignedIn = { token, user ->
                challenge = null
                status = finish(token, user)
            },
            onCancel = { challenge = null },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KittySurfaces.page),
    ) {
        GateCollage(urls = collage)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // signin.jpg (720px = 360dp): wordmark cap top ~300dp down, 60sp
            // Bold; 16sp #A1A1A1 tagline; 240dp-wide 45dp pills 13dp apart.
            Spacer(Modifier.height(if (formOpen) 120.dp else 262.dp))
            Text(
                "AniFuse",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 60.sp,
                lineHeight = 66.sp,
                letterSpacing = (-1).sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Discover. Stream. Enjoy.",
                color = KittyMono.Silver,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.2.sp,
            )
            Spacer(Modifier.height(26.dp))
            if (!formOpen) {
                GatePill(
                    label = "Create account",
                    primary = true,
                    leadingIcon = androidx.compose.material.icons.Icons.Rounded.PersonAdd,
                    onClick = {
                        modeCreate = true
                        formOpen = true
                        status = null
                    },
                )
                Spacer(Modifier.height(13.dp))
                GatePill(
                    label = "Sign in with email",
                    primary = false,
                    onClick = {
                        modeCreate = false
                        formOpen = true
                        status = null
                    },
                    leadingIcon = Icons.Outlined.Email,
                )
            } else {
                val cardShape = RoundedCornerShape(KittyRadius.sheet)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(KittySurfaces.card)
                        .border(1.dp, KittySurfaces.hairline, cardShape)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (modeCreate) "Create account" else "Sign in",
                        color = palette.text,
                        style = KittyType.heading,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        label = { Text("Email") },
                        shape = RoundedCornerShape(KittyRadius.sm),
                        colors = fieldColors,
                    )
                    if (modeCreate) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Next),
                            label = { Text("Username") },
                            shape = RoundedCornerShape(KittyRadius.sm),
                            colors = fieldColors,
                        )
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        label = { Text(if (modeCreate) "Password (10+ chars)" else "Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(KittyRadius.sm),
                        colors = fieldColors,
                    )
                    Spacer(Modifier.height(4.dp))
                    GatePill(
                        label = when {
                            busy -> "Please wait…"
                            modeCreate -> "Create & enter"
                            else -> "Sign in & enter"
                        },
                        primary = true,
                        onClick = { submit() },
                        inset = false,
                        leadingIcon = Icons.AutoMirrored.Outlined.Login,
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
                            color = palette.text,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                IconTextAction(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .spacePress {
                            formOpen = false
                            status = null
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    tint = palette.muted,
                ) {
                    Text(
                        "Back",
                        color = palette.muted,
                        fontSize = 14.sp
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(KittyGreen),
                )
                Text(
                    "Syncs your list and progress",
                    color = KittyMono.Silver,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Passwords use Argon2id. Vault + linked AniList tokens are AES-GCM sealed on account.anikitty.moe.\n" +
                    "AniFuse is not affiliated with AniList.",
                color = KittyMono.Silver,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
            )
        }
    }
}

/** 3×3 artwork tiles from the last cached shelves, fading into the page. */
@Composable
private fun GateCollage(urls: List<String>) {
    // signin.jpg collage: edge-to-edge 3x3 tiles, 5dp gaps, 4dp radius,
    // ~90dp rows under the status bar, fading into #080808.
    val tileShape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars)
            .height(282.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(3) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    repeat(3) { col ->
                        val url = urls.getOrNull(row * 3 + col)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(tileShape)
                                .background(if ((row + col) % 2 == 0) KittySurfaces.card else KittySurfaces.raised),
                        ) {
                            if (url != null) {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to KittySurfaces.page.copy(alpha = 0.35f),
                        1f to KittySurfaces.page,
                    ),
                ),
        )
    }
}

/**
 * signin.jpg pill: 45dp tall, inset 36dp from the 24dp page margin (240dp on
 * a 360dp phone). Primary: white with a 30dp black icon disc at the start;
 * secondary: #707070 outline. 17sp Medium labels.
 */
@Composable
private fun GatePill(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    inset: Boolean = true,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (inset) 36.dp else 0.dp)
            .height(45.dp)
            .spacePress(onClick)
            .clip(shape)
            .then(
                if (primary) {
                    Modifier.background(KittyMono.White)
                } else {
                    Modifier.border(1.dp, KittyMono.Ash, shape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (primary) KittyMono.Black else KittyMono.White),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    leadingIcon,
                    contentDescription = null,
                    tint = if (primary) KittyMono.White else KittyMono.Black,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        Text(
            label,
            color = if (primary) KittyMono.Black else KittyMono.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
