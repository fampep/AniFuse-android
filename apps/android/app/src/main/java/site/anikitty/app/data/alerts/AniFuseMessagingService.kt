// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.alerts

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Receives the accounts server's data-only episode pushes. */
class AniFuseMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val alert = EpisodeAlert.fromPushData(message.data) ?: return
        if (!AiringAlerts.isEnabled(this) || !AiringAlerts.notificationsAllowed(this)) return
        // onMessageReceived has about ten seconds; the cover load is capped at four.
        runBlocking {
            withTimeoutOrNull(8_000L) { EpisodeNotifier.postEpisodeOut(applicationContext, alert) }
        }
    }

    override fun onNewToken(token: String) {
        PushRegistration.syncAsync(applicationContext, token)
    }
}
