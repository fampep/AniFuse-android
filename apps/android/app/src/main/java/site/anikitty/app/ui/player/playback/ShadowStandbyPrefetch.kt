// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import site.anikitty.app.data.servers.PlayableSource
import java.util.concurrent.atomic.AtomicReference

/** Tight buffer — warm a few seconds without starving the live ABR ladder. */
internal const val SHADOW_PREFETCH_MIN_BUFFER_MS = 2_400
internal const val SHADOW_PREFETCH_MAX_BUFFER_MS = 10_000
internal const val SHADOW_PREFETCH_FOR_PLAYBACK_MS = 700
internal const val SHADOW_PREFETCH_AFTER_REBUFFER_MS = 1_200
internal const val SHADOW_PREFETCH_BACK_BUFFER_MS = 4_000

/** Buffered duration that counts as "hot" for glass / failover hints. */
internal const val SHADOW_PREFETCH_READY_MS = 1_600L

/** Cap shadow ABR so it does not race the primary for 1080p/4K rungs. */
internal const val SHADOW_PREFETCH_MAX_HEIGHT = 720

/** Reseek standby when playhead approaches the end of the shadow window. */
internal const val SHADOW_PREFETCH_RESEEK_MARGIN_MS = 3_200L

/** How far behind playhead the standby opens so a swap lands inside buffer. */
internal const val SHADOW_PREFETCH_STANDBY_LEAD_MS = 2_400L

internal enum class ShadowPrefetchLane {
    /** Do not open (or tear down) the muted ExoPlayer. */
    Hold,
    /** Alternate resolver CDN for the episode on screen. */
    StandbyCdn,
    /** Next episode master already raced into PlayableWarmCache. */
    NextEpisode,
}

internal data class ShadowPrefetchTarget(
    val lane: ShadowPrefetchLane,
    val source: PlayableSource,
    val anilistId: Int,
    val episode: Int,
)

/**
 * Pure policy — Cast theater owns playlist warm; phone shadow must not
 * double-pull while the TV screen is attached. Browse-away SoftReplace keeps
 * a muted standby arm ([browseAwayCasting]) so failover disk is hot after
 * leave. Metered skips next-ep (data) but still arms standby CDN.
 */
internal fun shadowPrefetchLane(
    casting: Boolean,
    network: AbrNetworkClass,
    standbyReady: Boolean,
    standbyUrl: String?,
    nextUrl: String?,
    nearCredits: Boolean,
    browseAwayCasting: Boolean = false,
): ShadowPrefetchLane {
    // Theater attached — CastRelay + PlayerScreen own warm; hold phone shadow.
    if (casting && !browseAwayCasting) return ShadowPrefetchLane.Hold
    if (standbyReady && !standbyUrl.isNullOrBlank()) return ShadowPrefetchLane.StandbyCdn
    if (network == AbrNetworkClass.Metered || network == AbrNetworkClass.Offline) {
        return ShadowPrefetchLane.Hold
    }
    if (nearCredits && !nextUrl.isNullOrBlank()) return ShadowPrefetchLane.NextEpisode
    return ShadowPrefetchLane.Hold
}

internal fun shadowPrefetchSeekMs(lane: ShadowPrefetchLane, playheadMs: Long): Long =
    when (lane) {
        ShadowPrefetchLane.StandbyCdn ->
            (playheadMs - SHADOW_PREFETCH_STANDBY_LEAD_MS).coerceAtLeast(0L)
        ShadowPrefetchLane.NextEpisode,
        ShadowPrefetchLane.Hold,
        -> 0L
    }

internal fun shadowPrefetchNeedsReseek(
    lane: ShadowPrefetchLane,
    playheadMs: Long,
    shadowPositionMs: Long,
    shadowBufferedMs: Long,
    marginMs: Long = SHADOW_PREFETCH_RESEEK_MARGIN_MS,
): Boolean {
    if (lane != ShadowPrefetchLane.StandbyCdn) return false
    if (shadowBufferedMs < 0L) return false
    val coveredUntil = shadowPositionMs.coerceAtLeast(0L) + shadowBufferedMs.coerceAtLeast(0L)
    return playheadMs + marginMs.coerceAtLeast(0L) >= coveredUntil
}

