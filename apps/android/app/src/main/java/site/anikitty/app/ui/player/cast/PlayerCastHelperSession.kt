// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import site.anikitty.app.cast.CAST_STILL_STARTING
import site.anikitty.app.cast.CastSessionHelper
import site.anikitty.app.cast.CastStartup
import site.anikitty.app.cast.CastLifetime

/** CastContext obtain + media-committed latch for phone SoftReplace gates. */
internal data class PlayerCastHelperSession(
    val helper: CastSessionHelper?,
    val routeReason: String?,
    val mediaCommitted: Boolean,
    /** Clear the latch before a new loadOntoCast so SoftReplace waits for TV. */
    val markMediaPending: () -> Unit,
)

/**
 * Owns CastLifetime.obtain and the hasMediaCommitted poll so PlayerScreen
 * does not keep another bootstrap + latch block beside ABR/subtitle holders.
 */
@Composable
internal fun rememberPlayerCastHelperSession(
    context: Context,
    isCasting: Boolean,
    castAttachStarted: Boolean,
    castPending: Boolean,
): PlayerCastHelperSession {
    var castUnavailable by remember { mutableStateOf(CastStartup.reason) }
    var castHelper by remember { mutableStateOf<CastSessionHelper?>(null) }
    val castRouteReason = when {
        castUnavailable != null -> castUnavailable
        castHelper == null -> CAST_STILL_STARTING
        else -> null
    }
    DisposableEffect(Unit) {
        val stop = CastStartup.listen { next ->
            castUnavailable = next
            if (next == null && castHelper == null) {
                castHelper = CastLifetime.obtain(context.applicationContext)
            }
        }
        onDispose(stop)
    }

    var castMediaCommitted by remember { mutableStateOf(false) }
    LaunchedEffect(castHelper, castAttachStarted, castPending, isCasting) {
        if (isCasting) {
            castMediaCommitted = true
            return@LaunchedEffect
        }
        if (!castAttachStarted && !castPending) {
            castMediaCommitted = false
            return@LaunchedEffect
        }
        while (true) {
            val ready = castHelper?.hasMediaCommitted() == true
            castMediaCommitted = ready
            if (ready) return@LaunchedEffect
            delay(50)
        }
    }

    return PlayerCastHelperSession(
        helper = castHelper,
        routeReason = castRouteReason,
        mediaCommitted = castMediaCommitted,
        markMediaPending = { castMediaCommitted = false },
    )
}
