// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.ActivityDto
import site.anikitty.app.data.account.PublicLevelDto
import site.anikitty.app.data.account.PublicProfileDto
import site.anikitty.app.data.account.profileShareText
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.data.net.runCatchingCancellable

// Tap a name in comments or chat: a sheet with that person's public card
// (banner, avatar, role tags, bio, counts, genres, recent public activity).
// Only public fields exist on these endpoints; nothing private is shown.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserCardSheet(
    username: String,
    accountApi: AccountApi,
    token: String?,
    onDismiss: () -> Unit,
    /** Set for staff viewing someone else; opens the moderation sheet. */
    onModerate: ((userId: Long) -> Unit)? = null,
    onMention: (() -> Unit)? = null,
) {
    var profile by remember(username) { mutableStateOf<PublicProfileDto?>(null) }
    var level by remember(username) { mutableStateOf<PublicLevelDto?>(null) }
    var activity by remember(username) { mutableStateOf<List<ActivityDto>>(emptyList()) }
    var failed by remember(username) { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(username) {
        val p = runCatchingCancellable { accountApi.publicProfile(username) }.getOrNull()
        profile = p
        failed = p == null
        level = runCatchingCancellable { accountApi.userLevel(username) }.getOrNull()
        if (p?.activityPublic == true) {
            activity = runCatchingCancellable { accountApi.activity(username, token, limit = 5) }.getOrElse { emptyList() }
        }
    }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KittyMono.Black, dragHandle = null) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            val p = profile
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(KittyMono.Coal),
            ) {
                if (!p?.bannerUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = p?.bannerUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    // The banner fade (the one gradient the design allows).
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, KittyMono.Black))),
                    )
                }
            }
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .offset(y = (-30).dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(KittyMono.Black)
                        .padding(3.dp),
                ) {
                    ProfileMark(imageUrl = p?.avatarUrl, size = 64.dp)
                }
                Text(
                    p?.username ?: username,
                    style = KittyType.heading,
                    color = KittyMono.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                val lv = level?.level ?: p?.level ?: 0
                RoleTags(lv, p?.staffRole ?: level?.staffRole, showName = true, rich = true)
                when {
                    p == null && !failed -> Text("Loading…", style = KittyType.meta, color = KittyMono.Silver)
                    p == null -> Text("This profile could not be loaded.", style = KittyType.meta, color = KittyMono.Silver)
                    else -> {
                        if (p.bio.isNotBlank()) {
                            Text(p.bio, color = KittyMono.White.copy(alpha = 0.9f), fontSize = 14.sp, lineHeight = 20.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            CardStat("${p.commentCount}", "comments", Modifier.weight(1f))
                            CardStat("${p.roomMessageCount}", "chat", Modifier.weight(1f))
                            CardStat("${p.likesReceived}", "likes", Modifier.weight(1f))
                            CardStat("${level?.badges ?: 0}", "badges", Modifier.weight(1f))
                        }
                        if (p.topGenres.isNotEmpty()) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                p.topGenres.take(8).forEach { g ->
                                    Text(
                                        g.name,
                                        style = KittyType.chip,
                                        color = KittyMono.White,
                                        modifier = Modifier
                                            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                        if (activity.isNotEmpty()) {
                            Text("RECENT", style = KittyType.label, color = KittyMono.Ash)
                            activity.forEach { a ->
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        listOfNotNull(a.title ?: a.roomName, a.episode?.let { "EP $it" }).joinToString(" · ").ifBlank { a.type },
                                        style = KittyType.meta,
                                        color = KittyMono.Silver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        if (a.spoiler) "Spoiler hidden" else a.body,
                                        color = KittyMono.White,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (onMention != null) {
                                MonoWhitePill("Mention", icon = Icons.Outlined.AlternateEmail) {
                                    onMention()
                                    onDismiss()
                                }
                            }
                            if (onModerate != null && p.id > 0) {
                                MonoOutlinePill("Moderate", icon = Icons.Outlined.Shield) { onModerate(p.id) }
                            }
                            MonoOutlinePill("Share", icon = Icons.Outlined.Share) {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, profileShareText(p.username, level?.level ?: p.level, p.staffRole ?: level?.staffRole))
                                }
                                runCatching { context.startActivity(Intent.createChooser(send, "Share profile")) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CardStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = KittyMono.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
        Text(label, style = KittyType.meta, color = KittyMono.Ash, maxLines = 1)
    }
}
