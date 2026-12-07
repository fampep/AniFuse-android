// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import site.anikitty.app.data.anilist.AnimeSummary
import java.time.LocalDate
import java.time.ZoneId

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT COUNT(*) FROM watch_history")
    suspend fun count(): Int

    @Query("SELECT * FROM watch_history WHERE anilistId = :anilistId LIMIT 1")
    suspend fun get(anilistId: Int): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history")
    suspend fun getAll(): List<WatchHistoryEntity>

    @Query("SELECT * FROM watch_history WHERE anilistId IN (:ids)")
    suspend fun getByIds(ids: List<Int>): List<WatchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<WatchHistoryEntity>)

    @Query("DELETE FROM watch_history WHERE anilistId = :anilistId")
    suspend fun delete(anilistId: Int)

    @Query("DELETE FROM watch_history")
    suspend fun clear()

    // ---- Watch-history reset: the library, the event ledger and the stats it feeds ----

    @Query("DELETE FROM watch_history WHERE updatedAtEpochMs <= :ms")
    suspend fun deleteUpdatedUpTo(ms: Long)

    @Query("DELETE FROM watch_event")
    suspend fun clearEvents()

    @Query("DELETE FROM watch_event WHERE watchedAtEpochMs <= :ms")
    suspend fun deleteEventsUpTo(ms: Long)

    @Query("DELETE FROM watch_daily")
    suspend fun clearDaily()

    @Query("DELETE FROM watch_daily WHERE dayStartMs <= :ms")
    suspend fun deleteDailyUpTo(ms: Long)

    @Query("DELETE FROM genre_affinity")
    suspend fun clearGenres()

    // ---- Fast aggregates for Stats (no need to load every row) ----
    @Query("SELECT COALESCE(SUM(episode), 0) FROM watch_history")
    suspend fun totalEpisodes(): Int

    @Query(
        """SELECT COALESCE(SUM(
            episode * CASE
                WHEN durationMs > 0 THEN durationMs
                ELSE COALESCE(durationMinutes, 0) * 60000
            END
        ), 0) FROM watch_history""",
    )
    suspend fun totalMillis(): Long

    @Query(
        "SELECT COUNT(*) FROM watch_history " +
            "WHERE listStatus IN ('CURRENT', 'REPEATING') OR listStatus IS NULL",
    )
    suspend fun watchingCount(): Int

    @Query("SELECT COUNT(*) FROM watch_history WHERE listStatus = 'COMPLETED'")
    suspend fun completedCount(): Int

    @Query("SELECT COUNT(*) FROM watch_history WHERE listStatus = 'PLANNING'")
    suspend fun plannedCount(): Int

    // ---- Append-only episode ledger ----
    @Insert
    suspend fun insertEvent(event: WatchEventEntity)

    @Query("SELECT * FROM watch_event ORDER BY watchedAtEpochMs DESC LIMIT :limit")
    suspend fun recentEvents(limit: Int): List<WatchEventEntity>

    @Query("SELECT * FROM watch_event WHERE watchedAtEpochMs >= :fromMs AND watchedAtEpochMs < :toMs ORDER BY watchedAtEpochMs")
    suspend fun eventsBetween(fromMs: Long, toMs: Long): List<WatchEventEntity>

    @Query("SELECT COUNT(*) FROM watch_event")
    suspend fun eventCount(): Int

    // ---- Daily rollup + genre affinity ----
    @Query(
        "INSERT INTO watch_daily(dayStartMs, episodes, minutes) " +
            "VALUES(:day, :addedEpisodes, :addedMinutes) " +
            "ON CONFLICT(dayStartMs) DO UPDATE SET " +
            "episodes = episodes + :addedEpisodes, " +
            "minutes = minutes + :addedMinutes",
    )
    suspend fun bumpDaily(day: Long, addedEpisodes: Int, addedMinutes: Int)

    @Query("SELECT * FROM watch_daily WHERE dayStartMs >= :fromMs ORDER BY dayStartMs")
    suspend fun dailySince(fromMs: Long): List<WatchDailyEntity>

    @Query(
        "INSERT INTO genre_affinity(genre, episodes, minutes, updatedAtMs) " +
            "VALUES(:genre, :addedEpisodes, :addedMinutes, :updatedAt) " +
            "ON CONFLICT(genre) DO UPDATE SET " +
            "episodes = episodes + :addedEpisodes, " +
            "minutes = minutes + :addedMinutes, " +
            "updatedAtMs = :updatedAt",
    )
    suspend fun bumpGenre(
        genre: String,
        addedEpisodes: Int,
        addedMinutes: Int,
        updatedAt: Long,
    )

    @Query("SELECT * FROM genre_affinity ORDER BY episodes DESC LIMIT :limit")
    suspend fun topGenres(limit: Int): List<GenreAffinityEntity>
}

