// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Whether decorative loops (orbiting glyphs, pulsing halos) should run.
 *
 * Android's "Remove animations" accessibility setting and battery saver both
 * land here as an animator duration scale of zero. Honour it: a search glyph
 * that never stops orbiting costs a frame every 16 ms for as long as the
 * screen is open, and on a low-end phone that is the difference between a
 * smooth list and a stuttering one.
 */
object Motion {
    /** Pure form of the check, so it can be tested without a Context. */
    fun animationsAllowed(scale: Float): Boolean = scale > 0f

    fun systemScale(context: Context): Float = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)
}

/** True when the device asked for reduced motion. */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    return remember(context) { !Motion.animationsAllowed(Motion.systemScale(context)) }
}
