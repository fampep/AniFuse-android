// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import site.anikitty.app.data.account.XpHistoryDto
import site.anikitty.app.data.account.shortAge
import site.anikitty.app.data.account.xpKindLabel
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.stats.computeWatchStats
import site.anikitty.app.data.watchedAgo
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyGlassFill
import site.anikitty.app.ui.theme.KittyGlassFillStrong
import site.anikitty.app.ui.theme.KittyGlassStroke
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType

/** UI v3 bar fill: the grey behind the watching-now progress and the genre rows. */
private val ProfileBarFill = Color(0xFF6F6F6F)

/**
 * The top of the Profile tab, laid out after the UI v3 `05-profile` render:
 * 132dp banner with the account actions, avatar pulled over it, name and
 * handle, three stat tiles, top genres, the watching-now pulse card, your
 * most-watched shows and recent activity. Everything numeric comes from local
 * history, so it works signed out and offline. AniFuse level, badges and XP
 * show when an account is linked.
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
    // UI v3 header line under the name: "@yukari · AniFuse ID 4821".
    val handleLine = buildString {
        if (user == null) {
            append("On this phone")
        } else {
            append('@')
            append(user.username?.takeIf { it.isNotBlank() } ?: name)
            append(" · AniFuse ID ")
            append(user.id)
        }
        if (level != null && level.level > 0) {
            append(" · Lv ")
            append(level.level)
            append(' ')
            append(level.role.name)
        }
    }
    val banner = user?.bannerUrl?.takeIf { it.isNotBlank() }
        ?: watching?.bannerImageUrl
        ?: watching?.coverImageUrl
    val genres = remember(local.topGenres) { profileGenreShares(local.topGenres) }
    val recent = local.recent.take(4)

    Column(Modifier.fillMaxWidth()) {
        run {
            Column(Modifier.fillMaxWidth()) {
                // UI v3: 132dp banner, scrim landing on #080808 at ~98% so the name reads on black.
                Box(Modifier.fillMaxWidth().height(132.dp)) {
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
                                    0f to Color.Transparent,
                                    1f to KittyMono.Black.copy(alpha = 0.98f),
                                ),
                            ),
                    )
                    Row(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProfileCircleButton(V3Icons.Bell, "Airing reminders", onOpenReminders)
                        ProfileCircleButton(V3Icons.Share, "Share profile") {
                            shareProfile(context, name, level)
                        }
                        ProfileCircleButton(V3Icons.Settings, "Settings", onSettings)
                    }
                }
                // Avatar pulled 34dp up over the banner, name on the scrim, ghost pill on the right.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = (-34).dp)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarRing(user?.avatarUrl, name)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            name,
                            style = KittyType.heading,
                            color = KittyMono.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            handleLine,
                            color = KittyMono.Ash,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                    EditProfilePill(onSettings)
                }
            }
        }
        run {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // The header is drawn 34dp up, so everything after it rides the same offset.
                    .offset(y = (-34).dp)
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProfileSummaryCard(peopleCount(local.shows), "Anime")
                ProfileSummaryCard(peopleCount(local.episodes), "Episodes")
                ProfileSummaryCard(if (local.minutes > 0) "%.1f".format(java.util.Locale.US, local.minutes / 1440f) else "—", "Days")
            }
        }
        if (genres.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth().offset(y = (-34).dp)) {
                    ProfileHeading("Top genres")
                    GenreDistribution(genres)
                }
            }
        }
        watching?.let { entry ->
            run {
                // UI v3 pulse card: 12dp top, 18dp sides, glass fill, green live row, grey bar.
                val shape = RoundedCornerShape(13.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-34).dp)
                        .padding(start = 18.dp, end = 18.dp, top = 12.dp)
                        .clip(shape)
                        .background(KittyGlassFillStrong)
                        .border(1.dp, KittyMono.Line, shape)
                        .spacePress { onResume(entry) }
                        .semantics { contentDescription = "Play ${entry.title}" }
                        .padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    KittyImage(
                        url = entry.bannerImageUrl?.takeIf { it.isNotBlank() } ?: entry.coverImageUrl,
                        contentDescription = null,
                        widthPx = 320,
                        heightPx = 180,
                        modifier = Modifier
                            .width(56.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(6.dp)),
                    )
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(KittyGreen),
                            )
                            Text(
                                "WATCHING NOW",
                                color = KittyGreen,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight(750),
                                letterSpacing = 1.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            entry.title,
                            style = KittyType.cardTitle,
                            color = KittyMono.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        val f = watchingFraction(entry)
                        Box(
                            Modifier
                                .padding(top = 6.dp)
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(KittyMono.Graphite),
                        ) {
                            if (f > 0f) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(f)
                                        .height(3.dp)
                                        .background(ProfileBarFill),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (local.topShows.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth().offset(y = (-34).dp)) {
                    ProfileHeading("Most watched")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(local.topShows.size, key = { "${it}-${local.topShows[it].title}" }) { index ->
                            val show = local.topShows[index]
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(KittyRadius.poster))
                                    .background(KittyMono.Coal)
                                    .border(1.dp, KittyMono.LineSoft, RoundedCornerShape(KittyRadius.poster)),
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
                                        style = KittyType.cardTitle,
                                        color = KittyMono.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${show.episodes} eps",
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
        }
        if (recent.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth().offset(y = (-34).dp)) {
                    ProfileHeading("Recent activity")
                    ProfileCard(padded = false) {
                        recent.forEachIndexed { index, entry ->
                            if (index > 0) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.LineSoft))
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .spacePress { onResume(entry) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        .clip(RoundedCornerShape(KittyRadius.xs)),
                                )
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp),
                                ) {
                                    Text(
                                        entry.title,
                                        style = KittyType.cardTitle,
                                        color = KittyMono.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        profileActivityLine(entry),
                                        style = KittyType.meta,
                                        color = KittyMono.Ash,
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
                Column(Modifier.fillMaxWidth().offset(y = (-34).dp)) {
                    ProfileHeading("Your lists")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        lists.forEach { entry ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(KittyRadius.sm))
                                    .background(KittyMono.Coal)
                                    .border(1.dp, KittyMono.LineSoft, RoundedCornerShape(KittyRadius.sm))
                                    .spacePress { onOpenList(entry.key) }
                                    .padding(horizontal = 10.dp, vertical = 11.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    entry.count.toString(),
                                    color = KittyMono.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight(800),
                                    letterSpacing = (-0.6).sp,
                                    maxLines = 1,
                                )
                                Text(
                                    entry.label.uppercase(),
                                    color = KittyMono.Ash,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight(700),
                                    letterSpacing = 0.2.sp,
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        val badges = level?.badges.orEmpty()
        if (badges.isNotEmpty()) {
            run {
                Column(Modifier.fillMaxWidth().offset(y = (-34).dp)) {
                    ProfileHeading("Badges")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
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
                                        .clip(RoundedCornerShape(KittyRadius.sm))
                                        .background(KittyMono.Coal)
                                        .border(1.dp, KittyMono.LineSoft, RoundedCornerShape(KittyRadius.sm)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(badgeIcon(badge.id), contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(24.dp))
                                }
                                Text(
                                    badge.name,
                                    style = KittyType.meta,
                                    color = KittyMono.Ash,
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
                Column(Modifier.fillMaxWidth().offset(y = (-34).dp)) {
                    ProfileHeading("Recent")
                    ProfileCard(padded = false) {
                        xp.take(4).forEachIndexed { index, e ->
                            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.LineSoft))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        recentXpTitle(e, history),
                                        style = KittyType.cardTitle,
                                        color = KittyMono.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(shortAge(e.at), style = KittyType.meta, color = KittyMono.Ash)
                                }
                                Text(
                                    (if (e.xp > 0) "+" else "") + "${e.xp} XP",
                                    style = KittyType.chip,
                                    color = if (e.xp > 0) KittyGreen else KittyMono.Ash,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** UI v3 section head: 16sp/750/-0.35 at the 18dp gutter. */
