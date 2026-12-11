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
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import kotlinx.coroutines.delay
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.stageFrosted
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittySans
import site.anikitty.app.ui.theme.KittyTransition
import site.anikitty.app.ui.theme.kittyStateSpec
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
    // Tap the clock to swap total duration for time remaining.
    var showRemaining by rememberSaveable { mutableStateOf(false) }
    val barAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.92f else 1f,
        animationSpec = kittyStateSpec(),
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
        val dockMax = if (wide) 760.dp else 10000.dp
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

        // Top row (v3 spec): 12dp from the top, 14dp sides, 12dp gaps. A back
        // chevron, the one-line "title · episode" line, then PiP + Cast on the
        // right. The overflow stays so settings / lock / download / speed /
        // episodes / next stay reachable.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(start = 14.dp, end = 14.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlatTopIcon(V3Icons.Back, "Back", onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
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
                if (!titleLogoUrl.isNullOrBlank()) {
                    coil.compose.AsyncImage(
                        model = titleLogoUrl,
                        contentDescription = title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.height(if (wide) 32.dp else 26.dp),
                    )
                    // The logo replaces the whole title line, so the provider
                    // would vanish with it. Keep episode · source · speed here.
                    val logoLine = listOfNotNull(
                        episodeLine.trim().takeIf { it.isNotEmpty() },
                        statusPill.trim().takeIf { it.isNotEmpty() && it != "Player" && it.length <= 24 },
                        speedPart,
                        sleepPart,
                        audioPill?.trim()?.takeIf { audioWarning && it.isNotEmpty() }?.let { "Audio · $it !" },
                    ).joinToString(" · ")
                    if (logoLine.isNotEmpty()) {
                        Text(
                            text = logoLine,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight(600),
                            fontFamily = KittySans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                } else {
                    // The show name gets its own line. Speed, sleep and the
                    // source used to share it, so a long title was cut off
                    // before you could read it.
                    val headline = title.trim().ifEmpty { episodeLine.trim() }
                    val meta = listOfNotNull(
                        episodeLine.trim().takeIf { title.trim().isNotEmpty() && it.isNotEmpty() },
                        statusPill.trim().takeIf { it.isNotEmpty() && it != "Player" && it.length <= 24 },
                        speedPart,
                        sleepPart,
                        audioPill?.trim()?.takeIf { audioWarning && it.isNotEmpty() }?.let { "Audio · $it" },
                    ).joinToString(" · ")
                    if (headline.isNotEmpty()) {
                        Text(
                            text = headline,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight(650),
                            fontFamily = KittySans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight(600),
                            fontFamily = KittySans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
            }
            // Quiet top row: picture-in-picture, cast (system route picker) and
            // one overflow for everything else.
            if (onPip != null) {
                FlatTopIcon(V3Icons.PictureInPicture, "Picture in picture") { onPip.invoke() }
            }
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                // The real MediaRouteButton stays the tap target; it is drawn
                // transparent so the v3 cast mark is the one that shows.
                CastRouteButton(
                    unavailable = castUnavailable,
                    onUnavailable = onCastUnavailable,
                    modifier = Modifier.alpha(0f),
                )
                Icon(
                    V3Icons.Cast,
                    contentDescription = null,
                    tint = Color(0xFFE8E8E8),
                    modifier = Modifier.size(19.dp),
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

        // The disc only covers the picture while it is paused. While it plays,
        // pause lives in the dock so the frame stays clear.
        AnimatedVisibility(
            visible = showCenterTransport && !playing && !scrubbing,
            enter = KittyTransition.chromeIn(reduced) { it / 8 },
            exit = KittyTransition.chromeOut(reduced) { it / 8 },
            modifier = Modifier.align(Alignment.Center),
        ) {
            PlayerDiscButton(playing = playing, onClick = onPlayPause)
        }

        // Bottom block (v3 spec): 14dp sides, 14dp from the bottom. Time line
        // 7dp above a 3dp seek bar, then the plain controls row.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = dockMax)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                .graphicsLayer { alpha = barAlpha }
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            if (skipLabel != null && onSkip != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(bottom = 8.dp)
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
            } else if (showNext) {
                // Phones have no room for Next in the button row. It sits here
                // instead, and steps aside while a skip chip is showing.
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(999.dp))
                        .spacePress(onClick = onNext)
                        .padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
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
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            }
            // "12:04 / 23:40" — tap to swap the total for time remaining.
            ChromeTimeLine(
                player = player,
                scrubbing = scrubbing,
                scrubValue = scrubValue,
                durationMs = durationMs,
                showRemaining = showRemaining,
                onToggle = { showRemaining = !showRemaining },
            )
            Spacer(Modifier.height(7.dp))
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
                    .height(44.dp),
            )
            if (skipTimes.intro != null || skipTimes.outro != null) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp)) {
                // Intro chapter: the scrubber cuts notches at its edges; the
                // label sits under the start of the chapter like the spec.
                val intro = skipTimes.intro
                val labelMax = (maxWidth - 104.dp).coerceAtLeast(56.dp)
                val introX = if (intro != null && durationMs > 0) {
                    val frac = (intro.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    (maxWidth * frac - 24.dp).coerceIn(56.dp, labelMax)
                } else {
                    null
                }
                if (introX != null) {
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
                            .offset(x = introX),
                    )
                }
                // Outro / credits chapter gets the same label, so both markers
                // are named and not just a brighter stretch of the line. It
                // steps aside when it would sit on top of the intro label.
                val outro = skipTimes.outro
                if (outro != null && durationMs > 0) {
                    val outroFrac = (outro.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    val outroX = (maxWidth * outroFrac - 24.dp).coerceIn(56.dp, labelMax)
                    if (introX == null || (outroX - introX).value >= 56f) {
                        Text(
                            "Outro",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier
                                .width(48.dp)
                                .offset(x = outroX),
                        )
                    }
                }
            }
            }
            // Controls row: pause, -10s, +10s, CC, spacer, "1080p", "SUB",
            // then fullscreen. Plain text buttons, no pill.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlatCenterIcon(
                    icon = if (playing) V3Icons.Pause else V3Icons.Play,
                    description = if (playing) "Pause" else "Play",
                    onClick = onPlayPause,
                    iconSize = 22.dp,
                )
                FlatCenterIcon(
                    icon = seekBackIcon(seekStepSeconds),
                    description = "Back ${seekStepSeconds}s",
                    onClick = onSeekBack,
                    iconSize = 19.dp,
                )
                FlatCenterIcon(
                    icon = seekForwardIcon(seekStepSeconds),
                    description = "Forward ${seekStepSeconds}s",
                    onClick = onSeekForward,
                    iconSize = 19.dp,
                )
                FlatCenterIcon(
                    icon = V3Icons.Subtitles,
                    description = "Subtitles",
                    onClick = onSubtitles,
                    iconSize = 19.dp,
                )
                Spacer(Modifier.weight(1f))
                // Which provider is playing right now. It re-reads on every
                // failover, so a silent source swap is visible in the dock.
                // Only on a wide row: a narrow phone has no room left beside
                // the quality and audio chips, and the top line carries it there.
                val shownSource = sourceLabel?.trim()?.takeIf { it.isNotEmpty() }
                if (shownSource != null && wide) {
                    ChromeTextButton(
                        label = shownSource,
                        onClick = onSources,
                        maxWidth = 96.dp,
                        description = "Source $shownSource",
                    )
                }
                ChromeTextButton(
                    label = qualityLabel.trim().ifBlank { "Auto" },
                    onClick = onQuality,
                )
                audioChipLabel(audioPill)?.let { chip ->
                    ChromeTextButton(
                        label = chip,
                        onClick = onAudio ?: onSubtitles,
                        description = "Audio $chip",
                    )
                }
                FlatCenterIcon(
                    icon = Icons.Outlined.FullscreenExit,
                    description = "Exit full screen",
                    onClick = { onFullscreen?.invoke() },
                    iconSize = 19.dp,
                )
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
        Icon(icon, contentDescription = description, tint = Color(0xFFE8E8E8), modifier = Modifier.size(19.dp))
    }
}

