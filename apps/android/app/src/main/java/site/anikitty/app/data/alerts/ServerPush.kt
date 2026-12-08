// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import site.anikitty.app.AnikittyApp
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Optional self-hosted server push over UnifiedPush. Users who run a
 * distributor (the ntfy app, pointed at https://account.anikitty.moe/push or
 * any ntfy server) get alerts from the accounts server too; the distributor
 * keeps the single shared connection, so AniFuse never holds a socket of its
 * own. Local exact alarms ([AiringAlarms]) stay the primary path, and
 * [EpisodeNotifier] dedupes so an episode posts once.
 */
object ServerPush {
    const val NTFY_SERVER = "https://account.anikitty.moe/push"
    private const val TAG = "ServerPush"
    private const val PREFS = "anifuse_unifiedpush"
    private const val KEY_ON = "on"
    private const val KEY_ENDPOINT = "endpoint"
    private const val KEY_P256DH = "p256dh"
    private const val KEY_AUTH = "auth"
    private const val KEY_SENT = "sent_signature"
    private const val MAX_FOLLOWED = 500

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Installed UnifiedPush distributors (package names), excluding ourselves. */
    fun distributors(context: Context): List<String> =
        runCatching { UnifiedPush.getDistributors(context) }.getOrDefault(emptyList())
            .filter { it != context.packageName }

    fun isOn(context: Context): Boolean = prefs(context).getBoolean(KEY_ON, false)

    fun hasEndpoint(context: Context): Boolean = !prefs(context).getString(KEY_ENDPOINT, null).isNullOrBlank()

    /** Human label of the distributor in use, e.g. "ntfy". */
    fun distributorLabel(context: Context): String? {
        val pkg = runCatching { UnifiedPush.getAckDistributor(context) }.getOrNull() ?: return null
        val pm = context.packageManager
        return runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
    }

    /**
     * Turns server push on: uses the saved distributor, or the user's default
     * (Android may ask which one), then registers. [context] should be an
     * Activity so the picker can show.
     */
    fun enable(context: Context, done: (Boolean) -> Unit) {
        prefs(context).edit().putBoolean(KEY_ON, true).apply()
        runCatching {
            UnifiedPush.tryUseCurrentOrDefaultDistributor(context) { ok ->
                if (ok) {
                    runCatching { UnifiedPush.register(context, messageForDistributor = "AniFuse new episodes") }
                } else {
                    prefs(context).edit().putBoolean(KEY_ON, false).apply()
                }
                done(ok)
            }
        }.onFailure {
            prefs(context).edit().putBoolean(KEY_ON, false).apply()
            done(false)
        }
    }

    fun disable(context: Context) {
        val app = context.applicationContext
        val endpoint = prefs(app).getString(KEY_ENDPOINT, null)
        prefs(app).edit().clear().apply()
        runCatching { UnifiedPush.unregister(app) }
        if (!endpoint.isNullOrBlank()) {
            scope.launch {
                val session = (app as? AnikittyApp)?.accountStore?.sessionToken
                if (!session.isNullOrBlank()) runCatchingCancellable { AccountApi().deletePushToken(session, endpoint) }
            }
        }
    }

    internal fun onNewEndpoint(context: Context, endpoint: PushEndpoint) {
        val keys = endpoint.pubKeySet
        prefs(context).edit()
            .putString(KEY_ENDPOINT, endpoint.url)
            .putString(KEY_P256DH, keys?.pubKey)
            .putString(KEY_AUTH, keys?.auth)
            .remove(KEY_SENT)
            .apply()
        syncAsync(context)
    }

    internal fun onGone(context: Context) {
        prefs(context).edit().remove(KEY_ENDPOINT).remove(KEY_P256DH).remove(KEY_AUTH).remove(KEY_SENT).apply()
    }

    /** Re-sends the followed list when it changed (app start, airing check). */
    fun syncAsync(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatchingCancellable { sync(app) }.onFailure { Log.w(TAG, "sync failed: ${it.javaClass.simpleName}") } }
    }

    private suspend fun sync(context: Context) {
        if (!isOn(context)) return
        val p = prefs(context)
        val endpoint = p.getString(KEY_ENDPOINT, null)?.takeIf { it.startsWith("https://") } ?: return
        val app = context as? AnikittyApp ?: return
        val session = app.accountStore.sessionToken
        if (session.isNullOrBlank()) return
        if (!AiringAlerts.isEnabled(context)) {
            runCatchingCancellable { AccountApi().deletePushToken(session, endpoint) }
            p.edit().remove(KEY_SENT).apply()
            return
        }
        val history = runCatching { app.database.watchHistoryDao().getAll() }.getOrDefault(emptyList())
        val followed = alertTargets(history, ReminderPrefs.muted(context), ReminderPrefs.pinned(context))
            .keys.map { it.toLong() }.distinct().take(MAX_FOLLOWED)
        val signature = endpoint.hashCode().toString() + ":" + followed.sorted().hashCode()
        if (p.getString(KEY_SENT, null) == signature) return
        AccountApi().putPushToken(session, endpoint, p.getString(KEY_P256DH, null), p.getString(KEY_AUTH, null), followed)
        p.edit().putString(KEY_SENT, signature).apply()
    }

    internal fun onMessage(context: Context, content: ByteArray) {
        val alert = parsePushMessage(content) ?: return
        val app = context.applicationContext
        if (!AiringAlerts.isEnabled(app) || !AiringAlerts.notificationsAllowed(app)) return
        scope.launch { withTimeoutOrNull(8_000L) { EpisodeNotifier.postEpisodeOut(app, alert) } }
    }
}

/** The accounts server sends `{"type":"episode","anilist_id":"…",…}` as JSON. */
internal fun parsePushMessage(content: ByteArray): EpisodeAlert? {
    val json = runCatching { JSONObject(String(content, Charsets.UTF_8)) }.getOrNull() ?: return null
    val data = buildMap {
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            put(k, json.optString(k))
        }
    }
    return EpisodeAlert.fromPushData(data)
}

/** Receives endpoints and messages from the UnifiedPush distributor. */
class AniFusePushService : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        ServerPush.onNewEndpoint(applicationContext, endpoint)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        ServerPush.onMessage(applicationContext, message.content)
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        ServerPush.onGone(applicationContext)
    }

    override fun onUnregistered(instance: String) {
        ServerPush.onGone(applicationContext)
    }
}
