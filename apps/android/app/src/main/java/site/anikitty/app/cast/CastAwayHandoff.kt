// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.data.servers.requestedAudioLanguage
import site.anikitty.app.ui.player.mergeSubtitleTracks
import site.anikitty.app.ui.player.nextHealthySource
import site.anikitty.app.ui.player.playbackHost

/**
 * Browse-away Cast SoftReplace integrity — caption track, Quality ceiling, and
 * Sub/Dub preference must survive [castAwayQueueNext] and mid-queue CDN death
 * without reopening theater.
 */
internal data class CastAwayHandoffPrefs(
    /** Watch-mode Sub/Dub ("sub" / "dub"). */
    val audio: String,
    /** Picture height ceiling in px; null/≤0 = Auto. */
    val maxVideoHeight: Int?,
    val captionsOn: Boolean,
    val captionLanguage: String?,
    val captionLabel: String?,
)

/**
 * Process-wide handoff prefs + live playlist cursor for browse-away SoftReplace.
 * Theater seeds this before leave; queue-next / mid-CDN failover consume it.
 */
internal object CastAwayHandoff {
    @Volatile var prefs: CastAwayHandoffPrefs? = null
        private set

    /** Sources for the episode currently (or about to be) on the TV. */
    @Volatile var playlist: List<PlayableSource> = emptyList()
        private set

    @Volatile var sourceIndex: Int = 0
        private set

    @Volatile var deadHosts: Set<String> = emptySet()
        private set

    /** True while a SoftReplace failover walk owns the session. */
    @Volatile var failoverBusy: Boolean = false
        private set

    fun remember(prefs: CastAwayHandoffPrefs) {
        this.prefs = prefs
    }

    fun bindPlaylist(sources: List<PlayableSource>, playingIndex: Int = 0) {
        playlist = sources
        sourceIndex = playingIndex.coerceIn(0, (sources.size - 1).coerceAtLeast(0))
        deadHosts = emptySet()
        failoverBusy = false
    }

    fun markDead(host: String?) {
        val h = host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return
        deadHosts = deadHosts + h
    }

    fun advanceTo(index: Int) {
        if (index in playlist.indices) sourceIndex = index
    }

    fun beginFailover() {
        failoverBusy = true
    }

    fun endFailover() {
        failoverBusy = false
    }

    fun clear() {
        prefs = null
        playlist = emptyList()
        sourceIndex = 0
        deadHosts = emptySet()
        failoverBusy = false
        CastAwayStandbyKeeper.clear()
    }
}

/**
 * Capture integrity prefs from the live Cast helper + watch-mode audio.
 * [playingHeight] wins when the TV already locked a Quality ceiling.
 */
internal fun castAwayCapturePrefs(
    audio: String,
    playingHeight: Int?,
    heldHeight: Int?,
    captionsOn: Boolean,
    captionLanguage: String?,
    captionLabel: String?,
): CastAwayHandoffPrefs {
    val ceiling = castAwayResolveCeiling(heldHeight, playingHeight)
    val mode = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
    return CastAwayHandoffPrefs(
        audio = mode,
        maxVideoHeight = ceiling,
        captionsOn = captionsOn,
        captionLanguage = captionLanguage?.trim()?.takeIf { it.isNotEmpty() },
        captionLabel = captionLabel?.trim()?.takeIf { it.isNotEmpty() },
    )
}

/** Prefer the TV's locked height; fall back to a held theater ceiling. */
internal fun castAwayResolveCeiling(heldHeight: Int?, playingHeight: Int?): Int? {
    val live = playingHeight?.takeIf { it > 0 }
    if (live != null) return live
    return heldHeight?.takeIf { it > 0 }
}

/**
 * Bake Sub/Dub language + library captions into the SoftReplace payload so the
 * receiver never opens caption-dark or on the wrong audio rendition.
 */
internal fun castAwayPrepareSource(
    source: PlayableSource,
    audio: String,
    libraryCaptions: List<SubtitleTrack>,
): PlayableSource {
    val lang = source.audioLanguage?.takeIf { it.isNotBlank() }
        ?: requestedAudioLanguage(audio)
    val captions = mergeSubtitleTracks(source.subtitles, libraryCaptions)
    return source.copy(audioLanguage = lang, subtitles = captions)
}

/**
 * SoftReplace walk order: prefer a warmed standby host first, then Race-score
 * the remaining healthy mirrors. [playingIndex] is skipped (already failed).
 */
internal fun castAwayFailoverIndices(
    sources: List<PlayableSource>,
    playingIndex: Int,
    deadHosts: Set<String>,
    standbyHost: String?,
    scoreOf: (String) -> Int = { 0 },
): List<Int> {
    if (sources.isEmpty()) return emptyList()
    val urls = sources.map { it.url }
    val standby = standbyHost?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val first = if (standby != null) {
        sources.indices.firstOrNull { index ->
            if (index == playingIndex) return@firstOrNull false
            val host = playableHost(sources[index].url).ifBlank {
                playbackHost(sources[index].url)
            }
            host == standby && host !in deadHosts
        }
    } else {
        null
    }
    val rest = mutableListOf<Int>()
    var from = playingIndex
    val blocked = deadHosts.toMutableSet()
    // Seed the dead set with the failed row so nextHealthySource skips it.
    urls.getOrNull(playingIndex)?.let { url ->
        val host = playbackHost(url)
        if (host.isNotEmpty()) blocked += host
    }
    while (true) {
        val next = nextHealthySource(urls, from, blocked, scoreOf) ?: break
        if (first == null || next != first) rest += next
        val host = playbackHost(urls[next])
        if (host.isNotEmpty()) blocked += host
        from = next
    }
    return if (first != null) listOf(first) + rest else rest
}

