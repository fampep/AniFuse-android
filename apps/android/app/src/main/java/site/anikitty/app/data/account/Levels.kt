// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

/**
 * Levels are decided by the account server; this file mirrors its curve,
 * titles and badge list so the profile can draw offline and explain how XP
 * is earned. The numbers here never award anything.
 */
object LevelRules {
    const val MAX_LEVEL = 1000
    const val XP_EPISODE = 50
    const val XP_DAILY = 20
    const val XP_STREAK_STEP = 5
    const val XP_STREAK_MAX_BONUS = 50
    const val XP_SERIES = 200
    const val XP_SINGLE = 100
    const val XP_RATING = 10
    const val XP_COMMENT = 5
    const val MAX_EPISODES_PER_DAY = 40
    const val MAX_RATINGS_PER_DAY = 15
    const val MAX_COMMENTS_PER_DAY = 10

    /**
     * Bumped with the server's `LevelCurve` when the curve changes; a cached
     * level from an older curve is still fine to draw, it just refetches.
     */
    const val CURVE = 2

    // The curve is a ramp that flattens: a level costs 60 + 4·(level-1) XP up
    // to a ceiling of 500. Mirrors store.XPToNext / store.XPForLevel exactly.
    private const val STEP_BASE = 60L
    private const val STEP_GROW = 4L
    private const val STEP_MAX = 500L

    /** Levels that still follow the ramp (60 … 496 XP); 110. */
    private const val RAMP_STEPS = (STEP_MAX - STEP_BASE) / STEP_GROW

    /** XP from level [level] to the next one: 60, 64, 68, … 500, 500, 500. */
    fun xpToNext(level: Int): Long {
        val c = STEP_BASE + STEP_GROW * (level.coerceAtLeast(1) - 1)
        return if (c < STEP_MAX) c else STEP_MAX
    }

    /** Total XP at which [level] starts. */
    fun xpForLevel(level: Int): Long {
        val m = (level.coerceIn(1, MAX_LEVEL) - 1).toLong()
        if (m <= RAMP_STEPS) return STEP_BASE * m + STEP_GROW * m * (m - 1) / 2
        val ramp = STEP_BASE * RAMP_STEPS + STEP_GROW * RAMP_STEPS * (RAMP_STEPS - 1) / 2
        return ramp + STEP_MAX * (m - RAMP_STEPS)
    }

