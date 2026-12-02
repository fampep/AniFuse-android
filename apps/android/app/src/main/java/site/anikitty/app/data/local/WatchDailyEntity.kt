// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per local day. Written when an episode is marked watched, so the
 * Stats heatmap and totals can be read with a single indexed range query
 * instead of scanning the whole history.
 */
@Entity(tableName = "watch_daily")
data class WatchDailyEntity(
    @PrimaryKey val dayStartMs: Long,
    val episodes: Int,
    val minutes: Int,
)

/** How much of each genre the person actually watches. */
@Entity(tableName = "genre_affinity")
data class GenreAffinityEntity(
    @PrimaryKey val genre: String,
    val episodes: Int,
    val minutes: Int,
    val updatedAtMs: Long,
)
