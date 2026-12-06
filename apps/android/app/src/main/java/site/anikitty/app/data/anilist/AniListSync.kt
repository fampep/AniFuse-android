// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import site.anikitty.app.data.local.PendingAniListFavourite
import site.anikitty.app.data.local.PendingAniListFavouriteDao
import site.anikitty.app.data.local.PendingAniListPush
import site.anikitty.app.data.local.PendingAniListPushDao
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.servers.PlayableWarmCache
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import site.anikitty.app.data.mal.MalAccount
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Pulls AniList MediaList into on-device history and pushes local episode progress back.
 */
class AniListSync(
    private val aniList: AniListClient,
    private val auth: AniListAuthStore,
    private val historyDao: WatchHistoryDao,
    private val pendingPushes: PendingAniListPushDao,
    private val pendingFavourites: PendingAniListFavouriteDao,
    /** Disk live-source recall for a title whose Continue frontier jumped. */
    private val onTitleFrontierAdvance: (anilistId: Int) -> Unit = {},
) {
    /** One drain at a time — live marks and NetworkCallback must not double-push. */
    private val drainLock = Mutex()
    /** One MediaList import flight — background 5m pull must not race Sync. */
    private val pullLock = Mutex()
    private val pullScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pullFlight: CompletableDeferred<Result>? = null
    private var pullFlightForceRefresh: Boolean = false
    private var pullJob: Job? = null
    /** Bumped when force Sync supersedes a warm-only flight. */
    private val pullEpoch = AtomicLong(0L)

    /** Wall-clock time of the last successful pull, for the AniList link card. */
    @Volatile var lastSyncedAtMs: Long = 0L
        private set

    data class Result(
        val imported: Int,
        val username: String?,
        /** Pending marks AniList accepted during the pre-import drain. */
        val pushed: Int = 0,
        /** Titles whose Continue episode jumped — warm/disk recalls were cleared. */
        val frontierDrops: Int = 0,
        /** Continue episodes to re-warm after frontier drops (same rows). */
        val frontierWarms: List<FrontierWarmTarget> = emptyList(),
    )

    private data class PullClaim(
        val deferred: CompletableDeferred<Result>,
        val owner: Boolean,
        val epoch: Long,
    )

    /**
     * @param forceRefresh interactive Sync must bypass the 2-minute MediaList
     * cache so another device's progress lands immediately. Periodic background
     * pulls keep the warm body.
     * @param onPhase glass Sync subtitle — Pushing marks, then Importing list.
     * Only the flight owner receives phase callbacks; joiners await [Result].
     */
    suspend fun pull(
        forceRefresh: Boolean = false,
        onPhase: (AniListSyncPhase) -> Unit = {},
    ): Result {
        val claim = pullLock.withLock {
            val active = pullFlight?.takeIf { it.isActive }
            if (active != null &&
                anilistShouldReusePullFlight(
                    flightActive = true,
                    flightForceRefresh = pullFlightForceRefresh,
                    requestForceRefresh = forceRefresh,
                )
            ) {
                return@withLock PullClaim(active, owner = false, epoch = pullEpoch.get())
            }
            // Force Sync must not join a warm-only background body — cancel the
            // Job (not just the Deferred) so pullUnlocked cannot upsert late.
            if (active != null &&
                anilistShouldInvalidatePullFlightForForceRefresh(
                    flightActive = true,
                    flightForceRefresh = pullFlightForceRefresh,
                    requestForceRefresh = forceRefresh,
                )
            ) {
                pullEpoch.incrementAndGet()
                aniList.bumpMediaListWriteEpoch()
                val reason = CancellationException("AniList pull superseded by force refresh")
                pullJob?.cancel(reason)
                pullJob = null
                pullFlight = null
                pullFlightForceRefresh = false
                active.cancel(reason)
            }
            val epoch = if (forceRefresh) {
                pullEpoch.incrementAndGet()
            } else {
                pullEpoch.get()
            }
            val next = CompletableDeferred<Result>()
            pullFlight = next
            pullFlightForceRefresh = forceRefresh
            val job = pullScope.launch {
                try {
                    val result = pullUnlocked(
                        forceRefresh = forceRefresh,
                        onPhase = onPhase,
                        epoch = epoch,
                    )
                    anilistEnsurePullCurrent(epoch, pullEpoch.get())
                    next.complete(result)
                } catch (e: CancellationException) {
                    next.cancel(e)
                    throw e
                } catch (t: Throwable) {
                    next.completeExceptionally(t)
                } finally {
                    pullLock.withLock {
                        if (pullFlight === next) {
                            pullFlight = null
                            pullFlightForceRefresh = false
                            pullJob = null
                        }
                    }
                }
            }
            pullJob = job
            PullClaim(next, owner = true, epoch = epoch)
        }
        return claim.deferred.await()
    }

    private suspend fun pullUnlocked(
        forceRefresh: Boolean,
        onPhase: (AniListSyncPhase) -> Unit,
        epoch: Long,
    ): Result {
        val token = auth.accessToken ?: error("AniList not linked")
        anilistEnsurePullCurrent(epoch, pullEpoch.get())
        // Drain before import so AniList reflects our queue and pending rows
        // still protect merge if a push failed. Never race drain with the list.
        // Interactive Sync paces drain as foreground so it is not stuck behind
        // the background GraphQL pacer.
        onPhase(AniListSyncPhase.Pushing)
        val drained = drainPendingPushes(interactive = forceRefresh)
        coroutineContext.ensureActive()
        anilistEnsurePullCurrent(epoch, pullEpoch.get())
        // Warm installs already know the user — skip Viewer so MediaList is the
        // only paced GraphQL hop on the critical sync path.
        onPhase(AniListSyncPhase.Importing)
        val identity = if (auth.userId > 0) {
            AniListPullIdentity(auth.userId, auth.username)
        } else {
            val viewer = aniList.viewer(token) ?: error("Could not load AniList profile")
            auth.saveViewer(token, viewer)
            AniListPullIdentity(viewer.id, viewer.name)
        }

        // Accepted pushes already invalidate mediaList:, but a racing put or a
        // background pull that drained mid-TTL must still hit the network so
        // the import cannot re-apply a pre-push MediaList body.
        val entries = aniList.mediaListEntries(
            accessToken = token,
            userId = identity.userId,
            forceRefresh = mediaListForceRefreshAfterDrain(
                interactiveForceRefresh = forceRefresh,
                drainedAccepted = drained,
            ),
            // Periodic pulls yield to Home shelf; Sync stays interactive.
            interactive = forceRefresh,
        )
        coroutineContext.ensureActive()
        anilistEnsurePullCurrent(epoch, pullEpoch.get())
        val now = System.currentTimeMillis()
        val entryIds = entries.map { it.media.id }.distinct()
        val existingById = if (entryIds.isEmpty()) {
            emptyMap()
        } else {
            historyDao.getByIds(entryIds).associateBy { it.anilistId }
        }
        val pendingById = pendingPushes.all().associateBy { it.anilistId }
        val pendingDeleteIds = aniListPendingDeleteIds(pendingById.values)
        val merged = entries.mapIndexedNotNull { index, entry ->
            val media = entry.media
            // Pending unlist owns the row — never re-apply MediaList status.
            if (media.id in pendingDeleteIds) {
                val existing = existingById[media.id] ?: return@mapIndexedNotNull null
                return@mapIndexedNotNull existing.copy(
                    listStatus = null,
                    updatedAtEpochMs = maxOf(existing.updatedAtEpochMs, now - index),
                )
            }
            mergedPullEntry(
                existing = existingById[media.id],
                anilistId = media.id,
                title = media.title,
                coverImageUrl = media.coverImageUrl,
                malId = media.malId,
                remoteProgress = entry.progress,
                remoteStatus = entry.status,
                pendingProgress = pendingById[media.id]?.episode,
                pendingStatus = pendingById[media.id]?.status,
                pendingScore = pendingById[media.id]?.score,
                syncedAtEpochMs = now - index,
            )
        }
        anilistEnsurePullCurrent(epoch, pullEpoch.get())
        if (merged.isNotEmpty()) historyDao.upsertAll(merged)
        // Another device moved the Continue frontier — kill warm/disk recalls for
        // the old episode so Home open races the new one instead of a rotten URL.
        val advanced = frontierAdvanceIds(merged, existingById)
        for (anilistId in advanced) {
            PlayableWarmCache.dropTitle(anilistId)
            onTitleFrontierAdvance(anilistId)
        }
        val frontierWarms = frontierWarmTargets(merged, advanced)
        anilistEnsurePullCurrent(epoch, pullEpoch.get())
        lastSyncedAtMs = System.currentTimeMillis()
        return Result(
            imported = merged.size,
            username = identity.username,
            pushed = drained,
            frontierDrops = advanced.size,
            frontierWarms = frontierWarms,
        )
    }

    /**
     * Send queued progress in multi-alias batches so one paced HTTP call covers
     * up to [ANILIST_PUSH_CHUNK] rows. A newer failure that lands while one
     * attempt is in flight stays queued. Returns how many rows AniList accepted.
     */
    suspend fun drainPendingPushes(interactive: Boolean = false): Int = drainLock.withLock {
        drainPendingPushesUnlocked(interactive)
    }

    private suspend fun drainPendingPushesUnlocked(interactive: Boolean): Int {
        val token = auth.accessToken ?: return 0
        if (token.isBlank()) return 0
        // Stamp before the snapshot — an upsert that lands while we wait on
        // GraphQL keeps a newer updatedAt and must not be deleted after a
        // stale episode is accepted.
        val drainStartedAt = System.currentTimeMillis()
        val rows = pendingPushesForDrain(pendingPushes.all()) { it.updatedAtEpochMs }
        var sent = 0
        if (rows.isEmpty()) {
            return drainPendingFavouritesUnlocked()
        }
        val partitioned = aniListDrainPartition(rows)
        // Deletes first — never SaveMediaListEntry a title we are unlisting.
        sent += drainPendingDeletesUnlocked(token, partitioned.deletes, drainStartedAt)
        val saveRows = partitioned.saves
        if (saveRows.isEmpty()) {
            return sent + drainPendingFavouritesUnlocked()
        }
        for (range in pendingPushChunks(saveRows.size, chunkSize = aniListPushChunkSize(interactive))) {
            val chunk = saveRows.subList(range.first, range.last + 1)
            val items = chunk.map { row ->
                val plan = aniListDrainPushPlan(row)
                AniListBatchPushItem(
                    mediaId = row.anilistId,
                    progress = plan.progress,
                    status = plan.status,
                    score = plan.score,
                )
            }
            val accepted = aniList.saveProgressBatch(token, items, interactive = interactive)
            // Queue (id, progress, status, score) only — never snapshot entities
            // across GraphQL retries. Flush re-reads Room so a live playhead
            // saved in the window is kept by historyAfterAniListPush.
            val historyPlans = ArrayList<AniListDrainHistoryPlan>(chunk.size)
            try {
                for (row in chunk) {
                    if (row.anilistId !in accepted) continue
                    sent++
                    clearPendingIfUnchanged(row, drainStartedAt)
                    val plan = aniListDrainPushPlan(row)
                    historyPlans += AniListDrainHistoryPlan(
                        row.anilistId,
                        plan.progress,
                        plan.status,
                        plan.score,
                    )
                }
                // Partial batch: rebatch rejects once, then cap singles so Sync
                // cannot burn N×700ms on a poisoned chunk.
                val rejectedRows = pendingPushRejected(chunk, accepted) { it.anilistId }
                if (pendingPushPartialSuccess(chunk.size, accepted.size) && rejectedRows.isNotEmpty()) {
                    val rejectedItems = rejectedRows.map { row ->
                        val plan = aniListDrainPushPlan(row)
                        AniListBatchPushItem(
                            mediaId = row.anilistId,
                            progress = plan.progress,
                            status = plan.status,
                            score = plan.score,
                        )
                    }
                    val plan = pendingPushRetryPlan(rejectedItems)
                    if (plan.rebatch.isNotEmpty()) {
                        val reAccepted = aniList.saveProgressBatch(
                            token,
                            plan.rebatch,
                            interactive = interactive,
                        )
                        for (row in rejectedRows) {
                            if (row.anilistId !in reAccepted) continue
                            sent++
                            clearPendingIfUnchanged(row, drainStartedAt)
                            val pushPlan = aniListDrainPushPlan(row)
                            historyPlans += AniListDrainHistoryPlan(
                                row.anilistId,
                                pushPlan.progress,
                                pushPlan.status,
                                pushPlan.score,
                            )
                        }
                    }
                    for (item in plan.singles) {
                        val row = rejectedRows.firstOrNull { it.anilistId == item.mediaId } ?: continue
                        val ok = when {
                            item.progress == null -> {
                                // Status/score-only — same contract as live saveList.
                                aniList.saveList(
                                    accessToken = token,
                                    mediaId = item.mediaId,
                                    status = item.status,
                                    score = item.score,
                                )
                            }
                            item.score != null -> {
                                // Progress + score: batch alias supports score;
                                // saveProgress does not.
                                item.mediaId in aniList.saveProgressBatch(
                                    token,
                                    listOf(item),
                                    interactive = interactive,
                                )
                            }
                            else -> aniList.saveProgress(
                                accessToken = token,
                                mediaId = item.mediaId,
                                progress = item.progress,
                                status = item.status ?: "CURRENT",
                                interactive = interactive,
                            )
                        }
                        if (!ok) continue
                        sent++
                        clearPendingIfUnchanged(row, drainStartedAt)
                        historyPlans += AniListDrainHistoryPlan(
                            row.anilistId,
                            item.progress,
                            item.status,
                            item.score,
                        )
                    }
                    // plan.deferred stays queued for the next drain.
                }
            } finally {
                // Retries that throw must still land accepted marks — pending
                // rows were already deleted above.
                flushDrainHistoryPlans(historyDao, historyPlans)
            }
            // Total misses stay queued for the next drain.
        }
        sent += drainPendingFavouritesUnlocked()
        return sent
    }

    /**
     * Desired favourite bits: probe live isFavourite, ToggleFavourite only when
     * remote disagrees, clear when matched or after a successful flip. Mid-flight
     * re-taps keep a newer updatedAt and stay queued.
     */
    private suspend fun drainPendingFavouritesUnlocked(): Int {
        val token = auth.accessToken ?: return 0
        if (token.isBlank()) return 0
        val drainStartedAt = System.currentTimeMillis()
        val rows = pendingPushesForDrain(pendingFavourites.all()) { it.updatedAtEpochMs }
        if (rows.isEmpty()) return 0
        val remotes = runCatchingCancellable {
            aniList.isFavourites(token, rows.map { it.anilistId })
        }.getOrDefault(emptyMap())
        if (remotes.isEmpty()) return 0
        var sent = 0
        for (row in rows) {
            val remote = remotes[row.anilistId] ?: continue
            val action = aniListFavouriteDrainAction(remote, row.desiredFavourite)
            when (action) {
                AniListFavouriteDrainAction.ClearMatched -> {
                    clearFavouriteIfUnchanged(row, drainStartedAt)
                    sent++
                }
                AniListFavouriteDrainAction.Toggle -> {
                    val ok = runCatchingCancellable { aniList.toggleFavourite(token, row.anilistId) }.isSuccess
                    if (!ok) continue
                    clearFavouriteIfUnchanged(row, drainStartedAt)
                    sent++
                }
            }
        }
        return sent
    }

    /**
     * Lookup + DeleteMediaListEntry for [deleteOnly] rows. Already-gone
     * (null entry id) counts as success and still invalidates mediaList.
     */
    private suspend fun drainPendingDeletesUnlocked(
        token: String,
        rows: List<PendingAniListPush>,
        drainStartedAt: Long,
    ): Int {
        if (rows.isEmpty()) return 0
        var sent = 0
        for (row in rows) {
            val outcome = aniListDeleteDrainOutcome(
                lookup = aniList.lookupListEntryId(token, row.anilistId),
            )
            when (outcome) {
                AniListDeleteDrainOutcome.Retry -> continue
                AniListDeleteDrainOutcome.AlreadyGone -> {
                    aniList.invalidateMediaListCache()
                    clearPendingIfUnchanged(row, drainStartedAt)
                    // Mid-flight re-list keeps its pending save — do not wipe
                    // the glass/Room chip while SYNC · N still owns that row.
                    if (aniListShouldApplyDeleteLocally(pendingPushes.get(row.anilistId))) {
                        applyPendingDeleteLocally(row.anilistId)
                    }
                    sent++
                }
                is AniListDeleteDrainOutcome.Delete -> {
                    val ok = aniList.deleteListEntry(token, outcome.entryId)
                    if (!ok) continue
                    clearPendingIfUnchanged(row, drainStartedAt)
                    if (aniListShouldApplyDeleteLocally(pendingPushes.get(row.anilistId))) {
                        applyPendingDeleteLocally(row.anilistId)
                    }
                    sent++
                }
            }
        }
        return sent
    }

    /** Clear listStatus after a landed delete — title remove keeps history. */
    private suspend fun applyPendingDeleteLocally(anilistId: Int) {
        historyDao.get(anilistId)?.let { row ->
            if (row.listStatus != null) {
                historyDao.upsert(
                    row.copy(
                        listStatus = null,
                        updatedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    /**
     * Drop the pending row only when it still matches the episode this drain
     * sent. A newer mark upserted mid-flight keeps its updatedAt / episode.
     */
    private suspend fun clearPendingIfUnchanged(row: PendingAniListPush, drainStartedAt: Long) {
        val queued = pendingPushes.get(row.anilistId) ?: return
        if (
            shouldDeletePendingPush(
                queuedUpdatedAtEpochMs = queued.updatedAtEpochMs,
                pushStartedAtEpochMs = drainStartedAt,
                queuedEpisode = queued.episode,
                sentEpisode = row.episode,
                queuedScore = queued.score,
                sentScore = row.score,
                queuedDeleteOnly = queued.deleteOnly,
                sentDeleteOnly = row.deleteOnly,
            )
        ) {
            pendingPushes.delete(row.anilistId)
        }
    }

    private suspend fun clearFavouriteIfUnchanged(
        row: PendingAniListFavourite,
        drainStartedAt: Long,
    ) {
        val queued = pendingFavourites.get(row.anilistId) ?: return
        if (
            shouldDeletePendingFavourite(
                queuedUpdatedAtEpochMs = queued.updatedAtEpochMs,
                pushStartedAtEpochMs = drainStartedAt,
                queuedDesired = queued.desiredFavourite,
                sentDesired = row.desiredFavourite,
            )
        ) {
            pendingFavourites.delete(row.anilistId)
        }
    }

    /** Live glass chip — offline list marks + favourite toggles still owing AniList. */
    fun observePendingCount(): Flow<Int> = combine(
        pendingPushes.observeCount(),
        pendingFavourites.observeCount(),
    ) { listCount, favCount -> listCount + favCount }

    /**
     * Queue first, then drain in a multi-alias batch. Offline binge marks never
     * wait on a lone saveProgress that can time out before Room records them,
     * and a cluster of marks shares one paced HTTP call with any other pending
     * rows. Returns true when this title left the pending queue.
     */
    suspend fun pushProgress(anilistId: Int, episode: Int, totalEpisodes: Int?): Boolean {
        MalAccount.pushProgress(anilistId, episode, totalEpisodes)
        if (auth.accessToken.isNullOrBlank()) return false
        if (anilistId <= 0 || episode < 0) return false
        val existing = pendingPushes.get(anilistId)
        // Re-list clears a pending unlist so SaveMediaListEntry can land.
        val keepScore = existing?.takeUnless { it.deleteOnly }?.score
        pendingPushes.upsert(
            PendingAniListPush(
                anilistId = anilistId,
                episode = episode,
                totalEpisodes = totalEpisodes?.takeIf { it > 0 },
                updatedAtEpochMs = System.currentTimeMillis(),
                // Episode marks own CURRENT/COMPLETED via aniListPushPlan.
                status = null,
                score = keepScore,
                scoreOnly = false,
                deleteOnly = false,
            ),
        )
        // Interactive drain — coalesce this mark with anything already queued.
        drainPendingPushes(interactive = true)
        return pushProgressLanded(stillPending = pendingPushes.get(anilistId) != null)
    }

    /**
     * Queue a My List status (PAUSED / DROPPED / PLANNING / airing COMPLETED)
     * offline-first. Room already owns the chip; Sync · N drains this row.
     */
    suspend fun pushListStatus(
        anilistId: Int,
        status: String,
        episode: Int,
        totalEpisodes: Int? = null,
    ): Boolean {
        MalAccount.pushStatus(anilistId, status, episode)
        if (auth.accessToken.isNullOrBlank()) return false
        if (anilistId <= 0) return false
        val normalized = status.trim().uppercase()
        if (normalized.isBlank()) return false
        val existing = pendingPushes.get(anilistId)
        val keepScore = existing?.takeUnless { it.deleteOnly }?.score
        pendingPushes.upsert(
            PendingAniListPush(
                anilistId = anilistId,
                episode = episode.coerceAtLeast(existing?.episode ?: 0).coerceAtLeast(0),
                totalEpisodes = totalEpisodes?.takeIf { it > 0 } ?: existing?.totalEpisodes,
                updatedAtEpochMs = System.currentTimeMillis(),
                status = normalized,
                score = keepScore,
                scoreOnly = false,
                deleteOnly = false,
            ),
        )
        drainPendingPushes(interactive = true)
        return pushProgressLanded(stillPending = pendingPushes.get(anilistId) != null)
    }

    /**
     * Queue a title score (0–100) offline-first. Room already owns the stars;
     * Sync · N / interactive drain lands it. Coalesces onto an existing
     * progress or status row without inventing AniList progress.
     */
    suspend fun pushScore(anilistId: Int, score: Int): Boolean {
        MalAccount.pushScore(anilistId, score)
        if (auth.accessToken.isNullOrBlank()) return false
        if (anilistId <= 0) return false
        val clamped = score.coerceIn(0, 100)
        val existing = pendingPushes.get(anilistId)
        // Score after unlist re-lists via score-only SaveMediaListEntry.
        val prior = existing?.takeUnless { it.deleteOnly }
        val scoreOnly = prior == null ||
            (prior.scoreOnly && prior.status.isNullOrBlank())
        pendingPushes.upsert(
            PendingAniListPush(
                anilistId = anilistId,
                episode = prior?.episode ?: 0,
                totalEpisodes = prior?.totalEpisodes,
                updatedAtEpochMs = System.currentTimeMillis(),
                status = prior?.status,
                score = clamped,
                scoreOnly = scoreOnly,
                deleteOnly = false,
            ),
        )
        drainPendingPushes(interactive = true)
        return pushProgressLanded(stillPending = pendingPushes.get(anilistId) != null)
    }

    /**
     * Queue a Remove-from-list offline-first. Glass already cleared the chip /
     * MySpace shelf; Sync · N drains DeleteMediaListEntry. Replaces any
     * pending progress/status/score for this title.
     */
    suspend fun pushDelete(anilistId: Int): Boolean {
        MalAccount.pushDelete(anilistId)
        if (auth.accessToken.isNullOrBlank()) return false
        if (anilistId <= 0) return false
        val existing = pendingPushes.get(anilistId)
        pendingPushes.upsert(
            PendingAniListPush(
                anilistId = anilistId,
                episode = existing?.episode ?: 0,
                totalEpisodes = existing?.totalEpisodes,
                updatedAtEpochMs = System.currentTimeMillis(),
                status = null,
                score = null,
                scoreOnly = false,
                deleteOnly = true,
            ),
        )
        drainPendingPushes(interactive = true)
        return pushProgressLanded(stillPending = pendingPushes.get(anilistId) != null)
    }

    /** Pending score still owed to AniList for this title, if any. */
    suspend fun pendingScore(anilistId: Int): Int? =
        pendingPushes.get(anilistId)?.takeUnless { it.deleteOnly }?.score

    /**
     * Queue a favourite heart offline-first. Glass already flipped; Sync · N /
     * interactive drain lands ToggleFavourite only when remote disagrees.
     * [title] / cover / malId seed MySpace Favourites when history has no row.
     */
    suspend fun pushFavourite(
        anilistId: Int,
        desiredFavourite: Boolean,
        title: String = "",
        coverImageUrl: String? = null,
        malId: Int? = null,
    ): Boolean {
        if (auth.accessToken.isNullOrBlank()) return false
        if (anilistId <= 0) return false
        val existing = pendingFavourites.get(anilistId)
        pendingFavourites.upsert(
            PendingAniListFavourite(
                anilistId = anilistId,
                desiredFavourite = desiredFavourite,
                updatedAtEpochMs = System.currentTimeMillis(),
                title = title.trim().ifEmpty { existing?.title.orEmpty() },
                coverImageUrl = coverImageUrl ?: existing?.coverImageUrl,
                malId = malId ?: existing?.malId,
            ),
        )
        drainPendingPushes(interactive = true)
        return pushProgressLanded(stillPending = pendingFavourites.get(anilistId) != null)
    }

    /** Pending desired favourite for this title, if any. */
    suspend fun pendingFavourite(anilistId: Int): Boolean? =
        pendingFavourites.get(anilistId)?.desiredFavourite

    /** Queued favourite rows — MySpace Favourites overlay + local summaries. */
    suspend fun pendingFavouriteRows(): List<PendingAniListFavourite> = pendingFavourites.all()

    /** All queued desired hearts — MySpace Favourites overlay. */
    suspend fun pendingFavouriteDesiredById(): Map<Int, Boolean> =
        pendingFavourites.all().associate { it.anilistId to it.desiredFavourite }

    /**
     * Shelf refresh key — COUNT(*) alone misses desired flips that REPLACE the
     * same anilistId. Stamp includes desired bit + updatedAt.
     */
    fun observeFavouritePendingStamp(): Flow<String> =
        pendingFavourites.observeAll().map { rows -> pendingFavouriteShelfStamp(rows) }

    /** Glass Sync · N already folds this in; prefer [observeFavouritePendingStamp] for shelves. */
    fun observeFavouritePendingCount(): Flow<Int> = pendingFavourites.observeCount()

    /** True when a Remove-from-list is still queued for this title. */
    suspend fun isPendingDelete(anilistId: Int): Boolean =
        pendingPushes.get(anilistId)?.deleteOnly == true

    /** Anilist ids with a pending unlist — MySpace overlays these as removed. */
    suspend fun pendingDeleteIds(): Set<Int> =
        aniListPendingDeleteIds(pendingPushes.all())
}

/**
 * Live mark outcome after an offline-first queue + drain. Still-pending means
 * AniList rejected or the network dropped — Room still owns the episode.
 */
internal fun pushProgressLanded(stillPending: Boolean): Boolean = !stillPending

/** Glass Sync / mark chip while offline marks wait for a drain. */
internal fun aniListPendingPushPill(queuedCount: Int): String? =
    if (queuedCount > 0) "SYNC · $queuedCount" else null

/** Accepted drain mark waiting for a fresh Room merge at flush. */
internal data class AniListDrainHistoryPlan(
    val anilistId: Int,
    /** Null = status/score-only; Room episode / AniList progress stay put. */
    val progress: Int?,
    /** Null = score-only; Room listStatus stays put. */
    val status: String?,
    /** Null = leave Room listScore untouched. */
    val score: Int? = null,
)

/**
 * Re-read history at flush so a playhead that landed during GraphQL retries
 * is not overwritten by a stale snapshot. Last plan per id wins.
 */
internal suspend fun flushDrainHistoryPlans(
    historyDao: WatchHistoryDao,
    plans: List<AniListDrainHistoryPlan>,
) {
    if (plans.isEmpty()) return
    val latest = drainHistoryPlansById(plans)
    val fresh = historyDao.getByIds(latest.keys.toList()).associateBy { it.anilistId }
    val writes = drainHistoryWritesFromFresh(latest.values.toList(), fresh)
    if (writes.isNotEmpty()) historyDao.upsertAll(writes)
}

/** Collapse duplicate accepts so one Room write lands per title. */
internal fun drainHistoryPlansById(
    plans: List<AniListDrainHistoryPlan>,
): Map<Int, AniListDrainHistoryPlan> {
    val latest = LinkedHashMap<Int, AniListDrainHistoryPlan>(plans.size)
    for (plan in plans) latest[plan.anilistId] = plan
    return latest
}

/**
 * Apply accepted progress onto **fresh** Room rows. A live scrub that landed
 * after the GraphQL round-trip is preserved by [historyAfterAniListPush].
 */
internal fun drainHistoryWritesFromFresh(
    plans: List<AniListDrainHistoryPlan>,
    freshById: Map<Int, WatchHistoryEntity>,
): List<WatchHistoryEntity> {
    if (plans.isEmpty()) return emptyList()
    val writes = ArrayList<WatchHistoryEntity>(plans.size)
    for (plan in plans) {
        val existing = freshById[plan.anilistId] ?: continue
        writes += historyAfterAniListPush(
            existing,
            plan.progress,
            plan.status,
            plan.score,
        )
    }
    return writes
}

/**
 * What one finished-episode count becomes on AniList.
 * [progress] null = status/score-only SaveMediaListEntry (omit progress).
 * [status] null = score-only (omit status).
 */
internal data class AniListPushPlan(
    val progress: Int?,
    val status: String?,
    val score: Int? = null,
)

internal fun aniListPushPlan(episode: Int, totalEpisodes: Int?): AniListPushPlan {
    val completed = totalEpisodes != null && totalEpisodes > 0 && episode >= totalEpisodes
    return if (completed) {
        AniListPushPlan(progress = totalEpisodes ?: episode, status = "COMPLETED")
    } else {
        AniListPushPlan(progress = episode, status = "CURRENT")
    }
}

/**
 * True when a stored status must omit GraphQL progress (live saveList parity).
 * Home Plan / seeded Pause / airing Done invent episode 1 or would rewind a
 * higher remote count. A coalesced real watch (episode > 1, or COMPLETED with
 * a known total) keeps progress so Pause after binge still lands on AniList.
 */
internal fun aniListDrainStatusOnly(row: PendingAniListPush): Boolean {
    val override = row.status?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    val status = override.uppercase()
    val total = row.totalEpisodes?.takeIf { it > 0 }
    if (status == "COMPLETED" && total == null) return true
    if (status == "COMPLETED" && total != null && row.episode >= total) return false
    if (row.episode > 1) return false
    return true
}

/**
 * True when drain must send score without inventing progress/status.
 * Cleared by [AniListSync.pushProgress] / [AniListSync.pushListStatus] coalesce.
 */
internal fun aniListDrainScoreOnly(row: PendingAniListPush): Boolean =
    row.scoreOnly && row.score != null && row.status.isNullOrBlank() && !row.deleteOnly

/**
 * True when drain must DeleteMediaListEntry instead of SaveMediaListEntry.
 * Cleared by [AniListSync.pushProgress] / [AniListSync.pushListStatus] /
 * [AniListSync.pushScore] coalesce (re-list).
 */
internal fun aniListDrainDeleteOnly(row: PendingAniListPush): Boolean = row.deleteOnly

/**
 * After a landed DeleteMediaListEntry + [clearPendingIfUnchanged], wipe Room
 * listStatus only when the delete still owns the queue (cleared or a newer
 * deleteOnly). A mid-flight re-list (`deleteOnly = false`) keeps its chip.
 */
internal fun aniListShouldApplyDeleteLocally(queuedAfterClear: PendingAniListPush?): Boolean =
    queuedAfterClear == null || queuedAfterClear.deleteOnly

/** Split pending rows so deletes never ride a SaveMediaListEntry batch. */
internal data class AniListDrainPartition(
    val deletes: List<PendingAniListPush>,
    val saves: List<PendingAniListPush>,
)

internal fun aniListDrainPartition(rows: List<PendingAniListPush>): AniListDrainPartition {
    if (rows.isEmpty()) return AniListDrainPartition(emptyList(), emptyList())
    val deletes = ArrayList<PendingAniListPush>(rows.size)
    val saves = ArrayList<PendingAniListPush>(rows.size)
    for (row in rows) {
        if (aniListDrainDeleteOnly(row)) deletes += row else saves += row
    }
    return AniListDrainPartition(deletes = deletes, saves = saves)
}

/** Pending unlist media ids for MySpace / pull overlay. */
internal fun aniListPendingDeleteIds(rows: Iterable<PendingAniListPush>): Set<Int> =
    rows.mapNotNullTo(LinkedHashSet()) { row ->
        if (aniListDrainDeleteOnly(row)) row.anilistId else null
    }

/**
 * Session bulk removals plus offline pending deletes — MySpace shelves hide both.
 */
internal fun mySpaceEffectiveRemovedIds(
    sessionRemovedIds: Set<Int>,
    pendingDeleteIds: Set<Int>,
): Set<Int> {
    if (pendingDeleteIds.isEmpty()) return sessionRemovedIds
    if (sessionRemovedIds.isEmpty()) return pendingDeleteIds
    return sessionRemovedIds + pendingDeleteIds
}

/**
 * Lookup → delete drain step. Network/GraphQL failure retries next drain;
 * null entry means already off the list (success + invalidate).
 */
internal sealed class AniListDeleteDrainOutcome {
    data object Retry : AniListDeleteDrainOutcome()
    data object AlreadyGone : AniListDeleteDrainOutcome()
    data class Delete(val entryId: Int) : AniListDeleteDrainOutcome()
}

internal fun aniListDeleteDrainOutcome(lookup: Result<Int?>): AniListDeleteDrainOutcome =
    lookup.fold(
        onSuccess = { id ->
            if (id == null || id <= 0) {
                AniListDeleteDrainOutcome.AlreadyGone
            } else {
                AniListDeleteDrainOutcome.Delete(id)
            }
        },
        onFailure = { AniListDeleteDrainOutcome.Retry },
    )

/**
 * Drain plan for one pending save row. Stored status overrides CURRENT/COMPLETED
 * from episode. [aniListDrainStatusOnly] rows omit progress; [aniListDrainScoreOnly]
 * rows omit progress and status; coalesced watch marks keep progress + status.
 * Callers must partition [aniListDrainDeleteOnly] rows out first.
 */
internal fun aniListDrainPushPlan(row: PendingAniListPush): AniListPushPlan {
    check(!aniListDrainDeleteOnly(row)) {
        "deleteOnly rows must drain via DeleteMediaListEntry, not SaveMediaListEntry"
    }
    val score = row.score?.coerceIn(0, 100)
    if (aniListDrainScoreOnly(row)) {
        return AniListPushPlan(progress = null, status = null, score = score)
    }
    val override = row.status?.trim()?.takeIf { it.isNotEmpty() }
    if (override == null) {
        return aniListPushPlan(row.episode, row.totalEpisodes).copy(score = score)
    }
    val status = override.uppercase()
    if (aniListDrainStatusOnly(row)) {
        return AniListPushPlan(progress = null, status = status, score = score)
    }
    return aniListPushPlan(row.episode, row.totalEpisodes).copy(status = status, score = score)
}

/**
 * Glass star tap → AniList 0–100. Tapping the active rung clears the score.
 */
internal fun titleScoreToggle(currentScore: Int, point: Int): Int {
    val rung = point.coerceIn(1, 10)
    return if (currentScore / 10 == rung) 0 else rung * 10
}

/**
 * Bulk MySpace "Watched" progress before Room + offline queue.
 * Movies and known totals finish the series; unknown totals keep the best
 * local count so [mySpaceCompletedPushPlan] can still force COMPLETED.
 */
internal fun mySpaceBulkCompletedProgress(
    movie: Boolean,
    knownEpisodes: Int?,
    listProgress: Int?,
    historyEpisode: Int?,
): Int = when {
    movie -> 1
    knownEpisodes != null && knownEpisodes > 0 -> knownEpisodes
    else -> (listProgress ?: historyEpisode ?: 1).coerceAtLeast(1)
}

/**
 * Offline [AniListSync.pushProgress] args for a MySpace COMPLETED mark.
 * Unknown series totals reuse [progress] as total so aniListPushPlan lands
 * COMPLETED instead of a live saveList-only hop that blocked Room.
 */
internal data class MySpaceCompletedPush(val episode: Int, val totalEpisodes: Int)

internal fun mySpaceCompletedPushPlan(
    progress: Int,
    knownEpisodes: Int?,
): MySpaceCompletedPush {
    val total = (knownEpisodes?.takeIf { it > 0 } ?: progress).coerceAtLeast(1)
    return MySpaceCompletedPush(episode = total, totalEpisodes = total)
}

/** Compose key for MySpace Favourites — flips when desired or stamp changes. */
internal fun pendingFavouriteShelfStamp(rows: List<PendingAniListFavourite>): String =
    rows.sortedBy { it.anilistId }.joinToString("|") {
        "${it.anilistId}:${if (it.desiredFavourite) 1 else 0}:${it.updatedAtEpochMs}"
    }

/** Seed Favourites posters from queued hearts when history / MediaList lack a row. */
internal fun pendingFavouriteLocalSummaries(
    rows: List<PendingAniListFavourite>,
): Map<Int, AnimeSummary> {
    val out = LinkedHashMap<Int, AnimeSummary>(rows.size)
    for (row in rows) {
        val title = row.title.trim().takeIf { it.isNotEmpty() } ?: continue
        out[row.anilistId] = AnimeSummary(
            id = row.anilistId,
            title = title,
            coverImageUrl = row.coverImageUrl,
            episodes = null,
            format = null,
            averageScore = null,
            malId = row.malId,
        )
    }
    return out
}

/**
 * Overlay offline desired hearts onto the Favourites shelf. Queued unfav
 * drops a remote row; queued fav prepends a local [AnimeSummary] until drain
 * lands ToggleFavourite. Empty pending returns [remote] unchanged.
 */
internal fun mySpaceOverlayPendingFavourites(
    remote: List<AnimeSummary>,
    pendingDesiredById: Map<Int, Boolean>,
    localById: Map<Int, AnimeSummary>,
): List<AnimeSummary> {
    if (pendingDesiredById.isEmpty()) return remote
    val out = ArrayList<AnimeSummary>(remote.size + pendingDesiredById.size)
    val seen = HashSet<Int>(remote.size + pendingDesiredById.size)
    for (anime in remote) {
        if (pendingDesiredById[anime.id] == false) continue
        out += anime
        seen += anime.id
    }
    for ((id, desired) in pendingDesiredById) {
        if (!desired || id in seen) continue
        val local = localById[id] ?: continue
        out += local
        seen += id
    }
    return out
}

/**
 * Keep MySpace glass shelves honest after offline bulk marks. A MediaList
 * refetch can return a cached pre-push body — overlay Room COMPLETED and drop
 * ids the user just removed so Watching/Completed tabs match history.
 */
internal fun mySpaceOverlayLocalMarks(
    remote: List<AniListMediaListEntry>,
    historyById: Map<Int, WatchHistoryEntity>,
    removedIds: Set<Int> = emptySet(),
): List<AniListMediaListEntry> {
    if (remote.isEmpty() && historyById.isEmpty() && removedIds.isEmpty()) return remote
    val out = ArrayList<AniListMediaListEntry>(remote.size + 4)
    val seen = HashSet<Int>(remote.size + 4)
    for (entry in remote) {
        val id = entry.media.id
        if (id in removedIds) continue
        seen += id
        val local = historyById[id]
        val localStatus = local?.listStatus?.trim()?.takeIf { it.isNotEmpty() }
        if (
            localStatus != null &&
            !localStatus.equals(entry.status, ignoreCase = true)
        ) {
            out += entry.copy(
                status = localStatus.uppercase(),
                progress = maxOf(entry.progress, local!!.episode).coerceAtLeast(0),
            )
        } else {
            out += entry
        }
    }
    for ((id, local) in historyById) {
        if (id in seen || id in removedIds) continue
        val localStatus = local.listStatus?.trim()?.takeIf { it.isNotEmpty() } ?: continue
        out += AniListMediaListEntry(
            status = localStatus.uppercase(),
            progress = local.episode.coerceAtLeast(0),
            media = AnimeSummary(
                id = id,
                title = local.title,
                coverImageUrl = local.coverImageUrl,
                episodes = null,
                format = null,
                averageScore = null,
                malId = local.malId,
            ),
            id = 0,
        )
    }
    return out
}

/**
 * Title-page My List → Done may queue [AniListSync.pushProgress] only when a
 * real series total is known. Airing titles leave episodes null — inventing
 * total from lastWatchedEp would complete AniList at episode 1 and rewind
 * a higher remote count. Those stay status-only saveList.
 */
internal fun titleCompletedMayPushProgress(knownEpisodes: Int?): Boolean =
    knownEpisodes != null && knownEpisodes > 0

/**
 * Offline pushProgress args for title Done when [titleCompletedMayPushProgress].
 */
internal data class CompletedListPush(val episode: Int, val totalEpisodes: Int)

internal fun completedListPushPlan(knownEpisodes: Int): CompletedListPush {
    val total = knownEpisodes.coerceAtLeast(1)
    return CompletedListPush(episode = total, totalEpisodes = total)
}

/** Episode count stored locally when marking a title COMPLETED. */
internal fun titleCompletedLocalProgress(
    knownEpisodes: Int?,
    lastWatchedEpisode: Int,
): Int = (knownEpisodes?.takeIf { it > 0 } ?: lastWatchedEpisode).coerceAtLeast(1)

/**
 * A push that started before the queued row was written may delete it.
 * A newer failure / episode that lands while that attempt is in flight stays
 * queued — either by updatedAt or by a mismatched episode count.
 */
internal fun shouldDeletePendingPush(
    queuedUpdatedAtEpochMs: Long,
    pushStartedAtEpochMs: Long,
    queuedEpisode: Int? = null,
    sentEpisode: Int? = null,
    queuedScore: Int? = null,
    sentScore: Int? = null,
    queuedDeleteOnly: Boolean? = null,
    sentDeleteOnly: Boolean? = null,
): Boolean {
    if (queuedUpdatedAtEpochMs > pushStartedAtEpochMs) return false
    if (queuedEpisode != null && sentEpisode != null && queuedEpisode != sentEpisode) return false
    if (queuedScore != sentScore) return false
    if (
        queuedDeleteOnly != null &&
        sentDeleteOnly != null &&
        queuedDeleteOnly != sentDeleteOnly
    ) {
        return false
    }
    return true
}

/**
 * Drop a favourite drain row only when desired bit and stamp still match what
 * this flight sent. A newer heart tap keeps the queue.
 */
internal fun shouldDeletePendingFavourite(
    queuedUpdatedAtEpochMs: Long,
    pushStartedAtEpochMs: Long,
    queuedDesired: Boolean,
    sentDesired: Boolean,
): Boolean {
    if (queuedUpdatedAtEpochMs > pushStartedAtEpochMs) return false
    if (queuedDesired != sentDesired) return false
    return true
}

/** Drain step for one pending favourite against live AniList isFavourite. */
internal enum class AniListFavouriteDrainAction {
    ClearMatched,
    Toggle,
}

internal fun aniListFavouriteDrainAction(
    remoteFavourite: Boolean,
    desiredFavourite: Boolean,
): AniListFavouriteDrainAction =
    if (remoteFavourite == desiredFavourite) {
        AniListFavouriteDrainAction.ClearMatched
    } else {
        AniListFavouriteDrainAction.Toggle
    }

/** Glass heart while a desired favourite is still queued. */
internal fun aniListFavouriteOptimistic(
    baseFavourite: Boolean,
    pendingDesired: Boolean?,
): Boolean = pendingDesired ?: baseFavourite

/**
 * A failed save used to still rewrite the phone. A later frontier (mark watched
 * stores the next episode) or a live playhead stays put.
 */
internal fun historyAfterAniListPush(
    existing: WatchHistoryEntity,
    progress: Int?,
    status: String?,
    score: Int? = null,
): WatchHistoryEntity {
    val withScore = if (score != null) {
        existing.copy(listScore = score.coerceIn(0, 100))
    } else {
        existing
    }
    // Score-only drain — stars flip, episode / status / scrub stay local.
    if (progress == null && status == null) return withScore
    // Status-only drain — chip flips, episode / scrub stay local.
    if (progress == null) return withScore.copy(listStatus = status)
    val keepFrontier = withScore.episode > progress || withScore.positionMs > 2_000L
    return if (keepFrontier) {
        withScore.copy(listStatus = status)
    } else {
        withScore.copy(
            listStatus = status,
            episode = progress.coerceAtLeast(withScore.episode),
        )
    }
}

/**
 * Cloud progress must not rewind a phone that is already further along, or
 * replace a row whose failed push has not landed yet.
 */
internal fun mergedPullEntry(
    existing: WatchHistoryEntity?,
    anilistId: Int,
    title: String,
    coverImageUrl: String?,
    malId: Int?,
    remoteProgress: Int,
    remoteStatus: String,
    pendingProgress: Int?,
    syncedAtEpochMs: Long,
    pendingStatus: String? = null,
    pendingScore: Int? = null,
): WatchHistoryEntity {
    val remoteEpisode = remoteProgress.coerceAtLeast(0)
    val localAhead = existing != null && existing.episode > remoteEpisode
    val pendingOwnsRow = existing != null &&
        pendingProgress != null &&
        pendingProgress != remoteEpisode
    val pendingStatusOwns = existing != null &&
        !pendingStatus.isNullOrBlank() &&
        !pendingStatus.equals(remoteStatus, ignoreCase = true)
    val keepLocal = localAhead || pendingOwnsRow || pendingStatusOwns
    val keepScrub = existing != null &&
        !keepLocal &&
        existing.episode == remoteEpisode &&
        existing.positionMs > 2_000L
    // MediaList import has no score — keep Room stars; pending score wins.
    val listScore = when {
        pendingScore != null -> pendingScore.coerceIn(0, 100)
        else -> existing?.listScore
    }
    return WatchHistoryEntity(
        anilistId = anilistId,
        title = title.ifBlank { existing?.title.orEmpty() },
        coverImageUrl = coverImageUrl ?: existing?.coverImageUrl,
        episode = if (keepLocal) existing!!.episode else remoteEpisode,
        positionMs = when {
            keepLocal -> existing!!.positionMs
            keepScrub -> existing!!.positionMs
            else -> 0L
        },
        durationMs = when {
            keepLocal -> existing!!.durationMs
            keepScrub -> existing!!.durationMs
            else -> 0L
        },
        updatedAtEpochMs = maxOf(existing?.updatedAtEpochMs ?: 0L, syncedAtEpochMs),
        listStatus = if (keepLocal) existing!!.listStatus ?: remoteStatus else remoteStatus,
        malId = malId ?: existing?.malId,
        listScore = listScore,
    )
}

/** Cached Viewer fields used to skip a GraphQL hop on warm AniList pulls. */
internal data class AniListPullIdentity(
    val userId: Int,
    val username: String?,
)

internal fun aniListPullIdentity(
    cachedUserId: Int,
    cachedUsername: String?,
    viewer: AniListViewer?,
): AniListPullIdentity? {
    if (cachedUserId > 0) return AniListPullIdentity(cachedUserId, cachedUsername)
    if (viewer != null) return AniListPullIdentity(viewer.id, viewer.name)
    return null
}

/**
 * After drain lands rows on AniList, the next MediaList read must not reuse a
 * warm 2-minute body — even on a non-interactive background pull.
 */
internal fun mediaListForceRefreshAfterDrain(
    interactiveForceRefresh: Boolean,
    drainedAccepted: Int,
): Boolean = interactiveForceRefresh || drainedAccepted > 0

/** Background MediaList pulls must not starve interactive mark/Sync GraphQL. */
internal fun aniListMediaListUsesBackgroundPace(interactive: Boolean): Boolean = !interactive

/** Cloud progress jumped past the phone's Continue episode. */
internal fun shouldDropWarmOnFrontierAdvance(
    previousEpisode: Int?,
    nextEpisode: Int,
): Boolean = previousEpisode != null && previousEpisode > 0 && nextEpisode > previousEpisode

/**
 * Titles whose Continue episode jumped during import — one pass for warm/disk
 * recall drops so Home open races the new frontier instead of a rotten URL.
 */
internal fun frontierAdvanceIds(
    merged: List<WatchHistoryEntity>,
    previousById: Map<Int, WatchHistoryEntity>,
): List<Int> = merged.mapNotNull { row ->
    val previous = previousById[row.anilistId]?.episode
    if (shouldDropWarmOnFrontierAdvance(previous, row.episode)) row.anilistId else null
}

/** One Continue episode to re-warm after a frontier drop. */
data class FrontierWarmTarget(
    val anilistId: Int,
    val episode: Int,
    val title: String,
    val malId: Int?,
)

/**
 * Map advanced ids to Continue cue episodes so background warm fills the hole
 * left by [PlayableWarmCache.dropTitle]. COMPLETED / PAUSED / DROPPED /
 * PLANNING (and unstarted CURRENT) never appear on Continue — skip them so
 * they cannot starve the frontier warm parallel slots.
 */
internal fun frontierWarmTargets(
    merged: List<WatchHistoryEntity>,
    advancedIds: Collection<Int>,
): List<FrontierWarmTarget> {
    if (advancedIds.isEmpty()) return emptyList()
    val want = advancedIds.toHashSet()
    return merged.mapNotNull { row ->
        if (row.anilistId !in want) return@mapNotNull null
        val episode = frontierWarmEpisode(row) ?: return@mapNotNull null
        if (row.anilistId <= 0 || episode <= 0) return@mapNotNull null
        FrontierWarmTarget(
            anilistId = row.anilistId,
            episode = episode,
            title = row.title,
            malId = row.malId,
        )
    }
}

/**
 * Continue-card episode for a freshly imported frontier row.
 * Null when the title would not appear on Continue — do not fall back to
 * [WatchHistoryEntity.episode] (that warmed COMPLETED shelves).
 */
internal fun frontierWarmEpisode(row: WatchHistoryEntity): Int? =
    site.anikitty.app.data.local.continueCue(row)?.episode?.coerceAtLeast(1)

/** Glass Sync phases — drain first, then MediaList import. */
enum class AniListSyncPhase {
    Pushing,
    Importing,
}

/**
 * Join an in-flight pull when the active flight is at least as strong as the
 * request. Warm joins warm or force; force only joins force.
 */
internal fun anilistShouldReusePullFlight(
    flightActive: Boolean,
    flightForceRefresh: Boolean,
    requestForceRefresh: Boolean,
): Boolean {
    if (!flightActive) return false
    if (requestForceRefresh && !flightForceRefresh) return false
    return true
}

/**
 * Interactive Sync must not await a warm-only background MediaList body —
 * that body can stamp a pre-Sync cache over the Sync result.
 */
internal fun anilistShouldInvalidatePullFlightForForceRefresh(
    flightActive: Boolean,
    flightForceRefresh: Boolean,
    requestForceRefresh: Boolean,
): Boolean {
    if (!flightActive || !requestForceRefresh) return false
    return !flightForceRefresh
}

/** True while this pull flight still owns the coalesce epoch. */
internal fun anilistPullStillCurrent(flightEpoch: Long, currentEpoch: Long): Boolean =
    flightEpoch == currentEpoch

/** Throw when force Sync superseded this warm import mid-flight. */
internal fun anilistEnsurePullCurrent(flightEpoch: Long, currentEpoch: Long) {
    if (!anilistPullStillCurrent(flightEpoch, currentEpoch)) {
        throw CancellationException("AniList pull superseded")
    }
}

/**
 * MediaList cache put is allowed only while the write epoch still matches the
 * value captured after this flight's own force bump. A later Sync bump retires
 * drained-warm puts that used forceRefresh=true.
 */
internal fun anilistMediaListShouldPutCache(
    putEpoch: Long,
    writeEpochNow: Long,
): Boolean = putEpoch == writeEpochNow

/**
 * Cancellation means a warm flight was superseded by Sync (or the waiter left
 * while NonCancellable owns the label). Never clear the Sync phase chip.
 */
internal fun anilistShouldStampSyncFailure(error: Throwable): Boolean =
    error !is CancellationException

/** Result line after Sync finishes — surfaces drain + frontier wins. */
internal fun aniListSyncResultLabel(result: AniListSync.Result): String {
    val extras = buildList {
        if (result.pushed > 0) add("pushed ${result.pushed}")
        if (result.frontierDrops > 0) add("${result.frontierDrops} fresher")
        if (result.frontierWarms.isNotEmpty()) add("warming ${result.frontierWarms.size}")
    }
    return if (extras.isEmpty()) {
        "Synced ${result.imported} from AniList"
    } else {
        "Synced ${result.imported} · ${extras.joinToString(" · ")} from AniList"
    }
}
