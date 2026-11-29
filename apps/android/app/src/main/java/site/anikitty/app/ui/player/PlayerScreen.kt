// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.Rational
import android.widget.Toast
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Settings
import androidx.media3.cast.SessionAvailabilityListener
import site.anikitty.app.cast.CastHardwareVolume
import site.anikitty.app.cast.CastItemKey
import site.anikitty.app.cast.CastJoin
import site.anikitty.app.cast.CastLifetime
import site.anikitty.app.cast.CastLoadHooks
import site.anikitty.app.cast.CastPlaybackService
import site.anikitty.app.cast.CastProgressTarget
import site.anikitty.app.cast.CastSessionHelper
import site.anikitty.app.cast.CastStartup
import site.anikitty.app.cast.CAST_STILL_STARTING
import site.anikitty.app.cast.castAudioKey
import site.anikitty.app.cast.CAST_CAPTION_PUSH_MAX_POLLS
import site.anikitty.app.cast.CAST_CAPTION_PUSH_POLL_MS
import site.anikitty.app.cast.castCaptionKey
import site.anikitty.app.cast.castEffectiveMaxHeight
import site.anikitty.app.cast.castHeightKey
import site.anikitty.app.cast.castMidCastIdentityHeight
import site.anikitty.app.cast.castMidCastShouldDeferNetworkOnlyReload
import site.anikitty.app.cast.castMidCastShouldReclampRelayNotReload
import site.anikitty.app.cast.castMidCastShouldSkipReload
import site.anikitty.app.cast.castRelayCeilingRank
import site.anikitty.app.cast.castSelectedChipHeight
import site.anikitty.app.cast.castShouldPushCaptions
import site.anikitty.app.cast.castVolumeFromGesture
import site.anikitty.app.cast.castJoin
import site.anikitty.app.cast.castSameItem
import site.anikitty.app.cast.castAdoptQualityChipId
import site.anikitty.app.cast.castAdoptRenderedHeight
import site.anikitty.app.cast.castVideoIdForHeight
import site.anikitty.app.cast.castAttachPositionMs
import site.anikitty.app.cast.castLiveCommitPositionMs
import site.anikitty.app.cast.castDisconnectResumeMs
import site.anikitty.app.cast.castPhoneKnownPosition
import site.anikitty.app.cast.castPhoneResumeTarget
import site.anikitty.app.cast.CAST_PLAYHEAD_CONFIRM_SLACK_MS
import site.anikitty.app.cast.castBlanksPhoneSurface
import site.anikitty.app.cast.castHandoffChromeVisible
import site.anikitty.app.cast.castPhoneApplyStartMs
import site.anikitty.app.cast.castPhoneCaptionAttachAllowed
import site.anikitty.app.cast.castPhoneShouldApplyMedia
import site.anikitty.app.cast.castPhoneShouldStayQuiet
import site.anikitty.app.cast.castReceiverNeedsSeek
import site.anikitty.app.cast.castTransportOwnsPlayer
import site.anikitty.app.cast.releaseCastHandoff
import site.anikitty.app.cast.castClientRetryDelayMs
import site.anikitty.app.cast.castNextEpisodePrefetchAllowed
import site.anikitty.app.cast.castNextEpisodeWarmLead
import site.anikitty.app.cast.castStandbyPrefetchAllowed
import site.anikitty.app.cast.CAST_SIBLING_WARM_LOAD_POLL_MS
import site.anikitty.app.cast.castSiblingWarmAllowed
import site.anikitty.app.cast.castSiblingWarmIndices
import site.anikitty.app.cast.castSiblingWarmLoadPollBudget
import site.anikitty.app.cast.castSiblingWarmSlotsFree
import site.anikitty.app.cast.castSiblingWarmStandbyReserve
import site.anikitty.app.cast.castAttachLoadStillCurrent
import site.anikitty.app.cast.castFirstAttachShouldWarm
import site.anikitty.app.cast.castTheaterSwitchHint
import site.anikitty.app.cast.castTheaterWarmHint
import site.anikitty.app.cast.castWarmMatches
import site.anikitty.app.cast.reduceCastAttach
import site.anikitty.app.cast.reduceCastGiveUp
import site.anikitty.app.cast.safeSeekTarget
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.components.stageGlassPlate
import site.anikitty.app.ui.theme.KittyDarkPalette
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.LookState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import site.anikitty.app.AnikittyApp
import site.anikitty.app.ui.components.STAGE_EDGE_LEFT
import site.anikitty.app.ui.components.STAGE_EDGE_RIGHT
import site.anikitty.app.ui.components.StageBackBridge
import site.anikitty.app.ui.components.StageBackPose
import site.anikitty.app.ui.components.stageBackPose
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.data.download.CastDownloadYieldOwner
import site.anikitty.app.data.download.DOWNLOAD_USER_AGENT
import site.anikitty.app.data.download.EpisodeDownloadEntity
import site.anikitty.app.data.download.EpisodeDownloads
import site.anikitty.app.data.download.cacheDataSourceFactory
import site.anikitty.app.data.download.DownloadPhase
import site.anikitty.app.data.download.downloadButtonLabel
import site.anikitty.app.data.download.downloadStatus
import site.anikitty.app.data.download.downloadYieldOwner
import site.anikitty.app.data.download.downloadYieldPlayingHost
import site.anikitty.app.data.download.encodeHeaders
import site.anikitty.app.data.download.hlsStreamKeys
import site.anikitty.app.data.download.playbackSavedEpisode
import site.anikitty.app.data.download.resolvedStripBytes
import site.anikitty.app.data.download.savedLocalFile
import site.anikitty.app.data.download.savedMatches
import site.anikitty.app.data.download.shouldClearLocalPlayingOnLeave
import site.anikitty.app.data.download.shouldRefreshSavedUrl
import site.anikitty.app.data.download.sourceForPlayback
import site.anikitty.app.data.download.sourceKey
import site.anikitty.app.data.download.toSaved
import site.anikitty.app.data.download.usesHlsCache
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.servers.GotakuObfDataSource
import site.anikitty.app.data.servers.FlixUnwrapDataSource
import site.anikitty.app.data.servers.PlaybackHttp
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.PlayableWarmCache
import site.anikitty.app.data.servers.HostHealthProbe
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.servers.playableHost
import site.anikitty.app.data.servers.sourcesExcludingHosts
import site.anikitty.app.data.servers.SegmentShadow
import site.anikitty.app.data.servers.SegmentStripDataSource
import site.anikitty.app.data.servers.audioSwitchLabel
import site.anikitty.app.data.servers.requestedAudioLanguage
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.SubtitleLibrary
import site.anikitty.app.data.servers.libraryCaptionsOrEmpty
import site.anikitty.app.data.skip.AniSkipStamp
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.data.skip.chooseSkip
import site.anikitty.app.data.skip.malIdFromTitleHint
import site.anikitty.app.ui.theme.KittyInk
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.tv.awaitTvFocus
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.theme.PlayerChrome
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** Soft “next episode?” offer when this much remains. */
internal const val NEAR_END_THRESHOLD_MS = 90_000L
/** Ignore tiny clips / trailers for the near-end offer. */
private const val NEAR_END_MIN_DURATION_MS = 120_000L
internal const val AUTOPLAY_COUNTDOWN_SEC = 10

/** Caption backdrop: none, soft tint, solid box, or dense plate (Media3 has no real blur). */
private enum class SubBgMode { None, Soft, Solid, Blur }

/** Typeface family for Media3 CaptionStyleCompat. */
private enum class SubTypeface { Sans, Serif, Mono }

/**
 * Fully user-controlled caption look.
 * [sizeSp] is the real text size in sp — no forced “large” floor.
 * [bottomPad] is Media3 bottom padding fraction — higher lifts captions up.
 */
private data class SubStyle(
    val sizeSp: Float = DEFAULT_SUB_SIZE_SP,
    val bottomPad: Float = DEFAULT_SUB_BOTTOM_PAD,
    val color: Int = AndroidColor.rgb(242, 242, 242),
    val bgMode: SubBgMode = SubBgMode.None,
    val edgeType: Int = CaptionStyleCompat.EDGE_TYPE_OUTLINE,
    val bold: Boolean = false,
    val italic: Boolean = true,
    val bgAlpha: Float = 0.55f,
    val typeface: SubTypeface = SubTypeface.Sans,
)

/** One caption track (in-file or sidecar) for the glass Subs row. */
internal data class TextOption(
    val id: String,
    val label: String,
    /** null = off/auto (no hard override) */
    val mediaGroup: TrackGroup? = null,
    val trackIndex: Int = 0,
)

/** One audio track inside the current file. */
internal data class AudioOption(
    val id: String,
    val label: String,
    val mediaGroup: TrackGroup? = null,
    val trackIndex: Int = 0,
    val selectedByPlayer: Boolean = false,
)

/** HLS / progressive video variants the user can lock (1080p, 720p, …). */
internal data class VideoOption(
    val id: String,
    val label: String,
    val height: Int = 0,
    val width: Int = 0,
    val mediaGroup: TrackGroup? = null,
    val trackIndex: Int = 0,
)

/** One prompt per process. A denial must not ask again on every episode. */
private var askedCastNotificationPermission = false

