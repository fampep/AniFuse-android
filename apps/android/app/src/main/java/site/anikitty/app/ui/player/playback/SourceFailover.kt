// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.nextLadderIndex
import site.anikitty.app.data.servers.qualityLabelHeight
import site.anikitty.app.data.servers.samePlaybackLadder

/**
 * What to do after the current URL fails.
 * [nextIndex] is null when every source has already been tried.
 * [resumeMs] is the playhead the next item must open at.
 */
internal data class SourceFailover(
    val nextIndex: Int?,
    val resumeMs: Long,
)

internal fun sourceFailover(
    index: Int,
    count: Int,
    livePositionMs: Long,
    heldResumeMs: Long,
    historyMs: Long,
    allowHistory: Boolean,
    sources: List<PlayableSource> = emptyList(),
): SourceFailover {
    val live = livePositionMs.coerceAtLeast(0L)
    val held = heldResumeMs.coerceAtLeast(0L)
    val history = historyMs.coerceAtLeast(0L)
    val resume = when {
        live > 2_000L -> live
        held > 2_000L -> held
        allowHistory && history > 2_000L -> history
        else -> maxOf(live, held)
    }
    val next = if (sources.isNotEmpty()) {
        nextLadderIndex(sources, index)
    } else {
        (index + 1).takeIf { count > 0 && it in 0 until count }
    }
    return SourceFailover(next, resume)
}

/** True when a fresh resolve returned URLs this attempt has not already played. */
internal fun hasNewPlayableUrls(current: Collection<String>, next: Collection<String>): Boolean {
    if (next.isEmpty()) return false
    return next.toSet() != current.toSet()
}

/**
 * Cast and phone share one fail-URL latch: a second NextSource / GiveUp for
 * the same media URL must not re-walk the playlist or paint error while the
 * first recovery is still in flight. Blank stamps never suppress.
 */
internal fun failUrlShouldSuppress(stampedUrl: String?, currentUrl: String?): Boolean {
    val stamped = stampedUrl?.takeIf { it.isNotBlank() } ?: return false
    val current = currentUrl?.takeIf { it.isNotBlank() } ?: return false
    return stamped == current
}

/** True for http(s) Media3 items — excludes offline `file:` / content remaps. */
internal fun playerUrlIsRemoteHttp(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)
}

/**
 * True when Media3 is still failing a remote URL after the playlist moved on.
 * [playlistUrl] must be the **live** playlist row (`latestSources` /
 * `latestSourceIndex`) — a composition snapshot of `source?.url` lags after a
 * walk and would treat a real successor failure as stale forever.
 *
 * Offline remaps never count ([playingOffline] or non-http player URI) so
 * progressive `file:` / HLS-cache signatures are not treated as stale forever.
 *
 * Does not require a fail-URL stamp: the stamp clears as soon as the playlist
 * advances, and suppress-before-stale would also short-circuit while the stamp
 * still matches the dead player URI.
 */
internal fun phoneFailStalePlayerShouldShadowOnly(
    playerUrl: String?,
    playlistUrl: String?,
    playingOffline: Boolean = false,
): Boolean {
    if (playingOffline) return false
    val player = playerUrl?.takeIf { it.isNotBlank() } ?: return false
    val playlist = playlistUrl?.takeIf { it.isNotBlank() } ?: return false
    if (player == playlist) return false
    return playerUrlIsRemoteHttp(player)
}

/**
 * Latch identity for clearing the **stable** cast fail-URL stamp array.
 * Cast listeners close over one array for the session — never replace that
 * array on [playAttempt]; clear slot 0 when this scope changes so Try again
 * can fail/walk the same CDN again.
 */
internal data class FailUrlLatchScope(
    val anilistId: Int,
    val episode: Int,
    val playAttempt: Int,
)

internal fun failUrlLatchScope(
    anilistId: Int,
    episode: Int,
    playAttempt: Int,
): FailUrlLatchScope = FailUrlLatchScope(
    anilistId = anilistId,
    episode = episode,
    playAttempt = playAttempt,
)

/** Clears the shared stamp so the next fail for [currentUrl] is not suppressed. */
internal fun clearFailUrlLatch(stamp: Array<String?>) {
    stamp[0] = null
}

/** Dead-host set passed into exhausted refresh — avoids re-racing known CDNs. */
data class PlayerRefreshContext(
    val playingHost: String,
    val deadHosts: Set<String>,
)

/** Normalize and union the live host with every host already marked dead. */
internal fun refreshBlockedHosts(playingHost: String, deadHosts: Set<String>): Set<String> {
    val blocked = deadHosts.mapNotNull(::normalizePlaybackHostToken).toMutableSet()
    normalizePlaybackHostToken(playingHost)?.let { blocked += it }
    return blocked
}

