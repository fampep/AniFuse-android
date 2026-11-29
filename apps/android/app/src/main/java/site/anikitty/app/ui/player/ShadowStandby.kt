// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/** A probed standby is stale after this. Signed CDN links rot faster than the next-episode cache. */
internal const val SHADOW_FRESH_MS = 8L * 60L * 1000L

/** Let the primary's first segments leave before the shadow probe opens its own connection. */
internal const val SHADOW_ARM_DELAY_MS = 400L

/**
 * Progressive file:// may race resolve while the download plays — retry an
 * empty arm without latching LOCAL so leaveOffline can still promote later.
 */
internal const val PROGRESSIVE_SHADOW_ARM_RETRY_MS = 2_400L
internal const val PROGRESSIVE_SHADOW_ARM_RETRY_BUDGET = 12

/** Stall budget once a different host is already probed and prefetched. */
internal const val SHADOW_STALL_MS = 2_400L

/** Stall budget when nothing warm exists yet — cut from 8s so cold failover feels instant. */
internal const val COLD_STALL_MS = 4_500L

internal enum class ShadowArm { Hold, Arm }

/**
 * Synthetic host key while a progressive file:// is on screen — empty
 * [playbackHost] would otherwise refuse to arm a live CDN standby.
 */
internal const val LOCAL_SHADOW_HOST = "local"

/**
 * Live remote and HLS-cache always arm. Progressive file:// arms only while
 * playingOffline so a spent offline hold can leave onto a probed CDN.
 */
internal fun liveShadowArmAllowed(
    playbackLocal: Boolean,
    playingOffline: Boolean = false,
): Boolean = !playbackLocal || playingOffline

/**
 * Never swap off a download onto a live CDN on a seek hiccup — only after
 * the session has left offline / HLS-cache playback.
 */
internal fun liveShadowSwapAllowed(playbackLocal: Boolean, playingOffline: Boolean): Boolean =
    !playbackLocal && !playingOffline

/** Stall walk / NextSource must not abandon an offline or HLS-cache copy. */
internal fun offlinePlaybackHoldsSource(playingOffline: Boolean): Boolean = playingOffline

/**
 * After the offline hold is spent, leaveOffline may use an armed shadow —
 * including progressive file:// (host key [LOCAL_SHADOW_HOST]).
 */
internal fun liveShadowLeaveOfflineAllowed(
    playbackLocal: Boolean,
    leaveOffline: Boolean,
): Boolean = leaveOffline

/**
 * Offline / HLS-cache BUFFERING that never surfaces as onPlayerError still
 * trips the trickle detector — handle it here instead of bailing silently.
 */
internal enum class OfflineCacheStallAction {
    /** First trip: seek+prepare on the same local/cache item. */
    HoldRetry,
    /** Hold spent + armed CDN: leaveOffline swap. */
    LeaveShadow,
    /** Hold spent, no standby — surface note; never live walk / cold resolve. */
    None,
}

/**
 * Pure policy for zombie offline stalls. Live path stays on the full
 * sourceFailover / recoverExhausted chain when [playingOffline] is false.
 */
internal fun offlineCacheStallAction(
    offlineRetried: Boolean,
    shadowLeaveReady: Boolean,
): OfflineCacheStallAction = when {
    !offlineRetried -> OfflineCacheStallAction.HoldRetry
    shadowLeaveReady -> OfflineCacheStallAction.LeaveShadow
    else -> OfflineCacheStallAction.None
}

/** Glass / recovery chip while an offline stall hold is active. */
internal fun offlineCacheStallRecoveryNote(
    action: OfflineCacheStallAction,
    standbyArming: Boolean = false,
): String? = when (action) {
    OfflineCacheStallAction.HoldRetry -> "Offline · retry"
    OfflineCacheStallAction.LeaveShadow -> "Switching source"
    OfflineCacheStallAction.None ->
        if (standbyArming) "Offline · warming standby" else "Offline · stall"
}

