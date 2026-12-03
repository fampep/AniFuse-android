// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Network-class + Race-dock RTT ladder for cold-open LoadControl and
 * AdaptiveTrackSelection. AbrFailover soft-caps after a CDN swap; this
 * shapes the player *before* the first segment so Wi‑Fi and metered LTE
 * do not share one static buffer / climb profile.
 */

internal enum class AbrNetworkClass {
    Wifi,
    UnmeteredCellular,
    Metered,
    Offline,
}

/** Glass chrome tip — null on healthy Wi‑Fi so the dock stays quiet. */
internal fun abrNetworkStatusPill(network: AbrNetworkClass): String? = when (network) {
    AbrNetworkClass.Wifi -> null
    AbrNetworkClass.UnmeteredCellular -> "ABR · NET · CELL"
    AbrNetworkClass.Metered -> "ABR · NET · METERED"
    AbrNetworkClass.Offline -> "ABR · NET · OFFLINE"
}

/**
 * Map connectivity booleans into a ladder class. Callers sample
 * [android.net.ConnectivityManager] once at ExoPlayer build.
 */
internal fun abrNetworkClass(
    hasInternet: Boolean,
    isWifi: Boolean,
    isMetered: Boolean,
): AbrNetworkClass = when {
    !hasInternet -> AbrNetworkClass.Offline
    isWifi -> AbrNetworkClass.Wifi
    isMetered -> AbrNetworkClass.Metered
    else -> AbrNetworkClass.UnmeteredCellular
}

/**
 * Buffer durations for [androidx.media3.exoplayer.DefaultLoadControl].
 * Always satisfies Media3's min ≥ playback / after-rebuffer invariants.
 */
internal data class AbrLoadControlMs(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val backBufferMs: Int,
)

/**
 * AdaptiveTrackSelection windows. Metered climbs slower and dumps faster;
 * hot Race-dock RTT shortens the quality-increase dwell on Wi‑Fi.
 */
internal data class AbrAdaptiveWindows(
    val minDurationForQualityIncreaseMs: Int,
    val maxDurationForQualityDecreaseMs: Int,
    val minDurationToRetainAfterDiscardMs: Int,
    val bandwidthFraction: Float,
)

/** LoadControl profile keyed by network class + optional host RTT. */
internal fun abrLoadControlMs(
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): AbrLoadControlMs {
    val hot = hostRttMs != null && hostRttMs in 1L..ABR_HOT_RTT_MS
    val warm = hostRttMs != null && hostRttMs in 1L..ABR_WARM_RTT_MS
    return when (network) {
        AbrNetworkClass.Wifi -> {
            val forPlayback = when {
                hot -> 200
                warm -> 260
                else -> 320
            }
            val afterRebuffer = when {
                hot -> 600
                warm -> 700
                else -> 800
            }
            AbrLoadControlMs(
                minBufferMs = 2_000,
                maxBufferMs = 50_000,
                bufferForPlaybackMs = forPlayback,
                bufferForPlaybackAfterRebufferMs = afterRebuffer,
                backBufferMs = 40_000,
            )
        }
        AbrNetworkClass.UnmeteredCellular -> AbrLoadControlMs(
            minBufferMs = 2_800,
            maxBufferMs = 40_000,
            bufferForPlaybackMs = if (hot) 360 else 480,
            bufferForPlaybackAfterRebufferMs = if (hot) 900 else 1_100,
            backBufferMs = 28_000,
        )
        AbrNetworkClass.Metered -> AbrLoadControlMs(
            minBufferMs = 3_600,
            maxBufferMs = 28_000,
            bufferForPlaybackMs = 800,
            bufferForPlaybackAfterRebufferMs = 1_600,
            backBufferMs = 20_000,
        )
        AbrNetworkClass.Offline -> AbrLoadControlMs(
            minBufferMs = 4_000,
            maxBufferMs = 24_000,
            bufferForPlaybackMs = 1_000,
            bufferForPlaybackAfterRebufferMs = 2_000,
            backBufferMs = 16_000,
        )
    }.also { requireAbrLoadControlValid(it) }
}

