// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountLevels
import site.anikitty.app.data.account.LevelDto
import site.anikitty.app.data.account.LevelMoment
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.prefersReducedMotion

// Levels and roles. The app is black and white; role tags are the one
// approved exception: each role has its own colour and a soft glow, and that
// colour never spreads to anything else on screen.

/** Glyph for a role or staff icon key from the server. */
internal fun roleIcon(key: String): ImageVector = when (key) {
    "sprout" -> Icons.Rounded.Spa
    "compass" -> Icons.Rounded.Explore
    "bolt" -> Icons.Rounded.Bolt
    "shield" -> Icons.Rounded.Shield
    "star" -> Icons.Rounded.Star
    "flame" -> Icons.Rounded.LocalFireDepartment
    "crown" -> Icons.Rounded.EmojiEvents
    "diamond" -> Icons.Rounded.Diamond
    "moon" -> Icons.Rounded.NightsStay
    "sparkle" -> Icons.Rounded.AutoAwesome
    "infinity" -> Icons.Rounded.AllInclusive
    "admin" -> Icons.Rounded.AdminPanelSettings
    "gavel" -> Icons.Rounded.Gavel
    else -> Icons.Rounded.Star
}

internal fun badgeIcon(id: String): ImageVector = when {
    id == "first_episode" -> Icons.Rounded.PlayArrow
    id.startsWith("episodes_") -> Icons.Rounded.Tv
    id == "marathon" -> Icons.Rounded.Speed
    id == "finisher" -> Icons.Rounded.CheckCircle
    id == "completionist" -> Icons.Rounded.DoneAll
    id == "collector" -> Icons.Rounded.CollectionsBookmark
    id.startsWith("streak_") -> Icons.Rounded.LocalFireDepartment
    id == "critic" -> Icons.Rounded.Grade
    id == "voice" -> Icons.Rounded.Forum
    id.startsWith("level_") -> Icons.Rounded.MilitaryTech
    else -> Icons.Rounded.Star
}

/** Soft coloured halo behind a pill: three widening rounded rects. */
private fun Modifier.roleGlow(color: Color, strength: Float = 1f): Modifier = drawBehind {
    val r = size.height / 2
    for (i in 3 downTo 1) {
        val spread = i * 2.5.dp.toPx()
        drawRoundRect(
            color = color.copy(alpha = 0.09f * strength * (4 - i)),
            topLeft = Offset(-spread, -spread),
            size = Size(size.width + spread * 2, size.height + spread * 2),
            cornerRadius = CornerRadius(r + spread, r + spread),
        )
    }
}

/**
 * One glowing role pill: icon + label in the role's colour on a dark tint.
 * [label] is e.g. "12" (compact), "Lv 12 · Wanderer" or "Admin".
 */
