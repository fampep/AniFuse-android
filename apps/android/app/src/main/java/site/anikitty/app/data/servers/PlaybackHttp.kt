// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Playback HTTP goes through OkHttp so Referer and Origin are actually sent.
 * Android's HttpURLConnection drops those headers, and the CDNs answer 403.
 *
 * Phone Media3 / downloads / probes share [client] (PHONE Nexus lane).
 * [CastRelay] uses [castClient] so Chromecast signing cannot be stomped when
 * the phone player applies a different source.
 */
@OptIn(UnstableApi::class)
internal object PlaybackHttp {
    private val base: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .addInterceptor(SegmentRetargetInterceptor())
        .build()

    val client: OkHttpClient = base.newBuilder()
        .addInterceptor(NexusSigningInterceptor(NexusVaultLane.PHONE))
        .build()

    /** Cast relay CDN fetches — isolated CAST vault lane. */
    val castClient: OkHttpClient = base.newBuilder()
        .addInterceptor(NexusSigningInterceptor(NexusVaultLane.CAST))
        .build()

    fun factory(headers: Map<String, String>, userAgent: String): OkHttpDataSource.Factory =
        OkHttpDataSource.Factory(client)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(headers)

    fun castFactory(headers: Map<String, String>, userAgent: String): OkHttpDataSource.Factory =
        OkHttpDataSource.Factory(castClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(headers)
}
