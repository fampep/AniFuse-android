// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import kotlinx.coroutines.Job
import okhttp3.OkHttpClient
import okhttp3.WebSocket

/**
 * Leaving a room or reconnecting: stop the pending typing ping and close
 * the socket, cancelling it outright if a clean close is refused (already
 * closing or failed), so its reader thread never outlives the room.
 */
internal fun releaseChatSocket(ws: WebSocket, typingJob: Job?) {
    typingJob?.cancel()
    if (!ws.close(1000, "bye")) ws.cancel()
}

/** The chat page owns its OkHttp client: stop its threads and pooled sockets. */
internal fun releaseChatClient(client: OkHttpClient) {
    client.dispatcher.cancelAll()
    client.dispatcher.executorService.shutdown()
    client.connectionPool.evictAll()
}