/**
 * True while a progressive download plays and a CDN standby is still probing —
 * not leave-ready yet, but not a dead stall either.
 */
internal fun offlineProgressiveStandbyArming(
    playbackLocal: Boolean,
    playingOffline: Boolean,
    playbackReady: Boolean,
    shadowLeaveReady: Boolean,
): Boolean =
    playbackLocal && playingOffline && playbackReady && !shadowLeaveReady

/** Empty shadow probe on progressive offline must not latch LOCAL — keep re-arming. */
internal fun shadowArmShouldRetryAfterEmptyProbe(
    playbackLocal: Boolean,
    playingOffline: Boolean,
): Boolean = playbackLocal && playingOffline

internal fun shadowArmShouldLatchAfterEmptyProbe(
    playbackLocal: Boolean,
    playingOffline: Boolean,
): Boolean = !shadowArmShouldRetryAfterEmptyProbe(playbackLocal, playingOffline)

internal fun shadowArmEmptyProbeRetryMs(): Long = PROGRESSIVE_SHADOW_ARM_RETRY_MS

internal fun shadowArmEmptyProbeRetryBudget(): Int = PROGRESSIVE_SHADOW_ARM_RETRY_BUDGET

/** Stall budget while on cache — match shadow-ready so leave feels instant. */
internal fun offlineCacheStallBudgetMs(shadowLeaveReady: Boolean): Long =
    shadowStallBudgetMs(standbyFresh = shadowLeaveReady)

/** Host identity for shadow arm/swap — progressive local always uses [LOCAL_SHADOW_HOST]. */
internal fun shadowPlayingHost(url: String, playbackLocal: Boolean): String {
    if (playbackLocal) return LOCAL_SHADOW_HOST
    return playbackHost(url)
}

/**
 * Host to feed [armLiveShadow] / [shadowStandbyReady] so progressive offline
 * excludes the CDN that was saved to disk. Passing [LOCAL_SHADOW_HOST] would
 * keep that remote URL in the ranked set and arm the same source already on file.
 */
internal fun shadowArmAvoidHost(
    playbackLocal: Boolean,
    sourceUrl: String,
    armKey: String,
): String {
    if (!playbackLocal) return armKey
    return playbackHost(sourceUrl).ifBlank { armKey }
}

/**
 * Progressive file:// never hits the HLS segment interceptor. Arming
 * [SegmentShadow] with the saved CDN as fromHost would retarget concurrent
 * downloads of that host onto this episode's standby.
 */
internal fun shadowShouldArmSegmentLane(playbackLocal: Boolean): Boolean = !playbackLocal

/** @deprecated Prefer [liveShadowArmAllowed] / [liveShadowSwapAllowed]. */
internal fun liveShadowAllowed(playbackLocal: Boolean): Boolean = liveShadowArmAllowed(playbackLocal)

/**
 * Arm the moment playback is ready, and again when failover lands on a new host.
 * The same host must not start a second race.
 */
internal fun shadowArm(playbackReady: Boolean, armedHost: String?, playingHost: String): ShadowArm {
    val host = playingHost.trim().lowercase()
    if (!playbackReady || host.isEmpty()) return ShadowArm.Hold
    if (armedHost?.trim()?.lowercase() == host) return ShadowArm.Hold
    return ShadowArm.Arm
}

/** True when the standby was probed recently and does not share the host that just failed. */
internal fun shadowStandbyReady(
    playingHost: String,
    standbyHost: String?,
    standbyAgeMs: Long,
    freshMs: Long = SHADOW_FRESH_MS,
): Boolean {
    val playing = playingHost.trim().lowercase()
    val standby = standbyHost?.trim()?.lowercase().orEmpty()
    if (playing.isEmpty() || standby.isEmpty() || standby == playing) return false
    return standbyAgeMs in 0..freshMs
}

