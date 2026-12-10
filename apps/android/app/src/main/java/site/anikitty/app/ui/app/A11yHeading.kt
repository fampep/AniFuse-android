// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.theme.KittyA11y
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/** Marks a section title as a heading so TalkBack can jump between sections. */
internal fun Modifier.sectionHeading(): Modifier = semantics { heading() }

/**
 * Reading-comfort settings: the font-scale cap and the reduce-transparency
 * switch. Ready to drop into a settings page — every control keeps the 48dp
 * touch floor and stays reachable with the D-pad on a television.
 */
@Composable
internal fun AccessibilitySettingsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    KittyA11y.ensure(context)
    val cap = KittyA11y.textScaleCap
    val solid = KittyA11y.reduceTransparency
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsToggleRow(
            icon = Icons.Outlined.Visibility,
            title = "Reduce transparency",
            checked = solid,
            onCheckedChange = { KittyA11y.setReduceTransparency(context, it) },
            detail = "Frosted glass becomes a solid plate",
        )
        SpaceCard {
            Text("Text size", style = KittyType.cardTitle, color = KittyMono.White)
            Text(
                "The app follows the system font size. Cap it here so very large text cannot break the layout.",
                style = KittyType.caption,
                color = KittyMono.Silver,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KittyA11y.textScaleCaps.forEach { (value, label) ->
                    SpaceChip(
                        label = label,
                        selected = kotlin.math.abs(cap - value) < 0.01f,
                        onClick = { KittyA11y.setTextScaleCap(context, value) },
                    )
                }
            }
        }
    }
}
