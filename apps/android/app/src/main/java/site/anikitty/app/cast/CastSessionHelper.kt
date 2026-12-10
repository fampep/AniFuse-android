// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.HlsVideoSegmentFormat
import com.google.android.gms.cast.MediaError
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.TextTrackStyle
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import site.anikitty.app.data.download.CastDownloadYieldOwner
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.playableHost
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Plays through a phone-side relay so the Chromecast receives a clean stream.
 * Returns null when Play Services / Cast is unavailable.
 */
@OptIn(UnstableApi::class)
class CastSessionHelper private constructor(
    private val appContext: Context,
    private val castContext: CastContext,
    val castPlayer: CastPlayer,
    private val relay: CastRelay,
    private val multicast: WifiManager.MulticastLock?,
    private val captionsEnabled: AtomicBoolean,
    private val captionLanguage: java.util.concurrent.atomic.AtomicReference<String?>,
    private val captionLabel: java.util.concurrent.atomic.AtomicReference<String?>,
) {
    var casting: Boolean = false
        private set

    private val main = Handler(Looper.getMainLooper())
    private var transportSettleRunnable: Runnable? = null
    /**
     * Serializes CastPlayer seek / playWhenReady / playback speed / media-queue
     * mutations, session volume+mute, and caption track+style so rapid
     * transport taps, volume gestures, and mid-cast quality·source·caption
     * SoftReplace cannot overlap Cast SDK PendingResults (ExoPlayer #5053).
     */
    private val transportGate: CastPendingResultGate
    private val generation = AtomicInteger(0)

    init {
        transportGate = CastPendingResultGate(
            executeSeek = { ms ->
                runCatching { castPlayer.seekTo(ms) }
                    .onFailure { Log.w(TAG, "Cast gated seek failed", it) }
            },
            executePlayWhenReady = { ready ->
                runCatching { castPlayer.playWhenReady = ready }
                    .onFailure { Log.w(TAG, "Cast gated playWhenReady failed", it) }
            },
            executePlaybackSpeed = { speed ->
                runCatching {
                    castPlayer.playbackParameters = PlaybackParameters(speed)
                }.onFailure { Log.w(TAG, "Cast gated playback speed failed", it) }
            },
            executeVolume = { level ->
                applyHeldDeviceVolume(level)
            },
            executeMute = { muted ->
                applyHeldSessionMute(muted)
            },
            executeCaptionTracks = {
                applyHeldCaptionTracks()
            },
            executeCaptionStyle = {
                applyHeldCaptionStyle()
            },
            armSettleTimer = { token, delayMs ->
                val next = Runnable { transportGate.markSettled(token) }
                transportSettleRunnable?.let { main.removeCallbacks(it) }
                transportSettleRunnable = next
                main.postDelayed(next, delayMs)
            },
            cancelSettleTimer = {
                transportSettleRunnable?.let { main.removeCallbacks(it) }
                transportSettleRunnable = null
            },
        )
    }
    /** Applied again inside each Cast load, before playback starts. */
    @Volatile var heldVolume: Float = 1f
    /** Last TV speaker level, 0–1. Separate from the muted stream flag. */
    @Volatile var heldDeviceVolume: Float = 1f
    /** Ignore a stale session read while a swipe is still landing. */
    private var lastDeviceVolumeWriteMs: Long = 0L
    /** Captions preference mirrored onto the remote [MediaTrack] after load. */
    var heldSubtitlesOn: Boolean
        get() = captionsEnabled.get()
        set(value) { captionsEnabled.set(value) }
    var heldSubtitleLanguage: String?
        get() = captionLanguage.get()
        set(value) { captionLanguage.set(value) }
    var heldSubtitleLabel: String?
        get() = captionLabel.get()
        set(value) { captionLabel.set(value) }

    /** Last caption studio look pushed (or held) for the Default Media Receiver. */
    @Volatile private var heldTextTrackStyle: TextTrackStyle? = null

    private val closed = AtomicBoolean(false)
    private val loadSettled = AtomicBoolean(false)
    private val endedNotified = AtomicBoolean(false)
    private val activeLoadTicket = AtomicInteger(0)
    private val screens = AtomicInteger(0)
    private var statusCallback: RemoteMediaClient.Callback? = null
    private val playbackEndedListener = CastListenerSlot<() -> Unit>()
    /** Mid-cast CDN death after settle — browse-away SoftReplace without theater. */
    private val playbackFailedListener = CastListenerSlot<(String) -> Unit>()
    private val availabilityListener = CastListenerSlot<SessionAvailabilityListener>()
    private val loadHooks = CastListenerSlot<CastLoadHooks>()
    private var sessionWatchInstalled = false
    private val failNotified = AtomicBoolean(false)
    /** True once MediaStatus reaches PLAYING for the active SoftReplace ticket. */
    private val softReplaceSawPlaying = AtomicBoolean(false)
    /** Cancels SoftReplace TTFB watchdog when PLAYING lands or the ticket dies. */
    private var softReplaceTtfbRunnable: Runnable? = null

    /** Item the receiver was given, including a load that has not settled yet. */
    @Volatile internal var loadedItem: CastItemKey? = null
        private set

    /** Item the receiver is actually playing. A newer load does not replace this until it starts. */
    @Volatile internal var playingItem: CastItemKey? = null
        private set

    /** Ticket that last reached [settleReady]. Aborted follow-ups keep this. */
    private val settledTicket = AtomicInteger(0)

    /** Source last confirmed on the receiver — restore the relay after a keep. */
    @Volatile private var settledSource: PlayableSource? = null

    /** Ticket whose MediaItem was handed to CastPlayer — errors before this are uncommitted. */
    private val mediaCommittedTicket = AtomicInteger(0)

    /** Live phone playhead read when [start] finally commits media after a deferred wait. */
    @Volatile private var loadLivePosition: (() -> Long)? = null

    /** Cancels an in-flight keep-path relay restore when a newer load starts. */
    private val restoreEpoch = AtomicInteger(0)

    /**
     * URLs primed by [warmForCast] / [prefetchForCastSwitch] → heightKey.
     * Multi-slot so Race STANDBY and mid-cast Sources/Quality coexist —
     * matching [CastRelay] warm slots. Writes go through [warmKeysLock];
     * hits must also [CastRelay.touchWarm] so aged-out bodies refetch.
     */
    @Volatile private var warmKeys: Map<String, Int> = emptyMap()
    private val warmKeysLock = Any()

    /**
     * Last muted ShadowStandby buffer window streamed into CastRelay (or noted
     * from theater / browse-away prefetch). SoftReplace path-drop retarget and
     * exact-hit warmLeadSegments refresh fall back here when the live keeper
     * prefetcher is cleared.
     */
    @Volatile private var rememberedShadowSpanMs: Long = 0L
    @Volatile private var rememberedShadowPlayheadMs: Long = 0L
    /** Rate-limit SoftReplace settle [maybeRollForwardSettledWarm] status ticks. */
    @Volatile private var lastRollForwardElapsedMs: Long = -1L

    /** True after any successful upstream playlist cache for this cast session. */
    @Volatile var upstreamWarmed: Boolean = false
        private set

    /**
     * Invalidates in-flight [CastRelay.prepare] without waiting on [prepareGate].
     * Bumped by load / stop / release; a stale claim must [CastRelay.stop] again
     * because prepare can reopen the socket after a concurrent stop.
     */
    private val prepareEpoch = AtomicInteger(0)

    /**
     * Serializes [CastRelay.publish]/[CastRelay.stop] with restore publish checks.
     * Never hold across [CastRelay.prepare] — that does network I/O and would freeze
     * main-thread [stopCasting]/[release].
     */
    private val relayLock = Any()

    /** Background-only: one prepare at a time. [stopCasting] must not wait on this. */
    private val prepareGate = Any()

    private val ticketItem = AtomicReference<Pair<Int, CastItemKey>?>(null)
    private val ticketSource = AtomicReference<Pair<Int, PlayableSource>?>(null)
    private var screenProgress: CastProgressTarget? = null

    /** History target that outlives the player screen. */
    @Volatile internal var progressTarget: CastProgressTarget? = null
        private set

    /** Last episode already sent to AniList from the cast service. */
    @Volatile internal var reportedThrough: Int = -1

    /** Set by [CastPlaybackService]. Session end reaches this even after the player detaches. */
    @Volatile internal var serviceWatch: CastServiceWatch? = null

    val isClosed: Boolean get() = closed.get()

    fun hasScreen(): Boolean = screens.get() > 0

    fun attachScreen() {
        screens.incrementAndGet()
    }

    fun detachScreen() {
        val left = screens.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
        // The item already finished while this screen was open. Leaving now
        // has to stop the relay; the finish callback skipped that on purpose.
        if (castShouldStopWhenScreenDetaches(left, endedNotified.get(), isLoadInFlight())) {
            stopCasting()
        }
    }

    internal fun noteProgress(target: CastProgressTarget?) {
        screenProgress = target
        commitProgress()
    }

    /** Keep the saved row on the item the TV is playing, not the episode merely open on screen. */
    private fun commitProgress() {
        val committed = commitCastProgress(
            screen = screenProgress,
            playing = playingItem,
            current = progressTarget,
            reportedThrough = reportedThrough,
        )
        progressTarget = committed.target
        reportedThrough = committed.reportedThrough
    }

    private fun clearProgress() {
        progressTarget = null
        reportedThrough = -1
    }

    fun receiverPositionMs(): Long = runCatching {
        castPlayer.currentPosition.coerceAtLeast(0L)
    }.getOrDefault(0L)

    fun receiverDurationMs(): Long = runCatching {
        castPlayer.duration.takeIf { it > 0L } ?: 0L
    }.getOrDefault(0L)

    /**
     * Seek the receiver through the single-flight PendingResult gate.
     * Prefer this over [castPlayer].seekTo when transport UI drives Chromecast.
     */
    fun seekTo(positionMs: Long) {
        if (closed.get()) return
        transportGate.seekTo(positionMs)
    }

    /**
     * Play/pause the receiver through the single-flight PendingResult gate.
     * Prefer this over [castPlayer].playWhenReady / play() / pause().
     */
    fun setPlayWhenReady(playWhenReady: Boolean) {
        if (closed.get()) return
        transportGate.setPlayWhenReady(playWhenReady)
    }

    /**
     * Playback rate on the receiver through the single-flight PendingResult gate.
     * Prefer this over [castPlayer].playbackParameters when speed UI drives Chromecast.
     */
    fun setPlaybackParameters(parameters: PlaybackParameters) {
        if (closed.get()) return
        transportGate.setPlaybackSpeed(parameters.speed)
    }

    fun setPlaybackSpeed(speed: Float) {
        if (closed.get()) return
        transportGate.setPlaybackSpeed(speed)
    }

    fun play() = setPlayWhenReady(true)

    fun pause() = setPlayWhenReady(false)

    /** Route a Player seek through the gate when [player] is this session's CastPlayer. */
    fun seekIfCastPlayer(player: Player?, positionMs: Long): Boolean {
        if (player == null || player !== castPlayer) return false
        seekTo(positionMs)
        return true
    }

    /** Route playWhenReady through the gate when [player] is this session's CastPlayer. */
    fun setPlayWhenReadyIfCastPlayer(player: Player?, playWhenReady: Boolean): Boolean {
        if (player == null || player !== castPlayer) return false
        setPlayWhenReady(playWhenReady)
        return true
    }

    /** Route playback rate through the gate when [player] is this session's CastPlayer. */
    fun setPlaybackParametersIfCastPlayer(
        player: Player?,
        parameters: PlaybackParameters,
    ): Boolean {
        if (player == null || player !== castPlayer) return false
        setPlaybackParameters(parameters)
        return true
    }

    internal fun replaceLoadHooks(onReady: () -> Unit, onError: (String) -> Unit): CastLoadHooks {
        val hooks = CastLoadHooks(onReady, onError)
        loadHooks.set(hooks)
        return hooks
    }

    internal fun clearLoadHooks(hooks: CastLoadHooks) {
        loadHooks.clear(hooks)
    }

    /**
     * Session end and shade-stop have to land here. The player clears its own
     * listener when it leaves, and that must not orphan the relay.
     */
    fun ensureSessionWatch() {
        if (sessionWatchInstalled) return
        sessionWatchInstalled = true
        castContext.sessionManager.addSessionManagerListener(
            object : SessionManagerListener<CastSession> {
                override fun onSessionEnded(session: CastSession, error: Int) = onReceiverGone()
                override fun onSessionEnding(session: CastSession) = onReceiverGone()
                override fun onSessionResumeFailed(session: CastSession, error: Int) = onReceiverGone()
                override fun onSessionStartFailed(session: CastSession, error: Int) = onReceiverGone()
                override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = Unit
                override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
                override fun onSessionStarted(session: CastSession, sessionId: String) = Unit
                override fun onSessionStarting(session: CastSession) = Unit
                override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
            },
            CastSession::class.java,
        )
    }

    private fun onReceiverGone() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { onReceiverGone() }
            return
        }
        if (!casting && !isLoadInFlight()) return
        stopCasting()
        serviceWatch?.onSessionEnded()
    }

    /** True from the moment a load is requested until that load settles or a newer one replaces it. */
    fun isLoadInFlight(): Boolean = activeLoadTicket.get() != 0

    /**
     * Network upgrade during AbrFailover hold — refresh the served HLS master
     * and item keys without prepare() / a new Cast queue item.
     */
    internal fun reclampRelayCeiling(maxVideoHeight: Int?) {
        if (!casting || isLoadInFlight()) return
        val previousKey = loadedItem?.height ?: playingItem?.height
        val nextKey = castHeightKey(maxVideoHeight)
        relay.republishCeiling(maxVideoHeight)
        if (previousKey != null && previousKey != nextKey) {
            relay.reclampWarmSlots(previousKey, nextKey)
            synchronized(warmKeysLock) {
                warmKeys = castWarmKeysRetag(warmKeys, previousKey, nextKey)
            }
        }
        playingItem?.let { playingItem = it.copy(height = nextKey) }
        loadedItem?.let { loadedItem = it.copy(height = nextKey) }
    }

    /** Helper warm-key count — sibling Sources fill free [CAST_WARM_SLOT_CAP] slots. */
    fun warmKeyCount(): Int = synchronized(warmKeysLock) { warmKeys.size }

    /** URLs currently keyed in the warm map (relay body may still be absent). */
    fun warmUrls(): Set<String> = synchronized(warmKeysLock) { warmKeys.keys.toSet() }

    /**
     * SoftReplace / mid-cast prepare-hit probe — helper keys AND CastRelay warm
     * body still present (MRU-touch). False when keys outlived the relay slot.
     * Path-ceiling drops retag a higher-headroom warm under [maxVideoHeight]
     * in place so SoftReplace zero-reprepare still fires.
     */
    fun isWarmHit(url: String, maxVideoHeight: Int? = null): Boolean {
        if (closed.get() || url.isBlank()) return false
        val heightKey = castWarmHeightKey(maxVideoHeight)
        return confirmWarmHit(url, heightKey, maxVideoHeight)
    }

    /** True after [start] handed a MediaItem to CastPlayer for the active ticket. */
    fun hasMediaCommitted(): Boolean = mediaCommittedTicket.get() != 0

    /** Fires once per load when the receiver finishes the current item. */
    fun setPlaybackEndedListener(listener: (() -> Unit)?) {
        playbackEndedListener.set(listener)
    }

    /** Drops [listener] only while it is still the one the player installed. */
    fun clearPlaybackEndedListener(listener: () -> Unit) {
        playbackEndedListener.clear(listener)
    }

    /**
     * Fires once per settled item when the receiver hits a media error after
     * playback started. Browse-away SoftReplace owns this when theater has
     * detached; theater may also listen while [hasScreen].
     */
    fun setPlaybackFailedListener(listener: ((String) -> Unit)?) {
        playbackFailedListener.set(listener)
    }

    fun clearPlaybackFailedListener(listener: (String) -> Unit) {
        playbackFailedListener.clear(listener)
    }

    fun setAvailabilityListener(listener: SessionAvailabilityListener?) {
        availabilityListener.set(listener)
        castPlayer.setSessionAvailabilityListener(listener)
    }

    /** Drops [listener] only while it is still the one the player installed. */
    fun clearAvailabilityListener(listener: SessionAvailabilityListener) {
        if (!availabilityListener.clear(listener)) return
        castPlayer.setSessionAvailabilityListener(null)
    }

    /** Friendly name of the connected receiver ("Living Room TV"), or null. Main thread. */
    fun receiverName(): String? = runCatching {
        castContext.sessionManager.currentCastSession?.castDevice?.friendlyName
    }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Route id of the connected receiver, or null. Main thread.
     * The reconnect offer matches a remembered device on this id first and
     * falls back to the friendly name.
     */
    fun receiverDeviceId(): String? = runCatching {
        castContext.sessionManager.currentCastSession?.castDevice?.deviceId
    }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    private fun readiness(): CastSessionReadiness = runCatching {
        val session = castContext.sessionManager.currentCastSession
        castSessionReadiness(
            connected = session?.isConnected == true,
            hasRemoteClient = session?.remoteMediaClient != null,
            playerSessionAvailable = castPlayer.isCastSessionAvailable,
        )
    }.getOrDefault(CastSessionReadiness.Down)

    /**
     * True only when the receiver media client exists. CastPlayer's session
     * flag and [com.google.android.gms.cast.framework.CastSession.isConnected]
     * can both be true before that client is ready to load.
     */
    fun isSessionAvailable(): Boolean = readiness() == CastSessionReadiness.Ready

    /** Session is up, or CastPlayer says so, but the receiver client is not ready yet. */
    fun isSessionConnecting(): Boolean = readiness() == CastSessionReadiness.Connecting

    /**
     * Move the Chromecast speaker volume by one nudge step. Returns the new
     * level, 0–1. Hardware keys use this path.
     */
    fun adjustDeviceVolume(delta: Float): Float {
        val current = readDeviceVolume()
        return setDeviceVolume(castVolumeAfterNudge(current, delta), unmuteIfRaising = delta > 0.012f)
    }

    /**
     * Absolute Chromecast speaker level for a continuous finger gesture.
     * [startLevel] is captured when the drag begins; [fingerDelta] is relative
     * to that start (not a per-frame nudge).
     */
    fun gestureDeviceVolume(startLevel: Float, fingerDelta: Float): Float =
        setDeviceVolume(
            castVolumeFromGesture(startLevel, fingerDelta),
            unmuteIfRaising = fingerDelta > 0.012f,
        )

    /** Current TV speaker level — session when fresh, else the last write we remember. */
    fun readDeviceVolume(): Float {
        val session = castContext.sessionManager.currentCastSession
        val now = android.os.SystemClock.uptimeMillis()
        val sessionLevel = session?.let { runCatching { it.volume.toFloat() }.getOrNull() }
        val snap = castDeviceVolumeSnapshot(
            sessionLevel = sessionLevel,
            heldLevel = heldDeviceVolume,
            nowMs = now,
            lastWriteMs = lastDeviceVolumeWriteMs,
        )
        heldDeviceVolume = castHeldAfterRead(heldDeviceVolume, snap)
        return snap.level
    }

    private fun setDeviceVolume(level: Float, unmuteIfRaising: Boolean): Float {
        val session = castContext.sessionManager.currentCastSession
        // Compare against the live session (or fresh hold), not a stale default hold.
        val previous = readDeviceVolume()
        val next = level.coerceIn(0f, 1f)
        heldDeviceVolume = next
        if (session != null && castVolumeNeedsWrite(previous, next)) {
            lastDeviceVolumeWriteMs = android.os.SystemClock.uptimeMillis()
            val unmute = unmuteIfRaising &&
                runCatching { session.isMute }.getOrDefault(false)
            // setVolume / setMute each stamp a PendingResult — coalesce through
            // the gate so finger / hardware gestures cannot race SoftReplace.
            enqueueVolumeRemote(
                applyVolume = true,
                level = next,
                applyMute = unmute,
                muted = false,
            )
            if (unmute) {
                heldVolume = 1f
                castPlayer.volume = heldVolume
            }
        }
        return next
    }

    /**
     * Mute the TV stream without changing the remembered speaker level.
     * Live sessions serialize [CastSession.setMute] through [transportGate].
     */
    fun setTvMuted(muted: Boolean) {
        heldVolume = if (muted) 0f else 1f
        castPlayer.volume = heldVolume
        if (closed.get()) return
        if (castContext.sessionManager.currentCastSession == null) return
        enqueueVolumeRemote(
            applyVolume = false,
            level = heldDeviceVolume,
            applyMute = true,
            muted = muted,
        )
    }

    /**
     * Enqueue session volume and/or mute through the PendingResult gate.
     * Phone chrome ([adjustDeviceVolume] / [gestureDeviceVolume] /
     * [setTvMuted]) share this path so [CastSession] never sees overlapping
     * volume / SoftReplace / caption flights.
     */
    fun runGatedVolumeUpdate(
        applyVolume: Boolean = false,
        level: Float = 0f,
        applyMute: Boolean = false,
        muted: Boolean = false,
    ) {
        enqueueVolumeRemote(
            applyVolume = applyVolume,
            level = level,
            applyMute = applyMute,
            muted = muted,
        )
    }

    private fun enqueueVolumeRemote(
        applyVolume: Boolean,
        level: Float,
        applyMute: Boolean,
        muted: Boolean,
    ) {
        if (closed.get()) return
        if (!applyVolume && !applyMute) return
        transportGate.requestVolumeUpdate(
            applyVolume = applyVolume,
            level = level,
            applyMute = applyMute,
            muted = muted,
        )
    }

    /**
     * Turn captions on/off on the Chromecast, or pick a language/label.
     * Safe to call before the first load — preference is held for the next one.
     * Live sessions enqueue track+style through [transportGate].
     */
    fun applySubtitles(
        enabled: Boolean,
        language: String? = null,
        label: String? = null,
    ) {
        heldSubtitlesOn = enabled
        heldSubtitleLanguage = language
        heldSubtitleLabel = label
        if (!casting) return
        enqueueCaptionRemote(selectTracks = true, applyStyle = true)
    }

    /**
     * Push phone caption studio look to the Chromecast. Safe before the first
     * load — the style is held and applied when playback settles. Live
     * sessions serialize [setTextTrackStyle] through [transportGate].
     */
    fun applyTextTrackStyle(style: TextTrackStyle) {
        heldTextTrackStyle = style
        if (!casting) return
        enqueueCaptionRemote(selectTracks = false, applyStyle = true)
    }

    /**
     * The library answered after the receiver was already playing. Add the
     * sidecar files without tearing down the phone relay.
     * False when this session cannot take a new media item yet.
     *
     * Queue mutation runs through [transportGate] so SoftReplace cannot race
     * gated seek / speed / pause (ExoPlayer #5053).
     */
    fun pushLibrarySubtitles(tracks: List<SubtitleTrack>, positionMs: Long): Boolean {
        if (!casting || tracks.isEmpty()) return false
        val current = castPlayer.currentMediaItem ?: return false
        val relayed = relay.attachSubtitles(tracks) ?: return false
        val item = current.buildUpon().setSubtitleConfigurations(subtitleConfigurations(relayed)).build()
        val seekMs = castLateCaptionSeekMs(positionMs)
        // Soft replace avoids a full idle→prepare blackout, but CastPlayer's
        // queue insert/remove drops the playhead — stamp it back via the gate.
        runGatedMediaMutation {
            val index = castPlayer.currentMediaItemIndex
            if (castCanReplaceMediaItem(castPlayer.playbackState, index, castPlayer.mediaItemCount)) {
                castPlayer.replaceMediaItem(index, item)
                seekTo(seekMs)
            } else {
                castPlayer.setMediaItem(item, seekMs)
                castPlayer.prepare()
            }
            castPlayer.volume = heldVolume
            setPlayWhenReady(true)
            // Nested: SoftReplace must not stamp setActiveMediaTracks while
            // replaceMediaItem's PendingResult is live — queue behind this flight.
            enqueueCaptionRemote(selectTracks = true, applyStyle = true)
        }
        // Track IDs often appear one status tick after replace; re-select then.
        main.post {
            if (!closed.get() && casting) {
                enqueueCaptionRemote(selectTracks = true, applyStyle = true)
            }
        }
        return true
    }

    /**
     * Run a CastPlayer media-queue mutation through the single-flight
     * PendingResult gate. Mid-cast quality / source / caption SoftReplace
     * must use this (or [pushLibrarySubtitles] / [load]) instead of calling
     * [castPlayer].replaceMediaItem / setMediaItem directly.
     */
    fun runGatedMediaMutation(mutation: () -> Unit) {
        if (closed.get()) return
        transportGate.runMediaMutation(mutation)
    }

    /**
     * Enqueue caption track select and/or text-track style through the
     * PendingResult gate. Phone chrome ([applySubtitles] /
     * [applyTextTrackStyle]) and SoftReplace share this path so
     * [RemoteMediaClient] never sees overlapping caption / media flights.
     */
    fun runGatedCaptionUpdate(
        selectTracks: Boolean = false,
        applyStyle: Boolean = false,
    ) {
        enqueueCaptionRemote(selectTracks = selectTracks, applyStyle = applyStyle)
    }

    private fun enqueueCaptionRemote(
        selectTracks: Boolean,
        applyStyle: Boolean,
    ) {
        if (closed.get()) return
        if (!selectTracks && !applyStyle) return
        transportGate.requestCaptionUpdate(
            selectTracks = selectTracks,
            applyStyle = applyStyle,
        )
    }

    /**
     * Bind transport + download the upstream HLS master while Cast is Connecting
     * so [load] → [CastRelay.prepare] reuses the Quality-capped playlist cache
     * instead of a second CDN round-trip. Serialized on [prepareGate] with
     * prepare/restore. Never rewrites factories for a different URL while a
     * settled episode is still on the TV.
     */
    fun warmForCast(source: PlayableSource, maxVideoHeight: Int? = null): Boolean {
        if (closed.get()) return false
        val heightKey = castWarmHeightKey(maxVideoHeight)
        // Keys + relay body — keys alone can outlive an aged-out warm slot.
        if (confirmWarmHit(source.url, heightKey, maxVideoHeight)) {
            // SoftReplace exact-hit: stream muted shadow span, not thin lead-only.
            refreshExactHitWarmLead(source, maxVideoHeight)
            return true
        }
        if (!castWarmMayBind(
                casting = casting,
                settledUrl = settledSource?.url,
                nextUrl = source.url,
                loadInFlight = activeLoadTicket.get() != 0,
            )
        ) {
            return false
        }
        var hitRefresh = false
        val ok = synchronized(prepareGate) {
            if (closed.get()) return@synchronized false
            if (!castWarmMayBind(
                    casting = casting,
                    settledUrl = settledSource?.url,
                    nextUrl = source.url,
                    loadInFlight = activeLoadTicket.get() != 0,
                )
            ) {
                return@synchronized false
            }
            if (confirmWarmHit(source.url, heightKey, maxVideoHeight)) {
                hitRefresh = true
                return@synchronized true
            }
            val warmed = runCatching { relay.warmUpstream(source, maxVideoHeight) }.getOrDefault(false)
            if (warmed) rememberWarm(source.url, heightKey)
            warmed
        }
        // Segment warm stays outside prepareGate (CDN / ShadowStandby I/O).
        // SoftReplace hit streams ShadowStandby spanMs; cold warmForCast fill stays spanMs=0.
        if (ok) {
            if (hitRefresh) {
                refreshExactHitWarmLead(source, maxVideoHeight)
            } else {
                warmLeadSegments(source, maxVideoHeight)
            }
        }
        return ok
    }

    /**
     * Mid-cast Sources / Quality / Sub·Dub switch: cache (or height-retag) the
     * next HLS master on an ephemeral OkHttp stack. Live unwrap factories,
     * Quality ceiling, segmentPack, and late-attached captions stay on the
     * settled episode until [load] → prepare binds the next item.
     *
     * SoftReplace zero-reprepare callers should [isWarmHit] first and skip this
     * when LANE_STANDBY/SHADOW + warm body are already confirmed.
     */
    fun prefetchForCastSwitch(source: PlayableSource, maxVideoHeight: Int? = null): Boolean {
        if (closed.get()) return false
        val heightKey = castWarmHeightKey(maxVideoHeight)
        if (confirmWarmHit(source.url, heightKey, maxVideoHeight)) {
            // SoftReplace exact-hit: keep full muted media-sequence window hot.
            refreshExactHitWarmLead(source, maxVideoHeight)
            return true
        }
        val settled = settledSource
        if (!castWarmMayPrefetch(
                settledUrl = settled?.url,
                nextUrl = source.url,
                loadInFlight = activeLoadTicket.get() != 0,
            )
        ) {
            // Connecting only — fall through to bind-safe warmForCast.
            return warmForCast(source, maxVideoHeight)
        }
        var hitRefresh = false
        val ok = synchronized(prepareGate) {
            if (closed.get()) return@synchronized false
            if (confirmWarmHit(source.url, heightKey, maxVideoHeight)) {
                hitRefresh = true
                return@synchronized true
            }
            val live = settledSource
            if (!castWarmMayPrefetch(
                    settledUrl = live?.url,
                    nextUrl = source.url,
                    loadInFlight = activeLoadTicket.get() != 0,
                )
            ) {
                return@synchronized null
            }
            // Settled same-URL Quality ceiling or different-URL Sources —
            // ephemeral retag/fetch; never bindTransport mid-cast.
            val warmed = runCatching {
                relay.prefetchUpstream(source, maxVideoHeight)
            }.getOrDefault(false)
            if (warmed) rememberWarm(source.url, heightKey)
            warmed
        }
        if (ok == null) return warmForCast(source, maxVideoHeight)
        // SoftReplace hit streams ShadowStandby spanMs; cold prefetch fill stays spanMs=0.
        if (ok) {
            if (hitRefresh) {
                refreshExactHitWarmLead(source, maxVideoHeight)
            } else {
                warmLeadSegments(source, maxVideoHeight)
            }
        }
        return ok
    }

    /**
     * SoftReplace segment warm — MAP + playhead-aligned TS/fMP4 into CastRelay
     * (ShadowStandbyPrefetch disk preferred). [playheadMs] < 0 reads the live
     * receiver clock so mid-show SoftReplace seeks hit warm slots, not seg-1.
     * [spanMs] streams a muted shadow buffer window by media-sequence.
     * Safe off the SoftReplace critical path via [CastAwayStandbyKeeper].
     * Cold prefetch / warmForCast fills pass [spanMs] = 0 (thin lead only).
     */
    fun warmLeadSegments(
        source: PlayableSource,
        maxVideoHeight: Int? = null,
        playheadMs: Long = -1L,
        spanMs: Long = 0L,
    ): Int {
        if (closed.get() || source.url.isBlank()) return 0
        val head = if (playheadMs >= 0L) {
            playheadMs
        } else {
            receiverPositionMs().coerceAtLeast(0L)
        }
        val span = spanMs.coerceAtLeast(0L)
        if (span > 0L) {
            noteShadowStandbyWindow(spanMs = span, playheadMs = head)
        }
        return runCatching {
            relay.warmLeadSegmentsFor(
                url = source.url,
                maxHeight = maxVideoHeight,
                playheadMs = head,
                spanMs = span,
            )
        }.getOrDefault(0)
    }

    /**
     * SoftReplace exact-hit / prepare-hit: re-stream the muted ShadowStandby
     * media-sequence window into CastRelay after [confirmWarmHit] when height
     * keys already match (no path-drop retarget). Uses the same span/playhead
     * helpers as path-drop so mid-show zero-reprepare stays seek-hot.
     */
    fun refreshExactHitWarmLead(
        source: PlayableSource,
        maxVideoHeight: Int? = null,
    ): Int {
        if (closed.get() || source.url.isBlank()) return 0
        return warmLeadSegments(
            source = source,
            maxVideoHeight = maxVideoHeight,
            playheadMs = resolvedShadowPlayheadMs(),
            spanMs = resolvedShadowSpanMs(),
        )
    }

    /**
     * SoftReplace settle / browse-away standby: advance the muted CastRelay
     * media-sequence window under the live Cast playhead without cold
     * reprepare. No-ops when the span is still covering the head or the URL
     * is not already warm.
     */
    fun rollForwardWarmLead(
        source: PlayableSource,
        maxVideoHeight: Int? = null,
        playheadMs: Long = -1L,
    ): Int {
        if (closed.get() || source.url.isBlank()) return 0
        val span = resolvedShadowSpanMs()
        if (span <= 0L) return 0
        val receiver = if (playheadMs >= 0L) {
            playheadMs
        } else {
            receiverPositionMs()
        }
        val head = castRollingForwardWarmPlayheadMs(
            liveShadowPositionMs = CastAwayStandbyKeeper.shadowPositionMs(),
            receiverPlayheadMs = receiver,
            rememberedPlayheadMs = rememberedShadowPlayheadMs,
        )
        if (
            !castRollingForwardWarmNeeded(
                rememberedPlayheadMs = rememberedShadowPlayheadMs,
                rememberedSpanMs = rememberedShadowSpanMs.takeIf { it > 0L } ?: span,
                livePlayheadMs = head,
            )
        ) {
            return 0
        }
        // Already-warm only — never cold-reprepare a master on settle ticks.
        if (!isWarmHit(source.url, maxVideoHeight)) return 0
        return warmLeadSegments(
            source = source,
            maxVideoHeight = maxVideoHeight,
            playheadMs = head,
            spanMs = span,
        )
    }

    /**
     * Rate-limited roll of the settled SoftReplace item during settle /
     * post-settle status ticks so the muted span tracks the TV clock.
     */
    private fun maybeRollForwardSettledWarm() {
        if (closed.get()) return
        val source = settledSource ?: return
        val now = SystemClock.elapsedRealtime()
        if (
            lastRollForwardElapsedMs >= 0L &&
            now - lastRollForwardElapsedMs < CAST_ROLLING_FORWARD_SETTLE_INTERVAL_MS
        ) {
            return
        }
        if (rememberedShadowSpanMs <= 0L && CastAwayStandbyKeeper.shadowBufferedSpanMs() <= 0L) {
            return
        }
        lastRollForwardElapsedMs = now
        val ceiling = playingItem?.height?.takeIf { it > 0 }
            ?: loadedItem?.height?.takeIf { it > 0 }
        // Off main — segment CDN / ShadowStandby I/O must not block status ticks.
        thread(name = "cast-roll-forward-warm", isDaemon = true) {
            runCatching { rollForwardWarmLead(source, ceiling) }
        }
    }

    /**
     * Theater / browse-away ShadowStandby stamps the muted buffer window so
     * SoftReplace path-drop / exact-hit refresh can re-warm by media-sequence
     * even after the prefetcher is released.
     */
    fun noteShadowStandbyWindow(spanMs: Long, playheadMs: Long = -1L) {
        val span = spanMs.coerceAtLeast(0L)
        if (span <= 0L) return
        rememberedShadowSpanMs = span
        if (playheadMs >= 0L) {
            rememberedShadowPlayheadMs = playheadMs
        }
    }

    /** Live keeper buffer, else last span streamed into CastRelay. */
    private fun resolvedShadowSpanMs(): Long = castPathDropRetargetSpanMs(
        liveShadowBufferedMs = CastAwayStandbyKeeper.shadowBufferedSpanMs(),
        rememberedSpanMs = rememberedShadowSpanMs,
    )

    /** Muted shadow position → remembered head → receiver clock. */
    private fun resolvedShadowPlayheadMs(): Long = castPathDropRetargetPlayheadMs(
        liveShadowPositionMs = CastAwayStandbyKeeper.shadowPositionMs(),
        receiverPlayheadMs = receiverPositionMs(),
        rememberedPlayheadMs = rememberedShadowPlayheadMs,
    )

    /** Rolling settle/standby playhead — never trails the live Cast clock. */
    internal fun resolvedRollingForwardPlayheadMs(playheadMs: Long = -1L): Long {
        val receiver = if (playheadMs >= 0L) playheadMs else receiverPositionMs()
        return castRollingForwardWarmPlayheadMs(
            liveShadowPositionMs = CastAwayStandbyKeeper.shadowPositionMs(),
            receiverPlayheadMs = receiver,
            rememberedPlayheadMs = rememberedShadowPlayheadMs,
        )
    }

    /** How many lead segment bodies CastRelay currently holds. */
    fun segmentWarmCount(): Int =
        runCatching { relay.segmentWarmCount() }.getOrDefault(0)

    /**
     * Helper keys must agree with [CastRelay.touchWarm]. A keys-only hit
     * after the 3-slot MRU dropped the body is a miss — drop the stale key.
     *
     * SoftReplace path-ceiling drop: a warm stamped under more headroom
     * (1080 / Auto) may retag down to the tighter SoftReplace height when the
     * CastRelay body is still present — presentPlaylist caps the uncapped
     * master, then [CastRelay.retargetLeadSegmentsOnPathHeightDrop] remaps the
     * muted ShadowStandby media-sequence window ([spanMs]) under the tighter
     * variant — not just the thin playhead lead.
     */
    private fun confirmWarmHit(url: String, heightKey: Int, maxVideoHeight: Int?): Boolean {
        val exactHit = castWarmKeyMatches(warmKeys, url, maxVideoHeight)
        var pathDropFrom: Int? = null
        if (!exactHit) {
            val existing = castWarmKeyHeight(warmKeys, url) ?: return false
            if (!castWarmKeysShouldRetagOnPathCeilingDrop(existing, heightKey)) return false
            pathDropFrom = existing
        }
        val bodyPresent = runCatching { relay.touchWarm(url, heightKey) }.getOrDefault(false)
        if (castWarmHitConfirmed(keysHit = true, bodyPresent = bodyPresent)) {
            // Exact hit MRU-touches; path-drop retags helper keys under tighter height.
            rememberWarm(url, heightKey)
            val fromKey = pathDropFrom
            if (fromKey != null) {
                // Prepare-hit SoftReplace skips prefetch — retarget here so the
                // TV does not paint a taller variant's warmed window. Stream the
                // muted shadow buffer span by media-sequence under the clamp.
                runCatching {
                    relay.retargetLeadSegmentsOnPathHeightDrop(
                        url = url,
                        fromHeightKey = fromKey,
                        maxHeight = maxVideoHeight,
                        playheadMs = resolvedShadowPlayheadMs(),
                        spanMs = resolvedShadowSpanMs(),
                    )
                }
            }
            return true
        }
        forgetWarm(url)
        return false
    }

    private fun rememberWarm(url: String, heightKey: Int) {
        synchronized(warmKeysLock) {
            warmKeys = castWarmKeyPut(warmKeys, url, heightKey)
            upstreamWarmed = warmKeys.isNotEmpty()
        }
    }

    private fun forgetWarm(url: String) {
        synchronized(warmKeysLock) {
            warmKeys = castWarmKeyDrop(warmKeys, url)
            upstreamWarmed = warmKeys.isNotEmpty()
        }
    }

    internal fun load(
        source: PlayableSource,
        title: String,
        episode: Int,
        positionMs: Long,
        anilistId: Int = 0,
        maxVideoHeight: Int? = null,
        /** Fresh phone playhead at commit time — phone keeps playing during deferred start. */
        livePositionMs: (() -> Long)? = null,
        onReady: () -> Unit,
        onError: (String) -> Unit,
    ): CastLoadHooks {
        // Cancel any keep-path restore before mutating the relay for this load.
        restoreEpoch.incrementAndGet()
        val prepareClaim = prepareEpoch.incrementAndGet()
        val ticket = generation.incrementAndGet()
        activeLoadTicket.set(ticket)
        loadLivePosition = livePositionMs
        val ceiling = castHeightKey(maxVideoHeight)
        // Transport bind stays inside prepareClaimed / prepareGate — never here.
        val item = CastItemKey(
            anilistId = anilistId,
            episode = episode,
            url = source.url,
            audio = castAudioKey(source.audioLanguage),
            height = ceiling,
        )
        loadedItem = item
        ticketItem.set(ticket to item)
        ticketSource.set(ticket to source)
        val hooks = replaceLoadHooks(onReady, onError)
        // The relay has to outlive the screen that requested this episode.
        CastPlaybackService.promote(appContext, title, episode)
        thread(name = "anikitty-cast-load", isDaemon = true) {
            // prepareGate only — never relayLock. stopCasting bumps prepareEpoch and
            // closes the socket without waiting; stale claims stop again after I/O.
            val prepared = runCatching {
                prepareClaimed(prepareClaim, source, maxHeight = ceiling.takeIf { it > 0 })
            }
            main.post {
                if (closed.get() || ticket != generation.get()) {
                    abortLoad(ticket, mediaCommitted = false)
                    return@post
                }
                prepared.fold(
                    onSuccess = { playback ->
                        if (playback == null) {
                            abortLoad(ticket, mediaCommitted = false)
                            return@fold
                        }
                        runCatching { start(playback, title, episode, positionMs, ticket) }
                            .onFailure {
                                Log.w(TAG, "Cast prepare failed", it)
                                val stillMine = ticket == generation.get()
                                abortLoad(ticket, mediaCommitted = false)
                                if (stillMine) fireLoadError(it.message ?: "Cast failed")
                            }
                    },
                    onFailure = {
                        val stillMine = ticket == generation.get()
                        abortLoad(ticket, mediaCommitted = false)
                        if (stillMine) fireLoadError(it.message ?: "Cast failed")
                    },
                )
            }
        }
        return hooks
    }

    private fun fireLoadReady() {
        loadHooks.current?.ready()
    }

    private fun fireLoadError(message: String) {
        loadHooks.current?.failed(message)
    }

    /**
     * Abort an in-flight ticket. When the receiver never took the new item,
     * keep the settled episode (relay + yield + loadedItem). Otherwise tear down.
     */
    private fun abortLoad(ticket: Int, mediaCommitted: Boolean): Boolean {
        if (!activeLoadTicket.compareAndSet(ticket, 0)) return false
        // Drop the follow-up callback. loadSettled=true makes any late settle* no-op.
        disarmWatchLoad()
        val keep = castKeepPlayingAfterDrop(
            settledTicket = settledTicket.get(),
            abortedTicket = ticket,
            playingItem = playingItem,
            mediaCommitted = mediaCommitted,
        )
        if (keep) {
            casting = true
            loadedItem = castLoadedAfterKeep(keep = true, playingItem = playingItem)
            mediaCommittedTicket.set(0)
            val settled = settledTicket.get()
            val epoch = restoreEpoch.incrementAndGet()
            thread(name = "anikitty-cast-restore", isDaemon = true) {
                restoreSettledRelay(epoch = epoch, expectedSettled = settled)
            }
            // Re-arm ended detection for the episode still on the TV.
            rearmSettledWatch(settled)
            val host = playableHost(playingItem!!.url).ifBlank { null }
            if (host != null) {
                PlaybackHostHealth.notePlaying(host, CastDownloadYieldOwner)
            }
            CastPlaybackService.demoteIfIdle()
            return true
        }
        restoreEpoch.incrementAndGet()
        prepareEpoch.incrementAndGet()
        casting = false
        playingItem = null
        loadedItem = null
        settledTicket.set(0)
        settledSource = null
        mediaCommittedTicket.set(0)
        ticketItem.set(null)
        ticketSource.set(null)
        synchronized(relayLock) { relay.stop() }
        PlaybackHostHealth.clearPlaying(CastDownloadYieldOwner)
        CastPlaybackService.demoteIfIdle()
        return false
    }

    /** Drop the in-flight RemoteMediaClient callback so a keep cannot settleReady later. */
    private fun disarmWatchLoad() {
        loadSettled.set(true)
        cancelSoftReplaceTtfb()
        val client = castContext.sessionManager.currentCastSession?.remoteMediaClient
        statusCallback?.let { previous ->
            runCatching { client?.unregisterCallback(previous) }
        }
        statusCallback = null
    }

    private fun cancelSoftReplaceTtfb() {
        softReplaceTtfbRunnable?.let { main.removeCallbacks(it) }
        softReplaceTtfbRunnable = null
    }

    /**
     * SoftReplace TTFB parachute — BUFFERING settle is not first-byte proof.
     * If PLAYING never lands before [CAST_SOFT_REPLACE_TTFB_MS], fail the ticket
     * so browse-away SoftReplace walks the standby mirror.
     */
    private fun armSoftReplaceTtfb(ticket: Int) {
        cancelSoftReplaceTtfb()
        val startedAt = SystemClock.elapsedRealtime()
        val run = Runnable {
            softReplaceTtfbRunnable = null
            if (closed.get() || ticket != generation.get()) return@Runnable
            if (softReplaceSawPlaying.get()) return@Runnable
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            if (!castSoftReplaceTtfbTimedOut(sawPlaying = false, elapsedMs = elapsed)) {
                return@Runnable
            }
            val msg = "Chromecast SoftReplace timed out waiting for media"
            Log.w(TAG, msg)
            if (!loadSettled.get()) {
                settleError(msg, ticket)
            } else {
                notifyPlaybackFailed(msg, ticket)
            }
        }
        softReplaceTtfbRunnable = run
        main.postDelayed(run, CAST_SOFT_REPLACE_TTFB_MS)
    }

    /**
     * After a keep, the follow-up watchLoad is gone. Listen again for the
     * settled ticket finishing / mid-cast CDN death so autoplay and browse-away
     * SoftReplace still fire.
     */
    private fun rearmSettledWatch(ticket: Int) {
        if (ticket == 0 || closed.get()) return
        val client = castContext.sessionManager.currentCastSession?.remoteMediaClient ?: return
        loadSettled.set(true)
        endedNotified.set(false)
        failNotified.set(false)
        cancelSoftReplaceTtfb()
        softReplaceSawPlaying.set(true)
        statusCallback?.let { previous -> runCatching { client.unregisterCallback(previous) } }
        val callback = object : RemoteMediaClient.Callback() {
            override fun onStatusUpdated() {
                transportGate.onRemoteStatusTick()
                if (closed.get() || settledTicket.get() != ticket) return
                if (activeLoadTicket.get() != 0) return
                val status = client.mediaStatus ?: return
                // Browse-away / post-SoftReplace: roll muted CastRelay span with
                // the live playhead so mid-episode never walks off a trailing window.
                if (
                    status.playerState == MediaStatus.PLAYER_STATE_PLAYING ||
                    status.playerState == MediaStatus.PLAYER_STATE_BUFFERING ||
                    status.playerState == MediaStatus.PLAYER_STATE_PAUSED
                ) {
                    maybeRollForwardSettledWarm()
                }
                if (castPlaybackFinished(status.playerState, status.idleReason)) {
                    notifySettledPlaybackEnded(ticket)
                } else if (castAwayMediaStatusIsError(status.playerState, status.idleReason)) {
                    notifyPlaybackFailed("Chromecast lost this stream", ticket)
                }
            }

            override fun onMediaError(error: MediaError) {
                if (closed.get() || settledTicket.get() != ticket) return
                if (activeLoadTicket.get() != 0) return
                val codeText = "${error.detailedErrorCode}"
                val base = listOfNotNull(error.type, error.reason).joinToString(" ").ifBlank {
                    "Chromecast lost this stream"
                }
                val shown = if (codeText != "null" && codeText != "0") "$base · code $codeText" else base
                notifyPlaybackFailed(shown, ticket)
            }
        }
        statusCallback = callback
        client.registerCallback(callback)
    }

    private fun notifySettledPlaybackEnded(ticket: Int) {
        if (!endedNotified.compareAndSet(false, true)) return
        Log.i(TAG, "Cast settled item finished")
        main.post {
            if (closed.get() || settledTicket.get() != ticket) return@post
            if (activeLoadTicket.get() != 0) return@post
            playbackEndedListener.current?.invoke()
            serviceWatch?.onItemFinished()
        }
    }

    /**
     * Run [CastRelay.prepare] under [prepareGate] only. Returns null when the claim
     * was cancelled; may call [CastRelay.stop] if prepare revived the socket after
     * a concurrent stop. Never holds [relayLock] across network I/O.
     *
     * SoftReplace zero-reprepare: when [isWarmHit] is already true, prepare reuses
     * the CastRelay warm body (no CDN master re-fetch / classifyPack peek).
     */
    private fun prepareClaimed(
        claim: Int,
        source: PlayableSource,
        maxHeight: Int? = null,
    ): RelayPlayback? {
        synchronized(prepareGate) {
            if (!castRelayPrepareStillOwns(claim, prepareEpoch.get(), closed.get())) {
                return null
            }
            // Re-confirm under the gate — SoftReplace may race a sibling warm fill.
            val heightKey = castWarmHeightKey(maxHeight)
            if (confirmWarmHit(source.url, heightKey, maxHeight)) {
                Log.i(TAG, "Cast prepare-hit (zero-reprepare) url=${playableHost(source.url)}")
            }
            val playback = relay.prepare(source, maxHeight = maxHeight)
            if (!castRelayPrepareStillOwns(claim, prepareEpoch.get(), closed.get())) {
                synchronized(relayLock) { relay.stop() }
                return null
            }
            // Successful prepare always owns a warm slot for this URL now.
            rememberWarm(source.url, heightKey)
            return playback
        }
    }

    /** Prepare already pointed the relay at the failed follow-up — put the live episode back. */
    private fun restoreSettledRelay(epoch: Int, expectedSettled: Int) {
        val prev = settledSource ?: return
        val claim = prepareEpoch.get()
        // Re-check mayPrepare inside prepareGate so a newer load cannot be overwritten.
        val playback = runCatching {
            synchronized(prepareGate) {
                if (!castRelayPrepareStillOwns(claim, prepareEpoch.get(), closed.get())) {
                    return@runCatching null
                }
                if (!castRelayRestoreMayPrepare(
                        restoreEpoch = epoch,
                        currentEpoch = restoreEpoch.get(),
                        expectedSettled = expectedSettled,
                        settledTicket = settledTicket.get(),
                        activeLoadTicket = activeLoadTicket.get(),
                        closed = closed.get(),
                    )
                ) {
                    return@runCatching null
                }
                // Keep the settled Quality ceiling — prepare(null) would publish
                // an uncapped master while playingItem.height still claims the lock.
                val ceiling = playingItem?.height?.takeIf { it > 0 }
                val result = relay.prepare(prev, maxHeight = ceiling)
                if (!castRelayPrepareStillOwns(claim, prepareEpoch.get(), closed.get())) {
                    synchronized(relayLock) { relay.stop() }
                    return@runCatching null
                }
                result
            }
        }.getOrElse {
            Log.w(TAG, "Cast relay restore failed", it)
            return
        } ?: return
        synchronized(relayLock) {
            // Cancelled during prepare — do not publish; undo a revive after stop.
            if (!castRelayRestoreMayPublish(
                    restoreEpoch = epoch,
                    currentEpoch = restoreEpoch.get(),
                    expectedSettled = expectedSettled,
                    settledTicket = settledTicket.get(),
                    activeLoadTicket = activeLoadTicket.get(),
                    hasPlayingItem = playingItem != null,
                ) || closed.get()
            ) {
                if (castRelayDiscardShouldStop(
                        claim = claim,
                        prepareEpoch = prepareEpoch.get(),
                        closed = closed.get(),
                        activeLoadTicket = activeLoadTicket.get(),
                    )
                ) {
                    relay.stop()
                }
                return
            }
            relay.publish(playback)
        }
    }

    private fun subtitleConfigurations(tracks: List<RelaySubtitle>): List<MediaItem.SubtitleConfiguration> {
        val preferLang = heldSubtitleLanguage
        val preferLabel = heldSubtitleLabel
        val built = tracks.mapIndexed { index, track ->
            val default = when {
                preferLang != null &&
                    track.language?.trim()?.lowercase()?.substringBefore('-') ==
                    preferLang.trim().lowercase().substringBefore('-') -> true
                preferLabel != null && track.label.equals(preferLabel, ignoreCase = true) -> true
                preferLang == null && preferLabel == null && index == 0 -> true
                else -> false
            }
            MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(track.url))
                .setMimeType(MimeTypes.TEXT_VTT)
                .apply {
                    track.language?.trim()?.takeIf { it.isNotEmpty() }?.let { setLanguage(it) }
                }
                .setLabel(track.label)
                .setSelectionFlags(if (default) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        if (!heldSubtitlesOn || built.isEmpty() || built.any {
                (it.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0
            }
        ) {
            return built
        }
        return built.mapIndexed { index, config ->
            if (index != 0) {
                config
            } else {
                MediaItem.SubtitleConfiguration.Builder(config.uri)
                    .setMimeType(config.mimeType ?: MimeTypes.TEXT_VTT)
                    .setLanguage(config.language)
                    .setLabel(config.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            }
        }
    }

    private fun start(
        playback: RelayPlayback,
        title: String,
        episode: Int,
        positionMs: Long,
        ticket: Int,
        waitAttempt: Int = 0,
    ) {
        val client = castContext.sessionManager.currentCastSession?.remoteMediaClient
        if (client == null) {
            // Session often reports connected a beat before remoteMediaClient
            // exists. ~2s here; PlayerScreen retries while still connecting.
            // Do not publish yet — keep the settled allowlist on the relay.
            if (waitAttempt >= 16 || closed.get() || ticket != generation.get()) {
                error("Chromecast is not connected")
            }
            Log.i(TAG, "Cast start deferred; waiting for remoteMediaClient ($waitAttempt)")
            main.postDelayed({
                if (closed.get() || ticket != generation.get()) return@postDelayed
                runCatching {
                    start(playback, title, episode, positionMs, ticket, waitAttempt + 1)
                }.onFailure {
                    val stillMine = ticket == generation.get()
                    abortLoad(ticket, mediaCommitted = false)
                    if (stillMine) {
                        fireLoadError(it.message ?: "Cast failed")
                    }
                }
            }, 120L)
            return
        }
        synchronized(relayLock) { relay.publish(playback) }
        val subs = subtitleConfigurations(playback.subtitles)
        val item = MediaItem.Builder()
            .setUri(playback.url)
            .setMimeType(
                if (playback.mimeType.contains("mpegurl", ignoreCase = true)) {
                    MimeTypes.APPLICATION_M3U8
                } else {
                    MimeTypes.VIDEO_MP4
                },
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Episode $episode")
                    .build(),
            )
            .setSubtitleConfigurations(subs)
            .build()
        // Hand the item to CastPlayer before arming watchLoad so leftover
        // IDLE/ERROR from the previous item cannot settle this ticket.
        // Prefer a live phone clock — the frozen load timestamp rewinds after
        // a deferred remoteMediaClient wait while the phone kept playing.
        // A throw from the live lambda must not abort this ticket (start's
        // deferred path treats any failure as a cast load error).
        val seekMs = runCatching { loadLivePosition?.invoke() }
            .getOrNull()
            ?.coerceAtLeast(0L)
            ?: positionMs.coerceAtLeast(0L)
        // Quality / source / first-attach loads share the transport gate with
        // seek·speed·pause so setMediaItem cannot overlap a live PendingResult.
        runGatedMediaMutation {
            castPlayer.setMediaItem(item, seekMs)
            castPlayer.prepare()
            castPlayer.volume = heldVolume
            mediaCommittedTicket.set(ticket)
            watchLoad(client, ticket)
        }
        setPlayWhenReady(true)
        Log.i(
            TAG,
            "Cast load requested ${playback.url} subs=${subs.size} captions=${heldSubtitlesOn}",
        )
    }

    /** Gate-owned [CastSession.setVolume] from the coalesced level. */
    private fun applyHeldDeviceVolume(level: Float) {
        val session = castContext.sessionManager.currentCastSession ?: return
        // setVolume throws IOException, so it is not a Kotlin property setter.
        runCatching { session.setVolume(level.coerceIn(0f, 1f).toDouble()) }
            .onFailure { Log.w(TAG, "Cast gated setVolume failed", it) }
    }

    /** Gate-owned [CastSession.setMute] from the coalesced mute intent. */
    private fun applyHeldSessionMute(muted: Boolean) {
        val session = castContext.sessionManager.currentCastSession ?: return
        runCatching { session.setMute(muted) }
            .onFailure { Log.w(TAG, "Cast gated setMute failed", it) }
    }

    /**
     * Gate-owned [RemoteMediaClient.setActiveMediaTracks] from held caption
     * prefs. Style is a separate flight — never stamp both PendingResults in
     * the same slot.
     */
    private fun applyHeldCaptionTracks() {
        val client = castContext.sessionManager.currentCastSession?.remoteMediaClient ?: return
        val status = client.mediaStatus ?: return
        val info = status.mediaInfo ?: return
        val all = info.mediaTracks?.toList().orEmpty()
        val text = all.filter { it.type == MediaTrack.TYPE_TEXT }
        if (text.isEmpty()) return
        val chosen = castPickTextTrackId(
            tracks = text,
            enabled = heldSubtitlesOn,
            preferLanguage = heldSubtitleLanguage,
            preferLabel = heldSubtitleLabel,
        )
        // Keep any non-text active ids (audio) the receiver may already have.
        val keep = status.activeTrackIds
            ?.filter { id -> text.none { it.id == id } }
            .orEmpty()
        val next = (keep + chosen.toList()).distinct().toLongArray()
        runCatching { client.setActiveMediaTracks(next) }
            .onFailure { Log.w(TAG, "Cast subtitle select failed", it) }
        Log.i(TAG, "Cast captions active=${next.toList()} on=${heldSubtitlesOn}")
    }

    /** Gate-owned [RemoteMediaClient.setTextTrackStyle] from held studio look. */
    private fun applyHeldCaptionStyle() {
        val style = heldTextTrackStyle ?: return
        val remote = castContext.sessionManager.currentCastSession?.remoteMediaClient ?: return
        runCatching { remote.setTextTrackStyle(style) }
            .onFailure { Log.w(TAG, "Cast text track style failed", it) }
    }

    /**
     * Media3 1.5 [CastPlayer.getPlayerError] is always null, so a receiver that
     * rejects the load never reaches [androidx.media3.common.Player.Listener].
     * The first idle status is the session before this load and is ignored.
     */
    private fun watchLoad(
        client: RemoteMediaClient,
        ticket: Int,
    ) {
        loadSettled.set(false)
        endedNotified.set(false)
        failNotified.set(false)
        softReplaceSawPlaying.set(false)
        armSoftReplaceTtfb(ticket)
        statusCallback?.let { previous -> runCatching { client.unregisterCallback(previous) } }
        var baselineIdle = true
        var sawPlayback = false
        val callback = object : RemoteMediaClient.Callback() {
            override fun onStatusUpdated() {
                transportGate.onRemoteStatusTick()
                if (closed.get() || ticket != generation.get()) return
                val status = client.mediaStatus ?: return
                if (status.playerState == MediaStatus.PLAYER_STATE_PLAYING) {
                    softReplaceSawPlaying.set(true)
                    cancelSoftReplaceTtfb()
                }
                val started = status.playerState == MediaStatus.PLAYER_STATE_PLAYING ||
                    status.playerState == MediaStatus.PLAYER_STATE_BUFFERING ||
                    status.playerState == MediaStatus.PLAYER_STATE_PAUSED
                if (started) sawPlayback = true
                if (loadSettled.get()) {
                    // SoftReplace settle ticks — advance muted span with the TV
                    // playhead while BUFFERING→PLAYING lands (no cold reprepare).
                    if (sawPlayback) {
                        maybeRollForwardSettledWarm()
                    }
                    // A leftover IDLE_REASON_FINISHED from the previous item is
                    // still the current status until this load leaves idle.
                    if (sawPlayback && castPlaybackFinished(status.playerState, status.idleReason)) {
                        notifyPlaybackEnded(ticket)
                    } else if (
                        sawPlayback &&
                        castAwayMediaStatusIsError(status.playerState, status.idleReason)
                    ) {
                        cancelSoftReplaceTtfb()
                        notifyPlaybackFailed("Chromecast lost this stream", ticket)
                    }
                    return
                }
                if (baselineIdle && status.playerState == MediaStatus.PLAYER_STATE_IDLE) {
                    baselineIdle = false
                    return
                }
                baselineIdle = false
                when (status.playerState) {
                    MediaStatus.PLAYER_STATE_PLAYING,
                    MediaStatus.PLAYER_STATE_BUFFERING,
                    MediaStatus.PLAYER_STATE_PAUSED,
                    -> settleReady(ticket)
                    MediaStatus.PLAYER_STATE_IDLE -> {
                        if (castAwayMediaStatusIsError(status.playerState, status.idleReason)) {
                            cancelSoftReplaceTtfb()
                            settleError("Chromecast could not play this stream", ticket)
                        }
                    }
                }
            }

            override fun onMediaError(error: MediaError) {
                if (closed.get() || ticket != generation.get()) return
                cancelSoftReplaceTtfb()
                val codeText = "${error.detailedErrorCode}"
                val base = listOfNotNull(error.type, error.reason).joinToString(" ").ifBlank {
                    "Chromecast could not play this stream"
                }
                // Show the receiver's code on the phone too, so a screenshot of
                // the toast names the exact failure without needing logcat.
                val shown = if (codeText != "null" && codeText != "0") "$base · code $codeText" else base
                Log.w(
                    TAG,
                    "Cast media error type=${error.type} reason=${error.reason} code=$codeText " +
                        "url=${ticketItem.get()?.second?.url}",
                )
                if (!loadSettled.get()) {
                    settleError(shown, ticket)
                } else {
                    notifyPlaybackFailed(shown, ticket)
                }
            }
        }
        statusCallback = callback
        client.registerCallback(callback)
    }

    private fun notifyPlaybackFailed(message: String, ticket: Int) {
        if (!failNotified.compareAndSet(false, true)) return
        Log.w(TAG, "Cast settled item failed: $message")
        main.post {
            if (closed.get() || settledTicket.get() != ticket) return@post
            if (activeLoadTicket.get() != 0) return@post
            playbackFailedListener.current?.invoke(message)
            serviceWatch?.onItemFailed(message)
        }
    }

    private fun notifyPlaybackEnded(ticket: Int) {
        if (!endedNotified.compareAndSet(false, true)) return
        Log.i(TAG, "Cast item finished")
        main.post {
            // A newer load owns the session. Do not end that episode.
            if (ticket != generation.get() || closed.get()) return@post
            playbackEndedListener.current?.invoke()
            serviceWatch?.onItemFinished()
        }
    }

    private fun settleReady(ticket: Int) {
        if (closed.get() || ticket != generation.get()) return
        if (!loadSettled.compareAndSet(false, true)) return
        casting = true
        activeLoadTicket.compareAndSet(ticket, 0)
        ticketItem.get()?.takeIf { it.first == ticket }?.second?.let { playingItem = it }
        settledSource = ticketSource.get()?.takeIf { it.first == ticket }?.second
        settledTicket.set(ticket)
        loadedItem = playingItem
        commitProgress()
        Log.i(TAG, "Cast playback started")
        // SoftReplace settle — kick a rolling muted-span warm under the live
        // playhead so the exact-hit stamp cannot trail while BUFFERING lands.
        maybeRollForwardSettledWarm()
        // Receiver may ignore queue-item activeTrackIds on the first load.
        // A newer load may have replaced the hooks before this runs.
        main.post {
            if (closed.get() || ticket != generation.get()) return@post
            enqueueCaptionRemote(selectTracks = true, applyStyle = true)
            fireLoadReady()
        }
    }

    private fun settleError(message: String, ticket: Int) {
        if (!loadSettled.compareAndSet(false, true)) return
        Log.w(TAG, "Cast load failed: $message")
        val committed = mediaCommittedTicket.get() == ticket
        val stillMine = ticket == generation.get()
        abortLoad(ticket, mediaCommitted = committed)
        main.post { if (stillMine) fireLoadError(message) }
    }

    fun stopCasting() {
        generation.incrementAndGet()
        restoreEpoch.incrementAndGet()
        prepareEpoch.incrementAndGet()
        activeLoadTicket.set(0)
        loadHooks.set(null)
        transportGate.reset()
        disarmWatchLoad()
        runCatching { castPlayer.stop() }
        synchronized(relayLock) { relay.stop() }
        casting = false
        playingItem = null
        loadedItem = null
        settledTicket.set(0)
        settledSource = null
        mediaCommittedTicket.set(0)
        ticketItem.set(null)
        ticketSource.set(null)
        synchronized(warmKeysLock) {
            warmKeys = emptyMap()
            upstreamWarmed = false
        }
        rememberedShadowSpanMs = 0L
        rememberedShadowPlayheadMs = 0L
        lastRollForwardElapsedMs = -1L
        clearProgress()
        PlaybackHostHealth.clearPlaying(CastDownloadYieldOwner)
        CastPlaybackService.demoteIfIdle()
        // Browse-away mini bar must drop when the TV session dies.
        CastNowPlaying.clear()
    }

    /** Stop the relay and tell the receiver to leave, including from the shade. */
    fun endSession() {
        stopCasting()
        runCatching { castContext.sessionManager.endCurrentSession(true) }
    }

    fun release() {
        closed.set(true)
        generation.incrementAndGet()
        restoreEpoch.incrementAndGet()
        prepareEpoch.incrementAndGet()
        activeLoadTicket.set(0)
        transportGate.reset()
        setAvailabilityListener(null)
        setPlaybackEndedListener(null)
        setPlaybackFailedListener(null)
        disarmWatchLoad()
        runCatching { castPlayer.release() }
        synchronized(relayLock) { relay.stop() }
        runCatching { multicast?.release() }
        casting = false
        playingItem = null
        loadedItem = null
        settledTicket.set(0)
        settledSource = null
        mediaCommittedTicket.set(0)
        loadLivePosition = null
        ticketItem.set(null)
        ticketSource.set(null)
        rememberedShadowSpanMs = 0L
        rememberedShadowPlayheadMs = 0L
        lastRollForwardElapsedMs = -1L
        PlaybackHostHealth.clearPlaying(CastDownloadYieldOwner)
        clearProgress()
        CastPlaybackService.demoteIfIdle()
    }

    companion object {
        fun create(context: Context): CastSessionHelper? {
            val blocked = CastStartup.reason
            if (blocked != null) {
                Log.w(TAG, "Cast helper skipped: $blocked")
                return null
            }
            val castContext = CastStartup.context
            if (castContext == null) {
                Log.w(TAG, "Cast helper skipped: context not ready")
                return null
            }
            return runCatching {
                val app = context.applicationContext
                val captionsEnabled = AtomicBoolean(true)
                val captionLanguage = java.util.concurrent.atomic.AtomicReference<String?>(null)
                val captionLabel = java.util.concurrent.atomic.AtomicReference<String?>(null)
                val castPlayer = CastPlayer(
                    castContext,
                    RelayMediaItemConverter(captionsEnabled, captionLanguage, captionLabel),
                )
                val wifi = app.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val multicast = wifi?.createMulticastLock("anikitty-cast-discover")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
                CastSessionHelper(
                    app,
                    castContext,
                    castPlayer,
                    CastRelay(app),
                    multicast,
                    captionsEnabled,
                    captionLanguage,
                    captionLabel,
                )
            }.onFailure { Log.w(TAG, "Cast helper failed", it) }.getOrNull()
        }
    }
}

@OptIn(UnstableApi::class)
private class RelayMediaItemConverter(
    private val captionsEnabled: AtomicBoolean,
    private val captionLanguage: java.util.concurrent.atomic.AtomicReference<String?>,
    private val captionLabel: java.util.concurrent.atomic.AtomicReference<String?>,
) : MediaItemConverter {
    private val fallback = DefaultMediaItemConverter()

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val local = mediaItem.localConfiguration ?: return fallback.toMediaQueueItem(mediaItem)
        val raw = local.uri.toString()
        val hls = local.mimeType?.contains("mpegurl", ignoreCase = true) == true ||
            raw.contains(".m3u8", ignoreCase = true)
        val tracks = castTextTracks(local.subtitleConfigurations)
        val active = castActiveTextTrackIds(
            configs = local.subtitleConfigurations,
            tracks = tracks,
            enabled = captionsEnabled.get() && tracks.isNotEmpty(),
            preferLanguage = captionLanguage.get(),
            preferLabel = captionLabel.get(),
        )
        // Stock conversion always stamps Media3 customData. CastPlayer later
        // round-trips queue items through toMediaItem, which asserts customData
        // is present — dropping it here crashed the process mid-cast.
        val stock = fallback.toMediaQueueItem(mediaItem)
        val stockInfo = stock.media ?: return stock
        val customData = stockInfo.customData
        // Progressive mp4 still goes through the stock converter — but we must
        // attach WebVTT MediaTracks ourselves for HLS, because the custom
        // MediaInfo path used to drop every SubtitleConfiguration.
        if (!hls) {
            if (tracks.isEmpty()) return stock
            val info = MediaInfo.Builder(stockInfo.contentId)
                .setContentUrl(stockInfo.contentUrl ?: stockInfo.contentId)
                .setStreamType(stockInfo.streamType)
                .setContentType(stockInfo.contentType)
                .setMetadata(stockInfo.metadata)
                .setStreamDuration(stockInfo.streamDuration)
                .setMediaTracks(tracks)
                .apply { if (customData != null) setCustomData(customData) }
                .build()
            return castQueueItem(info, active)
        }
        val content = castRelayContent(raw)
        val metadata = com.google.android.gms.cast.MediaMetadata(
            com.google.android.gms.cast.MediaMetadata.MEDIA_TYPE_MOVIE,
        ).apply {
            putString(
                com.google.android.gms.cast.MediaMetadata.KEY_TITLE,
                mediaItem.mediaMetadata.title?.toString().orEmpty(),
            )
            putString(
                com.google.android.gms.cast.MediaMetadata.KEY_SUBTITLE,
                mediaItem.mediaMetadata.artist?.toString().orEmpty(),
            )
        }
        val info = MediaInfo.Builder(content.url)
            .setContentUrl(content.url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(CAST_HLS_CONTENT_TYPE)
            .setMetadata(metadata)
            .setMediaTracks(tracks)
            .apply { if (customData != null) setCustomData(customData) }
            .apply {
                when (content.pack) {
                    "fmp4" -> {
                        setHlsSegmentFormat(HlsSegmentFormat.FMP4)
                        setHlsVideoSegmentFormat(HlsVideoSegmentFormat.FMP4)
                    }
                    "ts" -> {
                        setHlsSegmentFormat(HlsSegmentFormat.TS)
                        setHlsVideoSegmentFormat(HlsVideoSegmentFormat.MPEG2_TS)
                    }
                }
            }
            .build()
        return castQueueItem(info, active)
    }

    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem {
        val media = mediaQueueItem.media ?: return MediaItem.EMPTY
        // DefaultMediaItemConverter.checkNotNull(customData) — a queue item from
        // an older session / foreign sender / pre-fix relay load must not kill
        // the process when CastPlayer rebuilds its timeline on status update.
        if (media.customData == null) {
            return castMediaItemFromMediaInfo(
                contentUrl = media.contentUrl,
                contentId = media.contentId,
                contentType = media.contentType,
                title = media.metadata?.getString(
                    com.google.android.gms.cast.MediaMetadata.KEY_TITLE,
                ),
                subtitle = media.metadata?.getString(
                    com.google.android.gms.cast.MediaMetadata.KEY_SUBTITLE,
                ),
            )
        }
        return runCatching { fallback.toMediaItem(mediaQueueItem) }.getOrElse {
            Log.w(TAG, "Cast MediaItem round-trip failed; reconstructing from MediaInfo", it)
            castMediaItemFromMediaInfo(
                contentUrl = media.contentUrl,
                contentId = media.contentId,
                contentType = media.contentType,
                title = media.metadata?.getString(
                    com.google.android.gms.cast.MediaMetadata.KEY_TITLE,
                ),
                subtitle = media.metadata?.getString(
                    com.google.android.gms.cast.MediaMetadata.KEY_SUBTITLE,
                ),
            )
        }
    }
}

/**
 * While casting, the activity sends volume keys here instead of the phone stream.
 * Direction is 1 for up, -1 for down, and 0 for the mute key.
 */
internal object CastHardwareVolume {
    @Volatile
    var onStep: ((direction: Int) -> Boolean)? = null
}

private const val TAG = "AniKittyCast"

/** Same type the relay writes on the playlist, with no charset parameter. */
internal const val CAST_HLS_CONTENT_TYPE = "application/vnd.apple.mpegurl"

private fun castQueueItem(info: MediaInfo, textTrackIds: LongArray): MediaQueueItem {
    val builder = MediaQueueItem.Builder(info)
    castLoadActiveTrackIds(textTrackIds)?.let { builder.setActiveTrackIds(it) }
    return builder.build()
}