/**
 * Mid-refresh warm LANE_SHADOW must promote into [shadowList] + swapToShadow —
 * burning it as the fresh playlist leaves ShadowOnly with an empty standby
 * after PlayableWarmCache.take already consumed the lane.
 */
internal enum class RefreshShadowWarmUse {
    /** Install into shadowList and swapToShadow. */
    PromoteToShadow,
    /** No shadow lane — use STANDBY / cold refresh as playlist. */
    PlaylistFallback,
}

internal fun refreshShadowWarmUse(
    inMemoryShadowReady: Boolean,
    warmShadowNonEmpty: Boolean,
): RefreshShadowWarmUse {
    if (inMemoryShadowReady) return RefreshShadowWarmUse.PlaylistFallback
    if (warmShadowNonEmpty) return RefreshShadowWarmUse.PromoteToShadow
    return RefreshShadowWarmUse.PlaylistFallback
}

/** Drop same-host mirrors so a promoted warm lane can pass shadowStandbyReady. */
internal fun refreshShadowPromoteCandidates(
    warm: List<String>,
    playingHost: String,
    hostOf: (String) -> String,
): List<String> {
    val playing = playingHost.trim().lowercase()
    return warm.filter { url ->
        val host = hostOf(url).trim().lowercase()
        host.isNotEmpty() && host != playing
    }
}

/**
 * Mid-refresh with a cold standby — clear the arm-once latch so
 * [shadowArm] re-probes while the overlay owns the episode. Settle must
 * not re-arm (playlist is already fresh).
 */
internal fun refreshShouldRearmShadow(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    shadowReady: Boolean,
): Boolean = refreshingSources && !settleAfterResolve && !shadowReady

/**
 * First READY arm may stamp [avoidHost] healthy. Mid-refresh re-arm must not —
 * that host is the stall/error sink; an 18h ok mark would Race-score it first.
 */
internal fun shadowArmMayNotePlayingHealthy(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
): Boolean = !refreshingSources && !settleAfterResolve

internal fun shadowStallBudgetMs(standbyFresh: Boolean): Long =
    if (standbyFresh) SHADOW_STALL_MS else COLD_STALL_MS

/**
 * Mid-refresh ShadowOnly with a cold in-memory list — peek LANE_SHADOW
 * (do not take) and promote other-host rows so trickle can swap before
 * recoverExhausted burns the lane as playlist.
 */
internal fun shadowOnlyPeekShouldPromote(
    inMemoryShadowReady: Boolean,
    peekedOtherHost: Boolean,
): Boolean = !inMemoryShadowReady && peekedOtherHost

internal fun shadowOnlyPeekPromoteRows(
    peekedUrls: List<String>,
    playingHost: String,
    hostOf: (String) -> String,
): List<String> {
    val playing = playingHost.trim().lowercase()
    return peekedUrls.filter { url ->
        val host = hostOf(url).trim().lowercase()
        host.isNotEmpty() && host != playing
    }
}

/**
 * Peek-promote must not install rows that swapToShadow would reject as
 * identical to the live playlist — that leaves a dirty in-memory standby
 * while LANE_SHADOW stays untaken.
 */
internal fun shadowOnlyPeekPromoteSwapEligible(
    armedUrls: List<String>,
    playlistUrls: List<String>,
): Boolean = armedUrls.isNotEmpty() && armedUrls != playlistUrls

/**
 * After installing peeked rows, a swap miss must clear them so seed / later
 * peek-promote do not treat dirty in-memory as ready.
 */
internal fun shadowOnlyPeekPromoteRollbackNeeded(swapOk: Boolean): Boolean = !swapOk

/**
 * CastPlayer RTT is slower than phone Exo — give TV a wider budget before
 * trickle-stall fires, still far under forever-buffering.
 */
internal const val CAST_STALL_MS = 3_600L
internal const val CAST_COLD_STALL_MS = 6_000L

internal fun castStallBudgetMs(standbyFresh: Boolean): Long =
    if (standbyFresh) CAST_STALL_MS else CAST_COLD_STALL_MS

