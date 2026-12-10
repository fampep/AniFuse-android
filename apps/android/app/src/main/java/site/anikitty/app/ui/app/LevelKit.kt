// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountLevels
import site.anikitty.app.data.account.LevelDto
import site.anikitty.app.data.account.LevelMoment
import site.anikitty.app.data.account.LevelRules
import site.anikitty.app.data.account.levelShareText
import site.anikitty.app.data.account.XpHistoryDto
import site.anikitty.app.data.account.shortAge
import site.anikitty.app.data.account.xpKindLabel
import site.anikitty.app.data.account.BadgeGoal
import site.anikitty.app.data.account.nextBadgeGoals
import site.anikitty.app.ui.components.rememberReducedMotion
import site.anikitty.app.ui.icons.LevelIcons
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.prefersReducedMotion

// Levels, ranks and badges. Everything on the profile card is v3: 12dp cards
// on #101010 with a #292929 edge, the app's type scale, monochrome glyphs and
// the one green accent, used only for progress and for badges earned today.
// The role pills used in lists keep their colour and glow; only their glyphs
// changed.

/** Glyph for a rank or staff icon key from the server (v3 line icons). */
internal fun roleIcon(key: String): ImageVector = LevelIcons.rank(key)

/**
 * Glyph for a badge id. A level badge wears the emblem of the rank it
 * unlocks, so the badge wall and the rank ladder read as one system.
 */
internal fun badgeIcon(id: String): ImageVector {
    LevelRules.titles.firstOrNull { "level_${it.minLevel}" == id }?.let { return LevelIcons.rank(it.icon) }
    return LevelIcons.badgeGlyph(id) ?: if (id == "level_500") LevelIcons.Flag else LevelIcons.Medal
}

/**
 * Static halo behind a pill: widening rounded rects. Higher glow tiers get
 * more layers and a wider spread; still a handful of rects, cheap enough for
 * every row of a long comment or chat list.
 */
private fun Modifier.roleGlow(color: Color, tier: Int, boost: Float = 1f): Modifier = drawBehind {
    val r = size.height / 2
    val layers = if (tier >= 1) 4 else 3
    val step = (if (tier >= 1) 3.2.dp else 2.5.dp).toPx()
    val strength = (if (tier >= 1) 1.35f else 1f) * boost
    for (i in layers downTo 1) {
        val spread = i * step
        drawRoundRect(
            color = color.copy(alpha = (0.085f * strength * (layers + 1 - i)).coerceAtMost(0.5f)),
            topLeft = Offset(-spread, -spread),
            size = Size(size.width + spread * 2, size.height + spread * 2),
            cornerRadius = CornerRadius(r + spread, r + spread),
        )
    }
    // Tier 3+: a second hairline ring just outside the pill.
    if (tier >= 3) {
        val o = 2.5.dp.toPx()
        drawRoundRect(
            color = color.copy(alpha = 0.55f),
            topLeft = Offset(-o, -o),
            size = Size(size.width + o * 2, size.height + o * 2),
            cornerRadius = CornerRadius(r + o, r + o),
            style = Stroke(0.8.dp.toPx()),
        )
    }
    // Tier 4+: two fixed sparkle points on the ring.
    if (tier >= 4) {
        val dot = 1.6.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.9f), dot, Offset(size.width - r * 0.4f, -1.5.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.7f), dot * 0.8f, Offset(r * 0.5f, size.height + 1.5.dp.toPx()))
    }
}

/**
 * Animated extras for profile and level-up only ([rich]): pulsing halo
 * (tier 2+), a rotating light on the ring (3+), twinkling sparkles (4+) and
 * hue cycling (5). One infinite transition per pill; draw-phase reads only.
 */
