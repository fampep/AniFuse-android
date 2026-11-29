// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

/**
 * Infers Sub vs Dub episode counts from a single `/v1/latest` row when the
 * resolver only exposes one `episode` field (common across hosts).
 *
 * Preference order:
 * 1. Explicit `latestSub` / `latestDub` (or `sub` / `dub`) on the wire
 * 2. Explicit `audio` tag (`sub` / `dub` / synonyms)
 * 3. URL / title patterns (`/dub/`, `-dub`, "(Dub)", …)
 * 4. Default → treat the episode as Sub (most hosts only list Japanese audio)
 */
object LatestAudioInference {
    private val DUB_AUDIO = setOf("dub", "english", "eng", "en", "english-dub", "eng-dub")
    private val SUB_AUDIO = setOf("sub", "subs", "japanese", "ja", "jp", "jpn", "raw")

    private val DUB_PATH = Regex(
        """(?i)(?:^|/)(?:dub|dubs|english-dub|eng-dub)(?:/|$)|[-_]dub(?:/|$|-)|/watch/[^"'?\s]*-dub(?:/|$)|[?&]audio=dub\b""",
    )
    private val DUB_TITLE = Regex(
        """(?i)(?:\(|\[|\b)(?:dub|english\s*dub|eng\s*dub|english\s*audio)(?:\)|\]|\b)""",
    )

    /** `(subEpisode?, dubEpisode?)` — null means "unknown / not reported". */
    fun counts(item: AnifuseLatestItem): Pair<Int?, Int?> {
        val explicitSub = positive(item.latestSub)
        val explicitDub = positive(item.latestDub)
        if (explicitSub != null || explicitDub != null) {
            return explicitSub to explicitDub
        }
        val ep = positive(item.episode)
        val audio = item.audio?.trim()?.lowercase().orEmpty()
        when {
            audio in DUB_AUDIO || audio.contains("dub") -> return null to ep
            audio in SUB_AUDIO || audio.contains("sub") -> return ep to null
        }
        if (looksLikeDub(item.siteUrl, item.title)) {
            return null to ep
        }
        return ep to null
    }

    fun looksLikeDub(siteUrl: String?, title: String?): Boolean {
        val url = siteUrl.orEmpty()
        val name = title.orEmpty()
        if (url.isBlank() && name.isBlank()) return false
        return DUB_PATH.containsMatchIn(url) || DUB_TITLE.containsMatchIn(name)
    }

    private fun positive(n: Int?): Int? = n?.takeIf { it > 0 }
}
