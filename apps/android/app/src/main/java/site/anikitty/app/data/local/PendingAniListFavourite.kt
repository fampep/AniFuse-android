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
 * Desired AniList favourite state that still needs to land. ToggleFavourite is
 * relative to the remote bit, so drain compares [desiredFavourite] to live
 * `isFavourite` and toggles only when they differ (or clears when already matched).
 * [title] / [coverImageUrl] / [malId] keep MySpace Favourites glass honest when
 * the title is not yet in history or MediaList.
 */
@Entity(tableName = "pending_anilist_favourite")
data class PendingAniListFavourite(
    @PrimaryKey val anilistId: Int,
    val desiredFavourite: Boolean,
    val updatedAtEpochMs: Long,
    val title: String = "",
    val coverImageUrl: String? = null,
    val malId: Int? = null,
)

@Dao
interface PendingAniListFavouriteDao {
    @Query("SELECT * FROM pending_anilist_favourite ORDER BY updatedAtEpochMs DESC")
    suspend fun all(): List<PendingAniListFavourite>

    @Query("SELECT COUNT(*) FROM pending_anilist_favourite")
    suspend fun count(): Int

    @Query("SELECT * FROM pending_anilist_favourite ORDER BY anilistId ASC")
    fun observeAll(): Flow<List<PendingAniListFavourite>>

    @Query("SELECT COUNT(*) FROM pending_anilist_favourite")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM pending_anilist_favourite WHERE anilistId = :anilistId LIMIT 1")
    suspend fun get(anilistId: Int): PendingAniListFavourite?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: PendingAniListFavourite)

    @Query("DELETE FROM pending_anilist_favourite WHERE anilistId = :anilistId")
    suspend fun delete(anilistId: Int)
}