@Composable
private fun richGlow(color: Color, tier: Int, enabled: Boolean): Pair<Modifier, Color> {
    // A still pill is better than a frame every 16 ms when the device asked
    // for reduced motion.
    if (!enabled || tier < 2 || rememberReducedMotion()) return Modifier to color
    val t = rememberInfiniteTransition(label = "role-glow")
    val pulse = t.animateFloat(0.75f, 1.35f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse")
    val spin = t.animateFloat(0f, 360f, infiniteRepeatable(tween(if (tier >= 5) 2600 else 3600, easing = LinearEasing)), label = "spin")
    val hue = if (tier >= 5) {
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "hue").value
    } else {
        0f
    }
    val tint = if (tier >= 5) {
        val base = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), base)
        Color.hsv((base[0] + hue) % 360f, base[1].coerceAtLeast(0.55f), 1f)
    } else {
        color
    }
    val m = Modifier.drawBehind {
        val r = size.height / 2
        val p = pulse.value
        for (i in 3 downTo 1) {
            val spread = i * 3.dp.toPx() * p
            drawRoundRect(
                color = tint.copy(alpha = (0.07f * p * (4 - i)).coerceAtMost(0.45f)),
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + spread * 2, size.height + spread * 2),
                cornerRadius = CornerRadius(r + spread, r + spread),
            )
        }
        if (tier >= 3) {
            val o = 2.5.dp.toPx()
            rotate(spin.value) {
                drawRoundRect(
                    brush = Brush.sweepGradient(
                        listOf(Color.Transparent, tint, Color.White, tint, Color.Transparent, Color.Transparent),
                    ),
                    topLeft = Offset(-o, -o),
                    size = Size(size.width + o * 2, size.height + o * 2),
                    cornerRadius = CornerRadius(r + o, r + o),
                    style = Stroke(1.4.dp.toPx()),
                )
            }
        }
        if (tier >= 4) {
            val cx = size.width / 2
            val cy = size.height / 2
            val rx = cx + 5.dp.toPx()
            val ry = cy + 5.dp.toPx()
            for (k in 0 until 5) {
                val a = Math.toRadians((spin.value + k * 72f).toDouble())
                val tw = ((kotlin.math.sin(a * 3 + k) + 1) / 2).toFloat()
                drawCircle(
                    Color.White.copy(alpha = 0.25f + 0.7f * tw),
                    (0.8f + 1.2f * tw) * density,
                    Offset(cx + (rx * kotlin.math.cos(a)).toFloat(), cy + (ry * kotlin.math.sin(a)).toFloat()),
                )
            }
        }
    }
    return m to tint
}

/**
 * One glowing role pill: icon + label in the role's colour on a dark tint.
 * [label] is e.g. "12" (compact), "Lv 12 · Fan" or "Admin".
 * [glow] is the level's glow tier; [rich] turns on animation (profile and
 * level-up only, never in lists, and never with reduced motion).
 */
