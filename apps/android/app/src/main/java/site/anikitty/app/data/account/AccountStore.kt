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

    /** KLIPY GIF/image URL from the cloud profile. */
    var avatarUrl: String?
        get() = prefs.getString(KEY_AVATAR, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_AVATAR) else putString(KEY_AVATAR, value)
            }.apply()
        }

    var bannerUrl: String?
        get() = prefs.getString(KEY_BANNER, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_BANNER) else putString(KEY_BANNER, value)
            }.apply()
        }

    var bio: String?
        get() = prefs.getString(KEY_BIO, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_BIO) else putString(KEY_BIO, value)
            }.apply()
        }

    val signedIn: Boolean
        get() = !sessionToken.isNullOrBlank()

    fun snapshot(): AccountUser? {
        if (!signedIn) return null
        return AccountUser(
            id = userId,
            email = email.orEmpty(),
            username = username.orEmpty(),
            avatarUrl = avatarUrl.orEmpty(),
            bannerUrl = bannerUrl.orEmpty(),
            bio = bio.orEmpty(),
        )
    }

    fun saveSession(token: String, user: AccountUser) {
        // Levels are per account; another sign-in must not show the last one's.
        if (prefs.getLong(KEY_ID, 0L) != user.id) AccountLevels.reset()
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_ID, user.id)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_USER, user.username)
            .putString(KEY_AVATAR, user.avatarUrl)
            .putString(KEY_BANNER, user.bannerUrl)
            .putString(KEY_BIO, user.bio)
            .apply()
    }

    /** Refresh only the public profile fields after `/v1/me` or a sync. */
    fun saveProfile(user: AccountUser) {
        if (sessionToken.isNullOrBlank()) return
        prefs.edit()
            .putLong(KEY_ID, user.id)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_USER, user.username)
            .putString(KEY_AVATAR, user.avatarUrl)
            .putString(KEY_BANNER, user.bannerUrl)
            .putString(KEY_BIO, user.bio)
            .apply()
    }

    fun clear() {
        AccountLevels.reset()
        // The MyAnimeList link belongs to the account, not the phone: forget the sign-in here
        // (the account keeps it) so the next account on this phone starts clean.
        site.anikitty.app.data.mal.MalAccount.forgetOnThisDevice()
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_ID = "id"
        const val KEY_EMAIL = "email"
        const val KEY_USER = "username"
        const val KEY_AVATAR = "avatar"
        const val KEY_BANNER = "banner"
        const val KEY_BIO = "bio"
    }
}
