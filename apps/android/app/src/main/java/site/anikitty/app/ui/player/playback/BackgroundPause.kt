// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player.playback

/**
 * When the app leaves the screen (ON_STOP), local playback should pause,
 * unless the video is already in picture-in-picture or playing on a Cast
 * receiver — those must keep going.
 */
internal fun shouldPauseWhenAppBackgrounded(
    inPictureInPicture: Boolean,
    casting: Boolean,
): Boolean = !inPictureInPicture && !casting
