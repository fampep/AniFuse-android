// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.stats.computeWatchStats
import site.anikitty.app.data.watchedAgo
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType

/**
 * The top of the Profile tab, laid out after `profile.jpg`: banner with the
 * account actions, avatar over it, name and handle, four stat cards, a genre
 * distribution, what you're watching now, your most-watched shows and recent
 * activity. Everything numeric comes from local history, so it works signed
 * out and offline. AniFuse level, badges and XP show when an account is linked.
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
        xp = runCatchingCancellable { load() }.getOrDefault(emptyList())
    }
    val name = user?.username?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "You" }
    val banner = user?.bannerUrl?.takeIf { it.isNotBlank() }
        ?: watching?.bannerImageUrl
        ?: watching?.coverImageUrl
    val mean = remember(history) { profileMeanScore(history) }
    val genres = remember(local.topGenres) { profileGenreShares(local.topGenres) }
    val recent = local.recent.take(4)

    Column(Modifier.fillMaxWidth()) {
        run {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(150.dp)) {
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
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            Modifier.padding(top = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                "@$name",
                                style = KittyType.meta,
                                color = KittyMono.Silver,
                                maxLines = 1,
                            )
                            Text("·", style = KittyType.meta, color = KittyMono.Ash)
                            Text(
                                if (user != null || level != null) "AniFuse connected" else "Local library",
                                style = KittyType.meta,
                                color = KittyMono.Silver,
                                maxLines = 1,
                            )
                            if (user != null || level != null) {
                                Box(
                                    Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(KittyGreen),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = KittyMono.Black,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                        }
                        if (level != null) {
                            Row(
                                Modifier.padding(top = 6.dp),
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
                        }
                    }
                }
            }
        }
        run {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-20).dp)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProfileSummaryCard(peopleCount(local.shows), "Anime")
                ProfileSummaryCard(peopleCount(local.episodes), "Episodes")
                ProfileSummaryCard(if (local.minutes > 0) "%.1f".format(java.util.Locale.US, local.minutes / 1440f) else "—", "Days")
                ProfileSummaryCard(mean ?: "—", "Mean")
            }
        }
        if (genres.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    ProfileHeading("Genre distribution")
                    GenreDistribution(genres)
                }
            }
        }
        watching?.let { entry ->
            run {
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeading("Watching now")
                    ProfileCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            KittyImage(
                                url = entry.coverImageUrl,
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
                                    entry.title,
                                    style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(watchingLine(entry), style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
                                val f = watchingFraction(entry)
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
                                onClick = { onResume(entry) },
                            )
                        }
                    }
                }
            }
        }
        if (local.topShows.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeading("Most watched")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(local.topShows.size, key = { "${it}-${local.topShows[it].title}" }) { index ->
                            val show = local.topShows[index]
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(KittyMono.Coal)
                                    .border(1.dp, KittyMono.Line, RoundedCornerShape(6.dp)),
                            ) {
                                if (show.coverUrl != null) {
                                    KittyImage(
                                        url = show.coverUrl,
                                        contentDescription = show.title,
                                        widthPx = 320,
                                        heightPx = 460,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Box(
                                    Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.45f to Color.Transparent,
                                                1f to KittyMono.Black.copy(alpha = 0.92f),
                                            ),
                                        ),
                                )
                                Column(
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp),
                                ) {
                                    Text(
                                        show.title,
                                        style = KittyType.meta.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${show.episodes} eps",
                                        style = KittyType.label,
                                        color = KittyMono.Silver,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeading("Recent activity")
                    ProfileCard(padded = false) {
                        recent.forEachIndexed { index, entry ->
                            if (index > 0) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .spacePress { onResume(entry) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                KittyImage(
                                    url = entry.coverImageUrl,
                                    contentDescription = null,
                                    widthPx = 120,
                                    heightPx = 180,
                                    modifier = Modifier
                                        .width(40.dp)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp),
                                ) {
                                    Text(
                                        entry.title,
                                        style = KittyType.cardTitle.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        profileActivityLine(entry),
                                        style = KittyType.meta,
                                        color = KittyMono.Silver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    watchedAgo(entry.updatedAtEpochMs),
                                    style = KittyType.meta,
                                    color = KittyMono.Ash,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (onOpenList != null) {
            run {
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeading("Your lists")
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
            }
        }
        val badges = level?.badges.orEmpty()
        if (badges.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeading("Badges")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(badges.size, key = { "${it}-${badges[it].id}" }) { index ->
                            val badge = badges[index]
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
            }
        }
        if (xp.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeading("Recent")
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
}

/** Section head: 17sp SemiBold with a chevron-free margin, matching profile.jpg. */
@Composable
private fun ProfileHeading(title: String) {
    Text(
        title,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
    )
}

/** One stat card: value over a muted label, 6dp radius and a #292929 edge. */
@Composable
private fun RowScope.ProfileSummaryCard(value: String, label: String) {
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(label, style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
    }
}

/** Bars scaled to the largest genre; the leader is white, the rest silver. */
@Composable
private fun GenreDistribution(rows: List<ProfileGenreShare>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        rows.forEachIndexed { index, row ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "${row.name} ${row.percent}%" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "${row.percent}%",
                    style = KittyType.label,
                    color = KittyMono.Silver,
                    maxLines = 1,
                )
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .height((28 + 52 * row.ratio).dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (index == 0) Color.White else KittyMono.Silver),
                )
                Text(
                    row.name,
                    style = KittyType.label,
                    color = KittyMono.Silver,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** A genre and its share of the watched library, ready for the bar row. */
internal data class ProfileGenreShare(val name: String, val percent: Int, val ratio: Float)

/** Percent of the shows' genre weight, largest first, capped at six bars. */
internal fun profileGenreShares(topGenres: List<Pair<String, Int>>, limit: Int = 6): List<ProfileGenreShare> {
    val kept = topGenres.filter { it.second > 0 }.take(limit)
    if (kept.isEmpty()) return emptyList()
    val total = kept.sumOf { it.second }
    val max = kept.maxOf { it.second }
    return kept.map { (name, count) ->
        ProfileGenreShare(
            name = name,
            percent = Math.round(count * 100f / total),
            ratio = count.toFloat() / max,
        )
    }
}

/** Mean of the user's own scores, 0–10 with one decimal; null when nothing is scored. */
internal fun profileMeanScore(history: List<WatchHistoryEntity>): String? {
    val scores = history.mapNotNull { it.listScore?.takeIf { score -> score > 0 } }
    if (scores.isEmpty()) return null
    return String.format(java.util.Locale.US, "%.1f", scores.average() / 10.0)
}

/** "Watching EP 4" / "Completed · 12 episodes" for a recent-activity row. */
internal fun profileActivityLine(entry: WatchHistoryEntity): String {
    val status = entry.listStatus?.uppercase()
    val ep = "EP ${entry.episode.coerceAtLeast(1)}"
    return when (status) {
        "COMPLETED" -> "Completed · $ep"
        "PLANNING" -> "Planned"
        "PAUSED" -> "Paused at $ep"
        "DROPPED" -> "Dropped at $ep"
        else -> "Watching $ep"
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
