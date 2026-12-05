// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.auth

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.os.Build

/**
 * Optional app lock: fingerprint, face or the screen lock PIN when AniFuse
 * opens or comes back after [graceMs]. Uses the system prompt (Android 11+),
 * so nothing secret is stored by the app; only on/off and a timestamp.
 */
object AppLock {
    private const val PREFS = "anifuse_app_lock"
    private const val KEY_ON = "on"
    private const val KEY_GRACE = "grace_min"
    private const val KEY_LEFT = "left_at"

    /** Grace choices in minutes (0 = every time). */
    val GRACE_CHOICES = listOf(0, 1, 5, 15)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True when the system can show a biometric or screen lock prompt. */
    fun supported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val bm = context.getSystemService(BiometricManager::class.java) ?: return false
        val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return bm.canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ON, false) && supported(context)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ON, on).putLong(KEY_LEFT, 0L).apply()
    }

    fun graceMinutes(context: Context): Int = prefs(context).getInt(KEY_GRACE, 1).takeIf { it in GRACE_CHOICES } ?: 1

    fun setGraceMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_GRACE, minutes.takeIf { it in GRACE_CHOICES } ?: 1).apply()
    }

    fun markLeft(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LEFT, nowMs).apply()
    }

    /** After a successful unlock: nothing is pending until the app is left again. */
    fun clearLeft(context: Context) {
        prefs(context).edit().putLong(KEY_LEFT, 0L).apply()
    }

    /** Should the app lock when it comes back now? */
    fun shouldLockOnReturn(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        enabled(context) && lockDue(prefs(context).getLong(KEY_LEFT, 0L), nowMs, graceMinutes(context) * 60_000L)

    /** Pure rule: locked when it was left at all and the grace has passed. */
    fun lockDue(leftAtMs: Long, nowMs: Long, graceMs: Long): Boolean {
        if (leftAtMs <= 0L) return false
        val away = nowMs - leftAtMs
        return away < 0L || away >= graceMs
    }
}
