// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.local.WatchHistoryEntity

/**
 * Local "new episode" check, the fallback when server push (FCM) is not set
 * up, and a safety net when it is. The AniList airing schedule is public, so
 * this works for a local-only library too; only shows in watch history are
 * considered, and each episode is notified once across both paths.
 */
class AiringAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!AiringAlerts.isEnabled(context)) return Result.success()
        val app = context.applicationContext as? AnikittyApp ?: return Result.success()
        if (!AiringAlerts.notificationsAllowed(context)) return Result.success()

        val history = runCatching { app.database.watchHistoryDao().getAll() }
            .getOrDefault(emptyList())
        val followed = followedForAlerts(history).associateBy { it.anilistId }
        if (followed.isEmpty()) return Result.success()

        val nowSec = System.currentTimeMillis() / 1000L
        val slots = withTimeoutOrNull(25_000L) {
            runCatching {
                app.aniList.airingSchedule(
                    nowSec - WINDOW_SEC,
                    nowSec + SOON_SEC,
                    newestFirst = true,
                )
            }.getOrDefault(emptyList())
        }.orEmpty()

        val aired = freshEpisodes(slots, followed, nowSec).take(MAX_PER_RUN)
        for (slot in aired) {
            EpisodeNotifier.postEpisodeOut(context, slot.toAlert())
        }
        val soon = slots.filter { slot ->
            val entry = followed[slot.anime.id] ?: return@filter false
            slot.airingAtEpochSec in (nowSec + 1)..(nowSec + SOON_SEC) &&
                slot.episode == entry.episodesFinished() + 1
        }.take(MAX_PER_RUN)
        for (slot in soon) {
            EpisodeNotifier.postAiringSoon(context, slot.toAlert(), slot.airingAtEpochSec)
        }
        return Result.success()
    }

    private fun AiringSlot.toAlert() = EpisodeAlert(anime.id, episode, anime.title, anime.coverImageUrl)

    private companion object {
        const val WINDOW_SEC = 12L * 60L * 60L
        // The check runs every six hours; a three-hour look-ahead catches most
        // "airs in 2h" moments without a separate exact alarm.
        const val SOON_SEC = 3L * 60L * 60L
        const val MAX_PER_RUN = 4
    }
}

/** Shows worth alerting on: anything in history that is not finished or dropped. */
internal fun followedForAlerts(history: List<WatchHistoryEntity>): List<WatchHistoryEntity> =
    history.filter { entry ->
        val status = entry.listStatus?.uppercase()
        status != "COMPLETED" && status != "DROPPED"
    }.sortedByDescending { it.updatedAtEpochMs }

/** Episodes that aired in the window and are past what the user has watched. */
internal fun freshEpisodes(
    slots: List<AiringSlot>,
    followed: Map<Int, WatchHistoryEntity>,
    nowSec: Long,
    windowSec: Long = 12L * 60L * 60L,
): List<AiringSlot> = slots.filter { slot ->
    val entry = followed[slot.anime.id] ?: return@filter false
    slot.airingAtEpochSec in (nowSec - windowSec)..nowSec && slot.episode > entry.episodesFinished()
}
