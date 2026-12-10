// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType

/** One reversible action: what happened, and how to put it back. */
internal data class UndoNote(
    val id: Long,
    val message: String,
    val undo: () -> Unit,
    val shownAtMs: Long,
    val lifetimeMs: Long = UNDO_LIFETIME_MS,
) {
    fun expired(nowMs: Long): Boolean = nowMs - shownAtMs >= lifetimeMs
}

internal const val UNDO_LIFETIME_MS = 5_000L

/**
 * App-wide "Removed · Undo" bar. A newer note replaces the older one (the
 * older removal simply stays done); Undo runs the action once and clears.
 */
internal object UndoBar {
    var current by mutableStateOf<UndoNote?>(null)
        private set
    private var nextId = 1L

    fun show(message: String, nowMs: Long = System.currentTimeMillis(), undo: () -> Unit) {
        current = UndoNote(nextId++, message, undo, nowMs)
    }

    /** Runs the undo for [id] when it is still the visible note. Returns whether it ran. */
    fun undo(id: Long): Boolean {
        val note = current?.takeIf { it.id == id } ?: return false
        current = null
        note.undo()
        return true
    }

    fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }
}

/** Solid black bar with a hairline edge and a white "Undo" pill; sits above the dock. */
@Composable
internal fun UndoBarHost(bottomInset: Dp, modifier: Modifier = Modifier) {
    val note = UndoBar.current
    LaunchedEffect(note?.id) {
        val shown = note ?: return@LaunchedEffect
        delay(shown.lifetimeMs)
        UndoBar.dismiss(shown.id)
    }
    val reduced = site.anikitty.app.ui.theme.prefersReducedMotion()
    AnimatedVisibility(
        visible = note != null,
        enter = site.anikitty.app.ui.theme.KittyTransition.chromeIn(reduced) { it / 2 },
        exit = site.anikitty.app.ui.theme.KittyTransition.chromeOut(reduced) { it / 2 },
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = bottomInset, start = KittySpace.md, end = KittySpace.md),
    ) {
        val shown = note ?: return@AnimatedVisibility
        val shape = RoundedCornerShape(KittyRadius.xs)
        val pill = RoundedCornerShape(KittyRadius.pill)
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, shape)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(start = KittySpace.md, end = KittySpace.xs, top = KittySpace.xs, bottom = KittySpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shown.message,
                style = KittyType.body,
                color = KittyMono.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(KittySpace.sm))
            IconTextAction(
                Icons.AutoMirrored.Outlined.Undo,
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(pill)
                    .background(KittyMono.White)
                    .spacePress { UndoBar.undo(shown.id) }
                    .semantics { role = Role.Button }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                tint = KittyMono.Black,
            ) {
                Text(
                    "Undo",
                    style = KittyType.chip.copy(fontWeight = FontWeight.Bold),
                    color = KittyMono.Black
                )
            }
        }
    }
}

/** "Removed Frieren from Continue watching"; long titles are clipped so the line stays short. */
internal fun continueUndoMessage(title: String): String {
    val clean = title.trim().ifEmpty { "Title" }
    val short = if (clean.length > 32) clean.take(31).trimEnd() + "…" else clean
    return "Removed $short from Continue watching"
}
