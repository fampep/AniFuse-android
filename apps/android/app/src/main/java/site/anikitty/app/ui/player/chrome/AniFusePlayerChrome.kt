// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import site.anikitty.app.data.pair.PhoneRemoteGate
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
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
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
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
import androidx.compose.ui.unit.coerceIn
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
    titleLogoUrl: String? = null,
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
    onQuality: () -> Unit,
    onSubtitles: () -> Unit,
    onSpeed: () -> Unit,
    /** Long-press the speed pill: back to 1×. */
    onSpeedReset: (() -> Unit)? = null,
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
    /** "Skip intro" etc. while a skip marker is active; shown in the bottom bar. */
    skipLabel: String? = null,
    onSkip: (() -> Unit)? = null,
) {
    val reduced = prefersReducedMotion()
    // Tap the clock to swap total duration for time remaining.
    var showRemaining by rememberSaveable { mutableStateOf(false) }
    val barAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.92f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "barAlpha",
    )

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
        val narrow = maxWidth < 480.dp
        val shortLandscape = maxWidth > maxHeight && maxHeight < 460.dp
        val playSize = when {
            wide -> 56.dp
            shortLandscape -> 44.dp
            else -> 48.dp
        }
        val playIcon = when {
            wide -> 44.dp
            shortLandscape -> 32.dp
            else -> 38.dp
        }
        val seekSize = if (wide) 44.dp else 36.dp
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

        // Top row (approved fullscreen spec): back, title over
        // "S1 · EP n · …", then cast, PiP, captions, settings and the
        // outlined quality pill on the right. Flat white marks, no discs.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlatTopIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (!titleLogoUrl.isNullOrBlank()) {
                    coil.compose.AsyncImage(
                        model = titleLogoUrl,
                        contentDescription = title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier
                            .height(if (wide) 32.dp else 26.dp)
                            .then(
                                if (showEpisodes) Modifier.spacePress(onClick = onEpisodes) else Modifier,
                            ),
                    )
                } else {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (wide) 22.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.then(
                        if (showEpisodes) Modifier.spacePress(onClick = onEpisodes) else Modifier,
                    ),
                )
                }
                // Spec subtitle: "S1 · EP n · episode title" (season only when
                // the caller knows it). Speed/sleep/audio warnings append only
                // when they are actually active.
                val speedPart = speedLabel.trim()
                    .takeIf { it.isNotEmpty() && it != "1×" && it != "1.0×" }
                val sleepPart = sleepLeft?.trim()?.takeIf { it.isNotEmpty() }
                val meta = listOfNotNull(
                    episodeLine.trim().takeIf { it.isNotEmpty() },
                    // Which source is playing (Nero, Lunar, …). The cast pill
                    // carries a longer sentence, so only a short name fits here.
                    statusPill.trim().takeIf { it.isNotEmpty() && it != "Player" && it.length <= 24 },
                    speedPart,
                    sleepPart,
                    audioPill?.trim()?.takeIf { audioWarning && it.isNotEmpty() }?.let { "Audio · $it !" },
                ).joinToString(" · ")
                Text(
                    meta,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .then(
                            if (audioWarning && onAudio != null) {
                                Modifier.spacePress(onClick = onAudio)
                            } else if (showEpisodes) {
                                Modifier.spacePress(onClick = onEpisodes)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
            Spacer(Modifier.width(8.dp))
            // Quiet top row: cast (system route picker), captions, and one
            // overflow for everything else.
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier.size(48.dp),
            )
            FlatTopIcon(Icons.Outlined.ClosedCaption, "Subtitles", onSubtitles)
            PlayerOverflowButton(
                items = playerOverflowItems(
                    hasPip = onPip != null,
                    hasDownload = onDownload != null,
                    hasFullscreen = onFullscreen != null,
                ),
                onPick = { item ->
                    when (item) {
                        PlayerOverflowItem.Remote -> PhoneRemoteGate.open = true
                        PlayerOverflowItem.Pip -> onPip?.invoke()
                        PlayerOverflowItem.Settings -> onSettings()
                        PlayerOverflowItem.Lock -> onLock()
                        PlayerOverflowItem.Download -> onDownload?.invoke()
                        PlayerOverflowItem.ExitFullscreen -> onFullscreen?.invoke()
                    }
                },
            )
        }

        // Centre transport: flat white -10 / play-pause / +10, no glass.
        AnimatedVisibility(
            visible = showCenterTransport && !scrubbing,
            enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.9f),
            exit = fadeOut(tween(130)) + scaleOut(tween(150), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (wide) 72.dp else 56.dp),
            ) {
                FlatCenterIcon(
                    icon = seekBackIcon(seekStepSeconds),
                    description = "Back ${seekStepSeconds}s",
                    onClick = onSeekBack,
                    iconSize = seekSize,
                )
                FlatCenterIcon(
                    icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    description = if (playing) "Pause" else "Play",
                    onClick = onPlayPause,
                    iconSize = playSize,
                    ring = true,
                )
                FlatCenterIcon(
                    icon = seekForwardIcon(seekStepSeconds),
                    description = "Forward ${seekStepSeconds}s",
                    onClick = onSeekForward,
                    iconSize = seekSize,
                )
            }
        }

        // Seek line + timestamps, then one flat black pill bar.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = dockMax)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(horizontal = if (wide) 24.dp else 16.dp, vertical = dockVPad)
                .graphicsLayer { alpha = barAlpha },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (skipLabel != null && onSkip != null) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .spacePress(onClick = onSkip)
                        .padding(start = 12.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.SkipNext,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                    )
                    Text(skipLabel, color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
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
                thinScrubber = true,
                vjsScrubber = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Intro chapter: the scrubber cuts notches at its edges; the
                // label sits under the start of the chapter like the spec.
                val intro = skipTimes.intro
                if (intro != null && durationMs > 0) {
                    val frac = (intro.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    Text(
                        "Intro",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier
                            .width(48.dp)
                            // Keep the label clear of both edges. On a very
                            // narrow player the upper bound can fall below the
                            // left keep-out, so clamp it before coerceIn (an
                            // empty range would throw).
                            .offset(
                                x = (maxWidth * frac - 24.dp)
                                    .coerceIn(56.dp, (maxWidth - 104.dp).coerceAtLeast(56.dp)),
                                y = 2.dp,
                            ),
                    )
                }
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
                )
                Spacer(Modifier.weight(1f))
                // Tap the clock to swap total duration for time remaining.
                if (showRemaining) {
                    LiveClockText(
                        player = player,
                        scrubbing = scrubbing,
                        scrubValue = scrubValue,
                        durationMs = durationMs,
                        remainingOnly = true,
                        modifier = Modifier.spacePress { showRemaining = false },
                    )
                } else {
                    Text(
                        formatPlayerClock(durationMs),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .spacePress { showRemaining = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (shortLandscape) 44.dp else 52.dp)
                    .flatPlayerDock(RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Quick settings on the left, episode actions on the right.
                DockPill(
                    speedLabel.trim().ifBlank { "1×" },
                    onClick = onSpeed,
                    icon = Icons.Outlined.Speed,
                    onLongClick = onSpeedReset,
                )
                DockPill(
                    qualityLabel.trim().ifBlank { "Auto" },
                    onClick = onQuality,
                    icon = Icons.Outlined.Tune,
                )
                if (!narrow) {
                    DockPill("Subs", onClick = onSubtitles, icon = Icons.Outlined.Subtitles)
                }
                Spacer(Modifier.weight(1f))
                if (showEpisodes) {
                    DockPill("Episodes", onClick = onEpisodes, icon = Icons.Outlined.VideoLibrary)
                }
                if (showNext) {
                    DockPill(
                        nextEpisodeNumber?.let { "Next EP $it" } ?: "Next",
                        onClick = onNext,
                        icon = Icons.Outlined.SkipNext,
                        accent = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun FlatTopIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun FlatCenterIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    /** The play button sits inside a thin white ring. */
    ring: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(iconSize + if (ring) 28.dp else 16.dp)
            .then(
                if (ring) {
                    Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                } else {
                    Modifier
                },
            )
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun DockPill(
    label: String,
    onClick: () -> Unit,
    trailing: ImageVector? = null,
    icon: ImageVector? = null,
    /** "Next episode" is the one green pill. */
    accent: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val tint = if (accent) site.anikitty.app.ui.theme.KittyGreen else Color.White
    Row(
        modifier = Modifier
            .spacePress(onClick = onClick, onLongClick = onLongClick)
            .clip(RoundedCornerShape(999.dp))
            .border(
                1.dp,
                if (accent) tint.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.32f),
                RoundedCornerShape(999.dp),
            )
            .padding(start = if (icon != null) 12.dp else 16.dp, end = if (trailing != null) 10.dp else 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(end = 6.dp).size(18.dp))
        }
        Text(label, color = tint, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        if (trailing != null) {
            Icon(trailing, contentDescription = null, tint = tint, modifier = Modifier.padding(start = 4.dp).size(20.dp))
        }
    }
}

internal fun seekBackIcon(step: Int): ImageVector = when (step) {
    5 -> Icons.Rounded.Replay5
    30 -> Icons.Rounded.Replay30
    else -> Icons.Rounded.Replay10
}

internal fun seekForwardIcon(step: Int): ImageVector = when (step) {
    5 -> Icons.Rounded.Forward5
    30 -> Icons.Rounded.Forward30
    else -> Icons.Rounded.Forward10
}

/** Whether the Plex-style transport should show previous / next episode discs. */
internal fun chromeShowsPreviousEpisode(showEpisodes: Boolean, episode: Int): Boolean =
    showEpisodes && episode > 1

internal fun chromeShowsNextEpisode(showNext: Boolean): Boolean = showNext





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
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onFullscreen: () -> Unit,
    qualityLabel: String,
    onQuality: () -> Unit,
    castUnavailable: String?,
    onCastUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
    bufferedFraction: Float = 0f,
    /** Sideways split: the clock moves into the button row when there is room. */
    compact: Boolean = false,
) {
    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val hairline = site.anikitty.app.ui.theme.KittyMono.Line
    // Tap the clock to swap the total for time remaining, same as fullscreen.
    var showRemaining by rememberSaveable { mutableStateOf(false) }
    val remaining = (durationMs - positionMs).coerceAtLeast(0L)
    val clock = if (showRemaining) {
        "${formatPlayerClock(positionMs)} / -${formatPlayerClock(remaining)}"
    } else {
        "${formatPlayerClock(positionMs)} / ${formatPlayerClock(durationMs)}"
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val inlineClock = dockClockInline(compact, maxWidth.value)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        FlatScrubber(
            fraction = fraction,
            buffered = bufferedFraction,
            enabled = durationMs > 0L,
            durationMs = durationMs,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!inlineClock) {
            Text(
                clock,
                color = site.anikitty.app.ui.theme.KittyMono.Silver,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .spacePress { showRemaining = !showRemaining }
                    .padding(start = 14.dp, top = 6.dp, bottom = 10.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DockIcon(
                icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                description = if (playing) "Pause" else "Play",
                onClick = onPlayPause,
                iconSize = 26.dp,
            )
            DockIcon(
                icon = seekBackIcon(seekStepSeconds),
                description = "Back $seekStepSeconds seconds",
                onClick = onSeekBack,
            )
            DockIcon(
                icon = seekForwardIcon(seekStepSeconds),
                description = "Forward $seekStepSeconds seconds",
                onClick = onSeekForward,
            )
            if (inlineClock) {
                Text(
                    clock,
                    color = site.anikitty.app.ui.theme.KittyMono.Silver,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.spacePress { showRemaining = !showRemaining },
                )
            }
            // Same marks as fullscreen: cast, outlined quality pill, fullscreen.
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier.size(48.dp),
            )
            Text(
                qualityLabel.trim().ifBlank { "Auto" },
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .spacePress(onClick = onQuality)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            )
            DockIcon(
                icon = Icons.Outlined.Tv,
                description = "TV remote",
                onClick = { PhoneRemoteGate.open = true },
            )
            DockIcon(
                icon = Icons.Rounded.Fullscreen,
                description = "Fullscreen",
                onClick = onFullscreen,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))
    }
    }
}

/** The compact (sideways) dock puts the clock in the button row only when the row is wide enough. */
internal fun dockClockInline(compact: Boolean, widthDp: Float): Boolean = compact && widthDp >= 460f

@Composable
private fun DockIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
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
    buffered: Float = 0f,
    enabled: Boolean,
    durationMs: Long = 0L,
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
            }
            .semantics {
                // The portrait seek bar is the phone's primary one — give
                // TalkBack the same description, range and set actions as the
                // fullscreen glass scrubber.
                contentDescription = seekBarDescription(shown, durationMs)
                progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                setProgress { value ->
                    if (!enabled || durationMs <= 0L) return@setProgress false
                    val next = value.coerceIn(0f, 1f)
                    onScrub(next)
                    onScrubFinished(next)
                    true
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = 14.dp
        val travel = (maxWidth - thumb).coerceAtLeast(0.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(track)
                .background(Color.White.copy(alpha = 0.28f)),
        )
        // Grey buffered rail, same as the fullscreen seek line.
        Box(
            Modifier
                .width(travel * buffered.coerceIn(0f, 1f))
                .height(3.dp)
                .clip(track)
                .background(Color.White.copy(alpha = 0.42f)),
        )
        Box(
            Modifier
                .width(travel * shown)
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

/** Entries in the player's overflow menu, in display order. */
internal enum class PlayerOverflowItem(val label: String) {
    Remote("TV remote"),
    Pip("Picture in picture"),
    Settings("Player settings"),
    Lock("Lock controls"),
    Download("Download episode"),
    ExitFullscreen("Exit full screen"),
}

/** Overflow entries; ones without an action on this device are left out. */
internal fun playerOverflowItems(
    hasPip: Boolean,
    hasDownload: Boolean,
    hasFullscreen: Boolean,
): List<PlayerOverflowItem> = buildList {
    add(PlayerOverflowItem.Settings)
    if (hasPip) add(PlayerOverflowItem.Pip)
    add(PlayerOverflowItem.Remote)
    if (hasDownload) add(PlayerOverflowItem.Download)
    add(PlayerOverflowItem.Lock)
    if (hasFullscreen) add(PlayerOverflowItem.ExitFullscreen)
}

private fun overflowIcon(item: PlayerOverflowItem): ImageVector = when (item) {
    PlayerOverflowItem.Remote -> Icons.Outlined.Tv
    PlayerOverflowItem.Pip -> Icons.Outlined.PictureInPicture
    PlayerOverflowItem.Settings -> Icons.Outlined.Settings
    PlayerOverflowItem.Lock -> Icons.Outlined.Lock
    PlayerOverflowItem.Download -> Icons.Outlined.Download
    PlayerOverflowItem.ExitFullscreen -> Icons.Outlined.FullscreenExit
}

@Composable
private fun PlayerOverflowButton(
    items: List<PlayerOverflowItem>,
    onPick: (PlayerOverflowItem) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FlatTopIcon(Icons.Outlined.MoreVert, "More options", onClick = { open = true })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(6.dp),
            containerColor = Color(0xFF101010),
            border = BorderStroke(1.dp, Color(0xFF292929)),
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(item.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    },
                    leadingIcon = {
                        Icon(overflowIcon(item), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    },
                    onClick = {
                        open = false
                        onPick(item)
                    },
                )
            }
        }
    }
}
