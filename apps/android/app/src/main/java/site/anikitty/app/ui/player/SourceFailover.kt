// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * What to do after the current URL fails.
 * [nextIndex] is null when every source has already been tried.
 * [resumeMs] is the playhead the next item must open at.
 */
internal data class SourceFailover(
    val nextIndex: Int?,
    val resumeMs: Long,
)

internal fun sourceFailover(
    index: Int,
    count: Int,
    livePositionMs: Long,
    heldResumeMs: Long,
    historyMs: Long,
    allowHistory: Boolean,
): SourceFailover {
    val live = livePositionMs.coerceAtLeast(0L)
    val held = heldResumeMs.coerceAtLeast(0L)
    val history = historyMs.coerceAtLeast(0L)
    val resume = when {
        live > 2_000L -> live
        held > 2_000L -> held
        allowHistory && history > 2_000L -> history
        else -> maxOf(live, held)
    }
    val next = (index + 1).takeIf { count > 0 && it in 0 until count }
    return SourceFailover(next, resume)
}

/** True when a fresh resolve returned URLs this attempt has not already played. */
internal fun hasNewPlayableUrls(current: Collection<String>, next: Collection<String>): Boolean {
    if (next.isEmpty()) return false
    return next.toSet() != current.toSet()
}

/**
 * Cast and phone share one fail-URL latch: a second NextSource / GiveUp for
 * the same media URL must not re-walk the playlist or paint error while the
 * first recovery is still in flight. Blank stamps never suppress.
 */
internal fun failUrlShouldSuppress(stampedUrl: String?, currentUrl: String?): Boolean {
    val stamped = stampedUrl?.takeIf { it.isNotBlank() } ?: return false
    val current = currentUrl?.takeIf { it.isNotBlank() } ?: return false
    return stamped == current
}

/** True for http(s) Media3 items — excludes offline `file:` / content remaps. */
internal fun playerUrlIsRemoteHttp(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)
}

/**
 * True when Media3 is still failing a remote URL after the playlist moved on.
 * [playlistUrl] must be the **live** playlist row (`latestSources` /
 * `latestSourceIndex`) — a composition snapshot of `source?.url` lags after a
 * walk and would treat a real successor failure as stale forever.
 *
 * Offline remaps never count ([playingOffline] or non-http player URI) so
 * progressive `file:` / HLS-cache signatures are not treated as stale forever.
 *
 * Does not require a fail-URL stamp: the stamp clears as soon as the playlist
 * advances, and suppress-before-stale would also short-circuit while the stamp
 * still matches the dead player URI.
 */
internal fun phoneFailStalePlayerShouldShadowOnly(
    playerUrl: String?,
    playlistUrl: String?,
    playingOffline: Boolean = false,
): Boolean {
    if (playingOffline) return false
    val player = playerUrl?.takeIf { it.isNotBlank() } ?: return false
    val playlist = playlistUrl?.takeIf { it.isNotBlank() } ?: return false
    if (player == playlist) return false
    return playerUrlIsRemoteHttp(player)
}

/** Host of a playable URL, lowercased, without port or userinfo. */
internal fun playbackHost(url: String): String {
    val afterScheme = url.substringAfter("://", url)
    return afterScheme
        .substringBefore("/")
        .substringBefore("?")
        .substringAfter("@")
        .substringBefore(":")
        .lowercase()
}

/**
 * Next source whose host has not already failed this episode.
 * Returns null once every remaining host is in [deadHosts] so the player
 * can force a fresh resolve instead of looping a known-dead CDN.
 */
internal fun nextHealthySource(urls: List<String>, fromIndex: Int, deadHosts: Set<String>): Int? {
    val start = fromIndex + 1
    if (start !in urls.indices) return null
    for (index in start until urls.size) {
        val host = playbackHost(urls[index])
        if (host.isEmpty() || host !in deadHosts) return index
    }
    return null
}

/**
 * What a playback error is allowed to do.
 * A dead CDN moves on. A decoder glitch after the file was already playing does not.
 */
internal enum class SourceRecovery {
    NextSource,
    RetrySame,
    SeekLive,
    GiveUp,
}

internal fun httpStatusOf(error: Throwable?): Int? {
    var current = error
    var guard = 0
    while (current != null && guard < 8) {
        val message = current.message.orEmpty()
        Regex("""(?:Response code|HTTP(?: status)?)[: ]+(\d{3})""").find(message)?.let {
            return it.groupValues[1].toInt()
        }
        current = current.cause
        guard++
    }
    return null
}

internal fun sourceRecovery(errorCode: Int, httpStatus: Int?, playedMs: Long): SourceRecovery {
    if (httpStatus != null) {
        return if (
            httpStatus == 401 || httpStatus == 403 || httpStatus == 404 ||
            httpStatus == 408 || httpStatus == 410 || httpStatus == 416 ||
            httpStatus == 429 || httpStatus in 500..599 || httpStatus in 400..499
        ) {
            SourceRecovery.NextSource
        } else {
            SourceRecovery.GiveUp
        }
    }
    val played = playedMs.coerceAtLeast(0L)
    // Numbers are androidx.media3.common.PlaybackException error codes.
    return when (errorCode) {
        1002 -> SourceRecovery.SeekLive
        2000, 2001, 2002, 2003, 2004, 2005, 2006, 2007 -> SourceRecovery.NextSource
        3001, 3002, 3003, 3004 -> SourceRecovery.NextSource
        // Decoder hiccup after a healthy start — retry once; otherwise flip mirrors fast.
        4003, 4006, 5002, 5003 -> if (played > 6_000L) SourceRecovery.RetrySame else SourceRecovery.NextSource
        4001, 4002, 4004, 4005, 5001, 5004 -> if (played < 3_500L) SourceRecovery.NextSource else SourceRecovery.GiveUp
        else -> if (played < 1_500L) SourceRecovery.NextSource else SourceRecovery.GiveUp
    }
}
