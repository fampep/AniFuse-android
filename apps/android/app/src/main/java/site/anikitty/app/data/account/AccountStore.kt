// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.account

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Encrypted session for AniFuse cloud accounts (separate from AniList OAuth). */
class AccountStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "anikitty_account",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var sessionToken: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_TOKEN) else putString(KEY_TOKEN, value)
            }.apply()
        }

    var userId: Long
        get() = prefs.getLong(KEY_ID, 0L)
        set(value) {
            prefs.edit().putLong(KEY_ID, value).apply()
        }

    var email: String?
        get() = prefs.getString(KEY_EMAIL, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_EMAIL) else putString(KEY_EMAIL, value)
            }.apply()
        }

    var username: String?
        get() = prefs.getString(KEY_USER, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_USER) else putString(KEY_USER, value)
            }.apply()
        }

    val signedIn: Boolean
        get() = !sessionToken.isNullOrBlank()

    fun saveSession(token: String, user: AccountUser) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_ID, user.id)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_USER, user.username)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_ID = "id"
        const val KEY_EMAIL = "email"
        const val KEY_USER = "username"
    }
}
