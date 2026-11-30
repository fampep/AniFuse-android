// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.cast

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.servers.PlayableSource

/**
 * App-level Cast "now playing" — survives PlayerScreen leave so Home / Detail
 * can show a remote mini-controller while the TV keeps the stream.
 *
 * [CastLifetime] owns the session; this object only mirrors UI + reopen route.
 */
internal object CastNowPlaying {
    var snapshot by mutableStateOf<CastNowPlayingSnapshot?>(null)
        private set

    var resume by mutableStateOf<CastResumeRoute?>(null)
        private set

    /** True while a cast item is active and the player UI is not covering it. */
    fun miniBarVisible(playerOpen: Boolean): Boolean =
        castMiniBarVisible(snapshot != null, playerOpen)

    fun bindResume(route: CastResumeRoute) {
        resume = route
    }

    fun publish(snapshot: CastNowPlayingSnapshot) {
        this.snapshot = snapshot
        val prior = resume
        if (prior != null &&
            prior.anilistId == snapshot.anilistId &&
            prior.episode == snapshot.episode
        ) {
            // Keep anime / sources; refresh episode label fields via snapshot only.
            return
        }
    }

    fun updateTransport(
        playing: Boolean,
        positionMs: Long,
        durationMs: Long,
        muted: Boolean,
        buffering: Boolean = false,
    ) {
        val current = snapshot ?: return
        snapshot = current.copy(
            playing = playing,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            muted = muted,
            buffering = buffering,
        )
    }

    /** Pull live transport from the process-wide helper after the player detaches. */
    fun tickFromHelper(helper: CastSessionHelper) {
        if (!helper.casting && !helper.isLoadInFlight()) {
            clear()
            return
        }
        val item = helper.playingItem ?: helper.loadedItem
        val prior = snapshot
        val playing = runCatching {
            helper.castPlayer.playWhenReady &&
                helper.castPlayer.playbackState != Player.STATE_ENDED &&
                helper.castPlayer.playbackState != Player.STATE_IDLE
        }.getOrDefault(prior?.playing == true)
        val position = helper.receiverPositionMs()
        val duration = helper.receiverDurationMs()
        val muted = helper.heldVolume <= 0.001f
        val buffering = runCatching {
            helper.castPlayer.playbackState == Player.STATE_BUFFERING
        }.getOrDefault(false)
        if (prior != null &&
            (item == null || (prior.anilistId == item.anilistId && prior.episode == item.episode))
        ) {
            updateTransport(playing, position, duration, muted, buffering)
            return
        }
        if (item == null) {
            if (prior != null) updateTransport(playing, position, duration, muted, buffering)
            return
        }
        val route = resume
        publish(
            CastNowPlayingSnapshot(
                anilistId = item.anilistId.takeIf { it > 0 } ?: route?.anilistId ?: 0,
                title = route?.anime?.title?.takeIf { it.isNotBlank() }
                    ?: prior?.title
                    ?: helper.progressTarget?.title
                    ?: "Casting",
                episode = item.episode,
                coverImageUrl = route?.anime?.coverImageUrl ?: prior?.coverImageUrl,
                isMovie = route?.isMovie == true || prior?.isMovie == true,
                playing = playing,
                positionMs = position,
                durationMs = duration,
                muted = muted,
                buffering = buffering,
            ),
        )
    }

    fun clear() {
        snapshot = null
        // Keep [resume] briefly so a reconnect race can reopen; drop when session ends.
        resume = null
        CastAwayBinge.clear()
        CastAwayHandoff.clear()
        CastAwayStandbyKeeper.clear()
    }

    fun clearIfStopped(helper: CastSessionHelper?) {
        if (helper == null || (!helper.casting && !helper.isLoadInFlight())) {
            clear()
        }
    }
}

/** UI fields for the floating cast remote bar. */
internal data class CastNowPlayingSnapshot(
    val anilistId: Int,
    val title: String,
    val episode: Int,
    val coverImageUrl: String?,
    val isMovie: Boolean,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val muted: Boolean,
    val buffering: Boolean = false,
)

/** Enough to reopen [site.anikitty.app.ui.player.PlayerScreen] and join-live the TV. */
internal data class CastResumeRoute(
    val anime: AnimeSummary,
    val episode: Int,
    val sources: List<PlayableSource>,
    val audio: String,
    val isMovie: Boolean,
) {
    val anilistId: Int get() = anime.id
}

/** Mini bar shows only when casting away from the fullscreen theater. */
internal fun castMiniBarVisible(hasSnapshot: Boolean, playerOpen: Boolean): Boolean =
    hasSnapshot && !playerOpen

/** Episode line under the title — movies omit EP. */
internal fun castMiniEpisodeLine(isMovie: Boolean, episode: Int, buffering: Boolean): String {
    val state = if (buffering) "Buffering" else "Casting"
    return if (isMovie) state else "$state · EP $episode"
}

/** Progress fraction for the slim scrub rail. */
internal fun castMiniProgressFraction(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** ±seek target clamped to the known duration. */
internal fun castMiniSeekTarget(
    positionMs: Long,
    durationMs: Long,
    deltaMs: Long,
): Long {
    val raw = (positionMs + deltaMs).coerceAtLeast(0L)
    return if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
}
