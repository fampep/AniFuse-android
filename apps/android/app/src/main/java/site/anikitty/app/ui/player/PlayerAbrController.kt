// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.delay
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.playableHost

/** Live ABR outputs PlayerScreen reads for cast ceilings and status chrome. */
internal data class PlayerAbrState(
    val liveAbrNetwork: AbrNetworkClass,
    val abrPhase: AbrFailoverPhase,
)

/**
 * Owns Wi‑Fi ↔ cell sampling, Idle ceiling/LoadControl rebind, and Cap → Soft
 * → Climb after a CDN host swap. Keeps the ladder out of the PlayerScreen
 * monolith so Cast/failover leaps do not stack into a 7k-line file.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun rememberPlayerAbrController(
    anilistId: Int,
    episode: Int,
    context: Context,
    playerPrefs: SharedPreferences,
    initialNetwork: AbrNetworkClass,
    trackSelector: DefaultTrackSelector?,
    bandwidthMeter: ReseedableBandwidthMeter?,
    loadControl: LiveAbrLoadControl?,
    sourceUrl: String?,
    playbackUrl: String?,
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    selectedVideoId: String,
    videoOptions: List<VideoOption>,
    onApplyVideoSelection: (DefaultTrackSelector, String, List<VideoOption>) -> Unit,
): PlayerAbrState {
    var liveAbrNetwork by remember(anilistId, episode, initialNetwork) {
        mutableStateOf(initialNetwork)
    }
    var bitrateCappedForHost by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var abrPhase by remember(anilistId, episode) { mutableStateOf(AbrFailoverPhase.Idle) }
    /**
     * User quality ceiling from Settings → Playback (0 = no cap). Applied on
     * top of the host/network ceiling so "Data saver" actually lowers the
     * ladder instead of only changing a label.
     */
    val userCeiling = playerPrefs.getInt("quality_ceiling", 0)
    fun capped(bits: Int): Int = if (userCeiling > 0) bits.coerceAtMost(userCeiling) else bits

    DisposableEffect(trackSelector, bandwidthMeter, loadControl) {
        if (trackSelector == null) return@DisposableEffect onDispose {}
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return@DisposableEffect onDispose {}
        val main = Handler(Looper.getMainLooper())
        val callback = object : ConnectivityManager.NetworkCallback() {
            private fun refresh() {
                main.post { liveAbrNetwork = abrNetworkClassFor(context) }
            }
            override fun onAvailable(network: Network) = refresh()
            override fun onLost(network: Network) = refresh()
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) = refresh()
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
            main.removeCallbacksAndMessages(null)
        }
    }

    LaunchedEffect(liveAbrNetwork, abrPhase, trackSelector, bandwidthMeter, loadControl, sourceUrl) {
        val selector = trackSelector ?: return@LaunchedEffect
        val meter = bandwidthMeter ?: return@LaunchedEffect
        if (!abrNetworkLiveRebindAllowed(abrPhase)) return@LaunchedEffect
        meter.clearReseed()
        val openHost = playableHost(sourceUrl.orEmpty())
        val openRtt = openHost.takeIf { it.isNotBlank() }
            ?.let { PlaybackHostHealth.latencyMs(it) }
        // Network class ∩ remembered CDN RTT — weak Wi‑Fi mirrors stay capped.
        val ceiling = abrPathMaxVideoBitrate(liveAbrNetwork, openRtt)
        selector.parameters = selector.parameters.buildUpon()
            .setMaxVideoBitrate(capped(ceiling))
            .build()
        loadControl?.rebind(abrLoadControlMs(liveAbrNetwork, openRtt))
    }

    var previousLiveAbrNetwork by remember(anilistId, episode) {
        mutableStateOf(liveAbrNetwork)
    }
    val playbackHost = playableHost(playbackUrl.orEmpty())
    LaunchedEffect(liveAbrNetwork, abrPhase, trackSelector, bandwidthMeter, playbackHost) {
        val selector = trackSelector ?: return@LaunchedEffect
        val prev = previousLiveAbrNetwork
        previousLiveAbrNetwork = liveAbrNetwork
        if (!abrFailoverShouldReclampCeiling(prev, liveAbrNetwork, abrPhase)) {
            return@LaunchedEffect
        }
        val seed = playerPrefs.getInt("last_video_bitrate", 1_500_000)
        val rung = when (abrPhase) {
            AbrFailoverPhase.Cap -> abrFailoverCapBitrate(seed)
            AbrFailoverPhase.Soft -> abrFailoverReleaseBitrate(seed)
            AbrFailoverPhase.Climb -> abrFailoverClimbBitrate(seed)
            AbrFailoverPhase.Idle -> return@LaunchedEffect
        }
        val hostRtt = playbackHost.takeIf { it.isNotBlank() }
            ?.let { PlaybackHostHealth.latencyMs(it) }
        val reclamped = abrFailoverCappedBitrate(rung, liveAbrNetwork, hostRtt)
        bandwidthMeter?.reseed(capped(reclamped).toLong().coerceAtLeast(100_000L))
        selector.parameters = selector.parameters.buildUpon()
            .setMaxVideoBitrate(capped(reclamped))
            .build()
    }

    val latestVideoId by rememberUpdatedState(selectedVideoId)
    val latestVideoOptions by rememberUpdatedState(videoOptions)
    val latestAbrNetwork by rememberUpdatedState(liveAbrNetwork)
    val latestRefreshingSources by rememberUpdatedState(refreshingSources)
    val latestSettleAfterResolve by rememberUpdatedState(settleAfterResolve)
    val latestApplyVideo by rememberUpdatedState(onApplyVideoSelection)

    LaunchedEffect(playbackHost, trackSelector, bandwidthMeter) {
        val selector = trackSelector ?: return@LaunchedEffect
        val meter = bandwidthMeter
        if (playbackHost.isBlank()) return@LaunchedEffect
        val previousHost = bitrateCappedForHost
        val first = previousHost == null
        bitrateCappedForHost = playbackHost
        if (first) return@LaunchedEffect
        try {
            val hostRtt = PlaybackHostHealth.latencyMs(playbackHost)
            if (!abrFailoverShouldReseed(previousHost, playbackHost)) {
                meter?.clearReseed()
                val ceiling = abrPathMaxVideoBitrate(latestAbrNetwork, hostRtt)
                selector.parameters = selector.parameters.buildUpon()
                    .setMaxVideoBitrate(capped(ceiling))
                    .build()
                return@LaunchedEffect
            }
            val seed = playerPrefs.getInt("last_video_bitrate", 1_500_000)
            fun applyCapHold() {
                val cap = abrFailoverCappedBitrate(
                    abrFailoverCapBitrate(seed),
                    latestAbrNetwork,
                    hostRtt,
                )
                abrPhase = AbrFailoverPhase.Cap
                meter?.reseed(capped(cap).toLong().coerceAtLeast(100_000L))
                selector.parameters = selector.parameters.buildUpon()
                    .setMaxVideoBitrate(capped(cap))
                    .build()
            }
            suspend fun awaitSettleRelease(): Boolean {
                while (
                    abrFailoverHoldThroughSettle(
                        latestRefreshingSources,
                        latestSettleAfterResolve,
                    )
                ) {
                    applyCapHold()
                    delay(ABR_SETTLE_POLL_MS)
                    if (trackSelector !== selector) return false
                }
                return true
            }
            if (!abrFailoverSkipCap(hostRtt)) {
                applyCapHold()
                delay(abrFailoverHoldMs(seed, hostRtt))
                if (trackSelector !== selector) return@LaunchedEffect
            }
            if (!awaitSettleRelease()) return@LaunchedEffect
            abrPhase = AbrFailoverPhase.Soft
            val soft = abrFailoverCappedBitrate(
                abrFailoverReleaseBitrate(seed),
                latestAbrNetwork,
                hostRtt,
            )
            meter?.reseed(capped(soft).toLong().coerceAtLeast(100_000L))
            selector.parameters = selector.parameters.buildUpon()
                .setMaxVideoBitrate(capped(soft))
                .build()
            delay(abrFailoverReleaseHoldMs(hostRtt))
            if (trackSelector !== selector) return@LaunchedEffect
            if (!awaitSettleRelease()) return@LaunchedEffect
            abrPhase = AbrFailoverPhase.Climb
            val climb = abrFailoverCappedBitrate(
                abrFailoverClimbBitrate(seed),
                latestAbrNetwork,
                hostRtt,
            )
            meter?.reseed(capped(climb).toLong().coerceAtLeast(100_000L))
            selector.parameters = selector.parameters.buildUpon()
                .setMaxVideoBitrate(capped(climb))
                .build()
            delay(abrFailoverClimbHoldMs(hostRtt))
            if (trackSelector !== selector) return@LaunchedEffect
            if (!awaitSettleRelease()) return@LaunchedEffect
            if (trackSelector === selector) {
                meter?.clearReseed()
                val ceiling = abrPathMaxVideoBitrate(latestAbrNetwork, hostRtt)
                selector.parameters = selector.parameters.buildUpon()
                    .setMaxVideoBitrate(capped(ceiling))
                    .build()
            }
        } finally {
            abrPhase = AbrFailoverPhase.Idle
            val locked = latestVideoId
            val selectorNow = trackSelector
            if (selectorNow != null && locked != "auto") {
                latestApplyVideo(selectorNow, locked, latestVideoOptions)
            }
        }
    }

    return PlayerAbrState(
        liveAbrNetwork = liveAbrNetwork,
        abrPhase = abrPhase,
    )
}
