// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.updates

import android.content.Context

/**
 * First-run tips: the dock, the sources list and the chat bubble, shown once
 * after the welcome card and never again unless Settings asks for them.
 *
 * Kept in its own preference file on purpose — a settings export deliberately
 * does not carry it, so a new phone still gets its tips.
 */
object FirstRunTips {
    private const val PREFS = "anikitty_tips"
    private const val KEY_SEEN = "tips_seen"

    fun seen(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SEEN, false)

    fun markSeen(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SEEN, true)
            .apply()
    }
}
