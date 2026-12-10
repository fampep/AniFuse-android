// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * A playlist or segment that the CDN has already refused should not sit
 * through Media3's default retries before the next mirror starts.
 *
 * Instant failover on hard HTTP failures; one micro-retry on flaky networks.
 *
 * A 416 is the one exception: a segment object uploaded short answers it on
 * every Range request at the playlist's offset, and the host may re-upload the
 * object. It is retried a couple of times with a short delay, then failed
 * honestly so the player still fails over to another source.
 */
@UnstableApi
internal class FastFailLoadPolicy : DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 1) {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val exception = loadErrorInfo.exception
        val code = (exception as? HttpDataSource.InvalidResponseCodeException)?.responseCode
            ?: httpStatusOf(exception)
        if (code == RANGE_NOT_SATISFIABLE) {
            return if (loadErrorInfo.errorCount <= RANGE_NOT_SATISFIABLE_RETRIES) {
                RANGE_NOT_SATISFIABLE_DELAY_MS
            } else {
                C.TIME_UNSET
            }
        }
        if (code != null && (
                code == 401 || code == 403 || code == 404 || code == 410 ||
                    code == 429 || code in 500..599
                )
        ) {
            return C.TIME_UNSET
        }
        if (exception is UnknownHostException ||
            exception is SocketTimeoutException ||
            exception.cause is UnknownHostException ||
            exception.cause is SocketTimeoutException
        ) {
            // One short breath, then the next mirror — not Media3's long backoff.
            return if (loadErrorInfo.errorCount <= 1) 120L else C.TIME_UNSET
        }
        if (loadErrorInfo.errorCount >= 1) {
            return C.TIME_UNSET
        }
        return super.getRetryDelayMsFor(loadErrorInfo)
    }

    /**
     * Media3's [androidx.media3.exoplayer.upstream.Loader] throws from
     * `maybeThrowError()` while a retry is still pending once
     * `errorCount > minimumLoadableRetryCount`, so the 416 retries above need
     * this to cover them. Every other status still returns [C.TIME_UNSET]
     * (DONT_RETRY_FATAL), which the loader raises immediately regardless.
     */
    override fun getMinimumLoadableRetryCount(dataType: Int): Int = RANGE_NOT_SATISFIABLE_RETRIES

    private companion object {
        /** Range Not Satisfiable — the object is shorter than the requested range. */
        const val RANGE_NOT_SATISFIABLE = 416

        /** Retries before a 416 is treated as a real failure. */
        const val RANGE_NOT_SATISFIABLE_RETRIES = 2

        /** Short enough to keep failover quick, long enough for a re-upload. */
        const val RANGE_NOT_SATISFIABLE_DELAY_MS = 450L
    }
}
