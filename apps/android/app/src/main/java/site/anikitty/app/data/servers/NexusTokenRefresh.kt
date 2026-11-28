// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReference

/**
 * Mid-episode Anime Nexus CDN token refresh via WebView re-harvest.
 *
 * Socket.IO challenge rotation is the long-term path; until that lands, a
 * 401/403 on a signed playlist/segment re-loads the watch page and swaps
 * tokens in the lane vault without tearing down Media3 / CastRelay.
 *
 * Phone and Cast lanes refresh independently — a phone re-harvest must never
 * rewrite the CAST vault mid-TV playback.
 */
object NexusTokenRefresh {
    /** Soft age after which a proactive refresh is worth attempting. */
    const val SOFT_TTL_MS = 12 * 60_000L

    /** Hard ceiling for a blocking OkHttp interceptor refresh. */
    const val BLOCKING_TIMEOUT_MS = 5_500L

    private val harvester = AtomicReference<NexusTokenHarvester?>(null)
    private val phoneMutex = Mutex()
    private val castMutex = Mutex()
    private val phoneFlight = AtomicReference<CompletableDeferred<Boolean>?>(null)
    private val castFlight = AtomicReference<CompletableDeferred<Boolean>?>(null)

    fun bind(tokenHarvester: NexusTokenHarvester) {
        harvester.set(tokenHarvester)
    }

    fun clearBinding() {
        harvester.set(null)
    }

    private fun mutex(lane: NexusVaultLane): Mutex =
        when (lane) {
            NexusVaultLane.PHONE -> phoneMutex
            NexusVaultLane.CAST -> castMutex
        }

    private fun flight(lane: NexusVaultLane): AtomicReference<CompletableDeferred<Boolean>?> =
        when (lane) {
            NexusVaultLane.PHONE -> phoneFlight
            NexusVaultLane.CAST -> castFlight
        }

    /**
     * Re-harvest tokens for [lane] when the vault still holds watch/hls URLs.
     * Single-flight: concurrent callers share one harvest.
     */
    suspend fun refresh(lane: NexusVaultLane): Boolean {
        val existing = flight(lane).get()
        if (existing != null) return existing.await()

        return mutex(lane).withLock {
            val again = flight(lane).get()
            if (again != null) return@withLock again.await()

            val deferred = CompletableDeferred<Boolean>()
            flight(lane).set(deferred)
            try {
                val ok = refreshOnce(lane)
                deferred.complete(ok)
                ok
            } catch (t: Throwable) {
                deferred.complete(false)
                throw t
            } finally {
                flight(lane).compareAndSet(deferred, null)
            }
        }
    }

    /** OkHttp interceptor path — never blocks longer than [BLOCKING_TIMEOUT_MS]. */
    fun refreshBlocking(lane: NexusVaultLane): Boolean =
        runBlocking {
            withTimeoutOrNull(BLOCKING_TIMEOUT_MS) { refresh(lane) } ?: false
        }

    private suspend fun refreshOnce(lane: NexusVaultLane): Boolean {
        val worker = harvester.get() ?: return false
        val state = NexusTokenVault.current(lane) ?: return false
        val watchUrl = state.watchUrl.trim()
        val hlsUrl = state.hlsUrl.trim()
        if (watchUrl.isBlank() || hlsUrl.isBlank() || state.episodeId.isBlank()) return false

        val tokens = worker.harvest(
            NexusHarvestRequest(
                episodeId = state.episodeId,
                watchUrl = watchUrl,
                hlsUrl = hlsUrl,
                fingerprint = state.fingerprint,
                cookies = emptyMap(),
            ),
        ) ?: return false
        if (tokens.sessionId.isBlank() || tokens.masterToken.isBlank()) return false

        val live = NexusTokenVault.current(lane) ?: return false
        // Episode switched while we harvested — drop the stale bag.
        if (live.episodeId != state.episodeId) return false

        val fp = tokens.fingerprint.takeIf { it.isNotBlank() } ?: live.fingerprint
        NexusTokenVault.install(
            live.copy(
                fingerprint = fp,
                sessionId = tokens.sessionId,
                masterToken = tokens.masterToken,
                manifestToken = tokens.manifestToken.ifBlank { tokens.masterToken },
                challenge = tokens.challenge.ifBlank { live.challenge },
                encryptedSecret = tokens.encryptedSecret.ifBlank { live.encryptedSecret },
                accessToken = tokens.accessToken.ifBlank { live.accessToken },
                updatedAtMs = System.currentTimeMillis(),
            ),
            lane,
        )
        return true
    }
}

internal fun NexusTokenState.isSoftExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
    nowMs - updatedAtMs >= NexusTokenRefresh.SOFT_TTL_MS

internal fun nexusAuthFailure(code: Int): Boolean = code == 401 || code == 403