/**
 * The v3 centre play disc: 60dp, rgba(12,12,12,.55), 1dp white 25% ring and a
 * 24dp white glyph. Blurred when the stage exposes a haze source, and the
 * plate colour is painted explicitly so it stays correct without one.
 */
@Composable
private fun PlayerDiscButton(playing: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(60.dp)
            .stageFrosted(
                shape = shape,
                style = ChromeFrost,
                stroke = Color.Transparent,
                strokeWidth = 0.dp,
            )
            .background(Color(0x8C0C0C0C), shape)
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (playing) V3Icons.Pause else V3Icons.Play,
            contentDescription = if (playing) "Pause" else "Play",
            tint = Color.White,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Plain white text button (no pill) for the bottom controls row. */
@Composable
private fun ChromeTextButton(
    label: String,
    onClick: () -> Unit,
    /** Cap for long provider names so the row never overflows a narrow phone. */
    maxWidth: Dp? = null,
    description: String? = null,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .then(if (maxWidth != null) Modifier.widthIn(max = maxWidth) else Modifier)
            .spacePress(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight(650),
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

/** "12:04 / 23:40" — one line, 10.5sp/600 in #C9C9C9, tap swaps to remaining. */
@Composable
private fun ChromeTimeLine(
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
    val total = if (showRemaining) (durationMs - shown).coerceAtLeast(0L) else durationMs
    Text(
        text = "${formatPlayerClock(shown)} / ${if (showRemaining) "-" else ""}${formatPlayerClock(total)}",
        color = Color(0xFFC9C9C9),
        fontSize = 10.5.sp,
        fontWeight = FontWeight(600),
        fontFamily = KittySans,
        maxLines = 1,
        modifier = Modifier
            .spacePress(onClick = onToggle)
            .semantics {
                contentDescription = if (showRemaining) {
                    "${playbackClockDescription(shown, durationMs)}, ${formatPlayerClock(total)} left"
                } else {
                    playbackClockDescription(shown, durationMs)
                }
            },
    )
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
            // 40dp wide keeps the glyphs grouped the way the render does (19dp
            // glyphs, ~21dp apart); 48dp tall keeps the touch target.
            .size(width = 40.dp, height = 48.dp)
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
        FlatTopIcon(Icons.Outlined.MoreVert, "More options", onClick = { open = true })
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
