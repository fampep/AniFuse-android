// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.filler

import android.content.Context

/**
 * Filler episode index.
 *
 * A small built-in catalogue covers the long-runners people most often ask
 * about; every other show can be tagged by hand from the episode sheet
 * ("Mark as filler" / "Mark as canon"). User tags win over the built-in list,
 * so corrections stick across updates.
 */
object FillerCatalog {
    private const val PREFS = "anikitty_filler"
    private const val KEY_ADDED = "filler"
    private const val KEY_REMOVED = "canon"

    /** AniList media id → filler episodes, from the community filler lists. */
    private val builtIn: Map<Int, Set<Int>> = mapOf(
        // Naruto
        20 to expand("26, 97-106, 136-141, 143-219"),
        // Bleach
        269 to expand(
            "33, 50, 64-108, 115-127, 131-137, 147-149, 168-189, 204-205, " +
                "213-214, 227-265, 287, 298-299, 303-305, 311-341, 355-366",
        ),
        // Naruto: Shippuden
        1735 to expand(
            "57-71, 91-112, 127-128, 144-151, 170-171, 176-196, 223-242, " +
                "257-260, 271, 279-281, 284-295, 303-320, 347-348, 367-376, " +
                "394-413, 416-417, 422-423, 427-450, 480-483",
        ),
    )

    fun fillerSet(context: Context, anilistId: Int): Set<Int> {
        if (anilistId <= 0) return emptySet()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val added = decode(prefs.getString("${KEY_ADDED}_$anilistId", ""))
        val removed = decode(prefs.getString("${KEY_REMOVED}_$anilistId", ""))
        return (builtIn[anilistId].orEmpty() - removed) + added
    }

    fun isFiller(context: Context, anilistId: Int, episode: Int): Boolean =
        episode in fillerSet(context, anilistId)

    /** True when this show has any filler at all, built in or user-tagged. */
    fun hasFiller(context: Context, anilistId: Int): Boolean =
        fillerSet(context, anilistId).isNotEmpty()

    fun setFiller(context: Context, anilistId: Int, episode: Int, filler: Boolean) {
        if (anilistId <= 0 || episode <= 0) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val added = decode(prefs.getString("${KEY_ADDED}_$anilistId", "")).toMutableSet()
        val removed = decode(prefs.getString("${KEY_REMOVED}_$anilistId", "")).toMutableSet()
        if (filler) {
            added += episode
            removed -= episode
        } else {
            removed += episode
            added -= episode
        }
        prefs.edit()
            .putString("${KEY_ADDED}_$anilistId", encode(added))
            .putString("${KEY_REMOVED}_$anilistId", encode(removed))
            .apply()
    }

    private fun decode(raw: String?): Set<Int> =
        raw.orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .toSet()

    private fun encode(episodes: Set<Int>): String =
        episodes.filter { it > 0 }.sorted().joinToString(",")

    internal fun expand(spec: String): Set<Int> = buildSet {
        spec.split(',').forEach { token ->
            val part = token.trim()
            if (part.isEmpty()) return@forEach
            val dash = part.indexOf('-')
            if (dash > 0) {
                val start = part.substring(0, dash).trim().toIntOrNull() ?: return@forEach
                val end = part.substring(dash + 1).trim().toIntOrNull() ?: return@forEach
                for (ep in start..end) add(ep)
            } else {
                part.toIntOrNull()?.let(::add)
            }
        }
    }
}
