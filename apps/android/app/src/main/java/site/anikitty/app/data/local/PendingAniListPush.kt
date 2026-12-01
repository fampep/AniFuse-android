// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A finished-episode count, list status, score, and/or list delete that still
 * needs to reach AniList. Null [status] means drain derives CURRENT/COMPLETED
 * from episode totals; a set status (PAUSED / DROPPED / PLANNING / COMPLETED)
 * overrides that plan. [score] is 0–100 when a glass star change is queued.
 * [scoreOnly] means GraphQL must omit progress/status (live saveList score
 * parity) until a progress or status mark coalesces onto this row.
 * [deleteOnly] means drain must DeleteMediaListEntry (lookup + delete) and
 * must never SaveMediaListEntry — cleared when a progress/status/score mark
 * re-queues the title onto the list.
 */
@Entity(tableName = "pending_anilist_push")
data class PendingAniListPush(
    @PrimaryKey val anilistId: Int,
    val episode: Int,
    val totalEpisodes: Int?,
    val updatedAtEpochMs: Long,
    val status: String? = null,
    val score: Int? = null,
    val scoreOnly: Boolean = false,
    val deleteOnly: Boolean = false,
)

@Dao
interface PendingAniListPushDao {
    @Query("SELECT * FROM pending_anilist_push ORDER BY updatedAtEpochMs DESC")
    suspend fun all(): List<PendingAniListPush>

    @Query("SELECT COUNT(*) FROM pending_anilist_push")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM pending_anilist_push")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM pending_anilist_push WHERE anilistId = :anilistId LIMIT 1")
    suspend fun get(anilistId: Int): PendingAniListPush?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: PendingAniListPush)

    @Query("DELETE FROM pending_anilist_push WHERE anilistId = :anilistId")
    suspend fun delete(anilistId: Int)
}
