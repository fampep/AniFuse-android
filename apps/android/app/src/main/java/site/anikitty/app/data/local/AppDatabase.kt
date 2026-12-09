// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import site.anikitty.app.data.download.EpisodeDownloadDao
import site.anikitty.app.data.download.EpisodeDownloadEntity

@Database(
    entities = [
        WatchHistoryEntity::class,
        PendingAniListPush::class,
        PendingAniListFavourite::class,
        EpisodeDownloadEntity::class,
        ExtensionRecordEntity::class,
        SourceStateEntity::class,
        WatchEventEntity::class,
        WatchDailyEntity::class,
        GenreAffinityEntity::class,
        MangaProgressEntity::class,
    ],
    version = 18,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchHistoryDao(): WatchHistoryDao

    abstract fun pendingAniListPushDao(): PendingAniListPushDao

    abstract fun pendingAniListFavouriteDao(): PendingAniListFavouriteDao

    abstract fun episodeDownloadDao(): EpisodeDownloadDao

    abstract fun extensionRecordDao(): ExtensionRecordDao

    abstract fun sourceStateDao(): SourceStateDao

    abstract fun mangaProgressDao(): MangaProgressDao

    companion object {
        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE manga_progress ADD COLUMN isAdult INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE manga_progress ADD COLUMN readChapters TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS manga_progress (
                        key TEXT NOT NULL PRIMARY KEY,
                        sourceId TEXT NOT NULL,
                        mangaId TEXT NOT NULL,
                        chapterId TEXT NOT NULL,
                        readerSource TEXT NOT NULL,
                        chapterNumber REAL NOT NULL,
                        page INTEGER NOT NULL,
                        pageCount INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        coverUrl TEXT,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_manga_progress_updatedAtEpochMs ON manga_progress (updatedAtEpochMs)",
                )
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE watch_history ADD COLUMN repeatCount INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN priority INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN isPrivate INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN notes TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN hiddenFromStatusLists INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN customLists TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN advancedScores TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN startedAtEpochMs INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN createdAtEpochMs INTEGER")
            }
        }
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_daily` (
                        `dayStartMs` INTEGER NOT NULL,
                        `episodes` INTEGER NOT NULL,
                        `minutes` INTEGER NOT NULL,
                        PRIMARY KEY(`dayStartMs`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `genre_affinity` (
                        `genre` TEXT NOT NULL,
                        `episodes` INTEGER NOT NULL,
                        `minutes` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`genre`)
                    )
                    """.trimIndent(),
                )
            }
        }
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_event` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `anilistId` INTEGER NOT NULL,
                        `episode` INTEGER NOT NULL,
                        `watchedAtEpochMs` INTEGER NOT NULL,
                        `minutes` INTEGER NOT NULL,
                        `listStatus` TEXT
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_event_watchedAtEpochMs` " +
                        "ON `watch_event` (`watchedAtEpochMs`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_event_anilistId` " +
                        "ON `watch_event` (`anilistId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_history_updatedAtEpochMs` " +
                        "ON `watch_history` (`updatedAtEpochMs`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_history_listStatus` " +
                        "ON `watch_history` (`listStatus`)",
                )
                db.execSQL("ALTER TABLE watch_history ADD COLUMN totalEpisodes INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN format TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN bannerImageUrl TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN averageScore INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN genres TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN studio TEXT")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN durationMinutes INTEGER")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN completedAtEpochMs INTEGER")
            }
        }
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `extensions` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `version` TEXT NOT NULL,
                        `manifestJson` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `source_state` (
                        `id` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pending_anilist_push ADD COLUMN deleteOnly INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pending_anilist_favourite ADD COLUMN title TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL("ALTER TABLE pending_anilist_favourite ADD COLUMN coverImageUrl TEXT")
                db.execSQL("ALTER TABLE pending_anilist_favourite ADD COLUMN malId INTEGER")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pending_anilist_favourite (
                        anilistId INTEGER NOT NULL PRIMARY KEY,
                        desiredFavourite INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pending_anilist_push ADD COLUMN score INTEGER")
                db.execSQL(
                    "ALTER TABLE pending_anilist_push ADD COLUMN scoreOnly INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL("ALTER TABLE watch_history ADD COLUMN listScore INTEGER")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pending_anilist_push ADD COLUMN status TEXT")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE episode_download ADD COLUMN pngXor INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE episode_download ADD COLUMN hlsStreams TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `episode_download` (
                        `anilistId` INTEGER NOT NULL,
                        `episode` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `sourceKey` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `headersJson` TEXT NOT NULL,
                        `hls` INTEGER NOT NULL,
                        `stripBytes` INTEGER NOT NULL,
                        `phase` TEXT NOT NULL,
                        `progressPercent` INTEGER NOT NULL,
                        `localPath` TEXT,
                        `error` TEXT,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`anilistId`, `episode`)
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pending_anilist_push (
                        anilistId INTEGER NOT NULL PRIMARY KEY,
                        episode INTEGER NOT NULL,
                        totalEpisodes INTEGER,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "anikitty-local.db")
                .addMigrations(
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                )
                .fallbackToDestructiveMigration()
                .build()
    }
}
