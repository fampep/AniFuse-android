// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.updates

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.BuildConfig
import site.anikitty.app.ui.app.HomeLayoutStore
import site.anikitty.app.ui.theme.LookState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Portable settings backup, so a new phone keeps the preferences as well as the
 * watch and reading progress.
 *
 * The export is an allow-list, never a dump: only the preference files in
 * [BACKUP_FILES] are read, and inside them only keys that pass
 * [settingsKeyIsExportable]. Everything that could carry a token, an email, an
 * API key or a session lives in a file that is not on the list at all
 * (AniFuse account, AniList, MyAnimeList, pairing, TheIntroDB, fanart), and a
 * key whose *name* looks like a secret is skipped even inside a listed file.
 * Per-title memory (per-show track picks, per-series reader zoom) is left out
 * too: it is not a setting, and a remembered track id can be a stream URL.
 *
 * [SETTINGS_BACKUP_KIND] marks a file as an AniFuse settings export, so a watch
 * backup handed to the importer is refused.
 */
const val SETTINGS_BACKUP_KIND = "anifuse-settings"
const val SETTINGS_BACKUP_VERSION = 1

private val BACKUP_FILES = listOf(
    "anikitty_player",
    "anikitty_watch",
    "anikitty_look",
    "anikitty_builds",
    "anifuse_downloads",
    "anikitty_alerts",
    "anikitty_manga_reader",
)

private const val LOOK_PREFS = "anikitty_look"

/** Any key whose name contains one of these never leaves the phone. */
private val SECRET_KEY_PARTS = listOf(
    "token",
    "email",
    "secret",
    "password",
    "passwd",
    "key",
    "session",
    "auth",
    "cookie",
    "credential",
    "signature",
    "bearer",
    "jwt",
)

/** Device-local bookkeeping: a new phone should start clean. */
private val SKIPPED_KEYS = setOf(
    "welcomed",
    "celebrated_week",
    "dismissed_update",
)

/** Per-title memory, not a preference. */
private val SKIPPED_KEY_PREFIXES = listOf(
    "show_",
    "zoom_",
)

internal fun settingsKeyIsExportable(key: String): Boolean {
    val lower = key.lowercase(Locale.US)
    if (lower in SKIPPED_KEYS) return false
    if (SKIPPED_KEY_PREFIXES.any { lower.startsWith(it) }) return false
    return SECRET_KEY_PARTS.none { lower.contains(it) }
}

/** Values are tagged so an import writes the same SharedPreferences type back. */
private fun tagOf(value: Any?): String? = when (value) {
    is Boolean -> "bool"
    is Int -> "int"
    is Long -> "long"
    is Float -> "float"
    is String -> "string"
    // String sets are caches and bookkeeping, never a setting.
    else -> null
}

private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

/**
 * The settings on this phone as JSON. Nothing secret is in it by construction:
 * see the file comment.
 */
fun exportAppSettings(context: Context): String {
    val app = context.applicationContext
    val files = JSONObject()
    BACKUP_FILES.forEach { name ->
        val prefs = app.getSharedPreferences(name, Context.MODE_PRIVATE)
        val out = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (!settingsKeyIsExportable(key)) return@forEach
            val tag = tagOf(value) ?: return@forEach
            val json: Any = when (value) {
                is Float -> value.toDouble()
                else -> value as Any
            }
            out.put(key, JSONObject().put("t", tag).put("v", json))
        }
        if (out.length() > 0) files.put(name, out)
    }

    val home = HomeLayoutStore(app)
    val sections = home.sections()
    val root = JSONObject()
        .put("kind", SETTINGS_BACKUP_KIND)
        .put("version", SETTINGS_BACKUP_VERSION)
        .put("app", BuildConfig.VERSION_NAME)
        .put("exportedAt", stamp())
        .put("files", files)
        .put(
            "home",
            JSONObject()
                .put("order", JSONArray(sections.map { it.id }))
                .put("hidden", JSONArray(sections.filterNot { it.enabled }.map { it.id }))
                .put("heroAutoplay", home.heroAutoplay()),
        )
    return root.toString(2)
}

/**
 * Applies an [exportAppSettings] payload and returns a one-line summary.
 * Unknown files and keys are ignored, so a newer export still restores onto an
 * older install. A file that is not a settings export is refused.
 */
fun importAppSettings(context: Context, raw: String): String {
    val app = context.applicationContext
    val root = runCatching { JSONObject(raw) }.getOrNull()
        ?: return "That file isn't an AniFuse settings export."
    if (root.optString("kind") != SETTINGS_BACKUP_KIND) {
        return "That file isn't an AniFuse settings export."
    }
    val files = root.optJSONObject("files")
        ?: return "That export has no settings in it."

    var restored = 0
    var ignored = 0
    BACKUP_FILES.forEach { name ->
        val source = files.optJSONObject(name) ?: return@forEach
        val prefs = app.getSharedPreferences(name, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var changed = false
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!settingsKeyIsExportable(key)) {
                ignored++
                continue
            }
            val entry = source.optJSONObject(key)
            if (entry == null || entry.isNull("v")) {
                ignored++
                continue
            }
            when (entry.optString("t")) {
                "bool" -> {
                    editor.putBoolean(key, entry.optBoolean("v"))
                    changed = true
                    restored++
                }
                "int" -> {
                    editor.putInt(key, entry.optInt("v"))
                    changed = true
                    restored++
                }
                "long" -> {
                    editor.putLong(key, entry.optLong("v"))
                    changed = true
                    restored++
                }
                "float" -> {
                    editor.putFloat(key, entry.optDouble("v", 0.0).toFloat())
                    changed = true
                    restored++
                }
                "string" -> {
                    editor.putString(key, entry.optString("v"))
                    changed = true
                    restored++
                }
                else -> ignored++
            }
        }
        if (changed) editor.apply()
    }

    root.optJSONObject("home")?.let { home ->
        val order = home.optJSONArray("order").toIdList()
        val hidden = home.optJSONArray("hidden").toIdList().toSet()
        if (order.isNotEmpty() || hidden.isNotEmpty()) {
            HomeLayoutStore(app).applyLayout(order, hidden)
            restored++
        }
        if (home.has("heroAutoplay")) {
            HomeLayoutStore(app).setHeroAutoplay(home.optBoolean("heroAutoplay", true))
            restored++
        }
    }

    // Keep the in-memory theme state in step with the preferences just written.
    val look = app.getSharedPreferences(LOOK_PREFS, Context.MODE_PRIVATE)
    LookState.ensure(app)
    LookState.setLook(app, look.getString("look", "glass") ?: "glass")
    LookState.setWeekGoal(app, look.getInt("week_goal_minutes", 120))
    LookState.setAbandonedReminders(app, look.getBoolean("abandoned_reminders", false))

    if (restored == 0) return "Nothing in that export applies to this phone."
    return buildString {
        append("Restored $restored setting${if (restored == 1) "" else "s"}.")
        if (ignored > 0) append(" $ignored unknown or protected value${if (ignored == 1) "" else "s"} skipped.")
        append(" Sign-in, keys and progress are not part of a settings export.")
    }
}

private fun JSONArray?.toIdList(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }
}
