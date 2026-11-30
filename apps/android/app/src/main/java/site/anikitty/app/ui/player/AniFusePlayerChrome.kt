// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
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
 * Phone theater chrome — Video.js Default skin (control bar + big-play).
 *
 * Layout mirrors https://github.com/videojs/video.js default CSS:
 * - Centered big-play when paused
 * - Solid `#2B333F` control bar
 * - Progress holder above the button row
 * - Play · ±10 · Mute · `current / duration` | Settings · Cast · Download? · PiP · Fullscreen
 *
 * Episodes / Sources / Quality / Subs / Speed stay in the Settings sheet.
 * Engine remains Media3 — Video.js is the chrome grammar, not a JS runtime.
 */
@Composable
internal fun AniFusePlayerChrome(
    title: String,
    episodeLine: String,
    @Suppress("UNUSED_PARAMETER") statusPill: String,
    playing: Boolean,
    @Suppress("UNUSED_PARAMETER") speedLabel: String,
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
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onEpisodes: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onPrevious: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSources: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onQuality: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSubtitles: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSpeed: () -> Unit,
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
    val scrubLift by animateFloatAsState(
        targetValue = if (scrubbing && !reduced) 1f else 0f,
        animationSpec = if (reduced) {
            snap()
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
        },
        label = "scrubLift",
    )
    val barAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.72f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "barAlpha",
    )
    // video.js default control-bar fill: rgba(43, 51, 63, 0.7)
    val vjsBar = Color(0xB32B333F)
    val vjsBigPlayBorder = Color.White.copy(alpha = 0.85f)
    val vjsBigPlayFill = Color(0x8073859F)

    Box(modifier.fillMaxSize()) {
        // Minimal exit + title strip (Android needs back; Video.js has no chrome title).
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .graphicsLayer {
                    alpha = 0.9f + 0.1f * (1f - scrubLift)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VjsIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack, size = 22.dp)
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (showEpisodes) {
                            Modifier.spacePress(onClick = onEpisodes)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Text(
                    title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (episodeLine.isNotBlank()) {
                    Text(
                        episodeLine,
                        color = Color.White.copy(alpha = 0.72f),
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // video.js .vjs-big-play-button — centered when paused / not scrubbing.
        if (!playing && !scrubbing) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 92.dp, height = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(vjsBigPlayFill)
                    .border(2.dp, vjsBigPlayBorder, RoundedCornerShape(10.dp))
                    .spacePress(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        // video.js .vjs-control-bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .graphicsLayer {
                    alpha = barAlpha
                    translationY = (-2).dp.toPx() * scrubLift
                }
                .background(vjsBar)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            // .vjs-progress-control sits above the button row in Default layout.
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
                thinScrubber = true,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VjsIcon(
                    if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    if (playing) "Pause" else "Play",
                    onPlayPause,
                )
                VjsIcon(Icons.Outlined.Replay10, "Back 10 seconds", onSeekBack)
                VjsIcon(Icons.Outlined.Forward10, "Forward 10 seconds", onSeekForward)
                if (onMute != null) {
                    VjsIcon(
                        if (muted) Icons.AutoMirrored.Outlined.VolumeOff
                        else Icons.AutoMirrored.Outlined.VolumeUp,
                        if (muted) "Unmute" else "Mute",
                        onMute,
                    )
                }
                Spacer(Modifier.width(4.dp))
                LiveClockText(
                    player = player,
                    scrubbing = scrubbing,
                    scrubValue = scrubValue,
                    durationMs = durationMs,
                    slashTotal = true,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                VjsIcon(Icons.Outlined.Settings, "Settings", onSettings)
                CastRouteButton(
                    unavailable = castUnavailable,
                    onUnavailable = onCastUnavailable,
                    modifier = Modifier.size(40.dp),
                )
                if (onDownload != null) {
                    VjsIcon(Icons.Outlined.Download, "Download", onDownload)
                }
                if (onPip != null) {
                    VjsIcon(Icons.Outlined.PictureInPicture, "Picture in picture", onPip)
                }
                if (onFullscreen != null) {
                    VjsIcon(Icons.Rounded.Fullscreen, "Fullscreen", onFullscreen)
                }
            }
        }
    }
}

/** Whether the Plex-style transport should show previous / next episode discs. */
internal fun chromeShowsPreviousEpisode(showEpisodes: Boolean, episode: Int): Boolean =
    showEpisodes && episode > 1

internal fun chromeShowsNextEpisode(showNext: Boolean): Boolean = showNext

@Composable
private fun VjsIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 22.dp,
) {
    // video.js .vjs-button — ~3em hit target, white glyph.
    Box(
        modifier = Modifier
            .size(40.dp)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(size),
        )
    }
}
