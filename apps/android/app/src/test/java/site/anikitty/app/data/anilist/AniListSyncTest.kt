// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.local.PendingAniListFavourite
import site.anikitty.app.data.local.PendingAniListPush
import site.anikitty.app.data.local.WatchHistoryEntity

class AniListSyncTest {
    @Test
    fun pullKeepsALocalEpisodeThatIsAheadOfAniList() {
        val local = history(episode = 8, positionMs = 40_000L, durationMs = 1_400_000L)
        val merged = merge(local, remoteProgress = 5, pending = null)
        assertEquals(8, merged.episode)
        assertEquals(40_000L, merged.positionMs)
        assertEquals(1_400_000L, merged.durationMs)
        assertEquals("CURRENT", merged.listStatus)
    }

    @Test
    fun pullTakesProgressFromAnotherDeviceWhenThePhoneIsBehind() {
        val local = history(episode = 4, positionMs = 80_000L, durationMs = 1_400_000L)
        val merged = merge(local, remoteProgress = 10, pending = null)
        assertEquals(10, merged.episode)
        assertEquals(0L, merged.positionMs)
        assertEquals(0L, merged.durationMs)
    }

    @Test
    fun pullKeepsTheScrubOnTheSameEpisode() {
        val local = history(episode = 5, positionMs = 12_000L, durationMs = 1_400_000L)
        val merged = merge(local, remoteProgress = 5, pending = null)
        assertEquals(5, merged.episode)
        assertEquals(12_000L, merged.positionMs)
    }

