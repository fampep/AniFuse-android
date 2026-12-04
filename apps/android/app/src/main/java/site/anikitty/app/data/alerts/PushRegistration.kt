// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import site.anikitty.app.AnikittyApp
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.account.AccountApi
import kotlin.coroutines.resume

/**
 * Server push for new-episode alerts. Firebase is only touched when the build
 * carries a Firebase app id (from google-services.json via a CI secret); a
 * build without it never initialises Firebase and keeps the local
 * WorkManager alerts. Registration also needs an AniFuse account and the
 * alerts switch on.
 */
object PushRegistration {
    private const val TAG = "AniFusePush"
    private const val PREFS = "anifuse_push"
    private const val KEY_TOKEN = "token"
    private const val KEY_SERVER = "server_fcm"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** True when this build has Firebase client config. */
    val configured: Boolean
        get() = BuildConfig.FIREBASE_APP_ID.isNotBlank() &&
            BuildConfig.FIREBASE_API_KEY.isNotBlank() &&
            BuildConfig.FIREBASE_PROJECT_ID.isNotBlank()

    /** Last answer from the server: does it deliver FCM? */
    fun serverDelivers(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SERVER, false)

    /** Call from Application.onCreate. No-op without Firebase config. */
    fun init(context: Context) {
        if (!configured) return
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                    .build()
                FirebaseApp.initializeApp(context, options)
            }
        }.onFailure { Log.w(TAG, "Firebase init failed", it) }
    }

    fun syncAsync(context: Context, freshToken: String? = null) {
        val app = context.applicationContext
        scope.launch { runCatching { sync(app, freshToken) } }
    }

    /**
     * Registers (or unregisters) this device with the accounts server so it
     * sends FCM alerts for the shows in watch history.
     */
    suspend fun sync(context: Context, freshToken: String? = null) {
        if (!configured || FirebaseApp.getApps(context).isEmpty()) return
        val app = context.applicationContext as? AnikittyApp ?: return
        val session = app.accountStore.sessionToken
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val messaging = FirebaseMessaging.getInstance()
        if (!AiringAlerts.isEnabled(context) || session.isNullOrBlank()) {
            val old = prefs.getString(KEY_TOKEN, null)
            if (old != null && !session.isNullOrBlank()) {
                runCatching { AccountApi().deletePushToken(session, old) }
            }
            prefs.edit().remove(KEY_TOKEN).putBoolean(KEY_SERVER, false).apply()
            messaging.isAutoInitEnabled = false
            return
        }
        messaging.isAutoInitEnabled = true
        val token = freshToken ?: awaitToken(messaging) ?: return
        val history = runCatching { app.database.watchHistoryDao().getAll() }.getOrDefault(emptyList())
        val followed = followedForAlerts(history).map { it.anilistId.toLong() }.distinct().take(MAX_FOLLOWED)
        val result = runCatching { AccountApi().putPushToken(session, token, followed) }
        result.onSuccess { serverFcm ->
            prefs.edit().putString(KEY_TOKEN, token).putBoolean(KEY_SERVER, serverFcm).apply()
        }.onFailure { Log.w(TAG, "push token registration failed: ${it.javaClass.simpleName}") }
    }

    private suspend fun awaitToken(messaging: FirebaseMessaging): String? =
        suspendCancellableCoroutine { cont ->
            messaging.token
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }

    private const val MAX_FOLLOWED = 500
}
