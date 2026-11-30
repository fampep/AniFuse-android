// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.servers.SourceBadgeCache
import site.anikitty.app.ui.theme.kittyFloatingChrome

/**
 * Extension-reported marks. Floating chrome capsule with glass-rail pills —
 * same Home / Title / SpaceHeaderChrome grammar. Renders nothing when the
 * source omitted every field.
 */
@Composable
fun QualityMarks(
    badge: SourceBadgeCache.Badge?,
    modifier: Modifier = Modifier,
    onDark: Boolean = true,
) {
    if (badge == null || !badge.visible) return
    val labels = listOfNotNull(badge.quality, badge.qualityRating, badge.audio).distinct()
    if (labels.isEmpty()) return
    Row(
        modifier = modifier
            .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 12.dp)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEach { label ->
            KittyBadge(label = label, onDark = onDark)
        }
    }
}
