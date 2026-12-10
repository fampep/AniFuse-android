// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.download

import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.servers.PlayableSource

/**
 * What a new save keeps. [maxHeight] caps the HLS rendition the worker picks;
 * 0 is "Best" — the tallest the playlist offers. A single-file source has no
 * renditions to choose from and saves as it streams.
 */
internal enum class DownloadQuality(val label: String, val maxHeight: Int) {
    Best("Best", 0),
    P1080("1080p", 1080),
    P720("720p", 720),
    P480("480p", 480),
}

/**
 * Download settings, kept in the same prefs file the Downloads manager already
 * writes (`anifuse_downloads`).
 */
internal object DownloadSettings {
    private const val PREFS = "anifuse_downloads"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_QUALITY = "quality"

    /** Hold new downloads until the phone is on Wi-Fi. */
    fun wifiOnly(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WIFI_ONLY, false)

    fun setWifiOnly(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_WIFI_ONLY, on).apply()
    }

    /** The remembered quality for new saves. 720p is what the app used before the choice existed. */
    internal fun quality(context: Context): DownloadQuality {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_QUALITY, null)
        return DownloadQuality.entries.firstOrNull { it.name == stored } ?: DownloadQuality.P720
    }

    internal fun setQuality(context: Context, quality: DownloadQuality) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_QUALITY, quality.name).apply()
    }
}

/**
 * The active network is unmetered (Wi-Fi / Ethernet) — the same thing the
 * WorkManager UNMETERED constraint waits for before it starts a save.
 */
internal fun downloadNetworkUnmetered(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}

/** Why a queued save has not started yet, or null when nothing holds it. */
internal fun downloadHoldReason(phase: String, wifiOnly: Boolean, unmetered: Boolean): String? =
    if (wifiOnly && !unmetered && phase == DownloadPhase.QUEUED.name) "Waiting for Wi-Fi" else null

@OptIn(UnstableApi::class)
internal object EpisodeDownloads {
    fun filesRoot(context: Context): java.io.File =
        java.io.File(context.applicationContext.filesDir, "episode-files")

    suspend fun enqueue(
        context: Context,
        anilistId: Int,
        episode: Int,
        title: String,
        source: PlayableSource,
    ) {
        if (anilistId <= 0 || episode < 0) return
        if (offlineBlockReason(source) != null) return
        val app = context.applicationContext as AnikittyApp
        val dao = app.database.episodeDownloadDao()
        val previous = dao.get(anilistId, episode)
        if (previous != null) {
            removeSavedBytes(context, previous)
        }
        val row = EpisodeDownloadEntity(
            anilistId = anilistId,
            episode = episode,
            title = title.ifBlank { "Episode $episode" },
            sourceKey = sourceKey(source),
            url = source.url,
            headersJson = encodeHeaders(source.headers),
            hls = isHlsSource(source),
            stripBytes = resolvedStripBytes(source),
            pngXor = source.pngXor,
            phase = DownloadPhase.QUEUED.name,
            progressPercent = 0,
            localPath = null,
            error = null,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        dao.upsert(row)
        // A job left over from the per-episode names must not run beside the lane.
        WorkManager.getInstance(context).cancelUniqueWork(downloadWorkName(anilistId, episode))
        startLane(context)
    }

    /**
     * Holds a queued or running save. The row keeps its bytes — cached HLS
     * segments stay, a partial file is dropped by the worker that stops — and
     * the lane skips it until [resume].
     *
     * The bump to `updatedAtEpochMs` is what stops the running worker: every
     * progress write is guarded on the generation it started with, so it sees
     * its row changed and leaves instead of flipping the phase back to RUNNING.
     */
    suspend fun pause(context: Context, row: EpisodeDownloadEntity): Boolean {
        val app = context.applicationContext
        val dao = (app as AnikittyApp).database.episodeDownloadDao()
        // Re-read: the list hands over a snapshot, and pausing a row that has
        // since finished would hide a finished file.
        val current = dao.get(row.anilistId, row.episode) ?: return false
        if (current.phase != DownloadPhase.QUEUED.name && current.phase != DownloadPhase.RUNNING.name) return false
        val wrote = dao.setPhase(
            anilistId = current.anilistId,
            episode = current.episode,
            phase = DownloadPhase.PAUSED.name,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        app.getSystemService(NotificationManager::class.java)
            ?.cancel(downloadNotificationId(current.anilistId, current.episode))
        return wrote > 0
    }

    /** Puts a paused save back in line and makes sure a drain pass runs. */
    suspend fun resume(context: Context, row: EpisodeDownloadEntity): Boolean {
        val app = context.applicationContext
        val dao = (app as AnikittyApp).database.episodeDownloadDao()
        val current = dao.get(row.anilistId, row.episode) ?: return false
        if (current.phase != DownloadPhase.PAUSED.name) return false
        val wrote = dao.setPhase(
            anilistId = current.anilistId,
            episode = current.episode,
            phase = DownloadPhase.QUEUED.name,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        if (wrote == 0) return false
        startLane(context)
        return true
    }

    /** Removes every download of one show, saved bytes included. Returns how many rows went. */
    suspend fun removeShow(context: Context, anilistId: Int): Int {
        val app = context.applicationContext
        val dao = (app as AnikittyApp).database.episodeDownloadDao()
        val rows = dao.byShow(anilistId)
        rows.forEach { row -> remove(app, row) }
        return rows.size
    }

    /**
     * Schedules one drain pass. APPEND schedules it after the pass already
     * running, so a row that lands as the current drain decides to stop is not
     * left QUEUED forever.
     */
    private fun startLane(context: Context) {
        val request = OneTimeWorkRequestBuilder<EpisodeDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    // Wi-Fi only holds a new save until the phone is on an
                    // unmetered network; the row stays QUEUED and says why.
                    .setRequiredNetworkType(
                        if (DownloadSettings.wifiOnly(context)) NetworkType.UNMETERED else NetworkType.CONNECTED,
                    )
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(DOWNLOAD_LANE, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    suspend fun remove(context: Context, row: EpisodeDownloadEntity) {
        val app = context.applicationContext
        val dao = (app as AnikittyApp).database.episodeDownloadDao()
        // Drop the row before cancelling work. An HLS save that sees a stop
        // while the row is still current would queue itself again.
        dao.delete(row.anilistId, row.episode)
        // Leave the lane running. Cancelling it here races a save that was just
        // appended, and the drain exits on its own once nothing is queued.
        WorkManager.getInstance(app).cancelUniqueWork(downloadWorkName(row.anilistId, row.episode))
        app.getSystemService(NotificationManager::class.java)
            ?.cancel(downloadNotificationId(row.anilistId, row.episode))
        removeSavedBytes(app, row)
    }
}
