// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.skip

import android.content.Context
import site.anikitty.app.BuildConfig

/**
 * TheIntroDB API keys.
 *
 * Local cache: `anikitty_keys` next to TMDB / fanart. Cloud source of truth
 * when signed in: sealed vault `settings.keys.introdb` (AniFuse accounts).
 * A personal key owns submissions (pending weight + rate limits). GET may
 * fall back to BuildConfig; POST /submit never does.
 */
object IntroDbKeys {
    const val PREFS = "anikitty_keys"
    const val PREF_KEY = "introdb"
    /** Path inside the sealed vault settings JSON. */
    const val VAULT_KEYS = "keys"
    const val VAULT_INTRODB = "introdb"

    /** Raw pasted key, trimmed. Empty when unset. Pure over prefs. */
    fun userKey(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(PREF_KEY, null)
            ?.trim()
            .orEmpty()

    /** True when the user has pasted a personal key. */
    fun hasUserKey(context: Context): Boolean = userKey(context).isNotEmpty()

    /**
     * Bearer for GET /v4/media: personal key if set, else the optional
     * BuildConfig fallback (raises the daily lookup budget).
     */
    fun readKey(context: Context): String {
        val user = userKey(context)
        if (user.isNotEmpty()) return user
        return BuildConfig.THEINTRODB_API_KEY.trim()
    }

    /**
     * Bearer for POST /v4/submit. Personal key only — docs forbid sharing one
     * app key across submitters. Null when the user has not pasted one.
     */
    fun submitKey(context: Context): String? =
        userKey(context).takeIf { it.isNotEmpty() }

    fun save(context: Context, raw: String) {
        val clean = sanitize(raw)
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (clean.isEmpty()) remove(PREF_KEY) else putString(PREF_KEY, clean)
            }
            .apply()
    }

    fun clear(context: Context) = save(context, "")

    /** Strip whitespace / accidental `Bearer ` prefix. Pure. */
    fun sanitize(raw: String): String {
        var value = raw.trim()
        if (value.startsWith("Bearer ", ignoreCase = true)) {
            value = value.removePrefix("Bearer ").removePrefix("bearer ").trim()
        }
        return value
    }

    /** UI hint that never reveals the full secret. Pure. */
    fun mask(raw: String): String {
        val key = sanitize(raw)
        if (key.isEmpty()) return ""
        if (key.length <= 8) return "••••${key.takeLast(2)}"
        return "••••${key.takeLast(4)}"
    }

    /** Settings subtitle. Pure. */
    fun statusLabel(hasUserKey: Boolean): String =
        if (hasUserKey) "Personal key saved · syncs with your account" else "Paste to contribute skips"

    /**
     * Read the IntroDB key from a vault `settings` object.
     * Empty when missing. Pure.
     */
    fun keyFromVaultSettings(settings: org.json.JSONObject?): String {
        if (settings == null) return ""
        val keys = settings.optJSONObject(VAULT_KEYS) ?: return ""
        return sanitize(keys.optString(VAULT_INTRODB))
    }

    /**
     * Write [key] into a copy of [settings] under `keys.introdb`.
     * Clears the field when [key] is blank. Pure.
     */
    fun withVaultIntroDbKey(settings: org.json.JSONObject?, key: String): org.json.JSONObject {
        val root = if (settings == null) org.json.JSONObject() else org.json.JSONObject(settings.toString())
        val keys = root.optJSONObject(VAULT_KEYS) ?: org.json.JSONObject()
        val clean = sanitize(key)
        if (clean.isEmpty()) keys.remove(VAULT_INTRODB) else keys.put(VAULT_INTRODB, clean)
        if (keys.length() == 0) root.remove(VAULT_KEYS) else root.put(VAULT_KEYS, keys)
        return root
    }
}
