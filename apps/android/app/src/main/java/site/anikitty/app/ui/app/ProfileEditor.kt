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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.account.AccountUser
import site.anikitty.app.data.account.GifDto
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.kittySheetIn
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
    val scope = rememberCoroutineScope()
    var avatarDraft by remember { mutableStateOf(profile?.avatarUrl ?: accountStore.avatarUrl.orEmpty()) }
    var bannerDraft by remember { mutableStateOf(profile?.bannerUrl ?: accountStore.bannerUrl.orEmpty()) }
    var bioDraft by remember { mutableStateOf(profile?.bio ?: accountStore.bio.orEmpty()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<String?>(null) }
    // What the account shows publicly, read from the same endpoint other people see.
    var sharing by remember { mutableStateOf<PublicSharing?>(null) }
    var sharingBusy by remember { mutableStateOf(false) }
    var sharingNote by remember { mutableStateOf<String?>(null) }

    val username = profile?.username?.takeIf { it.isNotBlank() }
        ?: accountStore.username?.takeIf { it.isNotBlank() }

    LaunchedEffect(username) {
        if (username == null) {
            sharing = null
            return@LaunchedEffect
        }
        val remote = runCatchingCancellable { accountApi.publicProfile(username) }.getOrNull()
        sharing = PublicSharing(
            loaded = remote != null,
            activityPublic = remote?.activityPublic ?: false,
            level = remote?.level ?: 0,
        )
    }

    fun setActivityPublic(next: Boolean) {
        if (sharingBusy) return
        val token = accountStore.sessionToken ?: run {
            sharingNote = "Sign in first"
            return
        }
        sharingBusy = true
        scope.launch {
            sharingNote = runCatchingCancellable {
                accountApi.putProfileSummary(token, null, activityPublic = next)
            }.fold(
                onSuccess = {
                    sharing = sharing?.copy(activityPublic = next)
                    if (next) "Activity is public again" else "Activity is private"
                },
                onFailure = { userFailure(it, "Could not update") },
            )
            sharingBusy = false
        }
    }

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
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KittyRadius.sm))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.sm))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Edit profile", style = KittyType.button, color = KittyMono.White)
        Text(
            "Avatar and banner are KLIPY GIFs. Bio accepts plain text. Everything saves to your AniFuse account.",
            style = KittyType.meta,
            color = KittyMono.Ash,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(KittyMono.Carbon)
                    .border(1.dp, KittyMono.Line, CircleShape),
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
                        style = KittyType.heading,
                        color = KittyMono.White,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Avatar", style = KittyType.button, color = KittyMono.White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconTextAction(
                        Icons.Outlined.Gif,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(KittyRadius.pill))
                            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                            .clickable { picker = "avatar" }
                            .padding(horizontal = 10.dp),
                        tint = KittyMono.Silver,
                    ) {
                        Text("Choose GIF", style = KittyType.button, color = KittyMono.Silver)
                    }
                    if (avatarDraft.isNotBlank()) {
                        IconTextAction(
                            Icons.Outlined.Close,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(KittyRadius.pill))
                                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                                .clickable { avatarDraft = "" }
                                .padding(horizontal = 10.dp),
                            tint = KittyMono.Silver,
                        ) {
                            Text("Clear", style = KittyType.button, color = KittyMono.Silver)
                        }
                    }
                }
            }
        }

        // 8dp thumbnail radius for the banner plate.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(KittyRadius.xs))
                .background(KittyMono.Carbon)
                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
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
                Text("No banner", style = KittyType.meta, color = KittyMono.Ash)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconTextAction(
                Icons.Outlined.Image,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(KittyRadius.pill))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                    .clickable { picker = "banner" }
                    .padding(horizontal = 10.dp),
                tint = KittyMono.Silver,
            ) {
                Text("Choose banner GIF", style = KittyType.button, color = KittyMono.Silver)
            }
            if (bannerDraft.isNotBlank()) {
                IconTextAction(
                    Icons.Outlined.Close,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                        .clickable { bannerDraft = "" }
                        .padding(horizontal = 10.dp),
                    tint = KittyMono.Silver,
                ) {
                    Text("Clear", style = KittyType.button, color = KittyMono.Silver)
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
                focusedTextColor = KittyMono.White,
                unfocusedTextColor = KittyMono.White,
                focusedBorderColor = KittyMono.White,
                unfocusedBorderColor = KittyMono.Line,
                focusedLabelColor = KittyMono.Silver,
                unfocusedLabelColor = KittyMono.Silver,
                cursorColor = KittyMono.White,
            ),
        )

        ProfileSharingSection(
            state = sharing,
            busy = sharingBusy,
            note = sharingNote,
            onActivity = { next -> setActivityPublic(next) },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // The one primary action: a solid white pill.
            Button(
                onClick = { save() },
                enabled = !busy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KittyMono.White,
                    contentColor = KittyMono.Black,
                ),
            ) {
                ButtonLeadingIcon(Icons.Outlined.Check)
                Text(if (busy) "Saving…" else "Save profile", style = KittyType.button)
            }
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(KittyRadius.pill),
                border = BorderStroke(1.dp, KittyMono.Line),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KittyMono.Silver),
            ) { ButtonLeadingIcon(Icons.Outlined.Close); Text("Done", style = KittyType.button) }
        }
        status?.let { Text(it, style = KittyType.meta, color = KittyMono.Ash) }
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
                .kittySheetIn()
                .fillMaxWidth()
                .kittyGlassRail(shape = RoundedCornerShape(20.dp), elevation = 24.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = KittyType.button,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconTextAction(
                    Icons.Outlined.Close,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(KittyRadius.pill))
                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.pill))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp),
                    tint = KittyMono.Silver,
                ) {
                    Text("Close", style = KittyType.button, color = KittyMono.Silver)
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
                        focusedTextColor = KittyMono.White,
                        unfocusedTextColor = KittyMono.White,
                        focusedBorderColor = KittyMono.White,
                        unfocusedBorderColor = KittyMono.Line,
                        focusedLabelColor = KittyMono.Silver,
                        unfocusedLabelColor = KittyMono.Silver,
                        cursorColor = KittyMono.White,
                    ),
                )
                // The dialog's one primary action: a solid white pill.
                Button(
                    onClick = { load(query.trim()) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(KittyRadius.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KittyMono.White,
                        contentColor = KittyMono.Black,
                    ),
                ) { ButtonLeadingIcon(Icons.Outlined.Search); Text("Search", style = KittyType.button) }
            }

            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = KittyMono.White, strokeWidth = 2.dp)
                }
                error != null -> Text(
                    error.orEmpty(),
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                )
                gifs.isEmpty() -> Text(
                    "No GIFs found.",
                    style = KittyType.meta,
                    color = KittyMono.Ash,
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
                                .clip(RoundedCornerShape(KittyRadius.xs))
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
                style = KittyType.meta,
                color = KittyMono.Ash,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** What the account shows other people, as the public profile endpoint reports it. */
private data class PublicSharing(
    val loaded: Boolean,
    val activityPublic: Boolean,
    val level: Int,
)

/**
 * The parts of the account that are public, with the switch the account API
 * actually has. Activity is the only part `/v1/me/profile-summary` can turn
 * off; lists and level have no switch on the server, so they are shown
 * read-only with the reason, never faked.
 */
@Composable
private fun ProfileSharingSection(
    state: PublicSharing?,
    busy: Boolean,
    note: String?,
    onActivity: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("What your profile shares", style = KittyType.button, color = KittyMono.White)
        Text(
            "These are the parts other people can see. Everything else stays on this phone.",
            style = KittyType.meta,
            color = KittyMono.Ash,
        )
        when {
            state == null -> Text("Checking…", style = KittyType.meta, color = KittyMono.Ash)
            !state.loaded -> Text(
                "Couldn't read your public profile, so nothing here can be changed right now.",
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
            else -> {
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Activity", style = KittyType.button, color = KittyMono.White)
                        Text(
                            if (state.activityPublic) {
                                "Comments, forum posts and room messages show on your profile."
                            } else {
                                "Only you can see your activity feed."
                            },
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                        )
                    }
                    KittySwitch(
                        checked = state.activityPublic,
                        onCheckedChange = onActivity,
                        enabled = !busy,
                    )
                }
                SharingReadOnlyRow(
                    title = "Lists",
                    value = "Not shared",
                    why = "Your lists are not on your public profile, and the server has no switch for them.",
                )
                SharingReadOnlyRow(
                    title = "Level",
                    value = if (state.level > 0) "Public · Lv ${state.level}" else "Public",
                    why = "The server always shows your level; it has no switch to hide it.",
                )
            }
        }
        note?.let { Text(it, style = KittyType.meta, color = KittyMono.Ash) }
    }
}

/** One part with no server switch: what it is now, and why it cannot be changed here. */
@Composable
private fun SharingReadOnlyRow(title: String, value: String, why: String) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = KittyType.button, color = KittyMono.White)
            Text(why, style = KittyType.meta, color = KittyMono.Ash)
        }
        Text(value, style = KittyType.meta, color = KittyMono.Silver)
    }
}
