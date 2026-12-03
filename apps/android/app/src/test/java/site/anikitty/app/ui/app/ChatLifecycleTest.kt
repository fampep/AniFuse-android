// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import kotlinx.coroutines.Job
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatLifecycleTest {
    private class FakeSocket(private val closeAccepted: Boolean) : WebSocket {
        var closeCalls = 0
        var cancelled = false
        override fun request(): Request = Request.Builder().url("https://example.invalid/ws").build()
        override fun queueSize(): Long = 0
        override fun send(text: String): Boolean = true
        override fun send(bytes: ByteString): Boolean = true
        override fun close(code: Int, reason: String?): Boolean {
            closeCalls++
            return closeAccepted
        }
        override fun cancel() {
            cancelled = true
        }
    }

    @Test
    fun leavingClosesSocketAndStopsTypingPing() {
        val ws = FakeSocket(closeAccepted = true)
        val typing = Job()
        releaseChatSocket(ws, typing)
        assertEquals(1, ws.closeCalls)
        assertFalse(ws.cancelled)
        assertTrue(typing.isCancelled)
    }

    @Test
    fun refusedCloseFallsBackToCancel() {
        val ws = FakeSocket(closeAccepted = false)
        releaseChatSocket(ws, typingJob = null)
        assertTrue(ws.cancelled)
    }

    @Test
    fun clientThreadsAndPoolAreReleased() {
        val client = OkHttpClient()
        // Touch the executor so the dispatcher actually owns threads.
        client.dispatcher.executorService.execute { }
        releaseChatClient(client)
        assertTrue(client.dispatcher.executorService.isShutdown)
        assertEquals(0, client.connectionPool.connectionCount())
        assertEquals(0, client.dispatcher.runningCallsCount())
    }
}
