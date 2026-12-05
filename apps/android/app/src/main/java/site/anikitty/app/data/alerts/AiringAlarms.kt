// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.local.WatchHistoryEntity

/**
 * Primary new-episode delivery, no server needed: the airing check (every six
 * hours, and after boot / update / clock change) schedules one alarm per
 * upcoming followed episode at its AniList airing time, plus a heads-up two
 * hours before. The alarm wakes a tiny receiver that posts the notification,
 * so alerts arrive on time with the app closed and nothing runs in between.
 *
 * Exact alarms when Android allows them (SCHEDULE_EXACT_ALARM); otherwise
 * setAndAllowWhileIdle, which Doze may shift by a few minutes.
 */
object AiringAlarms {
    private const val PREFS = "anifuse_airing_alarms"
    private const val KEY_CODES = "codes"
    /** How far ahead alarms are planned; the 6-hour worker keeps it topped up. */
    const val HORIZON_SEC = 48L * 60L * 60L
    const val SOON_LEAD_SEC = 2L * 60L * 60L

    fun canExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    /** Replaces every planned alarm with the ones for [slots]. */
    @SuppressLint("ScheduleExactAlarm", "MissingPermission")
    fun reschedule(context: Context, slots: List<AiringSlot>, followed: Map<Int, WatchHistoryEntity>, nowSec: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val plan = planAlarms(slots, followed, nowSec, ReminderPrefs.muted(context))
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = prefs.getStringSet(KEY_CODES, emptySet()).orEmpty()
        val keep = plan.map { it.requestCode.toString() }.toSet()
        for (code in old - keep) {
            pending(context, code.toInt(), null, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        }
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        for (alarm in plan) {
            val pi = pending(context, alarm.requestCode, alarm, PendingIntent.FLAG_UPDATE_CURRENT) ?: continue
            val atMs = alarm.fireAtSec * 1000L
            try {
                if (exact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
                }
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            }
        }
        prefs.edit().putStringSet(KEY_CODES, keep).apply()
    }

    fun cancelAll(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (code in prefs.getStringSet(KEY_CODES, emptySet()).orEmpty()) {
            pending(context, code.toInt(), null, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        }
        prefs.edit().remove(KEY_CODES).apply()
    }

    private fun pending(context: Context, code: Int, alarm: PlannedAlarm?, flags: Int): PendingIntent? {
        val intent = Intent(context, AiringAlarmReceiver::class.java).apply {
            action = AiringAlarmReceiver.ACTION
            if (alarm != null) {
                putExtra("kind", alarm.kind)
                putExtra("anilist_id", alarm.anilistId)
                putExtra("episode", alarm.episode)
                putExtra("title", alarm.title)
                putExtra("cover_url", alarm.coverUrl)
                putExtra("airing_at", alarm.airingAtSec)
            }
        }
        return PendingIntent.getBroadcast(context, code, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Run the airing check soon (boot, update, clock change, permission change). */
    fun refreshSoon(context: Context) {
        if (!AiringAlerts.isEnabled(context)) return
        val request = OneTimeWorkRequestBuilder<AiringAlertWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("airing-alerts-now", ExistingWorkPolicy.REPLACE, request)
    }
}

/** One alarm the scheduler wants. */
internal data class PlannedAlarm(
    val kind: String,
    val anilistId: Int,
    val episode: Int,
    val title: String,
    val coverUrl: String?,
    val airingAtSec: Long,
    val fireAtSec: Long,
) {
    val requestCode: Int get() = EpisodeNotifier.notificationId(anilistId, episode) + if (kind == KIND_SOON) 500 else 0

    companion object {
        const val KIND_OUT = "out"
        const val KIND_SOON = "soon"
    }
}

/**
 * Upcoming followed episodes the user hasn't watched yet, within the
 * horizon: an "out" alarm at airing time and a "soon" alarm two hours before
 * (only when that is still ahead). Pure, so it is unit-tested.
 */
internal fun planAlarms(
    slots: List<AiringSlot>,
    followed: Map<Int, WatchHistoryEntity>,
    nowSec: Long,
    muted: Set<Int> = emptySet(),
): List<PlannedAlarm> {
    val out = ArrayList<PlannedAlarm>()
    for (slot in slots.distinctBy { it.anime.id to it.episode }) {
        if (slot.anime.id in muted) continue
        val entry = followed[slot.anime.id] ?: continue
        val at = slot.airingAtEpochSec
        if (at <= nowSec || at > nowSec + AiringAlarms.HORIZON_SEC) continue
        if (slot.episode <= entry.episodesFinished()) continue
        val base = PlannedAlarm(
            PlannedAlarm.KIND_OUT, slot.anime.id, slot.episode, slot.anime.title,
            slot.anime.coverImageUrl, at, at,
        )
        out += base
        val soonAt = at - AiringAlarms.SOON_LEAD_SEC
        if (soonAt > nowSec + 60 && slot.episode == entry.episodesFinished() + 1) {
            out += base.copy(kind = PlannedAlarm.KIND_SOON, fireAtSec = soonAt)
        }
    }
    return out.take(MAX_ALARMS)
}

private const val MAX_ALARMS = 48

/** Fires at airing time (or two hours before) and posts the alert. */
class AiringAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION) return
        val id = intent.getIntExtra("anilist_id", 0)
        val episode = intent.getIntExtra("episode", 0)
        val title = intent.getStringExtra("title").orEmpty()
        if (id <= 0 || episode <= 0 || title.isBlank()) return
        val app = context.applicationContext
        if (!AiringAlerts.isEnabled(app) || !AiringAlerts.notificationsAllowed(app)) return
        if (ReminderPrefs.isMuted(app, id)) return
        val alert = EpisodeAlert(id, episode, title, intent.getStringExtra("cover_url"))
        val kind = intent.getStringExtra("kind")
        val airingAt = intent.getLongExtra("airing_at", 0L)
        val result = goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(9_000L) {
                    // Skip if they already watched it in the meantime.
                    val entry = runCatching {
                        (app as? AnikittyApp)?.database?.watchHistoryDao()?.get(id)
                    }.getOrNull()
                    if (entry != null && entry.episodesFinished() >= episode) return@withTimeoutOrNull
                    if (kind == PlannedAlarm.KIND_SOON) {
                        EpisodeNotifier.postAiringSoon(app, alert, airingAt)
                    } else {
                        EpisodeNotifier.postEpisodeOut(app, alert)
                    }
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION = "site.anikitty.app.AIRING_ALARM"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

/** Alarms don't survive a reboot or an app update; plan them again. */
class AiringRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            -> AiringAlarms.refreshSoon(context.applicationContext)
        }
    }
}
