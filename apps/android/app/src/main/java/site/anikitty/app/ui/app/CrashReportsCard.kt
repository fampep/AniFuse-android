// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import site.anikitty.app.data.diagnostics.CrashReportSummary
import site.anikitty.app.data.diagnostics.CrashReporting
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Security > Privacy: opt-in crash reports (off by default). Without a DSN in
 * the build the toggle reads "Not configured" and does nothing.
 */
@Composable
internal fun CrashReportsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configured = CrashReporting.configured
    var on by remember { mutableStateOf(configured && CrashReporting.optedIn(context)) }
    var device by remember { mutableStateOf(CrashReporting.includesDeviceModel(context)) }
    var showLast by remember { mutableStateOf(false) }
    val last = remember(showLast) { CrashReporting.lastReport(context) }
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape),
    ) {
        Text(
            "PRIVACY",
            style = KittyType.label,
            color = KittyMono.Silver,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        ToggleRow(
            title = "Send crash reports",
            subtitle = if (configured) {
                "Anonymous, no account data. Helps fix bugs faster."
            } else {
                "Not configured in this build"
            },
            checked = on,
            enabled = configured,
        ) {
            on = it
            CrashReporting.setOptedIn(context, it)
        }
        Hairline()
        ToggleRow(
            title = "Include device model",
            subtitle = null,
            checked = device,
            enabled = configured && on,
        ) {
            device = it
            CrashReporting.setIncludeDeviceModel(context, it)
        }
        Hairline()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .spacePress { showLast = !showLast }
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Text("View last report", style = KittyType.body, color = KittyMono.White, modifier = Modifier.weight(1f))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = KittyMono.Silver,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedVisibility(showLast) {
            LastReport(last)
        }
    }
    Text(
        when {
            !configured -> "Crash reporting is not set up for this build, so nothing is sent."
            else -> "Reports go to ${CrashReporting.reportHost ?: "the crash server"}. Sent only while this is on."
        },
        style = KittyType.meta,
        color = KittyMono.Ash,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = KittyType.body, color = if (enabled) KittyMono.White else KittyMono.Ash)
            if (subtitle != null) Text(subtitle, style = KittyType.meta, color = KittyMono.Silver)
        }
        KittySwitch(checked = checked, enabled = enabled, onCheckedChange = if (enabled) onChange else null)
    }
}

@Composable
private fun Hairline() {
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(KittyMono.Line),
    )
}

@Composable
private fun LastReport(last: CrashReportSummary?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (last == null) {
            Text("No crash report has been sent from this phone.", style = KittyType.meta, color = KittyMono.Silver)
        } else {
            Text(crashReportTime(last.atMillis), style = KittyType.meta, color = KittyMono.Silver)
            Text(last.type, style = KittyType.mono, color = KittyMono.White)
            last.message?.let { Text(it, style = KittyType.mono, color = KittyMono.Silver, maxLines = 4) }
            last.topFrame?.let { Text("at $it", style = KittyType.mono, color = KittyMono.Ash, maxLines = 2) }
            Text(
                "AniFuse ${last.release}" + (last.deviceModel?.let { " · $it" } ?: " · device model not included"),
                style = KittyType.meta,
                color = KittyMono.Ash,
            )
        }
    }
}

internal fun crashReportTime(
    millis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: java.util.Locale = java.util.Locale.getDefault(),
): String =
    DateTimeFormatter.ofPattern("d MMM, HH:mm", locale).withZone(zone).format(Instant.ofEpochMilli(millis))
