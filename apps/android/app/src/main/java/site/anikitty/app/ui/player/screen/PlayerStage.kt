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
 * The phone's split watch page stays portrait; the fullscreen theater follows
 * the phone, so an episode change can never strand it in the previous
 * orientation. TV stays landscape.
 */
internal fun playerRequestedOrientation(television: Boolean, theater: Boolean): Int =
    when {
        television -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        theater -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
        else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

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
