// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySans
import site.anikitty.app.ui.theme.KittyTransition
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion

/** How long the list stays up when nobody presses anything. */
private const val TV_SHORTCUT_HINT_MS = 12_000L

/** One remote button and what it does on the player stage. */
internal data class TvShortcut(val button: String, val action: String)

/**
 * What the remote does on the stage, in the order a new viewer needs it.
 * Every entry is a key the stage actually handles — nothing aspirational.
 */
internal fun tvShortcuts(seekStepSeconds: Int): List<TvShortcut> {
    val step = seekStepSeconds.coerceAtLeast(1)
    return listOf(
        TvShortcut("D-pad centre", "Show the controls"),
        TvShortcut("Left / Right", "Back / forward $step seconds"),
        TvShortcut("Up / Down", "Show the controls"),
        TvShortcut("Play / Pause", "Play or pause"),
        TvShortcut("Rewind / Fast-forward", "Back / forward $step seconds"),
        TvShortcut("Menu (hold)", "Show this list"),
        TvShortcut("Back", "Close the player"),
    )
}

/**
 * Small overlay that lists the remote buttons.
 *
 * It is shown by holding the remote's menu button or from the player menu.
 * Back closes it, so does the Close button, and it leaves on its own after a
 * while so it can never sit over the picture. Motion follows the
 * reduced-motion setting.
 */
@Composable
internal fun TvShortcutHintOverlay(
    visible: Boolean,
    seekStepSeconds: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = prefersReducedMotion()
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        delay(TV_SHORTCUT_HINT_MS)
        onDismiss()
    }
    AnimatedVisibility(
        visible = visible,
        enter = KittyTransition.riseIn(reduced),
        exit = KittyTransition.riseOut(reduced),
        modifier = modifier,
    ) {
        val shape = RoundedCornerShape(18.dp)
        val rows = tvShortcuts(seekStepSeconds)
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .kittyFloatingChrome(shape = shape, elevation = 22.dp)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = "REMOTE SHORTCUTS",
                color = KittyMono.Silver,
                fontSize = 11.sp,
                fontWeight = FontWeight(750),
                fontFamily = KittySans,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.height(10.dp))
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .padding(vertical = 3.dp)
                        .clearAndSetSemantics {
                            contentDescription = "${row.button}: ${row.action}"
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.button,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight(650),
                        fontFamily = KittySans,
                        maxLines = 1,
                        modifier = Modifier.width(168.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = row.action,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = KittySans,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .playerFocusCue(RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .clearAndSetSemantics { contentDescription = "Close shortcut list" }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Close",
                        color = Color.Black,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight(650),
                        fontFamily = KittySans,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
