// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.content.Context

/**
 * Resetting the watch history is stamped with a time. Every phone ignores
 * history rows last changed at or before that time, so an old phone that has not
 * synced yet cannot bring the history back. Only history from after the reset counts.
 */
internal data class ResetDecision(val floorMs: Long, val wipeLocal: Boolean)

/**
 * What this phone does when the account's reset time is [remoteResetMs].
 *
 * A newer reset raises the floor. The phone's own rows are wiped only when it has
 * synced with this account before; a phone that is just signing in keeps its local
 * history, because nobody asked to delete that.
 */
internal fun decideHistoryReset(localFloorMs: Long, remoteResetMs: Long, syncedBefore: Boolean): ResetDecision =
    if (remoteResetMs <= localFloorMs) {
        ResetDecision(localFloorMs, wipeLocal = false)
    } else {
        ResetDecision(remoteResetMs, wipeLocal = syncedBefore)
    }

/** A history row counts when it changed after the reset. */
internal fun rowSurvivesReset(updatedAtMs: Long, floorMs: Long): Boolean = updatedAtMs > floorMs

/** The time a new reset is stamped with: now, and always after the last one. */
internal fun nextResetTime(nowMs: Long, floorMs: Long): Long = maxOf(nowMs, floorMs + 1L)

/** Reset time and "has synced" flag, kept per AniFuse account on this phone. */
class HistoryResetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("anikitty_history_reset", Context.MODE_PRIVATE)

    fun floorMs(userId: Long): Long = prefs.getLong("floor_$userId", 0L)

    fun setFloorMs(userId: Long, ms: Long) {
        prefs.edit().putLong("floor_$userId", ms).apply()
    }

    fun hasSynced(userId: Long): Boolean = prefs.getBoolean("synced_$userId", false)

    fun markSynced(userId: Long) {
        if (!hasSynced(userId)) prefs.edit().putBoolean("synced_$userId", true).apply()
    }

    private val appContext = context.applicationContext

    /** A reset starts Continue watching over, so no series stays hidden. */
    fun clearContinueHidden() {
        site.anikitty.app.data.local.ContinueHidden.clearAll(appContext)
    }

    /**
     * Phones already signed in when this shipped have synced with their account, so
     * they honour a reset from another phone. Runs once.
     */
    fun bootstrap(signedInUserId: Long) {
        if (prefs.getBoolean("bootstrapped", false)) return
        prefs.edit().putBoolean("bootstrapped", true).apply()
        if (signedInUserId > 0L) markSynced(signedInUserId)
    }
}