/**
 * Mark [number] watched and point the series at the following episode.
 *
 * Returns the completed episode count just stored, or null when this toggle
 * did not move the frontier. AniList must use that count. Reading the row
 * again can see a playhead save that landed in between and would send the
 * wrong episode.
 */
suspend fun WatchHistoryDao.markEpisode(anime: AnimeSummary, number: Int): Int? {
    val existing = get(anime.id)
    val frontier = existing?.episode ?: 0
    val finishedThrough = (frontier - 1).coerceAtLeast(0)
    val already = existing != null && existing.episodesFinished() > 0 && number <= finishedThrough
    val nextEpisode: Int
    val nextPosition: Long
    if (already) {
        if (number != finishedThrough) return null
        nextEpisode = number.coerceAtLeast(1)
        nextPosition = 0L
    } else {
        nextEpisode = maxOf(frontier, number + 1)
        nextPosition = if (number + 1 > frontier) 0L else existing?.positionMs ?: 0L
    }
    val now = System.currentTimeMillis()
    val total = anime.episodes ?: existing?.totalEpisodes
    val status = existing?.listStatus ?: "CURRENT"
    upsert(
        WatchHistoryEntity(
            anilistId = anime.id,
            title = anime.title,
            coverImageUrl = anime.coverImageUrl ?: existing?.coverImageUrl,
            episode = nextEpisode,
            positionMs = nextPosition,
            durationMs = if (nextPosition == 0L) 0L else existing?.durationMs ?: 0L,
            updatedAtEpochMs = now,
            listStatus = status,
            malId = anime.malId ?: existing?.malId,
            totalEpisodes = total,
            format = anime.format ?: existing?.format,
            bannerImageUrl = anime.bannerImageUrl ?: existing?.bannerImageUrl,
            averageScore = anime.averageScore ?: existing?.averageScore,
            genres = anime.genres.takeIf { it.isNotEmpty() }?.joinToString("|")
                ?: existing?.genres,
            studio = anime.studios.firstOrNull()?.takeIf { it.isNotBlank() }
                ?: existing?.studio,
            durationMinutes = anime.durationMinutes ?: existing?.durationMinutes,
            completedAtEpochMs = existing?.completedAtEpochMs
                ?: if (total != null && nextEpisode > total) now else null,
        ),
    )
    val watchedMinutes = anime.durationMinutes
        ?: existing?.durationMinutes
        ?: ((existing?.durationMs ?: 0L) / 60_000L).toInt()
    insertEvent(
        WatchEventEntity(
            anilistId = anime.id,
            episode = number,
            watchedAtEpochMs = now,
            minutes = watchedMinutes,
            listStatus = status,
        ),
    )
    val dayStart = LocalDate.now()
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    bumpDaily(dayStart, addedEpisodes = 1, addedMinutes = watchedMinutes)
    val genres = (anime.genres.takeIf { it.isNotEmpty() }?.joinToString("|")
        ?: existing?.genres)
        .orEmpty()
        .split('|')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    for (genre in genres) {
        bumpGenre(
            genre = genre,
            addedEpisodes = 1,
            addedMinutes = watchedMinutes,
            updatedAt = now,
        )
    }
    return (nextEpisode - 1).coerceAtLeast(0)
}

/**
 * Add or bump recency without wiping episode / playback progress.
 */
suspend fun WatchHistoryDao.touchFromCatalog(anime: AnimeSummary) {
    val existing = get(anime.id)
    val now = System.currentTimeMillis()
    if (existing != null) {
        upsert(
            existing.copy(
                title = anime.title,
                coverImageUrl = anime.coverImageUrl ?: existing.coverImageUrl,
                updatedAtEpochMs = now,
                malId = anime.malId ?: existing.malId,
                totalEpisodes = anime.episodes ?: existing.totalEpisodes,
                format = anime.format ?: existing.format,
                bannerImageUrl = anime.bannerImageUrl ?: existing.bannerImageUrl,
                averageScore = anime.averageScore ?: existing.averageScore,
                genres = anime.genres.takeIf { it.isNotEmpty() }?.joinToString("|")
                    ?: existing.genres,
                studio = anime.studios.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: existing.studio,
                durationMinutes = anime.durationMinutes ?: existing.durationMinutes,
            ),
        )
    } else {
        upsert(
            WatchHistoryEntity(
                anilistId = anime.id,
                title = anime.title,
                coverImageUrl = anime.coverImageUrl,
                episode = 1,
                positionMs = 0L,
                durationMs = 0L,
                updatedAtEpochMs = now,
                malId = anime.malId,
                totalEpisodes = anime.episodes,
                format = anime.format,
                bannerImageUrl = anime.bannerImageUrl,
                averageScore = anime.averageScore,
                genres = anime.genres.takeIf { it.isNotEmpty() }?.joinToString("|"),
                studio = anime.studios.firstOrNull()?.takeIf { it.isNotBlank() },
                durationMinutes = anime.durationMinutes,
            ),
        )
    }
}
