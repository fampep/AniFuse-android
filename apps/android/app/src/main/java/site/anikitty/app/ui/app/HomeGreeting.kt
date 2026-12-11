// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/** "Good evening, name" by the local hour; a plain "Welcome back" without a name. */
internal fun homeGreeting(hour: Int, name: String?): String {
    val part = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        in 18..22 -> "Good evening"
        else -> "Late night"
    }
    val who = name?.trim()?.takeIf { it.isNotEmpty() && '@' !in it }
    return if (who == null) "Welcome back" else "$part, $who"
}

/** One quiet line under the greeting: what is waiting, or that nothing is. */
internal fun homeGreetingLine(inProgress: Int, airingToday: Int): String {
    val parts = listOfNotNull(
        inProgress.takeIf { it > 0 }?.let { "$it in progress" },
        airingToday.takeIf { it > 0 }?.let { "$it airing today" },
    )
    return if (parts.isEmpty()) "Pick something to watch" else parts.joinToString(" · ")
}

/**
 * Greeting row under the home bar: who and what is waiting on the left,
 * an outline "Surprise me" pill on the right that opens a random title
 * from the shelves already loaded.
 */
@Composable
internal fun HomeGreeting(
    greeting: String,
    line: String,
    onSurprise: (() -> Unit)?,
    modifier: Modifier = Modifier,
    level: site.anikitty.app.data.account.LevelDto? = null,
    onLevel: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        HomeGreetingRow(greeting, line, onSurprise, Modifier)
        if (level != null) {
            HomeLevelChip(
                level = level,
                onClick = onLevel,
                modifier = Modifier.padding(start = KittySpace.md, bottom = KittySpace.smd),
            )
        }
        HomeHiddenSections(
            modifier = Modifier.padding(start = KittySpace.md, bottom = KittySpace.smd),
        )
    }
}

/**
 * Small "N hidden sections" pill under the greeting. It only appears when a row
 * is hidden, and opens the list that brings rows back — the other half of the
 * hide control on every section header. The choice lives in the same
 * `anikitty_home` preferences as the rest of the layout.
 */
@Composable
private fun HomeHiddenSections(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { sharedHomeLayoutStore(context) }
    var open by remember { mutableStateOf(false) }
    val hidden = store.hiddenSections()
    if (hidden.isEmpty()) return
    val palette = LocalKittyPalette.current
    val pill = RoundedCornerShape(KittyRadius.pill)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(pill)
            .border(1.dp, Color.White, pill)
            .spacePress { open = true }
            .semantics {
                role = Role.Button
                contentDescription = "${hidden.size} hidden sections. Bring one back"
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = palette.text, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (hidden.size == 1) "1 hidden section" else "${hidden.size} hidden sections",
            style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold),
            color = palette.text,
        )
    }
    if (open) {
        KittyBottomSheet(title = "Hidden sections", onDismiss = { open = false }) {
            hidden.forEach { section ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        section.title,
                        style = KittyType.body,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Show",
                        style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.text,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(pill)
                            .border(1.dp, Color.White, pill)
                            .spacePress { store.show(section.id) }
                            .semantics {
                                role = Role.Button
                                contentDescription = "Show ${section.title} on Home"
                            }
                            .padding(horizontal = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeGreetingRow(
    greeting: String,
    line: String,
    onSurprise: (() -> Unit)?,
    modifier: Modifier,
) {
    val palette = LocalKittyPalette.current
    val pill = RoundedCornerShape(KittyRadius.pill)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .padding(top = KittySpace.xs, bottom = KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                greeting,
                style = KittyType.section.copy(fontWeight = FontWeight.Bold),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                line,
                style = KittyType.meta,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (onSurprise != null) {
            Spacer(Modifier.width(KittySpace.sm))
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(pill)
                    .border(1.dp, Color.White, pill)
                    .spacePress(onSurprise)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Surprise me: open a random title"
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Surprise me", style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold), color = palette.text)
            }
        }
    }
}
