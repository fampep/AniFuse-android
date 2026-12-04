// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * "Tell me when a new episode is out" — a 6-hour WorkManager check against the
 * public AniList airing schedule that also plans exact alarms at airing time, filtered to shows already in watch history.
 * No AniList account needed: the schedule is public and the history is local.
 */
object AiringAlerts {
    const val PREFS = "anikitty_alerts"
    const val KEY_ENABLED = "episode_alerts"
    const val KEY_NOTIFIED = "notified"
    private const val WORK_NAME = "airing-alerts"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        if (enabled) {
            schedule(context)
            AiringAlarms.refreshSoon(context)
        } else {
            cancel(context)
        }
    }

    /** Called on app start so an enabled alert survives reboots and updates. */
    fun ensureScheduled(context: Context) {
        if (isEnabled(context)) schedule(context)
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AiringAlertWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        AiringAlarms.cancelAll(context)
    }

    /** Android 13+ runtime permission plus the app-level notification switch. */
    fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
