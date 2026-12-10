// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.report

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.anifuse.AnifuseApiStore
import site.anikitty.app.data.anilist.AniListAuthStore
import site.anikitty.app.data.extensions.ExtensionManifest
import site.anikitty.app.data.extensions.ExtensionManifestParser
import site.anikitty.app.data.extensions.ExtensionSnapshot
import site.anikitty.app.data.local.AppDatabase
import site.anikitty.app.data.servers.ServerCatalog
import site.anikitty.app.data.skip.IntroDbKeys
import site.anikitty.app.ui.app.HomeLayoutStore
import site.anikitty.app.ui.theme.LookState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One readable answer to "what is this phone actually configured with?".
 * Everything the app stores now has a line here: account, sources and their
 * on/off state, installed extensions, home rows, player defaults, appearance,
 * watch history and downloads.
 */
data class AppDataReport(
    val generatedAt: String,
    val version: String,
    val accountLabel: String?,
    val accountEmail: String?,
    val aniListUser: String?,
    val sourcesTotal: Int,
    val sourcesEnabled: Int,
    val disabledSources: List<String>,
    val selectedSource: String,
    val extensions: List<ExtensionSnapshot>,
    val homeRows: Int,
    val homeRowsTotal: Int,
    val historyCount: Int,
    val pendingPush: Int,
    val pendingFavourite: Int,
    val downloadCount: Int,
    val audio: String,
    val speed: Float,
    val autoNext: Boolean,
    val autoSkip: Boolean,
    val look: String,
    val weekGoalMinutes: Int,
    val abandonedReminders: Boolean,
    val apiBaseUrl: String,
) {
    fun toText(): String = buildString {
        appendLine("AniFuse data report")
        appendLine("Generated: $generatedAt")
        appendLine("App: $version (${BuildConfig.APPLICATION_ID})")
        appendLine()
        appendLine("ACCOUNT")
        appendLine("  AniFuse: ${accountLabel ?: "Not signed in"}")
        if (!accountEmail.isNullOrBlank()) appendLine("  Email: $accountEmail")
        appendLine("  MyAnimeList: ${aniListUser ?: "Not connected"}")
        appendLine()
        appendLine("SOURCES")
        appendLine("  Selected: $selectedSource")
        appendLine("  Enabled: $sourcesEnabled of $sourcesTotal")
        if (disabledSources.isEmpty()) {
            appendLine("  Disabled: none")
        } else {
            appendLine("  Disabled: ${disabledSources.joinToString(", ")}")
        }
        appendLine("  Installed extensions: ${extensions.size}")
        extensions.forEach { ext ->
            appendLine(
                "    · ${ext.name} ${ext.version} — ${if (ext.enabled) "enabled" else "disabled"}" +
                    (ext.author.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
            )
        }
        appendLine()
        appendLine("LIBRARY")
        appendLine("  Watch history rows: $historyCount")
        appendLine("  Pending MyAnimeList pushes: $pendingPush")
        appendLine("  Pending favourites: $pendingFavourite")
        appendLine("  Saved episodes: $downloadCount")
        appendLine("  Home rows on: $homeRows of $homeRowsTotal")
        appendLine()
        appendLine("PLAYBACK")
        appendLine("  Default audio: $audio")
        appendLine("  Speed: ${speed}x")
        appendLine("  Auto next: ${if (autoNext) "on" else "off"}")
        appendLine("  Auto skip intro/outro: ${if (autoSkip) "on" else "off"}")
        appendLine()
        appendLine("APPEARANCE")
        appendLine("  Surface: ${if (look == "amoled") "true black" else "soft black glass"}")
        appendLine("  Weekly goal: $weekGoalMinutes min")
        appendLine("  Abandoned-show reminders: ${if (abandonedReminders) "on" else "off"}")
        appendLine()
        appendLine("HOSTED API")
        appendLine("  Base URL: $apiBaseUrl")
        appendLine()
        appendLine("Streams come from on-device extensions. AniFuse hosts no video.")
    }

    /** Markdown version for bug reports and forum posts. */
    fun toMarkdown(): String = buildString {
        appendLine("## AniFuse data report")
        appendLine()
        appendLine("- **Generated:** $generatedAt")
        appendLine("- **App:** $version (`${BuildConfig.APPLICATION_ID}`)")
        appendLine()
        appendLine("### Account")
        appendLine("- AniFuse: ${accountLabel ?: "Not signed in"}")
        if (!accountEmail.isNullOrBlank()) appendLine("- Email: $accountEmail")
        appendLine("- MyAnimeList: ${aniListUser ?: "Not connected"}")
        appendLine()
        appendLine("### Sources")
        appendLine("- Selected: $selectedSource")
        appendLine("- Enabled: $sourcesEnabled of $sourcesTotal")
        appendLine("- Disabled: ${if (disabledSources.isEmpty()) "none" else disabledSources.joinToString(", ")}")
        appendLine("- Installed extensions: ${extensions.size}")
        extensions.forEach { ext ->
            appendLine(
                "  - ${ext.name} ${ext.version} — ${if (ext.enabled) "enabled" else "disabled"}" +
                    (ext.author.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
            )
        }
        appendLine()
        appendLine("### Library")
        appendLine("- Watch history: $historyCount")
        appendLine("- Pending MyAnimeList pushes: $pendingPush")
        appendLine("- Pending favourites: $pendingFavourite")
        appendLine("- Saved episodes: $downloadCount")
        appendLine("- Home rows on: $homeRows of $homeRowsTotal")
        appendLine()
        appendLine("### Playback")
        appendLine("- Audio: $audio · speed: ${speed}x")
        appendLine("- Auto next: ${if (autoNext) "on" else "off"} · auto skip: ${if (autoSkip) "on" else "off"}")
        appendLine("- Surface: ${if (look == "amoled") "true black" else "soft black glass"}")
        appendLine("- Week goal: $weekGoalMinutes min · abandoned reminders: ${if (abandonedReminders) "on" else "off"}")
        appendLine("- Hosted API: $apiBaseUrl")
        appendLine()
        appendLine("_Streams come from on-device extensions. AniFuse hosts no video._")
    }
}

private const val PLAYER_PREFS = "anikitty_player"
private const val WATCH_PREFS = "anikitty_watch"
private const val LOOK_PREFS = "anikitty_look"

private fun stamp(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

suspend fun collectAppDataReport(
    context: Context,
    catalog: ServerCatalog,
    database: AppDatabase,
    apiStore: AnifuseApiStore,
    homeLayout: HomeLayoutStore,
    accountStore: AccountStore?,
    aniListAuth: AniListAuthStore,
): AppDataReport {
    val playerPrefs = context.getSharedPreferences(PLAYER_PREFS, Context.MODE_PRIVATE)
    val watchPrefs = context.getSharedPreferences(WATCH_PREFS, Context.MODE_PRIVATE)
    val lookPrefs = context.getSharedPreferences(LOOK_PREFS, Context.MODE_PRIVATE)
    val installed = catalog.extensions.installed.value
    val disabled = catalog.extensions.disabled.value
    val names = buildMap {
        catalog.bundledServers.forEach { put(it.id, it.name) }
        installed.forEach { put(it.id, it.name) }
    }
    val sections = homeLayout.sections()
    val selected = catalog.resolvers.value.firstOrNull {
        it.server.id == catalog.selectedId.value
    }?.server?.name ?: catalog.selectedId.value

    return AppDataReport(
        generatedAt = stamp(),
        version = BuildConfig.VERSION_NAME,
        accountLabel = accountStore?.username?.takeIf { it.isNotBlank() }
            ?: accountStore?.email?.takeIf { it.isNotBlank() },
        accountEmail = accountStore?.email?.takeIf { it.isNotBlank() },
        // Field name kept for the report format; it now holds the MyAnimeList user (list sync).
        aniListUser = site.anikitty.app.data.mal.MalAccount.state.value
            .takeIf { it.connected }?.let { it.name ?: "Connected" },
        sourcesTotal = (catalog.bundledSiteIds + installed.map { it.id }).toSet().size,
        sourcesEnabled = catalog.resolvers.value.size,
        disabledSources = disabled.map { names[it] ?: it }.sorted(),
        selectedSource = selected,
        extensions = catalog.extensions.snapshot(),
        homeRows = sections.count { it.enabled },
        homeRowsTotal = sections.size,
        historyCount = runCatching { database.watchHistoryDao().count() }.getOrDefault(0),
        pendingPush = site.anikitty.app.data.mal.MalAccount.pendingCount.value,
        pendingFavourite = runCatching {
            database.pendingAniListFavouriteDao().count()
        }.getOrDefault(0),
        downloadCount = runCatching { database.episodeDownloadDao().count() }.getOrDefault(0),
        audio = watchPrefs.getString("audio", "sub")?.takeIf { it == "dub" } ?: "sub",
        speed = playerPrefs.getFloat("playback_speed", 1f).coerceIn(0.5f, 2f),
        autoNext = playerPrefs.getBoolean("auto_next", true),
        autoSkip = playerPrefs.getBoolean("auto_skip", false),
        look = lookPrefs.getString("look", "glass") ?: "glass",
        weekGoalMinutes = lookPrefs.getInt("week_goal_minutes", 120).coerceIn(15, 600),
        abandonedReminders = lookPrefs.getBoolean("abandoned_reminders", false),
        apiBaseUrl = apiStore.baseUrl.value,
    )
}

/**
 * Portable settings backup: sources, enabled/disabled state, installed
 * extension manifests, player defaults, appearance, home layout and the hosted
 * API URL. Importing it means a fresh install is configured in one tap.
 *
 * Secrets are never part of it: the file is shared and imported on other
 * phones, so API keys, tokens, emails, passwords and session ids stay on the
 * device they were typed on.
 */
fun exportSettingsJson(
    context: Context,
    catalog: ServerCatalog,
    apiStore: AnifuseApiStore,
    homeLayout: HomeLayoutStore,
): String {
    val playerPrefs = context.getSharedPreferences(PLAYER_PREFS, Context.MODE_PRIVATE)
    val watchPrefs = context.getSharedPreferences(WATCH_PREFS, Context.MODE_PRIVATE)
    val lookPrefs = context.getSharedPreferences(LOOK_PREFS, Context.MODE_PRIVATE)
    val sections = homeLayout.sections()

    val extensions = JSONArray()
    catalog.extensions.exportManifests().forEach { extensions.put(it) }

    val root = JSONObject()
        .put("kind", "anifuse-data")
        .put("version", 1)
        .put("app", BuildConfig.VERSION_NAME)
        .put("exportedAt", stamp())
        .put("selectedSource", catalog.selectedId.value)
        .put("disabledSources", JSONArray(catalog.extensions.disabled.value.toList()))
        .put("extensions", extensions)
        .put("apiBaseUrl", apiStore.baseUrl.value)
        .put(
            "home",
            JSONObject()
                .put("order", JSONArray(sections.map { it.id }))
                .put("hidden", JSONArray(sections.filterNot { it.enabled }.map { it.id })),
        )
        .put(
            "player",
            JSONObject()
                .put("audio", watchPrefs.getString("audio", "sub") ?: "sub")
                .put("autoNext", playerPrefs.getBoolean("auto_next", true))
                .put("autoSkip", playerPrefs.getBoolean("auto_skip", false))
                .put("speed", playerPrefs.getFloat("playback_speed", 1f).toDouble())
                .put("volumeBoost", playerPrefs.getInt("volume_boost", 0))
                .put("qualityCeiling", playerPrefs.getInt("quality_ceiling", 0)),
        )
        .put(
            "look",
            JSONObject()
                .put("look", lookPrefs.getString("look", "glass") ?: "glass")
                .put("weekGoalMinutes", lookPrefs.getInt("week_goal_minutes", 120))
                .put("abandonedReminders", lookPrefs.getBoolean("abandoned_reminders", false)),
        )
    // No key, token or account detail is written: the export is a plain
    // settings file. [withoutSecrets] is the belt to that braces, so a future
    // key added above cannot leak by accident.
    return root.withoutSecrets().toString(2)
}

/**
 * Applies an [exportSettingsJson] payload. Unknown keys are ignored so a newer
 * export still restores onto an older install, and any secret an older export
 * carried is dropped instead of being written back.
 */
fun importSettingsJson(
    context: Context,
    catalog: ServerCatalog,
    apiStore: AnifuseApiStore,
    homeLayout: HomeLayoutStore,
    raw: String,
): String {
    val root = runCatching { JSONObject(raw) }.getOrNull()
        ?: return "That file isn't an AniFuse settings export."
    if (root.optString("kind") != "anifuse-data") {
        return "That file isn't an AniFuse settings export."
    }
    // A file written before secrets left the export still has them. They are no
    // longer exported, so they are dropped here before anything reads them.
    root.withoutSecrets()

    val playerPrefs = context.getSharedPreferences(PLAYER_PREFS, Context.MODE_PRIVATE)
    val watchPrefs = context.getSharedPreferences(WATCH_PREFS, Context.MODE_PRIVATE)
    val lookPrefs = context.getSharedPreferences(LOOK_PREFS, Context.MODE_PRIVATE)

    root.optJSONObject("player")?.let { player ->
        watchPrefs.edit()
            .putString("audio", if (player.optString("audio") == "dub") "dub" else "sub")
            .apply()
        playerPrefs.edit()
            .putBoolean("auto_next", player.optBoolean("autoNext", true))
            .putBoolean("auto_skip", player.optBoolean("autoSkip", false))
            .putFloat(
                "playback_speed",
                player.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 2f),
            )
            .putInt("volume_boost", player.optInt("volumeBoost", 0).coerceIn(0, 3))
            .putInt("quality_ceiling", player.optInt("qualityCeiling", 0).coerceAtLeast(0))
            .apply()
    }

    root.optJSONObject("look")?.let { look ->
        lookPrefs.edit()
            .putString("look", if (look.optString("look") == "amoled") "amoled" else "glass")
            .putInt("week_goal_minutes", look.optInt("weekGoalMinutes", 120).coerceIn(15, 600))
            .putBoolean("abandoned_reminders", look.optBoolean("abandonedReminders", false))
            .apply()
        LookState.ensure(context)
        LookState.setLook(context, lookPrefs.getString("look", "glass") ?: "glass")
    }

    root.optJSONObject("home")?.let { home ->
        val order = home.optJSONArray("order").toStringList()
        val hidden = home.optJSONArray("hidden").toStringList().toSet()
        if (order.isNotEmpty()) homeLayout.applyLayout(order, hidden)
    }

    val api = root.optString("apiBaseUrl").takeIf { it.isNotBlank() }
    if (api != null) apiStore.setBaseUrl(api)

    val manifests = mutableListOf<ExtensionManifest>()
    root.optJSONArray("extensions")?.let { arr ->
        for (i in 0 until arr.length()) {
            runCatching {
                ExtensionManifestParser.parse(arr.getString(i))
            }.getOrNull()?.let { manifests.add(it) }
        }
    }
    val disabledIds = root.optJSONArray("disabledSources").toStringList().toSet()
    if (manifests.isNotEmpty() || disabledIds.isNotEmpty()) {
        catalog.extensions.restore(manifests.distinctBy { it.id }, disabledIds)
    }

    val selected = root.optString("selectedSource").takeIf { it.isNotBlank() }
    if (selected != null) catalog.select(selected)

    return buildString {
        append("Restored")
        if (manifests.isNotEmpty()) append(" ${manifests.size} extension${if (manifests.size == 1) "" else "s"},")
        if (disabledIds.isNotEmpty()) append(" ${disabledIds.size} disabled source${if (disabledIds.size == 1) "" else "s"},")
        append(" player defaults, appearance and home layout.")
    }
}

/**
 * Key names a settings export must never carry: an API key, a token, an email,
 * a password or a session id. [IntroDbKeys.VAULT_KEYS] is the container the
 * TheIntroDB key used to travel in.
 */
private val SECRET_EXPORT_KEYS = setOf(
    IntroDbKeys.VAULT_KEYS,
    "apiKey",
    "api_key",
    "apikey",
    "token",
    "accessToken",
    "access_token",
    "refreshToken",
    "refresh_token",
    "sessionToken",
    "session_token",
    "sessionId",
    "session_id",
    "email",
    "password",
    "secret",
    "authorization",
).map { it.lowercase() }.toSet()

/**
 * Drops every secret-looking key from this object and from the objects nested
 * in it. Arrays (the extension manifests) are left alone: they are extension
 * definitions, not settings.
 */
private fun JSONObject.withoutSecrets(): JSONObject {
    val names = keys().asSequence().toList()
    for (name in names) {
        if (name.lowercase() in SECRET_EXPORT_KEYS) {
            remove(name)
        } else {
            optJSONObject(name)?.withoutSecrets()
        }
    }
    return this
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }
}
