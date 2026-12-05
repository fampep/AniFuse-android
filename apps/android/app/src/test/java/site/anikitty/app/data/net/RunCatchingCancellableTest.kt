// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.net

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunCatchingCancellableTest {
    @Test
    fun failureIsCaught() {
        val result = runCatchingCancellable<Int> { throw IllegalStateException("boom") }
        assertTrue(result.isFailure)
        assertEquals("boom", result.exceptionOrNull()?.message)
    }

    @Test
    fun successPassesThrough() {
        assertEquals(7, runCatchingCancellable { 7 }.getOrNull())
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsRethrown() {
        runCatchingCancellable<Unit> { throw CancellationException("gone") }
    }

    @Test
    fun cancelledEffectDoesNotWriteStaleState() = runBlocking {
        var written = false
        val started = CompletableDeferred<Unit>()
        val job = launch {
            runCatchingCancellable {
                started.complete(Unit)
                awaitCancellation()
            }
            written = true
        }
        started.await()
        job.cancel()
        job.join()
        assertFalse(written)
    }
}
