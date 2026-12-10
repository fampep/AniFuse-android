// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Share
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import site.anikitty.app.data.local.WatchEventEntity
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.stats.YearRecap
import site.anikitty.app.data.stats.buildYearRecap
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.kittySheetIn
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private val MONTH_LETTERS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

private fun monthName(month: Int): String =
    java.time.Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH)

/** The card on Watch stats that opens the year story. */
@Composable
internal fun YearRecapCard(
    history: List<WatchHistoryEntity>,
    loadEvents: suspend (fromMs: Long, toMs: Long) -> List<WatchEventEntity>,
) {
    val year = remember { LocalDate.now().year }
    var recap by remember(history) { mutableStateOf<YearRecap?>(null) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(history) {
        val zone = ZoneId.systemDefault()
        val from = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        recap = runCatching { buildYearRecap(loadEvents(from, to), history, year, zone) }.getOrNull()
    }
    val r = recap ?: return
    if (r.isEmpty) return
    MonoCard {
        Row(
            Modifier
                .fillMaxWidth()
                .spacePress { open = true }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("YOUR $year", style = KittyType.label, color = KittyMono.Ash)
                Text(
                    "${r.episodes} episodes · ${r.hours} h · ${r.titles} titles",
                    color = KittyMono.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                Text("Your year so far, one page at a time.", style = KittyType.meta, color = KittyMono.Silver)
            }
            MonoWhitePill("Play", icon = Icons.Outlined.PlayArrow) { open = true }
        }
    }
    if (open) YearRecapStory(r, rememberLevel(), onClose = { open = false })
}

/** Full-screen pages: tap right for next, left for back. */
@Composable
internal fun YearRecapStory(recap: YearRecap, level: site.anikitty.app.data.account.LevelDto?, onClose: () -> Unit) {
    val pages = remember(recap, level) { recapPages(recap, level != null) }
    var index by remember { mutableIntStateOf(0) }
    val reduced = prefersReducedMotion()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .kittySheetIn()
                .fillMaxSize()
                .background(KittyMono.Black)
                .pointerInput(pages.size) {
                    detectTapGestures { pos ->
                        if (pos.x < size.width / 3f) {
                            if (index > 0) index -= 1
                        } else if (index < pages.lastIndex) {
                            index += 1
                        } else {
                            onClose()
                        }
                    }
                }
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp)) {
                // Segmented progress: one hairline per page, white up to here.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pages.indices.forEach { i ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (i <= index) KittyMono.White else KittyMono.Line),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${recap.year} ON ANIFUSE", style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.weight(1f))
                    IconTextAction(
                        Icons.Outlined.Share,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(KittyMono.White)
                            .spacePress {
                                if (!sharing) {
                                    sharing = true
                                    scope.launch {
                                        shareRecapCard(context, recap, level)
                                        sharing = false
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        tint = KittyMono.Black,
                    ) {
                        Text(
                            if (sharing) "Saving…" else "Share",
                            style = KittyType.chip,
                            color = KittyMono.Black
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IconTextAction(
                        Icons.Outlined.Close,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                            .spacePress(onClose)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        tint = KittyMono.White,
                    ) {
                        Text(
                            "Close",
                            style = KittyType.chip,
                            color = KittyMono.White
                        )
                    }
                }
                AnimatedContent(
                    targetState = index,
                    transitionSpec = {
                        site.anikitty.app.ui.theme.KittyTransition.swap(reduced)
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "recap-page",
                ) { i ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        when (pages.getOrNull(i)) {
                            RecapPage.Total -> TotalPage(recap)
                            RecapPage.Top -> TopPage(recap)
                            RecapPage.Months -> MonthsPage(recap)
                            RecapPage.Streak -> StreakPage(recap)
                            RecapPage.Genres -> GenresPage(recap)
                            RecapPage.Level -> LevelPage(recap, level)
                            null -> Unit
                        }
                    }
                }
                Text(
                    if (index < pages.lastIndex) "Tap to continue" else "Tap to finish",
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

internal enum class RecapPage { Total, Top, Months, Streak, Genres, Level }

/** Pages worth showing for this recap (no empty genre page, no level page signed out). */
internal fun recapPages(r: YearRecap, hasLevel: Boolean): List<RecapPage> = buildList {
    add(RecapPage.Total)
    if (r.top.isNotEmpty()) add(RecapPage.Top)
    if (r.months.count { it > 0 } >= 2) add(RecapPage.Months)
    add(RecapPage.Streak)
    if (r.genres.isNotEmpty()) add(RecapPage.Genres)
    if (hasLevel) add(RecapPage.Level)
}

@Composable
private fun Big(value: String, label: String) {
    Column {
        Text(value, color = KittyMono.White, fontWeight = FontWeight.Black, fontSize = 64.sp, lineHeight = 68.sp)
        Text(label, color = KittyMono.Silver, fontSize = 18.sp, lineHeight = 24.sp)
    }
}

@Composable
private fun TotalPage(r: YearRecap) {
    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Text("This year you watched", color = KittyMono.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Big("${r.episodes}", if (r.episodes == 1) "episode" else "episodes")
        Big("${r.hours}", "hours, across ${r.titles} ${if (r.titles == 1) "title" else "titles"}")
        if (r.completed > 0) {
            Text("${r.completed} series finished", color = KittyMono.Silver, fontSize = 16.sp)
        }
    }
}

@Composable
private fun TopPage(r: YearRecap) {
    val first = r.top.first()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your most watched", color = KittyMono.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            KittyImage(
                url = first.coverUrl,
                contentDescription = first.title,
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("01", color = KittyMono.Ash, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(first.title, color = KittyMono.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("${first.episodes} episodes", color = KittyMono.Silver, fontSize = 15.sp)
            }
        }
        r.top.drop(1).forEachIndexed { i, t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("0${i + 2}", color = KittyMono.Ash, fontSize = 13.sp, modifier = Modifier.width(30.dp))
                KittyImage(
                    url = t.coverUrl,
                    contentDescription = null,
                    modifier = Modifier.size(width = 32.dp, height = 46.dp).clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Text(t.title, color = KittyMono.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("${t.episodes}", color = KittyMono.Silver, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun MonthsPage(r: YearRecap) {
    val max = (r.months.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Month by month", color = KittyMono.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        r.busiestMonth?.let { m ->
            Text("${monthName(m)} was your biggest month: ${r.months[m - 1]} episodes.", color = KittyMono.Silver, fontSize = 16.sp)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .semantics {
                    contentDescription = r.months.mapIndexed { i, n -> "${monthName(i + 1)} $n" }.joinToString(", ")
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            r.months.forEachIndexed { i, n ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((n.toFloat() / max).coerceAtLeast(if (n > 0) 0.04f else 0.01f) * 0.86f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i + 1 == r.busiestMonth) KittyMono.White else KittyMono.Silver.copy(alpha = 0.45f)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(MONTH_LETTERS[i], color = KittyMono.Ash, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun StreakPage(r: YearRecap) {
    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Text("You kept coming back", color = KittyMono.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Big("${r.longestStreak}", if (r.longestStreak == 1) "day was your longest run" else "days in a row, your longest run")
        Big("${r.activeDays}", if (r.activeDays == 1) "day with an episode" else "days with an episode")
        r.busiestDay?.let { d ->
            Text(
                "Biggest day: ${d.dayOfMonth} ${monthName(d.monthValue)}, ${r.busiestDayEpisodes} episodes.",
                color = KittyMono.Silver,
                fontSize = 16.sp,
            )
        }
    }
}

@Composable
private fun GenresPage(r: YearRecap) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Your genres", color = KittyMono.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        r.genres.forEachIndexed { i, (g, n) ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text("0${i + 1}", color = KittyMono.Ash, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp))
                Column {
                    Text(g, color = KittyMono.White, fontWeight = FontWeight.Black, fontSize = if (i == 0) 40.sp else 28.sp)
                    Text("$n episodes", color = KittyMono.Silver, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun LevelPage(r: YearRecap, level: site.anikitty.app.data.account.LevelDto?) {
    val lv = level ?: return
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Where you stand", color = KittyMono.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LevelRing(lv.progress, lv.level, 120.dp, stroke = 7.dp)
        RoleTags(lv.level, lv.staffRole, showName = true, rich = true)
        Text(
            "${"%,d".format(lv.xp)} XP · best streak ${lv.bestStreak} days · ${lv.badges.size} badges",
            color = KittyMono.Silver,
            fontSize = 16.sp,
        )
        Text("See you in ${r.year + 1}.", color = KittyMono.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
