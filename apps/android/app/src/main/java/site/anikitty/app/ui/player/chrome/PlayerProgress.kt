// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package site.anikitty.app.ui.player

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.data.skip.SkipTimes
import site.anikitty.app.ui.theme.KittySans
import site.anikitty.app.ui.theme.PlayerChrome

internal class Playhead {
    var ms: Long = 0L
}

@Composable
internal fun LiveTimeline(
    player: Player?,
    scrubbing: Boolean,
    scrubValue: Float,
    durationMs: Long,
    skipTimes: SkipTimes,
    thumbnails: site.anikitty.app.data.servers.ThumbnailTrack?,
    mediaUrl: String?,
    mediaHeaders: Map<String, String> = emptyMap(),
    previewEngine: PreviewFrameEngine? = null,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    showClock: Boolean = true,
    thinScrubber: Boolean = false,
    /** Video.js Default progress-holder colors (inline control-bar scrub). */
    vjsScrubber: Boolean = false,
) {
    var liveMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(player, scrubbing) {
        val p = player ?: return@LaunchedEffect
        while (true) {
            if (!scrubbing) {
                val next = p.currentPosition.coerceAtLeast(0L)
                if (next != liveMs) liveMs = next
            }
            delay(200)
        }
    }
    val shown = if (scrubbing) (scrubValue * durationMs).toLong() else liveMs
    val dur = durationMs.coerceAtLeast(1L).toFloat()
    var bufferedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(player) {
        val p = player ?: return@LaunchedEffect
        while (true) {
            val next = p.bufferedPosition.coerceAtLeast(0L)
            if (next != bufferedMs) bufferedMs = next
            delay(220)
        }
    }
    val buffered = if (durationMs > 0L) {
        (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val loader = remember(thumbnails?.url, mediaUrl, mediaHeaders, previewEngine) {
        ThumbnailLoader(context, thumbnails, mediaUrl, mediaHeaders, previewEngine)
    }
    DisposableEffect(loader) {
        onDispose { loader.release() }
    }
    LaunchedEffect(loader) {
        loader.warm()
    }
    // Prefetch the plate under the live playhead so mid-episode scrub is warm
    // before the finger lands. Poll liveMs / scrubbing via rememberUpdatedState —
    // do not key the effect on them, or every 200ms tick cancels warmAround
    // mid-VTT and never retries. Commit lastPlayheadWarmMs only after warmAround.
    var lastPlayheadWarmMs by remember(loader) { mutableLongStateOf(-1L) }
    val latestLiveMs by rememberUpdatedState(liveMs)
    val latestScrubbing by rememberUpdatedState(scrubbing)
    LaunchedEffect(loader, durationMs) {
        if (durationMs <= 0L) return@LaunchedEffect
        while (isActive) {
            if (latestScrubbing) {
                delay(200)
                continue
            }
            val target = scrubPreviewPlayheadWarmMs(latestLiveMs, durationMs)
            if (target == null) {
                delay(200)
                continue
            }
            if (lastPlayheadWarmMs >= 0L &&
                !scrubPreviewShouldRewarmPlayhead(lastPlayheadWarmMs, target)
            ) {
                delay(200)
                continue
            }
            // Cold VTT / empty cues must not stamp the target — that locks out
            // rewarm for 15s while mid-episode scrub stays plate-dark.
            if (scrubPreviewShouldCommitWarm(loader.warmAround(target))) {
                lastPlayheadWarmMs = target
            }
            delay(200)
        }
    }
    var frame by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val scrubMs = if (scrubbing && durationMs > 0L) {
        (scrubValue.coerceIn(0f, 1f) * durationMs).toLong()
    } else {
        -1L
    }
    // Poll index generation while scrubbing cold so cue-key upgrades off the
    // 1s grid as soon as the VTT settles — without waiting for a large drag.
    var indexGen by remember(loader) { mutableLongStateOf(loader.indexGeneration()) }
    LaunchedEffect(scrubbing, loader) {
        if (!scrubPreviewShouldPollIndex(scrubbing, loader.isIndexed())) return@LaunchedEffect
        while (isActive && !loader.isIndexed()) {
            val g = loader.indexGeneration()
            if (g != indexGen) indexGen = g
            delay(32)
        }
        indexGen = loader.indexGeneration()
    }
    // Read indexGen before cueStart so composition depends on the settle bump.
    val cueStart = if (scrubMs >= 0L && indexGen >= 0L) {
        loader.activeCueStartMs(scrubMs)
    } else {
        null
    }
    val scrubKey = if (scrubMs >= 0L) {
        scrubPreviewCueKey(scrubMs, cueStart)
    } else {
        -1L
    }
    // Mid-episode scrub: warm on finger-down, then rewarm when the drag
    // crosses sprite sheets (~20s). spriteGates dedupe overlap with frame().
    var wasScrubbing by remember { mutableStateOf(false) }
    var lastDragWarmMs by remember(loader) { mutableLongStateOf(-1L) }
    val latestScrubValue by rememberUpdatedState(scrubValue)
    LaunchedEffect(scrubbing, loader, durationMs) {
        val start = scrubPreviewWarmOnScrubStartOnly(scrubbing, wasScrubbing)
        val commit = scrubPreviewWarmOnScrubCommitOnly(scrubbing, wasScrubbing)
        wasScrubbing = scrubbing
        // Clear drag cursor before any suspend — commit-warm retries delay,
        // and a nearby re-scrub cancels this effect mid-loop. A stale stamp
        // would block the 48ms drag rewarm for 20s.
        if (scrubPreviewMustClearDragWarmBeforeSuspend(scrubbing)) {
            lastDragWarmMs = -1L
        }
        if (commit && durationMs > 0L) {
            // Retry warmAround — wasScrubbing already flipped so a VTT miss must
            // not drop the edge and leave the 15s gate on the pre-scrub stamp.
            val committed = scrubPreviewScrubCommitWarmMs(latestScrubValue, durationMs)
            if (committed != null) {
                var attempts = 0
                while (isActive && attempts < scrubPreviewCommitWarmRetryBudget()) {
                    attempts++
                    if (scrubPreviewShouldCommitWarm(loader.warmAround(committed))) {
                        lastPlayheadWarmMs = committed
                        break
                    }
                    delay(scrubPreviewCommitWarmRetryMs())
                }
            }
        }
        if (!scrubbing || durationMs <= 0L) {
            return@LaunchedEffect
        }
        if (start) {
            val pos = (latestScrubValue.coerceIn(0f, 1f) * durationMs).toLong()
            if (scrubPreviewShouldCommitWarm(loader.warmAround(pos))) {
                lastDragWarmMs = pos
            }
        }
        while (isActive && latestScrubbing) {
            val pos = (latestScrubValue.coerceIn(0f, 1f) * durationMs).toLong()
            if (scrubPreviewShouldRewarmDrag(lastDragWarmMs, pos)) {
                if (scrubPreviewShouldCommitWarm(loader.warmAround(pos))) {
                    lastDragWarmMs = pos
                }
            }
            delay(48)
        }
    }
    // Key on the cue, not every scrub pixel — long drags stay zero-jank.
    // Decode at the live scrub time so cueAt never lands in the previous plate.
    // Decode misses keep the last plate so the glass preview never blanks mid-scrub.
    // plateKey advances only on a real crop — Crossfade must not stamp a new
    // cue identity under a retained previous bitmap.
    // Retry until plateKey commits: warmAround / VTT settle / sprite backoff
    // often fills the LRU after the first frame() miss — one-shot left glass
    // on shimmer for the rest of the cue.
    var plateKey by remember(loader) { mutableLongStateOf(-1L) }
    val latestScrubMs by rememberUpdatedState(scrubMs)
    LaunchedEffect(scrubbing, scrubKey, durationMs, loader) {
        if (scrubPreviewShouldClear(scrubbing, scrubKey) || durationMs <= 0L) {
            frame = null
            plateKey = -1L
            return@LaunchedEffect
        }
        while (isActive) {
            val decoded = loader.frame(latestScrubMs)
            frame = scrubPreviewRetainFrame(frame, decoded)
            plateKey = scrubPreviewCommittedPlateKey(
                decoded = decoded != null,
                scrubKey = scrubKey,
                previousPlateKey = plateKey,
            )
            if (!scrubPreviewShouldRetryDecode(scrubbing, scrubKey, plateKey)) break
            delay(scrubPreviewDecodeRetryMs())
        }
    }
    Column(modifier) {
        Box {
            GlassScrubber(
                progress = if (durationMs > 0L) (shown / dur).coerceIn(0f, 1f) else 0f,
                buffered = buffered,
                durationMs = durationMs,
                scrubbing = scrubbing,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
                skipTimes = skipTimes,
                thin = thinScrubber,
                vjs = vjsScrubber,
                modifier = Modifier.fillMaxWidth(),
            )
            if (scrubbing && durationMs > 0L) {
                val chapterMs = scrubPreviewCommittedChapterMs(plateKey)
                SeekPreview(
                    fraction = scrubValue,
                    // Clock stays live under the finger; chapter chrome pins
                    // to the committed plate so footer/tint cannot race a miss.
                    timeLabel = formatClockPadded(shown),
                    frame = frame,
                    chapterLabel = scrubChapterLabel(skipTimes, chapterMs),
                    chapterKind = scrubChapterKind(skipTimes, chapterMs),
                    frameKey = plateKey,
                )
            }
        }
        if (showClock) {
            // Plex-style elapsed / −remaining under the scrub map (TV / legacy).
            Spacer(modifier = Modifier.height(8.dp))
            LiveClockText(
                player = player,
                scrubbing = scrubbing,
                scrubValue = scrubValue,
                durationMs = durationMs,
                modifier = Modifier.fillMaxWidth(),
                spread = true,
            )
        }
    }
}

/**
 * The phone next-episode control: one solid white pill sitting over the seek
 * bar at the bottom right, the way streaming sites do it. It replaces the
 * full-screen end banner and the left-hand offer card — the next episode is
 * offered where the controls already are, and nothing covers the picture.
 *
 * [secondsLeft] is set while autoplay counts down, so the pill doubles as the
 * countdown. The small × beside it keeps autoplay cancellable.
 */
internal fun nextEpisodeLabel(
    busy: Boolean,
    secondsLeft: Int?,
    nextEpisode: Int,
    nextTitle: String?,
): String {
    if (busy) return "Loading…"
    val name = nextTitle?.takeIf { it.isNotBlank() }
    val who = when {
        name != null -> name
        nextEpisode > 0 -> "Episode $nextEpisode"
        else -> "Next episode"
    }
    return if (secondsLeft != null) "$who · ${secondsLeft}s" else who
}

@Composable
internal fun NextEpisodePill(
    modifier: Modifier = Modifier,
    secondsLeft: Int? = null,
    nextEpisode: Int = 0,
    nextTitle: String? = null,
    busy: Boolean = false,
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xD10E0E0F))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                .clickable(role = Role.Button, onClick = onDismiss)
                .clearAndSetSemantics { contentDescription = "Dismiss next episode" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "×",
                color = Color(0xFFE8E8E8),
                fontSize = 16.sp,
                fontWeight = FontWeight(600),
                fontFamily = KittySans,
            )
        }
        Box(
            modifier = Modifier
                .height(48.dp)
                .clickable(enabled = !busy, role = Role.Button, onClick = onPlayNow)
                .clearAndSetSemantics { contentDescription = "Play next episode" },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    nextEpisodeLabel(busy, secondsLeft, nextEpisode, nextTitle),
                    color = Color.Black,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight(650),
                    fontFamily = KittySans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 220.dp),
                )
            }
        }
    }
}