/** Adaptive windows keyed by network class + optional host RTT. */
internal fun abrAdaptiveWindows(
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): AbrAdaptiveWindows {
    val hot = hostRttMs != null && hostRttMs in 1L..ABR_HOT_RTT_MS
    val warm = hostRttMs != null && hostRttMs in 1L..ABR_WARM_RTT_MS
    return when (network) {
        AbrNetworkClass.Wifi -> AbrAdaptiveWindows(
            minDurationForQualityIncreaseMs = when {
                hot -> 2_200
                warm -> 2_700
                else -> 3_200
            },
            maxDurationForQualityDecreaseMs = 2_000,
            minDurationToRetainAfterDiscardMs = 10_000,
            bandwidthFraction = if (hot) 0.88f else 0.82f,
        )
        AbrNetworkClass.UnmeteredCellular -> AbrAdaptiveWindows(
            minDurationForQualityIncreaseMs = if (hot) 3_600 else 4_400,
            maxDurationForQualityDecreaseMs = 1_600,
            minDurationToRetainAfterDiscardMs = 8_000,
            bandwidthFraction = 0.78f,
        )
        AbrNetworkClass.Metered -> AbrAdaptiveWindows(
            minDurationForQualityIncreaseMs = 5_500,
            maxDurationForQualityDecreaseMs = 1_200,
            minDurationToRetainAfterDiscardMs = 6_000,
            bandwidthFraction = 0.70f,
        )
        AbrNetworkClass.Offline -> AbrAdaptiveWindows(
            minDurationForQualityIncreaseMs = 7_000,
            maxDurationForQualityDecreaseMs = 1_000,
            // Media3 requires retain-after-discard ≥ quality-increase window.
            minDurationToRetainAfterDiscardMs = 7_000,
            bandwidthFraction = 0.65f,
        )
    }.also { requireAbrAdaptiveValid(it) }
}

/**
 * Clamp the prefs seed so metered / cellular cold opens do not request a
 * 4K rung the pipe cannot sustain. Wi‑Fi keeps the remembered rung.
 */
internal fun abrSeedBitrate(prefsSeed: Int, network: AbrNetworkClass): Int {
    val seed = prefsSeed.coerceIn(400_000, 8_000_000)
    return when (network) {
        AbrNetworkClass.Wifi -> seed
        AbrNetworkClass.UnmeteredCellular -> seed.coerceAtMost(2_400_000)
        AbrNetworkClass.Metered -> seed.coerceAtMost(1_200_000)
        AbrNetworkClass.Offline -> seed.coerceAtMost(800_000)
    }
}

/** Mid-episode network-class change — rebind only when the ladder class moves. */
internal fun abrNetworkShouldRebind(
    previous: AbrNetworkClass,
    next: AbrNetworkClass,
): Boolean = previous != next

/**
 * Fixed live ceiling after Wi‑Fi → cell/metered mid-episode.
 *
 * Do **not** seed from `last_video_bitrate` — that pref tracks the currently
 * rendered rung (already ≤ ceiling), so each rebind would ratchet the cap
 * down forever (Offline dip → LTE never climbs back).
 */
internal fun abrNetworkLiveCeilingBps(network: AbrNetworkClass): Int = when (network) {
    AbrNetworkClass.Wifi -> Int.MAX_VALUE
    AbrNetworkClass.UnmeteredCellular -> 2_400_000
    AbrNetworkClass.Metered -> 1_200_000
    AbrNetworkClass.Offline -> 800_000
}

/** Cap maxVideoBitrate off Wi‑Fi; Wi‑Fi clears the live cap. */
internal fun abrNetworkLiveShouldCap(network: AbrNetworkClass): Boolean =
    network != AbrNetworkClass.Wifi

/**
 * Live [DefaultTrackSelector] ceiling. Cap bps off Wi‑Fi; uncapped on Wi‑Fi.
 * Does not touch [ReseedableBandwidthMeter] — forcing the estimate would pin
 * AdaptiveTrackSelection and block LTE downswitches.
 */
