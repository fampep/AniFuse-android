// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.PlayableWarmCache
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.creditsStandby
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.ui.player.AbrNetworkClass
import site.anikitty.app.ui.player.ShadowPrefetchLane
import site.anikitty.app.ui.player.ShadowPrefetchTarget
import site.anikitty.app.ui.player.ShadowStandbyPrefetcher
import site.anikitty.app.ui.player.abrNetworkClassFor
import site.anikitty.app.ui.player.playbackHost
import site.anikitty.app.ui.player.shadowPrefetchLane
import site.anikitty.app.ui.player.shadowPrefetchNeedsReseek
import site.anikitty.app.ui.player.shadowPrefetchSeekMs
import site.anikitty.app.ui.player.shadowPrefetchUrlsMatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Browse-away SoftReplace keep-alive interval. Theater LEs own warm while a
 * screen is attached; the service tick fills the gap after leave.
 */
internal const val CAST_AWAY_STANDBY_WARM_INTERVAL_MS = 4_000L

/**
 * Pure plan for one browse-away warm tick — fill STANDBY/SHADOW lanes, CastRelay
 * prefetch the SoftReplace lead, and optionally arm phone ShadowStandbyPrefetch
 * so a later theater reopen already has disk buffer.
 */
internal data class CastAwayStandbyWarmPlan(
    val fillStandby: List<PlayableSource>?,
    val fillShadow: List<PlayableSource>?,
    val prefetch: PlayableSource?,
    val siblings: List<PlayableSource>,
    val shadowPrefetch: PlayableSource?,
)

/**
 * Browse-away only — theater owns Race-dock + CastRelay warm while
 * [hasScreen]. Failover walk owns prepareGate; never contend.
 */
internal fun castAwayStandbyWarmAllowed(
    casting: Boolean,
    hasScreen: Boolean,
    loadInFlight: Boolean,
    failoverBusy: Boolean,
): Boolean = casting && !hasScreen && !loadInFlight && !failoverBusy

/**
 * SoftReplace lead: prefer a warmed STANDBY host, then SHADOW, then Race-best
 * playlist sibling that is not the settled CDN / dead set.
 */
internal fun castAwayStandbyLead(
    playlist: List<PlayableSource>,
    playingIndex: Int,
    deadHosts: Set<String>,
    peekedStandby: List<PlayableSource>?,
    peekedShadow: List<PlayableSource>?,
    settledUrl: String?,
    scoreOf: (String) -> Int = { 0 },
): PlayableSource? {
    val settledHost = settledUrl?.let { playableHost(it) }?.takeIf { it.isNotEmpty() }
    fun usable(source: PlayableSource): Boolean {
        val url = source.url.trim()
        if (url.isEmpty()) return false
        if (castWarmMatches(settledUrl, url)) return false
        val host = playableHost(url).ifBlank { playbackHost(url) }
        if (host.isEmpty()) return false
        if (host in deadHosts) return false
        if (settledHost != null && host == settledHost) return false
        return true
    }
    peekedStandby?.firstOrNull(::usable)?.let { return it }
    peekedShadow?.firstOrNull(::usable)?.let { return it }
    if (playlist.isEmpty()) return null
    val candidates = playlist.indices
        .filter { it != playingIndex }
        .mapNotNull { index -> playlist.getOrNull(index)?.takeIf(::usable) }
    return candidates.maxWithOrNull(
        compareBy<PlayableSource> { scoreOf(playableHost(it.url)) }
            .thenBy { playableHost(it.url) },
    )
}

/** Put LANE_STANDBY when empty or only mirrors the settled host. */
internal fun castAwayStandbyLaneNeedsFill(
    peekedStandby: List<PlayableSource>?,
    settledUrl: String?,
): Boolean {
    val lead = peekedStandby?.firstOrNull() ?: return true
    if (lead.url.isBlank()) return true
    return castWarmMatches(settledUrl, lead.url)
}

/** Put LANE_SHADOW when empty or only mirrors the settled host. */
internal fun castAwayShadowLaneNeedsFill(
    peekedShadow: List<PlayableSource>?,
    settledUrl: String?,
): Boolean {
    val lead = peekedShadow?.firstOrNull() ?: return true
    if (lead.url.isBlank()) return true
    return castWarmMatches(settledUrl, lead.url)
}

/**
 * Build the warm plan for one tick. [warmUrls] are already CastRelay-hot;
 * siblings fill leftover MRU seats after reserving the SoftReplace lead.
 */
