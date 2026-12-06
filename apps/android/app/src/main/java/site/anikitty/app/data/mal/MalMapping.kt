// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

/** List status and score mapping between AniList (the app's model) and MyAnimeList. Pure. */
internal object MalMapping {
    /** AniList MediaListStatus -> MAL `status`. Unknown values map to null (left unchanged). */
    fun toMalStatus(aniList: String?): String? = when (aniList?.trim()?.uppercase()) {
        "CURRENT", "REPEATING" -> "watching"
        "COMPLETED" -> "completed"
        "PAUSED" -> "on_hold"
        "DROPPED" -> "dropped"
        "PLANNING" -> "plan_to_watch"
        else -> null
    }

    fun fromMalStatus(mal: String?): String? = when (mal?.trim()?.lowercase()) {
        "watching" -> "CURRENT"
        "completed" -> "COMPLETED"
        "on_hold" -> "PAUSED"
        "dropped" -> "DROPPED"
        "plan_to_watch" -> "PLANNING"
        else -> null
    }

    /** App score (0-100, AniList POINT_100) -> MAL 0-10. 0 stays "no score". */
    fun toMalScore(score100: Int): Int {
        val s = score100.coerceIn(0, 100)
        if (s == 0) return 0
        return ((s + 5) / 10).coerceIn(1, 10)
    }

    fun fromMalScore(score10: Int): Int = score10.coerceIn(0, 10) * 10

    /** Status implied by an episode mark: the last episode completes the show. */
    fun statusForProgress(episodes: Int, total: Int?): String =
        if (total != null && total > 0 && episodes >= total) "completed" else "watching"
}

/** One row of the person's MAL list. */
internal data class MalListEntry(
    val malId: Int,
    val title: String,
    val status: String?,
    val watched: Int,
    val score: Int,
    /** `list_status.updated_at` in epoch ms; 0 when MAL did not send it. */
    val updatedAtMs: Long = 0L,
)

/**
 * Conservative import decision for one title: MAL wins only where it is ahead.
 * Never removes anything and never lowers progress. Null when nothing changes.
 */
internal data class MalImportChange(val episodes: Int, val status: String?, val score: Int?)

internal fun malImportChange(
    localEpisodes: Int,
    localStatus: String?,
    localScore: Int?,
    mal: MalListEntry,
): MalImportChange? = malMergeChange(localEpisodes, localStatus, localScore, Long.MAX_VALUE, mal)

/**
 * Two-way merge rule for one title when MAL is pulled:
 *  - progress: the higher episode count wins, never lowered;
 *  - status and score: the side edited last (`updated_at`) wins, and MAL also
 *    wins status when it is ahead on progress;
 *  - nothing is cleared: a blank MAL score or status never wipes a local one.
 * [localUpdatedAtMs] is when the local row last changed. Null when nothing changes.
 */
internal fun malMergeChange(
    localEpisodes: Int,
    localStatus: String?,
    localScore: Int?,
    localUpdatedAtMs: Long,
    mal: MalListEntry,
): MalImportChange? {
    val malStatus = MalMapping.fromMalStatus(mal.status)
    val malNewer = mal.updatedAtMs > 0 && mal.updatedAtMs > localUpdatedAtMs
    val episodes = maxOf(localEpisodes, mal.watched)
    val status = when {
        malStatus == null -> localStatus
        localStatus.isNullOrBlank() -> malStatus
        malNewer -> malStatus
        mal.watched > localEpisodes -> malStatus
        else -> localStatus
    }
    val malScore = MalMapping.fromMalScore(mal.score)
    val score = when {
        mal.score <= 0 -> localScore
        (localScore ?: 0) == 0 -> malScore
        malNewer -> malScore
        else -> localScore
    }
    if (episodes == localEpisodes && status == localStatus && score == localScore) return null
    return MalImportChange(episodes, status, score)
}

/** MAL `updated_at` ("2017-11-11T19:51:22+00:00") to epoch ms; 0 when unreadable. */
internal fun parseMalTime(raw: String?): Long {
    if (raw.isNullOrBlank() || raw == "null") return 0L
    return runCatching { java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        .recoverCatching { java.time.Instant.parse(raw).toEpochMilli() }
        .getOrDefault(0L)
}

/** How a pull from MyAnimeList treats the library on this phone. */
internal enum class MalSyncMode {
    /** Conservative: higher progress wins, newer edit wins status/score, nothing removed. */
    MERGE,

    /** MyAnimeList as-is: progress, status and score become exactly MAL's, even lower. */
    OVERWRITE,
    ;

    companion object {
        fun parse(raw: String?): MalSyncMode = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MERGE
    }
}

/** The local fields overwrite mode touches. */
internal data class MalLocalRow(
    val anilistId: Int,
    val malId: Int?,
    val episodes: Int,
    val listStatus: String?,
    val score: Int?,
)

/** What "Use MyAnimeList as-is" will do; nothing has been written yet. */
internal data class MalOverwritePlan(
    /** Existing rows to set exactly to MAL (anilistId to the MAL values). */
    val updates: List<Pair<Int, MalImportChange>>,
    /** How many of [updates] lower the local progress. */
    val lowered: Int,
    /** MAL entries with no local row yet (added like a merge pull). */
    val missing: List<MalListEntry>,
    /** On the AniFuse list but not on MAL; removed only after a confirm. */
    val localOnly: List<Int>,
)

/**
 * Overwrite rule, pure: every MAL entry wins outright (a MAL score of 0
 * clears the local score, an unknown MAL status keeps the local one). Local
 * list titles that MAL does not have are listed in [MalOverwritePlan.localOnly]
 * and never touched here; plain watch history (no list status) is ignored.
 */
internal fun malOverwritePlan(local: List<MalLocalRow>, mal: List<MalListEntry>): MalOverwritePlan {
    val byMal = local.filter { (it.malId ?: 0) > 0 }.associateBy { it.malId!! }
    val onMal = mal.map { it.malId }.toSet()
    val updates = ArrayList<Pair<Int, MalImportChange>>()
    val missing = ArrayList<MalListEntry>()
    var lowered = 0
    for (entry in mal) {
        val row = byMal[entry.malId]
        if (row == null) {
            if (MalMapping.fromMalStatus(entry.status) != null) missing += entry
            continue
        }
        val status = MalMapping.fromMalStatus(entry.status) ?: row.listStatus
        val score = entry.score.takeIf { it > 0 }?.let(MalMapping::fromMalScore)
        val episodes = entry.watched.coerceAtLeast(0)
        if (episodes == row.episodes && status == row.listStatus && score == (row.score?.takeIf { it > 0 })) continue
        if (episodes < row.episodes) lowered++
        updates += row.anilistId to MalImportChange(episodes, status, score)
    }
    val localOnly = local
        .filter { !it.listStatus.isNullOrBlank() && ((it.malId ?: 0) <= 0 || it.malId !in onMal) }
        .map { it.anilistId }
    return MalOverwritePlan(updates, lowered, missing, localOnly)
}
