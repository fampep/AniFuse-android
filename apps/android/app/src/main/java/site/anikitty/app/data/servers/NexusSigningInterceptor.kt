// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Appends Anime Nexus CDN tokens to playlist and segment requests for one
 * [NexusVaultLane]. Phone Media3 and CastRelay each get their own interceptor
 * + vault slot so leaving the player cannot stomp a live Chromecast session.
 *
 * Harvested master / manifest tokens are reused for segments for a short
 * window. On 401/403, [NexusTokenRefresh] re-harvests the watch page once and
 * retries with the new tokens — mid-episode without tearing Media3 down.
 */
class NexusSigningInterceptor(
    private val lane: NexusVaultLane = NexusVaultLane.PHONE,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val state = NexusTokenVault.current(lane)
        if (state == null) {
            // Diagnostic for the "Nexus plays nothing" report: this is the exact
            // point where a request that needs signing goes out unsigned, which
            // 401s on every variant and segment while the pre-signed master
            // still loads. Watch logcat for AniFuseNexus while playing a Nexus
            // episode — if this fires, the vault is empty for this lane.
            if (nexusNeedsSign(url)) {
                android.util.Log.w(
                    "AniFuseNexus",
                    "unsigned $lane request: ${url.host}${url.encodedPath}",
                )
            }
            return chain.proceed(request)
        }
        if (!nexusNeedsSign(url)) return chain.proceed(request)

        val signedRequest = signRequest(request, state)
        val response = chain.proceed(signedRequest)
        if (!nexusAuthFailure(response.code)) return response
        // Already retried once — do not loop the WebView harvest.
        if (request.header(NEXUS_REFRESH_HDR) != null) return response

        response.close()
        if (!NexusTokenRefresh.refreshBlocking(lane)) {
            return chain.proceed(signedRequest)
        }
        val refreshed = NexusTokenVault.current(lane) ?: return chain.proceed(signedRequest)
        val retry = signRequest(
            request.newBuilder().header(NEXUS_REFRESH_HDR, "1").build(),
            refreshed,
        )
        return chain.proceed(retry)
    }

    private fun signRequest(request: Request, state: NexusTokenState): Request {
        val url = request.url
        val existingType = url.queryParameter("requestType")
        if (!existingType.isNullOrBlank() && !url.queryParameter("token").isNullOrBlank()) {
            // Already signed (resolve returned a master URL with tokens).
            return attachHeaders(request, state)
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
            return request
        }
        val signed = url.newBuilder()
            .setQueryParameter("token", token)
            .setQueryParameter("requestType", type)
            .setQueryParameter("sessionId", state.sessionId)
            .apply {
                if (type == "segment") {
                    setQueryParameter("segmentPath", url.encodedPath)
                }
            }
            .build()
        return attachHeaders(request.newBuilder().url(signed).build(), state)
    }

    private fun attachHeaders(request: Request, state: NexusTokenState): Request {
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

    companion object {
        /** Marks a single interceptor retry after a re-harvest — never loop. */
        internal const val NEXUS_REFRESH_HDR = "X-AniFuse-Nexus-Refreshed"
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