@Composable
internal fun RolePill(
    icon: String,
    color: Long,
    label: String,
    modifier: Modifier = Modifier,
    description: String = label,
    big: Boolean = false,
    glow: Int = 0,
    rich: Boolean = false,
) {
    val reduced = prefersReducedMotion()
    val (animated, tint) = richGlow(Color(color), glow, enabled = rich && !reduced)
    val c = tint
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .then(if (rich && !reduced && glow >= 2) animated else Modifier.roleGlow(c, glow, if (big) 1.3f else 1f))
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
 * Staff tag: its own look, above every level — a solid filled pill in the
 * staff colour with dark text and a white inner hairline. Never hue-cycles.
 */
@Composable
internal fun StaffPill(staff: LevelRules.Staff, modifier: Modifier = Modifier, big: Boolean = false) {
    val c = Color(staff.color)
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .roleGlow(c, tier = 1, boost = if (big) 1.5f else 1.2f)
            .clip(shape)
            .background(c)
            .border(1.dp, Color.White.copy(alpha = 0.85f), shape)
            .padding(horizontal = if (big) 10.dp else 6.dp, vertical = if (big) 4.dp else 1.5.dp)
            .semantics { contentDescription = "${staff.name} staff" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(roleIcon(staff.icon), contentDescription = null, tint = Color(0xFF0E0E0E), modifier = Modifier.size(if (big) 15.dp else 11.dp))
        Spacer(Modifier.width(if (big) 5.dp else 3.dp))
        Text(
            staff.name.uppercase(),
            color = Color(0xFF0E0E0E),
            fontSize = if (big) 12.sp else 10.sp,
            lineHeight = if (big) 15.sp else 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
    }
}

/** Level pill: per-level colour, glow by tier. */
@Composable
internal fun LevelPill(level: Int, showName: Boolean, modifier: Modifier = Modifier, big: Boolean = false, rich: Boolean = false) {
    val role = LevelRules.titleFor(level).first
    RolePill(
        role.icon,
        LevelRules.levelColor(level),
        if (showName) "Lv $level · ${role.name}" else "$level",
        modifier = modifier,
        description = "Level $level, ${role.name}",
        big = big,
        glow = LevelRules.glowTier(level),
        rich = rich,
    )
}

/**
 * Tags after a name: the staff role (if any) then the level pill. Level 0
 * means the server did not say; nothing is drawn. [rich] only on single,
 * prominent places (profile, cards); lists keep the static look.
 */
@Composable
internal fun RoleTags(
    level: Int,
    staffRole: String?,
    modifier: Modifier = Modifier,
    showName: Boolean = false,
    rich: Boolean = false,
) {
    val staff = LevelRules.staffFor(staffRole)
    if (level <= 0 && staff == null) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (staff != null) StaffPill(staff)
        if (level > 0) LevelPill(level, showName, rich = rich)
    }
}

/** Kept for call sites that only know the level. */
@Composable
internal fun LevelTag(level: Int, modifier: Modifier = Modifier) = RoleTags(level, null, modifier)

/** Monochrome ring: hairline track, green progress, level number inside. */
@Composable
internal fun LevelRing(
    progress: Float,
    level: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    stroke: Dp = 4.dp,
    /** Small "LEVEL" caption above the number (big rings only). */
    label: Boolean = false,
) {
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (label) {
                Text("LEVEL", style = KittyType.label, color = KittyMono.Ash, maxLines = 1)
            }
            Text(
                "$level",
                color = KittyMono.White,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * (if (label) 0.32f else 0.34f)).sp,
                lineHeight = (size.value * 0.36f).sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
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
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .spacePress(onClick)
            .semantics { contentDescription = "Level ${level.level}, ${role.name}. ${level.xpIntoLevel} of ${level.xpForThisLevel} XP" }
            .padding(start = 5.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LevelRing(level.progress, level.level, 30.dp, stroke = 2.5.dp)
        Spacer(Modifier.width(7.dp))
        Icon(roleIcon(role.icon), contentDescription = null, tint = Color(LevelRules.levelColor(level.level)), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(role.name, style = KittyType.chip.copy(fontWeight = FontWeight.Bold), color = KittyMono.White, maxLines = 1)
        if (level.streakDays > 1) {
            Text(" · ${level.streakDays}d", style = KittyType.chip, color = KittyMono.Silver, maxLines = 1)
        }
    }
}

private fun grouped(n: Long): String = "%,d".format(n)

/** UI v3 card: 12dp radius on #101010 with a #292929 edge. */
@Composable
private fun LevelCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape),
        content = content,
    )
}

