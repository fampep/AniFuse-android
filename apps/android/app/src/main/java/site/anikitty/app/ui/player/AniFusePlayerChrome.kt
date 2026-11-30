// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Phone theater chrome — **1:1 Video.js Default skin** (Media3 under the hood).
 *
 * Mirrored from https://github.com/videojs/video.js `video-js.css` + ControlBar children:
 * ```
 * playToggle · volumePanel · remainingTime · progressControl(flex) ·
 * playbackRate · subsCaps · [settings/cast AniFuse] · pictureInPicture · fullscreen
 * ```
 *
 * - `.vjs-big-play-button` centered when paused
 * - `.vjs-control-bar` single flex row, `rgba(43,51,63,0.7)`, height `3em`
 * - Progress **inline** (not stacked) — `.vjs-progress-control { flex: auto }`
 * - Skip ±10 omitted unless Video.js `skipButtons` would be enabled (stock = off)
 */
@Composable
internal fun AniFusePlayerChrome(
    title: String,
    episodeLine: String,
    @Suppress("UNUSED_PARAMETER") statusPill: String,
    playing: Boolean,
    speedLabel: String,
    @Suppress("UNUSED_PARAMETER") qualityLabel: String,
    showEpisodes: Boolean,
    @Suppress("UNUSED_PARAMETER") showPrevious: Boolean,
    @Suppress("UNUSED_PARAMETER") showNext: Boolean,
    castUnavailable: String?,
    onCastUnavailable: (String) -> Unit,
    player: Player?,
    scrubbing: Boolean,
    scrubValue: Float,
    durationMs: Long,
    skipTimes: SkipTimes,
    thumbnails: site.anikitty.app.data.servers.ThumbnailTrack?,
    mediaUrl: String?,
    onBack: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onLock: () -> Unit,
    onSettings: () -> Unit,
    onPlayPause: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSeekBack: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSeekForward: () -> Unit,
    onEpisodes: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onPrevious: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSources: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onQuality: () -> Unit,
    onSubtitles: () -> Unit,
    onSpeed: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNext: () -> Unit,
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
        targetValue = if (scrubbing) 0.85f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "barAlpha",
    )
    // video.js tokens (font-size base 10px → 3em bar = 30px; phone uses 14px → 42dp)
    val vjsBar = Color(0xB32B333F) // rgba(43, 51, 63, 0.7)
    val vjsBigPlayIdle = Color(0xB32B333F)
    val vjsBigPlayBorder = Color.White
    val barHeight = 42.dp
    val controlW = 40.dp // 4em @ ~10px base, touch-friendly

    Box(modifier.fillMaxSize()) {
        // Android-only exit — Video.js has no back; keep glyph-only, no title chrome.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(8.dp),
        ) {
            VjsControl(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = "Back",
                onClick = onBack,
                width = controlW,
            )
        }
        // Optional title tap → episodes (not in stock VJS; AniFuse library need).
        if (title.isNotBlank()) {
            Text(
                text = if (episodeLine.isNotBlank()) "$title · $episodeLine" else title,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(top = 14.dp, start = 56.dp, end = 16.dp)
                    .then(
                        if (showEpisodes) Modifier.spacePress(onClick = onEpisodes) else Modifier,
                    ),
            )
        }

        // .vjs-big-play-button — width 3em, height 1.63332em, radius 0.3em, border 0.06666em
        // At 30px em-base: 90 × 49, radius 9, border ~2.
        if (!playing && !scrubbing) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 90.dp, height = 49.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(vjsBigPlayIdle)
                    .border(2.dp, vjsBigPlayBorder, RoundedCornerShape(9.dp))
                    .spacePress(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        // .vjs-control-bar — single flex row, progress inline
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .graphicsLayer { alpha = barAlpha }
                .background(vjsBar)
                .height(barHeight)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // playToggle
            VjsControl(
                icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                description = if (playing) "Pause" else "Play",
                onClick = onPlayPause,
                width = controlW,
            )
            // volumePanel (mute-toggle-only — stock mobile / no hover volume)
            if (onMute != null) {
                VjsControl(
                    icon = if (muted) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    description = if (muted) "Unmute" else "Mute",
                    onClick = onMute,
                    width = controlW,
                )
            }
            // remainingTimeDisplay (current/duration hidden by default CSS)
            LiveClockText(
                player = player,
                scrubbing = scrubbing,
                scrubValue = scrubValue,
                durationMs = durationMs,
                remainingOnly = true,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            // progressControl { flex: auto }
            LiveTimeline(
                player = player,
                scrubbing = scrubbing,
                scrubValue = scrubValue,
                durationMs = durationMs,
                skipTimes = skipTimes,
                thumbnails = thumbnails,
                mediaUrl = mediaUrl,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
                showClock = false,
                thinScrubber = false,
                vjsScrubber = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp),
            )
            // playbackRateMenuButton
            Box(
                modifier = Modifier
                    .width(controlW)
                    .fillMaxHeight()
                    .spacePress(onClick = onSpeed),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    // .vjs-playback-rate-value — e.g. "1x" / "1.5x"
                    text = speedLabel.ifBlank { "1x" },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            // subsCapsButton
            VjsControl(
                icon = Icons.Outlined.ClosedCaption,
                description = "Captions",
                onClick = onSubtitles,
                width = controlW,
            )
            // AniFuse: settings stands in for chapters/quality menus
            VjsControl(
                icon = Icons.Outlined.Settings,
                description = "Settings",
                onClick = onSettings,
                width = controlW,
            )
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier
                    .width(controlW)
                    .fillMaxHeight(),
            )
            if (onDownload != null) {
                VjsControl(
                    icon = Icons.Outlined.Download,
                    description = "Download",
                    onClick = onDownload,
                    width = controlW,
                )
            }
            // pictureInPictureToggle
            if (onPip != null) {
                VjsControl(
                    icon = Icons.Outlined.PictureInPicture,
                    description = "Picture in picture",
                    onClick = onPip,
                    width = controlW,
                )
            }
            // fullscreenToggle
            if (onFullscreen != null) {
                VjsControl(
                    icon = Icons.Rounded.Fullscreen,
                    description = "Fullscreen",
                    onClick = onFullscreen,
                    width = controlW,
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
private fun VjsControl(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    width: Dp = 40.dp,
    iconSize: Dp = 22.dp,
) {
    // .vjs-control — width 4em, height 100%, centered white glyph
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
            modifier = Modifier.size(iconSize),
        )
    }
}
