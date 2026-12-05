// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Sync
import site.anikitty.app.ui.components.ButtonLeadingIcon
import site.anikitty.app.ui.components.KittySwitch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.anilist.AniListOAuth
import site.anikitty.app.ui.icons.FluentuiSystemIconsArrowSync
import site.anikitty.app.ui.theme.LocalKittyPalette

private fun syncAge(atMs: Long): String {
    val minutes = ((System.currentTimeMillis() - atMs) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 24 * 60 -> "${minutes / 60}h ago"
        else -> "${minutes / (24 * 60)}d ago"
    }
}

/**
 * AniList is a link, not the profile. The AniFuse account owns the avatar, bio
 * and device list; this card only connects lists, scores and progress.
 */
@Composable
internal fun AniListLinkCard(
    linked: Boolean,
    username: String?,
    syncLabel: String?,
    pendingPushCount: Int,
    lastSyncAtMs: Long = 0L,
    autoSync: Boolean,
    onAutoSync: (Boolean) -> Unit,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
    onSync: () -> Unit,
    onTokenLink: (String) -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var tokenMode by remember { mutableStateOf(false) }
    var tokenDraft by remember { mutableStateOf("") }
    SpaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                FluentuiSystemIconsArrowSync,
                contentDescription = null,
                tint = palette.text,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "AniList",
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (linked) "LINKED" else "NOT LINKED",
                color = if (linked) palette.accent else palette.muted,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
            )
        }
        Text(
            if (linked) {
                "Linked as @${username?.takeIf { it.isNotBlank() } ?: "AniList"}"
            } else {
                "Not linked"
            },
            color = palette.text,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            if (linked) {
                "Lists, scores and progress sync both ways. This is only a link — your AniFuse " +
                    "profile, GIF avatar, bio and devices stay separate."
            } else {
                "Link AniList to bring your lists, scores and progress. Your AniFuse profile, GIF " +
                    "avatar, bio and devices stay separate."
            },
            color = palette.muted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (linked) {
            val syncLine = listOfNotNull(
                syncLabel?.takeIf { it.isNotBlank() },
                if (lastSyncAtMs > 0L) "last sync ${syncAge(lastSyncAtMs)}" else "no sync yet",
            ).joinToString("  ·  ")
            Text(
                syncLine,
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (pendingPushCount > 0) {
            Text(
                "$pendingPushCount change${if (pendingPushCount == 1) "" else "s"} queued for AniList",
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (linked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Background sync",
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    )
                    Text(
                        "Pull lists and push progress every few minutes. Off still allows manual Sync.",
                        color = palette.muted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
                KittySwitch(
                    checked = autoSync,
                    onCheckedChange = onAutoSync,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (linked) {
                Button(
                    onClick = onSync,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.Sync)
                    Text("Sync now", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onUnlink,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.LinkOff)
                    Text("Unlink", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = onLink,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.Link)
                    Text("Link AniList", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (!linked) {
            TextButton(
                onClick = { tokenMode = !tokenMode },
                modifier = Modifier.padding(top = 2.dp),
            ) {
                ButtonLeadingIcon(Icons.Outlined.Key)
                Text(
                    if (tokenMode) {
                        "Hide token field"
                    } else {
                        "Browser sign-in blocked? Paste a token or code"
                    },
                    color = palette.muted,
                    fontSize = 12.sp,
                )
            }
        }
        if (!linked && tokenMode) {
            OutlinedTextField(
                value = tokenDraft,
                onValueChange = { tokenDraft = it.trim() },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                singleLine = true,
                label = { Text("AniList token or code") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.hairline,
                    focusedLabelColor = palette.muted,
                    unfocusedLabelColor = palette.muted,
                ),
            )
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        onTokenLink(tokenDraft)
                        tokenDraft = ""
                        tokenMode = false
                    },
                    enabled = tokenDraft.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    ButtonLeadingIcon(Icons.Outlined.Link)
                    Text("Link", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { AniListOAuth.openAuthorize(context) }) {
                    ButtonLeadingIcon(Icons.AutoMirrored.Outlined.OpenInNew)
                    Text("Get code", color = palette.accent, fontSize = 12.sp)
                }
                TextButton(
                    onClick = {
                        val clip = clipboard.getText()?.text
                        if (!clip.isNullOrBlank()) tokenDraft = clip.trim()
                    },
                ) {
                    ButtonLeadingIcon(Icons.Outlined.ContentPaste)
                    Text("Paste", color = palette.muted, fontSize = 12.sp)
                }
            }
            Text(
                "Some phones do not return from the browser. Open \"Get code\", approve, " +
                    "then paste the code AniList shows (or the whole anikitty:// link). " +
                    "An access token also works.",
                color = palette.muted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
