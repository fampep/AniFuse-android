// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MangaProgressDao {
    @Query("SELECT * FROM manga_progress ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<MangaProgressEntity>>

    @Query("SELECT * FROM manga_progress ORDER BY updatedAtEpochMs DESC")
    suspend fun getAll(): List<MangaProgressEntity>

    @Query("SELECT * FROM manga_progress WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): MangaProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MangaProgressEntity)

    @Query("DELETE FROM manga_progress WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM manga_progress")
    suspend fun clear()
}