/** Queue-next entry order: Race-score first, then remaining healthy rows. */
internal fun castAwayQueueLoadOrder(
    sources: List<PlayableSource>,
    deadHosts: Set<String> = emptySet(),
    scoreOf: (String) -> Int = { 0 },
): List<Int> {
    if (sources.isEmpty()) return emptyList()
    val urls = sources.map { it.url }
    val order = mutableListOf<Int>()
    var from = -1
    val blocked = deadHosts.toMutableSet()
    while (true) {
        val next = if (from < 0) {
            sources.indices
                .filter { playbackHost(urls[it]).let { h -> h.isEmpty() || h !in blocked } }
                .minWithOrNull(
                    compareByDescending<Int> { scoreOf(playbackHost(urls[it])) }
                        .thenBy { it },
                )
        } else {
            nextHealthySource(urls, from, blocked, scoreOf)
        } ?: break
        order += next
        val host = playbackHost(urls[next])
        if (host.isNotEmpty()) blocked += host
        from = next
    }
    return order
}

/** True when browse-away may SoftReplace without reopening theater. */
internal fun castAwayMaySoftReplace(
    helperCasting: Boolean,
    loadInFlight: Boolean,
    hasScreen: Boolean,
): Boolean = !hasScreen && (helperCasting || loadInFlight)

/**
 * SoftReplace lead sits in LANE_STANDBY or LANE_SHADOW — first half of the
 * zero-reprepare gate (CastRelay warm body is the other half).
 */
internal fun castAwayLaneHoldsUrl(
    url: String,
    peekedStandby: List<PlayableSource>?,
    peekedShadow: List<PlayableSource>?,
): Boolean {
    val want = url.trim()
    if (want.isEmpty()) return false
    if (peekedStandby?.any { castWarmMatches(it.url, want) } == true) return true
    if (peekedShadow?.any { castWarmMatches(it.url, want) } == true) return true
    return false
}

/**
 * SoftReplace zero-reprepare — LANE_STANDBY/SHADOW holds the URL AND CastRelay
 * warm body is confirmed. Prepare must reuse that body with no CDN master trip.
 */
internal fun castAwaySoftReplacePrepareHit(
    laneHolds: Boolean,
    warmBodyConfirmed: Boolean,
): Boolean = laneHolds && warmBodyConfirmed

/**
 * SoftReplace critical path may skip [CastSessionHelper.prefetchForCastSwitch]
 * when prepare will already hit the warm CastRelay body.
 */
internal fun castAwaySoftReplaceSkipPrefetch(prepareHit: Boolean): Boolean = prepareHit

/**
 * Prefer a CastRelay-confirmed-hot standby/shadow lead host for SoftReplace
 * walk order. Falls back to null so callers can use a lane-only host.
 */
internal fun castAwaySoftReplaceHotHost(
    peekedStandby: List<PlayableSource>?,
    peekedShadow: List<PlayableSource>?,
    warmUrls: Set<String>,
): String? {
    fun hot(sources: List<PlayableSource>?): String? {
        val lead = sources?.firstOrNull() ?: return null
        val url = lead.url.trim()
        if (url.isEmpty()) return null
        if (warmUrls.none { castWarmMatches(it, url) }) return null
        return playableHost(url).ifBlank { playbackHost(url) }.takeIf { it.isNotEmpty() }
    }
    return hot(peekedStandby) ?: hot(peekedShadow)
}

/**
 * SoftReplace must reach [CAST_PLAYER_STATE_PLAYING] (not merely BUFFERING
 * settle) within this window — otherwise the CDN is hanging and standby
 * SoftReplace must fire before the TV freezes caption-dark.
 */
internal const val CAST_SOFT_REPLACE_TTFB_MS = 8_000L

/**
 * Mid-cast browse-away BUFFERING with a frozen playhead before SoftReplace.
 * Matches cold Cast stall budget so theater and Cast-away agree.
 */
internal const val CAST_AWAY_BUFFER_STALL_MS = 6_000L

/** Mirror [com.google.android.gms.cast.MediaStatus] ints for pure unit tests. */
internal const val CAST_PLAYER_STATE_IDLE = 1
internal const val CAST_PLAYER_STATE_PLAYING = 2
internal const val CAST_PLAYER_STATE_PAUSED = 3
internal const val CAST_PLAYER_STATE_BUFFERING = 4
internal const val CAST_IDLE_REASON_ERROR = 4

/** Idle + ERROR MediaStatus — settled CDN death on the receiver. */
internal fun castAwayMediaStatusIsError(playerState: Int, idleReason: Int): Boolean =
    playerState == CAST_PLAYER_STATE_IDLE && idleReason == CAST_IDLE_REASON_ERROR

/**
 * SoftReplace TTFB: media committed but PLAYING never arrived before [budgetMs].
 * BUFFERING-only settle is not enough — first picture frame must land.
 */
internal fun castSoftReplaceTtfbTimedOut(
    sawPlaying: Boolean,
    elapsedMs: Long,
    budgetMs: Long = CAST_SOFT_REPLACE_TTFB_MS,
): Boolean = !sawPlaying && elapsedMs >= budgetMs

/**
 * Browse-away mid-cast stall: receiver stuck buffering with a frozen playhead
 * past the cold stall budget — SoftReplace standby under CastAwayHandoff.
 */
internal fun castAwayBufferStallTimedOut(
    buffering: Boolean,
    positionFrozen: Boolean,
    stallAgeMs: Long,
    loadInFlight: Boolean,
    failoverBusy: Boolean,
    budgetMs: Long = CAST_AWAY_BUFFER_STALL_MS,
): Boolean {
    if (loadInFlight || failoverBusy) return false
    if (!buffering || !positionFrozen) return false
    return stallAgeMs >= budgetMs
}