    @Test
    fun aNewerFailureStaysQueuedWhenAnOlderPushSucceeds() {
        assertFalse(shouldDeletePendingPush(queuedUpdatedAtEpochMs = 200L, pushStartedAtEpochMs = 100L))
        assertTrue(shouldDeletePendingPush(queuedUpdatedAtEpochMs = 100L, pushStartedAtEpochMs = 200L))
        assertTrue(shouldDeletePendingPush(queuedUpdatedAtEpochMs = 100L, pushStartedAtEpochMs = 100L))
        // Mid-drain upsert of a newer episode must survive even if clocks race.
        assertFalse(
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedEpisode = 6,
                sentEpisode = 5,
            ),
        )
        assertTrue(
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedEpisode = 5,
                sentEpisode = 5,
            ),
        )
    }

    @Test
    fun offlineFirstMarkLandsOnlyAfterTheQueueClears() {
        assertTrue(pushProgressLanded(stillPending = false))
        assertFalse(pushProgressLanded(stillPending = true))
        assertEquals("SYNC · 3", aniListPendingPushPill(3))
        assertEquals(null, aniListPendingPushPill(0))
    }

    @Test
    fun aFinishedSeriesIsCompletedAndAPartialCountStaysCurrent() {
        assertEquals(AniListPushPlan(12, "COMPLETED"), aniListPushPlan(episode = 12, totalEpisodes = 12))
        assertEquals(AniListPushPlan(12, "COMPLETED"), aniListPushPlan(episode = 13, totalEpisodes = 12))
        assertEquals(AniListPushPlan(4, "CURRENT"), aniListPushPlan(episode = 4, totalEpisodes = 12))
        assertEquals(AniListPushPlan(0, "CURRENT"), aniListPushPlan(episode = 0, totalEpisodes = 12))
        assertEquals(AniListPushPlan(3, "CURRENT"), aniListPushPlan(episode = 3, totalEpisodes = 0))
        assertEquals(AniListPushPlan(3, "CURRENT"), aniListPushPlan(episode = 3, totalEpisodes = null))
    }

    @Test
    fun mySpaceBulkCompletedQueuesOfflineCompletedPush() {
        assertEquals(
            1,
            mySpaceBulkCompletedProgress(
                movie = true,
                knownEpisodes = 24,
                listProgress = 3,
                historyEpisode = 5,
            ),
        )
        assertEquals(
            24,
            mySpaceBulkCompletedProgress(
                movie = false,
                knownEpisodes = 24,
                listProgress = 3,
                historyEpisode = 5,
            ),
        )
        assertEquals(
            7,
            mySpaceBulkCompletedProgress(
                movie = false,
                knownEpisodes = null,
                listProgress = 7,
                historyEpisode = 5,
            ),
        )
        assertEquals(
            5,
            mySpaceBulkCompletedProgress(
                movie = false,
                knownEpisodes = null,
                listProgress = null,
                historyEpisode = 5,
            ),
        )
        assertEquals(
            1,
            mySpaceBulkCompletedProgress(
                movie = false,
                knownEpisodes = null,
                listProgress = null,
                historyEpisode = null,
            ),
        )
        val known = mySpaceCompletedPushPlan(progress = 24, knownEpisodes = 24)
        assertEquals(24, known.episode)
        assertEquals(24, known.totalEpisodes)
        assertEquals(
            AniListPushPlan(24, "COMPLETED"),
            aniListPushPlan(known.episode, known.totalEpisodes),
        )
        // Unknown total — progress doubles as total so COMPLETED still queues.
        val unknown = mySpaceCompletedPushPlan(progress = 5, knownEpisodes = null)
        assertEquals(5, unknown.episode)
        assertEquals(5, unknown.totalEpisodes)
        assertEquals(
            AniListPushPlan(5, "COMPLETED"),
            aniListPushPlan(unknown.episode, unknown.totalEpisodes),
        )
    }

    @Test
    fun titleCompletedQueuesOfflineCompletedPushOnlyWithKnownTotal() {
        assertEquals(12, titleCompletedLocalProgress(knownEpisodes = 12, lastWatchedEpisode = 3))
        assertEquals(3, titleCompletedLocalProgress(knownEpisodes = null, lastWatchedEpisode = 3))
        assertEquals(1, titleCompletedLocalProgress(knownEpisodes = null, lastWatchedEpisode = 0))
        assertTrue(titleCompletedMayPushProgress(12))
        assertFalse(titleCompletedMayPushProgress(null))
        assertFalse(titleCompletedMayPushProgress(0))
        val known = completedListPushPlan(knownEpisodes = 12)
        assertEquals(12, known.episode)
        assertEquals(12, known.totalEpisodes)
        assertEquals(
            AniListPushPlan(12, "COMPLETED"),
            aniListPushPlan(known.episode, known.totalEpisodes),
        )
    }

    @Test
    fun pushListStatusPlanOverridesAniListPushPlan() {
        val paused = PendingAniListPush(
            anilistId = 1,
            episode = 5,
            totalEpisodes = 12,
            updatedAtEpochMs = 1L,
            status = "PAUSED",
        )
        // Coalesced watch (ep 5) + Pause — keep progress so AniList gets the mark.
        assertEquals(AniListPushPlan(5, "PAUSED"), aniListDrainPushPlan(paused))
        assertFalse(aniListDrainStatusOnly(paused))
        // Seeded Plan at episode 1 — omit progress (do not invent).
        val planning = paused.copy(episode = 1, status = "PLANNING", totalEpisodes = null)
        assertEquals(AniListPushPlan(null, "PLANNING"), aniListDrainPushPlan(planning))
        assertTrue(aniListDrainStatusOnly(planning))
        // Airing Done — COMPLETED without total never writes progress.
        val airingDone = paused.copy(episode = 3, totalEpisodes = null, status = "COMPLETED")
        assertEquals(AniListPushPlan(null, "COMPLETED"), aniListDrainPushPlan(airingDone))
        assertTrue(aniListDrainStatusOnly(airingDone))
        // Known-total Done keeps progress + COMPLETED.
        assertEquals(
            AniListPushPlan(12, "COMPLETED"),
            aniListDrainPushPlan(paused.copy(episode = 12, status = "COMPLETED")),
        )
        // Null status still derives CURRENT/COMPLETED from episode totals.
        assertEquals(
            AniListPushPlan(12, "COMPLETED"),
            aniListDrainPushPlan(paused.copy(episode = 12, status = null)),
        )
    }

    @Test
    fun statusOnlyHistoryFlushKeepsEpisode() {
        val local = history(episode = 8, positionMs = 0L, durationMs = 0L, status = "CURRENT")
        val after = historyAfterAniListPush(local, progress = null, status = "PAUSED")
        assertEquals("PAUSED", after.listStatus)
        assertEquals(8, after.episode)
        // Seeded Plan row at 1 — status-only must not stay as invented progress write.
        val planSeed = history(episode = 1, positionMs = 0L, durationMs = 0L, status = null)
        val planned = historyAfterAniListPush(planSeed, progress = null, status = "PLANNING")
        assertEquals("PLANNING", planned.listStatus)
        assertEquals(1, planned.episode)
    }

    @Test
    fun mySpaceOverlayKeepsOfflinePausedAndPlanning() {
        val remote = listOf(
            AniListMediaListEntry(
                status = "CURRENT",
                progress = 4,
                media = AnimeSummary(
                    id = 9,
                    title = "Paused",
                    coverImageUrl = null,
                    episodes = 12,
                    format = "TV",
                    averageScore = null,
                ),
                id = 90,
            ),
        )
        val history = mapOf(
            9 to history(episode = 4, positionMs = 0L, durationMs = 0L, status = "PAUSED")
                .copy(anilistId = 9, title = "Paused"),
            11 to history(episode = 1, positionMs = 0L, durationMs = 0L, status = "PLANNING")
                .copy(anilistId = 11, title = "Plan"),
        )
        val merged = mySpaceOverlayLocalMarks(remote = remote, historyById = history)
        assertEquals("PAUSED", merged.first { it.media.id == 9 }.status)
        assertEquals("PLANNING", merged.first { it.media.id == 11 }.status)
    }

    @Test
    fun mergedPullKeepsPendingStatusWhenRemoteLags() {
        val local = history(episode = 4, positionMs = 0L, durationMs = 0L, status = "PAUSED")
        val merged = mergedPullEntry(
            existing = local,
            anilistId = 7,
            title = "Serial",
            coverImageUrl = null,
            malId = 42,
            remoteProgress = 4,
            remoteStatus = "CURRENT",
            pendingProgress = 4,
            pendingStatus = "PAUSED",
            syncedAtEpochMs = 50L,
        )
        assertEquals("PAUSED", merged.listStatus)
        assertEquals(4, merged.episode)
    }

    @Test
    fun pushDeletePlanIsDeleteOnlyUntilStatusOrScoreCoalesces() {
        val deleted = PendingAniListPush(
            anilistId = 1,
            episode = 5,
            totalEpisodes = 12,
            updatedAtEpochMs = 1L,
            status = null,
            score = null,
            scoreOnly = false,
            deleteOnly = true,
        )
        assertTrue(aniListDrainDeleteOnly(deleted))
        assertFalse(aniListDrainScoreOnly(deleted))
        val partition = aniListDrainPartition(listOf(deleted, deleted.copy(deleteOnly = false, score = 80, scoreOnly = true)))
        assertEquals(1, partition.deletes.size)
        assertEquals(1, partition.saves.size)
        assertTrue(partition.deletes.single().deleteOnly)
        assertFalse(partition.saves.single().deleteOnly)
        // Status re-list clears deleteOnly — SaveMediaListEntry owns the row.
        val withStatus = deleted.copy(deleteOnly = false, status = "PLANNING", episode = 1)
        assertFalse(aniListDrainDeleteOnly(withStatus))
        assertEquals(
            AniListPushPlan(progress = null, status = "PLANNING"),
            aniListDrainPushPlan(withStatus),
        )
        // Score re-list clears deleteOnly — score-only save.
        val withScore = deleted.copy(deleteOnly = false, score = 70, scoreOnly = true, episode = 0)
        assertFalse(aniListDrainDeleteOnly(withScore))
        assertTrue(aniListDrainScoreOnly(withScore))
        assertEquals(
            AniListPushPlan(progress = null, status = null, score = 70),
            aniListDrainPushPlan(withScore),
        )
    }

    @Test
    fun deleteDrainOutcomeFromLookup() {
        assertEquals(
            AniListDeleteDrainOutcome.AlreadyGone,
            aniListDeleteDrainOutcome(Result.success(null)),
        )
        assertEquals(
            AniListDeleteDrainOutcome.AlreadyGone,
            aniListDeleteDrainOutcome(Result.success(0)),
        )
        assertEquals(
            AniListDeleteDrainOutcome.Delete(42),
            aniListDeleteDrainOutcome(Result.success(42)),
        )
        assertEquals(
            AniListDeleteDrainOutcome.Retry,
            aniListDeleteDrainOutcome(Result.failure(IllegalStateException("net"))),
        )
    }

    @Test
    fun deleteLocalWipeSkipsMidFlightRelist() {
        assertTrue(aniListShouldApplyDeleteLocally(null))
        assertTrue(
            aniListShouldApplyDeleteLocally(
                PendingAniListPush(
                    anilistId = 1,
                    episode = 0,
                    totalEpisodes = null,
                    updatedAtEpochMs = 2L,
                    deleteOnly = true,
                ),
            ),
        )
        assertFalse(
            aniListShouldApplyDeleteLocally(
                PendingAniListPush(
                    anilistId = 1,
                    episode = 1,
                    totalEpisodes = 12,
                    updatedAtEpochMs = 2L,
                    status = "PLANNING",
                    deleteOnly = false,
                ),
            ),
        )
        assertFalse(
            aniListShouldApplyDeleteLocally(
                PendingAniListPush(
                    anilistId = 1,
                    episode = 0,
                    totalEpisodes = null,
                    updatedAtEpochMs = 2L,
                    score = 80,
                    scoreOnly = true,
                    deleteOnly = false,
                ),
            ),
        )
    }

    @Test
    fun midDrainDeleteRelistSurvivesClear() {
        assertFalse(
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedEpisode = 5,
                sentEpisode = 5,
                queuedDeleteOnly = false,
                sentDeleteOnly = true,
            ),
        )
        assertTrue(
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedEpisode = 5,
                sentEpisode = 5,
                queuedDeleteOnly = true,
                sentDeleteOnly = true,
            ),
        )
    }

    @Test
    fun mySpaceOverlayIncludesPendingDeletes() {
        val pendingDeletes = aniListPendingDeleteIds(
            listOf(
                PendingAniListPush(
                    anilistId = 2,
                    episode = 0,
                    totalEpisodes = null,
                    updatedAtEpochMs = 1L,
                    deleteOnly = true,
                ),
                PendingAniListPush(
                    anilistId = 9,
                    episode = 3,
                    totalEpisodes = 12,
                    updatedAtEpochMs = 2L,
                    status = "PAUSED",
                    deleteOnly = false,
                ),
            ),
        )
        assertEquals(setOf(2), pendingDeletes)
        assertEquals(
            setOf(2, 5),
            mySpaceEffectiveRemovedIds(sessionRemovedIds = setOf(5), pendingDeleteIds = pendingDeletes),
        )
        val remote = listOf(
            AniListMediaListEntry(
                status = "CURRENT",
                progress = 3,
                media = AnimeSummary(
                    id = 1,
                    title = "A",
                    coverImageUrl = null,
                    episodes = 12,
                    format = "TV",
                    averageScore = null,
                ),
                id = 10,
            ),
            AniListMediaListEntry(
                status = "CURRENT",
                progress = 1,
                media = AnimeSummary(
                    id = 2,
                    title = "B",
                    coverImageUrl = null,
                    episodes = 12,
                    format = "TV",
                    averageScore = null,
                ),
                id = 20,
            ),
        )
        val merged = mySpaceOverlayLocalMarks(
            remote = remote,
            historyById = emptyMap(),
            removedIds = mySpaceEffectiveRemovedIds(emptySet(), pendingDeletes),
        )
        assertEquals(1, merged.size)
        assertEquals(1, merged.single().media.id)
        assertTrue(merged.none { it.media.id == 2 })
    }

    @Test
    fun pushScorePlanIsScoreOnlyUntilProgressCoalesces() {
        val scoreOnly = PendingAniListPush(
            anilistId = 1,
            episode = 0,
            totalEpisodes = null,
            updatedAtEpochMs = 1L,
            score = 80,
            scoreOnly = true,
        )
        assertTrue(aniListDrainScoreOnly(scoreOnly))
        assertEquals(
            AniListPushPlan(progress = null, status = null, score = 80),
            aniListDrainPushPlan(scoreOnly),
        )
        // Clear score (0) is still a real push — omit progress/status.
        assertEquals(
            AniListPushPlan(progress = null, status = null, score = 0),
            aniListDrainPushPlan(scoreOnly.copy(score = 0)),
        )
        // Coalesced watch clears scoreOnly — progress + score land together.
        val withWatch = scoreOnly.copy(
            episode = 5,
            totalEpisodes = 12,
            scoreOnly = false,
        )
        assertFalse(aniListDrainScoreOnly(withWatch))
        assertEquals(
            AniListPushPlan(progress = 5, status = "CURRENT", score = 80),
            aniListDrainPushPlan(withWatch),
        )
        // Status-only + score still omits progress for seeded Plan.
        val planScore = scoreOnly.copy(
            episode = 1,
            status = "PLANNING",
            scoreOnly = false,
        )
        assertEquals(
            AniListPushPlan(progress = null, status = "PLANNING", score = 80),
            aniListDrainPushPlan(planScore),
        )
    }

    @Test
    fun titleScoreToggleClearsActiveRung() {
        assertEquals(80, titleScoreToggle(currentScore = 0, point = 8))
        assertEquals(0, titleScoreToggle(currentScore = 80, point = 8))
        assertEquals(50, titleScoreToggle(currentScore = 80, point = 5))
        assertEquals(100, titleScoreToggle(currentScore = 0, point = 10))
    }

    @Test
    fun favouriteDrainTogglesOnlyWhenRemoteDisagrees() {
        assertEquals(
            AniListFavouriteDrainAction.ClearMatched,
            aniListFavouriteDrainAction(remoteFavourite = true, desiredFavourite = true),
        )
        assertEquals(
            AniListFavouriteDrainAction.ClearMatched,
            aniListFavouriteDrainAction(remoteFavourite = false, desiredFavourite = false),
        )
        assertEquals(
            AniListFavouriteDrainAction.Toggle,
            aniListFavouriteDrainAction(remoteFavourite = false, desiredFavourite = true),
        )
        assertEquals(
            AniListFavouriteDrainAction.Toggle,
            aniListFavouriteDrainAction(remoteFavourite = true, desiredFavourite = false),
        )
    }

    @Test
    fun favouriteOptimisticPrefersPendingDesired() {
        assertTrue(aniListFavouriteOptimistic(baseFavourite = false, pendingDesired = true))
        assertFalse(aniListFavouriteOptimistic(baseFavourite = true, pendingDesired = false))
        assertTrue(aniListFavouriteOptimistic(baseFavourite = true, pendingDesired = null))
        assertFalse(aniListFavouriteOptimistic(baseFavourite = false, pendingDesired = null))
    }

    @Test
    fun mySpaceFavouritesOverlayDropsUnfavAndAddsPending() {
        fun summary(id: Int, title: String) = AnimeSummary(
            id = id,
            title = title,
            coverImageUrl = null,
            episodes = null,
            format = null,
            averageScore = null,
            malId = null,
        )
        val remote = listOf(summary(1, "Keep"), summary(2, "Unfav"))
        val local = mapOf(
            2 to summary(2, "Unfav"),
            3 to summary(3, "New heart"),
        )
        val pending = mapOf(2 to false, 3 to true)
        val merged = mySpaceOverlayPendingFavourites(
            remote = remote,
            pendingDesiredById = pending,
            localById = local,
        )
        assertEquals(listOf(1, 3), merged.map { it.id })
        assertEquals(
            remote,
            mySpaceOverlayPendingFavourites(
                remote = remote,
                pendingDesiredById = emptyMap(),
                localById = local,
            ),
        )
        // Pending row with title seeds local when history/MediaList miss.
        val seeded = pendingFavouriteLocalSummaries(
            listOf(
                PendingAniListFavourite(
                    anilistId = 9,
                    desiredFavourite = true,
                    updatedAtEpochMs = 1L,
                    title = "Seeded",
                    coverImageUrl = "https://cdn/9.jpg",
                ),
                PendingAniListFavourite(
                    anilistId = 10,
                    desiredFavourite = true,
                    updatedAtEpochMs = 2L,
                    title = "",
                ),
            ),
        )
        assertEquals(setOf(9), seeded.keys)
        assertEquals("Seeded", seeded[9]?.title)
        // Desired flip must change the shelf stamp even when COUNT stays 1.
        val on = listOf(
            PendingAniListFavourite(1, desiredFavourite = true, updatedAtEpochMs = 10L, title = "A"),
        )
        val flipped = listOf(
            PendingAniListFavourite(1, desiredFavourite = false, updatedAtEpochMs = 11L, title = "A"),
        )
        assertTrue(pendingFavouriteShelfStamp(on) != pendingFavouriteShelfStamp(flipped))
        assertEquals("", pendingFavouriteShelfStamp(emptyList()))
    }

    @Test
    fun midDrainFavouriteRetapSurvivesClear() {
        assertFalse(
            shouldDeletePendingFavourite(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedDesired = false,
                sentDesired = true,
            ),
        )
        assertFalse(
            shouldDeletePendingFavourite(
                queuedUpdatedAtEpochMs = 250L,
                pushStartedAtEpochMs = 200L,
                queuedDesired = true,
                sentDesired = true,
            ),
        )
        assertTrue(
            shouldDeletePendingFavourite(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedDesired = true,
                sentDesired = true,
            ),
        )
    }

    @Test
    fun scoreOnlyHistoryFlushKeepsEpisodeAndStatus() {
        val local = history(episode = 8, positionMs = 12_000L, durationMs = 1_400_000L)
            .copy(listScore = 40)
        val after = historyAfterAniListPush(
            local,
            progress = null,
            status = null,
            score = 90,
        )
        assertEquals(90, after.listScore)
        assertEquals(8, after.episode)
        assertEquals("CURRENT", after.listStatus)
        assertEquals(12_000L, after.positionMs)
    }

    @Test
    fun mergedPullKeepsPendingScoreWhenMediaListHasNone() {
        val local = history(episode = 4, positionMs = 0L, durationMs = 0L)
            .copy(listScore = 70)
        val merged = mergedPullEntry(
            existing = local,
            anilistId = 7,
            title = "Serial",
            coverImageUrl = null,
            malId = 42,
            remoteProgress = 4,
            remoteStatus = "CURRENT",
            pendingProgress = null,
            pendingScore = 90,
            syncedAtEpochMs = 50L,
        )
        assertEquals(90, merged.listScore)
        assertEquals(4, merged.episode)
    }

    @Test
    fun midDrainScoreChangeSurvivesClear() {
        assertFalse(
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedEpisode = 5,
                sentEpisode = 5,
                queuedScore = 90,
                sentScore = 70,
            ),
        )
        assertTrue(
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = 100L,
                pushStartedAtEpochMs = 200L,
                queuedEpisode = 5,
                sentEpisode = 5,
                queuedScore = 70,
                sentScore = 70,
            ),
        )
    }

    @Test
    fun mySpaceOverlayKeepsOfflineCompletedAndRemovals() {
        val remote = listOf(
            AniListMediaListEntry(
                status = "CURRENT",
                progress = 3,
                media = AnimeSummary(
                    id = 1,
                    title = "A",
                    coverImageUrl = null,
                    episodes = 12,
                    format = "TV",
                    averageScore = null,
                ),
                id = 10,
            ),
            AniListMediaListEntry(
                status = "CURRENT",
                progress = 1,
                media = AnimeSummary(
                    id = 2,
                    title = "B",
                    coverImageUrl = null,
                    episodes = 12,
                    format = "TV",
                    averageScore = null,
                ),
                id = 20,
            ),
        )
        val history = mapOf(
            1 to history(episode = 12, positionMs = 0L, durationMs = 0L, status = "COMPLETED")
                .copy(anilistId = 1, title = "A"),
            3 to history(episode = 8, positionMs = 0L, durationMs = 0L, status = "COMPLETED")
                .copy(anilistId = 3, title = "C"),
        )
        val merged = mySpaceOverlayLocalMarks(
            remote = remote,
            historyById = history,
            removedIds = setOf(2),
        )
        assertEquals(2, merged.size)
        assertEquals("COMPLETED", merged.first { it.media.id == 1 }.status)
        assertEquals(12, merged.first { it.media.id == 1 }.progress)
        assertTrue(merged.none { it.media.id == 2 })
        assertEquals("COMPLETED", merged.first { it.media.id == 3 }.status)
        assertEquals(8, merged.first { it.media.id == 3 }.progress)
    }

    @Test
    fun aSuccessfulPushDoesNotRewindALaterFrontierOrALivePlayhead() {
        val later = history(episode = 8, positionMs = 0L, durationMs = 0L)
        val kept = historyAfterAniListPush(later, progress = 5, status = "CURRENT")
        assertEquals(8, kept.episode)
        assertEquals(0L, kept.positionMs)
        assertEquals("CURRENT", kept.listStatus)

        val live = history(episode = 4, positionMs = 2_001L, durationMs = 1_400_000L)
        val stillThere = historyAfterAniListPush(live, progress = 5, status = "COMPLETED")
        assertEquals(4, stillThere.episode)
        assertEquals(2_001L, stillThere.positionMs)
        assertEquals("COMPLETED", stillThere.listStatus)

        val caughtUp = history(episode = 4, positionMs = 2_000L, durationMs = 1_400_000L)
        val moved = historyAfterAniListPush(caughtUp, progress = 5, status = "CURRENT")
        assertEquals(5, moved.episode)
        assertEquals(2_000L, moved.positionMs)
    }

    @Test
    fun aPendingPushThatAlreadyMatchesAniListDoesNotFreezeAnOlderPhone() {
        val local = history(episode = 3, positionMs = 90_000L, durationMs = 1_400_000L)
        val merged = merge(local, remoteProgress = 6, pending = 6)
        assertEquals(6, merged.episode)
        assertEquals(0L, merged.positionMs)
    }

    @Test
    fun aFailedPushBlocksAStaleCloudCopyFromUndoingAnUnwatch() {
        val local = history(episode = 3, positionMs = 0L, durationMs = 0L, status = "CURRENT")
        val merged = merge(local, remoteProgress = 8, pending = 2)
        assertEquals(3, merged.episode)
        assertEquals("CURRENT", merged.listStatus)
    }

    @Test
    fun warmPullSkipsViewerWhenUserIdIsCached() {
        val warm = aniListPullIdentity(
            cachedUserId = 42,
            cachedUsername = "fampep",
            viewer = null,
        )
        assertEquals(42, warm!!.userId)
        assertEquals("fampep", warm.username)
        assertEquals(
            null,
            aniListPullIdentity(cachedUserId = 0, cachedUsername = null, viewer = null),
        )
    }

    @Test
    fun mediaListCacheKeyIsStablePerUser() {
        assertEquals("mediaList:v1:42", mediaListCacheKey(42))
        assertEquals("mediaList:v1:7", mediaListCacheKey(7))
    }

    @Test
    fun postDrainMediaListAlwaysBypassesTheWarmTtl() {
        assertTrue(mediaListForceRefreshAfterDrain(interactiveForceRefresh = false, drainedAccepted = 1))
        assertTrue(mediaListForceRefreshAfterDrain(interactiveForceRefresh = true, drainedAccepted = 0))
        assertTrue(mediaListForceRefreshAfterDrain(interactiveForceRefresh = true, drainedAccepted = 3))
        assertFalse(mediaListForceRefreshAfterDrain(interactiveForceRefresh = false, drainedAccepted = 0))
        assertFalse(aniListMediaListUsesBackgroundPace(interactive = true))
        assertTrue(aniListMediaListUsesBackgroundPace(interactive = false))
    }

    @Test
    fun cloudFrontierAdvanceDropsStaleWarm() {
        assertTrue(shouldDropWarmOnFrontierAdvance(previousEpisode = 4, nextEpisode = 7))
        assertFalse(shouldDropWarmOnFrontierAdvance(previousEpisode = 7, nextEpisode = 7))
        assertFalse(shouldDropWarmOnFrontierAdvance(previousEpisode = 8, nextEpisode = 7))
        assertFalse(shouldDropWarmOnFrontierAdvance(previousEpisode = null, nextEpisode = 3))
        assertFalse(shouldDropWarmOnFrontierAdvance(previousEpisode = 0, nextEpisode = 2))
    }

    @Test
    fun frontierAdvanceIdsCoalesceWarmDrops() {
        val previous = mapOf(
            1 to history(episode = 4, positionMs = 0L, durationMs = 0L).copy(anilistId = 1),
            2 to history(episode = 9, positionMs = 0L, durationMs = 0L).copy(anilistId = 2),
            3 to history(episode = 1, positionMs = 0L, durationMs = 0L).copy(anilistId = 3),
        )
        val merged = listOf(
            history(episode = 7, positionMs = 0L, durationMs = 0L).copy(anilistId = 1),
            history(episode = 9, positionMs = 0L, durationMs = 0L).copy(anilistId = 2),
            history(episode = 2, positionMs = 0L, durationMs = 0L).copy(anilistId = 3),
        )
        assertEquals(listOf(1, 3), frontierAdvanceIds(merged, previous))
        val warms = frontierWarmTargets(merged, listOf(1, 3))
        assertEquals(2, warms.size)
        assertEquals(1, warms[0].anilistId)
        assertEquals(7, warms[0].episode)
        assertEquals(3, warms[1].anilistId)
        assertEquals(2, warms[1].episode)
        assertTrue(frontierWarmTargets(merged, emptyList()).isEmpty())
    }

    @Test
    fun frontierWarmSkipsNonContinueStatuses() {
        val completed = history(episode = 12, positionMs = 0L, durationMs = 0L, status = "COMPLETED")
            .copy(anilistId = 10)
        val paused = history(episode = 5, positionMs = 0L, durationMs = 0L, status = "PAUSED")
            .copy(anilistId = 11)
        val dropped = history(episode = 3, positionMs = 0L, durationMs = 0L, status = "DROPPED")
            .copy(anilistId = 12)
        val planning = history(episode = 1, positionMs = 0L, durationMs = 0L, status = "PLANNING")
            .copy(anilistId = 13)
        val unstarted = history(episode = 0, positionMs = 0L, durationMs = 0L, status = "CURRENT")
            .copy(anilistId = 14)
        val watching = history(episode = 4, positionMs = 0L, durationMs = 0L, status = "CURRENT")
            .copy(anilistId = 15)
        assertNull(frontierWarmEpisode(completed))
        assertNull(frontierWarmEpisode(paused))
        assertNull(frontierWarmEpisode(dropped))
        assertNull(frontierWarmEpisode(planning))
        assertNull(frontierWarmEpisode(unstarted))
        assertEquals(4, frontierWarmEpisode(watching))
        assertTrue(
            frontierWarmTargets(
                listOf(completed, paused, dropped, planning, unstarted),
                listOf(10, 11, 12, 13, 14),
            ).isEmpty(),
        )
        val onlyContinue = frontierWarmTargets(
            listOf(completed, watching),
            listOf(10, 15),
        )
        assertEquals(1, onlyContinue.size)
        assertEquals(15, onlyContinue[0].anilistId)
        assertEquals(4, onlyContinue[0].episode)
    }

    @Test
    fun syncResultLabelSurfacesDrainAndFrontier() {
        assertEquals(
            "Synced 12 from AniList",
            aniListSyncResultLabel(AniListSync.Result(imported = 12, username = "x")),
        )
        assertEquals(
            "Synced 12 · pushed 3 · 2 fresher from AniList",
            aniListSyncResultLabel(
                AniListSync.Result(imported = 12, username = "x", pushed = 3, frontierDrops = 2),
            ),
        )
        assertEquals(
            "Synced 12 · 1 fresher · warming 1 from AniList",
            aniListSyncResultLabel(
                AniListSync.Result(
                    imported = 12,
                    username = "x",
                    frontierDrops = 1,
                    frontierWarms = listOf(
                        FrontierWarmTarget(1, 5, "Title", null),
                    ),
                ),
            ),
        )
    }

    @Test
    fun drainFlushKeepsLivePlayheadFromFreshRoom() {
        // Stale snapshot at accept time had no scrub; a playhead landed while
        // GraphQL retries ran. Flush must re-merge against the fresh row.
        val live = history(episode = 5, positionMs = 88_000L, durationMs = 1_400_000L)
        val plans = listOf(
            AniListDrainHistoryPlan(anilistId = 7, progress = 5, status = "CURRENT"),
            AniListDrainHistoryPlan(anilistId = 7, progress = 5, status = "CURRENT"),
        )
        val collapsed = drainHistoryPlansById(plans).values.toList()
        assertEquals(1, collapsed.size)
        val writes = drainHistoryWritesFromFresh(collapsed, mapOf(7 to live))
        assertEquals(1, writes.size)
        assertEquals(5, writes[0].episode)
        assertEquals(88_000L, writes[0].positionMs)
        assertEquals("CURRENT", writes[0].listStatus)
    }

    @Test
    fun concurrentWarmPullJoinsActiveFlight() {
        assertTrue(
            anilistShouldReusePullFlight(
                flightActive = true,
                flightForceRefresh = false,
                requestForceRefresh = false,
            ),
        )
        assertFalse(
            anilistShouldReusePullFlight(
                flightActive = false,
                flightForceRefresh = false,
                requestForceRefresh = false,
            ),
        )
    }

    @Test
    fun forceRefreshDoesNotJoinBackgroundPull() {
        assertFalse(
            anilistShouldReusePullFlight(
                flightActive = true,
                flightForceRefresh = false,
                requestForceRefresh = true,
            ),
        )
        assertTrue(
            anilistShouldInvalidatePullFlightForForceRefresh(
                flightActive = true,
                flightForceRefresh = false,
                requestForceRefresh = true,
            ),
        )
    }

    @Test
    fun sameForceRefreshJoinsActiveFlight() {
        assertTrue(
            anilistShouldReusePullFlight(
                flightActive = true,
                flightForceRefresh = true,
                requestForceRefresh = true,
            ),
        )
        assertFalse(
            anilistShouldInvalidatePullFlightForForceRefresh(
                flightActive = true,
                flightForceRefresh = true,
                requestForceRefresh = true,
            ),
        )
    }

    @Test
    fun backgroundPullJoinsInFlightForceRefresh() {
        assertTrue(
            anilistShouldReusePullFlight(
                flightActive = true,
                flightForceRefresh = true,
                requestForceRefresh = false,
            ),
        )
        assertFalse(
            anilistShouldInvalidatePullFlightForForceRefresh(
                flightActive = true,
                flightForceRefresh = true,
                requestForceRefresh = false,
            ),
        )
    }

    @Test
    fun supersededWarmPullMustNotCommit() {
        assertTrue(anilistPullStillCurrent(flightEpoch = 3L, currentEpoch = 3L))
        assertFalse(anilistPullStillCurrent(flightEpoch = 3L, currentEpoch = 4L))
        try {
            anilistEnsurePullCurrent(flightEpoch = 3L, currentEpoch = 4L)
            throw AssertionError("expected CancellationException")
        } catch (_: kotlinx.coroutines.CancellationException) {
            // Force Sync bumped the epoch — warm import must abort before upsert.
        }
    }

    @Test
    fun drainedWarmPutSkipsWhenWriteEpochMoves() {
        assertTrue(anilistMediaListShouldPutCache(putEpoch = 7L, writeEpochNow = 7L))
        assertFalse(anilistMediaListShouldPutCache(putEpoch = 7L, writeEpochNow = 8L))
        assertFalse(
            anilistShouldStampSyncFailure(
                kotlinx.coroutines.CancellationException("superseded"),
            ),
        )
        assertTrue(anilistShouldStampSyncFailure(IllegalStateException("network")))
    }

    private fun merge(local: WatchHistoryEntity?, remoteProgress: Int, pending: Int?) = mergedPullEntry(
        existing = local,
        anilistId = 7,
        title = "Serial",
        coverImageUrl = "https://cdn.example/cover.jpg",
        malId = 42,
        remoteProgress = remoteProgress,
        remoteStatus = "CURRENT",
        pendingProgress = pending,
        syncedAtEpochMs = 50L,
    )

    private fun history(
        episode: Int,
        positionMs: Long,
        durationMs: Long,
        status: String? = "CURRENT",
    ) = WatchHistoryEntity(
        anilistId = 7,
        title = "Serial",
        coverImageUrl = null,
        episode = episode,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAtEpochMs = 10L,
        listStatus = status,
        malId = 42,
    )
}
