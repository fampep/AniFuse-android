// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.content.Context
import kotlinx.coroutines.runBlocking
import site.anikitty.app.BuildConfig
import java.util.UUID

/**
 * Anonymous install identity.
 *
 * A random UUID generated on the device, never linked to an account, email or
 * AniList id. It exists only so the website can show how many people actually
 * use AniFuse (including users who never register), not just account count.
 */
object InstallIdentity {
    private const val PREFS = "anikitty_install"
    private const val KEY_ID = "install_id"
    private const val KEY_LAST_PING = "last_ping_ms"
    private const val PING_EVERY_MS = 12 * 60 * 60 * 1000L

    fun installId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_ID, null)?.takeIf { it.length >= 8 }
        if (existing != null) return existing
        val fresh = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_ID, fresh).apply()
        return fresh
    }

    /** Fire-and-forget heartbeat; at most twice a day. */
    fun ping(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST_PING, 0L)
        if (now - last < PING_EVERY_MS) return
        // Stamp before the request so a failing network does not retry in a loop.
        prefs.edit().putLong(KEY_LAST_PING, now).apply()
        runCatching {
            runBlocking {
                AccountApi().pingInstall(
                    installId = installId(context),
                    version = BuildConfig.VERSION_NAME,
                )
            }
        }
    }
}
