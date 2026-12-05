// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.account.AccountUser
import site.anikitty.app.data.account.LevelDto
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.data.account.XpHistoryDto
import site.anikitty.app.data.account.shortAge
import site.anikitty.app.data.account.xpKindLabel
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.stats.computeWatchStats
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * The top of the Profile tab: banner with share and settings, avatar in a
 * green level ring, name with the glowing role tag, the stats row, badges,
 * what you're watching now and recent XP. Falls back to local watch history
 * when there is no AniFuse account.
 */
@Composable
internal fun ProfileOverview(
    level: LevelDto?,
    user: AccountUser?,
    fallbackName: String,
    history: List<WatchHistoryEntity>,
    loadXpHistory: (suspend () -> List<XpHistoryDto>)?,
    onSettings: () -> Unit,
    onResume: (WatchHistoryEntity) -> Unit,
    onOpenReminders: () -> Unit,
    /** Opens a Library list ("watching", "plan", "done"); null hides the lists row. */
    onOpenList: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lists = remember(history) { profileListCounts(history) }
    val local = remember(history) { computeWatchStats(history) }
    val watching = remember(history) { watchingNow(history) }
    var xp by remember { mutableStateOf<List<XpHistoryDto>>(emptyList()) }
    val loader by rememberUpdatedState(loadXpHistory)
    // Keyed on the account and its XP, not the lambda, so recomposition does not refetch.
    LaunchedEffect(user?.id, loadXpHistory != null, level?.xp) {
        val load = loader ?: return@LaunchedEffect
        xp = runCatching { load() }.getOrDefault(emptyList())
    }
    val name = user?.username?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "You" }
    val banner = user?.bannerUrl?.takeIf { it.isNotBlank() }
        ?: watching?.bannerImageUrl
        ?: watching?.coverImageUrl

    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp),
        ) {
            if (banner != null) {
                KittyImage(
                    url = banner,
                    contentDescription = null,
                    widthPx = 1080,
                    heightPx = 400,
                    placeholder = KittyMono.Black,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to KittyMono.Black.copy(alpha = 0.45f),
                            1f to KittyMono.Black,
                        ),
                    ),
            )
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileCircleButton(Icons.Outlined.NotificationsNone, "Airing reminders", onOpenReminders)
                ProfileCircleButton(Icons.Outlined.Share, "Share profile") {
                    shareProfile(context, name, level)
                }
                ProfileCircleButton(Icons.Outlined.Settings, "Settings", onSettings)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .offset(y = (-36).dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarRing(user?.avatarUrl, name, level?.progress ?: 0f)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 14.dp, top = 30.dp),
            ) {
                Text(
                    name,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (level != null) {
                    Row(
                        Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val role = level.role
                        RolePill(
                            role.icon,
                            LevelRules.levelColor(level.level),
                            role.name,
                            description = "Role ${role.name}",
                            glow = LevelRules.glowTier(level.level),
                            rich = true,
                        )
                        Text(
                            levelLine(level),
                            style = KittyType.meta,
                            color = KittyMono.Silver,
                            maxLines = 1,
                        )
                    }
                } else {
                    Text(
                        "Sign in to an AniFuse account to earn levels",
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                    )
                }
            }
        }
        Column(
            Modifier.offset(y = (-22).dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileCard {
                Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatCell("${level?.streakDays ?: local.streakDays}", "day streak")
                    StatRule()
                    if (level != null) {
                        StatCell("+${level.todayXp}", "XP today")
                    } else {
                        StatCell("${local.hours}", "hours")
                    }
                    StatRule()
                    StatCell("${maxOf(level?.episodes ?: 0, local.episodes)}", "episodes")
                    StatRule()
                    StatCell("${level?.completed ?: local.completed}", "series")
                }
            }
            val badges = level?.badges.orEmpty()
            if (badges.isNotEmpty()) {
                SpaceLabel("BADGES")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    badges.forEach { badge ->
                        Column(
                            Modifier
                                .width(76.dp)
                                .semantics { contentDescription = "${badge.name}. ${badge.about}" },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(KittyMono.Coal)
                                    .border(1.dp, KittyMono.Line, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(badgeIcon(badge.id), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Text(
                                badge.name,
                                style = KittyType.meta,
                                color = KittyMono.Silver,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
            if (watching != null) {
                SpaceLabel("WATCHING NOW")
                ProfileCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KittyImage(
                            url = watching.coverImageUrl,
                            contentDescription = null,
                            widthPx = 160,
                            heightPx = 240,
                            modifier = Modifier
                                .width(52.dp)
                                .height(74.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                watching.title,
                                style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(watchingLine(watching), style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
                            val f = watchingFraction(watching)
                            Box(
                                Modifier
                                    .padding(top = 8.dp)
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(KittyMono.Line),
                            ) {
                                if (f > 0f) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(f)
                                            .height(3.dp)
                                            .background(KittyGreen),
                                    )
                                }
                            }
                        }
                        MonoWhitePill(
                            label = "Play",
                            icon = Icons.Outlined.PlayArrow,
                            onClick = { onResume(watching) },
                        )
                    }
                }
            }
            if (onOpenList != null) {
                SpaceLabel("YOUR LISTS")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lists.forEach { entry ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(KittyMono.Coal)
                                .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
                                .spacePress { onOpenList(entry.key) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                        ) {
                            Text(
                                entry.count.toString(),
                                style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Text(entry.label, style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
                        }
                    }
                }
            }
            if (xp.isNotEmpty()) {
                SpaceLabel("RECENT")
                ProfileCard(padded = false) {
                    xp.take(4).forEachIndexed { index, e ->
                        if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    recentXpTitle(e, history),
                                    style = KittyType.cardTitle.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(shortAge(e.at), style = KittyType.meta, color = KittyMono.Ash)
                            }
                            Text(
                                (if (e.xp > 0) "+" else "") + "${e.xp} XP",
                                style = KittyType.chip.copy(fontWeight = FontWeight.Bold),
                                color = if (e.xp > 0) KittyGreen else KittyMono.Silver,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarRing(url: String?, name: String, progress: Float) {
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(KittyMono.Graphite),
            contentAlignment = Alignment.Center,
        ) {
            if (!url.isNullOrBlank()) {
                KittyImage(url = url, contentDescription = null, widthPx = 256, heightPx = 256, modifier = Modifier.fillMaxSize())
            } else {
                Text(
                    name.trim().take(1).uppercase().ifBlank { "?" },
                    color = KittyMono.Silver,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = 4.dp.toPx()
            val inset = w / 2
            val arc = Size(size.width - w, size.height - w)
            drawArc(KittyMono.Line, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(
                KittyGreen, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arc,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun ProfileCard(padded: Boolean = true, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp))
            .then(if (padded) Modifier.padding(14.dp) else Modifier),
    ) { content() }
}

@Composable
private fun RowScope.StatCell(value: String, label: String) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = KittyType.meta, color = KittyMono.Ash, maxLines = 1)
    }
}

@Composable
private fun StatRule() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .padding(vertical = 6.dp)
            .background(KittyMono.Line),
    )
}

@Composable
private fun ProfileCircleButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.56f))
            .border(1.dp, KittyMono.Line, CircleShape)
            .spacePress(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

private fun shareProfile(context: Context, name: String, level: LevelDto?) {
    val text = profileShareText(name, level?.level, level?.role?.name)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share profile").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** "lukas · Lv 37 Adept on AniFuse" plus the site link. */
internal fun profileShareText(name: String, level: Int?, role: String?): String {
    val head = if (level != null && level > 0) {
        "$name · Lv $level" + (role?.takeIf { it.isNotBlank() }?.let { " $it" } ?: "") + " on AniFuse"
    } else {
        "$name on AniFuse"
    }
    return "$head\nhttps://anikitty.moe"
}

/** "Lv 37 · 910 to 38"; "Lv 1000 · max" at the top. */
internal fun levelLine(level: LevelDto): String =
    if (level.maxed) {
        "Lv ${level.level} · max"
    } else {
        "Lv ${level.level} · ${(level.nextLevelXp - level.xp).coerceAtLeast(0L)} to ${level.level + 1}"
    }

/** The most recent show with an episode part-way through, or else the latest watching one. */
internal fun watchingNow(history: List<WatchHistoryEntity>): WatchHistoryEntity? {
    val live = history.filter { it.listStatus?.uppercase() !in setOf("COMPLETED", "DROPPED", "PLANNING") }
    return live.filter { it.positionMs > 0L && it.durationMs > 0L }.maxByOrNull { it.updatedAtEpochMs }
        ?: live.filter { it.listStatus?.uppercase() == "CURRENT" }.maxByOrNull { it.updatedAtEpochMs }
}

internal fun watchingFraction(entry: WatchHistoryEntity): Float =
    if (entry.durationMs <= 0L) 0f else (entry.positionMs.toFloat() / entry.durationMs).coerceIn(0f, 1f)

/** "EP 8 · 14 min left", or just "EP 8" when nothing is part-played. */
internal fun watchingLine(entry: WatchHistoryEntity): String {
    val ep = "EP ${entry.episode.coerceAtLeast(1)}"
    if (entry.positionMs <= 0L || entry.durationMs <= 0L) return ep
    val leftMin = ((entry.durationMs - entry.positionMs).coerceAtLeast(0L) + 59_999L) / 60_000L
    return if (leftMin > 0) "$ep · $leftMin min left" else ep
}

/** "Finished Harbor Lights EP 7" when the show is known locally, else the generic label. */
internal fun recentXpTitle(e: XpHistoryDto, history: List<WatchHistoryEntity>): String {
    val show = e.mediaId?.let { id -> history.firstOrNull { it.anilistId.toLong() == id }?.title }
    return when {
        show != null && e.kind == "episode" && e.episode != null -> "Finished $show EP ${e.episode}"
        show != null && (e.kind == "complete" || e.kind == "completed") -> "Completed $show"
        show != null && (e.kind == "rating" || e.kind == "rate") -> "Rated $show"
        else -> xpKindLabel(e)
    }
}

/** One tile in the profile's "Your lists" row; [key] is a Library filter. */
internal data class ProfileListCount(val key: String, val label: String, val count: Int)

/** Watching / Planned / Completed counts from local history (AniList status when synced). */
internal fun profileListCounts(history: List<WatchHistoryEntity>): List<ProfileListCount> {
    var watching = 0
    var planned = 0
    var completed = 0
    history.forEach { entry ->
        when (entry.listStatus?.uppercase()) {
            "PLANNING" -> planned++
            "COMPLETED" -> completed++
            "PAUSED", "DROPPED" -> Unit
            else -> watching++
        }
    }
    return listOf(
        ProfileListCount("watching", "Watching", watching),
        ProfileListCount("plan", "Planned", planned),
        ProfileListCount("done", "Completed", completed),
    )
}
