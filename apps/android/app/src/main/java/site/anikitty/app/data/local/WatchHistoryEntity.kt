// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** On-device watch history — optionally mirrored from / to AniList. */
@Immutable
@Entity(
    tableName = "watch_history",
    indices = [
        Index(value = ["updatedAtEpochMs"]),
        Index(value = ["listStatus"]),
    ],
)
data class WatchHistoryEntity(
    @PrimaryKey val anilistId: Int,
    val title: String,
    val coverImageUrl: String?,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtEpochMs: Long,
    /** AniList MediaListStatus when synced (CURRENT, COMPLETED, …). */
    val listStatus: String? = null,
    val malId: Int? = null,
    /** AniList user score 0–100 when set locally or synced; null = never scored. */
    val listScore: Int? = null,
    // Cached catalog facts so Library, Stats and the title page can render
    // offline without refetching each show.
    val totalEpisodes: Int? = null,
    val format: String? = null,
    val bannerImageUrl: String? = null,
    val averageScore: Int? = null,
    /** Pipe-separated genres, e.g. "Action|Drama". */
    val genres: String? = null,
    val studio: String? = null,
    val durationMinutes: Int? = null,
    val completedAtEpochMs: Long? = null,
    // AniList MediaList fields the tracker apps agree are worth keeping:
    // rewatches, priority, notes, privacy and custom lists.
    val repeatCount: Int? = null,
    val priority: Int? = null,
    val isPrivate: Boolean? = null,
    val notes: String? = null,
    val hiddenFromStatusLists: Boolean? = null,
    /** JSON map of custom list name → boolean. */
    val customLists: String? = null,
    /** JSON map of advanced score name → value. */
    val advancedScores: String? = null,
    val startedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long? = null,
) {
    /**
     * Episodes actually finished. Opening a title from the catalog seeds episode 1
     * with no playback and no list status; that is not progress. Mid-watch on
     * episode E counts E−1. At rest the field is AniList progress (or the local
     * next-frontier after mark — both share this number).
     */
    fun episodesFinished(): Int {
        val openedOnly = listStatus.isNullOrBlank() &&
            positionMs == 0L &&
            durationMs == 0L &&
            episode <= 1
        if (openedOnly) return 0
        // Live scrub on this episode — the current one is not finished yet.
        if (positionMs > 2_000L) return (episode - 1).coerceAtLeast(0)
        return episode.coerceAtLeast(0)
    }
}
