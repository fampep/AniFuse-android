// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:Suppress("UnsafeOptInUsageError")
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter

/**
 * After a CDN swap the bandwidth meter still believes the previous host.
 * Cap the ladder briefly so the new pipe is not judged by a stale estimate,
 * then release so ABR climbs again. [ReseedableBandwidthMeter] also forces
 * the estimate itself so AdaptiveTrackSelection is not fighting a polluted
 * DefaultBandwidthMeter reading.
 */

/** Soft-cap ladder phases after a CDN host swap — surfaces on the chrome pill. */
internal enum class AbrFailoverPhase { Idle, Cap, Soft, Climb }

/** Glass chrome label while ABR is proving the new pipe. Null when uncapped. */
internal fun abrFailoverStatusPill(phase: AbrFailoverPhase): String? = when (phase) {
    AbrFailoverPhase.Cap -> "ABR · HOLD"
    AbrFailoverPhase.Soft -> "ABR · SOFT"
    AbrFailoverPhase.Climb -> "ABR · CLIMB"
    AbrFailoverPhase.Idle -> null
}

/** Soft ceiling while the new host proves itself. Seeded from the last good rung. */
internal fun abrFailoverCapBitrate(seedBitrate: Int): Int =
    seedBitrate.coerceIn(500_000, 2_400_000).coerceAtMost(1_200_000)

/**
 * Clamp a Cap/Soft/Climb rung under the live path ceiling (network ∩ host RTT)
 * so a metered/LTE or weak-mirror CDN death cannot thrash-climb above what Idle
 * rebind allows. Healthy Wi‑Fi + hot RTT stays uncapped.
 */
internal fun abrFailoverCappedBitrate(
    rung: Int,
    network: AbrNetworkClass,
    hostRttMs: Long? = null,
): Int {
    val ceiling = abrPathMaxVideoBitrate(network, hostRttMs)
    if (ceiling == Int.MAX_VALUE) return rung.coerceAtLeast(0)
    return rung.coerceIn(0, ceiling)
}

/** Race-dock RTT that already proves the new CDN — skip the Cap rung. */
internal const val ABR_HOT_RTT_MS = 120L

/** Warm RTT — shorten Cap/Soft dwells without skipping Cap. */
internal const val ABR_WARM_RTT_MS = 280L

/**
 * Skip Cap when Race dock / resolve already stamped a hot RTT for the new host.
 * Cold or unknown latency keeps the full Cap → Soft → Climb ladder.
 */
internal fun abrFailoverSkipCap(hostLatencyMs: Long?): Boolean {
    val rtt = hostLatencyMs ?: return false
    return rtt in 1L..ABR_HOT_RTT_MS
}

/** Hold the ceiling longer when the previous rung was high — the meter is more wrong. */
internal fun abrFailoverHoldMs(seedBitrate: Int, hostLatencyMs: Long? = null): Long {
    val base = when {
        seedBitrate >= 3_000_000 -> 3_200L
        seedBitrate >= 1_800_000 -> 2_600L
        else -> 2_000L
    }
    val rtt = hostLatencyMs ?: return base
    return when {
        rtt in 1L..ABR_HOT_RTT_MS -> 600L
        rtt in 1L..ABR_WARM_RTT_MS -> (base * 2L / 5L).coerceAtLeast(800L)
        else -> base
    }
}

/**
 * After the hold, climb through a soft release instead of jumping to uncapped.
 * Instant MAX invites a stall on a still-cold meter; 1.6× the seed (bounded)
 * lets ABR step up without a bitrate thrash.
 */
internal fun abrFailoverReleaseBitrate(seedBitrate: Int): Int {
    val seed = seedBitrate.coerceAtLeast(500_000)
    return (seed * 8L / 5L).toInt().coerceIn(1_200_000, 4_000_000)
}

/**
 * Second soft climb after [abrFailoverReleaseBitrate] — still capped so a
 * cold CDN cannot thrash to the top rung before the meter has samples.
 */
internal fun abrFailoverClimbBitrate(seedBitrate: Int): Int {
    val soft = abrFailoverReleaseBitrate(seedBitrate)
    return (soft * 7L / 4L).toInt().coerceIn(2_000_000, 6_000_000)
}

/** Soft-release dwell before the second climb — long enough for a segment sample. */
internal fun abrFailoverReleaseHoldMs(hostLatencyMs: Long? = null): Long {
    val rtt = hostLatencyMs ?: return 1_400L
    return when {
        rtt in 1L..ABR_HOT_RTT_MS -> 700L
        rtt in 1L..ABR_WARM_RTT_MS -> 900L
        else -> 1_400L
    }
}

