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
 * Installed community extension. The manifest is stored verbatim so a restore
 * can rebuild the resolver without re-downloading anything from GitHub.
 */
@Entity(tableName = "extensions")
data class ExtensionRecordEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val manifestJson: String,
    val updatedAtMs: Long,
)

/**
 * On/off switch for one source — bundled live site or installed extension.
 * Keeping this in SQLite means a toggle survives a restart and is part of the
 * data report instead of being scattered across SharedPreferences.
 */
@Entity(tableName = "source_state")
data class SourceStateEntity(
    @PrimaryKey val id: String,
    val enabled: Boolean,
    val updatedAtMs: Long,
)

@Dao
interface ExtensionRecordDao {
    @Query("SELECT * FROM extensions ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ExtensionRecordEntity>>

    @Query("SELECT * FROM extensions ORDER BY name COLLATE NOCASE ASC")
    fun allNow(): List<ExtensionRecordEntity>

    @Query("SELECT * FROM extensions WHERE id = :id LIMIT 1")
    suspend fun get(id: String): ExtensionRecordEntity?

    @Query("SELECT COUNT(*) FROM extensions")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: ExtensionRecordEntity)

    @Query("DELETE FROM extensions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM extensions")
    suspend fun clear()
}

@Dao
interface SourceStateDao {
    @Query("SELECT * FROM source_state ORDER BY id ASC")
    fun observeAll(): Flow<List<SourceStateEntity>>

    @Query("SELECT * FROM source_state ORDER BY id ASC")
    fun allNow(): List<SourceStateEntity>

    @Query("SELECT COUNT(*) FROM source_state WHERE enabled = 0")
    suspend fun disabledCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: SourceStateEntity)

    @Query("UPDATE source_state SET enabled = 1")
    suspend fun enableAll()

    @Query("DELETE FROM source_state WHERE id = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM source_state")
    suspend fun clear()
}
