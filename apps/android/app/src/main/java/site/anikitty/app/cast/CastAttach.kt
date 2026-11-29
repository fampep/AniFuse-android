// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

/**
 * Whether the player should send the current episode to a Chromecast that is
 * already connected. A session that arrives before the stream list is ready
 * stays pending and loads once, not on every later callback.
 * A quality, audio, or failover change replaces an in-flight load.
 */
internal data class CastAttachDecision(
    val pending: Boolean,
    val loadStarted: Boolean,
    val load: Boolean,
)

internal enum class CastSessionReadiness {
    Down,
    Connecting,
    Ready,
}

/**
 * Ready means the receiver [remoteMediaClient] exists. CastPlayer can report
 * the session as available, and the session can be connected, before that
 * client exists. Loading then fails and must not be treated as a reason to
 * load again immediately.
 */
internal fun castSessionReadiness(
    connected: Boolean,
    hasRemoteClient: Boolean,
    playerSessionAvailable: Boolean,
): CastSessionReadiness {
    if (hasRemoteClient) return CastSessionReadiness.Ready
    if (connected || playerSessionAvailable) return CastSessionReadiness.Connecting
    return CastSessionReadiness.Down
}

/** How many times to retry a load that failed because the receiver client was missing. */
internal const val CAST_CLIENT_RETRY_LIMIT = 6

/**
 * Backoff before retry [attempt] (1-based). Null means stop and play on the phone.
 * Short steps so the first tap still lands once `remoteMediaClient` appears.
 */
internal fun castClientRetryDelayMs(attempt: Int): Long? {
    if (attempt !in 1..CAST_CLIENT_RETRY_LIMIT) return null
    return 120L * (1L shl (attempt - 1).coerceAtMost(4))
}

/**
 * A give-up only stops the wait that just ended. CastPlayer's availability
 * signal starts a fresh wait even when the receiver client is not ready yet,
 * because that callback usually fires only once.
 */
internal data class CastGiveUpReset(
    val gaveUp: Boolean,
    val retry: Int,
    val pending: Boolean,
    val load: Boolean,
)

internal fun reduceCastGiveUp(
    gaveUp: Boolean,
    retry: Int,
    pending: Boolean,
    availabilitySignaled: Boolean,
    clientReady: Boolean,
): CastGiveUpReset {
    if (!availabilitySignaled) {
        return CastGiveUpReset(gaveUp = gaveUp, retry = retry, pending = pending, load = false)
    }
    if (!clientReady) {
        return CastGiveUpReset(gaveUp = false, retry = 0, pending = true, load = false)
    }
    return CastGiveUpReset(gaveUp = false, retry = 0, pending = false, load = true)
}

internal fun reduceCastAttach(
    pending: Boolean,
    loadStarted: Boolean,
    sessionUp: Boolean,
    hasSource: Boolean,
    sourceChanged: Boolean = false,
    sessionConnecting: Boolean = false,
): CastAttachDecision {
    if (!sessionUp) {
        return CastAttachDecision(
            pending = sessionConnecting,
            loadStarted = false,
            load = false,
        )
    }
    if (loadStarted && !sourceChanged) {
        return CastAttachDecision(pending = false, loadStarted = true, load = false)
    }
    if (!hasSource) {
        return CastAttachDecision(pending = true, loadStarted = false, load = false)
    }
    return CastAttachDecision(pending = false, loadStarted = true, load = true)
}

/**
 * Connecting chrome while Cast is pending or handoff is in flight — independent
 * of whether the phone must already be muted.
 */
internal fun castHandoffChromeVisible(
    casting: Boolean,
    handoff: Boolean,
    pending: Boolean,
): Boolean = casting || handoff || pending

/**
 * Blank the phone [PlayerView] only after the TV owns a MediaItem (or settle).
 * Hiding the surface on mere pending/handoff left a black stage over the
 * episode and forced a second tap when the first load raced the receiver.
 */
internal fun castBlanksPhoneSurface(
    casting: Boolean,
    mediaCommitted: Boolean,
): Boolean = casting || mediaCommitted

/**
 * Scrub / ±10 / LiveClock ride CastPlayer once media is committed — not only
 * after settleReady flips [casting]. Mid-handoff seeks otherwise move the phone.
 */
