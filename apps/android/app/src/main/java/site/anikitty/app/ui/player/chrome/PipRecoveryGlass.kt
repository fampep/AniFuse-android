// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.PlayerChrome

/**
 * PiP window is too small for full-screen recovery chrome — surface the same
 * Media3 failover / stall signals in a single top-safe glass pill.
 */
internal fun pipRecoveryVisible(
    inPip: Boolean,
    castScreenUp: Boolean,
    error: String?,
    ready: Boolean,
    buffering: Boolean,
    recoveryNote: String?,
    refreshingSources: Boolean,
    playbackEnded: Boolean = false,
): Boolean {
    if (!inPip) return false
    if (error != null) return false
    if (castScreenUp) return false
    if (refreshingSources) return true
    if (playbackEnded) return false
    if (!ready) return true
    if (buffering) return true
    if (!recoveryNote.isNullOrBlank()) return true
    return false
}

/** Failover plate title while sources refresh — same as full-screen failover glass. */
internal fun pipRecoveryRefreshingLabel(
    recoveryNote: String?,
    failoverMode: PlayerFailoverMode?,
    failoverHostHint: String?,
): String {
    val note = recoveryNote?.trim().orEmpty()
    if (note.contains("switching", ignoreCase = true) && note.contains("source", ignoreCase = true)) {
        return "Switching source"
    }
    if (note.isNotEmpty()) return note
    if (failoverMode != null) return failoverGlassTitle(failoverMode, failoverHostHint)
    return "Looking for a fresh stream…"
}

/** One-line PiP copy for loading, buffering, and source failover. */
internal fun pipRecoveryLabel(
    ready: Boolean,
    buffering: Boolean,
    recoveryNote: String?,
    refreshingSources: Boolean,
    playbackEnded: Boolean = false,
    bufferingGlass: PlayerBufferingGlassInput? = null,
    failoverMode: PlayerFailoverMode? = null,
    failoverHostHint: String? = null,
): String {
    if (refreshingSources) {
        return pipRecoveryRefreshingLabel(
            recoveryNote = recoveryNote,
            failoverMode = failoverMode,
            failoverHostHint = failoverHostHint,
        )
    }
    val note = recoveryNote?.trim().orEmpty()
    if (note.isNotEmpty()) return note
    if (playbackEnded) return ""
    if (!ready) return "Loading"
    if (buffering) {
        if (bufferingGlass != null) return playerBufferingGlassLabel(bufferingGlass)
        return "Buffering"
    }
    return ""
}

/** Hold the last recovery copy so fade-out cannot snap to "Loading". */
internal fun pipRecoveryHeldLabel(visible: Boolean, nextLabel: String, held: String): String {
    val trimmed = nextLabel.trim()
    if (visible && trimmed.isNotEmpty()) return trimmed
    if (!visible && held.isNotEmpty()) return held
    return trimmed
}

@Composable
internal fun PipRecoveryGlass(
    label: String,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    var held by remember { mutableStateOf("") }
    held = pipRecoveryHeldLabel(visible = visible, nextLabel = label, held = held)
    val shown = held.ifBlank { label }
    val shape = RoundedCornerShape(999.dp)
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reduced) { -it / 4 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reduced) { -it / 4 },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .kittyFloatingChrome(shape = shape, elevation = 14.dp)
                .clearAndSetSemantics {
                    contentDescription = shown
                    liveRegion = LiveRegionMode.Polite
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.92f),
                strokeWidth = 2.dp,
                modifier = Modifier.size(14.dp),
            )
            Text(
                shown,
                color = PlayerChrome.Paper,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 7.dp),
            )
        }
    }
}