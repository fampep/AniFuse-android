// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.awaitPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import kotlinx.coroutines.delay
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.stageFrosted
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittySans
import site.anikitty.app.ui.theme.KittyTransition
import site.anikitty.app.ui.theme.kittyStateSpec
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Phone theater chrome, drawn like the video.js v10 default skin.
 *
 * One translucent pill bar sits 8dp in from the edges: play, volume with its
 * slider, the elapsed time, the seek line, then subtitles and full screen.
 * The centre holds play or pause in a solid white pill with the two seek
 * pills beside it. The title is plain text top-left and the secondary
 * controls float as a small pill top-right. Scrims fall off smoothly above
 * and below. Engine remains Media3.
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
    /**
     * Provider that resolved the stream playing right now. Shown next to the
     * quality label and re-read on every failover, so a source swap is visible.
     * Tapping it opens the Sources sheet.
     */
    sourceLabel: String? = null,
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
    // The clock shows the elapsed time alone; a tap brings up the time left.
    var showRemaining by rememberSaveable { mutableStateOf(false) }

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
        // Scrims: the v10 control gradients. They fall off smoothly, so there is
        // no hard line where they end.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(maxOf(maxHeight * 0.4f, 160.dp))
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.25f to Color.Black.copy(alpha = 0.46f),
                        0.50f to Color.Black.copy(alpha = 0.28f),
                        0.75f to Color.Black.copy(alpha = 0.09f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxOf(maxHeight * 0.5f, 240.dp))
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.25f to Color.Black.copy(alpha = 0.09f),
                        0.50f to Color.Black.copy(alpha = 0.30f),
                        0.75f to Color.Black.copy(alpha = 0.51f),
                        1f to Color.Black.copy(alpha = 0.60f),
                    ),
                ),
        )

        // Title: plain text top-left, the way the skin shows it. The secondary
        // controls float as a small pill at the top right.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(start = 8.dp, end = 8.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VjsButton(icon = V3Icons.Back, description = "Back", onClick = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .then(
                        when {
                            audioWarning && onAudio != null -> Modifier.spacePress(onClick = onAudio)
                            showEpisodes -> Modifier.spacePress(onClick = onEpisodes)
                            else -> Modifier
                        },
                    ),
            ) {
                // Speed, sleep and a short source name sit under the title so a
                // long show name is not cut off by them.
                val speedPart = speedLabel.trim()
                    .takeIf { it.isNotEmpty() && it != "1×" && it != "1.0×" }
                val sleepPart = sleepLeft?.trim()?.takeIf { it.isNotEmpty() }
                val meta = listOfNotNull(
                    episodeLine.trim().takeIf { title.trim().isNotEmpty() && it.isNotEmpty() },
                    statusPill.trim().takeIf { it.isNotEmpty() && it != "Player" && it.length <= 24 },
                    speedPart,
                    sleepPart,
                    audioPill?.trim()?.takeIf { audioWarning && it.isNotEmpty() }?.let { "Audio · $it" },
                ).joinToString(" · ")
                if (!titleLogoUrl.isNullOrBlank()) {
                    coil.compose.AsyncImage(
                        model = titleLogoUrl,
                        contentDescription = title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.height(if (wide) 32.dp else 26.dp),
                    )
                } else {
                    val headline = title.trim().ifEmpty { episodeLine.trim() }
                    if (headline.isNotEmpty()) {
                        Text(
                            text = headline,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight(500),
                            fontFamily = KittySans,
                            letterSpacing = (-0.2).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(shadow = ChromeTextShadow),
                        )
                    }
                }
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight(500),
                        fontFamily = KittySans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(shadow = ChromeTextShadow),
                    )
                }
            }
            // Secondary group: picture-in-picture, cast (system route picker)
            // and one overflow for everything else.
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .vjsSurface(RoundedCornerShape(999.dp))
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onPip != null) {
                    VjsButton(
                        icon = V3Icons.PictureInPicture,
                        description = "Picture in picture",
                        onClick = { onPip.invoke() },
                    )
                }
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    // The real MediaRouteButton stays the tap target; it is drawn
                    // transparent so the cast mark is the one that shows.
                    CastRouteButton(
                        unavailable = castUnavailable,
                        onUnavailable = onCastUnavailable,
                        modifier = Modifier.alpha(0f),
                    )
                    Icon(
                        V3Icons.Cast,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                PlayerOverflowButton(
                    items = playerOverflowItems(
                        hasPip = onPip != null,
                        hasDownload = onDownload != null,
                        hasFullscreen = onFullscreen != null,
                    ).filter { item ->
                        // Episode actions only appear when this show actually has them.
                        when (item) {
                            PlayerOverflowItem.Episodes -> showEpisodes
                            PlayerOverflowItem.Next -> showNext
                            else -> true
                        }
                    },
                    onPick = { item ->
                        when (item) {
                            PlayerOverflowItem.Remote -> PhoneRemoteGate.open = true
                            PlayerOverflowItem.Pip -> onPip?.invoke()
                            PlayerOverflowItem.Settings -> onSettings()
                            PlayerOverflowItem.Speed -> onSpeed()
                            PlayerOverflowItem.Episodes -> onEpisodes()
                            PlayerOverflowItem.Next -> onNext()
                            PlayerOverflowItem.Lock -> onLock()
                            PlayerOverflowItem.Download -> onDownload?.invoke()
                            PlayerOverflowItem.ExitFullscreen -> onFullscreen?.invoke()
                        }
                    },
                )
            }
        }

        // Centre group, as the skin shows it on touch: play or pause in the
        // middle with the two seek pills beside it. It leaves with the controls.
        AnimatedVisibility(
            visible = showCenterTransport && !scrubbing,
            enter = KittyTransition.chromeIn(reduced) { it / 8 },
            exit = KittyTransition.chromeOut(reduced) { it / 8 },
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VjsCenterButton(
                    icon = seekBackIcon(seekStepSeconds),
                    description = "Back ${seekStepSeconds}s",
                    size = 44.dp,
                    iconSize = 20.dp,
                    onClick = onSeekBack,
                )
                VjsCenterButton(
                    icon = if (playing) V3Icons.Pause else V3Icons.Play,
                    description = if (playing) "Pause" else "Play",
                    size = 60.dp,
                    iconSize = 28.dp,
                    onClick = onPlayPause,
                )
                VjsCenterButton(
                    icon = seekForwardIcon(seekStepSeconds),
                    description = "Forward ${seekStepSeconds}s",
                    size = 44.dp,
                    iconSize = 20.dp,
                    onClick = onSeekForward,
                )
            }
        }

        // Control bar: one translucent pill, 8dp in from the edges, with the
        // skip or next chip floating just above it.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        ) {
            if (skipLabel != null && onSkip != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(bottom = 8.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .spacePress(onClick = onSkip)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.SkipNext,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                    )
                    Text(skipLabel, color = Color.Black, fontWeight = FontWeight(600), fontSize = 14.sp)
                }
            } else if (showNext) {
                // Phones have no room for Next in the bar. It sits here instead,
                // and steps aside while a skip chip is showing.
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(bottom = 8.dp)
                        .height(40.dp)
                        .vjsSurface(RoundedCornerShape(999.dp))
                        .spacePress(onClick = onNext)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.SkipNext,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                    )
                    Text(
                        "Next episode",
                        color = Color.White,
                        fontWeight = FontWeight(600),
                        fontSize = 14.sp,
                    )
                }
            }
            // The plate is a sibling, so the scrub preview can rise above the
            // bar without being clipped by its rounded shape.
            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Box(Modifier.matchParentSize().vjsSurface(RoundedCornerShape(999.dp)))
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VjsButton(
                        icon = if (playing) V3Icons.Pause else V3Icons.Play,
                        description = if (playing) "Pause" else "Play",
                        onClick = onPlayPause,
                    )
                    if (onMute != null) {
                        VjsVolume(muted = muted, onMute = onMute)
                    }
                    VjsTime(
                        player = player,
                        scrubbing = scrubbing,
                        scrubValue = scrubValue,
                        durationMs = durationMs,
                        showRemaining = showRemaining,
                        onToggle = { showRemaining = !showRemaining },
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
                            .height(40.dp),
                    )
                    VjsButton(
                        icon = V3Icons.Subtitles,
                        description = "Subtitles",
                        onClick = onSubtitles,
                    )
                    // The text chips only fit on a wide row. A narrow phone
                    // reaches speed, quality and audio through the overflow.
                    if (wide) {
                        val shownSource = sourceLabel?.trim()?.takeIf { it.isNotEmpty() }
                        if (shownSource != null) {
                            VjsTextButton(
                                label = shownSource,
                                onClick = onSources,
                                description = "Source $shownSource",
                                maxWidth = 96.dp,
                            )
                        }
                        VjsTextButton(
                            label = speedLabel.trim().ifBlank { "1×" },
                            onClick = onSpeed,
                            onLongClick = onSpeedReset,
                            description = "Speed",
                        )
                        VjsTextButton(
                            label = qualityLabel.trim().ifBlank { "Auto" },
                            onClick = onQuality,
                            description = "Quality",
                        )
                        audioChipLabel(audioPill)?.let { chip ->
                            VjsTextButton(
                                label = chip,
                                onClick = onAudio ?: onSubtitles,
                                description = "Audio $chip",
                            )
                        }
                    }
                    VjsButton(
                        icon = Icons.Outlined.FullscreenExit,
                        description = "Exit full screen",
                        onClick = { onFullscreen?.invoke() },
                    )
                }
            }
        }
    }
}