/**
 * After a scrub / Skip Intro / double-tap seek, CastPlayer stays BUFFERING with
 * a frozen "buffered" (== playhead) sample. Suppress trickle for slightly longer
 * than [CAST_STALL_MS] so healthy seeks cannot burn the playlist.
 */
internal const val CAST_SEEK_STALL_GRACE_MS = 4_500L

/**
 * After seek / scrub / skip intro, ExoPlayer rebuffer can look like a zombie
 * trickle for [SHADOW_STALL_MS]. Hold failover slightly longer so healthy seeks
 * do not walk the playlist.
 */
internal const val PHONE_SEEK_STALL_GRACE_MS = 3_200L

/** Cast soft-stall only after the receiver clock belongs to this episode. */
internal fun castTrickleStallAllowed(
    isCasting: Boolean,
    castItemStarted: Boolean,
    castClockStale: Boolean,
    seekingOrLoadInFlight: Boolean = false,
): Boolean = isCasting && castItemStarted && !castClockStale && !seekingOrLoadInFlight

/** True while a recent Cast seek's rebuffer window is still open. */
internal fun castSeekSuppressesStall(
    seekArmedAtMs: Long,
    nowMs: Long,
    graceMs: Long = CAST_SEEK_STALL_GRACE_MS,
): Boolean = seekArmedAtMs > 0L && nowMs - seekArmedAtMs < graceMs.coerceAtLeast(0L)

/** True while a recent phone seek's rebuffer window is still open. */
internal fun phoneSeekSuppressesStall(
    seekArmedAtMs: Long,
    nowMs: Long,
    graceMs: Long = PHONE_SEEK_STALL_GRACE_MS,
): Boolean = seekArmedAtMs > 0L && nowMs - seekArmedAtMs < graceMs.coerceAtLeast(0L)

internal data class CastStallArm(
    val castItemStarted: Boolean,
    val stallBuffered: Long,
    val stallSince: Long,
)

/**
 * When Cast URL identity changes mid-episode, drop predecessor stall state so
 * the old item's BUFFERING cannot burn the successor's budget.
 */
internal fun castStallArmAfterSourceChange(
    prevUrl: String?,
    nextUrl: String?,
    castItemStarted: Boolean,
    stallBuffered: Long,
    stallSince: Long,
): CastStallArm {
    if (prevUrl.isNullOrBlank() || nextUrl.isNullOrBlank() || prevUrl == nextUrl) {
        return CastStallArm(castItemStarted, stallBuffered, stallSince)
    }
    return CastStallArm(
        castItemStarted = false,
        stallBuffered = -1L,
        stallSince = 0L,
    )
}

/**
 * After a source walk, re-arm on READY **or** BUFFERING so a zombie successor
 * that never reaches READY still enters the trickle detector. Always returns a
 * fresh stall arm — predecessor BUFFERING must not inherit its wall clock.
 *
 * [mediaMatchesSuccessor] must be true (Cast playing/loaded item URL is already
 * the new host) and [loadInFlight] false before BUFFERING counts — leftover
 * predecessor BUFFERING on the URL-flip tick cannot re-arm, and a load that
 * settles between progress ticks still matches once media commits.
 */
internal fun castSuccessorRearm(
    awaitSuccessor: Boolean,
    playbackState: Int,
    stateReady: Int,
    stateBuffering: Int,
    loadInFlight: Boolean = false,
    mediaMatchesSuccessor: Boolean = true,
): CastStallArm? {
    if (!awaitSuccessor) return null
    if (loadInFlight || !mediaMatchesSuccessor) return null
    if (playbackState != stateReady && playbackState != stateBuffering) return null
    return CastStallArm(
        castItemStarted = true,
        stallBuffered = -1L,
        stallSince = 0L,
    )
}

/**
 * Seek grace must wipe the pre-seek stall clock. Otherwise the first tick after
 * [CAST_SEEK_STALL_GRACE_MS] trips immediately on an aged [stallSince].
 */
