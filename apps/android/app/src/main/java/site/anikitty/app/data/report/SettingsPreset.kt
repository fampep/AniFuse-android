// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.report

import android.content.Context
import site.anikitty.app.ui.app.HomeCatalog
import site.anikitty.app.ui.app.HomeLayoutStore
import site.anikitty.app.ui.theme.LookState

/**
 * One-tap setups so a new phone (or a user who has fiddled with everything)
 * lands on a sane playback/appearance profile without walking every settings
 * page. Every write goes through the same preference keys the player and the
 * theme already read, so nothing drifts.
 */
enum class SetupPreset(val label: String, val blurb: String) {
    BINGE(
        label = "Binge",
        blurb = "Autoplay, skip intros, every home row on. The default.",
    ),
    DATA_SAVER(
        label = "Data saver",
        blurb = "Caps streaming quality and trims Home to the essentials.",
    ),
    CINEMA(
        label = "Cinema",
        blurb = "No autoplay, no auto-skip, best available quality.",
    ),
}

private const val PLAYER_PREFS = "anikitty_player"
private const val WATCH_PREFS = "anikitty_watch"
private const val LOOK_PREFS = "anikitty_look"

/** Bitrate ceiling in bits per second; 0 means "let ABR decide". */
internal fun qualityCeilingFor(preset: SetupPreset): Int = when (preset) {
    SetupPreset.DATA_SAVER -> 1_200_000
    SetupPreset.BINGE, SetupPreset.CINEMA -> 0
}

fun applySetupPreset(
    context: Context,
    homeLayout: HomeLayoutStore,
    preset: SetupPreset,
) {
    val playerPrefs = context.getSharedPreferences(PLAYER_PREFS, Context.MODE_PRIVATE)
    val watchPrefs = context.getSharedPreferences(WATCH_PREFS, Context.MODE_PRIVATE)
    val lookPrefs = context.getSharedPreferences(LOOK_PREFS, Context.MODE_PRIVATE)

    playerPrefs.edit()
        .putBoolean("auto_next", preset != SetupPreset.CINEMA)
        .putBoolean("auto_skip", preset != SetupPreset.CINEMA)
        .putFloat("playback_speed", 1f)
        .putInt("volume_boost", if (preset == SetupPreset.CINEMA) 1 else 0)
        .putInt("quality_ceiling", qualityCeilingFor(preset))
        .apply()

    watchPrefs.edit().putString("audio", "sub").apply()

    lookPrefs.edit()
        .putString("look", if (preset == SetupPreset.DATA_SAVER) "amoled" else "glass")
        .apply()

    val sections = homeLayout.sections().map { it.id }
    val hidden = when (preset) {
        SetupPreset.DATA_SAVER -> HomeCatalog.hiddenByDefault
        SetupPreset.BINGE, SetupPreset.CINEMA -> emptySet()
    }
    homeLayout.applyLayout(sections, hidden)

    // Keep the in-memory look state in step with the prefs we just wrote.
    LookState.ensure(context)
    LookState.setLook(context, lookPrefs.getString("look", "glass") ?: "glass")
}
