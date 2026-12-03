// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Picks the source "Try another server" jumps to: the next entry whose
 * server differs from the current one, else simply the next entry.
 * Returns null when there is nothing else to try.
 */
internal fun nextServerIndex(servers: List<String?>, current: Int): Int? {
    if (servers.size <= 1) return null
    val here = servers.getOrNull(current)?.trim()?.lowercase()
    val order = (1 until servers.size).map { (current + it).mod(servers.size) }
    return order.firstOrNull { servers[it]?.trim()?.lowercase() != here } ?: order.first()
}

/** How many other distinct servers are left to try. */
internal fun otherServerCount(servers: List<String?>, current: Int): Int {
    val here = servers.getOrNull(current)?.trim()?.lowercase()
    return servers.mapNotNull { it?.trim()?.lowercase()?.takeIf { s -> s.isNotEmpty() } }
        .distinct()
        .count { it != here }
}

private val UrlPattern = Regex("""(?i)\b(?:https?|wss?)://\S+""")
private val TokenPattern = Regex("""(?i)\b(token|key|sig|signature|auth|session)=[^&\s]+""")

/** Error text safe to show: stream URLs and tokens never reach the screen. */
internal fun scrubPlayerErrorDetail(message: String?): String =
    message.orEmpty()
        .replace(UrlPattern, "[link]")
        .replace(TokenPattern, "$1=…")
        .trim()
        .take(140)

/** Automatic retries after the existing failover has given up. */
internal const val PLAYER_AUTO_RETRY_MAX = 3
private const val PLAYER_RETRY_BASE_MS = 1_500L
private const val PLAYER_RETRY_CAP_MS = 12_000L

/**
 * Capped exponential backoff with jitter for the [attempt]th (1-based)
 * automatic retry: 1.5s, 3s, 6s … capped at 12s, each plus up to 30%
 * random jitter so many clients don't hammer a recovering CDN together.
 * This only runs once CDN/source failover is exhausted, so it never
 * delays a failover hop.
 */
internal fun playerRetryDelayMs(
    attempt: Int,
    random: kotlin.random.Random = kotlin.random.Random.Default,
): Long {
    val step = attempt.coerceIn(1, 16) - 1
    val base = (PLAYER_RETRY_BASE_MS shl step).coerceAtMost(PLAYER_RETRY_CAP_MS)
    val jitter = (base * 0.3 * random.nextDouble()).toLong()
    return base + jitter
}

/**
 * Fullscreen subtitle per spec: "EP n · episode title". The season prefix
 * ("S1 · …") is added only when a real season number is known; AniList
 * entries are per-season, so it is never guessed. Generic "Episode n"
 * titles are dropped as noise.
 */
internal fun playerEpisodeLine(episode: Int, episodeTitle: String?, season: Int? = null): String {
    val title = episodeTitle?.trim()
        ?.takeUnless { it.isEmpty() || Regex("""(?i)^(episode|ep\.?)\s*\d+$""").matches(it) }
    return listOfNotNull(season?.let { "S$it" }, "EP $episode", title).joinToString(" · ")
}
