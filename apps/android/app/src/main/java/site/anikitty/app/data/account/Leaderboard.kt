// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import org.json.JSONObject

/** One row of `/v1/levels/leaderboard`: public fields only. */
data class LeaderRowDto(
    val rank: Int,
    val username: String,
    val avatarUrl: String,
    val level: Int,
    val xp: Long,
    val staffRole: String?,
)

data class LeaderboardDto(
    val period: String,
    val users: List<LeaderRowDto>,
    /** Own place when signed in; rank 0 = no XP for the period. */
    val myRank: Int?,
    val myXp: Long?,
)

internal fun parseLeaderboard(json: JSONObject): LeaderboardDto {
    val arr = json.optJSONArray("users")
    val users = buildList {
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("username")
                if (name.isBlank()) continue
                add(
                    LeaderRowDto(
                        rank = o.optInt("rank", i + 1),
                        username = name,
                        avatarUrl = o.optString("avatar_url"),
                        level = o.optInt("level", 1).coerceIn(1, LevelRules.MAX_LEVEL),
                        xp = o.optLong("xp"),
                        staffRole = o.optStringOrNull("staff_role")?.takeIf { LevelRules.staffFor(it) != null },
                    ),
                )
            }
        }
    }
    val me = json.optJSONObject("me")
    return LeaderboardDto(
        period = json.optString("period").ifBlank { "all" },
        users = users,
        myRank = me?.optInt("rank"),
        myXp = me?.optLong("xp"),
    )
}

/**
 * Progress toward a badge from the level counters: (have, need), or null
 * when the app cannot tell (e.g. the one-day marathon).
 */
internal fun badgeProgress(id: String, l: LevelDto): Pair<Long, Long>? {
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
internal fun nextBadges(l: LevelDto, n: Int = 3): List<Triple<LevelRules.Badge, Long, Long>> {
    val held = l.badges.map { it.id }.toSet()
    return LevelRules.badges
        .filter { it.id !in held }
        .mapNotNull { b -> badgeProgress(b.id, l)?.let { (have, need) -> Triple(b, have, need) } }
        .filter { it.second < it.third }
        .sortedByDescending { it.second.toDouble() / it.third }
        .take(n)
}

/** Plain text for sharing someone's card (no links, nothing private). */
internal fun profileShareText(username: String, level: Int, staffRole: String?): String {
    val role = LevelRules.titleFor(level.coerceAtLeast(1)).first.name
    val staff = LevelRules.staffFor(staffRole)?.name
    return buildString {
        append("@").append(username).append(" on AniFuse · Level ").append(level.coerceAtLeast(1)).append(" ").append(role)
        if (staff != null) append(" · ").append(staff)
    }
}

/** Plain text for sharing your own level. */
internal fun levelShareText(l: LevelDto): String = buildString {
    append("I'm level ").append(l.level).append(" ").append(l.title.ifBlank { l.role.name }).append(" on AniFuse")
    append(" · ").append(l.episodes).append(" episodes")
    if (l.bestStreak > 1) append(" · best streak ").append(l.bestStreak).append(" days")
    append(" · ").append(l.badges.size).append("/").append(LevelRules.badges.size).append(" badges")
}

/**
 * XP you still need to pass the person one place above you, when they are
 * in the loaded list. Null at #1, off the board, or when they are not loaded.
 */
internal fun xpToPass(board: LeaderboardDto): Long? {
    val rank = board.myRank ?: return null
    val mine = board.myXp ?: return null
    if (rank <= 1) return null
    val above = board.users.firstOrNull { it.rank == rank - 1 } ?: return null
    return (above.xp - mine + 1).coerceAtLeast(1)
}
