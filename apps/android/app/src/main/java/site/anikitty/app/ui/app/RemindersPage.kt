// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import site.anikitty.app.data.alerts.AiringAlarms
import site.anikitty.app.data.alerts.AiringAlerts
import site.anikitty.app.data.alerts.ReminderPrefs
import site.anikitty.app.data.alerts.followedForAlerts
import site.anikitty.app.data.alerts.quietWindowLabel
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import site.anikitty.app.data.net.runCatchingCancellable

/** Bell state for one show: on when alerts are on and the show is not muted. */
@Stable
internal class ReminderToggle(
    on: Boolean,
    private val onToggle: (ReminderToggle) -> Unit,
) {
    var on by mutableStateOf(on)
    fun toggle() = onToggle(this)
}

/**
 * Remembers the bell for [showId]. Turning it on also switches airing alerts on,
 * asking for the Android 13+ notification permission first when needed; if it
 * is refused the bell stays off.
 */
@Composable
internal fun rememberReminderToggle(showId: Int): ReminderToggle {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<ReminderToggle?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (granted) {
            ReminderPrefs.setMuted(context, showId, false)
            AiringAlerts.setEnabled(context, true)
            target.on = true
        } else {
            target.on = false
        }
    }
    return remember(showId) {
        ReminderToggle(AiringAlerts.isEnabled(context) && !ReminderPrefs.isMuted(context, showId)) { toggle ->
            if (toggle.on) {
                ReminderPrefs.setMuted(context, showId, true)
                toggle.on = false
            } else if (needsNotificationPermission(context)) {
                pending = toggle
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                ReminderPrefs.setMuted(context, showId, false)
                if (!AiringAlerts.isEnabled(context)) AiringAlerts.setEnabled(context, true)
                toggle.on = true
            }
        }
    }
}

private fun needsNotificationPermission(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/**
 * Reminders: a preview of the alert, what airs tonight, this week's episodes
 * of followed shows with a bell per show, and quiet hours. Everything is
 * planned on the device from the public AniList schedule.
 */
@Composable
internal fun RemindersPage(
    aniList: AniListClient,
    history: List<WatchHistoryEntity>,
    onBack: () -> Unit,
    onOpen: (AnimeSummary) -> Unit,
) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AiringAlerts.isEnabled(context)) }
    var note by remember { mutableStateOf<String?>(null) }
    var quiet by remember { mutableStateOf(ReminderPrefs.quietHours(context)) }
    var muted by remember { mutableStateOf(ReminderPrefs.muted(context)) }
    var slots by remember { mutableStateOf<List<AiringSlot>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            AiringAlerts.setEnabled(context, true)
            enabled = true
            note = null
        } else {
            enabled = false
            note = "Notifications are blocked in Android settings, so reminders stay off."
        }
    }
    val followedIds = remember(history) {
        (followedForAlerts(history).map { it.anilistId } + ReminderPrefs.pinned(context)).distinct()
    }
    LaunchedEffect(followedIds, tick) {
        if (followedIds.isEmpty()) {
            slots = emptyList()
            return@LaunchedEffect
        }
        val now = System.currentTimeMillis() / 1000L
        slots = runCatchingCancellable {
            aniList.airingScheduleFor(followedIds.take(200), now, now + WEEK_SEC)
        }.getOrDefault(emptyList())
    }
    val nowSec = System.currentTimeMillis() / 1000L
    val week = remember(slots) { weekReminderRows(slots.orEmpty(), nowSec) }
    val tonight = remember(week) { tonightSummary(week, nowSec) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SpacePageHeader(
                title = "Reminders",
                subtitle = "",
                onBack = onBack,
                eyebrow = "Library",
            )
        }
        item {
            ReminderCard {
                ReminderSwitchRow(
                    icon = Icons.Outlined.Notifications,
                    title = "New episode alerts",
                    body = "At airing time for shows you watch. Works with the app closed.",
                    checked = enabled,
                    onChange = { on ->
                        if (!on) {
                            AiringAlerts.setEnabled(context, false)
                            enabled = false
                            note = null
                        } else if (needsNotificationPermission(context)) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            AiringAlerts.setEnabled(context, true)
                            enabled = true
                            note = null
                        }
                    },
                )
                if (enabled && !AiringAlarms.canExact(context)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .spacePress {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            "android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
                                            Uri.parse("package:${context.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Alarm, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Allow exact timing (alerts may run a few minutes late without it)",
                            style = KittyType.meta.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
                note?.let {
                    Text(it, style = KittyType.meta, color = KittyMono.Silver, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item {
            SpaceLabel("PREVIEW")
            Spacer(Modifier.height(8.dp))
            val sample = week.firstOrNull()
            ReminderCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            sample?.title ?: "Your show",
                            style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Episode ${sample?.episode ?: 1} is out · Watch now or Later",
                            style = KittyType.meta,
                            color = KittyMono.Silver,
                            maxLines = 1,
                        )
                    }
                    Text("now", style = KittyType.meta, color = KittyMono.Ash)
                }
            }
        }
        item {
            ReminderCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Tonight on your list",
                            style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            when {
                                slots == null -> "Checking the schedule…"
                                else -> tonight
                            },
                            style = KittyType.meta,
                            color = KittyMono.Silver,
                        )
                    }
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        item { SpaceLabel("THIS WEEK") }
        val list = week
        if (slots != null && list.isEmpty()) {
            item {
                LibraryEmptyCard(
                    title = if (followedIds.isEmpty()) "No shows to remind you about yet" else "Nothing airs this week",
                    body = if (followedIds.isEmpty()) {
                        "Start a show, or tap the bell on a title, and the next episode shows up here."
                    } else {
                        "Nothing you follow airs in the next seven days."
                    },
                )
            }
        }
        items(list.distinctBy { "rem-${it.anilistId}-${it.episode}" }, key = { "rem-${it.anilistId}-${it.episode}" }) { row ->
            val isMuted = row.anilistId in muted
            val first = row == list.firstOrNull()
            ReminderShowRow(
                row = row,
                nowSec = nowSec,
                highlight = first,
                on = enabled && !isMuted,
                onOpen = {
                    onOpen(
                        AnimeSummary(
                            id = row.anilistId,
                            title = row.title,
                            coverImageUrl = row.coverUrl,
                            episodes = null,
                            format = null,
                            averageScore = null,
                        ),
                    )
                },
                onToggle = { on ->
                    if (on && !enabled) {
                        if (needsNotificationPermission(context)) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            AiringAlerts.setEnabled(context, true)
                            enabled = true
                        }
                    }
                    ReminderPrefs.setMuted(context, row.anilistId, !on)
                    muted = ReminderPrefs.muted(context)
                    tick++
                },
            )
        }
        item {
            ReminderCard {
                ReminderSwitchRow(
                    icon = Icons.Outlined.Bedtime,
                    title = "Quiet hours",
                    body = "Alerts arrive silently from ${quietWindowLabel(ReminderPrefs.QUIET_FROM_HOUR, ReminderPrefs.QUIET_TO_HOUR)}; no heads-ups.",
                    checked = quiet,
                    onChange = { on ->
                        ReminderPrefs.setQuietHours(context, on)
                        quiet = on
                    },
                )
            }
        }
    }
}

