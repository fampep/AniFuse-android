// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.content.SharedPreferences

/**
 * Per-show track choices.
 *
 * The player already picks a caption track, an in-file audio track and a
 * quality rung. These helpers keep that choice per AniList id in the same
 * `anikitty_player` SharedPreferences the rest of the player uses, so the next
 * time that show plays it opens on the same tracks instead of Auto.
 *
 * Only explicit picks are written. A rematch that fell back to Auto because
 * this episode simply has no such track must never erase what the viewer
 * chose, so nothing here is written from the track-change path.
 */
internal object ShowTrackPrefs {
    private const val PREFS = "anikitty_player"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, 0)

    private fun key(kind: String, anilistId: Int): String = "show_${kind}_$anilistId"

    private fun readString(context: Context, kind: String, anilistId: Int): String? {
        if (anilistId <= 0) return null
        return prefs(context).getString(key(kind, anilistId), null)?.takeIf { it.isNotBlank() }
    }

    private fun write(context: Context, kind: String, anilistId: Int, value: String) {
        if (anilistId <= 0) return
        prefs(context).edit().putString(key(kind, anilistId), value).apply()
    }

    /** Remembered caption id, or null when this show has no saved choice. */
    fun textId(context: Context, anilistId: Int): String? =
        readString(context, "text_id", anilistId)

    /** Remembered in-file audio track id, or null when this show has none. */
    fun audioId(context: Context, anilistId: Int): String? =
        readString(context, "audio_id", anilistId)

    /** Remembered quality chip id (`auto`, `1080p`, …), or null when none. */
    fun videoId(context: Context, anilistId: Int): String? =
        readString(context, "video_id", anilistId)

    /** Remembered playback speed for this show, or null when none was picked. */
    fun speed(context: Context, anilistId: Int): Float? =
        readString(context, "speed", anilistId)?.toFloatOrNull()?.takeIf { it > 0f }

    /**
     * Remembered subtitle timing shift for this show, in milliseconds. Positive
     * shows a line later, negative shows it earlier. Zero means "on time" and is
     * also what a show with no saved shift reads.
     */
    fun subShiftMs(context: Context, anilistId: Int): Int {
        if (anilistId <= 0) return 0
        val raw = prefs(context).getInt(key("sub_shift_ms", anilistId), 0)
        return raw.coerceIn(-SUB_SHIFT_LIMIT_MS, SUB_SHIFT_LIMIT_MS)
    }

    /** Captions on/off for this show. Null means "no saved choice yet". */
    fun subsEnabled(context: Context, anilistId: Int): Boolean? {
        if (anilistId <= 0) return null
        val store = prefs(context)
        val key = key("subs_on", anilistId)
        return if (store.contains(key)) store.getBoolean(key, true) else null
    }

    /** Save an explicit caption chip tap. */
    fun rememberText(context: Context, anilistId: Int, id: String, enabled: Boolean) {
        if (anilistId <= 0 || id.isBlank()) return
        prefs(context).edit()
            .putString(key("text_id", anilistId), id)
            .putBoolean(key("subs_on", anilistId), enabled)
            .apply()
    }

    /** Save an explicit audio track chip tap. */
    fun rememberAudio(context: Context, anilistId: Int, id: String) {
        if (id.isBlank()) return
        write(context, "audio_id", anilistId, id)
    }

    /** Save an explicit quality chip tap. */
    fun rememberVideo(context: Context, anilistId: Int, id: String) {
        if (id.isBlank()) return
        write(context, "video_id", anilistId, id)
    }

    /** Save an explicit speed pick (speed sheet, ± step, reset to 1×). */
    fun rememberSpeed(context: Context, anilistId: Int, speed: Float) {
        if (!speed.isFinite() || speed <= 0f) return
        write(context, "speed", anilistId, speed.toString())
    }

    /** Save an explicit subtitle timing shift (the ± steps or reset to on time). */
    fun rememberSubShift(context: Context, anilistId: Int, shiftMs: Int) {
        if (anilistId <= 0) return
        prefs(context).edit()
            .putInt(key("sub_shift_ms", anilistId), shiftMs.coerceIn(-SUB_SHIFT_LIMIT_MS, SUB_SHIFT_LIMIT_MS))
            .apply()
    }
}

/** How far a caption line may be moved from its own timing, either way. */
internal const val SUB_SHIFT_LIMIT_MS = 5_000

/** One tap of the subtitle timing control — a fraction of a second. */
internal const val SUB_SHIFT_STEP_MS = 100
