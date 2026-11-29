// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.player.StreamWarmAction
import site.anikitty.app.ui.player.streamWarmAction
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Browse-away Cast binge — survives PlayerScreen so Home's mini remote can
 * skip intros and queue the next episode without reopening theater.
 *
 * Theater still owns chrome while [CastSessionHelper.hasScreen]; this object
 * only drives the mini bar + [CastPlaybackService] end-of-item parachute.
 */
internal object CastAwayBinge {
    var skipTimes by mutableStateOf(SkipTimes())
        private set
    var hasNext by mutableStateOf(false)
        private set
    var queueBusy by mutableStateOf(false)
        private set
    var activeSkipKind by mutableStateOf<String?>(null)
        private set
    var episode by mutableStateOf(0)
        private set

    @Volatile var onRequestNext: (() -> Unit)? = null
    @Volatile var onWarmNext: (() -> Unit)? = null
    @Volatile var onArmCredits: ((playingHost: String?) -> Unit)? = null
    /** Mid-cast CDN death while theater is closed — SoftReplace standby/next. */
    @Volatile var onMediaFailed: ((message: String) -> Unit)? = null

    private val nextTriggered = AtomicBoolean(false)
    private var lastAutoSkippedKey: String? = null
    private var warmedNext = false
    private var creditsArmed = false
    private var captionsWarmed = false

    fun syncFromTheater(
        episode: Int,
        skip: SkipTimes,
        hasNextEpisode: Boolean,
    ) {
        if (episode != this.episode) {
            this.episode = episode
            lastAutoSkippedKey = null
            warmedNext = false
            creditsArmed = false
            captionsWarmed = false
            nextTriggered.set(false)
            queueBusy = false
        }
        skipTimes = skip
        hasNext = hasNextEpisode
    }

    fun clear() {
        skipTimes = SkipTimes()
        hasNext = false
        queueBusy = false
        activeSkipKind = null
        episode = 0
        lastAutoSkippedKey = null
        warmedNext = false
        creditsArmed = false
        captionsWarmed = false
        nextTriggered.set(false)
        onRequestNext = null
        onWarmNext = null
        onArmCredits = null
        onMediaFailed = null
    }

    /** Manual Skip Intro / Recap / Credits from the mini remote. */
    fun skipActive(positionMs: Long): Long? {
        val active = skipTimes.activeAt(positionMs) ?: return null
        return active.second.endMs
    }

    fun requestNext(): Boolean {
        if (!hasNext) return false
        if (!nextTriggered.compareAndSet(false, true)) return false
        queueBusy = true
        val go = onRequestNext
        if (go == null) {
            nextTriggered.set(false)
            queueBusy = false
            return false
        }
        go.invoke()
        return true
    }

    /**
     * Receiver finished with no theater open — binge next when the queue is
     * armed, otherwise let [CastPlaybackService] tear the session down.
     */
    fun tryAdvanceOnFinished(autoNext: Boolean): Boolean {
        if (!autoNext || !hasNext) return false
        return requestNext()
    }

    fun onNextSettled(
        nextEpisode: Int,
        skip: SkipTimes,
        hasNextEpisode: Boolean,
    ) {
        episode = nextEpisode
        skipTimes = skip
        hasNext = hasNextEpisode
        queueBusy = false
        nextTriggered.set(false)
        lastAutoSkippedKey = null
        warmedNext = false
        creditsArmed = false
        captionsWarmed = false
        activeSkipKind = null
    }

    fun onNextFailed() {
        queueBusy = false
        nextTriggered.set(false)
    }

