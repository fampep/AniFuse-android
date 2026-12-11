// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.media3.ui.AspectRatioFrameLayout
import kotlin.math.abs

/** Root settings sheet. Kept out of PlayerScreen so the sheet can grow on its own. */
@Composable
internal fun PlayerSettingsRoot(
    compact: Boolean,
    playbackSpeed: Float,
    sourcesValue: String,
    qualityLabel: String,
    audioValue: String,
    volumeBoost: Int,
    autoSkip: Boolean,
    autoSkipCredits: Boolean,
    autoNext: Boolean,
    seekStepSeconds: Int,
    swipeTravelLabel: String = "Normal",
    subLabel: String,
    showEpisodes: Boolean,
    episode: Int,
    showNext: Boolean,
    resizeMode: Int,
    sleepChoice: Int,
    sleepRemainingMs: Long = 0L,
    playbackEnded: Boolean,
    castBlocks: Boolean,
    pipEnabled: Boolean = true,
    nightMode: Boolean = false,
    television: Boolean = false,
    menuActions: PlayerMenuActions,
    onAutoSkip: (Boolean) -> Unit,
    onAutoSkipCredits: (Boolean) -> Unit,
    onAutoNext: (Boolean) -> Unit,
    onPipEnabled: (Boolean) -> Unit = {},
    onNightMode: (Boolean) -> Unit = {},
    onShowShortcuts: () -> Unit = {},
    onOpenSources: () -> Unit,
    onOpenQuality: () -> Unit,
) {
    val speedValue = if (abs(playbackSpeed - 1f) < 0.01f) "Normal" else speedLabel(playbackSpeed)
    PlayerMenuRow(
        label = "Speed",
        value = speedValue,
        icon = Icons.Outlined.Speed,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Speed) },
    )
    PlayerMenuRow(
        label = "Sources",
        value = sourcesValue,
        icon = Icons.Outlined.VideoLibrary,
        showChevron = true,
        onClick = onOpenSources,
    )
    PlayerMenuRow(
        label = "Quality",
        value = menuQualityValue(qualityLabel),
        icon = Icons.Outlined.Equalizer,
        showChevron = true,
        onClick = onOpenQuality,
    )
    PlayerMenuRow(
        label = "Audio",
        value = audioValue,
        icon = Icons.Outlined.Translate,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Audio) },
    )
    PlayerMenuRow(
        label = "Volume Boost",
        value = boostLabel(volumeBoost),
        icon = Icons.AutoMirrored.Outlined.VolumeUp,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Volume) },
    )
    PlayerMenuRow(
        label = "Skip intros",
        icon = Icons.Outlined.FastForward,
        selected = autoSkip,
        onClick = { onAutoSkip(!autoSkip) },
    )
    PlayerMenuRow(
        label = "Skip credits",
        icon = Icons.Outlined.SkipNext,
        selected = autoSkipCredits,
        onClick = { onAutoSkipCredits(!autoSkipCredits) },
    )
    if (showEpisodes || showNext) {
        PlayerMenuRow(
            label = "Play the next episode",
            icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
            selected = autoNext,
            onClick = { onAutoNext(!autoNext) },
        )
    }
    PlayerMenuRow(
        label = "Seek step",
        value = "${seekStepSeconds}s",
        icon = Icons.Outlined.Replay,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Seek) },
    )
    PlayerMenuRow(
        label = "Edge swipe",
        value = swipeTravelLabel,
        icon = Icons.Outlined.SwapVert,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Gesture) },
    )
    PlayerMenuSectionLabel("Captions")
    PlayerMenuRow(
        label = "Subtitles & style",
        value = subLabel,
        icon = Icons.Outlined.ClosedCaption,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Subs) },
    )
    PlayerMenuSectionLabel("Watch")
    if (showEpisodes) {
        PlayerMenuRow(
            label = "Episodes",
            value = "E$episode",
            icon = Icons.Outlined.VideoLibrary,
            showChevron = true,
            onClick = menuActions.openEpisodes,
        )
    }
    if (showNext) {
        PlayerMenuRow(
            label = "Next episode",
            icon = Icons.Outlined.SkipNext,
            showChevron = true,
            onClick = menuActions.nextEpisode,
        )
    }
    PlayerMenuRow(
        label = "Screen fit",
        value = resizeLabel(resizeMode),
        icon = Icons.Outlined.AspectRatio,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Resize) },
    )
    PlayerMenuRow(
        label = "Night mode",
        icon = Icons.Outlined.DarkMode,
        selected = nightMode,
        onClick = { onNightMode(!nightMode) },
    )
    PlayerMenuRow(
        label = "Picture in picture",
        icon = Icons.Outlined.PictureInPicture,
        selected = pipEnabled,
        onClick = { onPipEnabled(!pipEnabled) },
    )
    PlayerMenuRow(
        label = "Sleep timer",
        value = sleepMenuValue(sleepChoice, sleepRemainingMs),
        icon = Icons.Outlined.Bedtime,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Sleep) },
    )
    PlayerMenuRow(
        label = "Lock the screen",
        icon = Icons.Outlined.Lock,
        showChevron = true,
        onClick = menuActions.lockControls,
    )
    if (compact) {
        PlayerMenuRow(
            label = "Screenshot",
            icon = Icons.Outlined.PhotoCamera,
            showChevron = true,
            onClick = menuActions.screenshot,
        )
        if (pipEnabled && !playbackEnded && !castBlocks) {
            PlayerMenuRow(
                label = "Enter picture in picture",
                icon = Icons.Outlined.PictureInPicture,
                showChevron = true,
                onClick = menuActions.enterPip,
            )
        }
    }
    PlayerMenuSectionLabel("Help")
    if (television) {
        PlayerMenuRow(
            label = "Remote shortcuts",
            icon = Icons.Outlined.SettingsRemote,
            showChevron = true,
            onClick = onShowShortcuts,
        )
    }
    PlayerMenuRow(
        label = "Report a problem",
        icon = Icons.Outlined.Flag,
        showChevron = true,
        onClick = menuActions.report,
    )
}

