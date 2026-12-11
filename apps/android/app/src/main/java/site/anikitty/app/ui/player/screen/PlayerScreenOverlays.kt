// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.KittyMono
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.tv.awaitTvFocus

/**
 * Full-screen error state for the player and watch page (B/W + one green
 * accent). Retry restarts the load; Try another server jumps to the next
 * server in the playlist, or opens the source list when there is none.
 * While an automatic retry is counting down, [retryInSeconds] says so.
 */
@Composable
internal fun PlayerErrorCard(
    error: String,
    television: Boolean,
    onRetry: () -> Unit,
    onChangeSource: () -> Unit,
    modifier: Modifier = Modifier,
    serverName: String? = null,
    otherServers: Int = 0,
    retryInSeconds: Int? = null,
    attempt: Int = 0,
    maxAttempts: Int = 0,
    onBack: (() -> Unit)? = null,
    isMovie: Boolean = false,
    episode: Int = 0,
) {
    val view = LocalView.current
    LaunchedEffect(error) {
        KittyHaptics.perform(view, KittyHaptics.Kind.Error)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            .clickable(enabled = false) { },
        contentAlignment = Alignment.Center,
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(8.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(KittySurfaces.raised)
                    .border(0.5.dp, KittyMono.Line, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = "Playback failed",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                when {
                    isMovie -> "Couldn't play this movie"
                    episode > 0 -> "Couldn't play episode $episode"
                    else -> "Couldn't play this"
                },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = (-0.3).sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    !serverName.isNullOrBlank() && otherServers > 0 ->
                        "$serverName didn't start. Retry, or switch to another server."
                    !serverName.isNullOrBlank() ->
                        "$serverName didn't start. Retry, or pick another source."
                    otherServers > 0 ->
                        "The stream didn't start. Retry, or switch to another server."
                    else ->
                        "The stream didn't start. Retry, or pick another source."
                },
                color = KittyMono.Silver,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            val detail = scrubPlayerErrorDetail(error)
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    detail,
                    color = KittyMono.Ash,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            // Server line: green dot when there is somewhere else to go.
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(KittySurfaces.card)
                    .border(0.5.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (otherServers > 0) KittyGreen else KittyMono.Ash),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    buildString {
                        append(serverName?.takeIf { it.isNotBlank() } ?: "Current server")
                        append(" · ")
                        append(
                            when (otherServers) {
                                0 -> "no other servers"
                                1 -> "1 other server"
                                else -> "$otherServers other servers"
                            },
                        )
                    },
                    color = KittyMono.Silver,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (retryInSeconds != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Retrying in ${retryInSeconds}s" +
                        if (maxAttempts > 0) " · attempt $attempt of $maxAttempts" else "",
                    color = KittyGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(24.dp))
            val retryFocus = remember { FocusRequester() }
            val shape = RoundedCornerShape(999.dp)
            LaunchedEffect(television, error) {
                if (television) awaitTvFocus(retryFocus)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconTextAction(
                    Icons.Outlined.Refresh,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(retryFocus)
                        .playerFocusCue(shape)
                        .clip(shape)
                        .background(Color.White)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    tint = Color.Black,
                    center = true,
                ) {
                    Text(
                        if (retryInSeconds != null) "Retry now" else "Retry",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                }
                IconTextAction(
                    Icons.Outlined.SwapHoriz,
                    modifier = Modifier
                        .weight(1f)
                        .playerFocusCue(shape)
                        .clip(shape)
                        .border(1.dp, Color.White.copy(alpha = 0.6f), shape)
                        .clickable(onClick = onChangeSource)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    tint = Color.White,
                    center = true,
                ) {
                    Text(
                        if (otherServers > 0) "Another server" else "Sources",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Media stream faded to zero while the picture is running. */
@Composable
internal fun PlayerVolumeHint(
    onTurnUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .kittyFloatingChrome(
                shape = RoundedCornerShape(999.dp),
                elevation = 14.dp,
            )
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onTurnUp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color(0xFFFFFFFF)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Media volume is off",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Turn up ›",
            color = Color(0xFFFFFFFF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Track exists but the source itself has no audio group. */
@Composable
internal fun PlayerNoAudioHint(
    onChangeSource: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .kittyFloatingChrome(
                shape = RoundedCornerShape(999.dp),
                elevation = 14.dp,
            )
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onChangeSource)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color(0xFFFFFFFF)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "No audio in this source",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Change source ›",
            color = Color(0xFFFFFFFF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Small glass pill used for cast/volume/audio notices. */
@Composable
internal fun PlayerHintPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        modifier = modifier
            .kittyFloatingChrome(
                shape = RoundedCornerShape(999.dp),
                elevation = 14.dp,
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

/** Sleep-timer note that sits under the top chrome. */
@Composable
internal fun PlayerSleepNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        color = PlayerChrome.Paper,
        fontSize = 12.sp,
        modifier = modifier
            .kittyFloatingChrome(shape = RoundedCornerShape(12.dp), elevation = 12.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}
