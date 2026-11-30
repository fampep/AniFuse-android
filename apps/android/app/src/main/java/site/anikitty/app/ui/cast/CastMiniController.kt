// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.cast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import site.anikitty.app.cast.CastAwayBinge
import site.anikitty.app.cast.CastAwayTickAction
import site.anikitty.app.cast.CastLifetime
import site.anikitty.app.cast.CastNowPlaying
import site.anikitty.app.cast.CastNowPlayingSnapshot
import site.anikitty.app.cast.castAwayShowNext
import site.anikitty.app.cast.castAwayShowSkipChip
import site.anikitty.app.cast.castMiniEpisodeLine
import site.anikitty.app.cast.castMiniProgressFraction
import site.anikitty.app.cast.castMiniSeekTarget
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.ui.components.StageProgressBar
import site.anikitty.app.ui.player.glassSkipLabel
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Persistent Cast remote — glass capsule above KittyDock while the user
 * browses. Tapping the art/title returns to cast theater. Skip Intro + Next
 * EP binge without reopening the player.
 */
@Composable
fun CastMiniControllerHost(
    visible: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = prefersReducedMotion()
    val snapshot = CastNowPlaying.snapshot
    val context = LocalContext.current
    val playerPrefs = remember {
        context.getSharedPreferences("anikitty_player", android.content.Context.MODE_PRIVATE)
    }

    LaunchedEffect(visible, snapshot?.anilistId, snapshot?.episode) {
        if (!visible) return@LaunchedEffect
        while (true) {
            val helper = CastLifetime.current()
            if (helper == null) {
                CastNowPlaying.clear()
                break
            }
            CastNowPlaying.tickFromHelper(helper)
            val live = CastNowPlaying.snapshot
            if (live != null && !helper.hasScreen()) {
                val autoSkip = playerPrefs.getBoolean("auto_skip", false)
                val autoNext = playerPrefs.getBoolean("auto_next", true)
                val host = helper.playingItem?.url?.let { playableHost(it) }?.ifBlank { null }
                when (
                    val action = CastAwayBinge.tick(
                        positionMs = live.positionMs,
                        durationMs = live.durationMs,
                        autoSkip = autoSkip,
                        autoNext = autoNext,
                        playingHost = host,
                    )
                ) {
                    is CastAwayTickAction.SeekSkip -> {
                        helper.seekTo(action.endMs)
                        CastNowPlaying.updateTransport(
                            playing = live.playing,
                            positionMs = action.endMs,
                            durationMs = live.durationMs,
                            muted = live.muted,
                            buffering = live.buffering,
                        )
                    }
                    CastAwayTickAction.AdvanceNext -> {
                        CastAwayBinge.requestNext()
                    }
                    else -> Unit
                }
            }
            delay(450)
        }
    }

    AnimatedVisibility(
        visible = visible && snapshot != null,
        enter = if (reduced) {
            fadeIn(snap())
        } else {
            fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = 380f,
                    ),
                ) { it / 2 }
        },
        exit = if (reduced) {
            fadeOut(snap())
        } else {
            fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                slideOutVertically(
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = 420f,
                    ),
                ) { it / 3 }
        },
        modifier = modifier,
    ) {
        val live = snapshot
        if (live != null) {
            CastMiniControllerBar(
                snapshot = live,
                skipKind = CastAwayBinge.activeSkipKind,
                showNext = castAwayShowNext(
                    isMovie = live.isMovie,
                    hasNext = CastAwayBinge.hasNext,
                    queueBusy = CastAwayBinge.queueBusy,
                ),
                queueBusy = CastAwayBinge.queueBusy,
                onExpand = onExpand,
                onPlayPause = {
                    val helper = CastLifetime.current() ?: return@CastMiniControllerBar
                    if (live.playing) helper.pause() else helper.play()
                    CastNowPlaying.updateTransport(
                        playing = !live.playing,
                        positionMs = live.positionMs,
                        durationMs = live.durationMs,
                        muted = live.muted,
                        buffering = live.buffering,
                    )
                },
                onSeekBack = {
                    val helper = CastLifetime.current() ?: return@CastMiniControllerBar
                    val target = castMiniSeekTarget(live.positionMs, live.durationMs, -10_000L)
                    helper.seekTo(target)
                    CastNowPlaying.updateTransport(
                        playing = live.playing,
                        positionMs = target,
                        durationMs = live.durationMs,
                        muted = live.muted,
                        buffering = live.buffering,
                    )
                },
                onSeekForward = {
                    val helper = CastLifetime.current() ?: return@CastMiniControllerBar
                    val target = castMiniSeekTarget(live.positionMs, live.durationMs, 10_000L)
                    helper.seekTo(target)
                    CastNowPlaying.updateTransport(
                        playing = live.playing,
                        positionMs = target,
                        durationMs = live.durationMs,
                        muted = live.muted,
                        buffering = live.buffering,
                    )
                },
                onMute = {
                    val helper = CastLifetime.current() ?: return@CastMiniControllerBar
                    val next = !live.muted
                    helper.setTvMuted(next)
                    CastNowPlaying.updateTransport(
                        playing = live.playing,
                        positionMs = live.positionMs,
                        durationMs = live.durationMs,
                        muted = next,
                        buffering = live.buffering,
                    )
                },
                onSkipSegment = {
                    val helper = CastLifetime.current() ?: return@CastMiniControllerBar
                    val end = CastAwayBinge.skipActive(live.positionMs) ?: return@CastMiniControllerBar
                    helper.seekTo(end)
                    CastNowPlaying.updateTransport(
                        playing = live.playing,
                        positionMs = end,
                        durationMs = live.durationMs,
                        muted = live.muted,
                        buffering = live.buffering,
                    )
                },
                onNextEpisode = {
                    CastAwayBinge.requestNext()
                },
                onStop = {
                    CastLifetime.current()?.endSession()
                    CastNowPlaying.clear()
                },
            )
        }
    }
}

