// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.PlayerChrome

/** "Casting to Living Room TV" — falls back to "your TV" when the receiver has no name. */
internal fun castStatusHeadline(
    connecting: Boolean,
    warmReady: Boolean,
    buffering: Boolean,
    deviceName: String?,
): String {
    val tv = deviceName?.trim()?.takeIf { it.isNotEmpty() } ?: "your TV"
    return when {
        connecting && warmReady -> "Starting on $tv…"
        connecting -> "Warming stream…"
        buffering -> "Buffering on $tv"
        else -> "Casting to $tv"
    }
}

/**
 * The cast status card sits dead centre of the player: the whole screen in
 * theater / TV, the 16:9 video slot on the phone watch page (the rest of that
 * screen is the episode list, which must stay readable and tappable).
 */
internal fun castStatusFillsScreen(theater: Boolean, television: Boolean): Boolean =
    theater || television

/** Compact status line for AniFuse cast chrome / TalkBack. */
internal fun castTheaterStatusPill(
    connecting: Boolean,
    buffering: Boolean,
    isMovie: Boolean,
    episode: Int,
    title: String,
    warmReady: Boolean = false,
): String {
    val state = when {
        connecting && warmReady -> "Starting"
        connecting -> "Warming"
        buffering -> "Buffering"
        else -> "Casting"
    }
    val what = if (isMovie) title else "EP $episode · $title"
    return "$state · $what"
}

/**
 * Dock pills on phone cast theater (Plex glass). Mute stays cast-only —
 * Sources / Quality / Subs match local AniFuse chrome.
 */
internal fun castChromeDockLabels(
    showEpisodes: Boolean,
    qualityLabel: String,
    speedLabel: String,
    muted: Boolean,
): List<String> = buildList {
    if (showEpisodes) add("Episodes")
    add("Sources")
    add(qualityLabel)
    add("Subs")
    add(if (muted) "Unmute" else "Mute")
    add(speedLabel)
}

@Composable
internal fun CastStatusBadge(
    episode: Int,
    title: String,
    isMovie: Boolean,
    buffering: Boolean = false,
    connecting: Boolean = false,
    warmReady: Boolean = false,
    deviceName: String? = null,
    modifier: Modifier = Modifier,
) {
    // Flat monochrome card: #080808, #292929 hairline, 6dp corners. No glass.
    val shape = RoundedCornerShape(6.dp)
    val line = if (isMovie) title else "EP $episode · $title"
    Row(
        modifier = modifier
            .widthIn(max = 360.dp)
            .background(KittyMono.Black, shape)
            .border(1.dp, KittyMono.Line, shape)
            .clearAndSetSemantics {
                contentDescription = castStatusDescription(
                    buffering,
                    isMovie,
                    episode,
                    title,
                    connecting = connecting,
                    warmReady = warmReady,
                    deviceName = deviceName,
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.CastConnected,
            contentDescription = null,
            tint = KittyMono.White,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                castStatusHeadline(
                    connecting = connecting,
                    warmReady = warmReady,
                    buffering = buffering,
                    deviceName = deviceName,
                ),
                color = KittyMono.White,
                style = KittyType.cardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                line,
                color = KittyMono.Silver,
                style = KittyType.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Play / seek / mute / speed — larger hit targets while casting. */
@Composable
internal fun CastTransportRow(
    playing: Boolean,
    muted: Boolean,
    player: Player?,
    scrubbing: Boolean,
    scrubValue: Float,
    durationMs: Long,
    showEpisodes: Boolean,
    castUnavailable: String?,
    onCastUnavailable: (String) -> Unit,
    speedLabel: String,
    onPlayPause: () -> Unit,
    onMute: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onSpeed: () -> Unit,
    onEpisodes: () -> Unit,
    onSettings: () -> Unit,
    onExitTheater: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerCapsule {
            PillIcon(
                icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                description = if (playing) "Pause" else "Play",
                onClick = onPlayPause,
            )
            PillIcon(
                icon = if (muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                description = if (muted) "Unmute TV" else "Mute TV",
                onClick = onMute,
            )
            PillLabel(
                label = speedLabel,
                description = "Play speed",
                onClick = onSpeed,
            )
            LiveClockText(
                player = player,
                scrubbing = scrubbing,
                scrubValue = scrubValue,
                durationMs = durationMs,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        PlayerCapsule {
            PillIcon(
                icon = Icons.Outlined.Replay10,
                description = "Back 10 seconds",
                onClick = onSeekBack,
            )
            PillIcon(
                icon = Icons.Outlined.Forward10,
                description = "Forward 10 seconds",
                onClick = onSeekForward,
            )
            if (showEpisodes) {
                PillIcon(
                    icon = Icons.Outlined.VideoLibrary,
                    description = "Episodes",
                    onClick = onEpisodes,
                )
            }
            PillIcon(
                icon = Icons.Outlined.Settings,
                description = "Settings",
                onClick = onSettings,
            )
            PillIcon(
                icon = Icons.Outlined.FullscreenExit,
                description = "Exit full screen",
                onClick = onExitTheater,
            )
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier.size(48.dp),
            )
        }
    }
}