/**
 * The video.js v10 control surface: a translucent plate with a hairline, a
 * soft shadow and a backdrop blur. The blur is skipped on a reduced-
 * transparency setting, and the plate still reads without a haze source.
 */
@Composable
private fun Modifier.vjsSurface(shape: Shape): Modifier = this
    .shadow(4.dp, shape, clip = false)
    .stageFrosted(
        shape = shape,
        style = ChromeFrost,
        stroke = Color.White.copy(alpha = 0.08f),
        strokeWidth = 1.dp,
        solidFill = Color(0xFF101010),
    )
    .background(Color.White.copy(alpha = 0.10f), shape)

/** Text over the picture carries a soft shadow, the way the skin's title does. */
private val ChromeTextShadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), blurRadius = 6f)

/**
 * Mute plus the video.js volume slider: a short white rail beside the button.
 * Dragging it sets the music-stream volume the edge swipe already uses.
 */
@Composable
private fun VjsVolume(
    muted: Boolean,
    onMute: () -> Unit,
) {
    val context = LocalContext.current
    var level by remember { mutableFloatStateOf(volumeFraction(context)) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        if (dragging) return@LaunchedEffect
        while (true) {
            val next = volumeFraction(context)
            if (next != level) level = next
            delay(250)
        }
    }
    val silent = muted || level <= 0.01f
    VjsButton(
        icon = if (silent) {
            Icons.AutoMirrored.Outlined.VolumeOff
        } else {
            Icons.AutoMirrored.Outlined.VolumeUp
        },
        description = if (muted) "Unmute" else "Mute",
        onClick = onMute,
    )
    VjsVolumeSlider(
        level = level,
        onChange = { next ->
            level = next
            applyVolumeFraction(context, next)
        },
        onDragging = { dragging = it },
    )
}

