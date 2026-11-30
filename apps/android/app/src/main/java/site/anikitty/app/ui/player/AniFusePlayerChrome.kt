// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VideoLibrary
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.app.SpaceChromeIcon
import site.anikitty.app.ui.app.SpaceChromePill
import site.anikitty.app.ui.app.SpaceHeaderChrome
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Phone theater chrome — Plex-inspired transport geometry, Space floating glass skin.
 *
 * Center row: Previous · −10 · Play/Pause · +10 · Next
 * Bottom: scrubber + Plex elapsed/−remaining clock, then glass dock
 * (Episodes / Sources / Quality / Subs / Speed).
 * [castMode] keeps the same glass dock and adds Mute for the TV speaker.
 */
@Composable
internal fun AniFusePlayerChrome(
    title: String,
    episodeLine: String,
    statusPill: String,
    playing: Boolean,
    speedLabel: String,
    qualityLabel: String,
    showEpisodes: Boolean,
    showPrevious: Boolean,
    showNext: Boolean,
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
    onLock: () -> Unit,
    onSettings: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onEpisodes: () -> Unit,
    onPrevious: () -> Unit,
    onSources: () -> Unit,
    onQuality: () -> Unit,
    onSubtitles: () -> Unit,
    onSpeed: () -> Unit,
    onNext: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    castMode: Boolean = false,
    muted: Boolean = false,
    onMute: (() -> Unit)? = null,
    /** Compact live/warm/cached (or Nm ago) cue beside Subs — null hides it. */
    subsAgeHint: String? = null,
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
    val transportAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.42f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "transportAlpha",
    )

    Box(modifier.fillMaxSize()) {
        // Cinematic vignettes — soft top metadata veil, deep bottom dock ink.
        Box(
            Modifier
                .fillMaxWidth()
                .height(168.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.88f),
                            Color.Black.copy(alpha = 0.42f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(268.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.55f),
                            Color.Black.copy(alpha = 0.94f),
                        ),
                    ),
                ),
        )

        // Top chrome — SpaceHeaderChrome clusters match Home / Discover / Search.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .graphicsLayer {
                    alpha = 0.88f + 0.12f * (1f - scrubLift)
                    translationY = -4.dp.toPx() * scrubLift
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpaceHeaderChrome {
                TheaterChromeIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.25).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    episodeLine,
                    color = Color.White.copy(alpha = 0.70f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
                if (statusPill.isNotBlank()) {
                    Text(
                        statusPill,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 8.dp)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
            SpaceHeaderChrome {
                TheaterChromeIcon(Icons.Outlined.Lock, "Lock controls", onLock)
                CastRouteButton(
                    unavailable = castUnavailable,
                    onUnavailable = onCastUnavailable,
                    modifier = Modifier.size(40.dp),
                )
                TheaterChromeIcon(Icons.Outlined.Settings, "Settings", onSettings)
            }
        }

        // Plex-style center transport — dims while scrubbing so the plate owns focus.
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = transportAlpha
                    scaleX = 1f - 0.04f * scrubLift
                    scaleY = 1f - 0.04f * scrubLift
                },
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPrevious) {
                RoundTransport(
                    Icons.Outlined.SkipPrevious,
                    "Previous episode",
                    48.dp,
                    onPrevious,
                )
            } else {
                Spacer(Modifier.size(48.dp))
            }
            RoundTransport(Icons.Outlined.Replay10, "Back 10 seconds", 56.dp, onSeekBack)
            RoundTransport(
                if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                if (playing) "Pause" else "Play",
                88.dp,
                onPlayPause,
                primary = true,
            )
            RoundTransport(Icons.Outlined.Forward10, "Forward 10 seconds", 56.dp, onSeekForward)
            if (showNext) {
                RoundTransport(Icons.Outlined.SkipNext, "Next episode", 48.dp, onNext)
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .graphicsLayer {
                    translationY = (-6).dp.toPx() * scrubLift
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
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .kittyFloatingChrome(shape = RoundedCornerShape(28.dp), elevation = 22.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showEpisodes) {
                    TheaterActionPill(
                        Icons.Outlined.VideoLibrary,
                        "Episodes",
                        onEpisodes,
                        selected = true,
                    )
                }
                TheaterActionPill(Icons.Outlined.Layers, "Sources", onSources)
                TheaterActionPill(Icons.Outlined.Equalizer, qualityLabel, onQuality)
                TheaterActionPill(
                    Icons.Outlined.ClosedCaption,
                    "Subs",
                    onSubtitles,
                    ageHint = subsAgeHint,
                )
                if (castMode && onMute != null) {
                    TheaterActionPill(
                        if (muted) Icons.AutoMirrored.Outlined.VolumeOff
                        else Icons.AutoMirrored.Outlined.VolumeUp,
                        if (muted) "Unmute" else "Mute",
                        onMute,
                        selected = muted,
                    )
                }
                TheaterActionPill(Icons.Outlined.Speed, speedLabel, onSpeed)
            }
        }
    }
}

/** Whether the Plex-style transport should show previous / next episode discs. */
internal fun chromeShowsPreviousEpisode(showEpisodes: Boolean, episode: Int): Boolean =
    showEpisodes && episode > 1

internal fun chromeShowsNextEpisode(showNext: Boolean): Boolean = showNext

@Composable
private fun TheaterChromeIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    SpaceChromeIcon(onClick = onClick, size = 40.dp) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun RoundTransport(
    icon: ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    val reduced = prefersReducedMotion()
    val pulse by animateFloatAsState(
        targetValue = if (primary) 1.04f else 1f,
        animationSpec = if (reduced) {
            snap()
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "transportPulse",
    )
    SpaceChromeIcon(
        onClick = onClick,
        size = size,
        selected = primary,
        modifier = Modifier.graphicsLayer {
            scaleX = pulse
            scaleY = pulse
        },
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (primary) Color.Black else Color.White,
            modifier = Modifier.size(if (size >= 80.dp) 40.dp else if (size > 52.dp) 26.dp else 22.dp),
        )
    }
}

@Composable
private fun TheaterActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    ageHint: String? = null,
) {
    val reduced = prefersReducedMotion()
    val hint = ageHint?.trim()?.takeIf { it.isNotEmpty() }
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = if (reduced) {
            snap()
        } else {
            spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium)
        },
        label = "pillScale",
    )
    SpaceChromePill(
        label = label,
        onClick = onClick,
        selected = selected,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        leading = {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Color.Black else Color.White,
                modifier = Modifier.size(17.dp),
            )
        },
        trailing = if (hint != null) {
            {
                CaptionDockAgeMicro(
                    label = hint,
                    live = subtitleAgeChipLive(hint),
                    onSelectedChip = selected,
                )
            }
        } else {
            null
        },
    )
}