/**
 * Full-bleed anime player with custom chrome:
 * immersive fullscreen, quality + subtitle pickers, caption style, skip chips.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    title: String,
    episode: Int,
    sources: List<PlayableSource>,
    onRefreshSources: (suspend (PlayerRefreshContext) -> List<PlayableSource>)? = null,
    anilistId: Int = 0,
    titleHint: String? = null,
    loadAniSkip: suspend (malId: Int, episode: Int) -> List<AniSkipStamp> =
        { _, _ -> emptyList() },
    startPositionMs: Long = 0L,
    onClose: () -> Unit,
    onDismiss: () -> Unit = onClose,
    onToggleWatched: ((Int) -> Unit)? = null,
    onNextEpisode: (() -> Unit)? = null,
    /** Fire once past 65% so the next episode's CDN race is already warm. */
    onWarmNextEpisode: (suspend () -> Unit)? = null,
    /** Credits window: revalidate the next file and arm a standby host for this one. */
    onArmCredits: (suspend (playingHost: String) -> Unit)? = null,
    /**
     * As soon as playback is ready, probe a runner-up on a different host.
     * The returned list is already alive and prefetched, runner-up first.
     */
    onArmShadow: (suspend (playingHost: String, known: List<PlayableSource>) -> List<PlayableSource>)? = null,
    /**
     * Seed a disk/memory shadow after process death so mid-play CDN death
     * still hits [swapToShadow] before the READY arm race finishes.
     */
    onSeedShadow: (suspend () -> List<PlayableSource>)? = null,
    onProgress: ((positionMs: Long, durationMs: Long, skip: SkipTimes) -> Unit)? = null,
    totalEpisodes: Int = 1,
    watchedThrough: Int = 0,
    audio: String = "sub",
    isMovie: Boolean = false,
    onPickEpisode: ((Int) -> Unit)? = null,
    onPickAudio: ((String) -> Unit)? = null,
    episodeSlides: List<EpisodeSlide> = emptyList(),
    fallbackArt: String? = null,
    stageModifier: Modifier = Modifier,
    /**
     * 18h episode-host affinity seeds for the Quality / Sources sheet Race
     * wave. Without these the open-frame kick only knows the live host and
     * skips CDNs that fell out of the short HOLD window.
     */
    affinitySeedHosts: () -> List<String> = { emptyList() },
    affinitySeedProviders: () -> Map<String, String> = { emptyMap() },
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val displaySlides = site.anikitty.app.ui.components.rememberEnrichedEpisodeSlides(
        anilistId = anilistId,
        title = title,
        isMovie = isMovie,
        totalEpisodes = totalEpisodes,
        slides = episodeSlides,
        seriesCoverUrl = fallbackArt,
        titleHint = titleHint,
    )
    var error by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var chromeFocused by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var playAttempt by remember { mutableIntStateOf(0) }
    var playlist by remember(sources) { mutableStateOf(sources) }
    var sourceIndex by remember(playlist, playAttempt) { mutableIntStateOf(0) }
    /** Hosts that already failed this episode. The next failover skips them. */
    var deadHosts by remember(anilistId, episode) { mutableStateOf(emptySet<String>()) }
    /** Probed runner-up for this episode. Cleared when it takes over playback. */
    var shadowList by remember(anilistId, episode) { mutableStateOf<List<PlayableSource>>(emptyList()) }
    var shadowHost by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var shadowAt by remember(anilistId, episode) { mutableLongStateOf(0L) }
    var shadowArmedHost by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var refreshingSources by remember(anilistId, episode) { mutableStateOf(false) }
    var settleAfterResolve by remember(anilistId, episode, playAttempt) { mutableStateOf(false) }
    var recoveryNote by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var failoverGlass by remember(anilistId, episode) { mutableStateOf<PlayerFailoverGlassState?>(null) }
    var retriedSource by remember(sourceIndex, playlist) { mutableStateOf(false) }
    /** One offline hold retry — separate from [retriedSource] so RetrySame cannot spend it. */
    var offlineRetried by remember(anilistId, episode, sourceIndex) { mutableStateOf(false) }
    var skipTimes by remember { mutableStateOf(SkipTimes()) }
    var didSeekStart by remember { mutableStateOf(false) }
    var resumeAtMs by remember { mutableLongStateOf(startPositionMs) }
    /** True until the first successful resume seek or a user quality pick. */
    var allowHistoryFallback by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf(PlayerMenuPage.None) }
    /** When true, Quality sheet leads with Sources (opened from the Source chip). */
    var sourcePanelFocus by remember { mutableStateOf(false) }
    LaunchedEffect(panel) {
        if (panel != PlayerMenuPage.Quality) sourcePanelFocus = false
    }
    var episodeJumpFocus by remember { mutableStateOf(false) }
    var immersive by remember { mutableStateOf(true) }
    var resizeMode by remember {
        mutableIntStateOf(
            context.getSharedPreferences("anikitty_player", 0)
                .getInt("resize_mode", AspectRatioFrameLayout.RESIZE_MODE_FIT),
        )
    }
    var subStyle by remember {
        mutableStateOf(
            loadSubStyle(context.getSharedPreferences("anikitty_player", 0)),
        )
    }
    var subsEnabled by remember { mutableStateOf(true) }
    var selectedTextId by remember { mutableStateOf("auto") }
    var textOptions by remember { mutableStateOf<List<TextOption>>(emptyList()) }
    var selectedVideoId by remember { mutableStateOf("auto") }
    var renderedHeight by remember { mutableIntStateOf(0) }
    var videoOptions by remember { mutableStateOf<List<VideoOption>>(emptyList()) }
    var selectedAudioId by remember { mutableStateOf("auto") }
    var audioOptions by remember { mutableStateOf<List<AudioOption>>(emptyList()) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val playerPrefs = remember { context.getSharedPreferences("anikitty_player", 0) }
    /** Skip intros, outros, and previews automatically once their marker is active. */
    var autoSkip by remember { mutableStateOf(playerPrefs.getBoolean("auto_skip", false)) }
    /** One-time hint explaining the seek/volume/brightness touch gestures. */
    val gestureHintEligible = !isTelevision()
    var showGestureHint by remember {
        mutableStateOf(gestureHintEligible && !playerPrefs.getBoolean("gesture_hint_seen", false))
    }
    var unlockCoachShown by remember { mutableStateOf(false) }
    var wasControlsLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember {
        mutableFloatStateOf(playerPrefs.getFloat("playback_speed", 1f).coerceIn(0.5f, 2f))
    }
    var volumeBoost by remember {
        mutableIntStateOf(playerPrefs.getInt("volume_boost", 0).coerceIn(0, 3))
    }
    val loudnessHold = remember { LoudnessHold() }
    var autoNext by remember { mutableStateOf(playerPrefs.getBoolean("auto_next", true)) }
    var holdBoost by remember { mutableStateOf(false) }
    /** A center hold already used this gesture, so the play disc must not toggle on release. */
    var swallowCenterClick by remember { mutableStateOf(false) }
    var gestureHud by remember { mutableStateOf<GestureHud?>(null) }
    var gestureDragging by remember { mutableStateOf(false) }
    var controlsLocked by remember { mutableStateOf(false) }
    LaunchedEffect(controlsLocked) {
        if (wasControlsLocked && !controlsLocked && gestureHintEligible && !unlockCoachShown) {
            showGestureHint = true
            unlockCoachShown = true
        }
        wasControlsLocked = controlsLocked
    }
    /** Signed seek HUD total — stacks on rapid double-taps (e.g. +20s). */
    var seekFlashMs by remember { mutableLongStateOf(0L) }
    var buffering by remember { mutableStateOf(false) }
    var isCasting by remember { mutableStateOf(false) }
    var castHint by remember { mutableStateOf<String?>(null) }
    /** A Chromecast is up, but the episode stream was not ready to load yet. */
    var castPending by remember { mutableStateOf(false) }
    /** Upstream playlist peek finished while Cast was still Connecting. */
    var castWarmReady by remember { mutableStateOf(false) }
    /** The current session already loaded this source, so a later callback does not restart it. */
    var castAttachStarted by remember { mutableStateOf(false) }
    /** Identity of the load already sent. A quality, audio, or failover change replaces it. */
    var castLoadedKey by remember { mutableStateOf<String?>(null) }
    /** Playhead passed to the last cast load. A saved resume that arrives later can move past it. */
    var castSentPositionMs by remember { mutableLongStateOf(-1L) }
    var castPlayheadRequested by remember { mutableStateOf(false) }
    /** The receiver clock still belongs to the previous episode. */
    var castClockStale by remember { mutableStateOf(false) }
    /** Bumped when a load starts before the receiver client exists, so attach retries. */
    var castClientRetry by remember { mutableIntStateOf(0) }
    /** One automatic re-load per episode: the first cast attempt often races the receiver. */
    var castLoadRetry by remember { mutableIntStateOf(0) }
    /** Wall clock of the last Cast seek — suppresses trickle during seek rebuffer. */
    var castSeekArmedAt by remember { mutableLongStateOf(0L) }
    var phoneSeekArmedAt by remember { mutableLongStateOf(0L) }
    /** Age of the active phone trickle-stall window; −1 when idle or seek grace. */
    var phoneTrickleStallAgeMs by remember { mutableLongStateOf(-1L) }
    /** Cast trickle-stall age for glass budget; cleared on cast seek grace / pending. */
    var castTrickleStallAgeMs by remember { mutableLongStateOf(-1L) }
    /** The receiver client never appeared. Further retries stay off and the phone plays. */
    var castClientGaveUp by remember { mutableStateOf(false) }
    /**
     * This screen joined a receiver already playing this episode — keep for the
     * whole session so a late startPositionMs cannot seek the live TV.
     */
    var castJoinedLive by remember { mutableStateOf(false) }
    /**
     * One-shot mid-cast adopt: Auto may keep a locked TV once, then clear so
     * later network reclamps still fire. Independent of [castJoinedLive].
     */
    var castJoinLiveMidCast by remember { mutableStateOf(false) }
    /** Last Quality chip that paid for a full mid-cast reload — net ceiling-only bumps differ. */
    var castLastMidCastVideoId by remember(anilistId, episode) {
        mutableStateOf(selectedVideoId)
    }
    val castAlive = remember { AtomicBoolean(true) }
    val castLoadHooks = remember { AtomicReference<CastLoadHooks?>(null) }
    /** Bumped each loadOntoCast so a stale warm+load cannot overwrite a newer playhead. */
    val castLoadOntoGen = remember { AtomicInteger(0) }
    // Next-episode UX: soft offer near the end, then 10s autoplay once ended.
    var nearEndDismissed by remember(episode) { mutableStateOf(false) }
    var playbackEnded by remember(episode) { mutableStateOf(false) }
    var autoplayCancelled by remember(episode) { mutableStateOf(false) }
    var autoplaySecLeft by remember(episode) { mutableIntStateOf(AUTOPLAY_COUNTDOWN_SEC) }
    var nextTriggered by remember(episode) { mutableStateOf(false) }
    /** 0 off, positive minutes, -1 pause when this episode ends. */
    var sleepChoice by remember { mutableIntStateOf(0) }
    var sleepArmedAt by remember { mutableLongStateOf(0L) }
    var sleepTick by remember { mutableIntStateOf(0) }
    var sleepNote by remember { mutableStateOf<String?>(null) }

    val source = playlist.getOrNull(sourceIndex)
    /** Bumps so Sources LEAD/HOT/DOWN recompose when probe samples land. */
    var hostHealthTick by remember { mutableIntStateOf(0) }
    val latestPlaylist by rememberUpdatedState(playlist)
    val latestShadowHost by rememberUpdatedState(shadowHost)
    val latestShadowAt by rememberUpdatedState(shadowAt)
    LaunchedEffect(panel, source?.url, shadowHost) {
        if (panel != PlayerMenuPage.Quality) return@LaunchedEffect
        // Keep Sources RTT live while the glass sheet is open — LEAD / STANDBY
        // badges must not freeze on the open-frame snapshot. On-sheet playlist
        // CDNs beat binge affinity seeds so sibling mirrors get LEAD · ms;
        // affinity fills leftover slots only.
        hostHealthTick++
        while (true) {
            val playlistHosts = glassSourceProbeHosts(
                urls = latestPlaylist.map { it.url },
                extraHost = latestShadowHost,
            )
            val playingHost = playableHost(source?.url.orEmpty())
            val mappedCdn = glassSourcesMappedCdn(source?.serverName) {
                PlaybackHostHealth.providerCdnHost(it)
            }
            val shadowAgeMs = when {
                latestShadowHost.isNullOrBlank() || latestShadowAt <= 0L -> -1L
                else -> System.currentTimeMillis() - latestShadowAt
            }
            val preferred = glassSourcesPreferredHost(
                playingHost = playingHost,
                playingLatencyMs = PlaybackHostHealth.latencyMs(playingHost),
                mappedCdn = mappedCdn,
                mappedLatencyMs = mappedCdn?.let { PlaybackHostHealth.latencyMs(it) },
                playlistHosts = playlistHosts,
                affinityHosts = affinitySeedHosts(),
                shadowHost = latestShadowHost,
                shadowStandbyAgeMs = shadowAgeMs,
                scoreOf = { PlaybackHostHealth.score(it) },
            )
            HostHealthProbe.kickRemembered(
                preferredHost = preferred,
                playlistHosts = playlistHosts,
                seedHosts = affinitySeedHosts(),
                seedProviders = affinitySeedProviders(),
            )
            delay(2_400L)
            hostHealthTick++
        }
    }
    // Provider sidecars first; SubtitleLibrary.peek fills gaps so warm
    // prefetches paint before a cold CDN listing arrives.
    var librarySubtitles by remember(anilistId, episode) {
        mutableStateOf(
            mergeSubtitleTracks(
                source?.subtitles.orEmpty(),
                site.anikitty.app.data.servers.SubtitleLibrary.peek(anilistId, episode).orEmpty(),
            ),
        )
    }
    var captionsLoading by remember(anilistId, episode) { mutableStateOf(false) }
    val downloadDao = remember {
        (context.applicationContext as AnikittyApp).database.episodeDownloadDao()
    }
    var savedRow by remember(anilistId, episode) { mutableStateOf<EpisodeDownloadEntity?>(null) }
    var downloadSeen by remember(anilistId, episode) { mutableStateOf(false) }
    LaunchedEffect(anilistId, episode) {
        downloadDao.observe(anilistId, episode).collect { row ->
            savedRow = row
            downloadSeen = true
        }
    }
    val sourceKeyNow = source?.let(::sourceKey)
    var sessionStartedOffline by remember(anilistId, episode, sourceKeyNow) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(downloadSeen, anilistId, episode, sourceKeyNow) {
        if (!downloadSeen || source == null || sessionStartedOffline != null) return@LaunchedEffect
        val saved = savedRow?.toSaved()
        sessionStartedOffline = saved != null &&
            savedMatches(saved, source) &&
            saved.phase == DownloadPhase.READY &&
            (saved.hls || savedLocalFile(source, saved) != null)
    }
    LaunchedEffect(savedRow?.url, savedRow?.phase, source?.url) {
        val row = savedRow ?: return@LaunchedEffect
        val current = source ?: return@LaunchedEffect
        val saved = row.toSaved()
        if (!shouldRefreshSavedUrl(current, saved)) return@LaunchedEffect
        downloadDao.refreshReadyFileUrl(
            anilistId = row.anilistId,
            episode = row.episode,
            sourceKey = row.sourceKey,
            url = current.url,
            headersJson = encodeHeaders(current.headers),
        )
    }
    val playbackSaved = if (downloadSeen && sessionStartedOffline != null && source != null) {
        playbackSavedEpisode(source, savedRow?.toSaved(), sessionStartedOffline == true)
    } else {
        null
    }
    val playbackReady = sessionStartedOffline != null
    val downloadScope = rememberCoroutineScope()
    val download = if (anilistId > 0) {
        source?.let { current ->
            downloadStatus(
                current,
                savedRow?.toSaved(),
                playingHost = PlaybackHostHealth.playingHost(),
            )
        }
    } else {
        null
    }
    var castUnavailable by remember { mutableStateOf(CastStartup.reason) }
    var castHelper by remember { mutableStateOf<CastSessionHelper?>(null) }
    // Helper null while CastContext is still booting is "starting", not unavailable.
    val castRouteReason = when {
        castUnavailable != null -> castUnavailable
        castHelper == null -> CAST_STILL_STARTING
        else -> null
    }
    DisposableEffect(Unit) {
        val stop = CastStartup.listen { next ->
            castUnavailable = next
            if (next == null && castHelper == null) {
                castHelper = CastLifetime.obtain(context.applicationContext)
            }
        }
        onDispose(stop)
    }
    val requestNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            Log.i("AniKittyCast", "Notification permission granted")
        } else {
            Log.w("AniKittyCast", "Notification permission denied")
            castHint = "Notifications are off, so the Cast notice may stay hidden"
        }
    }
    // Ask once CastContext is ready — never on the first Cast tap. A permission
    // dialog over that tap used to kill the first handoff.
    fun ensureCastNotifications() {
        if (Build.VERSION.SDK_INT < 33 || askedCastNotificationPermission) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        askedCastNotificationPermission = true
        requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(castHelper) {
        if (castHelper != null) ensureCastNotifications()
    }

    val television = isTelevision()
    // Phone always uses AniFusePlayerChrome theater — never the old page shell.
    var phoneTheater by remember { mutableStateOf(true) }
    val theater = playerOpensInTheater(television, phoneTheater)
    fun leaveTheater() {
        onClose()
    }
    fun enterTheater() {
        phoneTheater = true
    }
    val menuFocusGate = remember(panel) {
        if (television && panel != PlayerMenuPage.None) MenuFocusGate() else null
    }
    /** Inline video chrome. A tap reveals it; playing hides it again. */
    var stageChrome by remember(episode) { mutableStateOf(false) }
    var showAudioSwitch by remember { mutableStateOf(false) }
    LaunchedEffect(audio, source?.audioLanguage) {
        if (audioSwitchLabel(audio, source?.audioLanguage) == null) {
            showAudioSwitch = false
            return@LaunchedEffect
        }
        showAudioSwitch = true
        delay(12_000)
        showAudioSwitch = false
    }
    LaunchedEffect(stageChrome, playing, theater) {
        if (!stageChrome || !playing || theater) return@LaunchedEffect
        delay(2_800)
        stageChrome = false
    }
    var muted by remember { mutableStateOf(false) }

    fun closePanelOrExit() {
        when (panel) {
            PlayerMenuPage.None -> leaveTheater()
            PlayerMenuPage.Root -> panel = PlayerMenuPage.None
            else -> panel = PlayerMenuPage.Root
        }
    }

    val backBridge = remember { StageBackBridge() }
    var playerBackPose by remember { mutableStateOf(StageBackPose.Rest) }
    backBridge.slide = panel == PlayerMenuPage.None && !theater
    backBridge.reduced = prefersReducedMotion()
    backBridge.onPose = { playerBackPose = it }
    backBridge.onCommit = { closePanelOrExit() }
    backBridge.onHaptic = { KittyHaptics.perform(view, KittyHaptics.Kind.Confirm) }
    PredictiveBackHandler { events ->
        var edge = STAGE_EDGE_LEFT
        try {
            events.collect { event ->
                edge = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) {
                    STAGE_EDGE_RIGHT
                } else {
                    STAGE_EDGE_LEFT
                }
                val pose = if (backBridge.slide) {
                    stageBackPose(event.progress, edge, backBridge.reduced)
                } else {
                    StageBackPose.Rest
                }
                backBridge.onPose(pose)
            }
            backBridge.onHaptic()
            backBridge.onCommit()
        } finally {
            backBridge.onPose(StageBackPose.Rest)
        }
    }

    DisposableEffect(theater) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = playerRequestedOrientation(television, theater)
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.requestedOrientation =
                previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    DisposableEffect(activity) {
        val previous = activity?.window?.attributes?.screenBrightness ?: -1f
        onDispose {
            val host = activity ?: return@onDispose
            host.window.attributes = host.window.attributes.apply { screenBrightness = previous }
        }
    }

    DisposableEffect(immersive, activity, view) {
        val window = activity?.window
        if (window == null) {
            onDispose { }
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, view)
            if (immersive && theater) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            onDispose {
                // Keep edge-to-edge (MainActivity.enableEdgeToEdge); only restore bars.
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val playbackSource = source?.let { sourceForPlayback(it, playbackSaved) }
    val playbackLocal = playbackSource?.url?.let { url ->
        url.startsWith("file:") || url.startsWith("android.resource:") || url.startsWith("content:")
    } == true
    val playbackHlsOffline = source != null && usesHlsCache(source, playbackSaved)
    // The player lives for the episode. A dead CDN swaps the media item in
    // this instance so the surface, audio session, and playhead stay put.
    val playerBundle = remember(
        anilistId,
        episode,
        playAttempt,
        playbackReady,
        playbackLocal,
        playbackHlsOffline,
        if (playbackHlsOffline) playbackSaved?.hlsStreams else null,
    ) {
        if (!playbackReady) return@remember null
        val pipeline = PlaybackPipeline()
        playbackSource?.let(pipeline::apply)
        val topFactory = when {
            playbackLocal -> DefaultDataSource.Factory(context)
            playbackHlsOffline -> cacheDataSourceFactory(context, anilistId, episode, pipeline.strip)
            else -> pipeline.strip
        }
        // Network-class + Race-dock RTT ladder — Wi‑Fi climbs fast; metered
        // holds more buffer and seeds a lower rung. Media3 requires
        // minBufferMs >= bufferForPlaybackAfterRebufferMs / bufferForPlaybackMs.
        val network = abrNetworkClassFor(context)
        val openHost = playableHost(playbackSource?.url.orEmpty())
        val openRtt = openHost.takeIf { it.isNotBlank() }
            ?.let { PlaybackHostHealth.latencyMs(it) }
        val buffers = abrLoadControlMs(network, openRtt)
        val loadTargets = java.util.concurrent.atomic.AtomicReference(buffers)
        val loadControl = LiveAbrLoadControl(loadTargets)
        val metrics = context.resources.displayMetrics
        val prefsSeed = context.getSharedPreferences("anikitty_player", 0)
            .getInt("last_video_bitrate", 1_500_000)
        val seedBitrate = abrSeedBitrate(prefsSeed, network)
        val innerBandwidth = DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(seedBitrate.toLong())
            .build()
        val bandwidth = ReseedableBandwidthMeter(innerBandwidth)
        val windows = abrAdaptiveWindows(network, openRtt)
        val adaptive = AdaptiveTrackSelection.Factory(
            windows.minDurationForQualityIncreaseMs,
            windows.maxDurationForQualityDecreaseMs,
            windows.minDurationToRetainAfterDiscardMs,
            windows.bandwidthFraction,
        )
        val selector = DefaultTrackSelector(context, adaptive).apply {
            // Device locale is the default preference. A Danish phone then keeps
            // the Japanese DEFAULT rendition on a shared sub/dub master.
            // The viewport keeps a phone from requesting a 4K rung it cannot show.
            parameters = buildUponParameters()
                .setViewportSize(metrics.widthPixels, metrics.heightPixels, true)
                .setPreferredAudioLanguage(requestedAudioLanguage(audio))
                .setPreferredTextLanguage("en")
                .setSelectUndeterminedTextLanguage(true)
                .build()
        }
        val exo = ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(topFactory)
                    .setLoadErrorHandlingPolicy(FastFailLoadPolicy()),
            )
            .setLoadControl(loadControl)
            .setTrackSelector(selector)
            .setBandwidthMeter(bandwidth)
            .setAudioAttributes(movieAudioAttributes(), /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                playbackParameters = PlaybackParameters(playbackSpeed)
            }
        PlayerBundle(exo, selector, pipeline, bandwidth, network, loadControl)
    }
    val player = playerBundle?.player
    val trackSelector = playerBundle?.trackSelector
    val bandwidthMeter = playerBundle?.bandwidth
    // Build-time network shapes LoadControl / adaptive factory once. Live
    // class tracks Wi‑Fi ↔ cell mid-episode so the ceiling can rebind without
    // rebuilding ExoPlayer.
    var liveAbrNetwork by remember(playerBundle) {
        mutableStateOf(playerBundle?.network ?: AbrNetworkClass.Wifi)
    }
    val abrNetwork = liveAbrNetwork
    // The video is already playing. Captions arrive on their own and are added
    // without building a new player.
    var ccPhase by remember(anilistId, episode) {
        mutableStateOf(SubtitleAttachPhase.Idle)
    }
    LaunchedEffect(anilistId, episode, source?.url) {
        val provider = source?.subtitles.orEmpty()
        // Preserve peek null (unknown) vs empty (known miss) — do not .orEmpty() first.
        val peeked = SubtitleLibrary.peek(anilistId, episode)
        librarySubtitles = captionsAfterPeek(provider, peeked)
        if (shouldFetchLibraryCaptions(peeked, anilistId, episode)) {
            captionsLoading = true
            ccPhase = SubtitleAttachPhase.Fetch
            val beforeUrls = librarySubtitles.map { it.url }
            val fetched = libraryCaptionsOrEmpty(anilistId, episode)
            val merged = mergeSubtitleTracks(provider, fetched)
            librarySubtitles = merged
            captionsLoading = false
            // Ready when the listing did not grow — attach will not restart.
            ccPhase = subtitleAttachPhaseAfterFetch(beforeUrls, merged)
        } else {
            captionsLoading = false
            if (librarySubtitles.isEmpty()) ccPhase = SubtitleAttachPhase.Idle
        }
    }
    // After a CDN failover, cap ABR briefly so the new host is not judged by
    // the previous pipe's bitrate estimate. Key the effect on the CDN host —
    // same-host quality/playlist URL swaps must not cancel a mid-flight soft
    // release and leave maxVideoBitrate stuck for the rest of the episode.
    var bitrateCappedForHost by remember(anilistId, episode) { mutableStateOf<String?>(null) }
    var abrPhase by remember(anilistId, episode) { mutableStateOf(AbrFailoverPhase.Idle) }
    // refreshingSources / settleAfterResolve are hoisted above this Cap effect.

    // Mid-episode Wi‑Fi ↔ metered/cell — maxVideoBitrate without rebuilding
    // ExoPlayer. Ceiling only (no estimate reseed) so LTE can still downswitch.
    // Skip while AbrFailover Cap/Soft/Climb owns the ladder; when Idle again,
    // re-apply from the live class.
    DisposableEffect(playerBundle) {
        if (playerBundle == null) return@DisposableEffect onDispose {}
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return@DisposableEffect onDispose {}
        val main = Handler(Looper.getMainLooper())
        val callback = object : ConnectivityManager.NetworkCallback() {
            private fun refresh() {
                // Always sample; mutableState no-ops when the class is unchanged.
                main.post { liveAbrNetwork = abrNetworkClassFor(context) }
            }
            override fun onAvailable(network: Network) = refresh()
            override fun onLost(network: Network) = refresh()
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) = refresh()
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
            main.removeCallbacksAndMessages(null)
        }
    }
    LaunchedEffect(liveAbrNetwork, abrPhase, trackSelector, bandwidthMeter, playerBundle) {
        val selector = trackSelector ?: return@LaunchedEffect
        val meter = bandwidthMeter ?: return@LaunchedEffect
        if (!abrNetworkLiveRebindAllowed(abrPhase)) return@LaunchedEffect
        // Drop any Cap/Soft leftover force; live path never pins the estimate.
        // Ceiling is a fixed network-class cap — not last_video_bitrate (ratchet).
        meter.clearReseed()
        val ceiling = abrNetworkLiveMaxVideoBitrate(liveAbrNetwork)
        selector.parameters = selector.parameters.buildUpon()
            .setMaxVideoBitrate(ceiling)
            .build()
        // Live buffer profile — Wi‑Fi ↔ cell mid-episode without rebuilding Exo.
        val openHost = playableHost(source?.url.orEmpty())
        val openRtt = openHost.takeIf { it.isNotBlank() }
            ?.let { PlaybackHostHealth.latencyMs(it) }
        playerBundle?.loadControl?.rebind(abrLoadControlMs(liveAbrNetwork, openRtt))
    }
    var previousLiveAbrNetwork by remember(anilistId, episode) {
        mutableStateOf(liveAbrNetwork)
    }
    LaunchedEffect(liveAbrNetwork, abrPhase, trackSelector, bandwidthMeter) {
        val selector = trackSelector ?: return@LaunchedEffect
        val prev = previousLiveAbrNetwork
        previousLiveAbrNetwork = liveAbrNetwork
        if (!abrFailoverShouldReclampCeiling(prev, liveAbrNetwork, abrPhase)) {
            return@LaunchedEffect
        }
        val seed = playerPrefs.getInt("last_video_bitrate", 1_500_000)
        val rung = when (abrPhase) {
            AbrFailoverPhase.Cap -> abrFailoverCapBitrate(seed)
            AbrFailoverPhase.Soft -> abrFailoverReleaseBitrate(seed)
            AbrFailoverPhase.Climb -> abrFailoverClimbBitrate(seed)
            AbrFailoverPhase.Idle -> return@LaunchedEffect
        }
        val reclamped = abrFailoverCappedBitrate(rung, liveAbrNetwork)
        bandwidthMeter?.reseed(reclamped.toLong().coerceAtLeast(100_000L))
        selector.parameters = selector.parameters.buildUpon()
            .setMaxVideoBitrate(reclamped)
            .build()
    }

    val playbackHost = playableHost(playbackSource?.url.orEmpty())
    val latestVideoId by rememberUpdatedState(selectedVideoId)
    val latestVideoOptions by rememberUpdatedState(videoOptions)
    val latestAbrNetwork by rememberUpdatedState(liveAbrNetwork)
    val latestRefreshingSources by rememberUpdatedState(refreshingSources)
    val latestSettleAfterResolve by rememberUpdatedState(settleAfterResolve)
    LaunchedEffect(playbackHost, trackSelector, bandwidthMeter) {
        val selector = trackSelector ?: return@LaunchedEffect
        val meter = bandwidthMeter
        if (playbackHost.isBlank()) return@LaunchedEffect
        val previousHost = bitrateCappedForHost
        val first = previousHost == null
        bitrateCappedForHost = playbackHost
        if (first) return@LaunchedEffect
        try {
            if (!abrFailoverShouldReseed(previousHost, playbackHost)) {
                // Selector/meter rebuild on the same host cancelled any in-flight
                // soft-cap delay — clear stuck Cap estimate, but keep the live
                // network ceiling. Blind MAX would wipe cell/metered for the
                // rest of the episode while abrPhase stays Idle (no rebind).
                meter?.clearReseed()
                val ceiling = abrNetworkLiveMaxVideoBitrate(latestAbrNetwork)
                selector.parameters = selector.parameters.buildUpon()
                    .setMaxVideoBitrate(ceiling)
                    .build()
                return@LaunchedEffect
            }
            val seed = playerPrefs.getInt("last_video_bitrate", 1_500_000)
            // Race dock / resolve may already know this CDN is hot — do not
            // punish a proven pipe with a full Cap dwell from the dead host.
            val hostRtt = PlaybackHostHealth.latencyMs(playbackHost)
            fun applyCapHold() {
                val cap = abrFailoverCappedBitrate(
                    abrFailoverCapBitrate(seed),
                    latestAbrNetwork,
                )
                abrPhase = AbrFailoverPhase.Cap
                meter?.reseed(cap.toLong().coerceAtLeast(100_000L))
                selector.parameters = selector.parameters.buildUpon()
                    .setMaxVideoBitrate(cap)
                    .build()
            }
            // ShadowOnly / refresh flips playlist host before URI settles —
            // stay Cap until overlay + settle latch clear (hot RTT too).
            suspend fun awaitSettleRelease(): Boolean {
                while (
                    abrFailoverHoldThroughSettle(
                        latestRefreshingSources,
                        latestSettleAfterResolve,
                    )
                ) {
                    applyCapHold()
                    delay(ABR_SETTLE_POLL_MS)
                    if (trackSelector !== selector) return false
                }
                return true
            }
            if (!abrFailoverSkipCap(hostRtt)) {
                // Cap clamp at Cap start — Soft/Climb re-read latestAbrNetwork
                // after each delay so metered mid-ladder does not keep Wi-Fi rungs.
                applyCapHold()
                delay(abrFailoverHoldMs(seed, hostRtt))
                if (trackSelector !== selector) return@LaunchedEffect
            }
            // SkipCap still waits here when ShadowOnly settle holds the dead URI.
            if (!awaitSettleRelease()) return@LaunchedEffect
            // Soft release, then a second climb — uncapping immediately thrash-climbs
            // on a cold meter after a CDN swap. Clamp under the live network ceiling.
            abrPhase = AbrFailoverPhase.Soft
            val soft = abrFailoverCappedBitrate(
                abrFailoverReleaseBitrate(seed),
                latestAbrNetwork,
            )
            meter?.reseed(soft.toLong().coerceAtLeast(100_000L))
            selector.parameters = selector.parameters.buildUpon()
                .setMaxVideoBitrate(soft)
                .build()
            delay(abrFailoverReleaseHoldMs(hostRtt))
            if (trackSelector !== selector) return@LaunchedEffect
            if (!awaitSettleRelease()) return@LaunchedEffect
            abrPhase = AbrFailoverPhase.Climb
            val climb = abrFailoverCappedBitrate(abrFailoverClimbBitrate(seed), latestAbrNetwork)
            meter?.reseed(climb.toLong().coerceAtLeast(100_000L))
            selector.parameters = selector.parameters.buildUpon()
                .setMaxVideoBitrate(climb)
                .build()
            delay(abrFailoverClimbHoldMs(hostRtt))
            if (trackSelector !== selector) return@LaunchedEffect
            if (!awaitSettleRelease()) return@LaunchedEffect
            if (trackSelector === selector) {
                meter?.clearReseed()
                // End on the live network ceiling — never blind MAX on cell.
                val ceiling = abrNetworkLiveMaxVideoBitrate(latestAbrNetwork)
                selector.parameters = selector.parameters.buildUpon()
                    .setMaxVideoBitrate(ceiling)
                    .build()
            }
        } finally {
            // Cancel mid-ladder or natural end — never leave a stale ABR pill.
            abrPhase = AbrFailoverPhase.Idle
            // Cap/Soft/Climb only touches bitrate. Re-stamp MaxVideoSize so a
            // locked height survives the host swap (bitrate buildUpon alone is
            // not enough if tracks rematched into Auto mid-ladder).
            val locked = latestVideoId
            val selectorNow = trackSelector
            if (selectorNow != null && locked != "auto") {
                applyVideoSelection(selectorNow, locked, latestVideoOptions)
            }
        }
    }
    var castMediaCommitted by remember { mutableStateOf(false) }
    LaunchedEffect(castHelper, castAttachStarted, castPending, isCasting) {
        if (isCasting) {
            castMediaCommitted = true
            return@LaunchedEffect
        }
        if (!castAttachStarted && !castPending) {
            castMediaCommitted = false
            return@LaunchedEffect
        }
        while (true) {
            val ready = castHelper?.hasMediaCommitted() == true
            castMediaCommitted = ready
            if (ready) return@LaunchedEffect
            delay(50)
        }
    }
    // Do NOT key quiet inputs — cast-end would SoftReplace the pre-cast READY
    // item before playlist setMediaItem. Gate only; bake captions on apply.
    LaunchedEffect(player, librarySubtitles, playbackSource?.url) {
        val applyMedia = castPhoneShouldApplyMedia(
            casting = isCasting,
            handoff = castAttachStarted && !isCasting && !castClientGaveUp,
            pending = castPending && !castClientGaveUp,
            receiverReady = castMediaCommitted,
        )
        val exo = player ?: return@LaunchedEffect
        val tracks = librarySubtitles
        if (tracks.isEmpty()) {
            // Library fetch still in flight — keep CC · WARM; do not wipe Fetch.
            if (ccPhase != SubtitleAttachPhase.Fetch) {
                ccPhase = SubtitleAttachPhase.Idle
            }
            return@LaunchedEffect
        }
        var expectedUri = playbackSource?.url ?: return@LaunchedEffect
        if (
            !castPhoneCaptionAttachAllowed(
                applyMedia = applyMedia,
                liveUri = exo.currentMediaItem?.localConfiguration?.uri?.toString(),
                wantUrl = expectedUri,
            )
        ) {
            ccPhase = subtitleAttachPhaseAfterSkip(hadTracks = true, current = ccPhase)
            return@LaunchedEffect
        }
        val configs = tracks.mapIndexedNotNull { index, track ->
            subtitleConfig(track, default = index == 0)
        }
        if (configs.isEmpty()) {
            if (ccPhase != SubtitleAttachPhase.Fetch) {
                ccPhase = SubtitleAttachPhase.Idle
            }
            return@LaunchedEffect
        }
        val nextUris = configs.map { it.uri.toString() }
        // Attach as soon as buffering/ready — 2s ceiling, not a 6s READY wait.
        // Stay in the loop while IDLE; prepare() often starts IDLE for a beat.
        var guard = 0
        while (guard < SUBTITLE_ATTACH_MAX_POLLS && !subtitleAttachMayProceed(exo.playbackState)) {
            delay(SUBTITLE_ATTACH_POLL_MS)
            guard++
        }
        var rearms = 0
        while (true) {
            // Re-read after the poll — a pre-poll snapshot can soft-replace a dead
            // CDN URI back into the player after a successful failover.
            val live = exo.currentMediaItem ?: run {
                ccPhase = SubtitleAttachPhase.Idle
                return@LaunchedEffect
            }
            val liveUri = live.localConfiguration?.uri?.toString()
            val already = live.localConfiguration?.subtitleConfigurations.orEmpty()
                .map { it.uri.toString() }
            val action = subtitleAttachAction(
                expectedUri = expectedUri,
                liveUri = liveUri,
                liveItemPresent = true,
                existingUris = already,
                nextUris = nextUris,
                playbackState = exo.playbackState,
                itemIndex = exo.currentMediaItemIndex,
                mediaItemCount = exo.mediaItemCount,
            )
            when (action) {
                SubtitleAttachAction.None -> {
                    // Bake-in already carried captions — clear CC · WARM.
                    subtitleAttachPhaseAfterAction(action, ccPhase)?.let { ccPhase = it }
                    return@LaunchedEffect
                }
                SubtitleAttachAction.ReArm -> {
                    if (rearms >= SUBTITLE_ATTACH_MAX_REARMS) {
                        ccPhase = SubtitleAttachPhase.Idle
                        return@LaunchedEffect
                    }
                    val nextExpected = subtitleAttachUriKey(liveUri)
                    if (nextExpected.isEmpty()) {
                        ccPhase = SubtitleAttachPhase.Idle
                        return@LaunchedEffect
                    }
                    ccPhase = subtitleAttachPhaseDuringRearm(ccPhase)
                    expectedUri = nextExpected
                    rearms++
                    continue
                }
                SubtitleAttachAction.SoftReplace,
                SubtitleAttachAction.HardReload,
                -> {
                    subtitleAttachPhaseAfterAction(action, ccPhase)?.let { ccPhase = it }
                    val resume = exo.playWhenReady
                    playbackSource?.let { playerBundle?.pipeline?.apply(it) }
                    val updated = live.buildUpon().setSubtitleConfigurations(configs).build()
                    when (action) {
                        SubtitleAttachAction.SoftReplace ->
                            exo.replaceMediaItem(exo.currentMediaItemIndex, updated)
                        SubtitleAttachAction.HardReload -> {
                            exo.setMediaItem(updated, false)
                            exo.prepare()
                            exo.playWhenReady = resume
                        }
                        else -> Unit
                    }
                    // Track groups can be empty for one tick after replace — re-assert
                    // the user's caption pick the same way Cast does after late sidecars.
                    trackSelector?.let { selector ->
                        applyTextSelection(selector, selectedTextId, textOptions, subsEnabled)
                    }
                    ccPhase = SubtitleAttachPhase.Ready
                    return@LaunchedEffect
                }
            }
        }
    }
    // Kaa uses one master for Sub and Dub, so the player is not rebuilt.
    // The preference still has to move onto the English or Japanese rendition.
    // A leftover in-file override outranks that preference, so Auto clears it.
    // ani.pm / Papa language lanes are muxed AAC without LANGUAGE tags — forcing
    // ja/en can leave the only audio track unselected (video-only) on some devices.
    LaunchedEffect(trackSelector, audio, selectedAudioId, source?.pngXor) {
        val selector = trackSelector ?: return@LaunchedEffect
        val next = selector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        if (source?.pngXor == true) {
            next.setPreferredAudioLanguage(null)
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        } else {
            next.setPreferredAudioLanguage(requestedAudioLanguage(audio))
            if (selectedAudioId == "auto") {
                next.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            }
        }
        selector.parameters = next.build()
    }
    val latestPlayer by rememberUpdatedState(player)
    // Transport rides CastPlayer once media is committed — settleReady alone
    // left mid-handoff scrubs on the phone while the TV already had the item.
    // castMediaCommitted is armed above (before caption attach) so SoftReplace
    // / HardReload share castPhoneShouldApplyMedia with playlist setMediaItem.
    val castTransportLive = castTransportOwnsPlayer(isCasting, castMediaCommitted)
    val activePlayer: Player? = if (castTransportLive) castHelper?.castPlayer else player
    val phoneQuietNow = castPhoneShouldStayQuiet(
        casting = isCasting,
        handoff = castAttachStarted && !isCasting && !castClientGaveUp,
        pending = castPending && !castClientGaveUp,
        receiverReady = castMediaCommitted,
    )
    // Mute only after the TV has a committed MediaItem — not during the
    // remoteMediaClient deferred-start poll.
    LaunchedEffect(player, phoneQuietNow) {
        if (!phoneQuietNow) return@LaunchedEffect
        runCatching {
            player?.pause()
            player?.playWhenReady = false
        }
        if (!isCasting) controlsVisible = true
    }
    val latestActive by rememberUpdatedState(activePlayer)
    val latestSources by rememberUpdatedState(playlist)
    val latestSourceIndex by rememberUpdatedState(sourceIndex)
    val latestTitle by rememberUpdatedState(title)
    val latestEpisode by rememberUpdatedState(episode)
    val latestStartPositionMs by rememberUpdatedState(startPositionMs)
    val latestAllowHistory by rememberUpdatedState(allowHistoryFallback)
    val playhead = remember { Playhead() }
    // Same player, next URL. setMediaItem(item, position) opens at the playhead
    // that existed when the previous CDN died, instead of preparing at zero
    // and hoping a later seek still has a duration. Quiet inputs are keys so
    // cast-end / receiver-ready flips re-apply (or skip) the live playlist URL.
    LaunchedEffect(
        player,
        playbackSource?.url,
        playbackSource?.headers,
        playbackSource?.gotakuObf,
        playbackSource?.flix,
        playbackSource?.hls,
        playbackSource?.subtitles,
        playbackHlsOffline,
        playbackSaved?.hlsStreams,
        isCasting,
        castAttachStarted,
        castPending,
        castMediaCommitted,
        castClientGaveUp,
    ) {
        val handoff = castAttachStarted && !isCasting && !castClientGaveUp
        val pending = castPending && !castClientGaveUp
        // Receiver-ready / settled cast — TV owns URL walks; dual apply races settle.
        if (
            !castPhoneShouldApplyMedia(
                casting = isCasting,
                handoff = handoff,
                pending = pending,
                receiverReady = castMediaCommitted,
            )
        ) {
            return@LaunchedEffect
        }
        val exo = player ?: return@LaunchedEffect
        val playing = playbackSource ?: return@LaunchedEffect
        val bundle = playerBundle ?: return@LaunchedEffect
        bundle.pipeline.apply(playing)
        // Cast-end re-apply: resumeAtMs may be 0 after the first seek — open
        // at the live playhead/position the receiver left, not episode start.
        val start = castPhoneApplyStartMs(
            resumeAtMs = resumeAtMs,
            positionMs = positionMs,
            playheadMs = playhead.ms,
        )
        val itemBuilder = MediaItem.Builder()
            .setUri(playing.url)
            .setMediaId("$anilistId:$episode")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(if (isMovie) "Movie" else "Episode $episode")
                    .setDisplayTitle(if (isMovie) title else "$title · Episode $episode")
                    .build(),
            )
        hlsStreamKeys(if (playbackHlsOffline) playbackSaved?.hlsStreams else null)
            .takeIf { it.isNotEmpty() }
            ?.let(itemBuilder::setStreamKeys)
        if (playing.hls || playing.url.contains(".m3u8", ignoreCase = true) || playing.gotakuObf != null) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        // Bake warm library sidecars into the first MediaItem — late replace
        // only covers tracks that arrive after prepare.
        val captionTracks = playbackSubtitleTracks(playing.subtitles, librarySubtitles)
        val configs = captionTracks.mapIndexedNotNull { index, track ->
            subtitleConfig(track, default = index == 0)
        }
        if (configs.isNotEmpty()) {
            itemBuilder.setSubtitleConfigurations(configs)
            // Baked into MediaItem — clear CC · WARM without waiting attach LE.
            if (ccPhase == SubtitleAttachPhase.Fetch) {
                ccPhase = SubtitleAttachPhase.Ready
            }
        }
        val quiet = castPhoneShouldStayQuiet(
            casting = isCasting,
            handoff = handoff,
            pending = pending,
            receiverReady = castMediaCommitted,
        )
        exo.setMediaItem(itemBuilder.build(), start)
        exo.prepare()
        exo.playWhenReady = !quiet
        if (start > 1_500L) {
            positionMs = start
            playhead.ms = start
        }
    }
    val playingOffline = source?.let { savedLocalFile(it, playbackSaved) } != null ||
        (source != null && usesHlsCache(source, playbackSaved))
    var wasOffline by remember(anilistId, episode) { mutableStateOf(false) }
    LaunchedEffect(playingOffline, playbackReady) {
        if (wasOffline && !playingOffline && playbackReady) {
            val live = maxOf(positionMs, playhead.ms)
            if (live > 1_500L) {
                resumeAtMs = live
                didSeekStart = false
            }
            // File→live (or HLS cache→edge) must re-arm a standby for the new host.
            shadowArmedHost = null
            offlineRetried = false
        }
        wasOffline = playingOffline
    }
    val latestPosition = playhead
    val latestOnNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestSkip by rememberUpdatedState(skipTimes)
    val latestLibrarySubtitles by rememberUpdatedState(librarySubtitles)
    val latestSubsEnabled by rememberUpdatedState(subsEnabled)
    val latestSelectedTextId by rememberUpdatedState(selectedTextId)
    val latestTextOptions by rememberUpdatedState(textOptions)
    val mutedNow = rememberUpdatedState(muted)

    fun syncCastSubtitles() {
        val helper = castHelper ?: return
        val enabled = latestSubsEnabled && latestSelectedTextId != "off"
        if (!enabled) {
            helper.applySubtitles(enabled = false)
            return
        }
        val pickId = latestSelectedTextId
        val auto = pickId == "auto"
        val option = when {
            auto -> latestTextOptions.firstOrNull { it.id != "off" && it.id != "auto" }
            else -> latestTextOptions.firstOrNull { it.id == pickId }
        }
        val matched = latestLibrarySubtitles.firstOrNull { track ->
            option != null && track.label.equals(option.label, ignoreCase = true)
        }
        // Auto means English first, matching the on-device track selector. A
        // label-only row (Signs, Forced) still stays label-only.
        val englishTrack = latestLibrarySubtitles.firstOrNull { track ->
            track.language?.trim()?.substringBefore('-')?.equals("en", ignoreCase = true) == true ||
                track.label.contains("english", ignoreCase = true)
        }
        val language = when {
            auto && englishTrack != null -> "en"
            else -> matched?.language?.trim()?.takeIf { it.isNotEmpty() }
                ?: languageFromTextOptionId(option?.id ?: pickId)
        }
        val label = if (auto && englishTrack != null) englishTrack.label else option?.label ?: matched?.label
        helper.applySubtitles(enabled = true, language = language, label = label)
    }

    fun pushMute() {
        val level = if (mutedNow.value) 0f else 1f
        castHelper?.heldVolume = level
        player?.volume = level
        castHelper?.castPlayer?.volume = level
        if (isCasting) castHelper?.setTvMuted(mutedNow.value)
    }

    fun goNextEpisode() {
        if (nextTriggered) return
        val next = latestOnNextEpisode ?: return
        nextTriggered = true
        next()
    }

    fun goPreviousEpisode() {
        if (nextTriggered || episode <= 1) return
        val pick = onPickEpisode ?: return
        nextTriggered = true
        autoplayCancelled = true
        pick(episode - 1)
    }

    SideEffect {
        val wasSuppressed = PlaybackSessions.suppressed
        PlaybackSessions.suppressed = isCasting
        PlaybackSessions.onSkipNext = { goNextEpisode() }
        PlaybackSessions.onSkipPrevious = { goPreviousEpisode() }
        PlaybackSessions.canSkipNext = onNextEpisode != null && !nextTriggered
        PlaybackSessions.canSkipPrevious = episode > 1 && onPickEpisode != null && !nextTriggered
        if (wasSuppressed != isCasting) PlaybackSessions.refresh()
    }

    var nearEndOffer by remember { mutableStateOf(false) }
    var shownSkip by remember { mutableStateOf<Pair<String, site.anikitty.app.data.skip.SkipInterval>?>(null) }
    var shelfMinutes by remember { mutableIntStateOf(-1) }
    var warmedNext by remember(anilistId, episode) { mutableStateOf(false) }
    var captionsWarmedNext by remember(anilistId, episode) { mutableStateOf(false) }
    var creditsArmed by remember(anilistId, episode) { mutableStateOf(false) }
    val latestWarmNext by rememberUpdatedState(onWarmNextEpisode)
    val latestArmCredits by rememberUpdatedState(onArmCredits)
    LaunchedEffect(
        positionMs,
        durationMs,
        warmedNext,
        captionsWarmedNext,
        creditsArmed,
        onNextEpisode,
        onArmCredits,
    ) {
        when (
            streamWarmAction(
                positionMs = positionMs,
                durationMs = durationMs,
                hasNext = onNextEpisode != null,
                nextWarmed = warmedNext,
                creditsArmed = creditsArmed,
                captionsWarmed = captionsWarmedNext,
            )
        ) {
            StreamWarmAction.None -> Unit
            StreamWarmAction.PrefetchCaptions -> {
                captionsWarmedNext = true
                if (anilistId <= 0) return@LaunchedEffect
                downloadScope.launch {
                    // Next + next+1 so a binge autoplay is never caption-dark twice.
                    runCatching { SubtitleLibrary.prefetch(anilistId, episode + 1) }
                    runCatching { SubtitleLibrary.prefetch(anilistId, episode + 2) }
                }
            }
            StreamWarmAction.ResolveNext -> {
                warmedNext = true
                captionsWarmedNext = true
                val warm = latestWarmNext ?: return@LaunchedEffect
                downloadScope.launch { runCatching { warm() } }
            }
            StreamWarmAction.ArmCredits -> {
                creditsArmed = true
                if (onNextEpisode != null) {
                    warmedNext = true
                    captionsWarmedNext = true
                }
                val arm = latestArmCredits ?: return@LaunchedEffect
                val host = playbackHost(source?.url.orEmpty())
                downloadScope.launch { runCatching { arm(host) } }
            }
        }
    }
    val playbackOwner = remember { Any() }
    val latestCasting by rememberUpdatedState(isCasting)
    val latestSourceUrl by rememberUpdatedState(source?.url)
    val castItemUrl = castHelper?.playingItem?.url
    val liveCasting = isCasting || (castHelper?.casting == true)
    LaunchedEffect(ready, source?.url, liveCasting, castItemUrl, playbackOwner) {
        if (!ready && !liveCasting) return@LaunchedEffect
        val host = downloadYieldPlayingHost(
            casting = liveCasting,
            localSourceUrl = source?.url,
            castItemUrl = castItemUrl,
        ) ?: return@LaunchedEffect
        PlaybackHostHealth.notePlaying(
            host,
            downloadYieldOwner(casting = liveCasting, localOwner = playbackOwner),
        )
    }
    DisposableEffect(playbackOwner) {
        onDispose {
            val helper = CastLifetime.current()
            val castingContinues = latestCasting || helper?.casting == true
            if (shouldClearLocalPlayingOnLeave(castingContinues)) {
                PlaybackHostHealth.clearPlaying(playbackOwner)
                // Failed cast may have stamped CastDownloadYieldOwner without a live session.
                if (helper?.casting != true) {
                    PlaybackHostHealth.clearPlaying(CastDownloadYieldOwner)
                }
            } else {
                val host = downloadYieldPlayingHost(
                    casting = true,
                    localSourceUrl = latestSourceUrl,
                    castItemUrl = helper?.playingItem?.url,
                )
                if (host != null) {
                    PlaybackHostHealth.notePlaying(host, CastDownloadYieldOwner)
                } else {
                    PlaybackHostHealth.clearPlaying(playbackOwner)
                    PlaybackHostHealth.clearPlaying(CastDownloadYieldOwner)
                }
            }
            SegmentShadow.clear(playbackOwner)
        }
    }
    val latestSeedShadow by rememberUpdatedState(onSeedShadow)
    LaunchedEffect(anilistId, episode, audio) {
        val seed = latestSeedShadow ?: return@LaunchedEffect
        if (anilistId <= 0 || episode <= 0) return@LaunchedEffect
        val armed = try {
            seed()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        if (armed.isEmpty()) return@LaunchedEffect
        // Don't clobber a fresher in-session arm.
        if (shadowList.isNotEmpty() && shadowHost != null) return@LaunchedEffect
        shadowList = armed
        shadowHost = playableHost(armed.first().url).ifBlank { null }
        shadowAt = System.currentTimeMillis()
    }
    val latestArmShadow by rememberUpdatedState(onArmShadow)
    // shadowArmedHost is a key so mid-refresh re-arm (null latch) re-probes.
    LaunchedEffect(
        ready,
        source?.url,
        anilistId,
        episode,
        playbackLocal,
        playingOffline,
        shadowArmedHost,
    ) {
        if (!ready || !liveShadowArmAllowed(playbackLocal, playingOffline)) return@LaunchedEffect
        val sourceUrl = source?.url.orEmpty()
        val host = shadowPlayingHost(sourceUrl, playbackLocal)
        // Arm-once key stays "local" for progressive; avoidHost is the saved CDN.
        val avoidHost = shadowArmAvoidHost(playbackLocal, sourceUrl, host)
        if (shadowArm(playbackReady = true, armedHost = shadowArmedHost, playingHost = host) != ShadowArm.Arm) {
            return@LaunchedEffect
        }
        val arm = latestArmShadow ?: return@LaunchedEffect
        delay(SHADOW_ARM_DELAY_MS)
        if (shadowPlayingHost(source?.url.orEmpty(), playbackLocal) != host) return@LaunchedEffect
        // Progressive file has no CDN mark — do not invent a "local" host score.
        // Mid-refresh re-arm must not un-sink the stall host (18h ok mark).
        if (
            host != LOCAL_SHADOW_HOST &&
            avoidHost.isNotEmpty() &&
            shadowArmMayNotePlayingHealthy(refreshingSources, settleAfterResolve)
        ) {
            PlaybackHostHealth.note(avoidHost, ok = true)
        }
        var armed = try {
            arm(avoidHost, latestSources)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        if (
            armed.isEmpty() &&
            shadowArmShouldRetryAfterEmptyProbe(playbackLocal, playingOffline)
        ) {
            var attempts = 0
            while (
                isActive &&
                attempts < shadowArmEmptyProbeRetryBudget() &&
                shadowPlayingHost(source?.url.orEmpty(), playbackLocal) == host
            ) {
                attempts++
                delay(shadowArmEmptyProbeRetryMs())
                armed = try {
                    arm(avoidHost, latestSources)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                if (armed.isNotEmpty()) break
            }
        }
        if (shadowPlayingHost(source?.url.orEmpty(), playbackLocal) != host || armed.isEmpty()) {
            if (shadowArmShouldLatchAfterEmptyProbe(playbackLocal, playingOffline)) {
                shadowArmedHost = host
            }
            return@LaunchedEffect
        }
        shadowList = armed
        shadowHost = playableHost(armed.first().url).ifBlank { null }
        shadowAt = System.currentTimeMillis()
        shadowArmedHost = host
        val standbyHost = shadowHost
        // Progressive offline keeps shadowList for leaveOffline playlist swap
        // only — do not register a process-wide HLS retarget on the saved CDN.
        if (standbyHost != null && shadowShouldArmSegmentLane(playbackLocal)) {
            SegmentShadow.arm(
                fromHost = avoidHost.ifBlank { host },
                toHost = standbyHost,
                headers = armed.first().headers,
                owner = playbackOwner,
            )
        }
        if (anilistId > 0 && shadowHost != null) {
            PlayableWarmCache.put(
                anilistId = anilistId,
                episode = episode,
                audio = audio,
                lane = PlayableWarmCache.LANE_SHADOW,
                sources = armed,
            )
        }
    }
    LaunchedEffect(recoveryNote) {
        val note = recoveryNote ?: return@LaunchedEffect
        delay(2_200)
        if (recoveryNote == note) recoveryNote = null
    }
    LaunchedEffect(failoverGlass) {
        val plate = failoverGlass ?: return@LaunchedEffect
        delay(2_400)
        if (failoverGlass == plate) failoverGlass = null
    }
    val showEndAutoplay = autoNext &&
        onNextEpisode != null &&
        playbackEnded &&
        !autoplayCancelled &&
        !nextTriggered &&
        sleepChoice != -1

    fun castSourceKey(): String? {
        val src = latestSources.getOrNull(latestSourceIndex) ?: return null
        return "${latestSourceIndex}\u0000${src.url}\u0000${src.audioLanguage.orEmpty()}\u0000$latestEpisode"
    }

    fun castPlayhead(): Long {
        val onScreen = latestPlayer?.currentPosition?.takeIf { it > 0L } ?: 0L
        // A joined receiver clock lives in the playhead while the phone is still
        // at the start. A later load has to see that clock, not only the phone.
        val known = maxOf(onScreen, latestPosition.ms)
        return castAttachPositionMs(
            localPositionMs = known,
            resumeAtMs = resumeAtMs,
            startPositionMs = latestStartPositionMs,
            allowHistoryFallback = latestAllowHistory,
            // An attach that started at 0 is still waiting for history. Playback
            // that ran from the start during connect must not hide that resume.
            pendingResume = !didSeekStart && latestAllowHistory && castSentPositionMs <= 1_500L,
        )
    }

    var castSentSubtitleKey by remember(anilistId, episode, source?.url) { mutableStateOf("") }

    fun abandonCastToPhone(local: Player?) {
        castClientGaveUp = true
        castPending = false
        castWarmReady = false
        castAttachStarted = false
        castLoadedKey = null
        castSentSubtitleKey = ""
        castHint = "Chromecast is not connected"
        isCasting = false
        pushMute()
        if (castAlive.get()) runCatching { local?.play() }
    }

    fun scheduleCastClientRetry(local: Player?) {
        val next = castClientRetry + 1
        castAttachStarted = false
        castLoadedKey = null
        if (castClientGaveUp || castClientRetryDelayMs(next) == null) {
            abandonCastToPhone(local)
        } else {
            castHint = "Connecting to your TV"
            castPending = true
            castClientRetry = next
        }
    }

    fun catchCastPlayhead(
        helper: CastSessionHelper,
        wantedMs: Long,
        requested: Boolean,
        slackMs: Long = CAST_PLAYHEAD_CONFIRM_SLACK_MS,
    ) {
        // Join-live loads never recorded this screen's playhead — do not yank TV.
        if (!requested) return
        if (!castReceiverNeedsSeek(wantedMs, helper.receiverPositionMs(), slackMs)) return
        val landed = safeSeekTarget(wantedMs, helper.castPlayer.duration, durationMs)
        runCatching { helper.castPlayer.seekTo(landed) }
    }

    fun handEpisodeBackToPhone(hint: String?, receiverStillPlaying: Boolean) {
        if (!castAlive.get()) return
        val release = releaseCastHandoff(receiverStillPlaying)
        if (!release.clearHandoff) {
            castClockStale = false
            if (hint != null) castHint = hint
            return
        }
        val requested = castPlayheadRequested
        val sent = castSentPositionMs
        isCasting = false
        castAttachStarted = false
        castPending = false
        castLoadedKey = null
        castSentSubtitleKey = ""
        castPlayheadRequested = false
        castClockStale = false
        castJoinedLive = false
        castJoinLiveMidCast = false
        if (hint != null) castHint = hint
        pushMute()
        if (!release.playOnPhone) return
        val local = latestPlayer
        val localMs = runCatching { local?.currentPosition ?: 0L }.getOrDefault(0L)
        val known = castPhoneKnownPosition(requested, sent, positionMs, playhead.ms)
        if (requested) {
            positionMs = known
            playhead.ms = known
        }
        val resume = castPhoneResumeTarget(localMs, known)
        if (resume != null) {
            positionMs = resume
            playhead.ms = resume
            resumeAtMs = resume
            didSeekStart = false
            allowHistoryFallback = false
            if (castSentPositionMs < resume) castSentPositionMs = resume
            runCatching { local?.seekTo(resume) }
        }
        runCatching { local?.play() }
    }

    fun castReady() {
        if (!castAlive.get()) return
        castClientRetry = 0
        castLoadRetry = 0
        castClientGaveUp = false
        runCatching {
            latestPlayer?.pause()
            latestPlayer?.playWhenReady = false
        }
        pushMute()
        isCasting = true
        castHint = null
        val helper = castHelper
        val requested = castPlayheadRequested
        // Keep the asked clock for the confirm loop — cleared once aligned.
        if (helper != null) {
            catchCastPlayhead(helper, castSentPositionMs, requested)
        } else if (!requested) {
            castPlayheadRequested = false
        }
    }

    // Multi-tick confirm — receiver often lands ~1–2s off after settleReady.
    LaunchedEffect(isCasting, castSentPositionMs, castPlayheadRequested) {
        if (!isCasting || !castPlayheadRequested) return@LaunchedEffect
        val wanted = castSentPositionMs
        if (wanted < 0L) {
            castPlayheadRequested = false
            return@LaunchedEffect
        }
        repeat(5) {
            val helper = castHelper ?: return@LaunchedEffect
            catchCastPlayhead(helper, wanted, requested = true)
            if (!castReceiverNeedsSeek(wanted, helper.receiverPositionMs(), CAST_PLAYHEAD_CONFIRM_SLACK_MS)) {
                castPlayheadRequested = false
                return@LaunchedEffect
            }
            delay(350)
        }
        castPlayheadRequested = false
    }

    // Stable array — DisposableEffect(castHelper) closes over this reference for
    // the Cast session. Rekeying on playAttempt would orphan onPlayerError on the
    // prior stamp so Try again still suppresses the same CDN. Clear in place.
    val castFailUrl = remember { arrayOfNulls<String>(1) }
    val castFailLatch = failUrlLatchScope(anilistId, episode, playAttempt)
    LaunchedEffect(castFailLatch) {
        clearFailUrlLatch(castFailUrl)
    }
    // Phone parity with castFailUrl — suppress duplicate onPlayerError storms
    // for the same media URL. Keyed on playAttempt so Try again clears the latch.
    val phoneFailUrl = remember(anilistId, episode, playAttempt) { arrayOfNulls<String>(1) }
    LaunchedEffect(source?.url, playAttempt) {
        val live = source?.url
        val stamped = phoneFailUrl[0]
        if (stamped != null && live != null && live != stamped) {
            phoneFailUrl[0] = null
        }
    }
    val freshResolve = remember(anilistId, episode, playAttempt) { java.util.concurrent.atomic.AtomicBoolean(false) }
    // Bumped when an armed shadow takes over mid-refresh so the in-flight
    // recoverExhausted coroutine cannot assign playlist over the standby.
    val recoverGen = remember(anilistId, episode, playAttempt) { java.util.concurrent.atomic.AtomicInteger(0) }
    // After a successful exhausted refresh, hold the latch until phone
    // setMediaItem swaps off the dead URL — otherwise a late stall /
    // onPlayerError from the still-loaded source re-enters recoverExhausted
    // and can flash error over the new playlist.
    // refreshingSources / settleAfterResolve are declared above the Cap effect.
    LaunchedEffect(settleAfterResolve, playbackSource?.url, isCasting, castHelper) {
        if (!settleAfterResolve) return@LaunchedEffect
        val want = playbackSource?.url
        val castingNow = isCasting || castHelper?.casting == true
        val deadline = System.currentTimeMillis() + settleLatchDeadlineMs(castingNow)
        while (isActive && settleAfterResolve) {
            val helper = castHelper
            if (
                castSettleLatchShouldClear(
                    settleAfterResolve = true,
                    isCasting = isCasting || helper?.casting == true,
                    phoneUri = player?.currentMediaItem?.localConfiguration?.uri?.toString(),
                    wantUrl = want,
                    castPlayingUrl = helper?.playingItem?.url,
                    castLoadedUrl = helper?.loadedItem?.url,
                    loadInFlight = helper?.isLoadInFlight() == true,
                    deadlinePassed = System.currentTimeMillis() >= deadline,
                )
            ) {
                settleAfterResolve = false
                freshResolve.set(false)
                return@LaunchedEffect
            }
            delay(32)
        }
    }

    fun shadowReadyNow(leaveOffline: Boolean = false): Boolean {
        if (!leaveOffline && !liveShadowSwapAllowed(playbackLocal, playingOffline)) return false
        if (leaveOffline && !liveShadowLeaveOfflineAllowed(playbackLocal, leaveOffline = true)) {
            return false
        }
        val age = if (shadowAt <= 0L) Long.MAX_VALUE else System.currentTimeMillis() - shadowAt
        val sourceUrl = source?.url.orEmpty()
        val armKey = shadowPlayingHost(sourceUrl, playbackLocal)
        // leaveOffline must compare against the saved CDN, not "local".
        val playing = shadowArmAvoidHost(playbackLocal, sourceUrl, armKey)
        return shadowList.isNotEmpty() && shadowStandbyReady(
            playingHost = playing,
            standbyHost = shadowHost,
            standbyAgeMs = age,
        )
    }

    /** Hand the playhead to the probed runner-up. No resolve, no second probe. */
    fun swapToShadow(resumeMs: Long, leaveOffline: Boolean = false): Boolean {
        if (!shadowReadyNow(leaveOffline = leaveOffline)) return false
        val next = shadowList
        if (next.isEmpty() || next.map { it.url } == playlist.map { it.url }) return false
        // During settle the playlist row is already the fresh/standby host —
        // sinking it would Race-score the standby last.
        if (settleStallShouldSinkPlaylistHost(settleAfterResolve)) {
            val host = playbackHost(source?.url.orEmpty())
            if (host.isNotEmpty()) {
                deadHosts = if (host in deadHosts) deadHosts else deadHosts + host
                PlaybackHostHealth.note(host, ok = false)
            }
        }
        // Capture destination before clearing — glass must name the runner-up,
        // not the still-playing dead CDN.
        val standbyHint = shadowHost?.takeIf { it.isNotBlank() }
            ?: playbackHost(next.firstOrNull()?.url.orEmpty()).takeIf { it.isNotEmpty() }
        shadowList = emptyList()
        shadowHost = null
        shadowAt = 0L
        shadowArmedHost = null
        offlineRetried = false
        // Stop remapping the next CDN through the corrupt progressive file.
        if (leaveOffline) sessionStartedOffline = false
        resumeAtMs = resumeMs
        positionMs = resumeMs
        playhead.ms = resumeMs
        didSeekStart = false
        allowHistoryFallback = false
        failoverGlass = PlayerFailoverGlassState(PlayerFailoverMode.ShadowInstant, standbyHint)
        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
        // Phone or cast — abort in-flight recoverExhausted so playlist=fresh
        // cannot overwrite the standby.
        if (
            shadowSwapAbortsInFlightResolve(
                refreshingSources = refreshingSources,
                settleAfterResolve = settleAfterResolve,
                freshResolveHeld = freshResolve.get(),
            )
        ) {
            recoverGen.incrementAndGet()
            refreshingSources = false
            settleAfterResolve = true
        }
        playlist = next
        return true
    }

    /**
     * ShadowOnly / mid-refresh swap. Peek (not take) LANE_SHADOW so a trickle
     * trip before recoverExhausted still has a standby. Take only after swap.
     */
    fun promotePeekedShadow(resumeMs: Long, leaveOffline: Boolean = false): Boolean {
        if (swapToShadow(resumeMs, leaveOffline = leaveOffline)) return true
        if (anilistId <= 0) return false
        val peeked = PlayableWarmCache.peek(
            anilistId = anilistId,
            episode = episode,
            audio = audio,
            lane = PlayableWarmCache.LANE_SHADOW,
        ).orEmpty()
        val playing = playbackHost(source?.url.orEmpty())
        val armed = peeked.filter { candidate ->
            val host = playableHost(candidate.url)
            host.isNotEmpty() && host != playing
        }
        if (
            !shadowOnlyPeekShouldPromote(
                inMemoryShadowReady = shadowReadyNow(leaveOffline = leaveOffline),
                peekedOtherHost = armed.isNotEmpty(),
            )
        ) {
            return false
        }
        if (
            !shadowOnlyPeekPromoteSwapEligible(
                armedUrls = armed.map { it.url },
                playlistUrls = playlist.map { it.url },
            )
        ) {
            return false
        }
        shadowList = armed
        shadowHost = playableHost(armed.first().url).ifBlank { null }
        shadowAt = System.currentTimeMillis()
        val swapped = swapToShadow(resumeMs, leaveOffline = leaveOffline)
        if (shadowOnlyPeekPromoteRollbackNeeded(swapped)) {
            // Do not leave dirty install: seed skips non-empty, later peeks
            // think in-memory is ready, recoverExhausted burns LANE_SHADOW.
            shadowList = emptyList()
            shadowHost = null
            shadowAt = 0L
            return false
        }
        PlayableWarmCache.take(
            anilistId = anilistId,
            episode = episode,
            audio = audio,
            lane = PlayableWarmCache.LANE_SHADOW,
        )
        return true
    }

    fun recoverExhausted(message: String, resumeMs: Long, fromCast: Boolean) {
        if (promotePeekedShadow(resumeMs)) return
        val refresh = onRefreshSources
        if (refresh != null) {
            // In-flight refresh / post-swap settle owns the latch — keep
            // player, do not paint error (cast uses castFailUrl for the same).
            // A finished resolve that forgot to clear leaves a stale latch:
            // reclaim so a later stall can still fresh-resolve or paint.
            if (!freshResolve.compareAndSet(false, true)) {
                if (recoverExhaustedCasMissShouldDefer(refreshingSources, settleAfterResolve)) {
                    return
                }
                freshResolve.set(false)
                if (!freshResolve.compareAndSet(false, true)) return
            }
            val gen = recoverGen.get()
            refreshingSources = true
            settleAfterResolve = false
            error = null
            resumeAtMs = resumeMs
            positionMs = resumeMs
            playhead.ms = resumeMs
            didSeekStart = false
            allowHistoryFallback = false
            // Cold standby mid-refresh — drop arm-once so READY arm re-probes
            // while the overlay owns (ShadowOnly needs a live peer).
            if (
                refreshShouldRearmShadow(
                    refreshingSources = true,
                    settleAfterResolve = false,
                    shadowReady = shadowReadyNow(),
                )
            ) {
                shadowArmedHost = null
            }
            downloadScope.launch {
                if (recoverGen.get() != gen) return@launch
                if (swapToShadow(resumeMs)) {
                    refreshingSources = false
                    settleAfterResolve = true
                    // Keep freshResolve until media URI matches the standby.
                    return@launch
                }
                val playing = playbackHost(source?.url.orEmpty())
                val blocked = refreshBlockedHosts(playing, deadHosts)
                val refreshCtx = PlayerRefreshContext(playing, deadHosts)
                // LANE_SHADOW → promote into shadowList + swap. Burning it as
                // the fresh playlist left mid-refresh ShadowOnly with nothing.
                val shadowLane = if (anilistId > 0) {
                    PlayableWarmCache.take(
                        anilistId = anilistId,
                        episode = episode,
                        audio = audio,
                        lane = PlayableWarmCache.LANE_SHADOW,
                    ).orEmpty()
                } else {
                    emptyList()
                }
                val armedShadow = shadowLane.filter { candidate ->
                    val host = playableHost(candidate.url)
                    host.isNotEmpty() && host != playing
                }
                if (
                    refreshShadowWarmUse(
                        inMemoryShadowReady = shadowReadyNow(),
                        warmShadowNonEmpty = armedShadow.isNotEmpty(),
                    ) == RefreshShadowWarmUse.PromoteToShadow
                ) {
                    shadowList = armedShadow
                    shadowHost = playableHost(armedShadow.first().url).ifBlank { null }
                    shadowAt = System.currentTimeMillis()
                    if (swapToShadow(resumeMs)) {
                        refreshingSources = false
                        settleAfterResolve = true
                        return@launch
                    }
                }
                // Promote miss — keep re-arm latch clear for the overlay window.
                if (
                    refreshShouldRearmShadow(
                        refreshingSources = refreshingSources,
                        settleAfterResolve = settleAfterResolve,
                        shadowReady = shadowReadyNow(),
                    )
                ) {
                    shadowArmedHost = null
                }
                val cached = if (anilistId > 0) {
                    PlayableWarmCache.take(
                        anilistId = anilistId,
                        episode = episode,
                        audio = audio,
                        lane = PlayableWarmCache.LANE_STANDBY,
                    ).orEmpty()
                } else {
                    emptyList()
                }
                val warmed = sourcesExcludingHosts(cached, blocked)
                val fresh = if (warmed.isNotEmpty()) {
                    warmed
                } else {
                    kotlinx.coroutines.withTimeoutOrNull(45_000) {
                        runCatching { refresh(refreshCtx) }.getOrNull().orEmpty()
                    }.orEmpty().let { resolved ->
                        sourcesExcludingHosts(resolved, blocked)
                    }
                }
                if (recoverGen.get() != gen) return@launch
                if (swapToShadow(resumeMs)) {
                    refreshingSources = false
                    settleAfterResolve = true
                    return@launch
                }
                if (recoverGen.get() != gen) return@launch
                refreshingSources = false
                if (hasNewPlayableUrls(playlist.map { it.url }, fresh.map { it.url })) {
                    if (warmed.isNotEmpty()) {
                        failoverGlass = PlayerFailoverGlassState(
                            PlayerFailoverMode.ShadowInstant,
                            warmed.firstOrNull()?.let { playableHost(it.url) }.takeIf { it?.isNotEmpty() == true },
                        )
                        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                    }
                    // Hold latch until phone setMediaItem swaps off the dead
                    // source — a late stall / onPlayerError must not re-enter.
                    settleAfterResolve = true
                    playlist = fresh
                } else {
                    settleAfterResolve = false
                    freshResolve.set(false)
                    error = message
                    if (fromCast) handEpisodeBackToPhone(message, receiverStillPlaying = false)
                }
            }
            return
        }
        error = message
        if (fromCast) handEpisodeBackToPhone(message, receiverStillPlaying = false)
    }

    fun nextIndexSkippingDead(fromCast: Boolean): Int? {
        val urls = if (fromCast) latestSources.map { it.url } else playlist.map { it.url }
        val index = if (fromCast) latestSourceIndex else sourceIndex
        val host = urls.getOrNull(index)?.let(::playbackHost).orEmpty()
        val blocked = if (host.isEmpty()) deadHosts else deadHosts + host
        if (host.isNotEmpty() && blocked != deadHosts) deadHosts = blocked
        return nextHealthySource(urls, index, blocked) { candidate ->
            PlaybackHostHealth.score(candidate)
        }
    }

    fun failCastSource(message: String, liveMs: Long) {
        // Soft trickle Defers during settle; hard fail Defers only while the
        // predecessor is still live — abortLoad-cleared want loads FailCast.
        val wantUrl = latestSources.getOrNull(latestSourceIndex)?.url
        val helper = castHelper
        when (
            castFailSourceAction(
                refreshingSources = refreshingSources,
                settleAfterResolve = settleAfterResolve,
                wantUrl = wantUrl,
                castPlayingUrl = helper?.playingItem?.url,
                castLoadedUrl = helper?.loadedItem?.url,
            )
        ) {
            CastTrickleAction.Defer -> return
            CastTrickleAction.ShadowOnly -> {
                val decision = sourceFailover(
                    index = latestSourceIndex,
                    count = latestSources.size,
                    livePositionMs = liveMs,
                    heldResumeMs = resumeAtMs,
                    historyMs = latestStartPositionMs,
                    allowHistory = latestAllowHistory,
                )
                promotePeekedShadow(decision.resumeMs)
                return
            }
            CastTrickleAction.FailCast -> Unit
        }
        val currentUrl = latestSources.getOrNull(latestSourceIndex)?.url
        if (failUrlShouldSuppress(castFailUrl[0], currentUrl)) return
        val decision = sourceFailover(
            index = latestSourceIndex,
            count = latestSources.size,
            livePositionMs = liveMs,
            heldResumeMs = resumeAtMs,
            historyMs = latestStartPositionMs,
            allowHistory = latestAllowHistory,
        )
        // During refresh/settle do not walk or second recoverExhausted — and do
        // not stamp castFailUrl (settle's fresh first host must stay walkable).
        if (
            castFailShouldDefer(
                refreshingSources,
                settleAfterResolve,
                freshResolve.get(),
            )
        ) {
            if (phoneSettleAllowsShadowSwap(refreshingSources, settleAfterResolve)) {
                swapToShadow(decision.resumeMs)
            }
            return
        }
        // Stamp only when this failure actually walks / recovers.
        castFailUrl[0] = currentUrl
        if (swapToShadow(decision.resumeMs)) return
        val next = nextIndexSkippingDead(fromCast = true)
        if (next != null) {
            resumeAtMs = decision.resumeMs
            positionMs = decision.resumeMs
            playhead.ms = decision.resumeMs
            didSeekStart = false
            allowHistoryFallback = false
            sourceIndex = next
            return
        }
        recoverExhausted(message, decision.resumeMs, fromCast = true)
    }

    fun applyPlaybackError(target: Player?, e: PlaybackException, liveMs: Long, fromCast: Boolean) {
        val decision = sourceFailover(
            index = if (fromCast) latestSourceIndex else sourceIndex,
            count = if (fromCast) latestSources.size else playlist.size,
            livePositionMs = liveMs,
            heldResumeMs = resumeAtMs,
            historyMs = if (fromCast) latestStartPositionMs else startPositionMs,
            allowHistory = if (fromCast) latestAllowHistory else allowHistoryFallback,
        )
        val cause = e.cause?.message?.takeIf { it.isNotBlank() }
        val message = friendlyFailure(
            listOfNotNull(e.message, cause).joinToString(" — ").ifBlank { "Playback failed" },
        )
        val recovery = sourceRecovery(e.errorCode, httpStatusOf(e), liveMs)
        // During refresh/settle/freshResolve do not walk, paint, or failCastSource.
        // Shadow only while refreshing (playlist still dead); after settle the
        // playlist is already fresh and shadow would poison the new first host.
        if (
            phoneErrorDuringSettleShouldDefer(
                refreshingSources,
                settleAfterResolve,
                freshResolve.get(),
            )
        ) {
            if (
                (recovery == SourceRecovery.NextSource || recovery == SourceRecovery.GiveUp) &&
                phoneSettleAllowsShadowSwap(refreshingSources, settleAfterResolve)
            ) {
                val leaveOffline = !fromCast &&
                    offlinePlaybackHoldsSource(playingOffline) &&
                    offlineRetried
                // swapToShadow bumps recoverGen + settle when a refresh owns.
                swapToShadow(decision.resumeMs, leaveOffline = leaveOffline)
            }
            return
        }
        when (recovery) {
            SourceRecovery.SeekLive -> {
                runCatching {
                    target?.seekToDefaultPosition()
                    target?.prepare()
                    target?.playWhenReady = true
                }
            }
            SourceRecovery.RetrySame -> {
                if (retriedSource) {
                    error = message
                    if (fromCast) handEpisodeBackToPhone(message, receiverStillPlaying = false)
                    return
                }
                retriedSource = true
                runCatching {
                    target?.seekTo(decision.resumeMs.coerceAtLeast(0L))
                    target?.prepare()
                    target?.playWhenReady = true
                }
            }
            SourceRecovery.NextSource -> {
                // Offline / HLS-cache: one dedicated seek/prepare. A second failure
                // leaves via armed shadow (leaveOffline) or a live sibling.
                if (!fromCast && offlinePlaybackHoldsSource(playingOffline) && !offlineRetried) {
                    offlineRetried = true
                    runCatching {
                        target?.seekTo(decision.resumeMs.coerceAtLeast(0L))
                        target?.prepare()
                        target?.playWhenReady = true
                    }
                    return
                }
                val leaveOffline = !fromCast && offlinePlaybackHoldsSource(playingOffline) && offlineRetried
                val playerUrl = target?.currentMediaItem?.localConfiguration?.uri?.toString()
                // Always live playlist — composition `source?.url` lags after a
                // walk while Media3 already holds the successor (DisposableEffect
                // listener). Stale vs successor must compare against latestSources.
                val playlistUrl = latestSources.getOrNull(latestSourceIndex)?.url
                val failingUrl = if (fromCast) playlistUrl else (playerUrl ?: playlistUrl)
                // Stale before suppress: stamp clears on playlist advance, and
                // suppress(player==stamp) would skip the shadow-only path.
                if (
                    !fromCast &&
                    phoneFailStalePlayerShouldShadowOnly(
                        playerUrl = playerUrl,
                        playlistUrl = playlistUrl,
                        playingOffline = offlinePlaybackHoldsSource(playingOffline),
                    )
                ) {
                    if (swapToShadow(decision.resumeMs, leaveOffline = leaveOffline)) return
                    // No standby — do not walk the fresh row; wait for setMediaItem.
                    return
                }
                if (!fromCast && failUrlShouldSuppress(phoneFailUrl[0], failingUrl)) return
                if (!fromCast && !failingUrl.isNullOrBlank()) phoneFailUrl[0] = failingUrl
                val failedHost = playbackHost(failingUrl.orEmpty())
                if (failedHost.isNotEmpty()) PlaybackHostHealth.note(failedHost, ok = false)
                if (swapToShadow(decision.resumeMs, leaveOffline = leaveOffline)) return
                if (fromCast) {
                    failCastSource(message, liveMs)
                } else {
                    val next = nextIndexSkippingDead(fromCast = false)
                    if (next != null) {
                        offlineRetried = false
                        resumeAtMs = decision.resumeMs
                        positionMs = decision.resumeMs
                        playhead.ms = decision.resumeMs
                        didSeekStart = false
                        allowHistoryFallback = false
                        sourceIndex = next
                    } else {
                        recoverExhausted(message, decision.resumeMs, fromCast = false)
                    }
                }
            }
            SourceRecovery.GiveUp -> {
                val leaveOffline = !fromCast && offlinePlaybackHoldsSource(playingOffline) && offlineRetried
                if (!fromCast) {
                    val playerUrl = target?.currentMediaItem?.localConfiguration?.uri?.toString()
                    val playlistUrl = latestSources.getOrNull(latestSourceIndex)?.url
                    val failingUrl = playerUrl ?: playlistUrl
                    if (
                        phoneFailStalePlayerShouldShadowOnly(
                            playerUrl = playerUrl,
                            playlistUrl = playlistUrl,
                            playingOffline = offlinePlaybackHoldsSource(playingOffline),
                        )
                    ) {
                        if (swapToShadow(decision.resumeMs, leaveOffline = leaveOffline)) return
                        return
                    }
                    if (failUrlShouldSuppress(phoneFailUrl[0], failingUrl)) return
                    if (!failingUrl.isNullOrBlank()) phoneFailUrl[0] = failingUrl
                }
                if (swapToShadow(decision.resumeMs, leaveOffline = leaveOffline)) return
                error = message
                if (fromCast) handEpisodeBackToPhone(message, receiverStillPlaying = false)
            }
        }
    }

    fun castFailed(message: String) {
        if (!castAlive.get()) return
        if (message == "Chromecast is not connected") {
            isCasting = false
            pushMute()
            scheduleCastClientRetry(latestPlayer)
            return
        }
        // The first cast attempt often races the receiver or the phone relay:
        // the same episode loads when it is tapped again. Retry once here so a
        // second tap is not needed, then give the episode back to the phone.
        if (castLoadRetry < 1) {
            castLoadRetry += 1
            castClientRetry = 1
            isCasting = false
            castAttachStarted = false
            castLoadedKey = null
            castPending = true
            pushMute()
            castHint = "Starting on your TV…"
            return
        }
        failCastSource(message, playhead.ms)
    }

    LaunchedEffect(anilistId, episode) { castLoadRetry = 0 }

    /** Chip height only — Auto stays null so join-live can adopt a locked TV. */
    fun castSelectedHeight(): Int? {
        val id = selectedVideoId
        val fromOpt = videoOptions.firstOrNull { it.id == id }?.height
        return castSelectedChipHeight(selectedVideoId = id, optionHeight = fromOpt)
    }

    /** Relay ceiling — Auto / locked chips clamped under liveAbrNetwork. */
    fun castMaxHeight(): Int? =
        castEffectiveMaxHeight(selectedHeight = castSelectedHeight(), network = liveAbrNetwork)

    fun loadOntoCast(helper: CastSessionHelper, src: PlayableSource) {
        if (!castAlive.get()) return
        if (!helper.isSessionAvailable()) {
            // No receiver client: do not prepare the relay. That missing client
            // is what made the previous retry call straight back into load.
            // CastSessionHelper.start also waits — this path is for attach before load.
            scheduleCastClientRetry(latestPlayer)
            return
        }
        val pos = castPlayhead()
        castSentPositionMs = pos
        castPlayheadRequested = true
        // Do not pause yet — phoneQuietNow waits for hasMediaCommitted().
        castMediaCommitted = false
        isCasting = false
        castHint = "Connecting to your TV"
        controlsVisible = true
        pushMute()
        syncCastSubtitles()
        val captions = latestLibrarySubtitles
        castSentSubtitleKey = castCaptionKey(captions)
        val ceiling = castMaxHeight()
        // Ready-session attach clears castPending before this runs, so the
        // Connecting warm LE never fires. Mirror mid-cast: warm then prepare.
        val shouldWarm = castFirstAttachShouldWarm(
            joinLiveAdopt = false,
            warmConfirmed = castWarmReady,
        )
        val ticket = castLoadOntoGen.incrementAndGet()
        downloadScope.launch {
            if (shouldWarm) {
                castHint = castTheaterSwitchHint(warming = true, ready = false)
                // Ephemeral prefetch — never bindTransport over a leftover settled item.
                val ok = withContext(Dispatchers.IO) {
                    helper.prefetchForCastSwitch(src, ceiling)
                }
                if (!castAlive.get()) return@launch
                if (!castAttachLoadStillCurrent(ticket, castLoadOntoGen.get())) return@launch
                castWarmReady = ok
                castHint = castTheaterSwitchHint(warming = false, ready = ok)
                    ?: "Connecting to your TV"
            }
            if (!castAlive.get()) return@launch
            if (!castAttachLoadStillCurrent(ticket, castLoadOntoGen.get())) return@launch
            if (!helper.isSessionAvailable()) {
                scheduleCastClientRetry(latestPlayer)
                return@launch
            }
            castLoadHooks.set(
                helper.load(
                    source = src.copy(subtitles = captions),
                    title = latestTitle,
                    episode = latestEpisode,
                    positionMs = pos,
                    anilistId = anilistId,
                    maxVideoHeight = ceiling,
                    // Advance from the stamped attach clock only — never re-run
                    // castPlayhead() (that drops pendingResume once castSent is set)
                    // and never throw into start()'s deferred failure path.
                    livePositionMs = {
                        val phone = runCatching {
                            latestPlayer?.currentPosition?.takeIf { it > 0L } ?: 0L
                        }.getOrDefault(0L)
                        val known = runCatching { latestPosition.ms }.getOrDefault(0L)
                        val late = maxOf(
                            resumeAtMs,
                            if (latestAllowHistory) latestStartPositionMs else 0L,
                        )
                        val next = castLiveCommitPositionMs(pos, phone, known, late)
                        if (next > castSentPositionMs) castSentPositionMs = next
                        next
                    },
                    onReady = { castReady() },
                    onError = { message -> castFailed(message) },
                ),
            )
        }
    }

    /** Join the receiver when it is already playing this episode. Do not reload it. */
    fun joinLiveCast(helper: CastSessionHelper, src: PlayableSource, key: String): Boolean {
        val liveItem = helper.loadedItem
        val same = castSameItem(
            liveItem,
            CastItemKey(
                anilistId = anilistId,
                episode = latestEpisode,
                url = src.url,
                audio = castAudioKey(src.audioLanguage),
                // Chip height (not net cap) — cellular Auto must stay 0 to adopt.
                height = castHeightKey(castSelectedHeight()),
            ),
            // Phone Auto adopts the TV's existing Quality lock across reopen.
            adoptAutoHeight = true,
        )
        if (castJoin(helper.casting, helper.isLoadInFlight(), same) != CastJoin.Adopt) return false
        // Keep Auto as Auto — rewriting to 720p locked castMaxHeight and looked
        // like a Quality tap (mid-cast reload). Seed renderedHeight so theater
        // shows Auto · Xp from the TV ceiling.
        val liveHeight = castHeightKey(liveItem?.height)
        selectedVideoId = castAdoptQualityChipId(selectedVideoId)
        renderedHeight = castAdoptRenderedHeight(
            selectedVideoId = selectedVideoId,
            liveHeight = liveHeight,
            renderedHeight = renderedHeight,
        )
        castLoadedKey = key
        castAttachStarted = true
        castPending = false
        castJoinedLive = true
        castJoinLiveMidCast = true
        castClientGaveUp = false
        val live = helper.receiverPositionMs()
        if (live > 0L) {
            positionMs = live
            playhead.ms = live
            // Remember the clock so a later load does not treat this attach as
            // still waiting for history. Do not arm a correction: this screen
            // did not request that playhead.
            castSentPositionMs = live
        }
        castPlayheadRequested = false
        isCasting = helper.casting
        castHint = null
        if (castAlive.get()) runCatching { latestPlayer?.pause() }
        pushMute()
        if (helper.isLoadInFlight()) {
            castLoadHooks.set(
                helper.replaceLoadHooks(
                    onReady = { castReady() },
                    onError = { message -> castFailed(message) },
                ),
            )
        }
        return true
    }

    fun applyCastAttach(sessionUp: Boolean) {
        val key = castSourceKey()
        val sourceChanged = castAttachStarted && !isCasting && key != null && key != castLoadedKey
        val decision = reduceCastAttach(
            pending = castPending,
            loadStarted = castAttachStarted,
            sessionUp = sessionUp,
            hasSource = key != null,
            sourceChanged = sourceChanged,
            sessionConnecting = castHelper?.isSessionConnecting() == true,
        )
        castPending = decision.pending
        castAttachStarted = decision.loadStarted
        if (!decision.loadStarted) castLoadedKey = null
        if (!decision.load) return
        val helper = castHelper ?: return
        if (!helper.isSessionAvailable()) {
            castAttachStarted = false
            castPending = true
            return
        }
        val src = latestSources.getOrNull(latestSourceIndex) ?: return
        if (key != null && joinLiveCast(helper, src, key)) return
        castLoadedKey = key
        loadOntoCast(helper, src)
    }

    DisposableEffect(castHelper) {
        val helper = castHelper
        if (helper == null) {
            onDispose { }
        } else {
            val castErrors = object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    if (!castAlive.get() || !isCasting) return
                    val live = runCatching { helper.castPlayer.currentPosition }.getOrDefault(playhead.ms)
                    applyPlaybackError(helper.castPlayer, error, live, fromCast = true)
                }
            }
            helper.attachScreen()
            helper.castPlayer.addListener(castErrors)
            val onEnded: () -> Unit = onEnded@{
                // CastPlayer never emits STATE_ENDED. The receiver goes idle
                // with IDLE_REASON_FINISHED — that is the end of the episode.
                if (!castAlive.get() || !isCasting) return@onEnded
                playbackEnded = true
                playing = false
                controlsVisible = true
            }
            helper.setPlaybackEndedListener(onEnded)
            val availability = object : SessionAvailabilityListener {
                override fun onCastSessionAvailable() {
                    if (!castAlive.get()) return
                    // CastPlayer usually fires this once, often before the
                    // receiver client exists. A give-up from the earlier wait
                    // must not ignore that signal, or the TV never gets the episode.
                    val reset = reduceCastGiveUp(
                        gaveUp = castClientGaveUp,
                        retry = castClientRetry,
                        pending = castPending,
                        availabilitySignaled = true,
                        clientReady = helper.isSessionAvailable(),
                    )
                    castClientGaveUp = reset.gaveUp
                    castClientRetry = reset.retry
                    castPending = reset.pending
                    if (reset.load) applyCastAttach(sessionUp = true)
                }

                override fun onCastSessionUnavailable() {
                    if (!castAlive.get()) return
                    val castingNow = isCasting
                    val requested = castPlayheadRequested
                    val sent = castSentPositionMs
                    val stale = castClockStale
                    val receiverPos = runCatching {
                        helper.castPlayer.currentPosition.coerceAtLeast(0L)
                    }.getOrDefault(latestPosition.ms)
                    val pos = castDisconnectResumeMs(
                        casting = castingNow,
                        clockStale = stale,
                        loadRequested = requested,
                        sentPositionMs = sent,
                        screenPositionMs = positionMs,
                        playheadMs = playhead.ms,
                        receiverMs = receiverPos,
                    )
                    val receiverIsThisEpisode = castingNow && !stale && !requested
                    castPending = false
                    castAttachStarted = false
                    castLoadedKey = null
                    castSentSubtitleKey = ""
                    castSentPositionMs = -1L
                    castPlayheadRequested = false
                    castClockStale = false
                    castClientRetry = 0
                    castClientGaveUp = false
                    helper.stopCasting()
                    isCasting = false
                    val local = latestPlayer
                    if (!receiverIsThisEpisode) {
                        positionMs = pos
                        playhead.ms = pos
                    }
                    if (pos > 1_000L) {
                        runCatching { local?.seekTo(pos) }
                        positionMs = pos
                        playhead.ms = pos
                    }
                    pushMute()
                    runCatching { local?.play() }
                    controlsVisible = true
                }
            }
            helper.setAvailabilityListener(availability)
            if (helper.casting || helper.isLoadInFlight()) {
                CastPlaybackService.promote(context.applicationContext, title, episode)
            }
            applyCastAttach(helper.isSessionAvailable())
            onDispose {
                // The next episode installs its own listeners before this
                // screen leaves. Clear only what this screen still owns.
                // Drop load callbacks so they cannot touch a released player.
                // The relay and the Cast session stay with the process.
                castAlive.set(false)
                helper.detachScreen()
                castLoadHooks.getAndSet(null)?.let { helper.clearLoadHooks(it) }
                helper.castPlayer.removeListener(castErrors)
                helper.clearPlaybackEndedListener(onEnded)
                helper.clearAvailabilityListener(availability)
            }
        }
    }

    // A session that was already connected, or that arrived before the stream
    // list resolved, loads once the source exists. The availability callback
    // alone used to return and never retry. A receiver that is still connecting
    // stays pending until its media client exists.
    LaunchedEffect(
        castHelper,
        castPending,
        source?.url,
        source?.audioLanguage,
        sourceIndex,
        episode,
        castClientRetry,
        castClientGaveUp,
    ) {
        // Give-up blocks another immediate poll. Clearing it when a session
        // is signaled (even before the client exists) restarts this effect.
        if (castClientGaveUp) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        val wait = if (castClientRetry > 0) castClientRetryDelayMs(castClientRetry) else null
        if (castClientRetry > 0 && wait == null) {
            abandonCastToPhone(latestPlayer)
            return@LaunchedEffect
        }
        if (wait != null) delay(wait)
        if (castClientGaveUp) return@LaunchedEffect
        if (!helper.isSessionAvailable()) {
            val connecting = helper.isSessionConnecting()
            if (!castPending && !connecting) return@LaunchedEffect
            castPending = true
            // First slice ~1.8s. A session that is still connecting schedules
            // another backoff via castClientRetry instead of giving up cold.
            repeat(15) {
                delay(120)
                if (castClientGaveUp) return@LaunchedEffect
                if (helper.isSessionAvailable()) {
                    applyCastAttach(sessionUp = true)
                    return@LaunchedEffect
                }
                if (!helper.isSessionConnecting() && !castPending) return@LaunchedEffect
            }
            if (!helper.isSessionAvailable()) {
                // castPending is already true here — only retry while Cast is
                // still coming up. A dead/failed session hands back to the phone.
                if (helper.isSessionConnecting()) {
                    scheduleCastClientRetry(latestPlayer)
                } else {
                    abandonCastToPhone(latestPlayer)
                }
            }
            return@LaunchedEffect
        }
        applyCastAttach(sessionUp = true)
    }

    // While Cast is Connecting, download + cache the Quality-capped master so
    // prepare skips a second CDN round-trip on the handoff critical path.
    LaunchedEffect(
        castHelper,
        castPending,
        source?.url,
        selectedVideoId,
        isCasting,
        castClientGaveUp,
    ) {
        if (castClientGaveUp || isCasting || !castPending) {
            if (isCasting) castWarmReady = false
            return@LaunchedEffect
        }
        val helper = castHelper ?: return@LaunchedEffect
        val src = source ?: return@LaunchedEffect
        val ceiling = castMaxHeight()
        castWarmReady = false
        castHint = castTheaterWarmHint(
            pending = true,
            connecting = helper.isSessionConnecting() || castPending,
            warmReady = false,
        )
        val ok = withContext(Dispatchers.IO) { helper.warmForCast(src, ceiling) }
        if (!castAlive.get() || isCasting || !castPending) return@LaunchedEffect
        castWarmReady = ok
        castHint = castTheaterWarmHint(
            pending = true,
            connecting = helper.isSessionConnecting() || castPending,
            warmReady = ok,
        )
    }

    // Watch history often arrives after the first composition. An attach that
    // already started at 0 still takes that saved playhead, even if the phone
    // or the TV has been playing from the start for a few seconds.
    LaunchedEffect(castHelper, anilistId, episode, title, totalEpisodes, skipTimes.outro?.startMs) {
        val helper = castHelper ?: return@LaunchedEffect
        helper.noteProgress(
            if (anilistId <= 0) {
                null
            } else {
                CastProgressTarget(
                    anilistId = anilistId,
                    title = title,
                    episode = episode,
                    totalEpisodes = totalEpisodes,
                    outroStartMs = skipTimes.outro?.startMs,
                )
            },
        )
    }

    LaunchedEffect(startPositionMs, resumeAtMs) {
        if (castJoinedLive) return@LaunchedEffect
        if (!castAttachStarted) return@LaunchedEffect
        if (castSentPositionMs > 1_500L) return@LaunchedEffect
        val target = castAttachPositionMs(
            localPositionMs = latestPlayer?.currentPosition?.takeIf { it > 0L } ?: latestPosition.ms,
            resumeAtMs = resumeAtMs,
            startPositionMs = latestStartPositionMs,
            allowHistoryFallback = latestAllowHistory,
            pendingResume = true,
        )
        if (target <= 1_500L) return@LaunchedEffect
        if (castSentPositionMs >= 0L && target <= castSentPositionMs + 1_500L) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        if (isCasting) {
            helper.castPlayer.seekTo(safeSeekTarget(target, helper.castPlayer.duration, durationMs))
            castSeekArmedAt = System.currentTimeMillis()
            castSentPositionMs = target
            positionMs = target
            playhead.ms = target
            return@LaunchedEffect
        }
        if (!helper.isSessionAvailable()) return@LaunchedEffect
        val src = latestSources.getOrNull(latestSourceIndex) ?: return@LaunchedEffect
        castLoadedKey = castSourceKey()
        loadOntoCast(helper, src)
    }

    // Episode the current cast item was loaded for. A later episode must not
    // inherit this item's playhead (that seek lands at the previous ending).
    var castLoadedEpisode by remember { mutableIntStateOf(episode) }
    LaunchedEffect(episode, isCasting) {
        if (!isCasting) castLoadedEpisode = episode
    }

    // Race-dock STANDBY is armed for the phone — also warm the cast playlist
    // cache so a TV stall swap hits prepare without a cold CDN master trip.
    LaunchedEffect(
        isCasting,
        castHelper,
        shadowHost,
        shadowList.firstOrNull()?.url,
        source?.url,
        selectedVideoId,
        liveAbrNetwork,
        abrPhase,
        castHeightKey(castMaxHeight()),
    ) {
        if (!isCasting) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        if (!shadowReadyNow()) return@LaunchedEffect
        val standby = shadowList.firstOrNull() ?: return@LaunchedEffect
        if (!castStandbyPrefetchAllowed(
                casting = true,
                settledUrl = source?.url,
                standbyUrl = standby.url,
                loadInFlight = helper.isLoadInFlight(),
            )
        ) {
            return@LaunchedEffect
        }
        val ceiling = castMaxHeight()
        withContext(Dispatchers.IO) {
            helper.prefetchForCastSwitch(standby, ceiling)
        }
    }

    // Phone raced episode N+1 into PlayableWarmCache — also warm that master
    // into the cast playlist cache so credits autoplay skips a cold CDN trip.
    // warmedNext flips true before warm() finishes, so poll peek until filled.
    LaunchedEffect(
        isCasting,
        castHelper,
        warmedNext,
        anilistId,
        episode,
        audio,
        source?.url,
        selectedVideoId,
        liveAbrNetwork,
        abrPhase,
        castHeightKey(castMaxHeight()),
    ) {
        if (!isCasting || !warmedNext || anilistId <= 0) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        var lead = castNextEpisodeWarmLead(
            peeked = PlayableWarmCache.peek(anilistId, episode + 1, audio),
            settledUrl = source?.url,
        )
        // while — not repeat+return@repeat (that only ends one iteration).
        var polls = 0
        while (lead == null && polls < 40) {
            delay(250)
            if (!isCasting) return@LaunchedEffect
            lead = castNextEpisodeWarmLead(
                peeked = PlayableWarmCache.peek(anilistId, episode + 1, audio),
                settledUrl = source?.url,
            )
            polls++
        }
        val next = lead ?: return@LaunchedEffect
        if (!castNextEpisodePrefetchAllowed(
                casting = true,
                settledUrl = source?.url,
                nextUrl = next.url,
                loadInFlight = helper.isLoadInFlight(),
            )
        ) {
            return@LaunchedEffect
        }
        val ceiling = castMaxHeight()
        withContext(Dispatchers.IO) {
            helper.prefetchForCastSwitch(next, ceiling)
        }
    }

    // When quality, episode, audio language, or the relay ceiling changes
    // mid-cast, push a new load. Key the effective ceiling (not raw network
    // class) so Wi‑Fi→LTE with an unchanged clamp does not rebuffer the TV.
    val castRelayCeilingKey = castHeightKey(castMaxHeight())
    LaunchedEffect(
        source?.url,
        source?.audioLanguage,
        episode,
        selectedVideoId,
        castRelayCeilingKey,
        abrPhase,
    ) {
        if (!isCasting) return@LaunchedEffect
        // Stop the phone before the new item loads. The local player is rebuilt
        // for the new episode and would otherwise start playing beside the TV.
        runCatching {
            latestPlayer?.pause()
            latestPlayer?.playWhenReady = false
        }
        val helper = castHelper ?: return@LaunchedEffect
        val src = source ?: return@LaunchedEffect
        val ceiling = castMaxHeight()
        val chipHeight = castSelectedHeight()
        // Chip height for join-live Auto identity (0); relay for net reclamps.
        val screenItem = CastItemKey(
            anilistId = anilistId,
            episode = episode,
            url = src.url,
            audio = castAudioKey(src.audioLanguage),
            height = castMidCastIdentityHeight(
                chipHeight = chipHeight,
                relayHeight = ceiling,
                joinLiveAdopt = castJoinLiveMidCast,
            ),
        )
        val alreadyThere = helper.playingItem?.takeIf { !helper.isLoadInFlight() } ?: helper.loadedItem
        val loadedRelayKey = castHeightKey(alreadyThere?.height)
        val nextRelayKey = castHeightKey(ceiling)
        val chipUnchanged = selectedVideoId == castLastMidCastVideoId
        val loadedRank = castRelayCeilingRank(alreadyThere?.height?.takeIf { it > 0 })
        val nextRank = castRelayCeilingRank(ceiling)
        if (
            castMidCastShouldDeferNetworkOnlyReload(
                phase = abrPhase,
                loadedRelayKey = loadedRelayKey,
                nextRelayKey = nextRelayKey,
                chipUnchanged = chipUnchanged,
            )
        ) {
            if (
                castMidCastShouldReclampRelayNotReload(
                    phase = abrPhase,
                    loadedRelayKey = loadedRelayKey,
                    nextRelayKey = nextRelayKey,
                    nextRelayRank = nextRank,
                    loadedRelayRank = loadedRank,
                    chipUnchanged = chipUnchanged,
                )
            ) {
                helper.reclampRelayCeiling(ceiling)
            }
            return@LaunchedEffect
        }
        val samePlaylist = castSameItem(
            alreadyThere?.copy(height = 0),
            screenItem.copy(height = 0),
        )
        if (
            samePlaylist &&
            castMidCastShouldSkipReload(
                joinLiveAdopt = castJoinLiveMidCast,
                chipHeight = chipHeight,
                loadedHeight = castHeightKey(alreadyThere?.height),
                relayHeight = ceiling,
            )
        ) {
            // One-shot mid-cast only — keep castJoinedLive so late history
            // resume cannot seek the live receiver (especially when live
            // position was still 0 and castSentPositionMs was never stamped).
            castJoinLiveMidCast = false
            castLoadedEpisode = episode
            castLoadedKey = castSourceKey()
            castPlayheadRequested = false
            return@LaunchedEffect
        }
        // Consume mid-cast join before reload so a later class flip reclamps Auto.
        castJoinLiveMidCast = false
        castLastMidCastVideoId = selectedVideoId
        val sameEpisode = castLoadedEpisode == episode
        val pos = if (sameEpisode) {
            helper.castPlayer.currentPosition.coerceAtLeast(0L)
                .takeIf { it > 0L } ?: playhead.ms
        } else {
            startPositionMs.coerceAtLeast(0L)
        }
        castLoadedEpisode = episode
        castLoadedKey =
            "${sourceIndex}\u0000${src.url}\u0000${src.audioLanguage.orEmpty()}\u0000$episode\u0000${castHeightKey(ceiling)}"
        castSentPositionMs = pos
        castPlayheadRequested = true
        if (!sameEpisode) {
            // Drop the previous item's end so its countdown cannot skip this one.
            // The receiver clock stays on that item until the new load is ready.
            playbackEnded = false
            autoplayCancelled = false
            playhead.ms = pos
            positionMs = pos
            durationMs = 0L
            castClockStale = true
        }
        // Prefetch the next master before prepare — Sources / Quality mid-cast
        // must not pay a cold CDN trip while the settled factories stay live.
        castHint = castTheaterSwitchHint(warming = true, ready = false)
        val warmed = withContext(Dispatchers.IO) {
            helper.prefetchForCastSwitch(src, ceiling)
        }
        if (!castAlive.get() || !isCasting) return@LaunchedEffect
        castHint = castTheaterSwitchHint(warming = false, ready = warmed)
        val captions = latestLibrarySubtitles
        castSentSubtitleKey = castCaptionKey(captions)
        castLoadHooks.set(
            helper.load(
                source = src.copy(subtitles = captions),
                title = title,
                episode = episode,
                positionMs = pos,
                anilistId = anilistId,
                maxVideoHeight = ceiling,
                // Quality / audio / ceiling reloads take seconds of prepare —
                // stamp a live playhead at commit so Auto↔720p does not rewind.
                // Never fold in resumeAtMs — that history stamp can yank past a scrub.
                livePositionMs = if (sameEpisode) {
                    {
                        val phone = runCatching {
                            helper.castPlayer.currentPosition.takeIf { it > 0L } ?: 0L
                        }.getOrDefault(0L)
                        val known = runCatching { playhead.ms }.getOrDefault(0L)
                        val next = castLiveCommitPositionMs(
                            stampedMs = pos,
                            phoneMs = phone,
                            knownMs = known,
                            lateResumeMs = 0L,
                        )
                        if (next > castSentPositionMs) castSentPositionMs = next
                        next
                    }
                } else {
                    null
                },
                onReady = {
                    if (!castAlive.get()) return@load
                    runCatching {
                        latestPlayer?.pause()
                        latestPlayer?.playWhenReady = false
                    }
                    pushMute()
                    castHint = null
                    isCasting = true
                    castClockStale = false
                    if (sameEpisode) {
                        // livePositionMs already advanced castSentPositionMs —
                        // confirm against that clock; never yank back to tap-time pos.
                        catchCastPlayhead(
                            helper,
                            castSentPositionMs,
                            requested = castPlayheadRequested,
                        )
                    } else {
                        catchCastPlayhead(helper, pos, requested = true)
                        castPlayheadRequested = false
                        playbackEnded = false
                        autoplayCancelled = false
                    }
                },
                onError = { message ->
                    if (!castAlive.get()) return@load
                    val live = runCatching {
                        castHelper?.castPlayer?.currentPosition ?: playhead.ms
                    }.getOrDefault(playhead.ms)
                    failCastSource(message, live)
                },
            ),
        )
    }

    // Fill leftover cast warm slots with Race-ordered Sources siblings so a
    // glass mirror tap mid-cast hits prepare without a cold CDN master trip.
    // Composed AFTER the mid-cast load LE. Keys omit source?.url / selectedVideoId
    // so Quality taps do not restart sibling fill; a short settle delay +
    // loadInFlight abort lets the tapped switch own prepareGate first. Reserve
    // one slot for Race STANDBY that has not rememberWarm'd yet.
    LaunchedEffect(
        isCasting,
        castHelper,
        playlist,
        sourceIndex,
        hostHealthTick,
        shadowHost,
        shadowList.firstOrNull()?.url,
        liveAbrNetwork,
        abrPhase,
        castHeightKey(castMaxHeight()),
    ) {
        if (!isCasting) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        // Yield so a concurrent Sources/Quality mid-cast LE acquires prepareGate
        // before speculative sibling masters contend on the same lock.
        delay(350)
        // Poll — do not abort forever when a Quality tap started mid-delay.
        // Sibling keys omit selectedVideoId / source.url so nothing else
        // retriggers fill once the load settles.
        var loadPolls = 0
        val loadPollBudget = castSiblingWarmLoadPollBudget()
        while (helper.isLoadInFlight() && loadPolls < loadPollBudget) {
            delay(CAST_SIBLING_WARM_LOAD_POLL_MS)
            if (!isCasting) return@LaunchedEffect
            loadPolls++
        }
        if (!isCasting || helper.isLoadInFlight()) return@LaunchedEffect
        val settled = source?.url
        val standbyUrl = shadowList.firstOrNull()?.url?.takeIf { shadowReadyNow() }
        val warmUrls = helper.warmUrls()
        val standbyWarm = standbyUrl != null &&
            warmUrls.any { castWarmMatches(it, standbyUrl) }
        val reserved = castSiblingWarmStandbyReserve(
            standbyUrl = standbyUrl,
            settledUrl = settled,
            standbyAlreadyWarm = standbyWarm,
        )
        val free = castSiblingWarmSlotsFree(helper.warmKeyCount(), reserved = reserved)
        if (!castSiblingWarmAllowed(
                casting = true,
                settledUrl = settled,
                loadInFlight = helper.isLoadInFlight(),
                freeSlots = free,
            )
        ) {
            return@LaunchedEffect
        }
        val indices = castSiblingWarmIndices(
            count = playlist.size,
            playingIndex = sourceIndex,
            settledUrl = settled,
            urlOf = { playlist[it].url },
            alreadyWarm = { url ->
                warmUrls.any { castWarmMatches(it, url) } ||
                    castWarmMatches(standbyUrl, url)
            },
            scoreOf = { PlaybackHostHealth.score(playableHost(playlist[it].url)) },
            limit = free,
        )
        if (indices.isEmpty()) return@LaunchedEffect
        val ceiling = castMaxHeight()
        withContext(Dispatchers.IO) {
            for (index in indices) {
                if (helper.isLoadInFlight()) break
                val freeNow = castSiblingWarmSlotsFree(
                    warmKeyCount = helper.warmKeyCount(),
                    reserved = castSiblingWarmStandbyReserve(
                        standbyUrl = standbyUrl,
                        settledUrl = settled,
                        standbyAlreadyWarm = standbyUrl != null &&
                            helper.warmUrls().any { castWarmMatches(it, standbyUrl) },
                    ),
                )
                if (freeNow <= 0) break
                val sibling = playlist.getOrNull(index) ?: continue
                helper.prefetchForCastSwitch(sibling, ceiling)
            }
        }
    }

    // Captions often arrive after the receiver is already playing. Push the
    // sidecar files onto that item instead of leaving the TV without them.
    // Key on isCasting too — a session that becomes ready after library fill
    // must still sync the phone caption set. Do not clear castSentSubtitleKey
    // on isCasting=false alone: loadOntoCast drops that flag while the key is
    // already stamped for the in-flight MediaItem.
    LaunchedEffect(isCasting, librarySubtitles) {
        if (!castShouldPushCaptions(isCasting, castSentSubtitleKey, librarySubtitles)) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        repeat(CAST_CAPTION_PUSH_MAX_POLLS) {
            if (!castAlive.get()) return@LaunchedEffect
            val tracks = latestLibrarySubtitles
            if (!castShouldPushCaptions(isCasting || helper.casting, castSentSubtitleKey, tracks)) {
                return@LaunchedEffect
            }
            val pos = helper.castPlayer.currentPosition.coerceAtLeast(0L).takeIf { it > 0L } ?: playhead.ms
            if (helper.pushLibrarySubtitles(tracks, pos)) {
                castSentSubtitleKey = castCaptionKey(tracks)
                castHint = "Captions on your TV"
                return@LaunchedEffect
            }
            delay(CAST_CAPTION_PUSH_POLL_MS)
        }
    }

    LaunchedEffect(castHint) {
        val message = castHint ?: return@LaunchedEffect
        // Glass pill is the primary surface — Toast only for hard failures.
        val toastWorthy = message.contains("not connected", ignoreCase = true) ||
            message.contains("failed", ignoreCase = true) ||
            message.contains("Notifications", ignoreCase = true)
        if (toastWorthy) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
        delay(4_200)
        if (castHint == message) castHint = null
    }

    LaunchedEffect(player, playbackSpeed, holdBoost, isCasting) {
        val speed = if (holdBoost) 2f else playbackSpeed
        val rate = PlaybackParameters(speed)
        player?.playbackParameters = rate
        if (isCasting) castHelper?.castPlayer?.playbackParameters = rate
    }
    LaunchedEffect(playbackSpeed) {
        playerPrefs.edit().putFloat("playback_speed", playbackSpeed).apply()
    }
    LaunchedEffect(resizeMode) {
        playerPrefs.edit().putInt("resize_mode", resizeMode).apply()
    }

    LaunchedEffect(seekFlashMs) {
        if (seekFlashMs == 0L) return@LaunchedEffect
        val shown = seekFlashMs
        delay(720)
        if (seekFlashMs == shown) seekFlashMs = 0L
    }

    DisposableEffect(playerBundle) {
        ready = false
        buffering = false
        error = null
        textOptions = emptyList()
        videoOptions = emptyList()
        audioOptions = emptyList()
        val activePlayer = playerBundle?.player
        val activeSelector = playerBundle?.trackSelector
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!isCasting) {
                    ready = playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING
                    buffering = playbackState == Player.STATE_BUFFERING
                }
                if (playbackState == Player.STATE_READY) {
                    durationMs = activePlayer?.duration?.coerceAtLeast(0L) ?: 0L
                    error = null
                    // Do not clear offlineRetried here — seek/prepare READY would
                    // spend the one-shot hold before a holey download errors again.
                    // Local ExoPlayer stays ready while Chromecast plays. Do not
                    // cancel the cast end countdown from that player.
                    if (playbackEnded && !isCasting) {
                        // User scrubbed/replayed after end — clear autoplay.
                        playbackEnded = false
                        autoplayCancelled = false
                    }
                    val target = resumeAtMs
                    if (!didSeekStart && target > 1_500L && durationMs > target) {
                        activePlayer?.seekTo(target.coerceAtMost(durationMs - 1_000L))
                        positionMs = target
                        resumeAtMs = 0L
                        didSeekStart = true
                        allowHistoryFallback = false
                    }
                }
                if (playbackState == Player.STATE_ENDED && !isCasting) {
                    buffering = false
                    playbackEnded = true
                    controlsVisible = true
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val quiet = castPhoneShouldStayQuiet(
                    casting = isCasting,
                    handoff = castAttachStarted && !isCasting && !castClientGaveUp,
                    pending = castPending && !castClientGaveUp,
                    receiverReady = castMediaCommitted,
                )
                if (quiet && isPlaying) {
                    activePlayer?.pause()
                    activePlayer?.playWhenReady = false
                }
                // The TV owns the play icon once the handoff starts. A local
                // pause must not flip it, and a local start must not stick.
                if (!quiet) playing = isPlaying
            }

            override fun onTracksChanged(tracks: Tracks) {
                val built = buildTextOptions(tracks, latestLibrarySubtitles)
                val options = if (
                    isCasting &&
                    built.none { it.id != "off" && it.id != "auto" }
                ) {
                    sidecarTextOptions(latestLibrarySubtitles).ifEmpty { built }
                } else {
                    built
                }
                // Host swap can pulse Off·Auto-only text groups — keep prior
                // language rows so rematch does not unlock EN into Auto.
                val keptTexts = stickyTextLadder(fresh = options, previous = textOptions)
                textOptions = keptTexts
                selectedTextId = rematchTextId(selectedTextId, keptTexts)
                val vids = buildVideoOptions(tracks)
                // Phone and Cast: a transient Auto-only tracks pulse after a
                // host swap must not wipe the previous ladder (or rematch the
                // locked height into Auto). Theater seeds fill Cast only.
                val keptVids = stickyVideoLadder(
                    fresh = vids,
                    previous = videoOptions,
                    casting = isCasting,
                    theaterFallback = castTheaterVideoOptions(),
                )
                videoOptions = keptVids
                selectedVideoId = rematchVideoId(selectedVideoId, keptVids)
                val audios = buildAudioOptions(tracks)
                // Host swap can pulse empty audio groups — keep prior rows so
                // rematch does not unlock JA into Auto mid-failover.
                val keptAudios = stickyAudioLadder(fresh = audios, previous = audioOptions)
                audioOptions = keptAudios
                selectedAudioId = rematchAudioId(selectedAudioId, keptAudios)
                if (activeSelector != null) {
                    applyTextSelection(activeSelector, selectedTextId, keptTexts, subsEnabled)
                    applyVideoSelection(activeSelector, selectedVideoId, keptVids)
                    applyAudioSelection(activeSelector, selectedAudioId, keptAudios)
                }
            }

            override fun onPlayerError(e: PlaybackException) {
                val raw = activePlayer?.currentPosition?.coerceAtLeast(0L) ?: playhead.ms
                val pos = phonePlaybackLiveMs(
                    playerPositionMs = raw,
                    positionMs = positionMs,
                    playheadMs = playhead.ms,
                    resumeAtMs = resumeAtMs,
                )
                applyPlaybackError(activePlayer, e, pos, fromCast = false)
            }
        }
        activePlayer?.addListener(listener)
        if (activePlayer != null) PlaybackSessions.hold(context, activePlayer)
        onDispose {
            PlaybackSessions.release(context, activePlayer)
            val view = playerViewRef
            if (view != null && view.player === activePlayer) view.player = null
            activePlayer?.removeListener(listener)
            activePlayer?.release()
        }
    }

    LaunchedEffect(playlist, playAttempt) {
        val live = playhead.ms
        sourceIndex = 0
        // A Sub/Dub reload reuses this screen. Keep the live playhead instead of
        // seeking back to the position from when playback first started.
        resumeAtMs = if (live > 1_500L) live else startPositionMs
        didSeekStart = false
        allowHistoryFallback = live <= 1_500L
        if (playlist.isEmpty()) error = "No playable source"
    }

    // Parent may load watch-history into startPositionMs after first composition.
    LaunchedEffect(startPositionMs) {
        if (!didSeekStart && allowHistoryFallback && startPositionMs > resumeAtMs) {
            resumeAtMs = startPositionMs
        }
    }

    // Apply resume even if READY already fired before history arrived.
    // Duration is a key so a length that arrives late can still seek. A file
    // that stays shorter than the target never seeks, and the progress loop
    // drops that hold instead of freezing history.
    LaunchedEffect(resumeAtMs, player, ready, didSeekStart, durationMs) {
        val p = player ?: return@LaunchedEffect
        if (didSeekStart || !ready || resumeAtMs <= 1_500L) return@LaunchedEffect
        val d = p.duration
        if (d <= resumeAtMs) return@LaunchedEffect
        p.seekTo(resumeAtMs.coerceAtMost(d - 1_000L))
        positionMs = resumeAtMs
        resumeAtMs = 0L
        didSeekStart = true
        allowHistoryFallback = false
    }

    LaunchedEffect(subsEnabled, selectedTextId, textOptions, trackSelector) {
        val selector = trackSelector ?: return@LaunchedEffect
        applyTextSelection(selector, selectedTextId, textOptions, subsEnabled)
    }

    // CastPlayer ignores the local TrackSelector — push captions onto MediaTracks.
    LaunchedEffect(isCasting, subsEnabled, selectedTextId, textOptions, librarySubtitles) {
        if (!isCasting) return@LaunchedEffect
        syncCastSubtitles()
    }

    // Local ExoPlayer may already be paused with empty track groups; still list
    // the library captions in the menu while casting.
    LaunchedEffect(isCasting, librarySubtitles, textOptions) {
        if (!isCasting) return@LaunchedEffect
        val external = librarySubtitles
        if (external.isEmpty()) return@LaunchedEffect
        if (textOptions.any { it.id != "off" && it.id != "auto" }) return@LaunchedEffect
        textOptions = sidecarTextOptions(external)
    }

    LaunchedEffect(selectedVideoId, videoOptions, trackSelector) {
        val selector = trackSelector ?: return@LaunchedEffect
        applyVideoSelection(selector, selectedVideoId, videoOptions)
    }

    LaunchedEffect(selectedAudioId, audioOptions, trackSelector) {
        val selector = trackSelector ?: return@LaunchedEffect
        applyAudioSelection(selector, selectedAudioId, audioOptions)
    }

    LaunchedEffect(subStyle, isCasting, castHelper) {
        if (!isCasting) return@LaunchedEffect
        val helper = castHelper ?: return@LaunchedEffect
        val alpha = (subStyle.bgAlpha.coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255)
        val (bg, window) = when (subStyle.bgMode) {
            SubBgMode.None -> AndroidColor.TRANSPARENT to AndroidColor.TRANSPARENT
            SubBgMode.Soft -> AndroidColor.TRANSPARENT to AndroidColor.argb((alpha * 0.7f).toInt(), 0, 0, 0)
            SubBgMode.Blur -> AndroidColor.argb((alpha * 0.62f).toInt(), 0, 0, 0) to
                AndroidColor.argb(alpha, 0, 0, 0)
            SubBgMode.Solid -> AndroidColor.argb(alpha, 0, 0, 0) to AndroidColor.TRANSPARENT
        }
        helper.applyTextTrackStyle(
            site.anikitty.app.cast.castTextTrackStyle(
                foregroundColor = subStyle.color,
                backgroundColor = bg,
                windowColor = window,
                edgeType = subStyle.edgeType,
                sizeSp = subStyle.sizeSp,
                bold = subStyle.bold,
                italic = subStyle.italic,
                typeface = subStyle.typeface.name,
            ),
        )
    }
    LaunchedEffect(subStyle, playerViewRef) {
        applyCaptionStyle(playerViewRef, subStyle)
        context.getSharedPreferences("anikitty_player", 0).edit()
            .putInt("sub_style_v", SUB_STYLE_VERSION)
            .putFloat("sub_size_sp", subStyle.sizeSp)
            .putFloat("sub_bottom", subStyle.bottomPad)
            .putInt("sub_color", subStyle.color)
            .putString("sub_bg_mode", subStyle.bgMode.name)
            .putBoolean("sub_bg", subStyle.bgMode != SubBgMode.None)
            .putInt("sub_edge", subStyle.edgeType)
            .putBoolean("sub_bold", subStyle.bold)
            .putBoolean("sub_italic", subStyle.italic)
            .putFloat("sub_bg_alpha", subStyle.bgAlpha)
            .putString("sub_typeface", subStyle.typeface.name)
            .apply()
    }

    LaunchedEffect(activePlayer, scrubbing, isCasting, nearEndDismissed, playbackEnded, nextTriggered, episode) {
        var lastProgressAt = 0L
        var heldResumeMs = 0L
        var lastSkipKey: String? = null
        var lastAutoSkippedKey: String? = null
        var lastMinute = -2
        // Stale CastPlayer position/duration belong to the previous item until
        // this episode has buffered or reached ready.
        var castItemStarted = false
        var castLeftEnding = false
        var stallBuffered = -1L
        var stallSince = 0L
        var watchedCastUrl: String? = null
        // After failCastSource walks mirrors, wait until Cast media identity
        // matches the new URL (and load is not in flight) before BUFFERING
        // can re-arm — leftover predecessor BUFFERING must not burn the budget.
        var awaitSuccessorReady = false
        val p = activePlayer
        while (p != null) {
            if (!scrubbing) {
                // A new episode releases this player. Reading it afterwards
                // throws and takes the process down, so this tick just stops.
                val clock = runCatching { playerClock(p) }.getOrNull() ?: break
                val rawPos = clock.positionMs
                val rawDur = clock.durationMs
                val castUrl = latestSources.getOrNull(latestSourceIndex)?.url
                val urlChanged = !castUrl.isNullOrBlank() && castUrl != watchedCastUrl
                val arm = castStallArmAfterSourceChange(
                    prevUrl = watchedCastUrl,
                    nextUrl = castUrl,
                    castItemStarted = castItemStarted,
                    stallBuffered = stallBuffered,
                    stallSince = stallSince,
                )
                castItemStarted = arm.castItemStarted
                stallBuffered = arm.stallBuffered
                stallSince = arm.stallSince
                // Always reset await on URL change — even when already disarmed
                // so a prior load pulse cannot satisfy the next walk.
                if (urlChanged) {
                    awaitSuccessorReady = true
                    castFailUrl[0] = null
                }
                watchedCastUrl = castUrl
                val helperNow = castHelper
                val loadInFlight = helperNow?.isLoadInFlight() == true
                val mediaMatches = !castUrl.isNullOrBlank() && helperNow != null && run {
                    val live = helperNow.playingItem?.takeIf { !helperNow.isLoadInFlight() }
                        ?: helperNow.loadedItem
                    live?.url == castUrl
                }
                if (isCasting && !castClockStale) {
                    val successor = castSuccessorRearm(
                        awaitSuccessor = awaitSuccessorReady,
                        playbackState = clock.state,
                        stateReady = Player.STATE_READY,
                        stateBuffering = Player.STATE_BUFFERING,
                        loadInFlight = loadInFlight,
                        mediaMatchesSuccessor = mediaMatches,
                    )
                    if (successor != null) {
                        castItemStarted = successor.castItemStarted
                        stallBuffered = successor.stallBuffered
                        stallSince = successor.stallSince
                        awaitSuccessorReady = false
                    } else if (
                        !awaitSuccessorReady &&
                        (clock.state == Player.STATE_READY ||
                            clock.state == Player.STATE_BUFFERING)
                    ) {
                        castItemStarted = true
                    }
                }
                val trustCastClock = (!isCasting || castItemStarted) && !castClockStale
                val seekGraceActive = !isCasting &&
                    phoneSeekSuppressesStall(
                        seekArmedAtMs = phoneSeekArmedAt,
                        nowMs = System.currentTimeMillis(),
                    )
                val pos = if (trustCastClock) {
                    if (isCasting) {
                        rawPos.also { playhead.ms = it }
                    } else {
                        phoneProgressClockMs(
                            rawPlayerMs = rawPos,
                            positionMs = positionMs,
                            playheadMs = playhead.ms,
                            resumeAtMs = resumeAtMs,
                            seekGraceActive = seekGraceActive,
                        ).also { playhead.ms = it }
                    }
                } else {
                    playhead.ms
                }
                if (trustCastClock && rawDur > 0 && rawDur != durationMs) durationMs = rawDur
                if (!isCasting && p is ExoPlayer) {
                    val format = p.videoFormat
                    val height = format?.height ?: 0
                    if (height > 0 && height != renderedHeight) {
                        renderedHeight = height
                        val bitrate = format?.bitrate ?: 0
                        if (bitrate > 200_000) {
                            playerPrefs.edit().putInt("last_video_bitrate", bitrate).apply()
                        }
                    }
                    val nowMs = System.currentTimeMillis()
                    val seekSuppressing = phoneSeekSuppressesStall(
                        seekArmedAtMs = phoneSeekArmedAt,
                        nowMs = nowMs,
                    )
                    if (seekSuppressing) {
                        phoneTrickleStallAgeMs = -1L
                        val cleared = phoneSeekGraceClearsStall(
                            seekSuppressing = true,
                            stallBuffered = stallBuffered,
                            stallSince = stallSince,
                        )
                        stallBuffered = cleared.stallBuffered
                        stallSince = cleared.stallSince
                    } else {
                        val buffered = clock.bufferedMs
                        val stalled = clock.playWhenReady &&
                            !clock.playing &&
                            clock.state == Player.STATE_BUFFERING
                        val offlineHold = offlinePlaybackHoldsSource(playingOffline)
                        val shadowLeaveReady = shadowReadyNow(leaveOffline = true)
                        val budget = if (offlineHold) {
                            offlineCacheStallBudgetMs(shadowLeaveReady)
                        } else {
                            shadowStallBudgetMs(shadowReadyNow())
                        }
                        val tick = trickleStallTick(
                            prevBuffered = stallBuffered,
                            stallSince = stallSince,
                            nowBuffered = buffered,
                            nowMs = nowMs,
                            stalled = stalled,
                            budgetMs = budget,
                        )
                        stallBuffered = tick.stallBuffered
                        stallSince = tick.stallSince
                        phoneTrickleStallAgeMs = foldPhoneTrickleStallAgeMs(
                            stalled = stalled,
                            stallSince = tick.stallSince,
                            nowMs = nowMs,
                        )
                        if (tick.trip && offlineHold) {
                            // Zombie BUFFERING on file:// / HLS-cache never fires
                            // onPlayerError — mirror the offline error hold/leave
                            // path instead of sitting on a spinner forever.
                            stallSince = 0L
                            phoneTrickleStallAgeMs = -1L
                            val resumeMs = phonePlaybackLiveMs(
                                playerPositionMs = pos,
                                positionMs = positionMs,
                                playheadMs = playhead.ms,
                                resumeAtMs = resumeAtMs,
                            )
                            when (
                                val action = offlineCacheStallAction(
                                    offlineRetried = offlineRetried,
                                    shadowLeaveReady = shadowLeaveReady,
                                )
                            ) {
                                OfflineCacheStallAction.HoldRetry -> {
                                    offlineRetried = true
                                    recoveryNote = offlineCacheStallRecoveryNote(action)
                                    runCatching {
                                        p.seekTo(resumeMs)
                                        p.prepare()
                                        p.playWhenReady = true
                                    }
                                }
                                OfflineCacheStallAction.LeaveShadow -> {
                                    if (!swapToShadow(resumeMs, leaveOffline = true)) {
                                        val arming = offlineProgressiveStandbyArming(
                                            playbackLocal = playbackLocal,
                                            playingOffline = playingOffline,
                                            playbackReady = ready,
                                            shadowLeaveReady = shadowLeaveReady,
                                        )
                                        recoveryNote = offlineCacheStallRecoveryNote(
                                            OfflineCacheStallAction.None,
                                            standbyArming = arming,
                                        )
                                    }
                                }
                                OfflineCacheStallAction.None -> {
                                    val arming = offlineProgressiveStandbyArming(
                                        playbackLocal = playbackLocal,
                                        playingOffline = playingOffline,
                                        playbackReady = ready,
                                        shadowLeaveReady = shadowLeaveReady,
                                    )
                                    recoveryNote = offlineCacheStallRecoveryNote(
                                        action,
                                        standbyArming = arming,
                                    )
                                }
                            }
                        } else if (tick.trip) {
                        // Trickle past budget → walk / shadow / fresh resolve.
                        // Never gate only on healthy peers — Race-score last mirror
                        // mid-list with deadHosts full must still recoverExhausted.
                        stallSince = 0L
                        phoneTrickleStallAgeMs = -1L
                        val failoverLive = phonePlaybackLiveMs(
                            playerPositionMs = pos,
                            positionMs = positionMs,
                            playheadMs = playhead.ms,
                            resumeAtMs = resumeAtMs,
                        )
                        val decision = sourceFailover(
                            index = latestSourceIndex,
                            count = latestSources.size,
                            livePositionMs = failoverLive,
                            heldResumeMs = resumeAtMs,
                            historyMs = startPositionMs,
                            allowHistory = allowHistoryFallback,
                        )
                        // Race-score next may be earlier than playlist forward —
                        // never gate on decision.nextIndex (forward-only).
                        // During settle: leave playlist alone — do not note the
                        // new first host (player URI is still the dead CDN).
                        if (!settleStallShouldSinkPlaylistHost(settleAfterResolve)) {
                            // wait for setMediaItem
                        } else {
                            val failedHost = playbackHost(latestSources.getOrNull(latestSourceIndex)?.url.orEmpty())
                            if (failedHost.isNotEmpty()) PlaybackHostHealth.note(failedHost, ok = false)
                            if (
                                phoneSettleAllowsShadowSwap(refreshingSources, settleAfterResolve) &&
                                promotePeekedShadow(decision.resumeMs)
                            ) {
                                // recoverGen bumped inside swapToShadow
                            } else if (
                                stallExhaustedShouldDeferToRefresh(
                                    refreshingSources,
                                    settleAfterResolve,
                                )
                            ) {
                                // refresh owns overlay — no walk
                            } else if (!swapToShadow(decision.resumeMs)) {
                                val next = nextIndexSkippingDead(fromCast = false)
                                if (next != null) {
                                    resumeAtMs = decision.resumeMs
                                    positionMs = decision.resumeMs
                                    playhead.ms = decision.resumeMs
                                    didSeekStart = false
                                    allowHistoryFallback = false
                                    sourceIndex = next
                                } else {
                                    recoverExhausted(
                                        message = "Stream stalled",
                                        resumeMs = decision.resumeMs,
                                        fromCast = false,
                                    )
                                }
                            }
                        }
                        }
                    }
                } else if (isCasting) {
                    val nowMs = System.currentTimeMillis()
                    val seekSuppressing = castPending ||
                        castSeekSuppressesStall(
                            seekArmedAtMs = castSeekArmedAt,
                            nowMs = nowMs,
                        )
                    // Wipe pre-seek stall so the first post-grace tick starts a
                    // fresh budget instead of tripping on an aged stallSince.
                    if (seekSuppressing) {
                        castTrickleStallAgeMs = -1L
                        val cleared = castSeekGraceClearsStall(
                            seekSuppressing = true,
                            stallBuffered = stallBuffered,
                            stallSince = stallSince,
                        )
                        stallBuffered = cleared.stallBuffered
                        stallSince = cleared.stallSince
                    } else if (
                        castTrickleStallAllowed(
                            isCasting = true,
                            castItemStarted = castItemStarted,
                            castClockStale = castClockStale,
                            seekingOrLoadInFlight = false,
                        )
                    ) {
                        // CastPlayer soft-stall — same trickle detector, wider budget.
                        // Cast bufferedPosition tracks playhead, not a growing buffer.
                        val buffered = clock.bufferedMs
                        val stalled = clock.playWhenReady &&
                            !clock.playing &&
                            clock.state == Player.STATE_BUFFERING
                        val budget = castStallBudgetMs(shadowReadyNow())
                        val tick = trickleStallTick(
                            prevBuffered = stallBuffered,
                            stallSince = stallSince,
                            nowBuffered = buffered,
                            nowMs = nowMs,
                            stalled = stalled,
                            budgetMs = budget,
                        )
                        stallBuffered = tick.stallBuffered
                        stallSince = tick.stallSince
                        castTrickleStallAgeMs = foldCastTrickleStallAgeMs(
                            stalled = stalled,
                            stallSince = tick.stallSince,
                            nowMs = nowMs,
                        )
                        // Phone soft-stall parity: settle → defer; mid-refresh →
                        // shadow only; otherwise failCastSource (shadow → walk).
                        if (tick.trip) {
                            stallSince = 0L
                            castTrickleStallAgeMs = -1L
                            val liveMs = maxOf(pos, resumeAtMs)
                            when (
                                castTrickleStallAction(
                                    refreshingSources = refreshingSources,
                                    settleAfterResolve = settleAfterResolve,
                                )
                            ) {
                                CastTrickleAction.Defer -> Unit
                                CastTrickleAction.ShadowOnly -> {
                                    val decision = sourceFailover(
                                        index = latestSourceIndex,
                                        count = latestSources.size,
                                        livePositionMs = liveMs,
                                        heldResumeMs = resumeAtMs,
                                        historyMs = latestStartPositionMs,
                                        allowHistory = latestAllowHistory,
                                    )
                                    promotePeekedShadow(decision.resumeMs)
                                }
                                CastTrickleAction.FailCast -> {
                                    failCastSource(
                                        message = "Stream stalled on Chromecast",
                                        liveMs = liveMs,
                                    )
                                }
                            }
                        }
                    } else {
                        castTrickleStallAgeMs = -1L
                    }
                }
                val d = if (trustCastClock) rawDur else 0L
                if (clock.playing != playing) playing = clock.playing
                if (isCasting) {
                    val nowBuffering = clock.state == Player.STATE_BUFFERING
                    if (nowBuffering != buffering) buffering = nowBuffering
                }
                val nowReady = clock.state == Player.STATE_READY ||
                    clock.state == Player.STATE_BUFFERING ||
                    isCasting
                if (nowReady != ready) ready = nowReady
                val active = skipTimes.activeAt(pos)
                val skipKey = if (active == null) null else "${active.first}:${active.second.endMs}"
                if (skipKey != lastSkipKey) {
                    lastSkipKey = skipKey
                    shownSkip = active
                }
                if (active != null && skipKey != lastAutoSkippedKey) {
                    val (kind, iv) = active
                    val shouldAuto = kind == "recap" ||
                        (autoSkip && (kind == "intro" || kind == "credits" || kind == "preview"))
                    if (shouldAuto) {
                        lastAutoSkippedKey = skipKey
                        // CastPlayer and ExoPlayer share this seek path.
                        val landed = safeSeekTarget(iv.endMs, rawDur, durationMs)
                        runCatching { p.seekTo(landed) }
                        val seekStamp = System.currentTimeMillis()
                        phoneSeekArmedAt = seekStamp
                        if (isCasting) castSeekArmedAt = seekStamp
                        playhead.ms = landed
                        positionMs = landed
                        resumeAtMs = landed
                        didSeekStart = false
                        allowHistoryFallback = false
                    }
                }
                val dur = if (d > 0) d else if (trustCastClock) durationMs else 0L
                if (trustCastClock && dur > 0L && pos < dur - 5_000L) castLeftEnding = true
                // CastPlayer stays IDLE when the item finishes (playWhenReady
                // still true). Ignore that until this episode has actually played
                // away from the previous item's ending.
                if (
                    isCasting &&
                    castItemStarted &&
                    castLeftEnding &&
                    !playbackEnded &&
                    dur >= NEAR_END_MIN_DURATION_MS &&
                    pos >= dur - 1_500L &&
                    !clock.playing &&
                    clock.playWhenReady &&
                    clock.state == Player.STATE_IDLE
                ) {
                    playbackEnded = true
                    controlsVisible = true
                }
                val remaining = (dur - pos).coerceAtLeast(0L)
                val offer = onNextEpisode != null &&
                    !playbackEnded &&
                    !nearEndDismissed &&
                    !nextTriggered &&
                    dur >= NEAR_END_MIN_DURATION_MS &&
                    remaining in 1L..NEAR_END_THRESHOLD_MS
                if (offer != nearEndOffer) nearEndOffer = offer
                val mins = if (dur > 30_000L) (remaining / 60_000L).toInt() else -1
                if (mins != lastMinute) {
                    lastMinute = mins
                    shelfMinutes = mins
                }
                val requestedResume = maxOf(
                    resumeAtMs,
                    positionMs,
                    if (!didSeekStart && allowHistoryFallback) startPositionMs else 0L,
                )
                heldResumeMs = reachableResumeMs(
                    armedResumeMs(heldResumeMs, requestedResume),
                    liveDurationForResume(rawDur, trustCastClock),
                )
                val waitingResume = resumeStillAhead(heldResumeMs, pos)
                if (!waitingResume) heldResumeMs = 0L
                if (progressSaveDue(pos, lastProgressAt, openingSeekPending = waitingResume)) {
                    lastProgressAt = pos
                    // Chromecast progress is owned by CastPlaybackService from
                    // the receiver clock — dual writers stamped the wrong row
                    // during handoff / episode switches.
                    if (!isCasting) {
                        latestOnProgress?.invoke(pos, dur, latestSkip)
                    }
                }
            }
            delay(250)
        }
    }

    DisposableEffect(episode) {
        // Capture this episode's saver. rememberUpdatedState would already
        // point at the next episode by the time dispose runs. The credits
        // marker is read here, while this effect is still the one leaving:
        // the loader below replaces it only after this dispose.
        val flush = onProgress
        onDispose {
            flush?.invoke(playhead.ms, durationMs, skipTimes)
        }
    }

    LaunchedEffect(source?.url, source?.skip, durationMs, episode, titleHint) {
        val durationSec = if (durationMs > 0L) durationMs / 1000.0 else 0.0
        val provider = source?.skip ?: SkipTimes()
        val own = chooseSkip(provider, durationSec = durationSec)
        val malId = malIdFromTitleHint(titleHint)
        val stamps = if ((own.intro == null || own.outro == null) && durationSec > 0.0 && malId > 0 && episode > 0) {
            runCatching { loadAniSkip(malId, episode) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        // This source's markers win. AniSkip fills a side this stream did not send.
        skipTimes = chooseSkip(provider, stamps, durationSec)
    }

    LaunchedEffect(nearEndOffer, showEndAutoplay) {
        if (nearEndOffer || showEndAutoplay) {
            controlsVisible = true
        }
    }

    LaunchedEffect(sleepChoice) {
        if (sleepChoice <= 0) return@LaunchedEffect
        val minutes = sleepChoice
        sleepArmedAt = System.currentTimeMillis()
        delay(minutes * 60_000L)
        if (sleepChoice != minutes) return@LaunchedEffect
        latestActive?.pause()
        playing = false
        controlsVisible = true
        sleepNote = "Sleep timer paused playback"
        sleepChoice = 0
    }

    LaunchedEffect(sleepChoice) {
        if (sleepChoice <= 0) return@LaunchedEffect
        while (sleepChoice > 0) {
            delay(30_000)
            sleepTick++
        }
    }

    LaunchedEffect(playbackEnded, sleepChoice) {
        if (!playbackEnded || sleepChoice != -1) return@LaunchedEffect
        autoplayCancelled = true
        sleepNote = "Sleep timer stopped at the end of this episode"
        sleepChoice = 0
        controlsVisible = true
    }

    LaunchedEffect(showEndAutoplay, episode, autoplayCancelled, nextTriggered) {
        if (!showEndAutoplay || autoplayCancelled || nextTriggered) return@LaunchedEffect
        for (sec in AUTOPLAY_COUNTDOWN_SEC downTo 1) {
            autoplaySecLeft = sec
            delay(1_000)
            if (autoplayCancelled || !playbackEnded || nextTriggered) return@LaunchedEffect
        }
        goNextEpisode()
    }

    LaunchedEffect(nextTriggered) {
        if (!nextTriggered) return@LaunchedEffect
        // If resolve fails, parent keeps this episode — allow retry.
        delay(15_000)
        nextTriggered = false
    }

    LaunchedEffect(controlsVisible, playing, scrubbing, panel, isCasting, nearEndOffer, showEndAutoplay, chromeFocused, controlsLocked) {
        if (nearEndOffer || showEndAutoplay) return@LaunchedEffect
        // Keep chrome up while locked so the unlock control stays reachable.
        if (controlsLocked) return@LaunchedEffect
        if (controlsVisible && playing && !scrubbing && panel == PlayerMenuPage.None && !chromeFocused) {
            delay(if (isCasting) 5_500 else 3_800)
            controlsVisible = false
        }
    }

    fun toggleMute() {
        val next = !muted
        muted = next
        if (isCasting) {
            castHelper?.setTvMuted(next)
        } else {
            val level = if (next) 0f else 1f
            castHelper?.heldVolume = level
            activePlayer?.volume = level
            player?.volume = level
        }
        controlsVisible = true
    }

    DisposableEffect(isCasting) {
        if (isCasting) {
            CastHardwareVolume.onStep = { direction ->
                if (direction == 0) {
                    toggleMute()
                    true
                } else {
                    val delta = if (direction > 0) 0.05f else -0.05f
                    val level = castHelper?.adjustDeviceVolume(delta)
                    if (level == null) {
                        false
                    } else {
                        if (direction > 0 && level > 0.02f && muted) {
                            muted = false
                            castHelper?.setTvMuted(false)
                        }
                        gestureHud = GestureHud(
                            kind = GestureHudKind.Volume,
                            level = level,
                            caption = "TV",
                        )
                        true
                    }
                }
            }
        }
        onDispose { CastHardwareVolume.onStep = null }
    }

    LaunchedEffect(player, muted) {
        pushMute()
    }

    DisposableEffect(player, volumeBoost, muted) {
        val exo = player as? ExoPlayer
        fun applyBoost() {
            val session = exo?.audioSessionId ?: androidx.media3.common.C.AUDIO_SESSION_ID_UNSET
            val gain = when {
                muted || volumeBoost <= 0 || session == androidx.media3.common.C.AUDIO_SESSION_ID_UNSET -> 0
                volumeBoost == 1 -> 250
                volumeBoost == 2 -> 600
                else -> 1000
            }
            if (loudnessHold.session == session && loudnessHold.gain == gain &&
                (gain == 0 || loudnessHold.effect != null)
            ) {
                return
            }
            loudnessHold.effect?.release()
            loudnessHold.effect = null
            loudnessHold.session = session
            loudnessHold.gain = gain
            if (gain == 0) return
            loudnessHold.effect = runCatching {
                android.media.audiofx.LoudnessEnhancer(session).apply {
                    setTargetGain(gain)
                    enabled = true
                }
            }.getOrNull()
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) = applyBoost()
        }
        exo?.addListener(listener)
        playerPrefs.edit().putInt("volume_boost", volumeBoost).apply()
        applyBoost()
        onDispose {
            exo?.removeListener(listener)
            loudnessHold.release()
        }
    }

    fun seekBy(deltaMs: Long, revealControls: Boolean = true) {
        // Connecting without a committed MediaItem would move the phone.
        // Once media is committed, activePlayer is CastPlayer — allow scrub.
        if (!castTransportLive && !castClientGaveUp && (castAttachStarted || castPending)) return
        val p = activePlayer ?: return
        val target = safeSeekTarget(p.currentPosition + deltaMs, p.duration, durationMs)
        p.seekTo(target)
        val seekStamp = System.currentTimeMillis()
        phoneSeekArmedAt = seekStamp
        if (isCasting) castSeekArmedAt = seekStamp
        positionMs = target
        playhead.ms = target
        resumeAtMs = target
        didSeekStart = false
        allowHistoryFallback = false
        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
        val sameDir = seekFlashMs == 0L ||
            (seekFlashMs > 0L && deltaMs > 0L) ||
            (seekFlashMs < 0L && deltaMs < 0L)
        seekFlashMs = if (sameDir) seekFlashMs + deltaMs else deltaMs
        // Double-tap side seek keeps chrome down (Plex/YouTube) — only the flash HUD.
        if (revealControls && !controlsLocked) controlsVisible = true
    }

    fun skipTo(endMs: Long) {
        if (!castTransportLive && !castClientGaveUp && (castAttachStarted || castPending)) return
        val p = activePlayer ?: return
        // Prefer the remote CastPlayer when casting — same skip markers as local.
        val target = safeSeekTarget(endMs, p.duration, durationMs)
        p.seekTo(target)
        val seekStamp = System.currentTimeMillis()
        phoneSeekArmedAt = seekStamp
        if (isCasting) castSeekArmedAt = seekStamp
        positionMs = target
        playhead.ms = target
        resumeAtMs = target
        didSeekStart = false
        allowHistoryFallback = false
        controlsVisible = true
    }

    fun pickQuality(index: Int) {
        if (index == sourceIndex || index !in playlist.indices) return
        resumeAtMs = glassStandbyResumeMs(
            playerPositionMs = activePlayer?.currentPosition,
            playheadMs = playhead.ms,
        )
        didSeekStart = false
        allowHistoryFallback = false
        // Keep the user's resolution lock across mirror switches when possible.
        sourceIndex = index
        panel = PlayerMenuPage.None
        controlsVisible = true
    }

    val activeSkip = shownSkip
    val qualityLabel = when {
        selectedVideoId != "auto" ->
            videoOptions.firstOrNull { it.id == selectedVideoId }?.label ?: selectedVideoId
        renderedHeight >= 2160 -> "Auto · 2160p"
        renderedHeight >= 1440 -> "Auto · 1440p"
        renderedHeight >= 1080 -> "Auto · 1080p"
        renderedHeight >= 720 -> "Auto · 720p"
        renderedHeight > 0 -> "Auto · ${renderedHeight}p"
        videoOptions.any { it.height > 0 } -> "Auto"
        else -> source?.label ?: "Quality"
    }
    val subLabel = when {
        !subsEnabled -> "Off"
        selectedTextId == "auto" -> "Auto"
        else -> textOptions.firstOrNull { it.id == selectedTextId }?.label ?: "Subs"
    }
    val audioLabel = if (audio == "dub") "Dub" else "Sub"

    fun enterPip() {
        if (
            playbackEnded || isCasting || castPending ||
            (castAttachStarted && !isCasting && !castClientGaveUp)
        ) {
            return
        }
        val host = activity ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!host.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val rect = android.graphics.Rect()
        playerViewRef?.getGlobalVisibleRect(rect)
        val params = PipAutoEnter.params(
            activity = host,
            autoEnter = true,
            videoWidth = player?.videoSize?.width ?: 0,
            videoHeight = player?.videoSize?.height ?: renderedHeight,
            sourceRect = rect,
            playing = playing,
        )
        val entered = try {
            host.enterPictureInPictureMode(params)
        } catch (_: IllegalStateException) {
            false
        }
        if (entered) {
            panel = PlayerMenuPage.None
            controlsVisible = false
        }
    }

    val handoffToCast = castAttachStarted && !isCasting && !castClientGaveUp
    // Badge / theater pill while connecting — does NOT blank PlayerView.
    val castChromeUp = castHandoffChromeVisible(
        casting = isCasting,
        handoff = castAttachStarted && !castClientGaveUp,
        pending = castPending && !castClientGaveUp,
    )
    // Blank the phone surface only after TV media commit / settle — otherwise
    // a racing first load left a black stage and needed a second episode tap.
    val castScreenUp = castBlanksPhoneSurface(
        casting = isCasting,
        mediaCommitted = castMediaCommitted,
    )
    // Block transport only after the TV owns audio — pending handoff keeps the phone live.
    fun castHandoffInFlight(): Boolean = phoneQuietNow && !castTransportLive
    fun playOnScreen() {
        if (castHandoffInFlight()) return
        (if (castTransportLive) castHelper?.castPlayer else player)?.play()
    }
    fun pauseOnScreen() {
        if (castHandoffInFlight()) return
        (if (castTransportLive) castHelper?.castPlayer else player)?.pause()
    }
    fun toggleOnScreen() {
        if (castHandoffInFlight()) return
        val current = if (castTransportLive) castHelper?.castPlayer else player
        current?.let { if (it.isPlaying) it.pause() else it.play() }
    }
    val castBlocks = castBlocksPictureInPicture(isCasting, castPending, handoffToCast)
    val autoPip = shouldAutoEnterPip(
        localPlaying = playing && player?.isPlaying == true,
        playbackEnded = playbackEnded,
        castBlocks = castBlocks,
        playWhenReady = player?.playWhenReady == true,
    )
    var inPip by remember {
        mutableStateOf(activity?.isInPictureInPictureMode == true)
    }
    LaunchedEffect(inPip, subStyle, playerViewRef) {
        applyCaptionStyle(
            playerViewRef,
            if (inPip) pipCaptionStyle(subStyle) else subStyle,
            scale = if (inPip) 0.72f else 1f,
        )
    }
    DisposableEffect(activity) {
        val host = activity as? ComponentActivity
        if (host == null) return@DisposableEffect onDispose {}
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            inPip = info.isInPictureInPictureMode
            if (info.isInPictureInPictureMode) {
                panel = PlayerMenuPage.None
                controlsVisible = false
            }
        }
        host.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            host.removeOnPictureInPictureModeChangedListener(listener)
            PipAutoEnter.update(host, allowed = false)
        }
    }
    SideEffect {
        PipControls.onPlayPause = { toggleOnScreen() }
        PipControls.onSeek = { delta -> seekBy(delta) }
    }
    DisposableEffect(Unit) {
        onDispose {
            PipControls.onPlayPause = null
            PipControls.onSeek = null
        }
    }
    // Re-stamp PiP params when play/pause flips so the remote action glyph stays honest.
    LaunchedEffect(autoPip, activity, renderedHeight, playerViewRef, playing) {
        val host = activity ?: return@LaunchedEffect
        val rect = android.graphics.Rect()
        playerViewRef?.getGlobalVisibleRect(rect)
        PipAutoEnter.update(
            activity = host,
            allowed = autoPip,
            videoWidth = player?.videoSize?.width ?: 0,
            videoHeight = player?.videoSize?.height?.takeIf { it > 0 } ?: renderedHeight,
            sourceRect = rect,
            playing = playing,
        )
    }

    @Composable
    fun SettingsRoot(compact: Boolean) {
        val speedValue = if (kotlin.math.abs(playbackSpeed - 1f) < 0.01f) "Normal" else speedLabel(playbackSpeed)
        PlayerMenuRow(
            label = "Play Speed",
            value = speedValue,
            icon = Icons.Outlined.PlayCircle,
            showChevron = true,
            onClick = { panel = PlayerMenuPage.Speed },
        )
        PlayerMenuRow(
            label = "Sources",
            value = source?.serverName?.takeIf { it.isNotBlank() }
                ?: source?.label?.takeIf { it.isNotBlank() }
                ?: if (playlist.isNotEmpty()) "Source ${sourceIndex + 1} of ${playlist.size}" else "None",
            icon = Icons.Outlined.VideoLibrary,
            showChevron = true,
            onClick = {
                sourcePanelFocus = true
                panel = PlayerMenuPage.Quality
            },
        )
        PlayerMenuRow(
            label = "Quality",
            value = menuQualityValue(qualityLabel),
            icon = Icons.Outlined.Equalizer,
            showChevron = true,
            onClick = {
                sourcePanelFocus = false
                panel = PlayerMenuPage.Quality
            },
        )
        PlayerMenuRow(
            label = "Audio Tracks",
            value = audioOptions.firstOrNull { it.id == selectedAudioId }?.label
                ?: if (audio == "dub") "Dub" else "Sub",
            icon = Icons.Outlined.Translate,
            showChevron = true,
            onClick = { panel = PlayerMenuPage.Audio },
        )
        PlayerMenuRow(
            label = "Volume Boost",
            value = boostLabel(volumeBoost),
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            showChevron = true,
            onClick = { panel = PlayerMenuPage.Volume },
        )
        PlayerMenuRow(
            label = "Auto-skip intros & outros",
            icon = Icons.Outlined.SkipNext,
            selected = autoSkip,
            onClick = {
                autoSkip = !autoSkip
                playerPrefs.edit().putBoolean("auto_skip", autoSkip).apply()
            },
        )
        PlayerMenuSectionLabel("Captions")
        PlayerMenuRow(
            label = "Subtitles & style",
            value = subLabel,
            icon = Icons.Outlined.ClosedCaption,
            showChevron = true,
            onClick = { panel = PlayerMenuPage.Subs },
        )
        PlayerMenuSectionLabel("Watch")
        if (!isMovie && onPickEpisode != null && totalEpisodes > 1) {
            PlayerMenuRow(
                label = "Episodes",
                value = "E$episode",
                icon = Icons.Outlined.VideoLibrary,
                showChevron = true,
                onClick = {
                    episodeJumpFocus = false
                    panel = PlayerMenuPage.Episodes
                },
            )
        }
        if (onNextEpisode != null && episode < totalEpisodes) {
            PlayerMenuRow(
                label = "Next episode",
                icon = Icons.Outlined.SkipNext,
                showChevron = true,
                onClick = {
                    panel = PlayerMenuPage.None
                    goNextEpisode()
                },
            )
        }
        PlayerMenuRow(
            label = "Picture",
            value = resizeLabel(resizeMode),
            icon = Icons.Outlined.AspectRatio,
            showChevron = true,
            onClick = { panel = PlayerMenuPage.Resize },
        )
        PlayerMenuRow(
            label = "Sleep timer",
            value = sleepLabel(sleepChoice),
            icon = Icons.Outlined.Bedtime,
            showChevron = true,
            onClick = { panel = PlayerMenuPage.Sleep },
        )
        PlayerMenuRow(
            label = "Lock controls",
            icon = Icons.Outlined.Lock,
            showChevron = true,
            onClick = {
                controlsLocked = true
                panel = PlayerMenuPage.None
                controlsVisible = false
            },
        )
        if (compact) {
            PlayerMenuRow(
                label = "Screenshot",
                icon = Icons.Outlined.PhotoCamera,
                showChevron = true,
                onClick = {
                    panel = PlayerMenuPage.None
                    capturePlayerFrame(context, playerViewRef)
                },
            )
            if (!playbackEnded && !castBlocks) {
                PlayerMenuRow(
                    label = "Picture in picture",
                    icon = Icons.Outlined.PictureInPicture,
                    showChevron = true,
                    onClick = { enterPip() },
                )
            }
        }
    }

    @Composable
    fun PanelContents() {
        val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 840
        when (panel) {
            PlayerMenuPage.None -> Unit
            PlayerMenuPage.Root -> SettingsRoot(compact)
            PlayerMenuPage.Speed -> {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { rate ->
                    PlayerMenuRow(
                        label = if (kotlin.math.abs(rate - 1f) < 0.01f) "1.0x" else speedLabel(rate),
                        selected = kotlin.math.abs(playbackSpeed - rate) < 0.01f,
                        onClick = { playbackSpeed = rate },
                    )
                }
                PlayerMenuSectionLabel("Display")
                listOf(
                    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Fill",
                    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Zoom",
                ).forEach { (mode, label) ->
                    PlayerMenuRow(
                        label = label,
                        selected = resizeMode == mode,
                        onClick = { resizeMode = mode },
                    )
                }
            }
            PlayerMenuPage.Quality -> {
                val resolutions = stickyGlassResolutions(
                    options = videoOptions,
                    selectedId = selectedVideoId,
                    casting = isCasting,
                    theaterFallback = castTheaterVideoOptions(),
                )
                val resolutionBlock = @Composable {
                    PlayerMenuSectionLabel(
                        if (isCasting) "Resolution · TV lock" else "Resolution",
                    )
                    GlassResolutionChipRow(
                        options = resolutions.map { opt ->
                            val raw = if (isCasting && opt.id != "auto") {
                                "${opt.label} · Cast"
                            } else {
                                opt.label
                            }
                            // Selected Auto shows live ABR rung (Auto · 1080p)
                            // so the sheet matches the theater dock mid-episode.
                            opt.id to glassResolutionOptionLabel(
                                id = opt.id,
                                rawLabel = raw,
                                selectedId = selectedVideoId,
                                renderedHeight = renderedHeight,
                            )
                        },
                        selectedId = selectedVideoId,
                        onSelect = { selectedVideoId = it },
                    )
                }
                val sourcesBlock = @Composable {
                    if (playlist.isNotEmpty()) {
                        val playlistHosts = glassSourceProbeHosts(
                            urls = playlist.map { it.url },
                            extraHost = shadowHost,
                        )
                        PlayerMenuSectionLabel(
                            glassSourcesSectionLabel(
                                playlistHostCount = playlistHosts.size,
                                affinityWarm = affinitySeedHosts().isNotEmpty(),
                            ),
                        )
                        // Playing row stays LEAD on top; mirrors race-dock by live score.
                        val sourceRows = remember(playlist, sourceIndex, hostHealthTick) {
                            glassSourceRowsOrdered(
                                count = playlist.size,
                                playingIndex = sourceIndex,
                            ) { index ->
                                PlaybackHostHealth.score(playableHost(playlist[index].url))
                            }
                        }
                        sourceRows.forEach { index ->
                            // Key by playlist index — not visual slot — so live
                            // race-dock reorders keep TV focus on the same mirror.
                            key(glassSourceRowKey(index)) {
                                val src = playlist[index]
                                val host = playableHost(src.url)
                                val rtt = PlaybackHostHealth.latencyMs(host)
                                val score = PlaybackHostHealth.score(host)
                                GlassSourceCard(
                                    title = src.label.ifBlank {
                                        src.serverName?.takeIf { it.isNotBlank() } ?: "Source ${index + 1}"
                                    },
                                    meta = glassSourceMetaLine(
                                        serverName = src.serverName,
                                        quality = src.quality,
                                        audio = src.audio,
                                        subtitleFallback = src.subtitles.joinToString(", ") { it.label }
                                            .takeIf { src.subtitles.isNotEmpty() },
                                    ),
                                    rttLabel = glassSourcePulseLabel(
                                        selected = index == sourceIndex,
                                        latencyMs = rtt,
                                        score = score,
                                        cold = score < 0,
                                    ) ?: glassSourceRttLabel(rtt),
                                    selected = index == sourceIndex,
                                    onClick = { pickQuality(index) },
                                )
                            }
                        }
                        // Armed shadow — visible failover, not a silent swap.
                        if (shadowReadyNow() && shadowList.isNotEmpty()) {
                            val standby = shadowList.first()
                            val standbyRtt = PlaybackHostHealth.latencyMs(shadowHost.orEmpty())
                            GlassSourceCard(
                                title = standby.label.ifBlank {
                                    standby.serverName?.takeIf { it.isNotBlank() } ?: "Standby"
                                },
                                meta = glassShadowStandbyMeta(
                                    serverName = standby.serverName,
                                    quality = standby.quality,
                                    audio = standby.audio,
                                ),
                                rttLabel = glassShadowStandbyLabel(standbyRtt),
                                selected = false,
                                onClick = {
                                    // Same resume policy as pickQuality — not stale positionMs.
                                    swapToShadow(
                                        glassStandbyResumeMs(
                                            playerPositionMs = activePlayer?.currentPosition,
                                            playheadMs = playhead.ms,
                                        ),
                                    )
                                    panel = PlayerMenuPage.None
                                },
                            )
                        }
                    }
                }
                // Source chip lands on CDN picks first; Quality chip keeps resolution first.
                if (sourcePanelFocus) {
                    sourcesBlock()
                    resolutionBlock()
                } else {
                    resolutionBlock()
                    sourcesBlock()
                }
            }
            PlayerMenuPage.Subs -> {
                if (onPickAudio != null) {
                    PlayerMenuSectionLabel("Audio")
                    GlassResolutionChipRow(
                        options = listOf("sub" to "Sub", "dub" to "Dub"),
                        selectedId = glassAudioModeSelectedId(audio),
                        onSelect = { id ->
                            selectedAudioId = "auto"
                            onPickAudio.invoke(id)
                        },
                    )
                }
                PlayerMenuSectionLabel("Subtitles")
                if (captionsLoading) {
                    Text(
                        glassCaptionsLoadingLabel(),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    GlassResolutionChipRow(
                        options = glassCaptionsLoadingChipOptions(),
                        selectedId = "cc-warm",
                        onSelect = { },
                    )
                } else {
                    GlassResolutionChipRow(
                        options = glassCaptionChipOptions(
                            textOptions
                                .filter { it.id != "off" && it.id != "auto" }
                                .map { it.id to it.label },
                        ),
                        selectedId = glassSubsSelectedCaptionId(subsEnabled, selectedTextId),
                        onSelect = { id ->
                            val (on, sel) = glassCaptionSelectionAfterTap(id)
                            subsEnabled = on
                            selectedTextId = sel
                        },
                    )
                }
                PlayerMenuSectionLabel("Style")
                CaptionPreview(subStyle)
                Spacer(modifier = Modifier.height(10.dp))
                SubtitleSizePanel(style = subStyle, onChange = { subStyle = it }, compact = true)
                SubtitleTimingPanel(style = subStyle, onChange = { subStyle = it }, compact = true)
                CaptionColorSwatches(style = subStyle, onChange = { subStyle = it })
                CaptionEdgeChips(style = subStyle, onChange = { subStyle = it })
                SubtitleBackgroundPanel(style = subStyle, onChange = { subStyle = it }, compact = true)
            }
            PlayerMenuPage.Size -> {
                SubtitleSizePanel(
                    style = subStyle,
                    onChange = { subStyle = it },
                )
            }
            PlayerMenuPage.Timing -> {
                SubtitleTimingPanel(
                    style = subStyle,
                    onChange = { subStyle = it },
                )
            }
            PlayerMenuPage.Volume -> {
                listOf(0 to "Off", 1 to "Low", 2 to "Medium", 3 to "High").forEach { (level, label) ->
                    PlayerMenuRow(
                        label = label,
                        selected = volumeBoost == level,
                        onClick = { volumeBoost = level },
                    )
                }
            }
            PlayerMenuPage.Audio -> {
                if (onPickAudio != null) {
                    GlassResolutionChipRow(
                        options = listOf("sub" to "Sub", "dub" to "Dub"),
                        selectedId = glassAudioModeSelectedId(audio),
                        onSelect = { id ->
                            selectedAudioId = "auto"
                            onPickAudio.invoke(id)
                        },
                    )
                }
                val embedded = audioOptions
                if (embedded.isNotEmpty()) {
                    GlassResolutionChipRow(
                        options = embedded.map { it.id to it.label },
                        selectedId = embedded
                            .firstOrNull {
                                selectedAudioId == it.id ||
                                    (selectedAudioId == "auto" && it.selectedByPlayer)
                            }
                            ?.id
                            ?: selectedAudioId,
                        onSelect = { selectedAudioId = it },
                    )
                } else if (onPickAudio == null) {
                    GlassResolutionChipRow(
                        options = listOf(
                            "auto" to glassAudioModeChipLabel(
                                if (audio == "dub") "Dub" else "Sub",
                            ),
                        ),
                        selectedId = "auto",
                        onSelect = { selectedAudioId = "auto" },
                    )
                }
            }
            PlayerMenuPage.Color -> {
                CaptionColorSwatches(style = subStyle, onChange = { subStyle = it })
            }
            PlayerMenuPage.Edge -> {
                CaptionPreview(subStyle)
                Spacer(modifier = Modifier.height(12.dp))
                CaptionEdgeChips(style = subStyle, onChange = { subStyle = it })
            }
            PlayerMenuPage.Background -> {
                SubtitleBackgroundPanel(
                    style = subStyle,
                    onChange = { subStyle = it },
                )
            }
            PlayerMenuPage.Resize -> {
                listOf(
                    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Fill",
                    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch",
                ).forEach { (mode, label) ->
                    PlayerMenuRow(
                        label = label,
                        selected = resizeMode == mode,
                        onClick = { resizeMode = mode },
                    )
                }
            }
            PlayerMenuPage.Sleep -> {
                listOf(
                    0 to "Off",
                    15 to "15 minutes",
                    30 to "30 minutes",
                    45 to "45 minutes",
                    -1 to "End of this episode",
                ).forEach { (value, label) ->
                    PlayerMenuRow(
                        label = label,
                        selected = sleepChoice == value,
                        onClick = {
                            sleepNote = null
                            sleepChoice = value
                        },
                    )
                }
            }
            PlayerMenuPage.Episodes -> {
                val fraction = if (durationMs > 0L && shelfMinutes >= 0) {
                    (1f - (shelfMinutes * 60_000f / durationMs.toFloat())).coerceIn(0f, 1f)
                } else {
                    0f
                }
                EpisodeSelectorPanel(
                    episode = episode,
                    totalEpisodes = totalEpisodes.coerceAtLeast(1),
                    watchedThrough = watchedThrough,
                    positionFraction = fraction,
                    slides = displaySlides,
                    fallbackArt = fallbackArt,
                    minutesLeft = shelfMinutes.takeIf { it >= 0 },
                    anilistId = anilistId,
                    onPick = { picked ->
                        // The clicked episode button is the focused node. Removing
                        // the panel in this click disposes it mid-gesture and crashes.
                        if (picked != episode) {
                            onPickEpisode?.invoke(picked)
                        }
                        episodeJumpFocus = false
                        controlsVisible = true
                        downloadScope.launch {
                            yield()
                            panel = PlayerMenuPage.None
                        }
                    },
                    onToggleWatched = onToggleWatched,
                    requestJumpFocus = episodeJumpFocus,
                )
            }
        }
    }

    LaunchedEffect(panel) {
        if (panel != PlayerMenuPage.Episodes) {
            episodeJumpFocus = false
        }
    }

    @Composable
    fun VideoStage(modifier: Modifier) {
        val stageFocus = remember { FocusRequester() }
        LaunchedEffect(television, controlsVisible, panel) {
            if (television && panel == PlayerMenuPage.None && !controlsVisible) {
                awaitTvFocus(stageFocus)
            }
        }
        Box(
        modifier = modifier
            .clipToBounds()
            .background(KittyInk)
            .onFocusChanged { chromeFocused = it.hasFocus }
            .focusRequester(stageFocus)
            .focusProperties { canFocus = panel == PlayerMenuPage.None && !controlsVisible }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val showChrome = {
                    if (!controlsLocked) controlsVisible = true
                }
                when (event.key) {
                    Key.MediaPlay -> {
                        playOnScreen()
                        showChrome()
                        true
                    }
                    Key.MediaPause -> {
                        pauseOnScreen()
                        showChrome()
                        true
                    }
                    Key.MediaPlayPause -> {
                        toggleOnScreen()
                        showChrome()
                        true
                    }
                    Key.MediaRewind, Key.MediaPrevious -> {
                        seekBy(-10_000)
                        true
                    }
                    Key.MediaFastForward, Key.MediaNext -> {
                        seekBy(10_000)
                        true
                    }
                    Key.DirectionLeft -> {
                        if (!controlsVisible) {
                            if (controlsLocked) controlsVisible = true else seekBy(-10_000)
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (!controlsVisible) {
                            if (controlsLocked) controlsVisible = true else seekBy(10_000)
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (controlsLocked) {
                            controlsLocked = false
                            controlsVisible = true
                            true
                        } else if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .pointerInput(controlsLocked) {
                detectTapGestures(
                    onTap = {
                        if (controlsLocked) {
                            controlsVisible = true
                            return@detectTapGestures
                        }
                        if (panel.isStickyStylePage()) {
                            // Keep Size / Color / … open so captions can be previewed live.
                        } else if (panel != PlayerMenuPage.None) {
                            panel = PlayerMenuPage.None
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (controlsLocked) return@detectTapGestures
                        // Double-tap either side skips 10s — flash only, chrome stays down.
                        if (offset.x < size.width / 2f) {
                            seekBy(-10_000, revealControls = false)
                        } else {
                            seekBy(10_000, revealControls = false)
                        }
                    },
                )
            }
            .pointerInput(controlsLocked, panel) {
                // Subs / Size / … are sticky for dismiss, but they still scroll —
                // never install theater volume/brightness/scrub while a menu is open.
                if (playerMenuBlocksTheaterGestures(panel)) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val start = down.position
                    val edgeZone = playerEdgeZone(start.x, size.width)
                    var dragged = false
                    var horizontal = false
                    val releasedEarly = withTimeoutOrNull(280L) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: return@withTimeoutOrNull true
                            if (!change.pressed) return@withTimeoutOrNull true
                            val dx = kotlin.math.abs(change.position.x - start.x)
                            val dy = kotlin.math.abs(change.position.y - start.y)
                            if (!controlsLocked && dx > 36f && dx > dy) {
                                dragged = true
                                horizontal = true
                                return@withTimeoutOrNull false
                            }
                            // Brightness / volume only from screen edges — center is scrub + double-tap.
                            if (edgeZone != PlayerEdgeZone.Center && dy > 28f && dy > dx) {
                                dragged = true
                                return@withTimeoutOrNull false
                            }
                        }
                    }
                    // Locked: still allow brightness / volume edge swipes; block 2× hold.
                    if (!dragged && releasedEarly == null) {
                        if (controlsLocked) return@awaitEachGesture
                        holdBoost = true
                        swallowCenterClick = true
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) break
                        }
                        holdBoost = false
                    } else if (dragged && horizontal) {
                        // Drive the same scrubbing path as GlassScrubber so SeekPreview + clock update.
                        gestureDragging = true
                        scrubbing = true
                        controlsVisible = true
                        val origin = activePlayer?.currentPosition?.coerceAtLeast(0L) ?: positionMs
                        val span = (activePlayer?.duration?.takeIf { it > 0L } ?: durationMs).coerceAtLeast(1L)
                        var fraction = if (span > 0L) (origin.toFloat() / span.toFloat()).coerceIn(0f, 1f) else 0f
                        scrubValue = fraction
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change == null) break
                            change.consume()
                            fraction = gestureScrubFraction(
                                originMs = origin,
                                deltaX = change.position.x - start.x,
                                width = size.width,
                                durationMs = span,
                            )
                            scrubValue = fraction
                        }
                        val raw = (fraction * span).toLong()
                        val landed = safeSeekTarget(raw, activePlayer?.duration ?: span, durationMs)
                        activePlayer?.seekTo(landed)
                        val seekStamp = System.currentTimeMillis()
                        phoneSeekArmedAt = seekStamp
                        if (isCasting) castSeekArmedAt = seekStamp
                        positionMs = landed
                        playhead.ms = landed
                        resumeAtMs = landed
                        didSeekStart = false
                        allowHistoryFallback = false
                        scrubbing = false
                        gestureDragging = false
                    } else if (dragged && edgeZone != PlayerEdgeZone.Center) {
                        gestureDragging = true
                        val activity = context as? Activity
                        val startBrightness = activity?.let { brightnessFraction(it) } ?: 0.5f
                        val startVolume = volumeFraction(context)
                        val startCastVolume = castHelper?.readDeviceVolume() ?: startVolume
                        val brightnessEdge = edgeZone == PlayerEdgeZone.Brightness
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change == null) break
                            val delta = (start.y - change.position.y) / size.height
                            change.consume()
                            if (brightnessEdge && activity != null) {
                                val level = (startBrightness + delta).coerceIn(0.01f, 1f)
                                applyBrightness(activity, level)
                                gestureHud = GestureHud(
                                    kind = GestureHudKind.Brightness,
                                    level = level,
                                )
                            } else if (isCasting) {
                                val level = castHelper?.gestureDeviceVolume(startCastVolume, delta)
                                    ?: castVolumeFromGesture(startCastVolume, delta)
                                if (delta > 0.012f && level > 0.02f && muted) {
                                    muted = false
                                    castHelper?.setTvMuted(false)
                                }
                                gestureHud = GestureHud(
                                    kind = GestureHudKind.Volume,
                                    level = level,
                                    caption = "TV",
                                )
                            } else {
                                val level = (startVolume + delta).coerceIn(0f, 1f)
                                applyVolumeFraction(context, level)
                                gestureHud = GestureHud(
                                    kind = GestureHudKind.Volume,
                                    level = level,
                                )
                            }
                        }
                        gestureDragging = false
                    }
                }
            },
    ) {
        LaunchedEffect(holdBoost) {
            if (holdBoost) return@LaunchedEffect
            delay(350)
            swallowCenterClick = false
        }
        LaunchedEffect(gestureHud, gestureDragging) {
            if (gestureDragging) return@LaunchedEffect
            val shown = gestureHud ?: return@LaunchedEffect
            delay(700)
            if (!gestureDragging && gestureHud == shown) gestureHud = null
        }
        AnimatedVisibility(
            visible = holdBoost,
            enter = fadeIn(tween(90)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium),
            ),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 18.dp),
        ) {
            val boostShape = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier
                    .shadow(
                        elevation = 18.dp,
                        shape = boostShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.4f),
                    )
                    .clip(boostShape)
                    .background(Color(0xE6101012))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.34f), boostShape)
                    .clearAndSetSemantics {
                        contentDescription = "Playing at double speed"
                        liveRegion = LiveRegionMode.Polite
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.PlayCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "2×",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    letterSpacing = 0.8.sp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "HOLD",
                    color = Color.White.copy(alpha = 0.62f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                )
            }
        }
        AnimatedVisibility(
            visible = seekFlashMs != 0L,
            enter = fadeIn(tween(90)) + scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            ),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160)),
            modifier = Modifier
                .align(if (seekFlashMs < 0L) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 28.dp),
        ) {
            val label = seekFlashLabel(seekFlashMs)
            val flashShape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .stageGlassPlate(shape = flashShape, elevated = true)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        ),
                    )
                    .clearAndSetSemantics {
                        contentDescription = seekFlashDescription(seekFlashMs)
                        liveRegion = LiveRegionMode.Polite
                    }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    if (seekFlashMs < 0L) Icons.Outlined.Replay10 else Icons.Outlined.Forward10,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    label,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = 0.3.sp,
                )
            }
        }
        if (player != null && error == null && !castScreenUp) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        this.resizeMode = resizeMode
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        this.player = player
                        subtitleView?.setApplyEmbeddedStyles(false)
                        applyCaptionStyle(this, subStyle)
                        playerViewRef = this
                    }
                },
                update = {
                    it.player = player
                    it.resizeMode = resizeMode
                    applyCaptionStyle(it, subStyle)
                    playerViewRef = it
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        val switchingAudio = audioSwitchLabel(audio, source?.audioLanguage)
        if (!inPip && showAudioSwitch && switchingAudio != null && !castScreenUp && error == null) {
            Text(
                switchingAudio,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }

        // Glass badge when chrome is down / connecting. Phone cast chrome owns
        // the status pill while controls are visible.
        val castBadgeNeeded = castChromeUp && (
            television ||
                !isCasting ||
                !theater ||
                !controlsVisible ||
                controlsLocked ||
                panel != PlayerMenuPage.None
            )
        if (castBadgeNeeded) {
            CastStatusBadge(
                episode = episode,
                title = title,
                isMovie = isMovie,
                connecting = !isCasting,
                buffering = buffering,
                warmReady = castWarmReady && !isCasting,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = if (theater) 16.dp else 12.dp, start = 20.dp, end = 20.dp),
            )
        }

        val hud = gestureHud
        var heldHud by remember { mutableStateOf<GestureHud?>(null) }
        if (hud != null) heldHud = hud
        val reducedHud = site.anikitty.app.ui.theme.prefersReducedMotion()
        AnimatedVisibility(
            visible = hud != null,
            modifier = Modifier
                .align(
                when (heldHud?.kind) {
                    GestureHudKind.Brightness -> Alignment.CenterStart
                    GestureHudKind.Seek -> Alignment.Center
                    else -> Alignment.CenterEnd
                },
            )
                .padding(horizontal = 28.dp),
            enter = if (reducedHud) {
                fadeIn(snap())
            } else {
                fadeIn(tween(90)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                )
            },
            exit = if (reducedHud) {
                fadeOut(snap())
            } else {
                fadeOut(tween(140)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140))
            },
        ) {
            val shown = heldHud ?: return@AnimatedVisibility
            val pct = (shown.level.coerceIn(0f, 1f) * 100f).toInt()
            val hudShape = RoundedCornerShape(20.dp)
            val hudDescription = when {
                shown.kind == GestureHudKind.Seek -> "Seek to ${shown.caption ?: "$pct percent"}"
                shown.kind == GestureHudKind.Brightness -> "Brightness $pct percent"
                shown.caption != null -> "${shown.caption} volume $pct percent"
                else -> "Volume $pct percent"
            }
            if (shown.kind == GestureHudKind.Seek) {
                Row(
                    modifier = Modifier
                        .shadow(
                            elevation = 14.dp,
                            shape = hudShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.3f),
                        )
                        .clip(hudShape)
                        .background(Color(0xE6101012))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.32f), hudShape)
                        .clearAndSetSemantics {
                            contentDescription = hudDescription
                            liveRegion = LiveRegionMode.Polite
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Forward10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            shown.caption ?: "$pct%",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(shown.level.coerceIn(0f, 1f))
                                    .background(Color.White),
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .shadow(
                            elevation = 14.dp,
                            shape = hudShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.3f),
                        )
                        .clip(hudShape)
                        .background(Color(0xE6101012))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.32f), hudShape)
                        .clearAndSetSemantics {
                            contentDescription = hudDescription
                            liveRegion = LiveRegionMode.Polite
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        when {
                            shown.kind == GestureHudKind.Brightness && shown.level < 0.34f ->
                                Icons.Outlined.BrightnessLow
                            shown.kind == GestureHudKind.Brightness && shown.level < 0.67f ->
                                Icons.Outlined.BrightnessMedium
                            shown.kind == GestureHudKind.Brightness ->
                                Icons.Outlined.BrightnessHigh
                            shown.level <= 0.01f -> Icons.AutoMirrored.Outlined.VolumeOff
                            shown.level < 0.45f -> Icons.AutoMirrored.Outlined.VolumeDown
                            else -> Icons.AutoMirrored.Outlined.VolumeUp
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(118.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(shown.level.coerceIn(0f, 1f))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.72f), Color.White),
                                    ),
                                ),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (shown.caption != null) {
                        Text(
                            shown.caption,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        "$pct%",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        if (!inPip && !ready && error == null && !castScreenUp) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
            ) {}
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = PlayerChrome.Accent)
                if (recoveryNote != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        recoveryNote!!,
                        color = PlayerChrome.Paper,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else if (sourceIndex > 0 && playlist.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Source ${sourceIndex + 1} of ${playlist.size}",
                        color = PlayerChrome.Paper,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        } else if (
            !inPip && ready && buffering && error == null &&
            seekFlashMs == 0L && !scrubbing && !holdBoost &&
            !(!theater && castScreenUp)
        ) {
            val chromeUp = theater && controlsVisible && !controlsLocked
            Column(
                modifier = Modifier
                    .align(if (chromeUp) Alignment.TopCenter else Alignment.Center)
                    .then(
                        if (chromeUp) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(top = 72.dp)
                        } else {
                            Modifier
                        },
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (chromeUp) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC101012))
                            .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White.copy(alpha = 0.9f),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            playerBufferingGlassLabel(
                                PlayerBufferingGlassInput(
                                    recoveryNote = recoveryNote,
                                    isCasting = isCasting,
                                    castPending = castPending,
                                    castSeekArmedAt = castSeekArmedAt,
                                    phoneSeekArmedAt = phoneSeekArmedAt,
                                    nowMs = System.currentTimeMillis(),
                                    playingOffline = playingOffline,
                                    offlineRetried = offlineRetried,
                                    shadowLeaveReady = shadowReadyNow(leaveOffline = true),
                                    shadowStandbyReady = shadowReadyNow(),
                                    phoneTrickleStallAgeMs = phoneTrickleStallAgeMs,
                                    castTrickleStallAgeMs = castTrickleStallAgeMs,
                                    sourceIndex = sourceIndex,
                                    playlistSize = playlist.size,
                                    refreshingSources = refreshingSources,
                                    settleAfterResolve = settleAfterResolve,
                                    failoverHostHint = failoverGlass?.hostHint
                                        ?: playbackHost(source?.url.orEmpty())
                                            .takeIf { it.isNotEmpty() }
                                        ?: deadHosts.lastOrNull()?.takeIf { it.isNotBlank() },
                                    failoverMode = failoverGlass?.mode,
                                    progressiveStandbyArming = offlineProgressiveStandbyArming(
                                        playbackLocal = playbackLocal,
                                        playingOffline = playingOffline,
                                        playbackReady = ready,
                                        shadowLeaveReady = shadowReadyNow(leaveOffline = true),
                                    ),
                                ),
                            ),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                } else {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.9f),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(36.dp),
                    )
                    if (recoveryNote != null) {
                        Text(
                            recoveryNote!!,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xCC101010))
                                .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (!inPip && sleepNote != null) {
            Text(
                sleepNote!!,
                color = PlayerChrome.Paper,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 72.dp, start = 20.dp, end = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PlayerChrome.Sheet)
                    .border(1.dp, PlayerChrome.SheetStroke, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        AnimatedVisibility(
            visible = !inPip && castHint != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 4 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 72.dp, start = 20.dp, end = 20.dp),
        ) {
            val hintShape = RoundedCornerShape(999.dp)
            Text(
                castHint.orEmpty(),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                modifier = Modifier
                    .shadow(
                        elevation = 14.dp,
                        shape = hintShape,
                        ambientColor = Color.Black.copy(alpha = 0.5f),
                        spotColor = Color.Black.copy(alpha = 0.35f),
                    )
                    .clip(hintShape)
                    .background(Color(0xE6101012))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.28f), hintShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }

        if (!inPip && (nearEndOffer || showEndAutoplay)) {
            val playNowFocus = remember { FocusRequester() }
            LaunchedEffect(television, showEndAutoplay) {
                if (television && showEndAutoplay) awaitTvFocus(playNowFocus)
            }
            NextEpisodePrompt(
                modifier = Modifier
                    .align(if (showEndAutoplay) Alignment.Center else Alignment.BottomStart)
                    .then(
                        if (showEndAutoplay) {
                            Modifier.padding(28.dp)
                        } else {
                            Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(start = 18.dp, bottom = 128.dp, end = 160.dp)
                        },
                    ),
                nextEpisode = episode + 1,
                ended = showEndAutoplay,
                secondsLeft = autoplaySecLeft,
                player = activePlayer,
                durationMs = durationMs,
                busy = nextTriggered,
                onPlayNow = { goNextEpisode() },
                playNowFocus = if (television && showEndAutoplay) playNowFocus else null,
                onDismiss = {
                    if (showEndAutoplay) {
                        autoplayCancelled = true
                    } else {
                        nearEndDismissed = true
                    }
                },
            )
        }

        val failoverPlateVisible = error == null &&
            (refreshingSources || failoverGlass != null) &&
            !inPip
        val failoverMode = when {
            refreshingSources -> PlayerFailoverMode.ColdResolve
            failoverGlass != null -> failoverGlass!!.mode
            else -> PlayerFailoverMode.ColdResolve
        }
        val failoverHostHint = failoverGlass?.hostHint
            ?: playbackHost(source?.url.orEmpty()).takeIf { it.isNotEmpty() }
            ?: deadHosts.lastOrNull()?.takeIf { it.isNotBlank() }
        val pipBufferingGlass = PlayerBufferingGlassInput(
            recoveryNote = recoveryNote,
            isCasting = isCasting,
            castPending = castPending,
            castSeekArmedAt = castSeekArmedAt,
            phoneSeekArmedAt = phoneSeekArmedAt,
            nowMs = System.currentTimeMillis(),
            playingOffline = playingOffline,
            offlineRetried = offlineRetried,
            shadowLeaveReady = shadowReadyNow(leaveOffline = true),
            shadowStandbyReady = shadowReadyNow(),
            phoneTrickleStallAgeMs = phoneTrickleStallAgeMs,
            castTrickleStallAgeMs = castTrickleStallAgeMs,
            sourceIndex = sourceIndex,
            playlistSize = playlist.size,
            refreshingSources = refreshingSources,
            settleAfterResolve = settleAfterResolve,
            failoverHostHint = failoverHostHint,
            failoverMode = failoverGlass?.mode,
            progressiveStandbyArming = offlineProgressiveStandbyArming(
                playbackLocal = playbackLocal,
                playingOffline = playingOffline,
                playbackReady = ready,
                shadowLeaveReady = shadowReadyNow(leaveOffline = true),
            ),
        )
        PlayerFailoverGlassPlate(
            visible = failoverPlateVisible,
            mode = failoverMode,
            hostHint = failoverHostHint,
            hapticOnShow = refreshingSources,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
        )

        val pipRecoveryShow = pipRecoveryVisible(
            inPip = inPip,
            castScreenUp = castScreenUp,
            error = error,
            ready = ready,
            buffering = buffering,
            recoveryNote = recoveryNote,
            refreshingSources = refreshingSources,
            playbackEnded = playbackEnded,
        )
        PipRecoveryGlass(
            label = pipRecoveryLabel(
                ready = ready,
                buffering = buffering,
                recoveryNote = recoveryNote,
                refreshingSources = refreshingSources,
                playbackEnded = playbackEnded,
                bufferingGlass = pipBufferingGlass,
                failoverMode = if (refreshingSources) failoverMode else failoverGlass?.mode,
                failoverHostHint = failoverHostHint,
            ),
            visible = pipRecoveryShow,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 10.dp, start = 8.dp, end = 8.dp),
        )

        if (error != null) {
            val errorView = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.LaunchedEffect(error) {
                site.anikitty.app.ui.theme.KittyHaptics.perform(
                    errorView,
                    site.anikitty.app.ui.theme.KittyHaptics.Kind.Error,
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                site.anikitty.app.ui.components.KittyFace(
                    modifier = Modifier.size(72.dp),
                    contentDescription = null,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Couldn't play this source",
                    color = PlayerChrome.Paper,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    error!!.take(160),
                    color = PlayerChrome.Graphite,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(12.dp))
                val retryFocus = remember { FocusRequester() }
                val retryShape = RoundedCornerShape(12.dp)
                LaunchedEffect(television, error) {
                    if (television && error != null) awaitTvFocus(retryFocus)
                }
                Text(
                    "Try again",
                    color = PlayerChrome.Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .focusRequester(retryFocus)
                        .playerFocusCue(retryShape)
                        .clip(retryShape)
                        .background(PlayerChrome.Accent)
                        .clickable {
                            error = null
                            ready = false
                            playAttempt++
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        if (!inPip && controlsLocked) {
            val unlockFocus = remember { FocusRequester() }
            val unlockShape = RoundedCornerShape(999.dp)
            LaunchedEffect(television, controlsLocked) {
                if (television && controlsLocked) awaitTvFocus(unlockFocus)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 16.dp)
                    .focusRequester(unlockFocus)
                    .playerFocusCue(unlockShape)
                    .clip(unlockShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), unlockShape)
                    .clickable {
                        controlsLocked = false
                        controlsVisible = true
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.LockOpen,
                    contentDescription = "Unlock controls",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (television) "Controls locked · select to unlock" else "Controls locked · tap to unlock",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        val reducedChrome = prefersReducedMotion()
        AnimatedVisibility(
            visible = !inPip && theater && !controlsLocked && (controlsVisible || error != null || panel != PlayerMenuPage.None),
            enter = if (reducedChrome) {
                fadeIn(snap())
            } else {
                fadeIn(tween(110, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(130, easing = FastOutSlowInEasing)) { it / 14 } +
                    scaleIn(tween(130, easing = FastOutSlowInEasing), initialScale = 0.985f)
            },
            exit = if (reducedChrome) {
                fadeOut(snap())
            } else {
                fadeOut(tween(80)) +
                    slideOutVertically(tween(90)) { it / 18 } +
                    scaleOut(tween(90), targetScale = 0.99f)
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Phone theater (local + cast): AniFuse glass chrome only.
                // Opening a menu hides chrome under PlayerMenuFrame.
                val phoneChrome = !television && panel == PlayerMenuPage.None
                if (phoneChrome) {
                    val res = shortQuality(qualityLabel)
                    val mode = if (audio == "dub") "DUB" else "SUB"
                    AniFusePlayerChrome(
                        title = title,
                        episodeLine = if (isMovie) {
                            "Movie"
                        } else {
                            "Episode $episode of $totalEpisodes"
                        },
                        statusPill = if (castChromeUp) {
                            castTheaterStatusPill(
                                connecting = !isCasting,
                                buffering = buffering,
                                isMovie = isMovie,
                                episode = episode,
                                title = title,
                                warmReady = castWarmReady && !isCasting,
                            )
                        } else {
                            glassTheaterStatusWithShadow(
                                baseParts = listOfNotNull(
                                    source?.serverName?.takeIf { it.isNotBlank() },
                                    "$res · $mode",
                                    abrFailoverStatusPill(abrPhase),
                                    subtitleAttachStatusPill(ccPhase),
                                    abrNetworkStatusPill(abrNetwork),
                                ),
                                shadowReady = shadowReadyNow(),
                                standbyLatencyMs = PlaybackHostHealth.latencyMs(shadowHost.orEmpty()),
                            )
                        },
                        playing = playing,
                        speedLabel = speedLabel(playbackSpeed),
                        qualityLabel = shortQuality(qualityLabel),
                        showEpisodes = !isMovie && onPickEpisode != null && totalEpisodes > 1,
                        showPrevious = chromeShowsPreviousEpisode(
                            showEpisodes = !isMovie && onPickEpisode != null && totalEpisodes > 1,
                            episode = episode,
                        ),
                        showNext = chromeShowsNextEpisode(
                            showNext = onNextEpisode != null && episode < totalEpisodes,
                        ),
                        castUnavailable = castRouteReason,
                        onCastUnavailable = { castHint = it },
                        player = activePlayer,
                        scrubbing = scrubbing,
                        scrubValue = scrubValue,
                        durationMs = durationMs,
                        skipTimes = skipTimes,
                        thumbnails = source?.thumbnails,
                        mediaUrl = source?.url,
                        onBack = { leaveTheater() },
                        onLock = {
                            controlsLocked = true
                            panel = PlayerMenuPage.None
                            controlsVisible = false
                        },
                        onSettings = {
                            sourcePanelFocus = false
                            panel = PlayerMenuPage.Root
                            controlsVisible = true
                        },
                        onPlayPause = {
                            if (!swallowCenterClick) toggleOnScreen()
                            controlsVisible = true
                        },
                        onSeekBack = { seekBy(-10_000) },
                        onSeekForward = { seekBy(10_000) },
                        onEpisodes = {
                            panel = PlayerMenuPage.Episodes
                            controlsVisible = true
                        },
                        onPrevious = { goPreviousEpisode() },
                        onSources = {
                            sourcePanelFocus = true
                            panel = PlayerMenuPage.Quality
                            controlsVisible = true
                        },
                        onQuality = {
                            sourcePanelFocus = false
                            panel = PlayerMenuPage.Quality
                            controlsVisible = true
                        },
                        onSubtitles = {
                            panel = PlayerMenuPage.Subs
                            controlsVisible = true
                        },
                        onSpeed = {
                            panel = PlayerMenuPage.Speed
                            controlsVisible = true
                        },
                        onNext = { goNextEpisode() },
                        onScrub = {
                            scrubbing = true
                            scrubValue = it
                            controlsVisible = true
                        },
                        onScrubFinished = { fraction ->
                            val p = activePlayer
                            val raw = (fraction * durationMs).toLong()
                            val target = if (p != null) safeSeekTarget(raw, p.duration, durationMs) else raw.coerceAtLeast(0L)
                            p?.seekTo(target)
                            val seekStamp = System.currentTimeMillis()
                            phoneSeekArmedAt = seekStamp
                            if (isCasting) castSeekArmedAt = seekStamp
                            playhead.ms = target
                            positionMs = target
                            resumeAtMs = target
                            didSeekStart = false
                            allowHistoryFallback = false
                            scrubbing = false
                        },
                        castMode = castScreenUp || isCasting,
                        muted = muted,
                        onMute = if (castChromeUp) {
                            { toggleMute() }
                        } else {
                            null
                        },
                    )
                }
                // TV wash only — phone cast uses AniFuse glass chrome.
                if (!phoneChrome && television) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (television) 96.dp else 160.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                            ),
                        ),
                )
                }

                // Title strip — TV only (phone local + cast use AniFuse chrome).
                if (panel == PlayerMenuPage.None && television) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChromeDisc(onClick = { leaveTheater() }, size = 44.dp) {
                            Icon(
                                if (television) Icons.AutoMirrored.Outlined.ArrowBack else Icons.Outlined.FullscreenExit,
                                contentDescription = if (television) "Close" else "Exit full screen",
                                tint = Color.White,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                title,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                when {
                                    isCasting && isMovie -> "Casting · Movie"
                                    isCasting -> "Casting · Episode $episode of $totalEpisodes"
                                    isMovie -> "Movie"
                                    else -> "Episode $episode of $totalEpisodes"
                                },
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                        if (!isMovie && onPickEpisode != null && episode > 1) {
                            ChromeDisc(
                                onClick = { goPreviousEpisode() },
                                size = 44.dp,
                            ) {
                                Icon(
                                    Icons.Outlined.SkipPrevious,
                                    contentDescription = "Previous episode",
                                    tint = Color.White,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        if (onNextEpisode != null && episode < totalEpisodes) {
                            ChromeDisc(onClick = { goNextEpisode() }, size = 44.dp) {
                                Icon(
                                    Icons.Outlined.SkipNext,
                                    contentDescription = "Next episode",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                }

                // TV capsules only — phone cast dock lives on AniFuse glass chrome.
                if (television) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                        )
                        .padding(horizontal = if (television) 36.dp else 22.dp)
                        .padding(top = if (television) 8.dp else 18.dp, bottom = if (television) 14.dp else 20.dp),
                ) {
                    LiveTimeline(
                        player = activePlayer,
                        scrubbing = scrubbing,
                        scrubValue = scrubValue,
                        durationMs = durationMs,
                        skipTimes = skipTimes,
                        thumbnails = source?.thumbnails,
                        mediaUrl = source?.url,
                        onScrub = {
                            scrubbing = true
                            scrubValue = it
                            controlsVisible = true
                        },
                        onScrubFinished = { fraction ->
                            val p = activePlayer
                            val raw = (fraction * durationMs).toLong()
                            val target = if (p != null) {
                                safeSeekTarget(raw, p.duration, durationMs)
                            } else {
                                raw.coerceAtLeast(0L)
                            }
                            p?.seekTo(target)
                            val seekStamp = System.currentTimeMillis()
                            phoneSeekArmedAt = seekStamp
                            if (isCasting) castSeekArmedAt = seekStamp
                            playhead.ms = target
                            positionMs = target
                            resumeAtMs = target
                            didSeekStart = false
                            allowHistoryFallback = false
                            scrubbing = false
                        },
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                            val playFocus = remember { FocusRequester() }
                            LaunchedEffect(television, controlsVisible, panel, controlsLocked, showEndAutoplay) {
                                if (
                                    television &&
                                    controlsVisible &&
                                    !controlsLocked &&
                                    panel == PlayerMenuPage.None &&
                                    !showEndAutoplay
                                ) {
                                    awaitTvFocus(playFocus)
                                }
                            }
                            PlayerCapsule {
                                PillIcon(
                                    icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    description = if (playing) "Pause" else "Play",
                                    focusRequester = if (television) playFocus else null,
                                    onClick = {
                                        toggleOnScreen()
                                        controlsVisible = true
                                    },
                                )
                                PillIcon(
                                    icon = if (muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                    description = if (muted) "Unmute" else "Mute",
                                    onClick = { toggleMute() },
                                )
                                LiveClockText(
                                    player = activePlayer,
                                    scrubbing = scrubbing,
                                    scrubValue = scrubValue,
                                    durationMs = durationMs,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                            PlayerCapsule {
                                PillIcon(
                                    icon = Icons.Outlined.Replay10,
                                    description = "Back 10 seconds",
                                    onClick = { seekBy(-10_000) },
                                )
                                PillIcon(
                                    icon = Icons.Outlined.Forward10,
                                    description = "Forward 10 seconds",
                                    onClick = { seekBy(10_000) },
                                )
                                PillLabel(
                                    label = "+85",
                                    description = "Skip ahead 85 seconds",
                                    onClick = { seekBy(85_000) },
                                )
                                PillLabel(
                                    label = speedLabel(playbackSpeed),
                                    description = "Play speed",
                                    onClick = {
                                        panel = if (panel == PlayerMenuPage.Speed) {
                                            PlayerMenuPage.None
                                        } else {
                                            PlayerMenuPage.Speed
                                        }
                                        controlsVisible = true
                                    },
                                )
                                val compactPills = LocalConfiguration.current.screenWidthDp < 840
                                if (!isMovie && onPickEpisode != null && totalEpisodes > 1) {
                                    PillIcon(
                                        icon = Icons.Outlined.VideoLibrary,
                                        description = "Episodes",
                                        onClick = {
                                            if (panel == PlayerMenuPage.Episodes) {
                                                panel = PlayerMenuPage.None
                                                episodeJumpFocus = false
                                            } else {
                                                episodeJumpFocus = false
                                                panel = PlayerMenuPage.Episodes
                                            }
                                            controlsVisible = true
                                        },
                                    )
                                }
                                if (!compactPills) {
                                    PillIcon(
                                        icon = Icons.Outlined.PhotoCamera,
                                        description = "Screenshot",
                                        onClick = { capturePlayerFrame(context, playerViewRef) },
                                    )
                                }
                                PillIcon(
                                    icon = Icons.Outlined.Settings,
                                    description = "Settings",
                                    onClick = {
                                        panel = if (panel == PlayerMenuPage.None) {
                                            PlayerMenuPage.Root
                                        } else {
                                            PlayerMenuPage.None
                                        }
                                        controlsVisible = true
                                    },
                                )
                                if (!compactPills && !television) {
                                    PillIcon(
                                        icon = Icons.Outlined.PictureInPicture,
                                        description = "Picture in picture",
                                        onClick = { enterPip() },
                                    )
                                }
                                if (!television) {
                                    PillIcon(
                                        icon = Icons.Outlined.FullscreenExit,
                                        description = "Exit full screen",
                                        onClick = { leaveTheater() },
                                    )
                                }
                                CastRouteButton(
                                    unavailable = castRouteReason,
                                    onUnavailable = { castHint = it },
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                    }
                }
                }

                if (panel != PlayerMenuPage.None) {
                    PlayerMenuFrame(
                        theater = true,
                        page = panel,
                        onBack = { panel = PlayerMenuPage.Root },
                        onDismiss = { panel = PlayerMenuPage.None },
                        focusGate = menuFocusGate,
                    ) {
                        if (!television && panel != PlayerMenuPage.Root) {
                            PlayerDrawerTabs(page = panel, onSelect = { panel = it })
                        }
                        PanelContents()
                    }
                }
            }
        }

        if (!inPip && showGestureHint) {
            PlayerGestureHint(
                modifier = Modifier.align(Alignment.Center),
                onDismiss = {
                    showGestureHint = false
                    playerPrefs.edit().putBoolean("gesture_hint_seen", true).apply()
                },
            )
        }
        if (!inPip && activeSkip != null && panel == PlayerMenuPage.None) {
            val (kind, iv) = activeSkip
            val chromeUp = theater && controlsVisible && !controlsLocked
            val avoidNextCard = nearEndOffer || showEndAutoplay
            GlassSkipChip(
                kind = kind,
                casting = isCasting,
                onSkip = { skipTo(iv.endMs) },
                modifier = Modifier
                    .align(
                        if (!television && chromeUp) {
                            Alignment.BottomEnd
                        } else if (avoidNextCard) {
                            Alignment.BottomEnd
                        } else {
                            Alignment.BottomStart
                        },
                    )
                    .then(
                        if (theater) {
                            Modifier.windowInsetsPadding(
                                WindowInsets.navigationBars.union(WindowInsets.displayCutout),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(
                        start = if (avoidNextCard) 0.dp else 22.dp,
                        end = if (chromeUp || avoidNextCard) 22.dp else 0.dp,
                        bottom = glassSkipBottomPaddingDp(chromeUp = chromeUp, casting = isCasting),
                    )
                    .playerFocusCue(RoundedCornerShape(if (isCasting) 16.dp else 14.dp)),
            )
        }
    }
    }

    var dismissY by remember { mutableFloatStateOf(0f) }
    val dismissScope = rememberCoroutineScope()
    fun Modifier.dismissDrag(): Modifier = pointerInput(onDismiss) {
        detectVerticalDragGestures(
            onVerticalDrag = { change, drag ->
                if (drag > 0f || dismissY > 0f) {
                    change.consume()
                    dismissY = (dismissY + drag).coerceAtLeast(0f)
                }
            },
            onDragEnd = {
                if (dismissY > 160f) {
                    onDismiss()
                } else {
                    val from = dismissY
                    dismissScope.launch {
                        animate(from, 0f) { value, _ -> dismissY = value }
                    }
                }
            },
            onDragCancel = {
                val from = dismissY
                dismissScope.launch {
                    animate(from, 0f) { value, _ -> dismissY = value }
                }
            },
        )
    }
    val playerPalette = KittyDarkPalette.copy(
        accent = LookState.accent,
        onAccent = LookState.onAccent(),
    )
    CompositionLocalProvider(LocalKittyPalette provides playerPalette) {
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = size.width * playerBackPose.translationFraction
                alpha = playerBackPose.alpha
                scaleX = playerBackPose.scale
                scaleY = playerBackPose.scale
            }
            .offset { androidx.compose.ui.unit.IntOffset(0, dismissY.toInt()) }
            .background(Color(0xFF0B0C0E)),
    ) {
        // AniFuse fullscreen chrome only — old page bar / 16:9 card / shelf gone.
        VideoStage(modifier = Modifier.weight(1f).then(stageModifier))
    }
    }
    }
}

@Composable
private fun ShelfAction(
    label: String,
    enabled: Boolean,
    selected: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val filled = selected
    val tint = when {
        filled -> Color.Black
        enabled -> Color.White.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.3f)
    }
    Box(
        modifier = Modifier
            .height(36.dp)
            .then(if (enabled) Modifier.spacePress(onClick) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .background(if (filled) Color.White else Color(0xFF0C0C10))
            .border(
                0.5.dp,
                if (filled) Color.White else Color.White.copy(alpha = if (enabled) 0.08f else 0.04f),
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = tint)
                Spacer(Modifier.width(4.dp))
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}

@OptIn(UnstableApi::class)
private fun subtitleConfig(
    track: SubtitleTrack,
    default: Boolean = false,
): MediaItem.SubtitleConfiguration? {
    val uri = track.playableUri() ?: return null
    val mime = track.resolvedMime()
    return MediaItem.SubtitleConfiguration.Builder(uri)
        .setMimeType(mime)
        .setLanguage(track.language ?: "en")
        .setLabel(track.label)
        .setSelectionFlags(if (default) C.SELECTION_FLAG_DEFAULT else 0)
        .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
        .build()
}

private data class PlayerBundle(
    val player: ExoPlayer,
    val trackSelector: DefaultTrackSelector,
    val pipeline: PlaybackPipeline,
    val bandwidth: ReseedableBandwidthMeter,
    val network: AbrNetworkClass = AbrNetworkClass.Wifi,
    val loadControl: LiveAbrLoadControl? = null,
)

/** Sample active network once at ExoPlayer build for the ABR ladder. */
private fun abrNetworkClassFor(context: Context): AbrNetworkClass {
    val cm = context.getSystemService(ConnectivityManager::class.java)
        ?: return AbrNetworkClass.Offline
    val network = cm.activeNetwork ?: return AbrNetworkClass.Offline
    val caps = cm.getNetworkCapabilities(network) ?: return AbrNetworkClass.Offline
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val activeWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    val activeVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    val siblingWifi = cm.allNetworks.any { other ->
        if (other == network) return@any false
        val otherCaps = cm.getNetworkCapabilities(other) ?: return@any false
        otherCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            otherCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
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

private data class PlayerClock(
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    val state: Int,
    val playWhenReady: Boolean,
    val bufferedMs: Long = 0L,
)

private fun playerClock(player: Player): PlayerClock = PlayerClock(
    positionMs = player.currentPosition.coerceAtLeast(0L),
    durationMs = player.duration,
    playing = player.isPlaying,
    state = player.playbackState,
    playWhenReady = player.playWhenReady,
    bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
)

@OptIn(UnstableApi::class)
private fun buildTextOptions(tracks: Tracks, external: List<SubtitleTrack>): List<TextOption> {
    val out = ArrayList<TextOption>()
    out += TextOption(id = "off", label = "Off")
    out += TextOption(id = "auto", label = "Auto")
    var externalIdx = 0
    val usedIds = HashSet<String>()
    tracks.groups.forEachIndexed { _, group ->
        if (group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
        for (ti in 0 until group.length) {
            if (!group.isTrackSupported(ti)) continue
            val format: Format = group.getTrackFormat(ti)
            val label = format.label
                ?: format.language?.uppercase(Locale.US)
                ?: external.getOrNull(externalIdx)?.label
                ?: "Track ${out.size - 1}"
            externalIdx++
            var id = stableTextId(format.language, label)
            if (!usedIds.add(id)) {
                id = "$id#$ti"
                usedIds += id
            }
            out += TextOption(
                id = id,
                label = label,
                mediaGroup = group.mediaTrackGroup,
                trackIndex = ti,
            )
        }
    }
    return out
}

/** Stable across quality switches (group indices are not). */
private fun stableTextId(language: String?, label: String): String {
    val lang = language?.trim()?.lowercase(Locale.US).orEmpty()
    val normLabel = label.trim().lowercase(Locale.US)
    return when {
        lang.isNotBlank() && lang != "und" -> "lang:$lang|$normLabel"
        else -> "label:$normLabel"
    }
}

/** Off / Auto plus one row per sidecar, for the cast caption menu. */
private fun sidecarTextOptions(external: List<site.anikitty.app.data.servers.SubtitleTrack>): List<TextOption> {
    if (external.isEmpty()) return emptyList()
    return listOf(
        TextOption(id = "off", label = "Off"),
        TextOption(id = "auto", label = "Auto"),
    ) + external.map { track ->
        TextOption(
            id = stableTextId(track.language, track.label),
            label = track.label.ifBlank { "Subtitles" },
        )
    }
}

/** Language code embedded in [stableTextId], or null for off/auto/label-only. */
private fun languageFromTextOptionId(id: String?): String? {
    if (id.isNullOrBlank() || id == "off" || id == "auto") return null
    if (!id.startsWith("lang:")) return null
    val lang = id.removePrefix("lang:").substringBefore('|').trim().lowercase(Locale.US)
    return lang.takeIf { it.isNotBlank() && it != "und" }
}

/**
 * Rematch locked captions after a source swap — lang:/label: sticky like audio.
 * Exact id → same lang prefix → label → Auto (never invent a wrong language).
 */
internal fun rematchTextId(previous: String, options: List<TextOption>): String {
    if (previous == "off" || previous == "auto") return previous
    if (options.any { it.id == previous }) return previous
    val lang = previous.removePrefix("lang:").substringBefore("|").takeIf {
        previous.startsWith("lang:")
    }
    if (!lang.isNullOrBlank()) {
        options.firstOrNull { it.id.startsWith("lang:$lang") }?.id?.let { return it }
    }
    val labelKey = when {
        previous.startsWith("label:") -> previous.removePrefix("label:")
        previous.startsWith("lang:") -> previous.substringAfter("|", "")
        else -> previous
    }
    if (labelKey.isNotBlank()) {
        options.firstOrNull {
            it.id == "label:$labelKey" || it.label.equals(labelKey, ignoreCase = true)
        }?.id?.let { return it }
    }
    return "auto"
}

/**
 * Keep prior caption language rows across a transient Off·Auto-only tracks
 * pulse after setMediaItem / prepare. Fresh language rows always win.
 */
internal fun stickyTextLadder(
    fresh: List<TextOption>,
    previous: List<TextOption>,
): List<TextOption> {
    val freshHasLang = fresh.any { it.id != "off" && it.id != "auto" }
    if (freshHasLang) return fresh
    val prevHasLang = previous.any { it.id != "off" && it.id != "auto" }
    return if (prevHasLang) previous else fresh
}

/** Theater Quality chips when CastPlayer reports no ladder. */
private fun castTheaterVideoOptions(): List<VideoOption> = listOf(
    VideoOption(id = "auto", label = "Auto (best available)"),
    VideoOption(id = "1080p", label = "1080p · Full HD", height = 1080, width = 1920),
    VideoOption(id = "720p", label = "720p · HD", height = 720, width = 1280),
    VideoOption(id = "480p", label = "480p", height = 480, width = 854),
)

@OptIn(UnstableApi::class)
private fun buildVideoOptions(tracks: Tracks): List<VideoOption> {
    data class Cand(val height: Int, val width: Int, val group: TrackGroup, val index: Int, val bitrate: Int)
    val cands = ArrayList<Cand>()
    for (i in 0 until tracks.groups.size) {
        val group = tracks.groups[i]
        if (group.type != C.TRACK_TYPE_VIDEO) continue
        val media = group.mediaTrackGroup
        for (t in 0 until group.length) {
            if (!group.isTrackSupported(t)) continue
            val format = group.getTrackFormat(t)
            val height = format.height
            if (height <= 0) continue
            cands += Cand(
                height = height,
                width = format.width.coerceAtLeast(0),
                group = media,
                index = t,
                bitrate = format.bitrate,
            )
        }
    }
    if (cands.isEmpty()) {
        return listOf(VideoOption(id = "auto", label = "Auto (best available)"))
    }
    // One row per unique height — keep the highest-bitrate variant for that height.
    val bestByHeight = cands
        .groupBy { it.height }
        .map { (_, list) -> list.maxBy { it.bitrate } }
        .sortedByDescending { it.height }
    val out = ArrayList<VideoOption>(bestByHeight.size + 1)
    out += VideoOption(id = "auto", label = "Auto (best available)")
    for (c in bestByHeight) {
        val label = when {
            c.height >= 2160 -> "2160p · 4K"
            c.height >= 1440 -> "1440p · QHD"
            c.height >= 1080 -> "1080p · Full HD"
            c.height >= 720 -> "720p · HD"
            c.height >= 480 -> "480p"
            else -> "${c.height}p"
        }
        out += VideoOption(
            id = "${c.height}p",
            label = label,
            height = c.height,
            width = c.width,
            mediaGroup = c.group,
            trackIndex = c.index,
        )
    }
    return out
}

/**
 * Keep the phone (and Cast) resolution ladder across a transient Auto-only
 * tracks pulse after setMediaItem / prepare. Cast falls back to theater seeds
 * when neither fresh nor previous has heights.
 */
internal fun stickyVideoLadder(
    fresh: List<VideoOption>,
    previous: List<VideoOption>,
    casting: Boolean,
    theaterFallback: List<VideoOption> = emptyList(),
): List<VideoOption> {
    if (fresh.any { it.height > 0 }) return fresh
    if (previous.any { it.height > 0 }) return previous
    return if (casting) theaterFallback.ifEmpty { fresh } else fresh
}

/**
 * Sheet rows: keep a locked Np chip visible when the live ladder briefly
 * lacks that rung so the selection does not look like Auto.
 */
internal fun stickyGlassResolutions(
    options: List<VideoOption>,
    selectedId: String,
    casting: Boolean,
    theaterFallback: List<VideoOption> = emptyList(),
): List<VideoOption> {
    val base = when {
        options.any { it.height > 0 } -> options
        casting && theaterFallback.isNotEmpty() -> theaterFallback
        else -> options.ifEmpty {
            listOf(VideoOption(id = "auto", label = "Auto (best available)"))
        }
    }
    if (selectedId == "auto" || base.any { it.id == selectedId }) return base
    val height = selectedId.removeSuffix("p").toIntOrNull()?.takeIf { it > 0 } ?: return base
    val locked = VideoOption(id = selectedId, label = "${height}p", height = height)
    val auto = base.firstOrNull { it.id == "auto" }
    val rest = base.filter { it.id != "auto" }
    return listOfNotNull(auto) + locked + rest
}

/**
 * Rematch a locked height after a source swap. A transient Auto-only ladder
 * must not unlock the user into Auto — keep [previous] so MaxVideoSize still
 * parses from the id. When a real ladder exists without the exact rung, pick
 * the closest lower-or-equal height; if every rung is higher, climb to the
 * closest above so an emergency low rematch does not stay stuck under a
 * recovered host's MaxVideoSize / castMaxHeight ceiling.
 */
internal fun rematchVideoId(previous: String, options: List<VideoOption>): String {
    if (previous == "auto") return "auto"
    if (options.any { it.id == previous }) return previous
    val height = previous.removeSuffix("p").toIntOrNull()
    if (height != null) {
        options.firstOrNull { it.height == height }?.id?.let { return it }
        // Closest lower-or-equal height if the exact rung disappeared after a source switch.
        options.filter { it.height in 1..height }.maxByOrNull { it.height }?.id?.let { return it }
        // Recovery host only offers higher rungs — climb to the nearest above.
        options.filter { it.height > height }.minByOrNull { it.height }?.id?.let { return it }
        // No usable ladder yet — keep the lock.
        return previous
    }
    return "auto"
}

/** Language, name, and channel layout for one in-file audio track. */
internal fun audioTrackLabel(
    language: String?,
    label: String?,
    channelCount: Int,
    index: Int,
): String {
    val named = label?.trim().orEmpty()
    val lang = language?.trim()?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
    val channels = when (channelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        in 6..8 -> "Surround"
        else -> null
    }
    val base = when {
        named.isNotEmpty() && lang != null && !named.equals(lang, ignoreCase = true) ->
            "$named · ${lang.uppercase(Locale.US)}"
        named.isNotEmpty() -> named
        lang != null -> lang.uppercase(Locale.US)
        else -> "Track $index"
    }
    return if (channels != null && !base.contains(channels, ignoreCase = true)) "$base · $channels" else base
}

@OptIn(UnstableApi::class)
internal fun buildAudioOptions(tracks: Tracks): List<AudioOption> {
    val out = ArrayList<AudioOption>()
    val used = HashSet<String>()
    tracks.groups.forEach { group ->
        if (group.type != C.TRACK_TYPE_AUDIO) return@forEach
        for (ti in 0 until group.length) {
            if (!group.isTrackSupported(ti)) continue
            val format = group.getTrackFormat(ti)
            val label = audioTrackLabel(format.language, format.label, format.channelCount, out.size + 1)
            var id = stableTextId(format.language, label)
            if (!used.add(id)) {
                id = "$id#$ti"
                used += id
            }
            out += AudioOption(
                id = id,
                label = label,
                mediaGroup = group.mediaTrackGroup,
                trackIndex = ti,
                selectedByPlayer = group.isTrackSelected(ti),
            )
        }
    }
    return out
}

/** Keep prior in-file audio rows across a transient empty tracks pulse. */
internal fun stickyAudioLadder(
    fresh: List<AudioOption>,
    previous: List<AudioOption>,
): List<AudioOption> = if (fresh.isNotEmpty()) fresh else previous

/**
 * Rematch locked audio after a source swap — lang:/label: sticky like text.
 * Exact id → same lang prefix → label → Auto (never invent a wrong language).
 */
internal fun rematchAudioId(previous: String, options: List<AudioOption>): String {
    if (previous == "auto") return "auto"
    if (options.any { it.id == previous }) return previous
    val lang = previous.removePrefix("lang:").substringBefore("|").takeIf {
        previous.startsWith("lang:")
    }
    if (!lang.isNullOrBlank()) {
        options.firstOrNull { it.id.startsWith("lang:$lang") }?.id?.let { return it }
    }
    val labelKey = when {
        previous.startsWith("label:") -> previous.removePrefix("label:")
        previous.startsWith("lang:") -> previous.substringAfter("|", "")
        else -> previous
    }
    if (labelKey.isNotBlank()) {
        options.firstOrNull {
            it.id == "label:$labelKey" || it.label.equals(labelKey, ignoreCase = true)
        }?.id?.let { return it }
    }
    return "auto"
}

@OptIn(UnstableApi::class)
private fun applyAudioSelection(
    selector: DefaultTrackSelector,
    selectedId: String,
    options: List<AudioOption>,
) {
    val params = selector.buildUponParameters()
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
    if (selectedId == "auto") {
        selector.parameters = params.build()
        return
    }
    val concrete = options.firstOrNull { it.id == selectedId && it.mediaGroup != null }
    selector.parameters = if (concrete?.mediaGroup != null) {
        params.setOverrideForType(
            TrackSelectionOverride(concrete.mediaGroup, listOf(concrete.trackIndex)),
        ).build()
    } else {
        params.build()
    }
}

@OptIn(UnstableApi::class)
private fun applyVideoSelection(
    selector: DefaultTrackSelector,
    selectedId: String,
    options: List<VideoOption>,
) {
    val params = selector.buildUponParameters()
        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
    if (selectedId == "auto") {
        selector.parameters = params
            .setForceHighestSupportedBitrate(false)
            .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
            .build()
        return
    }
    // A chosen height is a ceiling. The ladder can still drop when that rung stalls.
    val concrete = options.firstOrNull { it.id == selectedId }
    val height = concrete?.height?.takeIf { it > 0 }
        ?: selectedId.removeSuffix("p").toIntOrNull()?.takeIf { it > 0 }
    selector.parameters = if (height != null) {
        params
            .setForceHighestSupportedBitrate(false)
            .setMaxVideoSize(Int.MAX_VALUE, height)
            .build()
    } else {
        params.build()
    }
}

@OptIn(UnstableApi::class)
private fun applyTextSelection(
    selector: DefaultTrackSelector,
    selectedId: String,
    options: List<TextOption>,
    enabled: Boolean,
) {
    val params = selector.buildUponParameters()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setSelectUndeterminedTextLanguage(true)
        .setPreferredTextLanguage("en")
    if (!enabled || selectedId == "off") {
        selector.parameters = params
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        return
    }
    params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
    if (selectedId == "auto") {
        // Preferred language picks English. Locking the first group used to
        // override that and play whatever track the file listed first.
        selector.parameters = params.build()
        return
    }
    val concrete = options.firstOrNull { it.id == selectedId }
    val mediaGroup = concrete?.mediaGroup
    if (mediaGroup != null) {
        params.setOverrideForType(
            TrackSelectionOverride(mediaGroup, listOf(concrete.trackIndex)),
        )
    }
    selector.parameters = params.build()
}

/** PiP fights artwork less with a thicker outline and higher bottom pad. */
private fun pipCaptionStyle(style: SubStyle): SubStyle = style.copy(
    edgeType = CaptionStyleCompat.EDGE_TYPE_OUTLINE,
    bold = true,
    bottomPad = (style.bottomPad + 0.06f).coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX),
    bgMode = if (style.bgMode == SubBgMode.None) SubBgMode.Soft else style.bgMode,
    bgAlpha = style.bgAlpha.coerceAtLeast(0.45f),
)

@OptIn(UnstableApi::class)
private fun applyCaptionStyle(playerView: PlayerView?, style: SubStyle, scale: Float = 1f) {
    val view = playerView?.subtitleView ?: return
    view.visibility = android.view.View.VISIBLE
    view.setApplyEmbeddedStyles(false)
    view.setApplyEmbeddedFontSizes(false)
    val alpha = (style.bgAlpha.coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255)
    // Backdrop modes approximate caption plates on Media3 SubtitleView.
    // "Blur" is a dense plate — Media3 cannot frosted-blur cue backgrounds.
    val (bg, window) = when (style.bgMode) {
        SubBgMode.None -> AndroidColor.TRANSPARENT to AndroidColor.TRANSPARENT
        SubBgMode.Soft -> AndroidColor.TRANSPARENT to AndroidColor.argb((alpha * 0.7f).toInt(), 0, 0, 0)
        SubBgMode.Blur -> AndroidColor.argb((alpha * 0.62f).toInt(), 0, 0, 0) to
            AndroidColor.argb(alpha, 0, 0, 0)
        SubBgMode.Solid -> AndroidColor.argb(alpha, 0, 0, 0) to AndroidColor.TRANSPARENT
    }
    val family = when (style.typeface) {
        SubTypeface.Sans -> Typeface.SANS_SERIF
        SubTypeface.Serif -> Typeface.SERIF
        SubTypeface.Mono -> Typeface.MONOSPACE
    }
    view.setStyle(
        CaptionStyleCompat(
            style.color,
            bg,
            window,
            style.edgeType,
            AndroidColor.BLACK,
            Typeface.create(
                family,
                when {
                    style.bold && style.italic -> Typeface.BOLD_ITALIC
                    style.bold -> Typeface.BOLD
                    style.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                },
            ),
        ),
    )
    val metrics = view.resources.displayMetrics
    val sizeSp = style.sizeSp.coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)
    // Exact sp → px. No hidden density floor that keeps captions oversized.
    val px = sizeSp * metrics.density * scale.coerceIn(0.45f, 1.4f)
    view.setFixedTextSize(Cue.TEXT_SIZE_TYPE_ABSOLUTE, px)
    view.setBottomPaddingFraction(style.bottomPad.coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX))
}

private fun loadSubStyle(prefs: android.content.SharedPreferences): SubStyle {
    val version = prefs.getInt("sub_style_v", 0)
    if (version < SUB_STYLE_VERSION && stockCaptionLook(prefs, version)) return SubStyle()
    val bgMode = when (prefs.getString("sub_bg_mode", null)) {
        SubBgMode.None.name -> SubBgMode.None
        SubBgMode.Soft.name -> SubBgMode.Soft
        SubBgMode.Blur.name -> SubBgMode.Blur
        SubBgMode.Solid.name -> SubBgMode.Solid
        else -> if (prefs.getBoolean("sub_bg", true)) SubBgMode.Soft else SubBgMode.None
    }
    val storedSize = if (prefs.contains("sub_size_sp")) {
        prefs.getFloat("sub_size_sp", DEFAULT_SUB_SIZE_SP)
    } else {
        DEFAULT_SUB_SIZE_SP
    }
    // The 10.5 default rewrite is only for looks saved before the overlay.
    // A size chosen on version 5 or later stays, even when it sits near 10.5.
    val sizeSp = when {
        version >= SUB_STYLE_OVERLAY && prefs.contains("sub_size_sp") -> storedSize
        !prefs.contains("sub_size_sp") -> DEFAULT_SUB_SIZE_SP
        kotlin.math.abs(storedSize - 10.5f) < 0.25f -> DEFAULT_SUB_SIZE_SP
        else -> storedSize
    }
    // Persist Low→Top as saved. Only clamp to valid slider bounds — never rewrite Low up.
    val rawBottom = if (prefs.contains("sub_bottom")) {
        prefs.getFloat("sub_bottom", DEFAULT_SUB_BOTTOM_PAD)
    } else {
        DEFAULT_SUB_BOTTOM_PAD
    }
    val bottom = if (rawBottom.isFinite()) {
        rawBottom.coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX)
    } else {
        DEFAULT_SUB_BOTTOM_PAD
    }
    val typeface = when (prefs.getString("sub_typeface", null)) {
        SubTypeface.Serif.name -> SubTypeface.Serif
        SubTypeface.Mono.name -> SubTypeface.Mono
        else -> SubTypeface.Sans
    }
    return SubStyle(
        sizeSp = sizeSp.coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX),
        bottomPad = bottom,
        color = prefs.getInt("sub_color", AndroidColor.WHITE),
        bgMode = bgMode,
        edgeType = prefs.getInt("sub_edge", CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW),
        bold = prefs.getBoolean("sub_bold", false),
        italic = prefs.getBoolean("sub_italic", false),
        bgAlpha = prefs.getFloat("sub_bg_alpha", 0.55f).let { if (it.isFinite()) it.coerceIn(0.15f, 1f) else 0.55f },
        typeface = typeface,
    )
}

/**
 * True when the saved look is still a stock caption style we can replace.
 * The old 9/10.5sp soft-box fingerprint only applies before version 5.
 * From the overlay onward, the only stock look we replace is the untouched
 * drop-shadow default. A chosen size, box, or color stays.
 */
private fun stockCaptionLook(prefs: android.content.SharedPreferences, version: Int): Boolean {
    if (version >= SUB_STYLE_OVERLAY) return shadowStockFromOverlay(prefs)
    if (!prefs.contains("sub_size_sp") && !prefs.contains("sub_bg_mode")) return true
    val size = prefs.getFloat("sub_size_sp", 9f)
    val bg = prefs.getString("sub_bg_mode", SubBgMode.Soft.name)
    val edge = prefs.getInt("sub_edge", CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
    val color = prefs.getInt("sub_color", AndroidColor.WHITE)
    val bold = prefs.getBoolean("sub_bold", false)
    val previousSize = kotlin.math.abs(size - 9f) < 0.4f || kotlin.math.abs(size - 10.5f) < 0.25f
    return previousSize &&
        bg == SubBgMode.Soft.name &&
        edge == CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW &&
        color == AndroidColor.WHITE &&
        !bold
}

/**
 * The 1.2.7-dev.6 stock look: 20sp italic, no box, drop shadow, light grey.
 * That was written as soon as the player opened, so it is not a custom choice.
 */
private fun shadowStockFromOverlay(prefs: android.content.SharedPreferences): Boolean {
    if (!prefs.contains("sub_size_sp") || !prefs.contains("sub_edge")) return false
    val size = prefs.getFloat("sub_size_sp", 0f)
    val bottom = prefs.getFloat("sub_bottom", -1f)
    val alpha = prefs.getFloat("sub_bg_alpha", -1f)
    return kotlin.math.abs(size - 20f) < 0.4f &&
        kotlin.math.abs(bottom - 0.20f) < 0.02f &&
        kotlin.math.abs(alpha - 0.55f) < 0.02f &&
        prefs.getString("sub_bg_mode", null) == SubBgMode.None.name &&
        prefs.getInt("sub_edge", -1) == CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW &&
        prefs.getInt("sub_color", 0) == AndroidColor.rgb(242, 242, 242) &&
        !prefs.getBoolean("sub_bold", true) &&
        prefs.getBoolean("sub_italic", false)
}

/** Italic outlined captions, clear of the control pills. A saved custom look is kept. */
private const val SUB_STYLE_VERSION = 6
/** First saved version that already records an intentional overlay caption look. */
private const val SUB_STYLE_OVERLAY = 5
private const val DEFAULT_SUB_SIZE_SP = 20f
/** Free-range caption size — small enough for dense lines, large enough for big-screen theater. */
private const val SUB_SIZE_SP_MIN = 6f
private const val SUB_SIZE_SP_MAX = 72f
/** Sits the line just above the progress bar and control pills. */
private const val DEFAULT_SUB_BOTTOM_PAD = 0.20f
private const val SUB_BOTTOM_MIN = 0.03f
private const val SUB_BOTTOM_MAX = 0.30f

private fun formatPlayerClock(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun brightnessFraction(activity: Activity): Float {
    val current = activity.window.attributes.screenBrightness
    if (current >= 0f) return current.coerceIn(0.01f, 1f)
    val raw = android.provider.Settings.System.getInt(
        activity.contentResolver,
        android.provider.Settings.System.SCREEN_BRIGHTNESS,
        128,
    )
    return (raw / 255f).coerceIn(0.01f, 1f)
}

private fun applyBrightness(activity: Activity, fraction: Float) {
    activity.window.attributes = activity.window.attributes.apply {
        screenBrightness = fraction.coerceIn(0.01f, 1f)
    }
}

private fun volumeFraction(context: android.content.Context): Float {
    val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return 0f
    val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) / max.toFloat()
}

private fun applyVolumeFraction(context: android.content.Context, fraction: Float) {
    val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return
    val stream = android.media.AudioManager.STREAM_MUSIC
    val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    val next = (fraction.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
    if (next != audio.getStreamVolume(stream)) audio.setStreamVolume(stream, next, 0)
}

private fun nudgeBrightness(context: android.content.Context, view: android.view.View, delta: Float): Float {
    val activity = context as? Activity ?: return 0.5f
    val base = brightnessFraction(activity)
    val next = (base + delta).coerceIn(0.01f, 1f)
    if (base <= 0.02f && next <= 0.02f || base >= 0.99f && next >= 0.99f) {
        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
    }
    activity.window.attributes = activity.window.attributes.apply { screenBrightness = next }
    return next
}

private fun nudgeVolume(context: android.content.Context, view: android.view.View, delta: Float): Float {
    val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return 0f
    val stream = android.media.AudioManager.STREAM_MUSIC
    val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    val current = audio.getStreamVolume(stream)
    val steps = when {
        delta > 0.012f -> 1
        delta < -0.012f -> -1
        else -> 0
    }
    val next = (current + steps).coerceIn(0, max)
    if (steps != 0 && (next == 0 || next == max) && next != current) {
        KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
    }
    if (next != current) audio.setStreamVolume(stream, next, 0)
    return next / max.toFloat()
}

private fun shortQuality(label: String): String {
    val m = Regex("""(\d{3,4}p)""", RegexOption.IGNORE_CASE).find(label)
    return m?.groupValues?.get(1) ?: label.take(12)
}

private fun resizeLabel(mode: Int): String = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Fill"
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch"
    else -> "Fit"
}

private fun menuQualityValue(raw: String): String {
    val parts = raw.split(" · ")
    return if (parts.size == 2) "${parts[0]} (${parts[1]})" else raw
}

private fun subtitlePercent(sizeSp: Float): Int =
    (sizeSp / DEFAULT_SUB_SIZE_SP * 100f).toInt().coerceIn(30, 360)

@Composable
private fun PlayerMenuSectionLabel(label: String) {
    Text(
        label.uppercase(),
        color = Color.White.copy(alpha = 0.45f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp, end = 16.dp),
    )
}

@Composable
private fun CaptionPreview(style: SubStyle) {
    val previewColor = Color(style.color)
    val previewBg = when (style.bgMode) {
        SubBgMode.None -> Color.Transparent
        SubBgMode.Soft -> Color.Black.copy(alpha = style.bgAlpha * 0.55f)
        SubBgMode.Blur -> Color.Black.copy(alpha = style.bgAlpha * 0.78f)
        SubBgMode.Solid -> Color.Black.copy(alpha = style.bgAlpha.coerceAtLeast(0.75f))
    }
    val family = when (style.typeface) {
        SubTypeface.Sans -> androidx.compose.ui.text.font.FontFamily.SansSerif
        SubTypeface.Serif -> androidx.compose.ui.text.font.FontFamily.Serif
        SubTypeface.Mono -> androidx.compose.ui.text.font.FontFamily.Monospace
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Sample subtitle · 字幕サンプル",
            color = previewColor,
            fontSize = style.sizeSp.coerceIn(12f, 40f).sp,
            fontFamily = family,
            fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Medium,
            fontStyle = if (style.italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
            maxLines = 2,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(previewBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun CaptionColorSwatches(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            "COLOR",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            captionColors().forEach { (color, label) ->
                val selected = style.color == color
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .playerFocusCue(CircleShape)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                            shape = CircleShape,
                        )
                        .clickable(
                            onClickLabel = label,
                        ) { onChange(style.copy(color = color)) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Text("✓", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptionEdgeChips(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            "EDGE",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(
                CaptionStyleCompat.EDGE_TYPE_OUTLINE to "Outline",
                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW to "Shadow",
                CaptionStyleCompat.EDGE_TYPE_RAISED to "Raised",
                CaptionStyleCompat.EDGE_TYPE_DEPRESSED to "Depressed",
                CaptionStyleCompat.EDGE_TYPE_NONE to "None",
            ).forEach { (edge, label) ->
                captionToggleChip(label, style.edgeType == edge) {
                    onChange(style.copy(edgeType = edge))
                }
            }
        }
    }
}

@Composable
private fun SubtitleSizePanel(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
    compact: Boolean = false,
) {
    val sizeSp = style.sizeSp
    val percent = subtitlePercent(sizeSp)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!compact) {
            CaptionPreview(style)
            Spacer(Modifier.height(16.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "A",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier
                    .playerFocusCue(RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onChange(style.copy(sizeSp = (sizeSp - 2f).coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)))
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
            Slider(
                value = sizeSp,
                onValueChange = { onChange(style.copy(sizeSp = it.coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX))) },
                valueRange = SUB_SIZE_SP_MIN..SUB_SIZE_SP_MAX,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
            Text(
                "A",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .playerFocusCue(RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onChange(style.copy(sizeSp = (sizeSp + 2f).coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)))
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Text(
            "$percent% · ${sizeSp.toInt()} sp",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(50, 75, 100, 150, 200, 300).forEach { preset ->
                val sp = (DEFAULT_SUB_SIZE_SP * preset / 100f)
                    .coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)
                val selected = kotlin.math.abs(sizeSp - sp) < 0.8f
                Text(
                    "$preset%",
                    color = if (selected) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .playerFocusCue(RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
                        .clickable { onChange(style.copy(sizeSp = sp)) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            captionToggleChip("Bold", style.bold) { onChange(style.copy(bold = !style.bold)) }
            captionToggleChip("Italic", style.italic) { onChange(style.copy(italic = !style.italic)) }
            captionToggleChip("Sans", style.typeface == SubTypeface.Sans) {
                onChange(style.copy(typeface = SubTypeface.Sans))
            }
            captionToggleChip("Serif", style.typeface == SubTypeface.Serif) {
                onChange(style.copy(typeface = SubTypeface.Serif))
            }
            captionToggleChip("Mono", style.typeface == SubTypeface.Mono) {
                onChange(style.copy(typeface = SubTypeface.Mono))
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Reset to default",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .playerFocusCue(RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .clickable { onChange(SubStyle()) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun captionToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .playerFocusCue(RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun SubtitleTimingPanel(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
    compact: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!compact) {
            CaptionPreview(style)
            Spacer(Modifier.height(16.dp))
        }
        Text(
            "POSITION",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Low",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(end = 12.dp),
            )
            Slider(
                value = style.bottomPad,
                onValueChange = { onChange(style.copy(bottomPad = it.coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX))) },
                valueRange = SUB_BOTTOM_MIN..SUB_BOTTOM_MAX,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
            Text(
                "High",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Text(
            timingLabel(style.bottomPad),
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf("Low" to 0.06f, "Mid" to 0.12f, "High" to 0.18f, "Top" to 0.24f).forEach { (label, pad) ->
                captionToggleChip(label, kotlin.math.abs(style.bottomPad - pad) < 0.01f) {
                    onChange(style.copy(bottomPad = pad))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SubtitleBackgroundPanel(
    style: SubStyle,
    onChange: (SubStyle) -> Unit,
    compact: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!compact) {
            CaptionPreview(style)
            Spacer(Modifier.height(16.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(
                SubBgMode.None to "None",
                SubBgMode.Soft to "Soft",
                SubBgMode.Blur to "Plate",
                SubBgMode.Solid to "Solid",
            ).forEach { (mode, label) ->
                captionToggleChip(label, style.bgMode == mode) {
                    onChange(style.copy(bgMode = mode))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Opacity",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(end = 12.dp),
            )
            Slider(
                value = style.bgAlpha,
                onValueChange = { onChange(style.copy(bgAlpha = it.coerceIn(0.15f, 1f))) },
                valueRange = 0.15f..1f,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
        }
        Text(
            "${(style.bgAlpha * 100).toInt()}%",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * One-time hint for the player's touch gestures. Shown once per install and
 * dismissed by tapping anywhere on it; never shown on TV (remote focus instead).
 */
@Composable
private fun PlayerGestureHint(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .stageGlassPlate(shape = shape, elevated = true)
            .clickable(role = Role.Button, onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Touch gestures",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Double-tap left or right to seek 10s\nDrag the left edge for brightness, the right edge for volume\nLong-press to play at 2×",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Got it",
            color = Color.Black,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

private enum class GestureHudKind { Brightness, Volume, Seek }

private data class GestureHud(
    val kind: GestureHudKind,
    val level: Float,
    val caption: String? = null,
)

private fun timingLabel(pad: Float): String = when {
    pad <= 0.09f -> "Low"
    pad <= 0.15f -> "Mid"
    pad <= 0.21f -> "High"
    else -> "Top"
}

private fun boostLabel(level: Int): String = when (level) {
    1 -> "Low"
    2 -> "Medium"
    3 -> "High"
    else -> "Off"
}

private fun edgeLabel(edge: Int): String = when (edge) {
    CaptionStyleCompat.EDGE_TYPE_OUTLINE -> "Outline"
    CaptionStyleCompat.EDGE_TYPE_RAISED -> "Raised"
    CaptionStyleCompat.EDGE_TYPE_DEPRESSED -> "Depressed"
    CaptionStyleCompat.EDGE_TYPE_NONE -> "None"
    else -> "Shadow"
}

private fun bgLabel(mode: SubBgMode): String = when (mode) {
    SubBgMode.None -> "None"
    SubBgMode.Soft -> "Soft"
    SubBgMode.Blur -> "Plate"
    SubBgMode.Solid -> "Solid"
}

private fun captionColors(): List<Pair<Int, String>> = listOf(
    AndroidColor.rgb(242, 242, 242) to "Grey",
    AndroidColor.WHITE to "White",
    AndroidColor.YELLOW to "Yellow",
    AndroidColor.CYAN to "Cyan",
    AndroidColor.rgb(255, 210, 140) to "Warm",
    AndroidColor.rgb(180, 255, 180) to "Mint",
    AndroidColor.rgb(220, 220, 255) to "Ice",
)

private fun captionColorLabel(color: Int): String =
    captionColors().firstOrNull { it.first == color }?.second ?: "Custom"

private fun sleepLabel(choice: Int): String = when (choice) {
    15 -> "15 min"
    30 -> "30 min"
    45 -> "45 min"
    -1 -> "End"
    else -> "Off"
}

internal fun speedLabel(speed: Float): String {
    return when {
        kotlin.math.abs(speed - 1f) < 0.01f -> "1×"
        speed == speed.toInt().toFloat() -> "${speed.toInt()}×"
        else -> String.format(Locale.US, "%.2g×", speed)
    }
}

private fun capturePlayerFrame(context: android.content.Context, playerView: PlayerView?) {
    val surfaceView = playerView?.videoSurfaceView as? android.view.SurfaceView
    val surface = surfaceView?.holder?.surface
    if (surfaceView == null || surface == null || !surface.isValid ||
        surfaceView.width <= 0 || surfaceView.height <= 0
    ) {
        Toast.makeText(context, "Couldn't capture this frame", Toast.LENGTH_SHORT).show()
        return
    }
    val bitmap = android.graphics.Bitmap.createBitmap(
        surfaceView.width,
        surfaceView.height,
        android.graphics.Bitmap.Config.ARGB_8888,
    )
    android.view.PixelCopy.request(
        surfaceView,
        bitmap,
        { result ->
            if (result != android.view.PixelCopy.SUCCESS) {
                Toast.makeText(context, "Couldn't capture this frame", Toast.LENGTH_SHORT).show()
                return@request
            }
            val dir = java.io.File(context.cacheDir, "frames").apply { mkdirs() }
            val file = java.io.File(dir, "frame-${System.currentTimeMillis()}.png")
            val wrote = runCatching {
                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }.isSuccess
            if (!wrote) {
                Toast.makeText(context, "Couldn't capture this frame", Toast.LENGTH_SHORT).show()
                return@request
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                android.content.Intent.createChooser(share, "Save frame")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
        android.os.Handler(android.os.Looper.getMainLooper()),
    )
}

private fun formatClock(ms: Long): String {
    val total = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

private class LoudnessHold {
    var effect: android.media.audiofx.LoudnessEnhancer? = null
    var session: Int = androidx.media3.common.C.AUDIO_SESSION_ID_UNSET
    var gain: Int = Int.MIN_VALUE

    fun release() {
        effect?.release()
        effect = null
        session = androidx.media3.common.C.AUDIO_SESSION_ID_UNSET
        gain = Int.MIN_VALUE
    }
}

internal fun formatClockPadded(ms: Long): String {
    val total = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatDurationMinutes(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms.coerceAtLeast(0L)).coerceAtLeast(1L)
    return if (minutes == 1L) "1 minute" else "$minutes minutes"
}

private const val DEFAULT_UA = DOWNLOAD_USER_AGENT
