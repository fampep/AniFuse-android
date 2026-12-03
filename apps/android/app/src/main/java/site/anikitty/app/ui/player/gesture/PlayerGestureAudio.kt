// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.View
import site.anikitty.app.ui.theme.KittyHaptics

/** Current window / system brightness as 0.01..1. */
internal fun brightnessFraction(activity: Activity): Float {
    val current = activity.window.attributes.screenBrightness
    if (current >= 0f) return current.coerceIn(0.01f, 1f)
    val raw = Settings.System.getInt(
        activity.contentResolver,
        Settings.System.SCREEN_BRIGHTNESS,
        128,
    )
    return (raw / 255f).coerceIn(0.01f, 1f)
}

internal fun applyBrightness(activity: Activity, fraction: Float) {
    activity.window.attributes = activity.window.attributes.apply {
        screenBrightness = fraction.coerceIn(0.01f, 1f)
    }
}

/** Music stream volume as 0..1. */
internal fun volumeFraction(context: Context): Float {
    val audio = context.getSystemService(AudioManager::class.java) ?: return 0f
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
}

internal fun applyVolumeFraction(context: Context, fraction: Float) {
    val audio = context.getSystemService(AudioManager::class.java) ?: return
    val stream = AudioManager.STREAM_MUSIC
    val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    val next = (fraction.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
    if (next != audio.getStreamVolume(stream)) audio.setStreamVolume(stream, next, 0)
}

/** Edge ticks + window brightness nudge for vertical gesture scrub. */
internal fun nudgeBrightness(context: Context, view: View, delta: Float): Float {
    val activity = context as? Activity ?: return 0.5f
    val base = brightnessFraction(activity)
    val next = (base + delta).coerceIn(0.01f, 1f)
    if (base <= 0.02f && next <= 0.02f || base >= 0.99f && next >= 0.99f) {
        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
    }
    activity.window.attributes = activity.window.attributes.apply { screenBrightness = next }
    return next
}

/** Discrete music-stream steps with edge haptic for vertical gesture scrub. */
internal fun nudgeVolume(context: Context, view: View, delta: Float): Float {
    val audio = context.getSystemService(AudioManager::class.java) ?: return 0f
    val stream = AudioManager.STREAM_MUSIC
    val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    val current = audio.getStreamVolume(stream)
    val steps = when {
        delta > 0.012f -> 1
        delta < -0.012f -> -1
        else -> 0
    }
    val next = (current + steps).coerceIn(0, max)
    if (steps != 0 && (next == 0 || next == max) && next != current) {
        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
    }
    if (next != current) audio.setStreamVolume(stream, next, 0)
    return next / max.toFloat()
}