internal fun castSeekGraceClearsStall(
    seekSuppressing: Boolean,
    stallBuffered: Long,
    stallSince: Long,
): CastStallArm {
    if (!seekSuppressing) {
        return CastStallArm(
            castItemStarted = true,
            stallBuffered = stallBuffered,
            stallSince = stallSince,
        )
    }
    return CastStallArm(
        castItemStarted = true,
        stallBuffered = -1L,
        stallSince = 0L,
    )
}

/**
 * Phone seek grace must wipe the pre-seek stall clock — same invariant as
 * [castSeekGraceClearsStall] on CastPlayer.
 */
internal fun phoneSeekGraceClearsStall(
    seekSuppressing: Boolean,
    stallBuffered: Long,
    stallSince: Long,
): CastStallArm = castSeekGraceClearsStall(
    seekSuppressing = seekSuppressing,
    stallBuffered = stallBuffered,
    stallSince = stallSince,
)

/**
 * Per-tick buffered advance still counted as a zombie CDN trickle.
 * Real ABR refill jumps hundreds of ms; a dying edge creeps ≤ this.
 */
internal const val TRICKLE_STALL_EPSILON_MS = 64L

internal data class TrickleStallState(
    val stallBuffered: Long,
    val stallSince: Long,
    val trip: Boolean,
)

/**
 * Stall detector that survives zombie CDNs slowly advancing [bufferedPosition].
 * Exact equality never held across ticks for those edges — this treats
 * per-tick advances ≤ [epsilonMs] as frozen and keeps [stallSince] running.
 * [stallBuffered] always tracks the latest sample so the next tick compares
 * against it (cumulative creep must not reset the wall clock).
 */
internal fun trickleStallTick(
    prevBuffered: Long,
    stallSince: Long,
    nowBuffered: Long,
    nowMs: Long,
    stalled: Boolean,
    budgetMs: Long,
    epsilonMs: Long = TRICKLE_STALL_EPSILON_MS,
): TrickleStallState {
    if (!stalled) {
        return TrickleStallState(
            stallBuffered = nowBuffered,
            stallSince = 0L,
            trip = false,
        )
    }
    // First sample or a real ABR refill jump — restart the wall clock.
    if (prevBuffered < 0L) {
        return TrickleStallState(
            stallBuffered = nowBuffered,
            stallSince = nowMs,
            trip = false,
        )
    }
    val tickDelta = kotlin.math.abs(nowBuffered - prevBuffered)
    if (tickDelta > epsilonMs) {
        return TrickleStallState(
            stallBuffered = nowBuffered,
            stallSince = nowMs,
            trip = false,
        )
    }
    val since = if (stallSince <= 0L) nowMs else stallSince
    return TrickleStallState(
        stallBuffered = nowBuffered,
        stallSince = since,
        trip = nowMs - since >= budgetMs.coerceAtLeast(0L),
    )
}

internal enum class FailureRoute { SameSource, NextInPlaylist, ShadowSwap, ColdResolve }

/**
 * A mid-roll 403, 5xx, exhausted CDN, or GiveUp with an armed standby swaps
 * to the probed runner-up before any cold resolve. Same-host mirrors are not
 * a recovery; the standby is a different host.
 */
internal fun failureRoute(
    recovery: SourceRecovery,
    playlistHasHealthyNext: Boolean,
    shadowReady: Boolean,
): FailureRoute = when (recovery) {
    SourceRecovery.SeekLive, SourceRecovery.RetrySame -> FailureRoute.SameSource
    SourceRecovery.GiveUp -> if (shadowReady) FailureRoute.ShadowSwap else FailureRoute.SameSource
    SourceRecovery.NextSource -> when {
        shadowReady -> FailureRoute.ShadowSwap
        playlistHasHealthyNext -> FailureRoute.NextInPlaylist
        else -> FailureRoute.ColdResolve
    }
}
