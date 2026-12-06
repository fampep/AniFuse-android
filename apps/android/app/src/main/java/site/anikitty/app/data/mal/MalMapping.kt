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
internal data class MalListEntry(val malId: Int, val title: String, val status: String?, val watched: Int, val score: Int)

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
): MalImportChange? {
    val malStatus = MalMapping.fromMalStatus(mal.status)
    val episodes = maxOf(localEpisodes, mal.watched)
    val status = when {
        localStatus.isNullOrBlank() -> malStatus
        mal.watched > localEpisodes && malStatus != null -> malStatus
        else -> localStatus
    }
    val score = if ((localScore ?: 0) == 0 && mal.score > 0) MalMapping.fromMalScore(mal.score) else localScore
    if (episodes == localEpisodes && status == localStatus && score == localScore) return null
    return MalImportChange(episodes, status, score)
}