/** The video.js volume rail: translucent track, white fill, drag or tap to set. */
@Composable
private fun VjsVolumeSlider(
    level: Float,
    onChange: (Float) -> Unit,
    onDragging: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val shown = level.coerceIn(0f, 1f)
    val change by rememberUpdatedState(onChange)
    val dragging by rememberUpdatedState(onDragging)
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(40.dp)
            .semantics { contentDescription = "Volume ${(shown * 100).toInt()} percent" }
            .pointerInput(Unit) {
                val inset = 4.dp.toPx()
                fun at(x: Float): Float {
                    val travel = (size.width - inset * 2).coerceAtLeast(1f)
                    return ((x - inset) / travel).coerceIn(0f, 1f)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    dragging(true)
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    change(at(down.position.x))
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val move = event.changes.firstOrNull { it.id == down.id }
                            if (move == null || !move.pressed) break
                            move.consume()
                            change(at(move.position.x))
                        }
                    } finally {
                        dragging(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 4.dp),
        ) {
            val trackH = 4.dp.toPx()
            val cy = size.height / 2f
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = radius,
            )
            val filled = size.width * shown
            if (filled > 0f) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(filled, trackH),
                    cornerRadius = radius,
                )
            }
            val handle = 5.dp.toPx()
            val handleX = filled.coerceIn(handle, (size.width - handle).coerceAtLeast(handle))
            drawCircle(color = Color.White, radius = handle, center = Offset(handleX, cy))
        }
    }
}

/**
 * The video.js loading mark: a dark ring with two white arcs chasing each
 * other. A reduced-motion setting holds it still.
 */
@Composable
internal fun VjsSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val reduced = prefersReducedMotion()
    val transition = rememberInfiniteTransition(label = "vjsSpinner")
    val spinning by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing)),
        label = "vjsSpinnerAngle",
    )
    val rotation = if (reduced) -90f else spinning - 90f
    Canvas(modifier.size(size)) {
        val stroke = (this.size.minDimension * 0.12f).coerceAtLeast(1.5f)
        val style = Stroke(width = stroke, cap = StrokeCap.Round)
        drawCircle(color = Color(0xB32B333F), style = style)
        drawArc(
            color = Color.White,
            startAngle = rotation,
            sweepAngle = 78f,
            useCenter = false,
            style = style,
        )
        drawArc(
            color = Color.White.copy(alpha = 0.45f),
            startAngle = rotation + 180f,
            sweepAngle = 78f,
            useCenter = false,
            style = style,
        )
    }
}