@Composable
private fun ReminderCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun ReminderSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(title, style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(body, style = KittyType.meta, color = KittyMono.Silver)
        }
        KittySwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ReminderShowRow(
    row: WeekReminder,
    nowSec: Long,
    highlight: Boolean,
    on: Boolean,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .spacePress(onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = row.coverUrl,
            contentDescription = null,
            widthPx = 160,
            heightPx = 240,
            modifier = Modifier
                .width(44.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                "${row.title} · EP ${row.episode}",
                style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                reminderWhenLabel(row.airingAtSec, nowSec),
                style = KittyType.meta.copy(fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal),
                color = if (highlight) KittyGreen else KittyMono.Silver,
                fontSize = 13.sp,
            )
        }
        Icon(
            if (on) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
            contentDescription = null,
            tint = if (on) Color.White else KittyMono.Ash,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp),
        )
        KittySwitch(checked = on, onCheckedChange = onToggle)
    }
}

/** One followed episode due this week. */
internal data class WeekReminder(
    val anilistId: Int,
    val episode: Int,
    val title: String,
    val coverUrl: String?,
    val airingAtSec: Long,
)

private const val WEEK_SEC = 7L * 24L * 60L * 60L

/** Future slots within a week, soonest first, one row per show and episode. */
internal fun weekReminderRows(slots: List<AiringSlot>, nowSec: Long): List<WeekReminder> =
    slots.asSequence()
        .filter { it.airingAtEpochSec > nowSec && it.airingAtEpochSec <= nowSec + WEEK_SEC }
        .distinctBy { it.anime.id to it.episode }
        .sortedBy { it.airingAtEpochSec }
        .map { WeekReminder(it.anime.id, it.episode, it.anime.title, it.anime.coverImageUrl, it.airingAtEpochSec) }
        .toList()

/** "Today · in 3h 10m", "Tomorrow · 19:30", "Wed · 21:00". */
internal fun reminderWhenLabel(atSec: Long, nowSec: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val at = Instant.ofEpochSecond(atSec).atZone(zone)
    val today = Instant.ofEpochSecond(nowSec).atZone(zone).toLocalDate()
    val date: LocalDate = at.toLocalDate()
    val time = "%02d:%02d".format(at.hour, at.minute)
    return when (date) {
        today -> "Today · in ${airingCountdownLabel(atSec - nowSec)}"
        today.plusDays(1) -> "Tomorrow · $time"
        else -> "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} · $time"
    }
}

/** "2 episodes · first one in 3h 10m" for what airs before 04:00 tomorrow. */
internal fun tonightSummary(rows: List<WeekReminder>, nowSec: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val end = Instant.ofEpochSecond(nowSec).atZone(zone).toLocalDate().plusDays(1)
        .atTime(4, 0).atZone(zone).toEpochSecond()
    val tonight = rows.filter { it.airingAtSec in (nowSec + 1)..end }
    if (tonight.isEmpty()) return "Nothing airs tonight"
    val first = tonight.minOf { it.airingAtSec }
    val count = if (tonight.size == 1) "1 episode" else "${tonight.size} episodes"
    return "$count · first one in ${airingCountdownLabel(first - nowSec)}"
}
