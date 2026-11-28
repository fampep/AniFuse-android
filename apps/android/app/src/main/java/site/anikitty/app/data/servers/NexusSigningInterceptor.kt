// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Appends Anime Nexus CDN tokens to playlist and segment requests for one
 * [NexusVaultLane]. Phone Media3 and CastRelay each get their own interceptor
 * + vault slot so leaving the player cannot stomp a live Chromecast session.
 *
 * Harvested master / manifest tokens are reused for segments for a short
 * window so playback works without owning the Socket.IO client on day one.
 */
class NexusSigningInterceptor(
    private val lane: NexusVaultLane = NexusVaultLane.PHONE,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val state = NexusTokenVault.current(lane) ?: return chain.proceed(chain.request())
        val request = chain.request()
        val url = request.url
        if (!nexusNeedsSign(url)) return chain.proceed(request)

        val existingType = url.queryParameter("requestType")
        if (!existingType.isNullOrBlank() && !url.queryParameter("token").isNullOrBlank()) {
            // Already signed (resolve returned a master URL with tokens).
            return chain.proceed(attachHeaders(request, state))
        }

        val path = url.encodedPath
        val (token, type) = when {
            path.endsWith(".m3u8") && path.contains("/stream/video") ->
                state.masterToken to "master"
            path.endsWith(".m3u8") ->
                state.manifestToken.ifBlank { state.masterToken } to "manifest"
            path.endsWith(".m4s") || path.endsWith(".mp4") || path.endsWith(".cmfv") ||
                path.endsWith(".cmfa") ->
                state.manifestToken.ifBlank { state.masterToken } to "segment"
            else ->
                state.manifestToken.ifBlank { state.masterToken } to "manifest"
        }
        if (token.isBlank() || state.sessionId.isBlank()) {
            return chain.proceed(request)
        }
        val signed = url.newBuilder()
            .setQueryParameter("token", token)
            .setQueryParameter("requestType", type)
            .setQueryParameter("sessionId", state.sessionId)
            .apply {
                if (type == "segment") {
                    val segmentPath = url.encodedPath
                    setQueryParameter("segmentPath", segmentPath)
                }
            }
            .build()
        return chain.proceed(attachHeaders(request.newBuilder().url(signed).build(), state))
    }

    private fun attachHeaders(request: okhttp3.Request, state: NexusTokenState): okhttp3.Request {
        val builder = request.newBuilder()
        if (request.header("X-Client-Fingerprint").isNullOrBlank()) {
            builder.header("X-Client-Fingerprint", state.fingerprint)
            builder.header("X-Fingerprint", state.fingerprint)
        }
        if (request.header("X-Session-ID").isNullOrBlank() && state.sessionId.isNotBlank()) {
            builder.header("X-Session-ID", state.sessionId)
        }
        if (request.header("Authorization").isNullOrBlank() && state.accessToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${state.accessToken}")
        }
        if (request.header("challenge").isNullOrBlank() && state.challenge.isNotBlank()) {
            builder.header("challenge", state.challenge)
            builder.header("encryptedSecret", state.encryptedSecret)
        }
        return builder.build()
    }
}

internal fun nexusNeedsSign(url: HttpUrl): Boolean {
    val host = url.host.lowercase()
    if (host == "api.anime.nexus") {
        return url.encodedPath.contains("/stream/") || url.encodedPath.contains("/video/")
    }
    if (host.endsWith("cdn.nexus") || host.endsWith("anime.delivery")) {
        return true
    }
    return false
}
