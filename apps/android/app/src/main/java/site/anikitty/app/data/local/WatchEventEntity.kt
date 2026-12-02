// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One "episode marked watched" event. History holds the current frontier, so it
 * cannot answer "how active was I last month" — this append-only ledger can.
 */
@Entity(
    tableName = "watch_event",
    indices = [
        Index(value = ["watchedAtEpochMs"]),
        Index(value = ["anilistId"]),
    ],
)
data class WatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val anilistId: Int,
    val episode: Int,
    val watchedAtEpochMs: Long,
    val minutes: Int = 0,
    val listStatus: String? = null,
)
