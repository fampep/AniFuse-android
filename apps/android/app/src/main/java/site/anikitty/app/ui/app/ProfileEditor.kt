// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.Image
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import site.anikitty.app.ui.components.ButtonLeadingIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.AccountUser
import site.anikitty.app.data.account.GifDto
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

/**
 * Edit the AniFuse profile on the phone: KLIPY GIF avatar, GIF banner and bio.
 * This used to live on anikitty.moe/profile — the website is now app info,
 * builds and changelog only, so the editor ships inside the app.
 */
@Composable
internal fun AccountProfileEditor(
    accountApi: AccountApi,
    accountStore: AccountStore,
    accountSync: AccountSync,
    profile: AccountUser?,
    onClose: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var avatarDraft by remember { mutableStateOf(profile?.avatarUrl ?: accountStore.avatarUrl.orEmpty()) }
    var bannerDraft by remember { mutableStateOf(profile?.bannerUrl ?: accountStore.bannerUrl.orEmpty()) }
    var bioDraft by remember { mutableStateOf(profile?.bio ?: accountStore.bio.orEmpty()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<String?>(null) }

    fun save() {
        if (busy) return
        val token = accountStore.sessionToken ?: run {
            status = "Sign in first"
            return
        }
        busy = true
        scope.launch {
            status = runCatchingCancellable {
                val user = accountApi.patchProfile(
                    token = token,
                    avatarUrl = avatarDraft.trim(),
                    bannerUrl = bannerDraft.trim(),
                    bio = bioDraft.trim(),
                )
                accountStore.saveProfile(user)
                accountSync.adoptProfile(user)
                "Profile updated."
            }.getOrElse { userFailure(it, "Could not save the profile") }
            busy = false
        }
    }

    Column(
        modifier = Modifier.padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Edit profile", color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(
            "Avatar and banner are KLIPY GIFs. Bio accepts plain text. Everything saves to your AniFuse account.",
            color = palette.muted,
            fontSize = 12.sp,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.surface)
                    .border(1.dp, palette.hairline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarDraft.isNotBlank()) {
                    AsyncImage(
                        model = avatarDraft,
                        contentDescription = "Avatar preview",
                        modifier = Modifier.size(56.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        (profile?.username ?: accountStore.username ?: "?").take(1).uppercase(),
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Avatar", color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconTextAction(
                        Icons.Outlined.Gif,
                        modifier = Modifier
                            .clickable { picker = "avatar" }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        tint = palette.accent,
                    ) {
                        Text(
                            "Choose GIF",
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (avatarDraft.isNotBlank()) {
                        IconTextAction(
                            Icons.Outlined.Close,
                            modifier = Modifier
                                .clickable { avatarDraft = "" }
                                .padding(vertical = 8.dp, horizontal = 10.dp),
                            tint = palette.muted,
                        ) {
                            Text(
                                "Clear",
                                color = palette.muted,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.hairline, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (bannerDraft.isNotBlank()) {
                AsyncImage(
                    model = bannerDraft,
                    contentDescription = "Banner preview",
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text("No banner", color = palette.muted, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTextAction(
                Icons.Outlined.Image,
                modifier = Modifier
                    .clickable { picker = "banner" }
                    .padding(vertical = 8.dp),
                tint = palette.accent,
            ) {
                Text(
                    "Choose banner GIF",
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (bannerDraft.isNotBlank()) {
                IconTextAction(
                    Icons.Outlined.Close,
                    modifier = Modifier
                        .clickable { bannerDraft = "" }
                        .padding(vertical = 8.dp),
                    tint = palette.muted,
                ) {
                    Text(
                        "Clear",
                        color = palette.muted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        OutlinedTextField(
            value = bioDraft,
            onValueChange = { bioDraft = it.take(280) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Bio") },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.text,
                unfocusedTextColor = palette.text,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.hairline,
                focusedLabelColor = palette.muted,
                unfocusedLabelColor = palette.muted,
            ),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { save() },
                enabled = !busy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                ButtonLeadingIcon(Icons.Outlined.Check)
                Text(if (busy) "Saving…" else "Save profile", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onClose,
                shape = RoundedCornerShape(12.dp),
            ) { ButtonLeadingIcon(Icons.Outlined.Close); Text("Done") }
        }
        status?.let { Text(it, color = palette.muted, fontSize = 12.sp) }
    }

    picker?.let { target ->
        GifPickerDialog(
            accountApi = accountApi,
            token = accountStore.sessionToken,
            title = if (target == "avatar") "Choose avatar GIF" else "Choose banner GIF",
            onDismiss = { picker = null },
            onPick = { url ->
                if (target == "avatar") avatarDraft = url else bannerDraft = url
                picker = null
                status = "Pick chosen. Save to apply."
            },
        )
    }
}

@Composable
private fun GifPickerDialog(
    accountApi: AccountApi,
    token: String?,
    title: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var gifs by remember { mutableStateOf<List<GifDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(q: String) {
        loading = true
        error = null
        scope.launch {
            runCatchingCancellable { accountApi.searchGifs(q, token) }
                .onSuccess { gifs = it }
                .onFailure { error = userFailure(it, "Could not load GIFs") }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .kittyGlassRail(shape = RoundedCornerShape(20.dp), elevation = 24.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
                IconTextAction(
                    Icons.Outlined.Close,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp),
                    tint = palette.muted,
                ) {
                    Text(
                        "Close",
                        color = palette.muted,
                        fontSize = 13.sp
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Search KLIPY") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline,
                        focusedLabelColor = palette.muted,
                        unfocusedLabelColor = palette.muted,
                    ),
                )
                Button(
                    onClick = { load(query.trim()) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) { ButtonLeadingIcon(Icons.Outlined.Search); Text("Search", fontWeight = FontWeight.Bold) }
            }

            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                }
                error != null -> Text(
                    error.orEmpty(),
                    color = palette.muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                )
                gifs.isEmpty() -> Text(
                    "No GIFs found.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(gifs) { gif ->
                        Box(
                            modifier = Modifier
                                .height(96.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPick(gif.url) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = gif.preview.ifBlank { gif.url },
                                contentDescription = null,
                                modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }
                }
            }
            Text(
                "Powered by KLIPY",
                color = palette.faint,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
