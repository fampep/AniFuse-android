// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import site.anikitty.app.cast.CastSessionHelper
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.data.download.DownloadStatus
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.skip.SkipInterval
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.components.StageBackPose

/** The screen's local actions, handed to the stage code as one object. */
internal interface PlayerScreenActions {
    fun leaveTheaterLocal(): Unit
    fun enterTheaterLocal(): Unit
    fun goNextEpisodeLocal(): Unit
    fun goPreviousEpisodeLocal(): Unit
    fun shadowReadyNowLocal(leaveOffline: Boolean): Boolean
    fun swapToShadowLocal(resumeMs: Long, leaveOffline: Boolean): Boolean
    fun toggleMuteLocal(): Unit
    fun seekByLocal(deltaMs: Long, revealControls: Boolean): Unit
    fun skipToLocal(endMs: Long): Unit
    fun pickQualityLocal(index: Int): Unit
    fun enterPipLocal(): Unit
    fun playOnScreenLocal(): Unit
    fun pauseOnScreenLocal(): Unit
    fun toggleOnScreenLocal(): Unit
}

/**
 * Everything the screen body below the state declarations reads from
 * [PlayerScreen]: its parameters, its derived values, its local actions and
 * its state objects. State is passed as the live Compose state, so a write
 * from the extracted code is the same write the screen made before the
 * split. Each extracted function starts by declaring the names it uses as
 * locals again, so its code resolves them exactly as it did inside the
 * screen function.
 */