    fun levelForXp(xp: Long): Int {
        var lo = 1
        var hi = MAX_LEVEL
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (xpForLevel(mid) <= xp) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun streakBonus(days: Int): Int =
        if (days <= 1) XP_DAILY else XP_DAILY + minOf(XP_STREAK_STEP * (days - 1), XP_STREAK_MAX_BONUS)

    /**
     * A rank: a named rung of the ladder with a one-line tagline and its own
     * icon key; its colour is the level colour at its first level (role tags
     * are the one place colour is allowed outside art). Mirrors the server's
     * `LevelTitles`, taglines included.
     */
    data class Title(
        val minLevel: Int,
        val name: String,
        val id: String,
        val icon: String,
        val color: Long,
        val tagline: String = "",
    )

    val titles = listOf(
        Title(1, "Newcomer", "newcomer", "spark", levelColor(1), "First night in"),
        Title(5, "Viewer", "viewer", "eye", levelColor(5), "Found a routine"),
        Title(10, "Fan", "fan", "heart", levelColor(10), "Knows what it likes"),
        Title(25, "Regular", "regular", "calendar", levelColor(25), "Here most days"),
        Title(50, "Binger", "binger", "forward", levelColor(50), "One more episode"),
        Title(100, "Devotee", "devotee", "flame", levelColor(100), "Never misses a day"),
        Title(150, "Curator", "curator", "bookmark", levelColor(150), "Picks well, rates honestly"),
        Title(250, "Archivist", "archivist", "archive", levelColor(250), "Keeps the whole shelf"),
        Title(400, "Connoisseur", "connoisseur", "gem", levelColor(400), "Hard to impress"),
        Title(600, "Luminary", "luminary", "sun", levelColor(600), "Others watch what it watches"),
        Title(800, "Legend", "legend", "crown", levelColor(800), "The list is a mile long"),
        Title(1000, "Eternal", "eternal", "infinity", levelColor(1000), "Still watching"),
    )

    /** Badge hue for a level: one smooth sweep from sky blue (1) round the wheel to 1000. */
    fun levelHue(level: Int): Double {
        val l = level.coerceIn(1, MAX_LEVEL)
        return (200.0 + 345.0 * (l - 1) / (MAX_LEVEL - 1)) % 360.0
    }

    /** ARGB badge colour for a level (HSV s 0.62, v 1), same as the server's `LevelColor`. */
    fun levelColor(level: Int): Long = hsvToArgb(levelHue(level), 0.62, 1.0)

    internal fun hsvToArgb(h: Double, s: Double, v: Double): Long {
        val c = v * s
        val hp = h / 60.0
        val x = c * (1.0 - kotlin.math.abs(hp % 2.0 - 1.0))
        val (r, g, b) = when {
            hp < 1.0 -> Triple(c, x, 0.0)
            hp < 2.0 -> Triple(x, c, 0.0)
            hp < 3.0 -> Triple(0.0, c, x)
            hp < 4.0 -> Triple(0.0, x, c)
            hp < 5.0 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        val m = v - c
        // Half away from zero, like Go's math.Round.
        fun ch(f: Double): Long = kotlin.math.floor((f + m) * 255.0 + 0.5).toLong().coerceIn(0L, 255L)
        return (0xFFL shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** How elaborate a level's glow is, 0..5 (soft, strong, pulse, ring, sparkles, hue cycling). */
    fun glowTier(level: Int): Int = when {
        level >= 850 -> 5
        level >= 650 -> 4
        level >= 450 -> 3
        level >= 250 -> 2
        level >= 100 -> 1
        else -> 0
    }

    fun titleFor(level: Int): Pair<Title, Title?> {
        val i = titles.indexOfLast { it.minLevel <= level }.coerceAtLeast(0)
        return titles[i] to titles.getOrNull(i + 1)
    }

    /**
     * Where [xp] sits between the rank held at [level] and the next one:
     * the rank, the next rank (null at the top), the XP both start at, and
     * how far through that stretch the account is.
     */
    data class RankProgress(
        val current: Title,
        val next: Title?,
        val startXp: Long,
        val endXp: Long,
        val into: Long,
        val fraction: Float,
    )

    fun rankProgress(level: Int, xp: Long): RankProgress {
        val (cur, next) = titleFor(level)
        val start = xpForLevel(cur.minLevel)
        val end = next?.let { xpForLevel(it.minLevel) } ?: start
        val span = end - start
        val into = (xp - start).coerceAtLeast(0L)
        val fraction = if (span <= 0L) 1f else (into.toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return RankProgress(cur, next, start, end, into.coerceAtMost(span.coerceAtLeast(0L)), fraction)
    }

    /** Staff roles sit above every level role. */
    data class Staff(val id: String, val name: String, val icon: String, val color: Long, val rank: Int)

    val staffRoles = listOf(
        Staff("admin", "Admin", "admin", 0xFFFF4D6D, 2),
        Staff("moderator", "Moderator", "gavel", 0xFF38BDF8, 1),
    )

    fun staffFor(role: String?): Staff? = staffRoles.firstOrNull { it.id == role }

    fun staffRank(role: String?): Int = staffFor(role)?.rank ?: 0

    data class Badge(val id: String, val name: String, val about: String)

    /** Mirrors the server's `Badges`, in the same order. */
    val badges = listOf(
        Badge("first_episode", "First episode", "Finish your first episode"),
        Badge("episodes_100", "Century", "Finish 100 episodes"),
        Badge("episodes_500", "Five hundred", "Finish 500 episodes"),
        Badge("episodes_1000", "Thousand", "Finish 1,000 episodes"),
        Badge("marathon", "Marathon", "12 episodes in one day"),
        Badge("finisher", "Finisher", "Complete a series"),
        Badge("completionist", "Completionist", "Complete 10 series"),
        Badge("collector", "Collector", "Complete 50 series"),
        Badge("streak_7", "Week streak", "Watch 7 days in a row"),
        Badge("streak_30", "Month streak", "Watch 30 days in a row"),
        Badge("critic", "Critic", "Rate 25 titles"),
        Badge("voice", "Voice", "Post 25 comments"),
        Badge("level_10", "Fan", "Reach level 10"),
        Badge("level_25", "Regular", "Reach level 25"),
        Badge("level_50", "Binger", "Reach level 50"),
        Badge("level_100", "Devotee", "Reach level 100"),
        Badge("level_150", "Curator", "Reach level 150"),
        Badge("level_250", "Archivist", "Reach level 250"),
        Badge("level_400", "Connoisseur", "Reach level 400"),
        Badge("level_500", "Halfway", "Reach level 500"),
        Badge("level_600", "Luminary", "Reach level 600"),
        Badge("level_800", "Legend", "Reach level 800"),
        Badge("level_1000", "Eternal", "Reach level 1000"),
    )

    /** "How to earn" lines for the profile; same rows as the server's `EarnLines`. */
    val earnLines = listOf(
        "Finish an episode" to "+$XP_EPISODE",
        "First episode of the day" to "+$XP_DAILY",
        "Each day of a streak" to "+$XP_STREAK_STEP more, up to +$XP_STREAK_MAX_BONUS",
        "Complete a series" to "+$XP_SERIES",
        "Complete a movie or single" to "+$XP_SINGLE",
        "Rate a title" to "+$XP_RATING",
        "Post a comment" to "+$XP_COMMENT",
    )

    /** "Level 10–19" for a role row. */
    fun roleSpan(t: Title): String {
        val next = titles.getOrNull(titles.indexOf(t) + 1)
        return if (next == null) "Level ${t.minLevel}" else "Level ${t.minLevel}–${next.minLevel - 1}"
    }
}

data class EarnedBadgeDto(val id: String, val name: String, val about: String, val earnedAt: String)

/** `/v1/me/level`. */
data class LevelDto(
    val xp: Long,
    val level: Int,
    val title: String,
    val levelStartXp: Long,
    val nextLevelXp: Long,
    val nextTitle: String?,
    val nextTitleLevel: Int?,
    val episodes: Int,
    val completed: Int,
    val ratings: Int,
    val comments: Int,
    val streakDays: Int,
    val bestStreak: Int,
    val todayEpisodes: Int,
    val todayXp: Int,
    val badges: List<EarnedBadgeDto>,
    /** "admin", "moderator" or null — decided by the server for this account. */
    val staffRole: String? = null,
    /** XP at which the next rank starts; null when the server did not say. */
    val nextTitleXp: Long? = null,
) {
    val role: LevelRules.Title get() = LevelRules.titleFor(level).first

    /** Progress to the next rank, using the server's number when it sent one. */
    val rank: LevelRules.RankProgress
        get() {
            val local = LevelRules.rankProgress(level, xp)
            val end = nextTitleXp?.takeIf { it > local.startXp } ?: return local
            val span = end - local.startXp
            val into = (xp - local.startXp).coerceIn(0L, span)
            return local.copy(endXp = end, into = into, fraction = if (span <= 0L) 1f else into.toFloat() / span.toFloat())
        }

    /** 0..1 through the current level. */
    val progress: Float
        get() {
            val span = nextLevelXp - levelStartXp
            if (span <= 0L) return 1f
            return ((xp - levelStartXp).toFloat() / span).coerceIn(0f, 1f)
        }

    val xpIntoLevel: Long get() = (xp - levelStartXp).coerceAtLeast(0L)
    val xpForThisLevel: Long get() = max(0L, nextLevelXp - levelStartXp)
    val maxed: Boolean get() = level >= LevelRules.MAX_LEVEL
}

/** A badge not held yet, with how far the counters are from earning it. */
data class BadgeGoal(val badge: LevelRules.Badge, val have: Long, val need: Long) {
    val fraction: Float get() = if (need <= 0L) 0f else (have.toFloat() / need.toFloat()).coerceIn(0f, 1f)
}

/**
 * Progress toward a badge from the level counters: (have, need), or null
 * when the app cannot tell (e.g. the one-day marathon).
 */
internal fun badgeGoal(id: String, l: LevelDto): Pair<Long, Long>? {
    fun p(have: Number, need: Long) = have.toLong().coerceAtMost(need) to need
    return when (id) {
        "first_episode" -> p(l.episodes, 1)
        "episodes_100" -> p(l.episodes, 100)
        "episodes_500" -> p(l.episodes, 500)
        "episodes_1000" -> p(l.episodes, 1000)
        "finisher" -> p(l.completed, 1)
        "completionist" -> p(l.completed, 10)
        "collector" -> p(l.completed, 50)
        "streak_7" -> p(maxOf(l.bestStreak, l.streakDays), 7)
        "streak_30" -> p(maxOf(l.bestStreak, l.streakDays), 30)
        "critic" -> p(l.ratings, 25)
        "voice" -> p(l.comments, 25)
        else -> id.removePrefix("level_").takeIf { id.startsWith("level_") }?.toLongOrNull()?.let { p(l.level, it) }
    }
}

/** Up to [n] badges not held yet, closest first. */
internal fun nextBadgeGoals(l: LevelDto, n: Int = 3): List<BadgeGoal> {
    val held = l.badges.map { it.id }.toSet()
    return LevelRules.badges
        .filter { it.id !in held }
        .mapNotNull { b -> badgeGoal(b.id, l)?.let { (have, need) -> BadgeGoal(b, have, need) } }
        .filter { it.have < it.need }
        .sortedByDescending { it.fraction }
        .take(n)
}

data class XpResultDto(val clientId: String, val status: String, val xp: Int, val reason: String)

data class XpSyncDto(
    val results: List<XpResultDto>,
    val gainedXp: Int,
    val previousLevel: Int,
    val leveledUp: Boolean,
    val newBadges: List<EarnedBadgeDto>,
    val level: LevelDto,
)

data class PublicLevelDto(val level: Int, val title: String, val badges: Int, val staffRole: String? = null)

private fun parseBadges(arr: JSONArray?): List<EarnedBadgeDto> = buildList {
    if (arr == null) return@buildList
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id")
        if (id.isBlank()) continue
        add(EarnedBadgeDto(id, o.optString("name").ifBlank { id }, o.optString("about"), o.optString("earned_at")))
    }
}

internal fun parseLevel(o: JSONObject): LevelDto {
    val xp = o.optLong("xp").coerceAtLeast(0L)
    val level = o.optInt("level", LevelRules.levelForXp(xp)).coerceIn(1, LevelRules.MAX_LEVEL)
    return LevelDto(
        xp = xp,
        level = level,
        title = o.optString("title").ifBlank { LevelRules.titleFor(level).first.name },
        levelStartXp = if (o.has("level_start_xp")) o.optLong("level_start_xp") else LevelRules.xpForLevel(level),
        nextLevelXp = if (o.has("next_level_xp")) o.optLong("next_level_xp") else LevelRules.xpForLevel(level + 1),
        nextTitle = o.optStringOrNull("next_title"),
        nextTitleLevel = o.optInt("next_title_level", 0).takeIf { it > 0 },
        episodes = o.optInt("episodes"),
        completed = o.optInt("completed"),
        ratings = o.optInt("ratings"),
        comments = o.optInt("comments"),
        streakDays = o.optInt("streak_days"),
        bestStreak = o.optInt("best_streak"),
        todayEpisodes = o.optInt("today_episodes"),
        todayXp = o.optInt("today_xp"),
        badges = parseBadges(o.optJSONArray("badges")),
        staffRole = o.optStringOrNull("staff_role")?.takeIf { LevelRules.staffFor(it) != null },
        nextTitleXp = if (o.has("next_title_xp") && !o.isNull("next_title_xp")) o.optLong("next_title_xp") else null,
    )
}

internal fun levelToJson(l: LevelDto): JSONObject = JSONObject()
    .put("xp", l.xp).put("level", l.level).put("title", l.title)
    .put("level_start_xp", l.levelStartXp).put("next_level_xp", l.nextLevelXp)
    .put("next_title", l.nextTitle ?: "").put("next_title_level", l.nextTitleLevel ?: 0)
    .put("next_title_xp", l.nextTitleXp ?: JSONObject.NULL)
    .put("episodes", l.episodes).put("completed", l.completed).put("ratings", l.ratings)
    .put("comments", l.comments).put("streak_days", l.streakDays).put("best_streak", l.bestStreak)
    .put("today_episodes", l.todayEpisodes).put("today_xp", l.todayXp)
    .put("staff_role", l.staffRole ?: "")
    .put(
        "badges",
        JSONArray().also { arr ->
            l.badges.forEach {
                arr.put(JSONObject().put("id", it.id).put("name", it.name).put("about", it.about).put("earned_at", it.earnedAt))
            }
        },
    )

internal fun parseXpSync(o: JSONObject): XpSyncDto {
    val results = buildList {
        val arr = o.optJSONArray("results") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            add(XpResultDto(r.optString("client_id"), r.optString("status"), r.optInt("xp"), r.optString("reason")))
        }
    }
    val level = parseLevel(o.optJSONObject("level") ?: JSONObject())
    return XpSyncDto(
        results = results,
        gainedXp = o.optInt("gained_xp"),
        previousLevel = o.optInt("previous_level", level.level),
        leveledUp = o.optBoolean("leveled_up"),
        newBadges = parseBadges(o.optJSONArray("new_badges")),
        level = level,
    )
}

internal fun parsePublicLevel(o: JSONObject): PublicLevelDto {
    val l = o.optJSONObject("level") ?: o
    val level = l.optInt("level", 1).coerceIn(1, LevelRules.MAX_LEVEL)
    return PublicLevelDto(
        level,
        l.optString("title").ifBlank { LevelRules.titleFor(level).first.name },
        l.optInt("badges"),
        l.optStringOrNull("staff_role")?.takeIf { LevelRules.staffFor(it) != null },
    )
}

/**
 * Counts seconds of real playback for one episode: forward steps that match
 * the wall clock (up to 2× speed plus slack). Seeks and scrubs add nothing,
 * so dragging to the credits is not "watching".
 */
class WatchMeter {
    private var lastPos = -1L
    private var lastWall = 0L
    var watchedMs: Long = 0L
        private set

    fun sample(positionMs: Long, wallMs: Long) {
        if (lastPos >= 0L) {
            val step = positionMs - lastPos
            val wall = (wallMs - lastWall).coerceAtLeast(0L)
            if (step in 1..(wall * 2 + 3_000L)) watchedMs += step
        }
        lastPos = positionMs
        lastWall = wallMs
    }
}
