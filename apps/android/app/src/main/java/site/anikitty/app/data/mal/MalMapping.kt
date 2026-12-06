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