internal class PlayerScreenContext(
    val title: String,
    val episode: Int,
    val anilistId: Int,
    val titleHint: String?,
    val onReport: ((String) -> Unit)?,
    val onClose: () -> Unit,
    val onDismiss: () -> Unit,
    val onToggleWatched: ((Int) -> Unit)?,
    val onNextEpisode: (() -> Unit)?,
    val totalEpisodes: Int,
    val watchedThrough: Int,
    val audio: String,
    val isMovie: Boolean,
    val onPickEpisode: ((Int) -> Unit)?,
    val onPickAudio: ((String) -> Unit)?,
    val episodeSlides: List<EpisodeSlide>,
    val fallbackArt: String?,
    val stageModifier: Modifier,
    val affinitySeedHosts: () -> List<String>,
    val accountStore: AccountStore?,
    val accountApi: AccountApi?,
    val accountSync: AccountSync?,
    val context: Context,
    val activity: Activity?,
    val displaySlides: List<EpisodeSlide>,
    val playerPrefs: SharedPreferences,
    val seekStepMs: Int,
    val seekStepSecondsState: MutableIntState,
    val subShiftMsState: MutableIntState,
    /** Edge-swipe travel choice (volume / brightness). */
    val swipeTravelState: MutableIntState,
    val audioManager: AudioManager,
    val castHelper: CastSessionHelper?,
    val castRouteReason: String?,
    val source: PlayableSource?,
    val playbackReady: Boolean,
    val downloadScope: CoroutineScope,
    val download: DownloadStatus?,
    val downloadAction: (() -> Unit)?,
    val television: Boolean,
    val theater: Boolean,
    val menuFocusGate: MenuFocusGate?,
    val mediaVolumeSilent: Boolean,
    val mediaVolumeOff: Boolean,
    val playbackLocal: Boolean,
    val previewEngine: PreviewFrameEngine?,
    val player: ExoPlayer?,
    val activePlayer: Player?,
    val playhead: Playhead,
    val playingOffline: Boolean,
    val showEndAutoplay: Boolean,
    val activeSkip: Pair<String, SkipInterval>?,
    val qualityLabel: String,
    val subLabel: String,
    val audioLabel: String,
    val castChromeUp: Boolean,
    val castScreenUp: Boolean,
    val castBlocks: Boolean,
    val titleLogoState: MutableState<String?>,
    val errorState: MutableState<String?>,
    val readyState: MutableState<Boolean>,
    val playingState: MutableState<Boolean>,
    val controlsVisibleState: MutableState<Boolean>,
    val chromeFocusedState: MutableState<Boolean>,
    val positionMsState: MutableLongState,
    val durationMsState: MutableLongState,
    val scrubbingState: MutableState<Boolean>,
    val scrubValueState: MutableFloatState,
    val playAttemptState: MutableIntState,
    val autoRetriesState: MutableIntState,
    val retryCountdownState: MutableState<Int?>,
    val playlistState: MutableState<List<PlayableSource>>,
    val sourceIndexState: MutableIntState,
    val deadHostsState: MutableState<Set<String>>,
    val shadowListState: MutableState<List<PlayableSource>>,
    val shadowHostState: MutableState<String?>,
    val refreshingSourcesState: MutableState<Boolean>,
    val settleAfterResolveState: MutableState<Boolean>,
    val recoveryNoteState: MutableState<String?>,
    val failoverGlassState: MutableState<PlayerFailoverGlassState?>,
    val retriedSourceState: MutableState<Boolean>,
    val offlineRetriedState: MutableState<Boolean>,
    val skipTimesState: MutableState<SkipTimes>,
    val didSeekStartState: MutableState<Boolean>,
    val resumeAtMsState: MutableLongState,
    val allowHistoryFallbackState: MutableState<Boolean>,
    /** "Resuming at 12:40" pill after the opening resume seek lands. */
    val resumeNoteState: MutableState<String?>,
    val panelState: MutableState<PlayerMenuPage>,
    val sourcePanelFocusState: MutableState<Boolean>,
    val episodeJumpFocusState: MutableState<Boolean>,
    val resizeModeState: MutableIntState,
    val subStyleState: MutableState<SubStyle>,
    val subsEnabledState: MutableState<Boolean>,
    val selectedTextIdState: MutableState<String>,
    val textOptionsState: MutableState<List<TextOption>>,
    val selectedVideoIdState: MutableState<String>,
    val renderedHeightState: MutableIntState,
    val videoOptionsState: MutableState<List<VideoOption>>,
    val selectedAudioIdState: MutableState<String>,
    val audioOptionsState: MutableState<List<AudioOption>>,
    val playerViewRefState: MutableState<PlayerView?>,
    val autoSkipState: MutableState<Boolean>,
    val autoSkipCreditsState: MutableState<Boolean>,
    val showGestureHintState: MutableState<Boolean>,
    val playbackSpeedState: MutableFloatState,
    val volumeBoostState: MutableIntState,
    val autoNextState: MutableState<Boolean>,
    val holdBoostState: MutableState<Boolean>,
    val swallowCenterClickState: MutableState<Boolean>,
    val zoomNoteState: MutableState<String?>,
    val gestureHudState: MutableState<GestureHud?>,
    val gestureDraggingState: MutableState<Boolean>,
    val controlsLockedState: MutableState<Boolean>,
    val seekFlashMsState: MutableLongState,
    val bufferingState: MutableState<Boolean>,
    val isCastingState: MutableState<Boolean>,
    val castHintState: MutableState<String?>,
    val noAudioNoticeState: MutableState<Boolean>,
    val mediaVolumeState: MutableIntState,
    val mediaVolumeMaxState: MutableIntState,
    val castPendingState: MutableState<Boolean>,
    val castWarmReadyState: MutableState<Boolean>,
    val castSeekArmedAtState: MutableLongState,
    val phoneSeekArmedAtState: MutableLongState,
    val phoneTrickleStallAgeMsState: MutableLongState,
    val castTrickleStallAgeMsState: MutableLongState,
    val nearEndDismissedState: MutableState<Boolean>,
    val playbackEndedState: MutableState<Boolean>,
    val autoplayCancelledState: MutableState<Boolean>,
    val autoplaySecLeftState: MutableIntState,
    val nextTriggeredState: MutableState<Boolean>,
    val sleepChoiceState: MutableIntState,
    val sleepArmedAtState: MutableLongState,
    val sleepRemainingMsState: MutableLongState,
    val sleepNoteState: MutableState<String?>,
    val hostHealthTickState: MutableIntState,
    val librarySubtitlesState: MutableState<List<SubtitleTrack>>,
    val captionsLoadingState: MutableState<Boolean>,
    val stageChromeState: MutableState<Boolean>,
    val showAudioSwitchState: MutableState<Boolean>,
    val stagePokeState: MutableIntState,
    val mutedState: MutableState<Boolean>,
    val volumeHintDismissedState: MutableState<Boolean>,
    val playerBackPoseState: MutableState<StageBackPose>,
    val shadowPrefetchHotState: MutableState<Boolean>,
    val nearEndOfferState: MutableState<Boolean>,
    val shelfMinutesState: MutableIntState,
    val inPipState: MutableState<Boolean>,
    val pipEnabledState: MutableState<Boolean>,
    /** Night mode: dim + slightly warm picture. Off by default, remembered. */
    val nightModeState: MutableState<Boolean>,
    /** TV remote shortcut list, up over the stage. */
    val tvShortcutHintState: MutableState<Boolean>,
    val actions: PlayerScreenActions,
)