@Composable
internal fun CastMiniControllerBar(
    snapshot: CastNowPlayingSnapshot,
    skipKind: String?,
    showNext: Boolean,
    queueBusy: Boolean,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onMute: () -> Unit,
    onSkipSegment: () -> Unit,
    onNextEpisode: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(22.dp)
    val progress = castMiniProgressFraction(snapshot.positionMs, snapshot.durationMs)
    val episodeLine = if (queueBusy) {
        if (snapshot.isMovie) "Loading next…" else "Queuing EP ${snapshot.episode + 1}"
    } else {
        castMiniEpisodeLine(snapshot.isMovie, snapshot.episode, snapshot.buffering)
    }
    val showSkip = castAwayShowSkipChip(skipKind)
    val talkBack = buildString {
        append(if (snapshot.playing) "Playing" else "Paused")
        append(" on TV. ")
        append(snapshot.title)
        if (!snapshot.isMovie) append(", episode ${snapshot.episode}")
        if (showSkip && skipKind != null) append(". ${glassSkipLabel(skipKind)} available")
        if (showNext) append(". Next episode available")
        append(". Tap to return to cast theater.")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 6.dp)
            .semantics(mergeDescendants = false) { }
            .clearAndSetSemantics { contentDescription = talkBack },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .kittyFloatingChrome(shape = shape, elevation = 18.dp)
                .padding(bottom = 4.dp),
        ) {
            StageProgressBar(
                fraction = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(top = 10.dp),
                barHeight = 3.dp,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                            onExpand()
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                            ),
                        )
                        .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                ) {
                    if (!snapshot.coverImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = snapshot.coverImageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.CastConnected,
                            contentDescription = null,
                            tint = palette.text,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "ON TV",
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                    )
                    Text(
                        snapshot.title,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        episodeLine,
                        color = palette.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(4.dp))
                CastMiniIcon(
                    icon = Icons.Outlined.Replay10,
                    description = "Back 10 seconds",
                    onClick = {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        onSeekBack()
                    },
                )
                CastMiniIcon(
                    icon = if (snapshot.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    description = if (snapshot.playing) "Pause" else "Play",
                    onClick = {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                        onPlayPause()
                    },
                )
                CastMiniIcon(
                    icon = Icons.Outlined.Forward10,
                    description = "Forward 10 seconds",
                    onClick = {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        onSeekForward()
                    },
                )
                if (showNext) {
                    CastMiniIcon(
                        icon = Icons.Outlined.SkipNext,
                        description = "Next episode",
                        onClick = {
                            KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                            onNextEpisode()
                        },
                    )
                }
                CastMiniIcon(
                    icon = if (snapshot.muted) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    description = if (snapshot.muted) "Unmute TV" else "Mute TV",
                    onClick = {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                        onMute()
                    },
                )
                CastMiniIcon(
                    icon = Icons.Outlined.Close,
                    description = "Stop casting",
                    onClick = {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                        onStop()
                    },
                )
            }
            AnimatedVisibility(
                visible = showSkip && skipKind != null,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)),
            ) {
                val kind = skipKind ?: return@AnimatedVisibility
                Text(
                    glassSkipLabel(kind),
                    color = palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 10.dp)
                        .kittyGlassRail(shape = RoundedCornerShape(14.dp), elevation = 6.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                                onSkipSegment()
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .semantics {
                            contentDescription = glassSkipLabel(kind)
                            role = Role.Button
                        },
                )
            }
        }
    }
}

@Composable
private fun CastMiniIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .kittyGlassRail(shape = CircleShape, elevation = 0.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = palette.text,
            modifier = Modifier.size(20.dp),
        )
    }
}