/** A bar button: a 20dp glyph in a 40dp target, no plate of its own. */
@Composable
private fun VjsButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** A bar label: speed, quality, audio, source. */
@Composable
private fun VjsTextButton(
    label: String,
    onClick: () -> Unit,
    description: String? = null,
    onLongClick: (() -> Unit)? = null,
    /** Cap for long provider names so the bar never overflows. */
    maxWidth: Dp? = null,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .then(if (maxWidth != null) Modifier.widthIn(max = maxWidth) else Modifier)
            .spacePress(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight(500),
            fontFamily = KittySans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (description != null) {
                Modifier.semantics { contentDescription = description }
            } else {
                Modifier
            },
        )
    }
}

/** Centre play / pause / seek: a solid white pill with a black glyph. */
@Composable
private fun VjsCenterButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.Black, modifier = Modifier.size(iconSize))
    }
}

/**
 * The elapsed time alone, the way the skin shows it. A tap brings up the
 * time left beside it.
 */
@Composable
private fun VjsTime(
    player: Player?,
    scrubbing: Boolean,
    scrubValue: Float,
    durationMs: Long,
    showRemaining: Boolean,
    onToggle: () -> Unit,
) {
    var liveMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(player, scrubbing) {
        val p = player ?: return@LaunchedEffect
        while (true) {
            if (!scrubbing) {
                val next = p.currentPosition.coerceAtLeast(0L)
                if (next != liveMs) liveMs = next
            }
            delay(200)
        }
    }
    val shown = if (scrubbing) (scrubValue * durationMs).toLong() else liveMs
    val remaining = (durationMs - shown).coerceAtLeast(0L)
    Text(
        text = if (showRemaining) {
            "${formatPlayerClock(shown)} / -${formatPlayerClock(remaining)}"
        } else {
            formatPlayerClock(shown)
        },
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight(500),
        fontFamily = KittySans,
        maxLines = 1,
        style = TextStyle(fontFeatureSettings = "tnum"),
        modifier = Modifier
            .defaultMinSize(minWidth = 40.dp)
            .heightIn(min = 40.dp)
            .spacePress(onClick = onToggle)
            .semantics {
                contentDescription = if (showRemaining) {
                    "${playbackClockDescription(shown, durationMs)}, ${formatPlayerClock(remaining)} left"
                } else {
                    playbackClockDescription(shown, durationMs)
                }
            },
    )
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

/** Short dock label. Unknown audio is omitted, never shown as a guessed SUB. */
internal fun audioChipLabel(raw: String?): String? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        text.equals("sub", true) -> "SUB"
        text.equals("dub", true) -> "DUB"
        text.length <= 4 -> text.uppercase()
        else -> text.take(3).uppercase()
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
 * Blur-only frost for the v3 glass plates. The plate colour and its hairline
 * are painted by the caller on top, so the plate still reads correctly when
 * the stage has no haze source registered under the chrome.
 */
private val ChromeFrost = HazeStyle(
    backgroundColor = Color.Transparent,
    tint = HazeTint(Color.Transparent),
    blurRadius = 18.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.Transparent),
)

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
    /** Intro / outro windows, so the flat seek line shows where they sit. */
    skipTimes: SkipTimes = SkipTimes(),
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
    val dockWidth = maxWidth
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        // v3 order: the clock, then the seek line, then the tools row. The row
        // is a left cluster and a right cluster around a spacer — not
        // SpaceBetween, which spread the buttons unevenly across the width.
        val inlineClock = dockClockInline(compact, dockWidth.value)
        if (!inlineClock) {
            Text(
                clock,
                color = Color(0xFFC9C9C9),
                fontSize = 10.5.sp,
                fontWeight = FontWeight(600),
                fontFamily = KittySans,
                maxLines = 1,
                modifier = Modifier
                    .spacePress { showRemaining = !showRemaining }
                    .padding(start = 14.dp, top = 6.dp, bottom = 7.dp),
            )
        }
        FlatScrubber(
            fraction = fraction,
            buffered = bufferedFraction,
            enabled = durationMs > 0L,
            durationMs = durationMs,
            skipTimes = skipTimes,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockIcon(
                icon = if (playing) V3Icons.Pause else V3Icons.Play,
                description = if (playing) "Pause" else "Play",
                onClick = onPlayPause,
                iconSize = 19.dp,
            )
            DockIcon(
                icon = seekBackIcon(seekStepSeconds),
                description = "Back $seekStepSeconds seconds",
                onClick = onSeekBack,
                iconSize = 19.dp,
            )
            DockIcon(
                icon = seekForwardIcon(seekStepSeconds),
                description = "Forward $seekStepSeconds seconds",
                onClick = onSeekForward,
                iconSize = 19.dp,
            )
            Spacer(Modifier.weight(1f))
            if (inlineClock) {
                Text(
                    clock,
                    color = Color(0xFFC9C9C9),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight(600),
                    fontFamily = KittySans,
                    maxLines = 1,
                    modifier = Modifier
                        .spacePress { showRemaining = !showRemaining }
                        .padding(end = 8.dp),
                )
            }
            // Same marks as fullscreen: cast, outlined quality pill, fullscreen.
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier.size(48.dp),
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .spacePress(onClick = onQuality),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        qualityLabel.trim().ifBlank { "Auto" },
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight(650),
                        fontFamily = KittySans,
                        maxLines = 1,
                    )
                }
            }
            DockIcon(
                icon = Icons.Outlined.Tv,
                description = "TV remote",
                onClick = { PhoneRemoteGate.open = true },
                iconSize = 19.dp,
            )
            DockIcon(
                icon = V3Icons.Fullscreen,
                description = "Fullscreen",
                onClick = onFullscreen,
                iconSize = 19.dp,
            )
        }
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
            // Same pitch as the fullscreen row: 40dp wide, 48dp tall.
            .size(width = 40.dp, height = 48.dp)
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
    skipTimes: SkipTimes = SkipTimes(),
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
        // Intro / outro windows sit on the line as brighter segments, so the
        // viewer can see where they are before scrubbing into them.
        if (durationMs > 0L && !skipTimes.isEmpty) {
            val dur = durationMs.coerceAtLeast(1L).toFloat()
            skipTimes.segments.forEach { (kind, iv) ->
                val start = (iv.startMs / dur).coerceIn(0f, 1f)
                val end = (iv.endMs / dur).coerceIn(0f, 1f)
                val marker = when (kind) {
                    "intro" -> Color.White.copy(alpha = 0.55f)
                    "credits" -> Color.White.copy(alpha = 0.32f)
                    else -> Color.White.copy(alpha = 0.22f)
                }
                Box(
                    Modifier
                        .padding(start = travel * start)
                        .width((travel * (end - start)).coerceAtLeast(3.dp))
                        .height(3.dp)
                        .clip(track)
                        .background(marker),
                )
            }
        }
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
    Speed("Play speed"),
    Episodes("Episodes"),
    Next("Next episode"),
    Lock("Lock controls"),
    Download("Download episode"),
    ExitFullscreen("Exit full screen"),
}