@Composable
internal fun RolePill(
    icon: String,
    color: Long,
    label: String,
    modifier: Modifier = Modifier,
    description: String = label,
    big: Boolean = false,
) {
    val c = Color(color)
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .roleGlow(c, if (big) 1.3f else 1f)
            .clip(shape)
            .background(Color(0xFF0E0E0E))
            .background(c.copy(alpha = 0.16f))
            .border(1.dp, c.copy(alpha = 0.75f), shape)
            .padding(horizontal = if (big) 10.dp else 6.dp, vertical = if (big) 4.dp else 1.5.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(roleIcon(icon), contentDescription = null, tint = c, modifier = Modifier.size(if (big) 15.dp else 11.dp))
        Spacer(Modifier.width(if (big) 5.dp else 3.dp))
        Text(
            label,
            color = c,
            fontSize = if (big) 12.sp else 10.sp,
            lineHeight = if (big) 15.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/**
 * Tags after a name: the staff role (if any) then the level role with the
 * level number. Level 0 means the server did not say; nothing is drawn.
 */
@Composable
internal fun RoleTags(level: Int, staffRole: String?, modifier: Modifier = Modifier, showName: Boolean = false) {
    val staff = LevelRules.staffFor(staffRole)
    if (level <= 0 && staff == null) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (staff != null) {
            RolePill(staff.icon, staff.color, staff.name, description = "${staff.name} staff")
        }
        if (level > 0) {
            val role = LevelRules.titleFor(level).first
            RolePill(
                role.icon,
                role.color,
                if (showName) "Lv $level · ${role.name}" else "$level",
                description = "Level $level, ${role.name}",
            )
        }
    }
}

/** Kept for call sites that only know the level. */
@Composable
internal fun LevelTag(level: Int, modifier: Modifier = Modifier) = RoleTags(level, null, modifier)

/** Monochrome ring: hairline track, green progress, level number inside. */
@Composable
internal fun LevelRing(progress: Float, level: Int, size: Dp, modifier: Modifier = Modifier, stroke: Dp = 4.dp) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(KittyMono.Line, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(
                KittyGreen, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arc,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        Text(
            "$level",
            color = KittyMono.White,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.34f).sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Small "ring · Lv 12" pill for the home greeting. */
@Composable
internal fun HomeLevelChip(level: LevelDto, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val role = level.role
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onClick)
            .semantics { contentDescription = "Level ${level.level}, ${role.name}. ${level.xpIntoLevel} of ${level.xpForThisLevel} XP" }
            .padding(start = 5.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LevelRing(level.progress, level.level, 30.dp, stroke = 2.5.dp)
        Spacer(Modifier.width(7.dp))
        Icon(roleIcon(role.icon), contentDescription = null, tint = Color(role.color), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(role.name, style = KittyType.chip, color = KittyMono.White, maxLines = 1)
        if (level.streakDays > 1) {
            Text(" · ${level.streakDays}d", style = KittyType.chip, color = KittyMono.Silver, maxLines = 1)
        }
    }
}

private fun grouped(n: Long): String = "%,d".format(n)

/** Profile card: ring, role, progress, streak, stats, badges, role ladder, how to earn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileLevelCard(level: LevelDto?, modifier: Modifier = Modifier) {
    var showRules by rememberSaveable { mutableStateOf(false) }
    var showLadder by rememberSaveable { mutableStateOf(false) }
    MonoCard(modifier.padding(horizontal = 14.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("LEVEL", style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.sectionHeading())
            if (level == null) {
                Text(
                    "Finish episodes, keep a daily streak, complete series, rate and comment to level up. Your level syncs with your AniFuse account.",
                    style = KittyType.meta.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = KittyMono.Silver,
                )
            } else {
                val role = level.role
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelRing(level.progress, level.level, 76.dp, stroke = 5.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            LevelRules.staffFor(level.staffRole)?.let { RolePill(it.icon, it.color, it.name, big = true) }
                            RolePill(role.icon, role.color, role.name, big = true, description = "Role ${role.name}")
                        }
                        Text(
                            "${grouped(level.xp)} XP total",
                            style = KittyType.meta.copy(fontSize = 13.sp),
                            color = KittyMono.Silver,
                        )
                        level.nextTitle?.let { next ->
                            Text(
                                "$next at level ${level.nextTitleLevel ?: ""}",
                                style = KittyType.meta,
                                color = KittyMono.Ash,
                            )
                        }
                    }
                }
                // Progress to the next level.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(KittyMono.Graphite),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(level.progress)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(KittyGreen),
                        )
                    }
                    Text(
                        if (level.maxed) "Top level reached" else
                            "${grouped(level.xpIntoLevel)} / ${grouped(level.xpForThisLevel)} XP to level ${level.level + 1}",
                        style = KittyType.meta,
                        color = KittyMono.Silver,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LevelStat("${level.streakDays}", "day streak", Modifier.weight(1f))
                    LevelStat("+${level.todayXp}", "XP today", Modifier.weight(1f))
                    LevelStat(grouped(level.episodes.toLong()), "episodes", Modifier.weight(1f))
                    LevelStat("${level.completed}", "series", Modifier.weight(1f))
                }
                Text("BADGES · ${level.badges.size}/${LevelRules.badges.size}", style = KittyType.label, color = KittyMono.Ash)
                val held = level.badges.associateBy { it.id }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LevelRules.badges.forEach { b ->
                        BadgeChip(b.name, b.about, badgeIcon(b.id), earned = held.containsKey(b.id))
                    }
                }
                ExpandRow(if (showLadder) "Hide roles" else "All roles", showLadder) { showLadder = !showLadder }
                if (showLadder) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LevelRules.titles.forEach { t ->
                            val reached = level.level >= t.minLevel
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (reached) {
                                    RolePill(t.icon, t.color, t.name)
                                } else {
                                    Row(
                                        Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Lock, null, tint = KittyMono.Ash, modifier = Modifier.size(11.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(t.name, color = KittyMono.Ash, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(LevelRules.roleSpan(t), style = KittyType.meta, color = KittyMono.Silver)
                            }
                        }
                    }
                }
            }
            ExpandRow(if (showRules) "Hide how XP works" else "How XP works", showRules) { showRules = !showRules }
            if (showRules) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LevelRules.earnLines.forEach { (what, xp) ->
                        Row {
                            Text(what, style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.White, modifier = Modifier.weight(1f))
                            Text(xp, style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.Silver)
                        }
                    }
                    Text(
                        "An episode counts once, when most of it really played. Up to ${LevelRules.MAX_EPISODES_PER_DAY} episodes, " +
                            "${LevelRules.MAX_RATINGS_PER_DAY} ratings and ${LevelRules.MAX_COMMENTS_PER_DAY} comments earn XP per day. " +
                            "Days follow UTC. XP is checked and stored by the AniFuse account server; it works offline and syncs later.",
                        style = KittyType.meta,
                        color = KittyMono.Ash,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandRow(label: String, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .spacePress(onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = KittyType.chip, color = KittyMono.White, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = KittyMono.Silver)
    }
}

@Composable
private fun LevelStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MonoCardShape)
            .border(1.dp, KittyMono.Line, MonoCardShape)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = KittyMono.White, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
        Text(label, style = KittyType.meta, color = KittyMono.Ash, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BadgeChip(name: String, about: String, icon: ImageVector, earned: Boolean) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (earned) KittyMono.White else Color.Transparent)
            .border(1.dp, if (earned) KittyMono.White else KittyMono.Line, shape)
            .semantics { contentDescription = "$name: $about. " + if (earned) "Earned" else "Not yet" }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (earned) KittyMono.Black else KittyMono.Ash, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(name, style = KittyType.chip, color = if (earned) KittyMono.Black else KittyMono.Ash, maxLines = 1)
    }
}

/**
 * Level-ups and new badges, drawn over everything: a black scrim, the ring
 * filling once, the new role in its colour. With reduced motion it simply
 * appears. Tap anywhere or wait to dismiss. Also shows a quiet "+50 XP".
 */
@Composable
internal fun LevelMomentHost(suppressed: Boolean = false) {
    var moment by remember { mutableStateOf<LevelMoment?>(null) }
    var gain by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        launch { AccountLevels.moments.collect { moment = it } }
        AccountLevels.gains.collect { g ->
            gain = g
            delay(2_200)
            gain = null
        }
    }
    val reduced = prefersReducedMotion()
    // Held during playback; shown once the player closes.
    if (suppressed) return
    gain?.let { g ->
        if (moment == null) {
            Box(Modifier.fillMaxSize().padding(top = 72.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    "+$g XP",
                    color = KittyMono.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyMono.White)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .semantics { contentDescription = "Gained $g XP" },
                )
            }
        }
    }
    val m = moment ?: return
    val fill = remember(m) { Animatable(if (reduced) 1f else 0f) }
    val pop = remember(m) { Animatable(if (reduced) 1f else 0.86f) }
    LaunchedEffect(m) {
        if (!reduced) {
            launch { pop.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            fill.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
        delay(if (m.leveledUp) 4_200 else 3_200)
        moment = null
    }
    val role = LevelRules.titleFor(m.level).first
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .spacePress { moment = null }
            .semantics {
                contentDescription = if (m.leveledUp) "Level up: level ${m.level}, ${role.name}. Tap to close" else "New badge. Tap to close"
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.scale(pop.value).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (m.leveledUp) {
                Text("LEVEL UP", style = KittyType.label.copy(fontSize = 12.sp), color = KittyMono.Silver)
                LevelRing(fill.value, m.level, 132.dp, stroke = 7.dp)
                RolePill(role.icon, role.color, role.name, big = true)
                if (m.level == role.minLevel && m.level > 1) {
                    Text("New role unlocked", style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.White)
                }
            }
            if (m.badges.isNotEmpty()) {
                Text(
                    if (m.badges.size == 1) "New badge" else "${m.badges.size} new badges",
                    style = KittyType.label.copy(fontSize = 12.sp),
                    color = KittyMono.Silver,
                )
                m.badges.take(4).forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(KittyMono.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(badgeIcon(b.id), null, tint = KittyMono.Black, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(b.name, color = KittyMono.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(b.about, style = KittyType.meta, color = KittyMono.Silver)
                        }
                    }
                }
            }
            Text("Tap to close", style = KittyType.meta, color = KittyMono.Ash)
        }
    }
}

/** Collects the cached level for composables. */
@Composable
internal fun rememberLevel(): LevelDto? {
    val level by AccountLevels.level.collectAsState()
    return level
}