@Composable
private fun ProfileHeading(title: String) {
    Text(
        title,
        style = KittyType.section,
        color = KittyMono.White,
        modifier = Modifier
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp)
            .sectionHeading(),
    )
}

/** UI v3 stat tile: 12dp radius on #101010, #1F1F1F edge, 17/800 value over a caps label. */
@Composable
private fun RowScope.ProfileSummaryCard(value: String, label: String) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.LineSoft, shape)
            .padding(vertical = 11.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            color = KittyMono.White,
            fontSize = 17.sp,
            fontWeight = FontWeight(800),
            letterSpacing = (-0.6).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label.uppercase(),
            color = KittyMono.Ash,
            fontSize = 9.5.sp,
            fontWeight = FontWeight(700),
            letterSpacing = 0.2.sp,
            maxLines = 1,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** UI v3 genre rows: name left, share right, 3dp grey bar on a Graphite track. */
@Composable
private fun GenreDistribution(rows: List<ProfileGenreShare>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { row ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "${row.name} ${row.percent}%" },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        row.name,
                        color = KittyMono.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight(600),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${row.percent}%",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        maxLines = 1,
                    )
                }
                Box(
                    Modifier
                        .padding(top = 5.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(KittyMono.Graphite),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(row.ratio.coerceIn(0.02f, 1f))
                            .height(3.dp)
                            .background(ProfileBarFill),
                    )
                }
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

/** UI v3 avatar: 68dp circle, 2dp White 22% border, inside a 3dp ring of page colour. */
@Composable
private fun AvatarRing(url: String?, name: String) {
    Box(
        Modifier
            .size(74.dp)
            .clip(CircleShape)
            .background(KittyMono.Black)
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(KittyMono.Graphite)
                .border(2.dp, KittyMono.Hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (!url.isNullOrBlank()) {
                KittyImage(url = url, contentDescription = null, widthPx = 256, heightPx = 256, modifier = Modifier.fillMaxSize())
            } else {
                Text(
                    name.trim().take(1).uppercase().ifBlank { "?" },
                    color = KittyMono.Silver,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** UI v3 ghost pill: 30dp tall, 11.5sp, 1dp border, inside a 48dp tap target. */
@Composable
private fun EditProfilePill(onClick: () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Box(
        Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .spacePress(onClick)
            .semantics { contentDescription = "Edit profile" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(30.dp)
                .clip(shape)
                .border(1.dp, KittyMono.Line, shape)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Edit profile",
                color = KittyMono.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProfileCard(padded: Boolean = true, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.LineSoft, shape)
            .then(if (padded) Modifier.padding(14.dp) else Modifier),
    ) { content() }
}

@Composable
private fun ProfileCircleButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(KittyGlassFill)
            .border(1.dp, KittyGlassStroke, CircleShape)
            .spacePress(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(20.dp))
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
