// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.content.Context
import java.util.Calendar

/**
 * Per-show reminder choices and quiet hours, kept on the device next to the
 * airing alert switch. A muted show gets no alarms, no heads-up and is left out
 * of the follow list sent for server push. During quiet hours "out" alerts
 * still post, silently, and "airs soon" heads-ups are skipped.
 */
object ReminderPrefs {
    private const val KEY_MUTED = "muted_shows"
    private const val KEY_PINNED = "pinned_shows"
    private const val KEY_QUIET = "quiet_hours"
    const val QUIET_FROM_HOUR = 23
    const val QUIET_TO_HOUR = 8
    private const val MAX_PINNED = 200

    private fun prefs(context: Context) =
        context.getSharedPreferences(AiringAlerts.PREFS, Context.MODE_PRIVATE)

    fun muted(context: Context): Set<Int> =
        prefs(context).getStringSet(KEY_MUTED, emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    fun isMuted(context: Context, anilistId: Int): Boolean = anilistId in muted(context)

    /** Shows the user asked to be reminded about even when not on the watching list. */
    fun pinned(context: Context): Set<Int> =
        prefs(context).getStringSet(KEY_PINNED, emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    /** Mutes or unmutes one show, then re-plans alarms and the push follow list. */
    fun setMuted(context: Context, anilistId: Int, muted: Boolean) {
        if (anilistId <= 0) return
        val next = toggledMuteSet(muted(context), anilistId, muted)
        val pins = toggledMuteSet(pinned(context), anilistId, !muted).take(MAX_PINNED).toSet()
        prefs(context).edit()
            .putStringSet(KEY_MUTED, next.map { it.toString() }.toSet())
            .putStringSet(KEY_PINNED, pins.map { it.toString() }.toSet())
            .apply()
        val app = context.applicationContext
        // Re-plan without (or with) this show; the alarm receiver also checks
        // the mute at fire time, so an already planned alarm stays silent.
        AiringAlarms.refreshSoon(app)
        ServerPush.syncAsync(app)
    }

    fun quietHours(context: Context): Boolean = prefs(context).getBoolean(KEY_QUIET, false)

    fun setQuietHours(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_QUIET, on).apply()
    }

    /** True when quiet hours are on and the local clock is inside them. */
    fun quietNow(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!quietHours(context)) return false
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        return inQuietWindow(hour, QUIET_FROM_HOUR, QUIET_TO_HOUR)
    }
}

/** [hour] inside [from, to), wrapping past midnight when from > to. Equal ends mean never. */
internal fun inQuietWindow(hour: Int, from: Int, to: Int): Boolean = when {
    from == to -> false
    from < to -> hour in from until to
    else -> hour >= from || hour < to
}

internal fun toggledMuteSet(current: Set<Int>, anilistId: Int, muted: Boolean): Set<Int> =
    if (muted) current + anilistId else current - anilistId

/** "23:00–08:00". */
internal fun quietWindowLabel(from: Int, to: Int): String =
    "%02d:00–%02d:00".format(from, to)
