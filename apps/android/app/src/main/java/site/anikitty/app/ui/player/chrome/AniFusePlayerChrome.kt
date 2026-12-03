// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Phone theater chrome. Flat black dock, white marks, no frosted pill.
 * The big play disc stays solid white. Cast, PiP and exit sit top-right.
 * Engine remains Media3.
 */
@Composable
internal fun AniFusePlayerChrome(
    title: String,
    episodeLine: String,
    statusPill: String,
    audioPill: String? = null,
    audioWarning: Boolean = false,
    onAudio: (() -> Unit)? = null,
    playing: Boolean,
    showCenterTransport: Boolean = true,
    speedLabel: String,
    qualityLabel: String,
    sleepLeft: String? = null,
    showEpisodes: Boolean,
    showPrevious: Boolean,
    showNext: Boolean,
    nextEpisodeNumber: Int? = null,
    castUnavailable: String?,
    onCastUnavailable: (String) -> Unit,
    player: Player?,
    scrubbing: Boolean,
    scrubValue: Float,
    durationMs: Long,
    skipTimes: SkipTimes,
    thumbnails: site.anikitty.app.data.servers.ThumbnailTrack?,
    mediaUrl: String?,
    mediaHeaders: Map<String, String> = emptyMap(),
    previewEngine: PreviewFrameEngine? = null,
    onBack: () -> Unit,
    onBackgroundTap: () -> Unit,
    backgroundTapsEnabled: Boolean = true,
    onLock: () -> Unit,
    onSettings: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    seekStepSeconds: Int = 10,
    onEpisodes: () -> Unit,
    onPrevious: () -> Unit,
    onSources: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onQuality: () -> Unit,
    onSubtitles: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSpeed: () -> Unit,
    onNext: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") castMode: Boolean = false,
    muted: Boolean = false,
    onMute: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") subsAgeHint: String? = null,
    onPip: (() -> Unit)? = null,
    onFullscreen: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
) {
    val reduced = prefersReducedMotion()
    val barAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.92f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "barAlpha",
    )
    val barShape = RoundedCornerShape(22.dp)
    val controlW = 36.dp

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Tapping the video while the chrome is up hides it. Keeping this
        // inside the chrome (not the stage gesture layer) lets the real
        // buttons above it receive their taps. The Up next card sits under
        // the chrome, so its own buttons need this layer out of the way.
        if (backgroundTapsEnabled) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { onBackgroundTap() } },
            )
        }
        val wide = maxWidth >= 700.dp
        val shortLandscape = maxWidth > maxHeight && maxHeight < 460.dp
        val playSize = when {
            wide -> 92.dp
            shortLandscape -> 66.dp
            else -> 76.dp
        }
        val playIcon = when {
            wide -> 44.dp
            shortLandscape -> 32.dp
            else -> 38.dp
        }
        val haloSize = playSize + if (wide) 46.dp else 36.dp
        val seekSize = if (wide) 60.dp else 50.dp
        val dockMax = if (wide) 760.dp else 10000.dp
        val dockVPad = if (shortLandscape) 8.dp else 12.dp
        // Cinematic scrims — white chrome stays legible over bright scenes.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(216.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.42f),
                            Color.Black.copy(alpha = 0.86f),
                        ),
                    ),
                ),
        )

        // Top row: back (left) · title · Cast/PiP/FS (right — v10 narrow layout)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Vjs10IconDisc(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = "Back",
                onClick = onBack,
                tint = Color.White,
            )
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (showEpisodes) Modifier.spacePress(onClick = onEpisodes) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = if (wide) 16.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (showEpisodes) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Choose episode",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                val speedPart = speedLabel.trim()
                    .takeIf { it.isNotEmpty() && it != "1×" && it != "1.0×" }
                val sleepPart = sleepLeft?.trim()?.takeIf { it.isNotEmpty() }
                // Homepage-preview chips: quality, episode, speed and state,
                // each with the little status dot.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 5.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerStatusChip(
                        label = qualityLabel.trim().ifBlank { "AUTO" },
                        dot = Color.White,
                    )
                    PlayerStatusChip(label = episodeLine.trim(), dot = Color.White)
                    if (speedPart != null) {
                        PlayerStatusChip(label = speedPart, dot = Color.White)
                    }
                    if (sleepPart != null) {
                        PlayerStatusChip(label = sleepPart, dot = Color.White)
                    }
                    if (!audioPill.isNullOrBlank() && onAudio != null) {
                        // Audio is a first-class control, not a Settings detour.
                        PlayerStatusChip(
                            label = "Audio · ${audioPill.trim()}" + if (audioWarning) " !" else "",
                            dot = Color.White,
                            onClick = onAudio,
                        )
                    }
                    if (statusPill.isNotBlank()) {
                        // The source/status chip is the fastest way back to
                        // Sources: tap it to switch provider, quality or audio.
                        PlayerStatusChip(
                            label = statusPill.trim(),
                            dot = Color.White,
                            onClick = onSources,
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier.size(40.dp),
            )
            if (onPip != null && wide) {
                Vjs10IconDisc(
                    icon = Icons.Outlined.PictureInPicture,
                    description = "Picture in picture",
                    onClick = onPip,
                    tint = Color.White,
                )
            }
            if (onFullscreen != null) {
                Vjs10IconDisc(
                    icon = Icons.Outlined.FullscreenExit,
                    description = "Exit full screen",
                    onClick = onFullscreen,
                    tint = Color.White,
                )
            }
            if (wide) {
                Vjs10IconDisc(
                    icon = Icons.Outlined.Lock,
                    description = "Lock controls",
                    onClick = onLock,
                    tint = Color.White,
                )
            }
            if (onDownload != null && wide) {
                Vjs10IconDisc(
                    icon = Icons.Outlined.Download,
                    description = "Download",
                    onClick = onDownload,
                    tint = Color.White,
                )
            }
        }

        // Center transport — one white disc between 10-second seeks.
        AnimatedVisibility(
            visible = showCenterTransport && !playing && !scrubbing,
            enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.9f),
            exit = fadeOut(tween(130)) + scaleOut(tween(150), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                SeekDisc(
                    icon = Icons.Outlined.Replay10,
                    description = "Back ${seekStepSeconds}s",
                    onClick = onSeekBack,
                    size = seekSize,
                )
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(haloSize)
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    )
                    Box(
                        Modifier
                            .size(haloSize - 24.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(playSize)
                            .clip(CircleShape)
                            .background(Color.White)
                            .spacePress(onClick = onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.Black,
                            modifier = Modifier
                                .size(playIcon)
                                .graphicsLayer { translationX = 2.dp.toPx() },
                        )
                    }
                }
                SeekDisc(
                    icon = Icons.Outlined.Forward10,
                    description = "Forward ${seekStepSeconds}s",
                    onClick = onSeekForward,
                    size = seekSize,
                )
            }
        }

        // Next episode stays one thumb away without crowding the transport bar.
        if (showNext) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 112.dp, end = 12.dp)
                    .flatPlayerDock(RoundedCornerShape(999.dp))
                    .spacePress(onClick = onNext)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    nextEpisodeNumber?.let { "Next E$it" } ?: "Next",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Outlined.SkipNext,
                    contentDescription = "Next episode",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Transport dock — scrubber on its own line, actions underneath.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = dockMax)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(horizontal = if (wide) 16.dp else 12.dp, vertical = dockVPad)
                .graphicsLayer { alpha = barAlpha }
                .flatPlayerDock(RoundedCornerShape(22.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveClockText(
                    player = player,
                    scrubbing = scrubbing,
                    scrubValue = scrubValue,
                    durationMs = durationMs,
                    currentOnly = true,
                    modifier = Modifier.padding(start = 6.dp),
                )
                LiveTimeline(
                    player = player,
                    scrubbing = scrubbing,
                    scrubValue = scrubValue,
                    durationMs = durationMs,
                    skipTimes = skipTimes,
                    thumbnails = thumbnails,
                    mediaUrl = mediaUrl,
                    mediaHeaders = mediaHeaders,
                    previewEngine = previewEngine,
                    onScrub = onScrub,
                    onScrubFinished = onScrubFinished,
                    showClock = false,
                    thinScrubber = false,
                    vjsScrubber = true,
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .padding(horizontal = 6.dp),
                )
                LiveClockText(
                    player = player,
                    scrubbing = scrubbing,
                    scrubValue = scrubValue,
                    durationMs = durationMs,
                    remainingOnly = true,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Vjs10BarIcon(
                    icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    description = if (playing) "Pause" else "Play",
                    onClick = onPlayPause,
                    width = 52.dp,
                    iconSize = 26.dp,
                    opticalPlayNudge = !playing,
                )
                Vjs10BarIcon(
                    icon = Icons.Outlined.Replay10,
                    description = "Back ${seekStepSeconds}s",
                    onClick = onSeekBack,
                )
                Vjs10BarIcon(
                    icon = Icons.Outlined.Forward10,
                    description = "Forward ${seekStepSeconds}s",
                    onClick = onSeekForward,
                )
                if (showPrevious && wide) {
                    Vjs10BarIcon(
                        icon = Icons.Outlined.SkipPrevious,
                        description = "Previous episode",
                        onClick = onPrevious,
                    )
                }
                if (showEpisodes) {
                    Vjs10BarIcon(
                        icon = Icons.Outlined.VideoLibrary,
                        description = "Episodes",
                        onClick = onEpisodes,
                    )
                }
                Vjs10BarIcon(
                    icon = Icons.Outlined.SwapHoriz,
                    description = "Sources",
                    onClick = onSources,
                )
                Vjs10BarIcon(
                    icon = Icons.Outlined.ClosedCaption,
                    description = "Subtitles",
                    onClick = onSubtitles,
                )
                if (onMute != null) {
                    Vjs10BarIcon(
                        icon = if (muted) {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        },
                        description = if (muted) "Unmute" else "Mute",
                        onClick = onMute,
                    )
                }
                Spacer(Modifier.weight(1f))
                Vjs10BarIcon(
                    icon = Icons.Outlined.Settings,
                    description = "Settings",
                    onClick = onSettings,
                )
            }
        }
    }
}