    /**
     * One tick of browse-away binge: auto-skip, credits advance, warm hooks.
     * Call from the mini controller poll — never while theater owns the session.
     */
    fun tick(
        positionMs: Long,
        durationMs: Long,
        autoSkip: Boolean,
        autoNext: Boolean,
        playingHost: String?,
    ): CastAwayTickAction {
        activeSkipKind = skipTimes.activeAt(positionMs)?.first
        val decision = castAwayTickDecision(
            positionMs = positionMs,
            durationMs = durationMs,
            skipTimes = skipTimes,
            hasNext = hasNext,
            autoSkip = autoSkip,
            autoNext = autoNext,
            nextTriggered = nextTriggered.get(),
            lastAutoSkippedKey = lastAutoSkippedKey,
            warmedNext = warmedNext,
            creditsArmed = creditsArmed,
            captionsWarmed = captionsWarmed,
        )
        when (decision) {
            is CastAwayTickAction.SeekSkip -> {
                lastAutoSkippedKey = decision.skipKey
            }
            CastAwayTickAction.AdvanceNext -> Unit
            CastAwayTickAction.WarmNext -> {
                warmedNext = true
                captionsWarmed = true
                onWarmNext?.invoke()
            }
            CastAwayTickAction.ArmCredits -> {
                creditsArmed = true
                if (hasNext) {
                    warmedNext = true
                    captionsWarmed = true
                }
                onArmCredits?.invoke(playingHost)
            }
            CastAwayTickAction.PrefetchCaptions -> {
                captionsWarmed = true
                // Warm callback also prefetches captions in LocalFirstApp.
                onWarmNext?.invoke()
            }
            CastAwayTickAction.None -> Unit
        }
        return decision
    }
}

/** Result of one browse-away binge poll. */
internal sealed class CastAwayTickAction {
    data object None : CastAwayTickAction()
    data class SeekSkip(
        val endMs: Long,
        val kind: String,
        val skipKey: String,
    ) : CastAwayTickAction()
    data object AdvanceNext : CastAwayTickAction()
    data object WarmNext : CastAwayTickAction()
    data object ArmCredits : CastAwayTickAction()
    data object PrefetchCaptions : CastAwayTickAction()
}

/** Last 15s without credits markers — still binge when autoplay is on. */
internal const val CAST_AWAY_NEAR_END_MS = 15_000L
internal const val CAST_AWAY_MIN_DURATION_MS = 120_000L

/**
 * Pure binge decision for the Home Cast remote. Credits + autoNext prefer
 * queueing the next episode over seeking past the outro (theater SoftSkip).
 */
internal fun castAwayTickDecision(
    positionMs: Long,
    durationMs: Long,
    skipTimes: SkipTimes,
    hasNext: Boolean,
    autoSkip: Boolean,
    autoNext: Boolean,
    nextTriggered: Boolean,
    lastAutoSkippedKey: String?,
    warmedNext: Boolean,
    creditsArmed: Boolean,
    captionsWarmed: Boolean,
): CastAwayTickAction {
    if (nextTriggered) return CastAwayTickAction.None
    val active = skipTimes.activeAt(positionMs)
    if (active != null) {
        val (kind, iv) = active
        val skipKey = "$kind:${iv.endMs}"
        if (kind == "credits" && autoNext && hasNext) {
            return CastAwayTickAction.AdvanceNext
        }
        val shouldAuto = kind == "recap" ||
            (autoSkip && (kind == "intro" || kind == "credits" || kind == "preview"))
        if (shouldAuto && skipKey != lastAutoSkippedKey) {
            return CastAwayTickAction.SeekSkip(
                endMs = iv.endMs,
                kind = kind,
                skipKey = skipKey,
            )
        }
    }
    if (
        autoNext &&
        hasNext &&
        durationMs >= CAST_AWAY_MIN_DURATION_MS &&
        positionMs > 0L
    ) {
        val remaining = (durationMs - positionMs).coerceAtLeast(0L)
        if (remaining in 1L..CAST_AWAY_NEAR_END_MS) {
            return CastAwayTickAction.AdvanceNext
        }
    }
    return when (
        streamWarmAction(
            positionMs = positionMs,
            durationMs = durationMs,
            hasNext = hasNext,
            nextWarmed = warmedNext,
            creditsArmed = creditsArmed,
            captionsWarmed = captionsWarmed,
        )
    ) {
        StreamWarmAction.None -> CastAwayTickAction.None
        StreamWarmAction.PrefetchCaptions -> CastAwayTickAction.PrefetchCaptions
        StreamWarmAction.ResolveNext -> CastAwayTickAction.WarmNext
        StreamWarmAction.ArmCredits -> CastAwayTickAction.ArmCredits
    }
}

/** Whether the mini remote should show a Skip chip for [kind]. */
internal fun castAwayShowSkipChip(kind: String?): Boolean =
    kind == "intro" || kind == "recap" || kind == "credits" || kind == "preview"

/** Next-episode disc — series only, not movies, and not while a queue load runs. */
internal fun castAwayShowNext(
    isMovie: Boolean,
    hasNext: Boolean,
    queueBusy: Boolean,
): Boolean = !isMovie && hasNext && !queueBusy
