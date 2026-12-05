// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import site.anikitty.app.MainActivity
import site.anikitty.app.R
import java.util.concurrent.TimeUnit

/** One "new episode" alert, from server push or the local airing check. */
data class EpisodeAlert(
    val anilistId: Int,
    val episode: Int,
    val title: String,
    val coverUrl: String?,
) {
    val key: String get() = "$anilistId:$episode"

    companion object {
        /** Parses a push payload sent by the accounts server. */
        fun fromPushData(data: Map<String, String>): EpisodeAlert? {
            if (data["type"] != "episode") return null
            val id = data["anilist_id"]?.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val episode = data["episode"]?.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val title = data["title"]?.trim().orEmpty().ifBlank { return null }
            val cover = data["cover_url"]?.trim()?.takeIf { it.startsWith("https://") }
            return EpisodeAlert(id, episode, title.take(120), cover)
        }
    }
}

/**
 * Builds the episode notifications the mockup shows: monochrome small icon,
 * the cover as the large icon, "Episode 8 is out" over the title, and
 * Watch now / Later actions. Each episode posts once, whichever path (server
 * push or local check) gets there first.
 */
object EpisodeNotifier {
    const val CHANNEL_NEW = "new-episodes"
    const val CHANNEL_SOON = "airing-soon"
    private const val KEY_SOON = "soon_notified"
    private val lock = Any()

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_NEW) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_NEW, "New episodes", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "When a new episode of a show you watch is out."
                },
            )
        }
        if (manager.getNotificationChannel(CHANNEL_SOON) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_SOON, "Airing soon", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "A heads-up a couple of hours before an episode airs."
                },
            )
        }
    }

    fun notificationId(anilistId: Int, episode: Int): Int = anilistId * 1000 + (episode % 1000)

    /** Marks [key] as notified under [prefKey]; false if it already was. */
    private fun claim(context: Context, prefKey: String, key: String): Boolean = synchronized(lock) {
        val prefs = context.getSharedPreferences(AiringAlerts.PREFS, Context.MODE_PRIVATE)
        val seen = runCatching { JSONObject(prefs.getString(prefKey, "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (seen.has(key)) return false
        val now = System.currentTimeMillis() / 1000L
        seen.put(key, now)
        val cutoff = now - RETAIN_SEC
        seen.keys().asSequence().filter { seen.optLong(it, 0L) < cutoff }.toList().forEach { seen.remove(it) }
        prefs.edit().putString(prefKey, seen.toString()).apply()
        true
    }

    fun alreadyNotified(context: Context, key: String): Boolean {
        val prefs = context.getSharedPreferences(AiringAlerts.PREFS, Context.MODE_PRIVATE)
        return runCatching { JSONObject(prefs.getString(AiringAlerts.KEY_NOTIFIED, "{}") ?: "{}").has(key) }
            .getOrDefault(false)
    }

    /** Posts "Episode N is out". [force] re-posts a snoozed one. */
    suspend fun postEpisodeOut(context: Context, alert: EpisodeAlert, force: Boolean = false): Boolean {
        if (!force && ReminderPrefs.isMuted(context, alert.anilistId)) return false
        if (!force && !claim(context, AiringAlerts.KEY_NOTIFIED, alert.key)) return false
        ensureChannels(context)
        val quiet = ReminderPrefs.quietNow(context)
        val id = notificationId(alert.anilistId, alert.episode)
        val watch = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_TITLE_ID, alert.anilistId)
                putExtra(MainActivity.EXTRA_EPISODE, alert.episode)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val later = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, EpisodeLaterReceiver::class.java).apply {
                action = EpisodeLaterReceiver.ACTION
                putExtra("anilist_id", alert.anilistId)
                putExtra("episode", alert.episode)
                putExtra("title", alert.title)
                putExtra("cover_url", alert.coverUrl)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cover = loadCover(context, alert.coverUrl)
        val builder = NotificationCompat.Builder(context, CHANNEL_NEW)
            .setSmallIcon(R.drawable.ic_stat_kitty)
            .setColor(0xFFFFFFFF.toInt())
            .setContentTitle("Episode ${alert.episode} is out")
            .setContentText(alert.title)
            .setSubText("New episode")
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setSilent(quiet)
            .setContentIntent(watch)
            .addAction(0, "Watch now", watch)
            .addAction(0, "Later", later)
        if (cover != null) builder.setLargeIcon(cover)
        return runCatching {
            NotificationManagerCompat.from(context).notify(id, builder.build())
            true
        }.getOrDefault(false)
    }

    /** Posts "Episode N airs in 2h" once per episode. */
    suspend fun postAiringSoon(context: Context, alert: EpisodeAlert, airingAtSec: Long): Boolean {
        if (ReminderPrefs.isMuted(context, alert.anilistId) || ReminderPrefs.quietNow(context)) return false
        if (!claim(context, KEY_SOON, alert.key)) return false
        ensureChannels(context)
        val minutes = ((airingAtSec - System.currentTimeMillis() / 1000L) / 60L).coerceAtLeast(1L)
        val id = notificationId(alert.anilistId, alert.episode) + 500
        val open = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_TITLE_ID, alert.anilistId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_SOON)
            .setSmallIcon(R.drawable.ic_stat_kitty)
            .setColor(0xFFFFFFFF.toInt())
            .setContentTitle("Episode ${alert.episode} airs in ${soonLabel(minutes)}")
            .setContentText(alert.title)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setTimeoutAfter(TimeUnit.MINUTES.toMillis(minutes + 30))
            .setContentIntent(open)
        loadCover(context, alert.coverUrl)?.let { builder.setLargeIcon(it) }
        return runCatching {
            NotificationManagerCompat.from(context).notify(id, builder.build())
            true
        }.getOrDefault(false)
    }

    private suspend fun loadCover(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return withTimeoutOrNull(4_000L) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(256)
                    .allowHardware(false)
                    .build()
                (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap()
            }.getOrNull()
        }
    }

    private const val RETAIN_SEC = 21L * 24L * 60L * 60L
}

/** "2h", "45 min", "1h 30m". */
internal fun soonLabel(minutes: Long): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0L -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

/** "Later": dismiss now and post the same alert again in two hours. */
class EpisodeLaterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION) return
        val id = intent.getIntExtra("anilist_id", 0)
        val episode = intent.getIntExtra("episode", 0)
        val title = intent.getStringExtra("title").orEmpty()
        if (id <= 0 || episode <= 0 || title.isBlank()) return
        NotificationManagerCompat.from(context).cancel(EpisodeNotifier.notificationId(id, episode))
        val request = OneTimeWorkRequestBuilder<EpisodeReminderWorker>()
            .setInitialDelay(2, TimeUnit.HOURS)
            .setInputData(
                workDataOf(
                    "anilist_id" to id,
                    "episode" to episode,
                    "title" to title,
                    "cover_url" to intent.getStringExtra("cover_url"),
                ),
            )
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    companion object {
        const val ACTION = "site.anikitty.app.EPISODE_LATER"
    }
}

class EpisodeReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getInt("anilist_id", 0)
        val episode = inputData.getInt("episode", 0)
        val title = inputData.getString("title").orEmpty()
        if (id > 0 && episode > 0 && title.isNotBlank() && AiringAlerts.notificationsAllowed(applicationContext)) {
            EpisodeNotifier.postEpisodeOut(
                applicationContext,
                EpisodeAlert(id, episode, title, inputData.getString("cover_url")),
                force = true,
            )
        }
        return Result.success()
    }
}