private fun normalizePlaybackHostToken(token: String): String? {
    val trimmed = token.trim()
    if (trimmed.isEmpty()) return null
    val host = if (trimmed.contains("://")) playbackHost(trimmed) else trimmed.lowercase()
    return host.takeIf { it.isNotEmpty() }
}

internal enum class PlayerFailoverMode {
    /** Probed runner-up on a different CDN — swap without a live resolve. */
    ShadowInstant,
    /** Every mirror dead — cold race across providers. */
    ColdResolve,
}

internal data class FailoverGlassCopy(
    val title: String,
    val subtitle: String,
)

internal fun failoverGlassCopy(
    mode: PlayerFailoverMode,
    hostHint: String?,
    prefetchHot: Boolean = false,
): FailoverGlassCopy =
    FailoverGlassCopy(
        title = failoverGlassTitle(mode, hostHint),
        subtitle = failoverGlassSubtitle(mode, prefetchHot),
    )

internal fun failoverGlassTitle(mode: PlayerFailoverMode, hostHint: String?): String {
    val host = hostHint?.trim()?.takeIf { it.isNotEmpty() }
    return when (mode) {
        PlayerFailoverMode.ShadowInstant ->
            if (host != null) "Switching to standby · $host" else "Switching to standby"
        PlayerFailoverMode.ColdResolve ->
            if (host != null) "Fresh stream · skipping $host" else "Looking for a fresh stream…"
    }
}

internal fun failoverGlassSubtitle(
    mode: PlayerFailoverMode,
    prefetchHot: Boolean = false,
): String = when (mode) {
    PlayerFailoverMode.ShadowInstant ->
        if (prefetchHot) "Shadow buffer hot — near-zero rebuffer"
        else "Instant shadow lane — no resolve"
    PlayerFailoverMode.ColdResolve -> "Probing the next healthy CDN"
}

/** Host of a playable URL, lowercased, without port or userinfo. */
internal fun playbackHost(url: String): String {
    val afterScheme = url.substringAfter("://", url)
    return afterScheme
        .substringBefore("/")
        .substringBefore("?")
        .substringAfter("@")
        .substringBefore(":")
        .lowercase()
}

/**
 * Next source whose host has not already failed this episode.
 * Prefers Race-dock health ([scoreOf] host) over playlist order so a HOT
 * mirror earlier in the resolve list is not skipped after a forward-only walk.
 * Equal scores keep the lower playlist index. Returns null once every
 * remaining host is in [deadHosts] so the player can force a fresh resolve.
 */
/**
 * Lower rung of the file that just failed, or null when that host is used up.
 * Null means the caller should mark the host dead and pick a different mirror.
 */
internal fun lowerRungIndex(
    sources: List<PlayableSource>,
    index: Int,
    deadHosts: Set<String>,
): Int? {
    val failed = sources.getOrNull(index) ?: return null
    val failedHeight = qualityLabelHeight(failed.label)
    return sources.indices.filter { i ->
        i != index &&
            samePlaybackLadder(failed, sources[i]) &&
            qualityLabelHeight(sources[i].label) < failedHeight &&
            playbackHost(sources[i].url) !in deadHosts
    }.maxByOrNull { qualityLabelHeight(sources[it].label) }
}

internal fun nextHealthySource(
    urls: List<String>,
    fromIndex: Int,
    deadHosts: Set<String>,
    scoreOf: (String) -> Int = { 0 },
): Int? {
    if (urls.isEmpty()) return null
    val candidates = urls.indices.filter { index ->
        if (index == fromIndex) return@filter false
        val host = playbackHost(urls[index])
        host.isEmpty() || host !in deadHosts
    }
    if (candidates.isEmpty()) return null
    return candidates.minWithOrNull(
        compareByDescending<Int> { scoreOf(playbackHost(urls[it])) }
            .thenBy { it },
    )
}

/**
 * True when a phone stall / late error must not walk the playlist or call
 * recoverExhausted — an in-flight fresh resolve owns the overlay, or a
 * successful playlist swap still holds the latch until setMediaItem settles.
 * Armed shadow swap is still allowed; walking would mark the new first host
 * dead while the player URI is still the rejected CDN.
 */
internal fun stallExhaustedShouldDeferToRefresh(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean = false,
): Boolean = refreshingSources || settleAfterResolve

/**
 * Phone applyPlaybackError / stall during refresh/settle must not walk the
 * playlist or paint error. Shadow is allowed only while [refreshingSources]
 * (playlist still the dead list). After settle starts the playlist is already
 * fresh — shadow would poison the new first host.
 */