internal fun castAwayStandbyWarmPlan(
    playlist: List<PlayableSource>,
    playingIndex: Int,
    deadHosts: Set<String>,
    peekedStandby: List<PlayableSource>?,
    peekedShadow: List<PlayableSource>?,
    settledUrl: String?,
    warmUrls: Set<String>,
    warmKeyCount: Int,
    scoreOf: (String) -> Int = { 0 },
): CastAwayStandbyWarmPlan {
    val lead = castAwayStandbyLead(
        playlist = playlist,
        playingIndex = playingIndex,
        deadHosts = deadHosts,
        peekedStandby = peekedStandby,
        peekedShadow = peekedShadow,
        settledUrl = settledUrl,
        scoreOf = scoreOf,
    )
    val fillStandby = if (
        lead != null &&
        castAwayStandbyLaneNeedsFill(peekedStandby, settledUrl)
    ) {
        listOf(lead)
    } else {
        null
    }
    val shadowPool = when {
        !peekedShadow.isNullOrEmpty() &&
            !castAwayShadowLaneNeedsFill(peekedShadow, settledUrl) -> null
        playlist.isNotEmpty() -> {
            val host = settledUrl?.let { playableHost(it) }.orEmpty()
            creditsStandby(playlist, host).takeIf { it.isNotEmpty() && it.first().url != settledUrl }
        }
        else -> null
    }
    val fillShadow = if (
        shadowPool != null &&
        castAwayShadowLaneNeedsFill(peekedShadow, settledUrl)
    ) {
        shadowPool
    } else {
        null
    }
    val prefetch = lead?.takeIf { source ->
        castStandbyPrefetchAllowed(
            casting = true,
            settledUrl = settledUrl,
            standbyUrl = source.url,
            loadInFlight = false,
        ) && warmUrls.none { castWarmMatches(it, source.url) }
    }
    val standbyUrl = lead?.url
    val standbyWarm = standbyUrl != null &&
        warmUrls.any { castWarmMatches(it, standbyUrl) }
    val reserved = castSiblingWarmStandbyReserve(
        standbyUrl = standbyUrl,
        settledUrl = settledUrl,
        standbyAlreadyWarm = standbyWarm,
    )
    val free = castSiblingWarmSlotsFree(warmKeyCount, reserved = reserved)
    val siblings = if (
        castSiblingWarmAllowed(
            casting = true,
            settledUrl = settledUrl,
            loadInFlight = false,
            freeSlots = free,
        )
    ) {
        val indices = castSiblingWarmIndices(
            count = playlist.size,
            playingIndex = playingIndex,
            settledUrl = settledUrl,
            urlOf = { playlist[it].url },
            alreadyWarm = { url ->
                warmUrls.any { castWarmMatches(it, url) } ||
                    castWarmMatches(standbyUrl, url)
            },
            scoreOf = { scoreOf(playableHost(playlist[it].url)) },
            limit = free,
        )
        indices.mapNotNull { playlist.getOrNull(it) }
    } else {
        emptyList()
    }
    return CastAwayStandbyWarmPlan(
        fillStandby = fillStandby,
        fillShadow = fillShadow,
        prefetch = prefetch,
        siblings = siblings,
        shadowPrefetch = lead,
    )
}

/**
 * Process-wide browse-away keeper — CastPlaybackService ticks this after leave
 * so SoftReplace can zero-reprepare: LANE_STANDBY/SHADOW + CastRelay warm body
 * → prepare-hit (no CDN master re-fetch) instead of an 8s cold trip.
 */
@OptIn(UnstableApi::class)
internal object CastAwayStandbyKeeper {
    private val warmIo = Executors.newSingleThreadExecutor { r ->
        Thread(r, "cast-away-standby-warm").apply {
            isDaemon = true
            // Best-effort warm. A throw here must never take the process (and
            // the user's Cast remote) down with it.
            setUncaughtExceptionHandler { _, e ->
                android.util.Log.w("AniKittyCast", "Browse-away standby warm failed", e)
            }
        }
    }
    private val prefetcher = AtomicReference<ShadowStandbyPrefetcher?>(null)
    private val main by lazy { Handler(Looper.getMainLooper()) }
    @Volatile private var lastTickElapsedMs: Long = -1L
    @Volatile private var lastArmUrl: String? = null

