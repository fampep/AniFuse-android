// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.content.SharedPreferences

/**
 * The player's sleep timer, kept outside the screen so it survives leaving the
 * player.
 *
 * The arming state used to live in [PlayerScreen] alone, so closing the player
 * threw the countdown away and the timer never fired. Here it is a wall-clock
 * deadline in the same `anikitty_player` SharedPreferences the rest of the
 * player uses: reopen the player and the remaining time is still counting, and
 * a deadline that ran out while the player was closed pauses playback the
 * moment it comes back.
 *
 * Choices: `0` off, a positive number of minutes, or `-1` to stop when the
 * current episode ends.
 */
internal object SleepTimer {
    private const val PREFS = "anikitty_player"
    private const val KEY_CHOICE = "sleep_choice"
    private const val KEY_DEADLINE = "sleep_deadline_at"

    /** Minute lengths the sleep sheet offers. */
    val minuteChoices: List<Int> = listOf(15, 30, 45, 60)

    /** Saved choice: `0` off, one of [minuteChoices], or `-1` end of episode. */
    fun choice(context: Context): Int {
        val saved = prefs(context).getInt(KEY_CHOICE, 0)
        return when {
            saved == -1 -> -1
            saved in minuteChoices -> saved
            else -> 0
        }
    }

    /** Wall-clock ms an armed minute timer fires at; 0 when none is armed. */
    fun deadlineAt(context: Context): Long =
        prefs(context).getLong(KEY_DEADLINE, 0L).takeIf { it > 0L } ?: 0L

    /**
     * Arm (or clear) the timer and return the new deadline — 0 for off and for
     * "end of this episode", which has no clock of its own.
     */
    fun arm(
        context: Context,
        minutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        val choice = when {
            minutes == -1 -> -1
            minutes in minuteChoices -> minutes
            else -> 0
        }
        val deadline = if (choice > 0) nowMs + choice * 60_000L else 0L
        prefs(context).edit()
            .putInt(KEY_CHOICE, choice)
            .putLong(KEY_DEADLINE, deadline)
            .apply()
        return deadline
    }

    /** The timer fired, or the viewer turned it off. */
    fun clear(context: Context) {
        prefs(context).edit()
            .putInt(KEY_CHOICE, 0)
            .putLong(KEY_DEADLINE, 0L)
            .apply()
    }

    /** Milliseconds left on an armed timer, never negative. */
    fun remainingMs(deadlineAt: Long, nowMs: Long = System.currentTimeMillis()): Long =
        if (deadlineAt <= 0L) 0L else (deadlineAt - nowMs).coerceAtLeast(0L)

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, 0)
}