@Composable
internal fun PlayerSpeedPage(
    playbackSpeed: Float,
    resizeMode: Int,
    onSpeed: (Float) -> Unit,
    onResize: (Int) -> Unit,
) {
    PlayerSpeedReadout(playbackSpeed = playbackSpeed, onSpeed = onSpeed)
    PlayerMenuSectionLabel("Presets")
    GlassResolutionChipRow(
        options = PLAYER_SPEED_PRESETS.map { it.toString() to speedLabel(it) },
        selectedId = PLAYER_SPEED_PRESETS.firstOrNull { abs(it - playbackSpeed) < 0.01f }?.toString() ?: "",
        onSelect = { id -> id.toFloatOrNull()?.let(onSpeed) },
    )
    PlayerMenuSectionLabel("Display")
    listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Fill",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch",
    ).forEach { (mode, label) ->
        PlayerMenuRow(
            label = label,
            icon = Icons.Outlined.AspectRatio,
            selected = resizeMode == mode,
            onClick = { onResize(mode) },
        )
    }
}

/** Big speed readout with ±0.1× steps and a slider (0.5× to 3×). */
@Composable
private fun PlayerSpeedReadout(
    playbackSpeed: Float,
    onSpeed: (Float) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SpeedStepButton(
                icon = Icons.Outlined.Remove,
                description = "Slower",
                enabled = playbackSpeed > PLAYER_SPEED_MIN + 0.001f,
                onClick = { onSpeed(stepSpeed(playbackSpeed, up = false)) },
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    speedLabel(playbackSpeed),
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    speedMood(playbackSpeed).uppercase(),
                    color = Color.White.copy(alpha = 0.56f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                )
            }
            SpeedStepButton(
                icon = Icons.Outlined.Add,
                description = "Faster",
                enabled = playbackSpeed < PLAYER_SPEED_MAX - 0.001f,
                onClick = { onSpeed(stepSpeed(playbackSpeed, up = true)) },
            )
        }
        Slider(
            value = playbackSpeed.coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX),
            onValueChange = { onSpeed(snapSpeed(it)) },
            valueRange = PLAYER_SPEED_MIN..PLAYER_SPEED_MAX,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (abs(playbackSpeed - 1f) >= 0.01f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .clickable(role = Role.Button) { onSpeed(1f) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset to 1×", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SpeedStepButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            // v3 edge: 1dp #292929, glyph in #E8E8E8.
            .border(
                1.dp,
                if (enabled) site.anikitty.app.ui.theme.KittyMono.Line else Color.White.copy(alpha = 0.12f),
                CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color(0xFFE8E8E8).copy(alpha = if (enabled) 1f else 0.32f),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
internal fun PlayerVolumeBoostPage(
    volumeBoost: Int,
    onSelect: (Int) -> Unit,
) {
    listOf(0 to "Off", 1 to "Low", 2 to "Medium", 3 to "High").forEach { (level, label) ->
        PlayerMenuRow(
            label = label,
            selected = volumeBoost == level,
            onClick = { onSelect(level) },
        )
    }
}

@Composable
internal fun PlayerAudioPage(
    audio: String,
    selectedAudioId: String,
    audioOptions: List<AudioOption>,
    showOutput: Boolean,
    mediaVolume: Int,
    mediaVolumeMax: Int,
    onPickAudio: ((String) -> Unit)?,
    onSelectAudio: (String) -> Unit,
    onVolumePercent: (Int) -> Unit,
) {
    if (onPickAudio != null) {
        PlayerMenuSectionLabel("Language")
        GlassResolutionChipRow(
            options = listOf("sub" to "Sub", "dub" to "Dub"),
            selectedId = glassAudioModeSelectedId(audio),
            onSelect = { id ->
                onSelectAudio("auto")
                onPickAudio.invoke(id)
            },
        )
    }
    val embedded = audioOptions
    if (embedded.isNotEmpty()) {
        PlayerMenuSectionLabel("Track")
        val activeName = embedded
            .firstOrNull { it.selectedByPlayer }
            ?.label
            ?.substringBefore(" ·")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val autoLabel = activeName?.let { "Auto · $it" } ?: "Auto"
        GlassResolutionChipRow(
            options = listOf("auto" to autoLabel) +
                embedded.map { it.id to it.label },
            selectedId = if (selectedAudioId == "auto") "auto" else selectedAudioId,
            onSelect = onSelectAudio,
        )
    } else if (onPickAudio == null) {
        PlayerMenuSectionLabel("Track")
        GlassResolutionChipRow(
            options = listOf(
                "auto" to glassAudioModeChipLabel(
                    if (audio == "dub") "Dub" else "Sub",
                ),
            ),
            selectedId = "auto",
            onSelect = onSelectAudio,
        )
    }
    if (showOutput) {
        PlayerMenuSectionLabel("Output")
        val volumePct = (mediaVolume * 100) / mediaVolumeMax.coerceAtLeast(1)
        val presets = listOf(0, 25, 50, 75, 100)
        // Add the live percentage so the selected chip matches what is audible;
        // the 0 preset only reads "Mute" and only selects when truly muted.
        val options = (presets + volumePct).distinct().sorted().map { level ->
            level.toString() to if (level == 0) "Mute" else "$level%"
        }
        GlassResolutionChipRow(
            options = options,
            selectedId = if (mediaVolume == 0) "0" else volumePct.toString(),
            onSelect = { id ->
                id.toIntOrNull()?.let(onVolumePercent)
            },
        )
    }
}

@Composable
internal fun PlayerResizePage(
    resizeMode: Int,
    onSelect: (Int) -> Unit,
) {
    PlayerMenuSectionLabel("How the video fills the screen")
    listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to ("Fit" to "Black bars"),
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to ("Fill" to "Crop the edges"),
        AspectRatioFrameLayout.RESIZE_MODE_FILL to ("Stretch" to "May look wide or tall"),
    ).forEach { (mode, pair) ->
        PlayerMenuRow(
            label = pair.first,
            value = pair.second,
            selected = resizeMode == mode,
            onClick = { onSelect(mode) },
        )
    }
}

@Composable
internal fun PlayerSleepPage(
    sleepChoice: Int,
    remainingMs: Long = 0L,
    onSelect: (Int) -> Unit,
) {
    listOf(
        0 to "Off",
        15 to "15 minutes",
        30 to "30 minutes",
        45 to "45 minutes",
        60 to "60 minutes",
        -1 to "End of this episode",
    ).forEach { (value, label) ->
        PlayerMenuRow(
            label = label,
            // The armed row shows what is left, not just the length picked.
            value = if (value > 0 && value == sleepChoice && remainingMs > 0L) {
                sleepRemainingLabel(remainingMs)
            } else {
                ""
            },
            selected = sleepChoice == value,
            onClick = { onSelect(value) },
        )
    }
}

/** Whether a skip marker of [kind] should jump on its own. Recaps always do. */
internal fun autoSkipFor(kind: String, intros: Boolean, credits: Boolean): Boolean = when (kind) {
    "recap" -> true
    "intro" -> intros
    "credits", "preview" -> credits
    else -> false
}

/**
 * The decision the skip loop actually makes, in one place. A marker that jumps
 * on its own must never also raise the Skip chip — otherwise the chip flashes
 * for a frame before the seek lands. With the setting off this is false for
 * intros and outros, so the chip stays up and the viewer is asked.
 */
internal fun autoSkipActive(kind: String, intros: Boolean, credits: Boolean): Boolean =
    kind == "recap" || autoSkipFor(kind, intros, credits)

/** Seek step for double-tap and the rewind / forward buttons. */
@Composable
internal fun PlayerSeekStepPage(
    seekStepSeconds: Int,
    onSelect: (Int) -> Unit,
) {
    PlayerMenuSectionLabel("How far a double-tap skips")
    PLAYER_SEEK_STEP_OPTIONS.forEach { seconds ->
        PlayerMenuRow(
            label = "$seconds seconds",
            selected = seekStepSeconds == seconds,
            onClick = { onSelect(seconds) },
        )
    }
}

/** The step choices the player offers. Settings → Playback writes the same key. */
internal val PLAYER_SEEK_STEP_OPTIONS = listOf(5, 10, 30)

/**
 * How far a vertical edge swipe must travel before volume / brightness
 * moves. Short needs half the stage for the full range, Long one and a half.
 */
@Composable
internal fun PlayerSwipeTravelPage(
    travelId: Int,
    onSelect: (Int) -> Unit,
) {
    PlayerMenuSectionLabel("Volume and brightness swipes")
    PlayerSwipeTravel.entries.forEach { travel ->
        PlayerMenuRow(
            label = travel.label,
            value = when (travel) {
                PlayerSwipeTravel.Short -> "Half the screen"
                PlayerSwipeTravel.Normal -> "Whole screen"
                PlayerSwipeTravel.Long -> "One and a half screens"
            },
            selected = travelId == travel.id,
            onClick = { onSelect(travel.id) },
        )
    }
}
