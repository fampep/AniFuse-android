// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

/**
 * The 18+ switch.
 *
 * A title rated 16+ or older is hidden while the switch is off and comes back
 * the moment it is turned on. Sources name the rating differently, so the
 * check reads the rating text as well as the adult flag a source sets itself.
 */
fun isMatureRating(contentRating: String?, isAdult: Boolean): Boolean {
    if (isAdult) return true
    val raw = contentRating?.trim()?.lowercase().orEmpty()
    if (raw.isEmpty()) return false
    if (raw.contains("16+") || raw.contains("17+") || raw.contains("18+")) return true
    return raw in MATURE_WORDS
}

private val MATURE_WORDS = setOf(
    "16",
    "18",
    "adult",
    "erotica",
    "hentai",
    "mature",
    "nsfw",
    "porn",
    "pornographic",
    "r18",
    "smut",
)

/** True when this title is rated 16+ or older. */
val MangaSummary.isMature: Boolean
    get() = isMatureRating(contentRating, isAdult)
