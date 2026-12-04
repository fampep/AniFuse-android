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
    const val MAX_LEVEL = 100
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

    /** XP from level [level] to the next one. */
    fun xpToNext(level: Int): Long = 120L + 30L * (level.coerceAtLeast(1) - 1)

    /** Total XP at which [level] starts. */
    fun xpForLevel(level: Int): Long {
        val n = (level.coerceIn(1, MAX_LEVEL) - 1).toLong()
        return 120L * n + 30L * n * (n - 1) / 2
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
     * A level role: one tier every 10 levels with its own icon key and colour
     * (the one place colour is allowed outside art). Mirrors the server list.
     */
    data class Title(val minLevel: Int, val name: String, val id: String, val icon: String, val color: Long)

    val titles = listOf(
        Title(1, "Newcomer", "newcomer", "sprout", 0xFFB4B4BE),
        Title(10, "Wanderer", "wanderer", "compass", 0xFF7DD3FC),
        Title(20, "Adept", "adept", "bolt", 0xFF5EEAD4),
        Title(30, "Vanguard", "vanguard", "shield", 0xFF86EFAC),
        Title(40, "Ace", "ace", "star", 0xFFFDE047),
        Title(50, "Elite", "elite", "flame", 0xFFFDBA74),
        Title(60, "Master", "master", "crown", 0xFFFB7185),
        Title(70, "Grandmaster", "grandmaster", "diamond", 0xFFF472B6),
        Title(80, "Mythic", "mythic", "moon", 0xFFC084FC),
        Title(90, "Celestial", "celestial", "sparkle", 0xFFA5B4FC),
        Title(100, "Eternal", "eternal", "infinity", 0xFFFFD166),
    )

    fun titleFor(level: Int): Pair<Title, Title?> {
        val i = titles.indexOfLast { it.minLevel <= level }.coerceAtLeast(0)
        return titles[i] to titles.getOrNull(i + 1)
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
        Badge("level_10", "Double digits", "Reach level 10"),
        Badge("level_25", "Quarter way", "Reach level 25"),
        Badge("level_50", "Halfway", "Reach level 50"),
    )

    /** "How to earn" lines for the profile. */
    val earnLines = listOf(
        "Finish an episode" to "+$XP_EPISODE",
        "First episode of the day" to "+$XP_DAILY",
        "Each day of a streak" to "+$XP_STREAK_STEP more, up to +$XP_STREAK_MAX_BONUS",
        "Complete a series" to "+$XP_SERIES",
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
) {
    val role: LevelRules.Title get() = LevelRules.titleFor(level).first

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
    )
}

internal fun levelToJson(l: LevelDto): JSONObject = JSONObject()
    .put("xp", l.xp).put("level", l.level).put("title", l.title)
    .put("level_start_xp", l.levelStartXp).put("next_level_xp", l.nextLevelXp)
    .put("next_title", l.nextTitle ?: "").put("next_title_level", l.nextTitleLevel ?: 0)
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
