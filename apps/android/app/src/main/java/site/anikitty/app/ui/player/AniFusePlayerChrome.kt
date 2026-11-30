// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Home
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
import androidx.compose.ui.graphics.Brush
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
 * Phone theater chrome — Gotaku-inspired layout.
 *
 * Top: Home › Title › Episode (thin breadcrumb)
 * Bottom: soft gradient · thin scrubber · transport left / utilities right
 * Episodes / Sources / Quality / Subs / Speed live in the Settings sheet.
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
    val controlsAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.55f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "controlsAlpha",
    )

    Box(modifier.fillMaxSize()) {
        // Soft bottom veil only — no heavy glass dock ink.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(148.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.42f),
                            Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                ),
        )

        // Gotaku breadcrumb — Home › Title › Episode
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .graphicsLayer {
                    alpha = 0.92f + 0.08f * (1f - scrubLift)
                    translationY = (-3).dp.toPx() * scrubLift
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GotakuIcon(Icons.Outlined.Home, "Home", onBack, size = 20.dp)
            GotakuChevron()
            Text(
                title,
                color = Color.White.copy(alpha = 0.92f),
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                letterSpacing = 0.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (showEpisodes) {
                            Modifier.spacePress(onClick = onEpisodes)
                        } else {
                            Modifier
                        },
                    ),
            )
            if (episodeLine.isNotBlank()) {
                GotakuChevron()
                Text(
                    episodeLine,
                    color = Color.White.copy(alpha = 0.78f),
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .then(
                            if (showEpisodes) {
                                Modifier.spacePress(onClick = onEpisodes)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .graphicsLayer {
                    alpha = controlsAlpha
                    translationY = (-4).dp.toPx() * scrubLift
                },
        ) {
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
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Transport — Play · −10 · +10 · Volume · elapsed / duration
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    GotakuIcon(
                        if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        if (playing) "Pause" else "Play",
                        onPlayPause,
                    )
                    GotakuIcon(Icons.Outlined.Replay10, "Back 10 seconds", onSeekBack)
                    GotakuIcon(Icons.Outlined.Forward10, "Forward 10 seconds", onSeekForward)
                    if (onMute != null) {
                        GotakuIcon(
                            if (muted) Icons.AutoMirrored.Outlined.VolumeOff
                            else Icons.AutoMirrored.Outlined.VolumeUp,
                            if (muted) "Unmute" else "Volume",
                            onMute,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    LiveClockText(
                        player = player,
                        scrubbing = scrubbing,
                        scrubValue = scrubValue,
                        durationMs = durationMs,
                        slashTotal = true,
                    )
                }
                Spacer(Modifier.weight(1f))
                // Utilities — Settings · Cast · Download? · PiP · Fullscreen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GotakuIcon(Icons.Outlined.Settings, "Settings", onSettings)
                    CastRouteButton(
                        unavailable = castUnavailable,
                        onUnavailable = onCastUnavailable,
                        modifier = Modifier.size(36.dp),
                    )
                    if (onDownload != null) {
                        GotakuIcon(Icons.Outlined.Download, "Download", onDownload)
                    }
                    if (onPip != null) {
                        GotakuIcon(
                            Icons.Outlined.PictureInPicture,
                            "Picture in picture",
                            onPip,
                        )
                    }
                    if (onFullscreen != null) {
                        GotakuIcon(Icons.Rounded.Fullscreen, "Exit fullscreen", onFullscreen)
                    }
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
private fun GotakuChevron() {
    Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.42f),
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .size(16.dp),
    )
}

@Composable
private fun GotakuIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 22.dp,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .spacePress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White.copy(alpha = 0.94f),
            modifier = Modifier.size(size),
        )
    }
}