internal fun phoneErrorDuringSettleShouldDefer(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    freshResolveHeld: Boolean,
): Boolean = refreshingSources || settleAfterResolve || freshResolveHeld

/**
 * [PlayerScreen.failCastSource] defers only while overlay/settle owns recovery —
 * same gate as phone stall. Ignores a lone [freshResolveHeld] so stale CAS
 * latch reclaim via [PlayerScreen.recoverExhausted] can still run.
 */
internal fun castFailShouldDefer(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    @Suppress("UNUSED_PARAMETER") freshResolveHeld: Boolean = false,
): Boolean = stallExhaustedShouldDeferToRefresh(
    refreshingSources = refreshingSources,
    settleAfterResolve = settleAfterResolve,
)

/** Shadow mid-refresh is safe; shadow after settle would blame the new first row. */
internal fun phoneSettleAllowsShadowSwap(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
): Boolean = refreshingSources && !settleAfterResolve

/**
 * During settle the playlist already points at the fresh/standby first host
 * while the player URI is still the dead CDN. Noting playlist[index] would
 * Race-score-sink the standby.
 */
internal fun settleStallShouldSinkPlaylistHost(settleAfterResolve: Boolean): Boolean =
    !settleAfterResolve

/**
 * Cast trickle-stall recovery — same settle / refresh / shadow ladder as phone
 * soft-stall. [FailCast] is the only path that may stamp castFailUrl and walk
 * peers; settle must never sink the fresh first host, and mid-refresh may only
 * hand off to an armed standby.
 */
internal enum class CastTrickleAction {
    /** Settle latch — wait for Cast load / setMediaItem. */
    Defer,
    /** Mid-refresh with (or without) standby — try shadow, never walk. */
    ShadowOnly,
    /** Steady cast — failCastSource (shadow → peers → recoverExhausted). */
    FailCast,
}

internal fun castTrickleStallAction(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
): CastTrickleAction {
    if (!settleStallShouldSinkPlaylistHost(settleAfterResolve)) {
        return CastTrickleAction.Defer
    }
    if (phoneSettleAllowsShadowSwap(refreshingSources, settleAfterResolve)) {
        return CastTrickleAction.ShadowOnly
    }
    if (stallExhaustedShouldDeferToRefresh(refreshingSources, settleAfterResolve)) {
        return CastTrickleAction.Defer
    }
    return CastTrickleAction.FailCast
}

/**
 * Settle hard-fail: receiver still shows the predecessor CDN. Late errors
 * must Defer. Cleared URLs after abortLoad of the want host are NOT
 * predecessor — those FailCast so a dead first load still walks peers.
 */
internal fun castFailIsPredecessorStillLive(
    wantUrl: String?,
    castPlayingUrl: String?,
    castLoadedUrl: String?,
): Boolean {
    val want = wantUrl?.takeIf { it.isNotBlank() } ?: return false
    val live = castPlayingUrl?.takeIf { it.isNotBlank() }
        ?: castLoadedUrl?.takeIf { it.isNotBlank() }
        ?: return false
    return live != want
}

/**
 * Hard cast fail ladder. Soft trickle keeps [castTrickleStallAction] (Defer
 * on settle). Hard fail during settle only Defers while the predecessor is
 * still live; want match or cleared abortLoad URLs → FailCast.
 */
internal fun castFailSourceAction(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    wantUrl: String?,
    castPlayingUrl: String?,
    castLoadedUrl: String?,
): CastTrickleAction {
    if (!settleAfterResolve) {
        return castTrickleStallAction(refreshingSources, settleAfterResolve = false)
    }
    if (castFailIsPredecessorStillLive(wantUrl, castPlayingUrl, castLoadedUrl)) {
        return CastTrickleAction.Defer
    }
    return CastTrickleAction.FailCast
}

/**
 * Cast settle authority — receiver media must match [wantUrl] with no load
 * in flight. Phone Exo URI is not enough while casting: quiet phone
 * setMediaItem clears the latch early and the next trickle sinks standby.
 */
internal fun castSettleMediaMatches(
    wantUrl: String?,
    castPlayingUrl: String?,
    castLoadedUrl: String?,
    loadInFlight: Boolean,
): Boolean {
    val want = wantUrl?.takeIf { it.isNotBlank() } ?: return false
    if (loadInFlight) return false
    val live = castPlayingUrl?.takeIf { it.isNotBlank() }
        ?: castLoadedUrl?.takeIf { it.isNotBlank() }
        ?: return false
    return live == want
}

internal const val SETTLE_LATCH_MS = 5_000L
internal const val CAST_SETTLE_LATCH_MS = 8_000L