/** Overflow entries; ones without an action on this device are left out. */
internal fun playerOverflowItems(
    @Suppress("UNUSED_PARAMETER") hasPip: Boolean,
    hasDownload: Boolean,
    hasFullscreen: Boolean,
): List<PlayerOverflowItem> = buildList {
    add(PlayerOverflowItem.Settings)
    // Picture in picture already has its own button on the top row.
    add(PlayerOverflowItem.Speed)
    add(PlayerOverflowItem.Episodes)
    add(PlayerOverflowItem.Next)
    add(PlayerOverflowItem.Remote)
    if (hasDownload) add(PlayerOverflowItem.Download)
    add(PlayerOverflowItem.Lock)
    if (hasFullscreen) add(PlayerOverflowItem.ExitFullscreen)
}

private fun overflowIcon(item: PlayerOverflowItem): ImageVector = when (item) {
    PlayerOverflowItem.Remote -> Icons.Outlined.Tv
    PlayerOverflowItem.Pip -> Icons.Outlined.PictureInPicture
    PlayerOverflowItem.Settings -> Icons.Outlined.Settings
    PlayerOverflowItem.Speed -> Icons.Outlined.Speed
    PlayerOverflowItem.Episodes -> Icons.Outlined.VideoLibrary
    PlayerOverflowItem.Next -> Icons.Outlined.SkipNext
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
        VjsButton(
            icon = Icons.Outlined.MoreVert,
            description = "More options",
            onClick = { open = true },
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            // UI v3 surface: 12dp card on a #292929 edge, 12.5/650 labels.
            shape = RoundedCornerShape(12.dp),
            containerColor = Color(0xFF101010),
            border = BorderStroke(1.dp, Color(0xFF292929)),
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            item.label,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight(650),
                            fontFamily = KittySans,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            overflowIcon(item),
                            contentDescription = null,
                            tint = Color(0xFFE8E8E8),
                            modifier = Modifier.size(18.dp),
                        )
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