internal fun castTransportOwnsPlayer(
    casting: Boolean,
    mediaCommitted: Boolean,
): Boolean = casting || mediaCommitted

/**
 * Mute the phone once the TV owns the episode. Pending / deferred
 * remoteMediaClient waits keep the phone playing so the handoff gap is not silent.
 */
internal fun castPhoneShouldStayQuiet(
    casting: Boolean,
    handoff: Boolean,
    pending: Boolean,
    receiverReady: Boolean = false,
): Boolean {
    if (casting) return true
    if (!(handoff || pending)) return false
    return receiverReady
}

/**
 * Phone Exo applies playlist media only when it owns playback — inverse of
 * [castPhoneShouldStayQuiet]. Settled cast / receiver-ready handoff let
 * [CastSessionHelper.load] own URL walks; dual setMediaItem races settle and
 * burns a second CDN session. Pending/handoff without receiverReady still
 * apply so the phone keeps the episode during connect. Key phone apply
 * effects on quiet inputs so cast-end re-applies the live URL.
 */
internal fun castPhoneShouldApplyMedia(
    casting: Boolean,
    handoff: Boolean,
    pending: Boolean,
    receiverReady: Boolean = false,
): Boolean = !castPhoneShouldStayQuiet(casting, handoff, pending, receiverReady)

/**
 * Caption SoftReplace/HardReload only when phone Exo already holds [wantUrl].
 * Cast-end must not mutate a pre-cast READY item before playlist setMediaItem;
 * bake captions into that apply instead.
 */
internal fun castPhoneCaptionAttachAllowed(
    applyMedia: Boolean,
    liveUri: String?,
    wantUrl: String?,
): Boolean {
    if (!applyMedia) return false
    val want = wantUrl?.takeIf { it.isNotBlank() } ?: return false
    val live = liveUri?.takeIf { it.isNotBlank() } ?: return false
    return live == want
}

/**
 * Phone setMediaItem start after cast-end / playlist apply.
 * [resumeAtMs] is cleared to 0 after the first resume seek — cast-end must
 * open at the live [playheadMs]/[positionMs], not rewind the episode.
 */
internal fun castPhoneApplyStartMs(
    resumeAtMs: Long,
    positionMs: Long,
    playheadMs: Long,
): Long = maxOf(
    resumeAtMs.coerceAtLeast(0L),
    positionMs.coerceAtLeast(0L),
    playheadMs.coerceAtLeast(0L),
)

/** Initial load may open at 0 — catch anything past this slack. */
internal const val CAST_PLAYHEAD_LOAD_SLACK_MS = 3_000L

/** Post-settle confirm loop — keep TV within half a second of the asked clock. */
internal const val CAST_PLAYHEAD_CONFIRM_SLACK_MS = 500L

/**
 * The receiver often opens at the start even when the load asked for a later
 * playhead, and a new episode can still be sitting on the previous ending.
 * One seek after it is playing puts the TV on the playhead we asked for.
 * A missing request is not a request to start at zero.
 */
internal fun castReceiverNeedsSeek(
    requestedMs: Long,
    receiverMs: Long,
    slackMs: Long = CAST_PLAYHEAD_LOAD_SLACK_MS,
): Boolean {
    if (requestedMs < 0L) return false
    val requested = requestedMs.coerceAtLeast(0L)
    val receiver = receiverMs.coerceAtLeast(0L)
    return kotlin.math.abs(requested - receiver) > slackMs
}

/**
 * Only a load this screen started may correct the receiver. Joining a load
 * already in flight did not record that load's playhead, so the screen clock
 * is still unknown or left over from the previous item.
 */
internal fun castMayCorrectReceiver(
    playheadRequested: Boolean,
    requestedMs: Long,
    receiverMs: Long,
): Boolean {
    if (!playheadRequested) return false
    return castReceiverNeedsSeek(requestedMs, receiverMs)
}

/**
 * A failed load hands the episode back to the phone. The attach flags have to
 * drop first, or the phone stays paused and the connecting screen stays up.
 * A receiver that is still playing is not a hand-back.
 */
internal data class CastHandoffRelease(
    val clearHandoff: Boolean,
    val playOnPhone: Boolean,
)

