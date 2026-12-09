@file:OptIn(androidx.media3.common.util.UnstableApi::class)

// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.SharedPreferences
import androidx.media3.common.Effect

/**
 * Real-time video upscaling for the player.
 *
 * Media3 1.5 exposes [androidx.media3.exoplayer.ExoPlayer.setVideoEffects] and
 * `media3-effect` supplies the GL pipeline that runs it. This object is the
 * seam: the player asks it for the effect chain, and everything about how that
 * chain is built lives here, so the player never changes again.
 *
 * Step 1 is plumbing only. The chain is empty, so playback is exactly what it
 * was before — no GL pass runs, nothing can go green. The Anime4K-Ultra port
 * lands here next: one [Effect] per shader pass, chained in order, gated on
 * source height and GPU class, with an automatic fallback to no effects.
 */
object PlayerUpscale {
    /** Player preference; off until the first pass ships. */
    const val KEY_ENABLED = "upscale_enabled"

    fun enabled(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    /**
     * The effect chain for this session. Empty while upscaling is off, and
     * empty while it is on but no pass has been ported yet.
     */
    fun effects(prefs: SharedPreferences): List<Effect> {
        if (!enabled(prefs)) return emptyList()
        // TODO(upscale): return the Anime4K-Ultra pass chain here. Each pass is
        // its own Effect so Media3 chains them in order; gate on video height
        // and fall back to emptyList() on anything that cannot keep up.
        return emptyList()
    }
}