    fun clear() {
        lastTickElapsedMs = -1L
        lastArmUrl = null
        prefetcher.getAndSet(null)?.release()
    }

    /**
     * Live muted ShadowStandby buffered window — SoftReplace path-drop retarget
     * streams this span into CastRelay by media-sequence under the tighter
     * SoftReplace ceiling (not just the thin playhead lead).
     */
    fun shadowBufferedSpanMs(): Long =
        prefetcher.get()?.bufferedDurationMs()?.coerceAtLeast(0L) ?: 0L

    /** Muted shadow playhead; 0 when the keeper has no armed prefetcher. */
    fun shadowPositionMs(): Long =
        prefetcher.get()?.positionMs()?.coerceAtLeast(0L) ?: 0L

    /**
     * Rate-limited keep-alive. Safe on the service main ticker — heavy work
     * (CastRelay prefetch + ShadowStandbyPrefetch arm) runs on [warmIo].
     */
    fun tick(
        context: Context,
        helper: CastSessionHelper,
        anilistId: Int,
        episode: Int,
        audio: String,
        playheadMs: Long,
    ) {
        if (!castAwayStandbyWarmAllowed(
                casting = helper.casting,
                hasScreen = helper.hasScreen(),
                loadInFlight = helper.isLoadInFlight(),
                failoverBusy = CastAwayHandoff.failoverBusy,
            )
        ) {
            // Theater reattached — drop the muted phone shadow so it cannot
            // double-pull against PlayerScreen's own prefetcher.
            if (helper.hasScreen()) {
                prefetcher.getAndSet(null)?.release()
                lastArmUrl = null
            }
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (
            lastTickElapsedMs >= 0L &&
            now - lastTickElapsedMs < CAST_AWAY_STANDBY_WARM_INTERVAL_MS
        ) {
            return
        }
        lastTickElapsedMs = now
        val playlist = CastAwayHandoff.playlist
        if (playlist.isEmpty() || anilistId <= 0 || episode <= 0) return
        val audioKey = audio.trim().lowercase().ifBlank { "sub" }
        val settledUrl = helper.playingItem?.url ?: helper.loadedItem?.url
        val stampedCeiling = CastAwayHandoff.prefs?.maxVideoHeight
            ?: helper.playingItem?.height?.takeIf { it > 0 }
            ?: helper.loadedItem?.height?.takeIf { it > 0 }
        val liveNetwork = abrNetworkClassFor(context)
        fun softReplaceCeiling(url: String?): Int? = castSoftReplaceMaxHeight(
            stampedHeight = stampedCeiling,
            network = liveNetwork,
            mirrorUrl = url,
        )
        val peekedStandby = PlayableWarmCache.peek(
            anilistId, episode, audioKey, PlayableWarmCache.LANE_STANDBY,
        )
        val peekedShadow = PlayableWarmCache.peek(
            anilistId, episode, audioKey, PlayableWarmCache.LANE_SHADOW,
        )
        val plan = castAwayStandbyWarmPlan(
            playlist = playlist,
            playingIndex = CastAwayHandoff.sourceIndex,
            deadHosts = CastAwayHandoff.deadHosts,
            peekedStandby = peekedStandby,
            peekedShadow = peekedShadow,
            settledUrl = settledUrl,
            warmUrls = helper.warmUrls(),
            warmKeyCount = helper.warmKeyCount(),
            scoreOf = { PlaybackHostHealth.score(it) },
        )
        plan.fillStandby?.let { sources ->
            PlayableWarmCache.put(
                anilistId = anilistId,
                episode = episode,
                audio = audioKey,
                lane = PlayableWarmCache.LANE_STANDBY,
                sources = sources,
            )
        }
        plan.fillShadow?.let { sources ->
            PlayableWarmCache.put(
                anilistId = anilistId,
                episode = episode,
                audio = audioKey,
                lane = PlayableWarmCache.LANE_SHADOW,
                sources = sources,
            )
        }
        val app = context.applicationContext
        warmIo.execute {
            if (!castAwayStandbyWarmAllowed(
                    casting = helper.casting,
                    hasScreen = helper.hasScreen(),
                    loadInFlight = helper.isLoadInFlight(),
                    failoverBusy = CastAwayHandoff.failoverBusy,
                )
            ) {
                return@execute
            }
            plan.prefetch?.let { source ->
                runCatching {
                    helper.prefetchForCastSwitch(source, softReplaceCeiling(source.url))
                }
            }
            for (sibling in plan.siblings) {
                if (helper.isLoadInFlight() || CastAwayHandoff.failoverBusy) break
                if (helper.hasScreen()) break
                runCatching {
                    helper.prefetchForCastSwitch(sibling, softReplaceCeiling(sibling.url))
                }
            }
            // SoftReplace lead: playlist may already be warm (prefetch null) —
            // still pull MAP + playhead-aligned segments (or absorb ShadowStandby).
            val segmentLead = plan.shadowPrefetch ?: plan.prefetch
            val rollingHead = helper.resolvedRollingForwardPlayheadMs(playheadMs)
            segmentLead?.let { source ->
                if (!helper.isLoadInFlight() && !CastAwayHandoff.failoverBusy && !helper.hasScreen()) {
                    runCatching {
                        helper.warmLeadSegments(
                            source = source,
                            maxVideoHeight = softReplaceCeiling(source.url),
                            playheadMs = rollingHead,
                        )
                    }
                }
            }
            // The muted ExoPlayer is main-looper only. Building or arming it
            // here on warmIo threw "Player is accessed on the wrong thread"
            // and the uncaught exception killed the app right after the user
            // left the player while casting.
            val shadowLead = plan.shadowPrefetch
            main.post {
                if (helper.hasScreen()) return@post
                runCatching {
                    armShadowPrefetch(
                        app = app,
                        anilistId = anilistId,
                        episode = episode,
                        lead = shadowLead,
                        playheadMs = rollingHead,
                    )
                }
            }
            // Second pass — stream ShadowStandbyPrefetch spans into CastRelay by
            // media-sequence so mid-show SoftReplace paints without seek-cold TTFB.
            // Rolling forward: advance under the live Cast playhead (never a stale
            // trailing shadow/remembered head) without cold-repreparing.
            segmentLead?.let { source ->
                if (!helper.isLoadInFlight() && !CastAwayHandoff.failoverBusy && !helper.hasScreen()) {
                    val ceiling = softReplaceCeiling(source.url)
                    val rolled = runCatching {
                        helper.rollForwardWarmLead(
                            source = source,
                            maxVideoHeight = ceiling,
                            playheadMs = rollingHead,
                        )
                    }.getOrDefault(0)
                    if (rolled <= 0) {
                        val spanMs = shadowBufferedSpanMs()
                        if (spanMs > 0L) {
                            runCatching {
                                helper.warmLeadSegments(
                                    source = source,
                                    maxVideoHeight = ceiling,
                                    playheadMs = rollingHead,
                                    spanMs = spanMs,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun armShadowPrefetch(
        app: Context,
        anilistId: Int,
        episode: Int,
        lead: PlayableSource?,
        playheadMs: Long,
    ) {
        if (lead == null || lead.url.isBlank()) {
            prefetcher.get()?.clear()
            lastArmUrl = null
            return
        }
        val lane = shadowPrefetchLane(
            casting = true,
            network = AbrNetworkClass.Wifi,
            standbyReady = true,
            standbyUrl = lead.url,
            nextUrl = null,
            nearCredits = false,
            browseAwayCasting = true,
        )
        if (lane == ShadowPrefetchLane.Hold) {
            prefetcher.get()?.clear()
            lastArmUrl = null
            return
        }
        var player = prefetcher.get()
        if (player == null) {
            val created = ShadowStandbyPrefetcher(app)
            if (!prefetcher.compareAndSet(null, created)) {
                created.release()
            }
            player = prefetcher.get() ?: return
        }
        val seek = shadowPrefetchSeekMs(lane, playheadMs)
        val same = shadowPrefetchUrlsMatch(lastArmUrl, lead.url) &&
            shadowPrefetchUrlsMatch(player.currentUrl(), lead.url) &&
            player.currentLane() == lane
        if (same) {
            // Reseek when the TV playhead outruns the muted window.
            if (
                shadowPrefetchNeedsReseek(
                    lane = lane,
                    playheadMs = playheadMs,
                    shadowPositionMs = player.positionMs(),
                    shadowBufferedMs = player.bufferedDurationMs(),
                )
            ) {
                player.reseek(seek)
            }
            return
        }
        lastArmUrl = lead.url
        player.warm(
            target = ShadowPrefetchTarget(
                lane = lane,
                source = lead,
                anilistId = anilistId,
                episode = episode,
            ),
            seekMs = seek,
        )
    }
}