internal fun releaseCastHandoff(receiverStillPlaying: Boolean): CastHandoffRelease =
    if (receiverStillPlaying) {
        CastHandoffRelease(clearHandoff = false, playOnPhone = false)
    } else {
        CastHandoffRelease(clearHandoff = true, playOnPhone = true)
    }

/**
 * Clock to put on the phone when a cast load fails.
 * A load this screen just started carries the position for the episode now
 * showing. The cast clock can still be the previous episode, and that must
 * not become the resume point.
 */
internal fun castPhoneKnownPosition(
    loadRequested: Boolean,
    sentPositionMs: Long,
    screenPositionMs: Long,
    playheadMs: Long,
): Long {
    if (loadRequested && sentPositionMs >= 0L) return sentPositionMs.coerceAtLeast(0L)
    return maxOf(screenPositionMs.coerceAtLeast(0L), playheadMs.coerceAtLeast(0L))
}

/**
 * Where the phone resumes when the receiver disconnects.
 * The shared receiver can still be sitting on the previous episode until this
 * screen has seen it playing. A remounted episode does not inherit that clock.
 */
internal fun castDisconnectResumeMs(
    casting: Boolean,
    clockStale: Boolean,
    loadRequested: Boolean,
    sentPositionMs: Long,
    screenPositionMs: Long,
    playheadMs: Long,
    receiverMs: Long,
): Long {
    val receiverIsThisEpisode = casting && !clockStale && !loadRequested
    if (receiverIsThisEpisode) return receiverMs.coerceAtLeast(0L)
    return castPhoneKnownPosition(loadRequested, sentPositionMs, screenPositionMs, playheadMs)
}

/**
 * Where the phone should start after the TV hands the episode back.
 * The clock copied from the receiver wins when the phone is still at the start.
 * A phone that is already there does not need another seek.
 */
internal fun castPhoneResumeTarget(localMs: Long, knownMs: Long): Long? {
    val local = localMs.coerceAtLeast(0L)
    val known = knownMs.coerceAtLeast(0L)
    if (known <= 400L) return null
    val ahead = known - local
    if (ahead <= 0L) return null
    // Near cold start, even ~0.8s on the TV is worth catching. Mid-episode,
    // ignore sub-1.5s drift so the phone does not seek on every handback.
    val slack = if (local < 5_000L) 200L else 1_500L
    if (ahead <= slack) return null
    return known
}

/**
 * Playhead to send when attaching. A resume that is still pending wins even
 * if the phone has been playing from the start for a few seconds. A live
 * playhead wins only after that resume has been applied, or history is no
 * longer allowed.
 */
internal fun castAttachPositionMs(
    localPositionMs: Long,
    resumeAtMs: Long,
    startPositionMs: Long,
    allowHistoryFallback: Boolean,
    pendingResume: Boolean = false,
): Long {
    val local = localPositionMs.coerceAtLeast(0L)
    val resume = resumeAtMs.coerceAtLeast(0L)
    val history = if (allowHistoryFallback) startPositionMs.coerceAtLeast(0L) else 0L
    val saved = maxOf(resume, history)
    if (pendingResume && saved > 0L) return saved
    // Keep history for the first ~3s of phone playback so a slow Cast session
    // still opens mid-episode instead of restarting from the cold start buffer.
    if (local > 3_000L) return local
    return maxOf(local, saved)
}

/**
 * Playhead at Cast media commit after a deferred remoteMediaClient wait.
 * Never drops below the stamped attach clock — re-running [castAttachPositionMs]
 * after `castSentPositionMs` is set would clear pendingResume and open the TV
 * on the cold-start intro instead of the mid-episode resume.
 *
 * [lateResumeMs] covers history that lands during the wait while the phone is
 * still in the cold-start window (same ~3s rule as [castAttachPositionMs]).
 */
internal fun castLiveCommitPositionMs(
    stampedMs: Long,
    phoneMs: Long,
    knownMs: Long = 0L,
    lateResumeMs: Long = 0L,
): Long {
    val stamped = stampedMs.coerceAtLeast(0L)
    val phone = phoneMs.coerceAtLeast(0L)
    val known = knownMs.coerceAtLeast(0L)
    val late = lateResumeMs.coerceAtLeast(0L)
    val live = maxOf(stamped, phone, known)
    if (phone <= 3_000L && late > live) return late
    return live
}