@Composable
internal fun NextEpisodePrompt(
    modifier: Modifier = Modifier,
    nextEpisode: Int,
    ended: Boolean,
    secondsLeft: Int,
    player: Player? = null,
    durationMs: Long = 0L,
    busy: Boolean,
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit,
    playNowFocus: FocusRequester? = null,
    /** Next episode's title and still, so the offer names the episode, not just its number. */
    nextTitle: String? = null,
    nextArt: String? = null,
    /** Next episode's length in minutes, when the catalog knows it. */
    nextRuntimeMinutes: Int? = null,
) {
    var remainSec by remember { mutableIntStateOf(secondsLeft) }
    LaunchedEffect(player, ended, durationMs) {
        if (ended) return@LaunchedEffect
        val p = player ?: return@LaunchedEffect
        while (true) {
            val left = ((durationMs - p.currentPosition.coerceAtLeast(0L)) / 1000L).toInt().coerceAtLeast(0)
            if (left != remainSec) remainSec = left
            delay(250)
        }
    }
    val countdown = if (ended) secondsLeft else remainSec
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            // v3 sheet surface: the same glass the Sources panel and the menu use.
            .clip(shape)
            .background(Color(0xD10E0E0F))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .padding(11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            if (nextArt != null) {
                coil.compose.AsyncImage(
                    model = nextArt,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .width(88.dp)
                        .height(50.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(site.anikitty.app.ui.theme.KittyMono.Graphite),
                )
                Spacer(modifier = Modifier.width(11.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "UP NEXT",
                    color = site.anikitty.app.ui.theme.KittyGreen,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight(750),
                    letterSpacing = 1.sp,
                )
                Text(
                    nextTitle?.takeIf { it.isNotBlank() } ?: "Episode $nextEpisode",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight(650),
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
                // Number and length, so the offer says how long the next one is.
                Text(
                    buildString {
                        append("Episode ")
                        append(nextEpisode)
                        nextRuntimeMinutes?.takeIf { it > 0 }?.let { append(" · $it min") }
                    },
                    color = site.anikitty.app.ui.theme.KittyMono.Ash,
                    fontSize = 11.sp,
                    fontWeight = FontWeight(600),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // Animate kind only — ticking seconds live outside AnimatedContent so
        // the cached slot cannot freeze the first countdown snapshot.
        val statusKind = when {
            busy -> "busy"
            ended -> "ended"
            countdown > 0 -> "ending"
            else -> "ready"
        }
        val reducedStatus = prefersReducedMotion()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = statusKind,
                transitionSpec = {
                    site.anikitty.app.ui.theme.KittyTransition.swap(reducedStatus)
                },
                label = "nextEpisodeStatus",
            ) { kind ->
                Text(
                    when (kind) {
                        "busy" -> "Loading next episode…"
                        "ended" -> "Starting automatically in "
                        "ending" -> "Episode ends in "
                        else -> "Episode $nextEpisode is ready"
                    },
                    color = site.anikitty.app.ui.theme.KittyMono.Ash,
                    fontSize = 11.sp,
                    fontWeight = FontWeight(600),
                )
            }
            if (statusKind == "ended" || statusKind == "ending") {
                Text(
                    "${if (ended) secondsLeft else countdown}s",
                    color = site.anikitty.app.ui.theme.KittyMono.Ash,
                    fontSize = 11.sp,
                    fontWeight = FontWeight(600),
                )
            }
        }
        if (countdown > 0) {
            val span = if (ended) AUTOPLAY_COUNTDOWN_SEC else (NEAR_END_THRESHOLD_MS / 1000L).toInt()
            val fraction = (countdown.toFloat() / span.coerceAtLeast(1)).coerceIn(0f, 1f)
            Spacer(modifier = Modifier.height(10.dp))
            site.anikitty.app.ui.components.StageProgressBar(
                fraction = fraction,
                modifier = Modifier.fillMaxWidth(),
                barHeight = 3.dp,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            var playNowFocused by remember { mutableStateOf(false) }
            var dismissFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (playNowFocused) Color.White else PlayerChrome.Accent)
                    .border(
                        if (playNowFocused) 2.dp else 0.dp,
                        Color.White,
                        RoundedCornerShape(12.dp),
                    )
                    .onFocusChanged { playNowFocused = it.isFocused || it.hasFocus }
                    .then(if (playNowFocus != null) Modifier.focusRequester(playNowFocus) else Modifier)
                    .clickable(enabled = !busy, role = Role.Button, onClick = onPlayNow)
                    .clearAndSetSemantics {
                        contentDescription = "Play episode $nextEpisode now"
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    if (ended) "Play now" else "Next episode",
                    color = Color.Black,
                    fontWeight = FontWeight(650),
                    fontSize = 12.5.sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dismissFocused) Color.White else PlayerChrome.Disc)
                    .border(
                        if (dismissFocused) 2.dp else 1.dp,
                        if (dismissFocused) Color.White else PlayerChrome.Accent.copy(alpha = 0.35f),
                        RoundedCornerShape(12.dp),
                    )
                    .onFocusChanged { dismissFocused = it.isFocused }
                    .clickable(enabled = !busy, role = Role.Button, onClick = onDismiss)
                    .clearAndSetSemantics {
                        contentDescription = if (ended) "Cancel autoplay" else "Dismiss up next"
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    if (ended) "Cancel" else "Not now",
                    color = if (dismissFocused) Color.Black else site.anikitty.app.ui.theme.KittyMono.Silver,
                    fontWeight = FontWeight(650),
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}