/** Hold the second climb long enough for a few segment samples. */
internal fun abrFailoverClimbHoldMs(hostLatencyMs: Long? = null): Long {
    val rtt = hostLatencyMs ?: return 1_100L
    return when {
        rtt in 1L..ABR_HOT_RTT_MS -> 500L
        rtt in 1L..ABR_WARM_RTT_MS -> 700L
        else -> 1_100L
    }
}

/** Forced meter reading while the soft cap is live — matches the ladder ceiling. */
internal fun abrFailoverReseedBitrate(seedBitrate: Int): Long =
    abrFailoverCapBitrate(seedBitrate).toLong()

/**
 * Only reseed ABR when the CDN host actually changes. Same-host quality or
 * playlist swaps must not thrash the meter / soft-cap ladder. Callers must
 * key the soft-cap effect on the host (not the full URL) so a same-host swap
 * cannot cancel a mid-flight release and leave maxVideoBitrate stuck.
 */
internal fun abrFailoverShouldReseed(previousHost: String?, nextHost: String?): Boolean {
    val prev = previousHost?.trim()?.lowercase().orEmpty()
    val next = nextHost?.trim()?.lowercase().orEmpty()
    if (prev.isEmpty() || next.isEmpty()) return false
    return prev != next
}

/**
 * ShadowOnly / refresh promote flips [playbackHost] before Exo/Cast URI
 * settles. Cap must not Soft→Climb→clearReseed while the meter still
 * samples the dead edge (or empty) against the standby's first segments.
 */
internal fun abrFailoverHoldThroughSettle(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
): Boolean = refreshingSources || settleAfterResolve

/** Soft/Climb/clearReseed only after refresh overlay + settle latch clear. */
internal fun abrFailoverMayRelease(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
): Boolean = !abrFailoverHoldThroughSettle(refreshingSources, settleAfterResolve)

/**
 * While Cap/Soft/Climb owns the ladder, [abrNetworkLiveRebindAllowed] blocks
 * the Idle rebind path — a Wi‑Fi / unmetered upgrade mid-hold must still raise
 * [androidx.media3.common.TrackSelectionParameters.maxVideoBitrate]. Downgrades
 * and Idle defer to the ladder / Idle rebind so we do not fight settle hold.
 */
internal fun abrFailoverShouldReclampCeiling(
    previousNetwork: AbrNetworkClass,
    nextNetwork: AbrNetworkClass,
    phase: AbrFailoverPhase,
): Boolean {
    if (phase == AbrFailoverPhase.Idle) return false
    if (previousNetwork == nextNetwork) return false
    return abrNetworkLiveCeilingBps(nextNetwork) > abrNetworkLiveCeilingBps(previousNetwork)
}

/** Poll while Cap waits out settle — short enough to release ASAP. */
internal const val ABR_SETTLE_POLL_MS = 200L

/**
 * Wraps [DefaultBandwidthMeter] so a CDN failover can stamp a sane estimate
 * until the soft-release window ends. Without this, [getBitrateEstimate] still
 * reports the dead host and ABR fights the max-bitrate cap.
 */
@UnstableApi
internal class ReseedableBandwidthMeter(
    private val delegate: DefaultBandwidthMeter,
) : BandwidthMeter {
    @Volatile
    private var forcedBitrateBps: Long = -1L

    fun reseed(bitrateBps: Long) {
        forcedBitrateBps = bitrateBps.coerceAtLeast(100_000L)
    }

    fun clearReseed() {
        forcedBitrateBps = -1L
    }

    /** Exposed for unit tests — negative means the live meter is in charge. */
    internal fun forcedBitrateOrNull(): Long? =
        forcedBitrateBps.takeIf { it > 0L }

    override fun getBitrateEstimate(): Long {
        val forced = forcedBitrateBps
        if (forced > 0L) return forced
        return delegate.bitrateEstimate
    }

    override fun getTimeToFirstByteEstimateUs(): Long = delegate.timeToFirstByteEstimateUs

    override fun addEventListener(eventHandler: Handler, eventListener: BandwidthMeter.EventListener) {
        delegate.addEventListener(eventHandler, eventListener)
    }

    override fun removeEventListener(eventListener: BandwidthMeter.EventListener) {
        delegate.removeEventListener(eventListener)
    }

    override fun getTransferListener(): TransferListener = delegate.transferListener
}
