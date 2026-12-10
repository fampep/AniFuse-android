// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittyShimmerBox
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.kittyPageBrush
import site.anikitty.app.ui.theme.prefersReducedMotion
import java.util.Calendar
import java.util.Date
import java.util.Locale
import site.anikitty.app.data.net.runCatchingCancellable

/** Per-title hosted counts merged from every provider's latest feed. */
data class ScheduleAvailability(
    val subById: Map<Int, Int> = emptyMap(),
    val dubById: Map<Int, Int> = emptyMap(),
    val sourcesById: Map<Int, Int> = emptyMap(),
)

@Composable
fun ScheduleFeed(
    aniList: AniListClient,
    demo: Boolean = false,
    onBack: () -> Unit,
    onOpen: (AnimeSummary, Int) -> Unit,
    showBack: Boolean = true,
    bottomInset: Dp = 12.dp,
    followedEpisodes: Map<Int, Int> = emptyMap(),
    inProgressIds: Set<Int> = emptySet(),
    subDubLoader: (suspend () -> ScheduleAvailability)? = null,
) {
    val days = remember { upcomingDays(7) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var slots by remember { mutableStateOf<List<AiringSlot>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    // Follows the phone's 12/24-hour setting (it was fixed to AM/PM).
    val clockContext = androidx.compose.ui.platform.LocalContext.current
    val clock = remember(clockContext) { android.text.format.DateFormat.getTimeFormat(clockContext) }
    var onlyMine by rememberSaveable { mutableStateOf(false) }
    var audio by rememberSaveable { mutableStateOf("all") }
    var reloadTick by remember { mutableIntStateOf(0) }
    var availability by remember { mutableStateOf(ScheduleAvailability()) }

    // One clock for the whole feed, so every row's "in 2h 05m" ticks together.
    val nowSec by produceState(System.currentTimeMillis() / 1000L) {
        while (true) {
            value = System.currentTimeMillis() / 1000L
            delay(30_000L)
        }
    }

    LaunchedEffect(reloadTick) {
        if (demo) {
            slots = site.anikitty.app.data.demo.DemoLibrary.airing(System.currentTimeMillis() / 1000L)
            loading = false
            error = null
            return@LaunchedEffect
        }
        loading = true
        error = null
        runCatchingCancellable {
            aniList.airingSchedule(
                fromSec = days.first().timeInMillis / 1000L,
                toSec = days.last().clone().let { end ->
                    (end as Calendar).add(Calendar.DAY_OF_YEAR, 1)
                    end.timeInMillis / 1000L
                },
            )
        }.onSuccess { slots = it }
            .onFailure { error = friendlyFailure(it.message ?: "Could not load the schedule") }
        loading = false
    }

    LaunchedEffect(reloadTick) {
        val loader = subDubLoader ?: return@LaunchedEffect
        if (demo) return@LaunchedEffect
        availability = runCatching { loader() }.getOrDefault(ScheduleAvailability())
    }

    val displaySlots = remember(slots, availability) {
        slots.map { slot ->
            val sub = maxOf(slot.subEpisodes ?: 0, availability.subById[slot.anime.id] ?: 0)
                .takeIf { it > 0 }
            val dub = maxOf(slot.dubEpisodes ?: 0, availability.dubById[slot.anime.id] ?: 0)
                .takeIf { it > 0 }
            if (sub == slot.subEpisodes && dub == slot.dubEpisodes) {
                slot
            } else {
                slot.copy(subEpisodes = sub, dubEpisodes = dub)
            }
        }
    }

    LookState.ensure(androidx.compose.ui.platform.LocalContext.current)
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(kittyPageBrush(LookState.look != "amoled"))
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        SpacePageHeader(
            title = "Schedule",
            subtitle = if (loading) "This week" else "This week · ${displaySlots.size} releases",
            onBack = if (showBack) onBack else null,
            eyebrow = "AIRING",
            trailing = {
                if (followedEpisodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 12.dp)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (onlyMine) "My list" else "All airing",
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                                .spacePress { onlyMine = !onlyMine }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("all" to "All", "sub" to "Sub", "dub" to "Dub").forEach { (id, label) ->
                // UI v3 chip: 11/600, white when selected, otherwise a 1dp #292929
                // outline over a 2% white wash. SpaceChip already carries the 48dp floor.
                SpaceChip(
                    label = label,
                    selected = audio == id,
                    icon = when (id) {
                        "sub" -> V3Icons.Subtitles
                        "dub" -> V3Icons.Mic
                        else -> null
                    },
                    onClick = { audio = id },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            days.forEachIndexed { index, day ->
                val on = index == selected
                val dayStart = day.timeInMillis
                val dayEnd = dayStart + 24L * 60L * 60L * 1000L
                val dayCount = displaySlots.count { slot ->
                    slot.airingAtEpochSec * 1000L in dayStart until dayEnd
                }
                // Each day is a v3 chip: white when selected, otherwise a 1dp
                // #292929 outline over a 2% white wash, at 11/600.
                val dayShape = RoundedCornerShape(999.dp)
                Column(
                    modifier = Modifier
                        .widthIn(min = 56.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(dayShape)
                        .background(if (on) KittyMono.White else Color.White.copy(alpha = 0.02f))
                        .border(1.dp, if (on) KittyMono.White else KittyMono.Line, dayShape)
                        .spacePress { selected = index }
                        .semantics { role = Role.Tab; this.selected = on }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (index == 0) {
                            "TODAY"
                        } else {
                            day.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault())
                                .orEmpty()
                                .uppercase(Locale.getDefault())
                        },
                        color = if (on) KittyMono.Black else KittyMono.Silver,
                        style = KittyType.chip,
                        maxLines = 1,
                    )
                    Text(
                        day.get(Calendar.DAY_OF_MONTH).toString(),
                        color = if (on) KittyMono.Black else KittyMono.White,
                        style = KittyType.chip,
                        maxLines = 1,
                    )
                    Text(
                        if (dayCount > 0) "$dayCount" else "–",
                        color = if (on) KittyMono.Black else KittyMono.Ash,
                        style = KittyType.meta,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        val reducedMotion = prefersReducedMotion()
        when {
            loading -> Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(5) {
                    KittyShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp),
                        shape = RoundedCornerShape(KittyRadius.sm),
                    )
                }
            }
            error != null && displaySlots.isEmpty() -> KittyEmptyState(
                title = "Couldn't load schedule",
                body = error ?: "Check your connection and try again.",
                actionLabel = "Try again",
                onAction = { reloadTick++ },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
            )
            else -> AnimatedContent(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                targetState = selected,
                transitionSpec = {
                    site.anikitty.app.ui.theme.KittyTransition.swap(reducedMotion)
                },
                label = "scheduleDay",
            ) { day ->
                val start = days[day].timeInMillis
                val end = start + 24L * 60L * 60L * 1000L
                fun allowed(slot: AiringSlot): Boolean {
                    val track = when (audio) {
                        "dub" -> (slot.dubEpisodes ?: 0) >= slot.episode
                        "sub" -> slot.subEpisodes == null || (slot.subEpisodes ?: 0) >= slot.episode
                        else -> true
                    }
                    val mine = !onlyMine || followedEpisodes.containsKey(slot.anime.id)
                    return track && mine
                }
                val daySlots = displaySlots.filter { slot ->
                    val ms = slot.airingAtEpochSec * 1000L
                    ms in start until end && allowed(slot)
                }.sortedBy { it.airingAtEpochSec }
                if (daySlots.isEmpty()) {
                    val nextIndex = days.indices.firstOrNull { index ->
                        index != day && displaySlots.any { slot ->
                            val ms = slot.airingAtEpochSec * 1000L
                            val dayStart = days[index].timeInMillis
                            ms in dayStart until dayStart + 24L * 60L * 60L * 1000L && allowed(slot)
                        }
                    }
                    val dayName = nextIndex?.let { index ->
                        if (index == 0) {
                            "Today"
                        } else {
                            days[index].getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.getDefault())
                        }
                    }
                    val hint = when {
                        dayName != null && onlyMine -> "Nothing from your list this day. $dayName has shows."
                        dayName != null -> "Nothing this day. $dayName has shows."
                        onlyMine -> "Nothing from your list airs this day."
                        else -> "Nothing airing this day."
                    }
                    KittyEmptyState(
                        title = if (onlyMine) "Nothing from your list" else "Nothing airing",
                        body = hint,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomInset),
                        actionLabel = dayName?.let { "Show $it" },
                        onAction = if (nextIndex != null) {
                            { selected = nextIndex }
                        } else {
                            null
                        },
                    )
                } else {
                    val grouped = daySlots.groupBy { scheduleSection(it.airingAtEpochSec) }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 1000.dp)
                            .align(Alignment.CenterHorizontally),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomInset),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (day == 0) {
                            val next = nextUpSlot(daySlots, nowSec, followedEpisodes.keys)
                            if (next != null) {
                                item(key = "next-up", contentType = "next-up") {
                                    ScheduleNextUpCard(
                                        slot = next,
                                        onList = followedEpisodes.containsKey(next.anime.id),
                                        timeLabel = clock.format(Date(next.airingAtEpochSec * 1000L)),
                                        onOpen = onOpen,
                                    )
                                }
                            }
                        }
                        grouped.forEach { (section, sectionSlots) ->
                            item(key = "section-$section") {
                                Text(
                                    section,
                                    style = KittyType.label,
                                    color = KittyMono.Silver,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                            items(
                                sectionSlots,
                                key = { "${it.anime.id}-${it.episode}-${it.airingAtEpochSec}" },
                            ) { slot ->
                                ScheduleRow(
                                    slot,
                                    clock.format(Date(slot.airingAtEpochSec * 1000L)),
                                    catchUpLabel(
                                        slot.episode,
                                        followedEpisodes[slot.anime.id],
                                        inProgress = slot.anime.id in inProgressIds,
                                    ),
                                    sources = availability.sourcesById[slot.anime.id] ?: 0,
                                    nowSec = nowSec,
                                    onOpen = onOpen,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** [watchedEpisode] is the stored frontier. 0 means on the list but nothing finished, so episode 1 is New. */
private fun catchUpLabel(airingEpisode: Int, watchedEpisode: Int?, inProgress: Boolean): String? {
    if (watchedEpisode == null) return null
    val behind = airingEpisode - watchedEpisode.coerceAtLeast(0)
    return when {
        behind > 1 -> "$behind behind"
        behind == 1 -> "New"
        behind <= 0 && inProgress -> "Resume"
        else -> "On list"
    }
}

@Composable
private fun ScheduleRow(
    slot: AiringSlot,
    timeLabel: String,
    listLabel: String?,
    sources: Int = 0,
    nowSec: Long,
    onOpen: (AnimeSummary, Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val left = slot.airingAtEpochSec - nowSec
    // How long until this episode airs. The old label only counted down inside
    // six hours and fell back to the clock after that.
    val countdown = if (left > 0L) nextUpCountdown(left) else "Aired"
    val hasDub = (slot.dubEpisodes ?: 0) >= slot.episode
    val hasSub = (slot.subEpisodes ?: 0) >= slot.episode
    val dot = when {
        hasDub -> Color(0xFFFFFFFF)
        hasSub -> Color(0xFFA1A1A1)
        else -> palette.accent
    }
    val hasTrack = hasSub || hasDub
    // The bell is the same reminder action the title page and the player use.
    val reminder = rememberReminderToggle(slot.anime.id)
    // Timeline row: time on the left, a hairline rail with a dot, then a
    // hairline card with the cover, the title and an EP pill.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
    ) {
        Column(
            modifier = Modifier
                .width(52.dp)
                .padding(top = 14.dp),
        ) {
            Text(
                timeLabel,
                style = site.anikitty.app.ui.theme.KittyType.mono,
                color = palette.text,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .width(16.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(site.anikitty.app.ui.theme.KittyMono.Line),
            )
            Box(
                Modifier
                    .padding(top = 18.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        // UI v3 card: 12dp on a #292929 edge, 8dp art, 12/650 title, 10.5 Ash facts.
        val cardShape = RoundedCornerShape(KittyRadius.sm)
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
                .clip(cardShape)
                .background(KittyMono.Coal)
                .border(1.dp, KittyMono.Line, cardShape)
                .spacePress { onOpen(slot.anime, slot.episode) }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KittyImage(
                url = slot.anime.coverImageUrl ?: slot.anime.bannerImageUrl,
                contentDescription = null,
                widthPx = 160,
                heightPx = 240,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(48.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(KittyRadius.poster)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    slot.anime.title,
                    style = KittyType.cardTitle,
                    color = palette.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasSub) {
                        site.anikitty.app.ui.components.AudioCountPill(dub = false, count = slot.subEpisodes)
                    }
                    if (hasDub) {
                        site.anikitty.app.ui.components.AudioCountPill(dub = true, count = slot.dubEpisodes)
                    }
                    Text(
                        buildString {
                            append(countdown)
                            if (sources > 0) {
                                append(" · ")
                                append("$sources src")
                            }
                        }.ifBlank { if (hasTrack) "" else timeLabel },
                        style = KittyType.meta,
                        color = if (left > 0L) KittyMono.Silver else KittyMono.Ash,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!listLabel.isNullOrBlank()) {
                    Text(
                        listLabel,
                        style = KittyType.meta,
                        // The accent marks the fresh state only; everything else is Ash copy.
                        color = if (listLabel == "New") KittyGreen else KittyMono.Ash,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                buildString {
                    append("EP ${slot.episode}")
                    slot.anime.episodes?.takeIf { it > 0 }?.let { append("/$it") }
                },
                style = site.anikitty.app.ui.theme.KittyType.chip,
                color = palette.text,
                maxLines = 1,
                modifier = Modifier
                    .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Ash, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            // Reminder bell: the same toggle the title page and the player use,
            // reachable straight from the row that carries the countdown.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .spacePress { reminder.toggle() }
                    .semantics {
                        role = Role.Button
                        contentDescription = if (reminder.on) {
                            "Reminder on for ${slot.anime.title}. Turn off"
                        } else {
                            "Remind me when ${slot.anime.title} airs"
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (reminder.on) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                    contentDescription = null,
                    tint = if (reminder.on) KittyGreen else palette.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun scheduleSection(epochSec: Long): String {
    val hour = Calendar.getInstance()
        .apply { timeInMillis = epochSec * 1000L }
        .get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..5 -> "LATE NIGHT"
        in 6..11 -> "MORNING"
        in 12..16 -> "AFTERNOON"
        in 17..20 -> "EVENING"
        else -> "NIGHT"
    }
}

private fun upcomingDays(count: Int): List<Calendar> {
    val start = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return List(count) { offset ->
        (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
    }
}
