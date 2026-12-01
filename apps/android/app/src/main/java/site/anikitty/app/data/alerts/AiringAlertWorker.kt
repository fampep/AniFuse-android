// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import site.anikitty.app.AnikittyApp
import site.anikitty.app.MainActivity
import site.anikitty.app.R
import site.anikitty.app.data.anilist.AiringSlot

/**
 * Background "new episode" check. The AniList airing schedule is public, so
 * this works for a local-only library too; only shows already in watch history
 * are considered, and each episode is notified once.
 */
class AiringAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!AiringAlerts.isEnabled(context)) return Result.success()
        val app = context.applicationContext as? AnikittyApp ?: return Result.success()
        if (!notificationsAllowed(context)) return Result.success()

        val history = runCatching { app.database.watchHistoryDao().getAll() }
            .getOrDefault(emptyList())
        if (history.isEmpty()) return Result.success()
        val followed = history.associateBy { it.anilistId }

        val nowSec = System.currentTimeMillis() / 1000L
        val slots = withTimeoutOrNull(25_000L) {
            runCatching {
                app.aniList.airingSchedule(
                    nowSec - WINDOW_SEC,
                    nowSec + 60L,
                    newestFirst = true,
                )
            }.getOrDefault(emptyList())
        }.orEmpty()

        val fresh = slots.filter { slot ->
            val entry = followed[slot.anime.id] ?: return@filter false
            slot.airingAtEpochSec in (nowSec - WINDOW_SEC)..nowSec &&
                slot.episode > entry.episodesFinished()
        }.take(MAX_PER_RUN)

        if (fresh.isEmpty()) return Result.success()

        val prefs = context.getSharedPreferences(AiringAlerts.PREFS, Context.MODE_PRIVATE)
        val notified = runCatching {
            JSONObject(prefs.getString(AiringAlerts.KEY_NOTIFIED, "{}") ?: "{}")
        }.getOrDefault(JSONObject())

        val pending = fresh.filter { slot ->
            !notified.has(keyFor(slot))
        }
        if (pending.isEmpty()) return Result.success()

        ensureChannel(context)
        var posted = false
        for (slot in pending) {
            if (post(context, slot)) {
                notified.put(keyFor(slot), nowSec)
                posted = true
            }
        }
        if (posted) {
            prune(notified, nowSec - RETAIN_SEC)
            prefs.edit().putString(AiringAlerts.KEY_NOTIFIED, notified.toString()).apply()
        }
        return Result.success()
    }

    private fun keyFor(slot: AiringSlot): String = "${slot.anime.id}:${slot.episode}"

    private fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "New episodes", NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    description = "Tells you when a new episode of a show you watch is out."
                },
        )
    }

    private fun post(context: Context, slot: AiringSlot): Boolean = runCatching {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TITLE_ID, slot.anime.id)
            putExtra(MainActivity.EXTRA_EPISODE, slot.episode)
        }
        val requestCode = slot.anime.id * 1000 + slot.episode
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kitty)
            .setContentTitle(slot.anime.title)
            .setContentText("Episode ${slot.episode} is out · tap to watch")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        NotificationManagerCompat.from(context).notify(requestCode, notification)
        true
    }.getOrDefault(false)

    private fun prune(notified: JSONObject, cutoffSec: Long) {
        val stale = notified.keys().asSequence().filter { key ->
            notified.optLong(key, 0L) < cutoffSec
        }.toList()
        stale.forEach { notified.remove(it) }
    }

    private companion object {
        const val CHANNEL_ID = "new-episodes"
        const val WINDOW_SEC = 12L * 60L * 60L
        const val RETAIN_SEC = 21L * 24L * 60L * 60L
        const val MAX_PER_RUN = 4
    }
}
