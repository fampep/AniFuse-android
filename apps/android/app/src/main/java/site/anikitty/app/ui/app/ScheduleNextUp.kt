// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * The next release worth a countdown: the soonest one from the viewer's list
 * within [windowSec], else the soonest one at all. Null once everything aired.
 */
internal fun nextUpSlot(
    slots: List<AiringSlot>,
    nowSec: Long,
    followed: Set<Int>,
    windowSec: Long = 24L * 60L * 60L,
): AiringSlot? {
    val ahead = slots.filter { it.airingAtEpochSec > nowSec }.sortedBy { it.airingAtEpochSec }
    if (ahead.isEmpty()) return null
    return ahead.firstOrNull { it.anime.id in followed && it.airingAtEpochSec - nowSec <= windowSec }
        ?: ahead.first()
}

/** "in 2h 05m", "in 4m", "any second". */
internal fun nextUpCountdown(leftSec: Long): String {
    if (leftSec <= 30L) return "any second"
    val hours = leftSec / 3_600
    val mins = (leftSec % 3_600) / 60
    return when {
        hours >= 24 -> "in ${hours / 24}d ${hours % 24}h"
        hours > 0 -> "in ${hours}h ${mins.toString().padStart(2, '0')}m"
        else -> "in ${mins.coerceAtLeast(1)}m"
    }
}

/** Top-of-day card: cover, title, EP, and a live countdown (ticks every 30 s). */
@Composable
internal fun ScheduleNextUpCard(
    slot: AiringSlot,
    onList: Boolean,
    timeLabel: String,
    onOpen: (AnimeSummary, Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val nowSec by produceState(System.currentTimeMillis() / 1000L, slot.airingAtEpochSec) {
        while (true) {
            value = System.currentTimeMillis() / 1000L
            delay(30_000L)
        }
    }
    val left = (slot.airingAtEpochSec - nowSec).coerceAtLeast(0L)
    // UI v3 card: 12dp on a #292929 edge, 8dp art, 12.5/650 title, 10.5 Ash facts.
    val shape = RoundedCornerShape(KittyRadius.sm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = KittySpace.sm, bottom = KittySpace.xs)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress { onOpen(slot.anime, slot.episode) }
            .semantics { contentDescription = "Next up: ${slot.anime.title}, episode ${slot.episode}, ${nextUpCountdown(left)}" }
            .padding(KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = slot.anime.coverImageUrl ?: slot.anime.bannerImageUrl,
            contentDescription = null,
            widthPx = 200,
            heightPx = 300,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(64.dp)
                .height(92.dp)
                .clip(RoundedCornerShape(KittyRadius.poster)),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = KittySpace.smd),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The one accent on this card: the dot marks the live / next state.
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(KittyGreen),
                )
                Text(
                    if (onList) "NEXT FROM YOUR LIST" else "NEXT UP",
                    style = KittyType.label,
                    color = KittyMono.Silver,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            Text(
                slot.anime.title,
                style = KittyType.button,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "EP ${slot.episode} · $timeLabel",
                style = KittyType.meta,
                color = KittyMono.Ash,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            nextUpCountdown(left),
            style = KittyType.section,
            color = palette.text,
            maxLines = 1,
            modifier = Modifier.padding(start = KittySpace.sm),
        )
    }
}
