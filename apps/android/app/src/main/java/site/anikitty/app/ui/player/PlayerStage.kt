// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.pm.ActivityInfo

/**
 * Television always opens immersive AniFuse chrome.
 * Phone opens the portrait watch page (video + episodes/comments) unless
 * [savedTheater] is true after the user expands fullscreen.
 */
internal fun playerOpensInTheater(television: Boolean, savedTheater: Boolean): Boolean =
    if (television) true else savedTheater

/**
 * Fullscreen chrome locks landscape. The split watch page stays portrait so
 * the episode rail and comments can sit under the 16:9 stage.
 */
internal fun playerRequestedOrientation(television: Boolean, theater: Boolean): Int =
    when {
        television || theater -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

/**
 * Back from TV chrome closes the player. On phone, leaving fullscreen returns
 * to the split watch page instead of exiting playback.
 */
internal fun leavingTheaterClosesPlayer(television: Boolean): Boolean = television
