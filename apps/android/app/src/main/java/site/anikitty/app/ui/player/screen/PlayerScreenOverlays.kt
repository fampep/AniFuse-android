// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import site.anikitty.app.ui.components.KittyFace
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.tv.awaitTvFocus

/** Full-screen failure surface with a retry and a lane out to Sources. */
@Composable
internal fun PlayerErrorCard(
    error: String,
    television: Boolean,
    onRetry: () -> Unit,
    onChangeSource: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    LaunchedEffect(error) {
        KittyHaptics.perform(view, KittyHaptics.Kind.Error)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .kittyFloatingChrome(
                    shape = RoundedCornerShape(24.dp),
                    elevation = 24.dp,
                )
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KittyFace(
                modifier = Modifier.size(64.dp),
                contentDescription = null,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Couldn't play this source",
                color = PlayerChrome.Paper,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "The stream didn't start. Try again, or pick another source.",
                color = PlayerChrome.Graphite,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            if (error.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    error.take(140),
                    color = PlayerChrome.Faint,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            val retryFocus = remember { FocusRequester() }
            val shape = RoundedCornerShape(999.dp)
            LaunchedEffect(television, error) {
                if (television) awaitTvFocus(retryFocus)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Try again",
                    color = PlayerChrome.Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(retryFocus)
                        .playerFocusCue(shape)
                        .clip(shape)
                        .background(PlayerChrome.Accent)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                )
                Text(
                    "Change source",
                    color = PlayerChrome.Paper,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = 0.22f),
                            shape = shape,
                        )
                        .clickable(onClick = onChangeSource)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                )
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
