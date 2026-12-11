// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Intent
import android.os.Debug
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import kotlinx.coroutines.delay
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory
import site.anikitty.app.data.diagnostics.LogEntry
import site.anikitty.app.data.diagnostics.LogLevel
import site.anikitty.app.data.diagnostics.ProviderStat
import site.anikitty.app.data.diagnostics.ProviderStats
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * What the app has been doing recently: provider races, update checks, forum
 * failures and the previous crash. Built for a sideloaded phone with no
 * logcat, and safe to copy into the public forum.
 */
@Composable
fun DiagnosticsPage(
    onBack: () -> Unit,
    onOpenForum: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var entries by remember { mutableStateOf(AppLog.snapshot()) }
    var filter by rememberSaveable { mutableStateOf("All") }
    WhileStarted {
        while (true) {
            delay(1_500)
            entries = AppLog.snapshot()
        }
    }

    val categories = listOf(
        "All",
        LogCategory.SOURCES,
        LogCategory.UPDATES,
        LogCategory.PLAYER,
        LogCategory.ACCOUNT,
        LogCategory.FORUM,
        LogCategory.CRASH,
    )
    val shown = if (filter == "All") entries else entries.filter { it.category == filter }
    val errors = entries.count { it.level == LogLevel.Error }
    val warns = entries.count { it.level == LogLevel.Warn }
    val providers = ProviderStats.snapshot()

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 960.dp)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SpacePageHeader(
                title = "Diagnostics",
                subtitle = "Recent app events on this phone",
                onBack = onBack,
                eyebrow = "SUPPORT",
                trailing = {
                    SpaceHeaderChrome {
                        SpaceChromeAction(
                            label = "Copy",
                            onClick = {
                                clipboard.setText(AnnotatedString(AppLog.toText(context)))
                            },
                        )
                    }
                },
            )
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "AniFuse ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(
                    "${entries.size} events · $errors error${if (errors == 1) "" else "s"} · " +
                        "$warns warning${if (warns == 1) "" else "s"}",
                    color = palette.muted,
                    fontSize = 12.sp,
                )
                Text(
                    "Logs stay on this phone. Emails, tokens and long secrets are redacted.",
                    color = palette.faint,
                    fontSize = 12.sp,
                )
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpaceChromeAction(
                        label = "Share",
                        onClick = {
                            runCatching {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "AniFuse diagnostics")
                                    putExtra(Intent.EXTRA_TEXT, AppLog.toText(context))
                                }
                                context.startActivity(
                                    Intent.createChooser(send, "Share diagnostics"),
                                )
                            }
                        },
                    )
                    SpaceChromeAction(
                        label = "Clear log",
                        onClick = {
                            AppLog.clear()
                            ProviderStats.clear()
                            entries = emptyList()
                        },
                    )
                }
            }
        }
        item {
            val runtime = Runtime.getRuntime()
            val javaUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
            val javaMaxMb = runtime.maxMemory() / (1024L * 1024L)
            val nativeMb = Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)
            val imagesMb = (context.imageLoader.memoryCache?.size ?: 0) / (1024 * 1024)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "MEMORY",
                    style = KittyType.label,
                    color = palette.muted,
                )
                Text(
                    "Java $javaUsedMb / $javaMaxMb MB · Native $nativeMb MB · Images $imagesMb MB",
                    color = palette.text,
                    fontSize = 13.sp,
                )
                Text(
                    "Decoded images are dropped automatically when Android reports low memory.",
                    color = palette.faint,
                    fontSize = 12.sp,
                )
                SpaceChromeAction(
                    label = "Clear image cache",
                    onClick = {
                        context.imageLoader.memoryCache?.clear()
                        AppLog.info(LogCategory.APP, "Cleared the decoded image cache")
                    },
                )
            }
        }
        if (providers.isNotEmpty() && (filter == "All" || filter == LogCategory.SOURCES)) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "PROVIDER HEALTH",
                        style = KittyType.label,
                        color = palette.muted,
                    )
                    providers.take(6).forEach { stat ->
                        ProviderHealthRow(stat)
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { category ->
                    SpaceChip(
                        label = category,
                        selected = filter == category,
                        onClick = { filter = category },
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                KittyEmptyState(
                    title = "Nothing logged yet",
                    body = if (filter == "All") {
                        "Play something, or open Install, then come back. New events show up here."
                    } else {
                        "No $filter events since the app started."
                    },
                    actionLabel = "Forum",
                    onAction = onOpenForum,
                )
            }
        } else {
            val newestFirst = shown.asReversed()
            itemsIndexed(
                newestFirst,
                key = { index, entry -> "log-${entry.at}-$index" },
            ) { _, entry ->
                LogRow(entry)
            }
        }
        item {
            Text(
                "Tip: Copy, then paste into a forum report. Include the episode and provider name if you can.",
                color = palette.faint,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
            )
        }
    }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val palette = LocalKittyPalette.current
    val accent = when (entry.level) {
        LogLevel.Error -> Color(0xFFFFFFFF)
        LogLevel.Warn -> Color(0xFFA1A1A1)
        LogLevel.Info -> Color(0xFF707070)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    categoryTime(entry.at),
                    color = palette.faint,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    entry.category.uppercase(),
                    style = KittyType.label,
                    color = accent,
                )
            }
            Text(
                entry.message,
                color = palette.text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            entry.detail?.takeIf { it.isNotBlank() }?.let { detail ->
                Text(
                    detail,
                    color = palette.muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun categoryTime(epochMs: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMs)
        .atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
}.getOrDefault("--:--:--")

@Composable
private fun ProviderHealthRow(stat: ProviderStat) {
    val palette = LocalKittyPalette.current
    val tint = when {
        stat.attempts == 0 || stat.wins == 0 -> Color(0xFFFFFFFF)
        stat.winRate >= 50 -> Color(0xFF707070)
        else -> Color(0xFFA1A1A1)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stat.name,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${stat.wins}/${stat.attempts}",
            color = tint,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            if (stat.averageMs > 0) "${stat.averageMs}ms" else "—",
            color = palette.faint,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
    if (!stat.lastError.isNullOrBlank()) {
        Text(
            stat.lastError,
            color = palette.faint,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 0.dp),
        )
    }
}
