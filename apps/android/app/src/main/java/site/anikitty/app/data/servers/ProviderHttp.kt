// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * One connection pool and dispatcher for every on-device extension. Each
 * provider still owns its timeouts, cookies and redirect policy via
 * [OkHttpClient.newBuilder], but DNS, TLS and HTTP/2 sessions are reused across
 * the race instead of built from scratch per extension.
 */
object ProviderHttp {
    val base: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(24, 5, TimeUnit.MINUTES))
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 8
            },
        )
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()
}
