// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.net

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Runs an OkHttp call so that cancelling the coroutine really cancels the
 * socket. A blocking `execute()` on an IO thread keeps running after its job
 * is cancelled: it holds a thread and, for Tenrai, a rate-limit slot.
 *
 * A response that arrives after cancellation is closed, never leaked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { runCatching { cancel() } }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resume(response) { _ -> response.close() }
            }
        },
    )
}

/**
 * [runCatching] that lets cancellation through. A plain `runCatching` around a
 * suspend call inside a `LaunchedEffect` swallows the cancel, so the effect
 * keeps going and writes stale or half-loaded state after its key changed.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Result.failure(error)
    }
