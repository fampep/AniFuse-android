// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    return if (parts.isEmpty()) "You're all caught up" else parts.joinToString(" · ")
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
                    .heightIn(min = 40.dp)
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
