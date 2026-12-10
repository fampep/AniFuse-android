// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalInspectionMode
import site.anikitty.app.ui.theme.prefersReducedMotion

/**
 * Pure form of the "remove animations" check, kept so it can be tested
 * without a Context. [rememberReducedMotion] is what screens should call.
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

/**
 * True when the device asked for reduced motion.
 *
 * Thin wrapper over the one switch in `ui/theme/Motion.kt`, so decorative
 * loops and screen transitions cannot drift apart. Previews report reduced
 * motion so a design-time render never runs an endless loop.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return true
    return prefersReducedMotion()
}
