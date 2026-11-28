// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.atomic.AtomicReference

/**
 * Which playback surface owns a Nexus CDN session.
 * Phone Media3 and CastRelay must never share one slot — leaving the player
 * after Cast starts would otherwise rewrite tokens the TV relay still needs.
 */
enum class NexusVaultLane {
    PHONE,
    CAST,
}

/**
 * Live Anime Nexus CDN signing state per [NexusVaultLane].
 * Only [PlaybackPipeline] / [CastRelay] install from the applied [PlayableSource]
 * — resolve must not touch the vault or warm races stomp a live episode.
 */
data class NexusTokenState(
    val episodeId: String,
    val videoId: String,
    val fingerprint: String,
    val sessionId: String,
    @Volatile var masterToken: String,
    @Volatile var manifestToken: String,
    val challenge: String = "",
    val encryptedSecret: String = "",
    val accessToken: String = "",
    val watchUrl: String = "",
    val hlsUrl: String = "",
    @Volatile var updatedAtMs: Long = System.currentTimeMillis(),
)

object NexusTokenVault {
    private val phone = AtomicReference<NexusTokenState?>(null)
    private val cast = AtomicReference<NexusTokenState?>(null)

    private fun slot(lane: NexusVaultLane): AtomicReference<NexusTokenState?> =
        when (lane) {
            NexusVaultLane.PHONE -> phone
            NexusVaultLane.CAST -> cast
        }

    fun install(state: NexusTokenState, lane: NexusVaultLane = NexusVaultLane.PHONE) {
        slot(lane).set(state)
    }

    fun install(playback: NexusPlayback, lane: NexusVaultLane = NexusVaultLane.PHONE) {
        slot(lane).set(playback.toTokenState())
    }

    fun clear(lane: NexusVaultLane = NexusVaultLane.PHONE) {
        slot(lane).set(null)
    }

    fun current(lane: NexusVaultLane = NexusVaultLane.PHONE): NexusTokenState? =
        slot(lane).get()

    /**
     * Activate tokens for the applied source on [lane]. Prefer the bag on
     * [PlayableSource]; fall back to parsing a still-signed master URL after
     * process restore.
     */
    fun applyFromSource(
        source: PlayableSource,
        lane: NexusVaultLane = NexusVaultLane.PHONE,
    ) {
        val bag = source.nexus
        if (bag != null && bag.sessionId.isNotBlank() && bag.masterToken.isNotBlank()) {
            install(bag, lane)
            return
        }
        val parsed = nexusPlaybackFromSignedUrl(
            url = source.url,
            fingerprint = source.headers["X-Client-Fingerprint"]
                ?: source.headers["X-Fingerprint"]
                ?: "",
            episodeId = source.leadKey.orEmpty(),
            accessToken = source.headers["Authorization"]
                ?.removePrefix("Bearer ")
                ?.trim()
                .orEmpty(),
        )
        if (parsed != null) {
            install(parsed, lane)
            return
        }
        clear(lane)
    }
}

internal fun NexusPlayback.toTokenState(): NexusTokenState = NexusTokenState(
    episodeId = episodeId,
    videoId = videoId,
    fingerprint = fingerprint,
    sessionId = sessionId,
    masterToken = masterToken,
    manifestToken = manifestToken.ifBlank { masterToken },
    challenge = challenge,
    encryptedSecret = encryptedSecret,
    accessToken = accessToken,
    watchUrl = watchUrl,
    hlsUrl = hlsUrl,
)

/** Rebuild a playback bag from a still-signed master URL (warm cache / restore). */
internal fun nexusPlaybackFromSignedUrl(
    url: String,
    fingerprint: String,
    episodeId: String,
    accessToken: String = "",
): NexusPlayback? {
    val parsed = url.toHttpUrlOrNull() ?: return null
    val token = parsed.queryParameter("token").orEmpty()
    val sessionId = parsed.queryParameter("sessionId").orEmpty()
    val type = parsed.queryParameter("requestType").orEmpty()
    if (token.isBlank() || sessionId.isBlank()) return null
    if (type.isNotBlank() && !type.equals("master", ignoreCase = true)) return null
    val hlsBase = parsed.newBuilder()
        .removeAllQueryParameters("token")
        .removeAllQueryParameters("requestType")
        .removeAllQueryParameters("sessionId")
        .removeAllQueryParameters("segmentPath")
        .build()
        .toString()
    return NexusPlayback(
        episodeId = episodeId,
        videoId = nexusVideoId(url).orEmpty(),
        fingerprint = fingerprint,
        sessionId = sessionId,
        masterToken = token,
        manifestToken = token,
        accessToken = accessToken,
        hlsUrl = hlsBase,
    )
}