internal fun shadowPrefetchLoadControlMs(): AbrLoadControlMs =
    AbrLoadControlMs(
        minBufferMs = SHADOW_PREFETCH_MIN_BUFFER_MS,
        maxBufferMs = SHADOW_PREFETCH_MAX_BUFFER_MS,
        bufferForPlaybackMs = SHADOW_PREFETCH_FOR_PLAYBACK_MS,
        bufferForPlaybackAfterRebufferMs = SHADOW_PREFETCH_AFTER_REBUFFER_MS,
        backBufferMs = SHADOW_PREFETCH_BACK_BUFFER_MS,
    ).also { requireAbrLoadControlValid(it) }

internal fun shadowPrefetchMediaId(anilistId: Int, episode: Int, lane: ShadowPrefetchLane): String =
    "shadow:$anilistId:$episode:${lane.name.lowercase()}"

internal fun shadowPrefetchUrlsMatch(a: String?, b: String?): Boolean {
    val left = a?.trim().orEmpty()
    val right = b?.trim().orEmpty()
    if (left.isEmpty() || right.isEmpty()) return false
    return left == right
}

internal fun shadowPrefetchIsHot(bufferedDurationMs: Long, readyMs: Long = SHADOW_PREFETCH_READY_MS): Boolean =
    bufferedDurationMs >= readyMs.coerceAtLeast(0L)

/**
 * ExoPlayer throws IllegalStateException ("Player is accessed on the wrong
 * thread") when touched off its application looper. The muted prefetcher is
 * also armed from the browse-away Cast warm executor, so every player call
 * must hop to main; off-main reads get the last value main observed.
 */
internal enum class ShadowPrefetchThread { RunHere, PostToMain }

internal fun shadowPrefetchThreadRoute(onMainThread: Boolean): ShadowPrefetchThread =
    if (onMainThread) ShadowPrefetchThread.RunHere else ShadowPrefetchThread.PostToMain

/** Glass STANDBY chip — append BUF once the muted player has a hot window. */
internal fun glassShadowStandbyPrefetchLabel(latencyMs: Long?, prefetchHot: Boolean): String {
    val base = glassShadowStandbyLabel(latencyMs)
    return if (prefetchHot) "$base · BUF" else base
}

/**
 * Muted secondary ExoPlayer that warms the standby CDN / next-episode master
 * into [ShadowStandbyCache]. The live player reads the same cache, so
 * [swapToShadow] and next-ep open skip a cold CDN trip.
 *
 * Owns its own [PlaybackPipeline] so Referer / Gotaku / Flix / Nexus for the
 * shadow URL never clobber the live apply.
 */
