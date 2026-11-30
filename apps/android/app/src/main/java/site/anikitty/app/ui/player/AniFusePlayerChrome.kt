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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.StageGlassDisc
import site.anikitty.app.ui.components.stageGlassPlate
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Phone theater chrome — Plex-inspired transport geometry, AniFuse glass skin.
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

        // Top chrome — title / episode stay readable like Plex metadata strip.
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
            ChromeIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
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
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(999.dp),
                                ambientColor = Color.Black.copy(alpha = 0.45f),
                                spotColor = Color.Black.copy(alpha = 0.28f),
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC101012))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                ),
                            )
                            .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
            ChromeIcon(Icons.Outlined.Lock, "Lock controls", onLock)
            CastRouteButton(
                unavailable = castUnavailable,
                onUnavailable = onCastUnavailable,
                modifier = Modifier.size(44.dp),
            )
            ChromeIcon(Icons.Outlined.Settings, "Settings", onSettings)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = Color.Black.copy(alpha = 0.58f),
                        spotColor = Color.Black.copy(alpha = 0.42f),
                    )
                    .stageGlassPlate(shape = RoundedCornerShape(28.dp), elevated = true)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showEpisodes) {
                        ActionPill(
                            Icons.Outlined.VideoLibrary,
                            "Episodes",
                            onEpisodes,
                            emphasized = true,
                        )
                    }
                    ActionPill(Icons.Outlined.Layers, "Sources", onSources)
                    ActionPill(Icons.Outlined.Equalizer, qualityLabel, onQuality)
                    ActionPill(
                        Icons.Outlined.ClosedCaption,
                        "Subs",
                        onSubtitles,
                        ageHint = subsAgeHint,
                    )
                    if (castMode && onMute != null) {
                        ActionPill(
                            if (muted) Icons.AutoMirrored.Outlined.VolumeOff
                            else Icons.AutoMirrored.Outlined.VolumeUp,
                            if (muted) "Unmute" else "Mute",
                            onMute,
                            emphasized = muted,
                        )
                    }
                    ActionPill(Icons.Outlined.Speed, speedLabel, onSpeed)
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
private fun ChromeIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val view = LocalView.current
    StageGlassDisc(
        onClick = {
            KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
            onClick()
        },
        size = 44.dp,
    ) {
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
    val view = LocalView.current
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
    StageGlassDisc(
        onClick = {
            KittyHaptics.perform(
                view,
                if (primary) KittyHaptics.Kind.Confirm else KittyHaptics.Kind.Tick,
            )
            onClick()
        },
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
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    emphasized: Boolean = false,
    ageHint: String? = null,
) {
    val view = LocalView.current
    val reduced = prefersReducedMotion()
    val shape = RoundedCornerShape(999.dp)
    val hint = ageHint?.trim()?.takeIf { it.isNotEmpty() }
    val scale by animateFloatAsState(
        targetValue = if (emphasized) 1.04f else 1f,
        animationSpec = if (reduced) {
            snap()
        } else {
            spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium)
        },
        label = "pillScale",
    )
    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (emphasized) 10.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.40f),
                spotColor = Color.Black.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(
                if (emphasized) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
            )
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (emphasized) 0.20f else 0.12f),
                        Color.Transparent,
                    ),
                ),
            )
            .border(
                0.5.dp,
                Color.White.copy(alpha = if (emphasized) 0.42f else 0.18f),
                shape,
            )
            .spacePress {
                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                onClick()
            }
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
            maxLines = 1,
        )
        if (hint != null) {
            CaptionDockAgeMicro(
                label = hint,
                live = subtitleAgeChipLive(hint),
                onSelectedChip = false,
            )
        }
    }
}
