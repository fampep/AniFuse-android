// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.ratings

import android.content.Context

/**
 * One to five stars per episode. Kept on this device as the offline copy and,
 * when the user is signed in, mirrored to the account (`/v1/ratings`) so it
 * follows them to another device. No XP is claimed for a rating; the series
 * score on AniList stays the place for a public rating.
 */
object EpisodeRatings {
    private const val PREFS = "anifuse_episode_ratings"
    private const val MAX_KEPT = 2_000

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(context: Context, anilistId: Int, episode: Int): Int =
        prefs(context).getInt(episodeRatingKey(anilistId, episode), 0).coerceIn(0, 5)

    /** Saves [stars] (1–5); 0 clears the rating. */
    fun set(context: Context, anilistId: Int, episode: Int, stars: Int) {
        if (anilistId <= 0 || episode <= 0) return
        val p = prefs(context)
        val key = episodeRatingKey(anilistId, episode)
        val value = clampStars(stars)
        val edit = p.edit()
        if (value == 0) edit.remove(key) else edit.putInt(key, value)
        if (value != 0 && !p.contains(key) && p.all.size >= MAX_KEPT) {
            p.all.keys.firstOrNull()?.let { edit.remove(it) }
        }
        edit.apply()
    }

    /** Every saved rating, for the stats card. Unreadable keys are skipped. */
    fun all(context: Context): List<SavedEpisodeRating> = prefs(context).all.mapNotNull { (key, value) ->
        val stars = (value as? Int)?.coerceIn(1, 5) ?: return@mapNotNull null
        val anilistId = key.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
        val episode = key.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
        if (anilistId <= 0 || episode <= 0) return@mapNotNull null
        SavedEpisodeRating(anilistId, episode, stars)
    }
}

/** One device-saved rating, for reporting. */
data class SavedEpisodeRating(
    val anilistId: Int,
    val episode: Int,
    val stars: Int,
)

internal fun episodeRatingKey(anilistId: Int, episode: Int): String = "$anilistId:$episode"

internal fun clampStars(stars: Int): Int = stars.coerceIn(0, 5)