/** UI v3 stat tile: big value over a caps label, on its own 12dp card. */
@Composable
private fun RowScope.LevelTile(value: String, label: String) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(
        Modifier
            .weight(1f)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .padding(vertical = 11.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            style = KittyType.heading,
            color = KittyMono.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label.uppercase(),
            style = KittyType.label,
            color = KittyMono.Ash,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** Monochrome staff tag for the v3 level card (the list pills keep their colour). */
@Composable
private fun StaffTag(staff: LevelRules.Staff) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .semantics { contentDescription = "${staff.name} staff" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(roleIcon(staff.icon), contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(10.dp))
        Spacer(Modifier.width(4.dp))
        Text(staff.name.uppercase(), style = KittyType.label, color = KittyMono.White, maxLines = 1)
    }
}

/** Rank, tagline and the progress to the next rank; the level ticks under it. */
@Composable
private fun RankCard(level: LevelDto) {
    val rank = level.rank
    val shape = RoundedCornerShape(KittyRadius.sm)
    LevelCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(shape)
                        .background(KittyMono.Graphite)
                        .border(1.dp, KittyMono.Line, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(roleIcon(rank.current.icon), contentDescription = null, tint = KittyMono.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("LEVEL ${level.level}", style = KittyType.label, color = KittyMono.Ash, maxLines = 1)
                        LevelRules.staffFor(level.staffRole)?.let { StaffTag(it) }
                    }
                    Text(
                        rank.current.name,
                        style = KittyType.heading,
                        color = KittyMono.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    if (rank.current.tagline.isNotBlank()) {
                        Text(
                            rank.current.tagline,
                            style = KittyType.meta,
                            color = KittyMono.Silver,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                Text("${grouped(level.xp)} XP", style = KittyType.chip, color = KittyMono.Silver, maxLines = 1)
            }
            // Progress to the next rank: numbers above a 6dp green bar.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    val next = rank.next
                    if (next == null) {
                        Text("Top rank reached", style = KittyType.chip, color = KittyMono.White, modifier = Modifier.weight(1f))
                    } else {
                        Text(grouped(rank.into), style = KittyType.chip.copy(fontWeight = FontWeight.Bold), color = KittyMono.White)
                        Text(
                            " / ${grouped(rank.endXp - rank.startXp)} XP",
                            style = KittyType.chip,
                            color = KittyMono.Ash,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${grouped((rank.endXp - level.xp).coerceAtLeast(0))} to ${next.name}",
                            style = KittyType.chip,
                            color = KittyMono.Silver,
                            maxLines = 1,
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyMono.Graphite),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(rank.fraction.coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(KittyGreen),
                    )
                }
                Text(
                    if (level.maxed) {
                        "Level ${level.level} · top level"
                    } else {
                        "Level ${level.level} · ${grouped((level.nextLevelXp - level.xp).coerceAtLeast(0))} XP to level ${level.level + 1}"
                    },
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Every badge: earned ones lit, the rest dimmed, with the closest goals first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgesCard(level: LevelDto) {
    val held = level.badges.associateBy { it.id }
    val upcoming = nextBadgeGoals(level)
    LevelCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("BADGES · ${held.size}/${LevelRules.badges.size}", style = KittyType.label, color = KittyMono.Ash)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LevelRules.badges.forEach { b ->
                    BadgeTile(b.name, b.about, badgeIcon(b.id), earned = held.containsKey(b.id), fresh = held[b.id]?.earnedAt?.let(::earnedToday) == true)
                }
            }
            if (upcoming.isNotEmpty()) {
                Text("NEXT BADGES", style = KittyType.label, color = KittyMono.Ash)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    upcoming.forEach { goal -> BadgeGoalRow(goal) }
                }
            }
        }
    }
}

/** True when an RFC 3339 timestamp is within the last day: the "fresh" accent. */
private fun earnedToday(iso: String): Boolean = runCatching {
    java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli() > System.currentTimeMillis() - 24L * 60 * 60 * 1000
}.getOrDefault(false)

/** One row of the rank ladder: emblem, name, tagline and the levels it covers. */
@Composable
private fun RankRow(title: LevelRules.Title, reached: Boolean, current: Boolean) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = "${title.name}, ${LevelRules.roleSpan(title)}. " +
                    if (current) "Current rank" else if (reached) "Reached" else "Not yet"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(shape)
                .background(if (current) KittyMono.Graphite else Color.Transparent)
                .border(1.dp, if (current) KittyMono.White else KittyMono.Line, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                roleIcon(title.icon),
                contentDescription = null,
                tint = if (reached) KittyMono.White else KittyMono.Ash,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title.name,
                style = KittyType.button,
                color = if (reached) KittyMono.White else KittyMono.Ash,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (title.tagline.isNotBlank()) {
                Text(
                    title.tagline,
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            LevelRules.roleSpan(title),
            style = KittyType.meta,
            color = if (current) KittyMono.White else KittyMono.Silver,
            maxLines = 1,
        )
    }
}

/**
 * Profile level surface: rank and progress to the next rank, the counters,
 * the badges, what earns XP and the whole ladder — all in the v3 grammar
 * (12dp cards on a #292929 edge, the app's type scale, 48dp touch targets).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileLevelCard(
    level: LevelDto?,
    modifier: Modifier = Modifier,
    onLeaderboard: (() -> Unit)? = null,
    /** Short value on the leaderboard row, e.g. "#14". */
    rankLabel: String? = null,
    /** Loads your recent XP when the history row is opened. */
    loadXpHistory: (suspend () -> List<XpHistoryDto>)? = null,
) {
    val context = LocalContext.current
    var showRules by rememberSaveable { mutableStateOf(true) }
    var showLadder by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<XpHistoryDto>?>(null) }
    var historyFailed by remember { mutableStateOf(false) }
    LaunchedEffect(showHistory) {
        val load = loadXpHistory
        if (showHistory && history == null && load != null) {
            historyFailed = false
            val got = runCatching { load() }.getOrNull()
            historyFailed = got == null
            if (got != null) {
                history = got
            }
        }
    }
    Column(modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (level == null) {
            LevelCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LEVEL", style = KittyType.label, color = KittyMono.Ash, modifier = Modifier.sectionHeading())
                    Text(
                        "Finish episodes, keep a daily streak, complete series, rate and comment to level up. Your level syncs with your AniFuse account.",
                        style = KittyType.bodySmall,
                        color = KittyMono.Silver,
                    )
                }
            }
        } else {
            RankCard(level)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LevelTile("${level.streakDays}", "day streak")
                LevelTile("+${level.todayXp}", "XP today")
                LevelTile(grouped(level.episodes.toLong()), "episodes")
                LevelTile("${level.completed}", "series")
            }
            BadgesCard(level)
        }
        // What earns XP — open by default, because it is the answer to "why am I stuck".
        LevelCard {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                ExpandRow(if (showRules) "Hide how XP works" else "How XP works", showRules) { showRules = !showRules }
                if (showRules) {
                    Column(
                        Modifier.padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LevelRules.earnLines.forEach { (what, xp) ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(what, style = KittyType.bodySmall, color = KittyMono.White, modifier = Modifier.weight(1f))
                                Text(xp, style = KittyType.bodySmall, color = KittyMono.Silver, maxLines = 1)
                            }
                        }
                        Text(
                            "An episode counts once, when most of it really played. Up to ${LevelRules.MAX_EPISODES_PER_DAY} episodes, " +
                                "${LevelRules.MAX_RATINGS_PER_DAY} ratings and ${LevelRules.MAX_COMMENTS_PER_DAY} comments earn XP per day. " +
                                "Days follow UTC. XP is checked and stored by the AniFuse account server; it works offline and syncs later.",
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                        )
                    }
                }
            }
        }
        if (level != null) {
            LevelCard {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    ExpandRow(if (showLadder) "Hide ranks" else "All ranks", showLadder) { showLadder = !showLadder }
                    if (showLadder) {
                        Column(Modifier.padding(bottom = 8.dp)) {
                            LevelRules.titles.forEach { t ->
                                RankRow(t, reached = level.level >= t.minLevel, current = t.id == level.role.id)
                            }
                        }
                    }
                }
            }
        }
        // Entry rows: the same plain rows as Settings.
        Column {
            if (onLeaderboard != null) {
                SettingsHubRow(
                    icon = Icons.Rounded.EmojiEvents,
                    title = "Leaderboard",
                    detail = "Weekly and all-time XP ranks",
                    onClick = onLeaderboard,
                    plain = true,
                    value = rankLabel,
                )
            }
            if (level != null) {
                if (onLeaderboard != null) MonoHairline()
                SettingsHubRow(
                    icon = Icons.Rounded.Share,
                    title = "Share level",
                    detail = "Send your level and badges",
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, levelShareText(level))
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share level")) }
                    },
                    plain = true,
                )
            }
        }
        if (level != null && loadXpHistory != null) {
            LevelCard {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    ExpandRow(if (showHistory) "Hide recent XP" else "Recent XP", showHistory) { showHistory = !showHistory }
                    if (showHistory) {
                        val rows = history
                        Column(Modifier.padding(bottom = 12.dp)) {
                            when {
                                rows == null && historyFailed -> Text("Recent XP could not be loaded.", style = KittyType.meta, color = KittyMono.Silver)
                                rows == null -> Text("Loading…", style = KittyType.meta, color = KittyMono.Silver)
                                rows.isEmpty() -> Text("No XP yet. Finish an episode to start.", style = KittyType.meta, color = KittyMono.Silver)
                                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rows.take(20).forEach { e -> XpHistoryLine(e) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun XpHistoryLine(e: XpHistoryDto) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(xpKindLabel(e), style = KittyType.chip, color = KittyMono.White, modifier = Modifier.weight(1f), maxLines = 1)
        Text(shortAge(e.at), style = KittyType.meta, color = KittyMono.Ash, modifier = Modifier.padding(horizontal = 8.dp))
        Text(
            (if (e.xp > 0) "+" else "") + e.xp + " XP",
            style = KittyType.chip.copy(fontWeight = FontWeight.Bold),
            color = if (e.xp > 0) KittyGreen else KittyMono.Silver,
        )
    }
}

/** A 48dp disclosure row; the whole row is the touch target. */
@Composable
private fun ExpandRow(label: String, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .spacePress(onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = KittyType.chip, color = KittyMono.White, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = KittyMono.Silver)
    }
}

/**
 * One badge: a 48dp tile with its glyph and the name under it. Earned badges
 * are white, the rest dimmed; a badge earned today gets the green edge, the
 * one accent this surface is allowed.
 */
@Composable
private fun BadgeTile(name: String, about: String, icon: ImageVector, earned: Boolean, fresh: Boolean) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Column(
        Modifier
            .width(64.dp)
            .semantics { contentDescription = "$name: $about. " + if (earned) "Earned" else "Not yet" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(shape)
                .background(if (earned) KittyMono.Graphite else Color.Transparent)
                .border(
                    1.dp,
                    when {
                        fresh -> KittyGreen
                        earned -> KittyMono.White
                        else -> KittyMono.Line
                    },
                    shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (earned) KittyMono.White else KittyMono.Ash, modifier = Modifier.size(22.dp))
        }
        Text(
            name,
            style = KittyType.meta,
            color = if (earned) KittyMono.Silver else KittyMono.Ash,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** A badge not held yet, with how far the counters are from earning it. */
@Composable
private fun BadgeGoalRow(goal: BadgeGoal) {
    val b = goal.badge
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "${b.name}: ${b.about}. ${goal.have} of ${goal.need}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(badgeIcon(b.id), null, tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.name, style = KittyType.chip, color = KittyMono.White, modifier = Modifier.weight(1f), maxLines = 1)
                Text("${grouped(goal.have)} / ${grouped(goal.need)}", style = KittyType.meta, color = KittyMono.Silver, maxLines = 1)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(KittyMono.Line),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(goal.fraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(KittyGreen),
                )
            }
        }
    }
}

/**
 * Level-ups and new badges, drawn over everything: a black scrim, the ring
 * filling once, the new rank in its colour. With reduced motion it simply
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
                RolePill(
                    role.icon,
                    LevelRules.levelColor(m.level),
                    role.name,
                    big = true,
                    glow = LevelRules.glowTier(m.level),
                    rich = true,
                )
                if (m.level == role.minLevel && m.level > 1) {
                    Text("New rank unlocked", style = KittyType.meta.copy(fontSize = 13.sp), color = KittyMono.White)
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
    val level by AccountLevels.level.collectAsStateWithLifecycle()
    return level
}
