// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Context
import android.content.SharedPreferences

/**
 * Where an episode was left, per show and per episode.
 *
 * Watch history keeps one row per show, so reopening an earlier episode from
 * search or from a list has nothing to resume from. The player keeps its own
 * stamp in the same `anikitty_player` SharedPreferences the rest of the
 * player uses, and falls back to it when the caller has no position.
 */
internal object EpisodeResumeStore {
    private const val PREFS = "anikitty_player"

    /** Below this the viewer had barely started — not a resume point. */
    private const val MIN_RESUME_MS = 2_000L

    /** Inside this much of the end a resume would only replay the credits. */
    private const val END_GUARD_MS = 10_000L

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, 0)

    private fun key(anilistId: Int, episode: Int): String = "resume_${anilistId}_$episode"

    /** Position the episode was last left at, or 0 when there is none. */
    fun read(context: Context, anilistId: Int, episode: Int): Long {
        if (anilistId <= 0 || episode <= 0) return 0L
        return prefs(context).getLong(key(anilistId, episode), 0L).coerceAtLeast(0L)
    }

    /** Remember where the episode is now. */
    fun write(context: Context, anilistId: Int, episode: Int, positionMs: Long) {
        if (anilistId <= 0 || episode <= 0) return
        prefs(context).edit()
            .putLong(key(anilistId, episode), positionMs.coerceAtLeast(0L))
            .apply()
    }

    /** Drop the stamp — the episode finished, so reopening it starts at the top. */
    fun clear(context: Context, anilistId: Int, episode: Int) {
        if (anilistId <= 0 || episode <= 0) return
        prefs(context).edit().remove(key(anilistId, episode)).apply()
    }

    /**
     * Whether [positionMs] is worth remembering: past the opening seconds and
     * short of the ending. An unknown duration only checks the opening.
     */
    fun worthStoring(positionMs: Long, durationMs: Long): Boolean {
        if (positionMs < MIN_RESUME_MS) return false
        if (durationMs > 0L && positionMs >= durationMs - END_GUARD_MS) return false
        return true
    }
}

/** "Resuming at 12:40" — the note shown when an episode opens on a saved spot. */
internal fun resumeNoteLabel(positionMs: Long): String =
    "Resuming at ${formatPlayerClock(positionMs)}"
