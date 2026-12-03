// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SkipNext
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
    subLabel: String,
    showEpisodes: Boolean,
    episode: Int,
    showNext: Boolean,
    resizeMode: Int,
    sleepChoice: Int,
    playbackEnded: Boolean,
    castBlocks: Boolean,
    menuActions: PlayerMenuActions,
    onAutoSkip: (Boolean) -> Unit,
    onOpenSources: () -> Unit,
    onOpenQuality: () -> Unit,
) {
    val speedValue = if (abs(playbackSpeed - 1f) < 0.01f) "Normal" else speedLabel(playbackSpeed)
    PlayerMenuRow(
        label = "Play Speed",
        value = speedValue,
        icon = Icons.Outlined.PlayCircle,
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
        label = "Audio Tracks",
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
        label = "Auto-skip intros & outros",
        icon = Icons.Outlined.SkipNext,
        selected = autoSkip,
        onClick = { onAutoSkip(!autoSkip) },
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
        label = "Picture",
        value = resizeLabel(resizeMode),
        icon = Icons.Outlined.AspectRatio,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Resize) },
    )
    PlayerMenuRow(
        label = "Sleep timer",
        value = sleepLabel(sleepChoice),
        icon = Icons.Outlined.Bedtime,
        showChevron = true,
        onClick = { menuActions.openPage(PlayerMenuPage.Sleep) },
    )
    PlayerMenuRow(
        label = "Lock controls",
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
        if (!playbackEnded && !castBlocks) {
            PlayerMenuRow(
                label = "Picture in picture",
                icon = Icons.Outlined.PictureInPicture,
                showChevron = true,
                onClick = menuActions.enterPip,
            )
        }
    }
    PlayerMenuSectionLabel("Help")
    PlayerMenuRow(
        label = "Report a problem",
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
    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { rate ->
        PlayerMenuRow(
            label = if (abs(rate - 1f) < 0.01f) "1.0x" else speedLabel(rate),
            selected = abs(playbackSpeed - rate) < 0.01f,
            onClick = { onSpeed(rate) },
        )
    }
    PlayerMenuSectionLabel("Display")
    listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Fill",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Zoom",
    ).forEach { (mode, label) ->
        PlayerMenuRow(
            label = label,
            selected = resizeMode == mode,
            onClick = { onResize(mode) },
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
        val buckets = listOf(0, 25, 50, 75, 100)
        GlassResolutionChipRow(
            options = buckets.map { level ->
                level.toString() to if (level == 0) "Mute" else "$level%"
            },
            selectedId = (
                buckets.minByOrNull { abs(it - volumePct) } ?: 0
                ).toString(),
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
    listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Fill",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch",
    ).forEach { (mode, label) ->
        PlayerMenuRow(
            label = label,
            selected = resizeMode == mode,
            onClick = { onSelect(mode) },
        )
    }
}

@Composable
internal fun PlayerSleepPage(
    sleepChoice: Int,
    onSelect: (Int) -> Unit,
) {
    listOf(
        0 to "Off",
        15 to "15 minutes",
        30 to "30 minutes",
        45 to "45 minutes",
        -1 to "End of this episode",
    ).forEach { (value, label) ->
        PlayerMenuRow(
            label = label,
            selected = sleepChoice == value,
            onClick = { onSelect(value) },
        )
    }
}