/** Whether the Plex-style transport should show previous / next episode discs. */
internal fun chromeShowsPreviousEpisode(showEpisodes: Boolean, episode: Int): Boolean =
    showEpisodes && episode > 1

internal fun chromeShowsNextEpisode(showNext: Boolean): Boolean = showNext

@Composable
private fun Vjs10BarIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    width: Dp = 36.dp,
    iconSize: Dp = 22.dp,
    opticalPlayNudge: Boolean = false,
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier
                .size(iconSize)
                .then(
                    if (opticalPlayNudge) {
                        Modifier.graphicsLayer { translationX = 1.5.dp.toPx() }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

@Composable
private fun Vjs10IconDisc(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color,
    size: Dp = 40.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .flatPlayerDock(CircleShape)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Round glass twin used either side of the big play disc. */
@Composable
private fun SeekDisc(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 52.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .flatPlayerDock(CircleShape)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(if (size >= 58.dp) 28.dp else 24.dp),
        )
    }
}

/** Tiny homepage-style chip with a status dot. */
@Composable
private fun PlayerStatusChip(
    label: String,
    dot: Color,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .flatPlayerDock(RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(dot),
        )
        Text(
            label,
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        if (onClick != null) {
            Text(
                "›",
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Solid black chrome. No frost, no sheen. */
private fun Modifier.flatPlayerDock(shape: Shape): Modifier = this
    .clip(shape)
    .background(Color.Black)
    .border(0.5.dp, Color.White.copy(alpha = 0.28f), shape)

/**
 * Controls for the 16:9 phone stage, laid flat under the video as in the
 * approved watch preview: a full-width seek bar (green played part, white
 * thumb), the clock, then one solid black control row between hairlines.
 * Fullscreen is a button, not the default layout.
 */
@Composable
internal fun PortraitStageDock(
    playing: Boolean,
    positionMs: Long,
    durationMs: Long,
    seekStepSeconds: Int,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onNext: (() -> Unit)?,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val hairline = site.anikitty.app.ui.theme.KittyMono.Line
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        FlatScrubber(
            fraction = fraction,
            enabled = durationMs > 0L,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "${formatPlayerClock(positionMs)} / ${formatPlayerClock(durationMs)}",
            color = site.anikitty.app.ui.theme.KittyMono.Silver,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp),
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DockIcon(
                icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                description = if (playing) "Pause" else "Play",
                onClick = onPlayPause,
                iconSize = 28.dp,
            )
            DockIcon(
                icon = when (seekStepSeconds) {
                    5 -> Icons.Rounded.Replay5
                    30 -> Icons.Rounded.Replay30
                    else -> Icons.Rounded.Replay10
                },
                description = "Back $seekStepSeconds seconds",
                onClick = onSeekBack,
            )
            DockIcon(
                icon = when (seekStepSeconds) {
                    5 -> Icons.Rounded.Forward5
                    30 -> Icons.Rounded.Forward30
                    else -> Icons.Rounded.Forward10
                },
                description = "Forward $seekStepSeconds seconds",
                onClick = onSeekForward,
            )
            if (onNext != null) {
                DockIcon(
                    icon = Icons.Outlined.SkipNext,
                    description = "Next episode",
                    onClick = onNext,
                )
            }
            DockIcon(
                icon = Icons.Rounded.Fullscreen,
                description = "Fullscreen",
                onClick = onFullscreen,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))
    }
}

@Composable
private fun DockIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 26.dp,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .spacePress(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun FlatScrubber(
    fraction: Float,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = fraction.coerceIn(0f, 1f)
    val track = RoundedCornerShape(999.dp)
    BoxWithConstraints(
        modifier
            .height(22.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun at(x: Float): Float {
                        val width = size.width.toFloat()
                        if (width <= 0f) return 0f
                        return (x / width).coerceIn(0f, 1f)
                    }
                    var latest = at(down.position.x)
                    onScrub(latest)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume()
                        latest = at(change.position.x)
                        onScrub(latest)
                    }
                    onScrubFinished(latest)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = 12.dp
        val travel = (maxWidth - thumb).coerceAtLeast(0.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(track)
                .background(Color.White.copy(alpha = 0.24f)),
        )
        Box(
            Modifier
                .fillMaxWidth(shown)
                .height(3.dp)
                .clip(track)
                .background(site.anikitty.app.ui.theme.KittyGreen),
        )
        Box(
            Modifier
                .padding(start = travel * shown)
                .size(thumb)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