internal fun abrNetworkLiveMaxVideoBitrate(network: AbrNetworkClass): Int =
    if (abrNetworkLiveShouldCap(network)) {
        abrNetworkLiveCeilingBps(network)
    } else {
        Int.MAX_VALUE
    }

/**
 * CDN RTT that already proves a weak edge — hard-cap even on Wi‑Fi so ABR
 * cannot thrash a 4K rung over a remembered slow mirror.
 */
internal const val ABR_WEAK_RTT_MS = 450L

/**
 * Host-RTT path ceiling from [site.anikitty.app.data.servers.PlaybackHostHealth].
 * Hot paths stay uncapped; warm / weak / cold-slow edges clamp maxVideoBitrate
 * before AdaptiveTrackSelection climbs. Unknown RTT → no host clamp.
 */
internal fun abrHostPathCeilingBps(hostRttMs: Long?): Int {
    val rtt = hostRttMs ?: return Int.MAX_VALUE
    if (rtt <= 0L) return Int.MAX_VALUE
    return when {
        rtt <= ABR_HOT_RTT_MS -> Int.MAX_VALUE
        rtt <= ABR_WARM_RTT_MS -> 4_800_000
        rtt <= ABR_WEAK_RTT_MS -> 2_400_000
        else -> 1_200_000
    }
}

/**
 * Combined live ceiling: network class ∩ remembered CDN path RTT.
 * Weak Wi‑Fi mirrors still hard-cap; metered stays at the tighter of the two.
 */
internal fun abrPathMaxVideoBitrate(
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): Int {
    val net = abrNetworkLiveMaxVideoBitrate(network)
    val host = abrHostPathCeilingBps(hostRttMs)
    return minOf(net, host)
}

/** True when the host RTT clamp is tighter than (or equal while network uncapped). */
internal fun abrPathLiveShouldCap(
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): Boolean = abrPathMaxVideoBitrate(network, hostRttMs) != Int.MAX_VALUE

/**
 * Glass tip when a remembered weak CDN owns the ceiling. Falls back to the
 * network pill when only the class clamps.
 */
internal fun abrPathStatusPill(
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): String? {
    val host = abrHostPathCeilingBps(hostRttMs)
    val net = abrNetworkLiveMaxVideoBitrate(network)
    if (host < net || (net == Int.MAX_VALUE && host != Int.MAX_VALUE)) {
        return when {
            host <= 1_200_000 -> "ABR · PATH · WEAK"
            host <= 2_400_000 -> "ABR · PATH · HOLD"
            else -> "ABR · PATH · SOFT"
        }
    }
    return abrNetworkStatusPill(network)
}

/**
 * Map a live bitrate ceiling onto Chromecast HLS max-height.
 * Chromecast has no Media3 TrackSelector — [castRelayCapHeight] is the only
 * ladder ceiling. Null = uncapped (Wi‑Fi / hot path).
 *
 * Buckets mirror [abrNetworkLiveCeilingBps] + [abrHostPathCeilingBps]:
 * Offline 800k → 360, Metered/weak 1.2M → 480, Cellular/hold 2.4M → 720,
 * soft-path 4.8M → 1080, uncapped → null.
 */
internal fun abrBitrateToCastMaxHeight(bitrateBps: Int): Int? = when {
    bitrateBps == Int.MAX_VALUE || bitrateBps <= 0 -> null
    bitrateBps <= 800_000 -> 360
    bitrateBps <= 1_200_000 -> 480
    bitrateBps <= 2_400_000 -> 720
    bitrateBps <= 4_800_000 -> 1080
    else -> null
}

/**
 * Chromecast SoftReplace / Auto ceiling: network class ∩ remembered CDN path
 * RTT, expressed as HLS max-height. Weak Wi‑Fi mirrors hard-cap even when the
 * phone network class is uncapped so SoftReplace cannot uplink-thrash a dying
 * edge while phone ABR is already path-clamped. Null host RTT → network only.
 */