internal fun settleLatchDeadlineMs(isCasting: Boolean): Long =
    if (isCasting) CAST_SETTLE_LATCH_MS else SETTLE_LATCH_MS

/**
 * Clear settleAfterResolve when the active surface holds [wantUrl], or the
 * deadline elapsed. Casting waits on Cast playing/loaded; phone waits on Exo.
 */
internal fun castSettleLatchShouldClear(
    settleAfterResolve: Boolean,
    isCasting: Boolean,
    phoneUri: String?,
    wantUrl: String?,
    castPlayingUrl: String?,
    castLoadedUrl: String?,
    loadInFlight: Boolean,
    deadlinePassed: Boolean,
): Boolean {
    if (!settleAfterResolve) return false
    if (deadlinePassed) return true
    val want = wantUrl?.takeIf { it.isNotBlank() } ?: return false
    return if (isCasting) {
        castSettleMediaMatches(
            wantUrl = want,
            castPlayingUrl = castPlayingUrl,
            castLoadedUrl = castLoadedUrl,
            loadInFlight = loadInFlight,
        )
    } else {
        !phoneUri.isNullOrBlank() && phoneUri == want
    }
}

/**
 * Phone or cast shadow mid-refresh must bump recoverGen so the in-flight
 * recoverExhausted cannot overwrite the standby playlist.
 */
internal fun shadowSwapAbortsInFlightResolve(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean,
    freshResolveHeld: Boolean,
): Boolean = refreshingSources || settleAfterResolve || freshResolveHeld

/**
 * CAS miss in recoverExhausted: defer while a refresh coroutine owns the
 * overlay or while settleAfterResolve holds the latch until the new media
 * URL loads. Reclaim only when both are false (stale latch after a finished
 * resolve that forgot to clear) so a later stall can still recover.
 */
internal fun recoverExhaustedCasMissShouldDefer(
    refreshingSources: Boolean,
    settleAfterResolve: Boolean = false,
): Boolean = refreshingSources || settleAfterResolve

/**
 * True when a stall / error swap can still reach another healthy host —
 * including mirrors **earlier** in the playlist after a Race-score jump to
 * a later row. Forward-only `size > index + 1` left those peers untried.
 */
internal fun failoverHasHealthyPeer(
    urls: List<String>,
    fromIndex: Int,
    deadHosts: Set<String>,
    scoreOf: (String) -> Int = { 0 },
): Boolean {
    val host = urls.getOrNull(fromIndex)?.let(::playbackHost).orEmpty()
    val blocked = if (host.isEmpty()) deadHosts else deadHosts + host
    return nextHealthySource(urls, fromIndex, blocked, scoreOf) != null
}

/**
 * What a playback error is allowed to do.
 * A dead CDN moves on. A decoder glitch after the file was already playing does not.
 */
internal enum class SourceRecovery {
    NextSource,
    RetrySame,
    SeekLive,
    GiveUp,
}

internal fun httpStatusOf(error: Throwable?): Int? {
    var current = error
    var guard = 0
    while (current != null && guard < 8) {
        val message = current.message.orEmpty()
        Regex("""(?:Response code|HTTP(?: status)?)[: ]+(\d{3})""").find(message)?.let {
            return it.groupValues[1].toInt()
        }
        current = current.cause
        guard++
    }
    return null
}

internal fun sourceRecovery(errorCode: Int, httpStatus: Int?, playedMs: Long): SourceRecovery {
    if (httpStatus != null) {
        return if (
            httpStatus == 401 || httpStatus == 403 || httpStatus == 404 ||
            httpStatus == 408 || httpStatus == 410 || httpStatus == 416 ||
            httpStatus == 429 || httpStatus in 500..599 || httpStatus in 400..499
        ) {
            SourceRecovery.NextSource
        } else {
            SourceRecovery.GiveUp
        }
    }
    val played = playedMs.coerceAtLeast(0L)
    // Numbers are androidx.media3.common.PlaybackException error codes.
    return when (errorCode) {
        1002 -> SourceRecovery.SeekLive
        2000, 2001, 2002, 2003, 2004, 2005, 2006, 2007 -> SourceRecovery.NextSource
        3001, 3002, 3003, 3004 -> SourceRecovery.NextSource
        // Decoder hiccup after a healthy start — retry once; otherwise flip mirrors fast.
        4003, 4006, 5002, 5003 -> if (played > 6_000L) SourceRecovery.RetrySame else SourceRecovery.NextSource
        4001, 4002, 4004, 4005, 5001, 5004 -> if (played < 3_500L) SourceRecovery.NextSource else SourceRecovery.GiveUp
        else -> if (played < 1_500L) SourceRecovery.NextSource else SourceRecovery.GiveUp
    }
}
