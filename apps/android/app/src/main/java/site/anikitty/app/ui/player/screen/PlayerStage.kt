// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.pm.ActivityInfo

/**
 * Television always opens immersive AniFuse chrome. Phone opens the portrait
 * watch page (video + episodes/comments) unless [savedTheater] is true after
 * the user expands fullscreen.
 */
internal fun playerOpensInTheater(television: Boolean, savedTheater: Boolean): Boolean =
    if (television) true else savedTheater

/**
 * On the phone both the watch page and the fullscreen theater follow the
 * phone: held sideways, the watch page splits into video on the left and the
 * page on the right. MainActivity handles orientation config changes itself,
 * so rotating never recreates the player. TV stays landscape.
 */
@Suppress("UNUSED_PARAMETER")
internal fun playerRequestedOrientation(television: Boolean, theater: Boolean): Int =
    if (television) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR

/** The phone watch page (not fullscreen) uses the side-by-side split when the window is wider than tall. */
internal fun watchPageSplit(widthDp: Int, heightDp: Int): Boolean = widthDp > heightDp && widthDp >= 560

/**
 * Width of the video column in the split: about 55% of the window, capped so
 * the 16:9 video, the compact dock and a two-line title still fit the height.
 */
internal fun watchSplitVideoWidthDp(widthDp: Int, heightDp: Int): Int {
    val byWidth = (widthDp * 0.55f).toInt()
    val byHeight = ((heightDp - WATCH_SPLIT_RESERVED_DP).coerceAtLeast(120) * 16f / 9f).toInt()
    return minOf(byWidth, byHeight).coerceAtLeast(240)
}

/** Height kept under the split's video for the compact dock and the title lines. */
internal const val WATCH_SPLIT_RESERVED_DP = 150

/**
 * The phone's split watch page (16:9 stage, flat dock, episodes, comments).
 * Cast state is deliberately not an input: starting a Chromecast session must
 * keep the user in whatever mode they were in. Only the Fullscreen button
 * opens theater. Gating this on cast used to blank the page into a black
 * full-screen stage the moment the TV took the stream.
 */
@Suppress("UNUSED_PARAMETER")
internal fun phoneWatchPageVisible(
    television: Boolean,
    theater: Boolean,
    inPip: Boolean,
    casting: Boolean,
): Boolean = !television && !theater && !inPip

/**
 * Back from TV chrome closes the player. On phone, leaving fullscreen returns
 * to the split watch page instead of exiting playback.
 */
internal fun leavingTheaterClosesPlayer(television: Boolean): Boolean = television