internal fun abrNetworkCastMaxHeight(
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): Int? = abrBitrateToCastMaxHeight(abrPathMaxVideoBitrate(network, hostRttMs))

/**
 * Do not fight AbrFailover Cap/Soft/Climb. Live network rebind only while Idle.
 */
internal fun abrNetworkLiveRebindAllowed(phase: AbrFailoverPhase): Boolean =
    phase == AbrFailoverPhase.Idle

/** Media3 crashes if minBufferMs is below either playback threshold. */
internal fun requireAbrLoadControlValid(profile: AbrLoadControlMs) {
    require(profile.minBufferMs >= profile.bufferForPlaybackMs) {
        "minBufferMs (${profile.minBufferMs}) < bufferForPlaybackMs (${profile.bufferForPlaybackMs})"
    }
    require(profile.minBufferMs >= profile.bufferForPlaybackAfterRebufferMs) {
        "minBufferMs (${profile.minBufferMs}) < afterRebuffer (${profile.bufferForPlaybackAfterRebufferMs})"
    }
    require(profile.maxBufferMs >= profile.minBufferMs) {
        "maxBufferMs (${profile.maxBufferMs}) < minBufferMs (${profile.minBufferMs})"
    }
    require(profile.backBufferMs >= 0)
}

/**
 * Media3 AdaptiveTrackSelection requires retain-after-discard ≥ quality-increase
 * or it warns and rewrites retain up — the intended dump window never applies.
 */
internal fun requireAbrAdaptiveValid(windows: AbrAdaptiveWindows) {
    require(windows.minDurationToRetainAfterDiscardMs >= windows.minDurationForQualityIncreaseMs) {
        "retain (${windows.minDurationToRetainAfterDiscardMs}) < increase " +
            "(${windows.minDurationForQualityIncreaseMs})"
    }
    require(windows.maxDurationForQualityDecreaseMs > 0)
    require(windows.bandwidthFraction in 0.01f..1f)
}

/**
 * Wi‑Fi detection that survives VPN-only active networks. Below API 31 a VPN
 * active network often exposes only TRANSPORT_VPN — walk sibling networks
 * *under that VPN* and treat unmetered VPN as Wi‑Fi. Sibling Wi‑Fi alone must
 * not win when the default route is metered cellular (captive / Adaptive
 * Connectivity) or ExoPlayer still downloads over LTE with a Wi‑Fi ladder.
 */
internal fun abrWifiLike(
    activeHasWifiOrEthernet: Boolean,
    activeHasVpn: Boolean,
    isMetered: Boolean,
    anyNetworkWifiOrEthernet: Boolean,
): Boolean {
    if (activeHasWifiOrEthernet) return true
    if (!activeHasVpn) return false
    // VPN active: sibling Wi‑Fi/Ethernet is the underlay, or unmetered VPN ≈ home.
    return anyNetworkWifiOrEthernet || !isMetered
}

/** Sample active network for the ABR ladder (cold open + live rebind). */
@Suppress("DEPRECATION") // allNetworks is the only way to see a VPN's underlay.
internal fun abrNetworkClassFor(context: android.content.Context): AbrNetworkClass {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        ?: return AbrNetworkClass.Offline
    val network = cm.activeNetwork ?: return AbrNetworkClass.Offline
    val caps = cm.getNetworkCapabilities(network) ?: return AbrNetworkClass.Offline
    val hasInternet = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val activeWifi = caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
    val activeVpn = caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)
    val siblingWifi = cm.allNetworks.any { other ->
        if (other == network) return@any false
        val otherCaps = cm.getNetworkCapabilities(other) ?: return@any false
        otherCaps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            otherCaps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
    }
    val isMetered = cm.isActiveNetworkMetered
    val isWifi = abrWifiLike(
        activeHasWifiOrEthernet = activeWifi,
        activeHasVpn = activeVpn,
        isMetered = isMetered,
        anyNetworkWifiOrEthernet = siblingWifi,
    )
    return abrNetworkClass(hasInternet = hasInternet, isWifi = isWifi, isMetered = isMetered)
}