@UnstableApi
internal class ShadowStandbyPrefetcher(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val pipeline = PlaybackPipeline(ownsVault = false)
    private val loadTargets = java.util.concurrent.atomic.AtomicReference(shadowPrefetchLoadControlMs())
    private val loadControl = LiveAbrLoadControl(loadTargets)
    private val trackSelector = DefaultTrackSelector(appContext).apply {
        parameters = buildUponParameters()
            .setMaxVideoSize(Int.MAX_VALUE, SHADOW_PREFETCH_MAX_HEIGHT)
            .setForceHighestSupportedBitrate(false)
            .build()
    }
    // Pin the application looper to main: this class may be built on the
    // browse-away Cast warm executor, which has no Looper of its own.
    private val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setLooper(Looper.getMainLooper())
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                shadowStandbyCacheDataSourceFactory(appContext, pipeline.strip),
            ).setLoadErrorHandlingPolicy(FastFailLoadPolicy()),
        )
        .setLoadControl(loadControl)
        .setTrackSelector(trackSelector)
        .setHandleAudioBecomingNoisy(false)
        .setWakeMode(C.WAKE_MODE_NONE)
        .build()

    private val armed = AtomicReference<ShadowPrefetchTarget?>(null)
    private val hot = AtomicReference(false)
    @Volatile private var released = false
    @Volatile private var lastPositionMs = 0L
    @Volatile private var lastBufferedMs = 0L

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            refreshHot()
        }

        override fun onIsLoadingChanged(isLoading: Boolean) {
            refreshHot()
        }

        override fun onPlayerError(error: PlaybackException) {
            hot.set(false)
            // Keep the target armed — a transient 5xx must not wipe the lane;
            // PlayerScreen will re-warm on the next tick if still needed.
            runCatching { player.stop() }
        }
    }

    init {
        runOnMain {
            if (released) return@runOnMain
            player.volume = 0f
            player.playWhenReady = false
            player.addListener(listener)
        }
    }

    fun currentUrl(): String? = armed.get()?.source?.url

    fun currentLane(): ShadowPrefetchLane = armed.get()?.lane ?: ShadowPrefetchLane.Hold

    fun isHot(): Boolean = hot.get()

    fun bufferedDurationMs(): Long {
        if (released) return 0L
        if (!onMain()) return lastBufferedMs
        return runCatching {
            val pos = player.currentPosition.coerceAtLeast(0L)
            val buffered = player.bufferedPosition.coerceAtLeast(0L)
            lastPositionMs = pos
            (buffered - pos).coerceAtLeast(0L).also { lastBufferedMs = it }
        }.getOrDefault(0L)
    }

    fun positionMs(): Long {
        if (released) return 0L
        if (!onMain()) return lastPositionMs
        return runCatching {
            player.currentPosition.coerceAtLeast(0L).also { lastPositionMs = it }
        }.getOrDefault(0L)
    }

    /**
     * Arm (or re-arm) the muted player. Same URL + lane is a no-op unless
     * [force] — used after a reseek policy trip.
     */
    fun warm(target: ShadowPrefetchTarget, seekMs: Long, force: Boolean = false) {
        if (released) return
        if (target.lane == ShadowPrefetchLane.Hold) {
            clear()
            return
        }
        val url = target.source.url.trim()
        if (url.isEmpty()) {
            clear()
            return
        }
        runOnMain {
            if (released) return@runOnMain
            val prev = armed.get()
            if (
                !force &&
                prev != null &&
                prev.lane == target.lane &&
                shadowPrefetchUrlsMatch(prev.source.url, url) &&
                player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED
            ) {
                refreshHot()
                return@runOnMain
            }
            pipeline.apply(target.source)
            armed.set(target)
            hot.set(false)
            val builder = MediaItem.Builder()
                .setUri(url)
                .setMediaId(
                    shadowPrefetchMediaId(target.anilistId, target.episode, target.lane),
                )
            if (
                target.source.hls ||
                url.contains(".m3u8", ignoreCase = true) ||
                target.source.gotakuObf != null
            ) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            val start = seekMs.coerceAtLeast(0L)
            player.setMediaItem(builder.build(), start)
            player.prepare()
            player.playWhenReady = false
            player.volume = 0f
        }
    }

    fun reseek(seekMs: Long) {
        if (released) return
        val target = armed.get() ?: return
        if (target.lane != ShadowPrefetchLane.StandbyCdn) return
        runOnMain {
            if (released) return@runOnMain
            val start = seekMs.coerceAtLeast(0L)
            player.seekTo(start)
            player.prepare()
            player.playWhenReady = false
            hot.set(false)
        }
    }

    fun clear() {
        if (released) return
        runOnMain {
            if (released) return@runOnMain
            armed.set(null)
            hot.set(false)
            runCatching {
                player.stop()
                player.clearMediaItems()
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        hot.set(false)
        armed.set(null)
        runOnMain {
            runCatching {
                player.removeListener(listener)
                player.release()
            }
        }
    }

    private fun refreshHot() {
        if (released) {
            hot.set(false)
            return
        }
        if (!onMain()) {
            runOnMain { refreshHot() }
            return
        }
        val buffered = bufferedDurationMs()
        val state = runCatching { player.playbackState }.getOrDefault(Player.STATE_IDLE)
        val ready = state == Player.STATE_READY || state == Player.STATE_BUFFERING
        hot.set(ready && shadowPrefetchIsHot(buffered))
    }

    private fun onMain(): Boolean = Looper.myLooper() == Looper.getMainLooper()

    private fun runOnMain(block: () -> Unit) {
        when (shadowPrefetchThreadRoute(onMain())) {
            ShadowPrefetchThread.RunHere -> block()
            ShadowPrefetchThread.PostToMain -> main.post(block)
        }
    }
}
