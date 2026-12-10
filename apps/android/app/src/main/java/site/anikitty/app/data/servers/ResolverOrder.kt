// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

/**
 * The resolver the viewer picked stays first. Everyone else marked down by
 * the last provider-health snapshot moves behind the healthy ones, so the
 * race's head start is spent on sources that were answering.
 */
internal fun <T> sinkUnhealthy(
    ordered: List<T>,
    down: Set<String>,
    id: (T) -> String,
    name: (T) -> String,
): List<T> {
    if (ordered.size < 2 || down.isEmpty()) return ordered
    val needles = down.map { it.lowercase() }.toSet()
    val head = ordered.first()
    val (live, dead) = ordered.drop(1).partition { item ->
        val keys = listOf(id(item), name(item)).map { it.lowercase() }
        keys.none { it in needles }
    }
    return listOf(head) + live + dead
}

/**
 * After the preferred head, burn the parallel window on hosts that recently
 * played fast. Unknown hosts stay ahead of known-dead ones ([score] ≤ -1000).
 */
internal fun <T> preferHealthyHosts(
    ordered: List<T>,
    score: (T) -> Int,
): List<T> {
    if (ordered.size < 2) return ordered
    val head = ordered.first()
    val rest = ordered.drop(1).sortedWith(
        compareByDescending<T> { score(it) }.thenBy { ordered.indexOf(it) },
    )
    return listOf(head) + rest
}

/**
 * Rank every playable mirror by [PlaybackHostHealth] score so remembered
 * healthy CDN hosts open first and mid-episode SoftReplace walks peers in
 * Race-dock order. Equal scores keep resolve order.
 */
internal fun rankPlayableByHostHealth(
    sources: List<PlayableSource>,
    scoreOf: (String) -> Int = { PlaybackHostHealth.score(it) },
): List<PlayableSource> {
    if (sources.size < 2) return sources
    return sources
        .withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<PlayableSource>> {
                scoreOf(playableHost(it.value.url))
            }.thenBy { it.index },
        )
        .map { it.value }
}

/**
 * Head start before the next resolvers join the race.
 * A preferred host we already know is down must not hold the episode for 900ms.
 * A warm next-episode lead skips the delay entirely and opens the full window.
 */
internal fun resolveHeadStartMs(
    anyDown: Boolean,
    preferredCold: Boolean,
    warmLead: Boolean = false,
): Long = when {
    warmLead || preferredCold -> 0L
    anyDown -> 350L
    else -> 900L
}

/** Parallel racers. Warm leads open the full pack so the cache fills before credits end. */
internal fun resolveParallel(count: Int, warmLead: Boolean): Int = when {
    warmLead -> count.coerceAtLeast(1)
    else -> 4.coerceAtMost(count.coerceAtLeast(1))
}

/**
 * The pin still leads, but it no longer races alone.
 *
 * A viewer-pinned source that answers fast still wins on its own head start.
 * A slow pin used to hold the episode for its whole timeout before the next
 * source was even tried, so the top few now join in parallel behind it and the
 * first one with a playable stream takes the episode. The losing racers are
 * cancelled by [raceHeadStart]; the ordered list behind the window is the same
 * failover walk as before.
 */
internal fun pinnedRaceParallel(count: Int): Int = 3.coerceAtMost(count.coerceAtLeast(1))

/**
 * Head start the pin keeps before the runners-up join its race. A pin already
 * known to be cold, or a warm next-episode lead, opens the window at once.
 */
internal fun pinnedRaceHeadStartMs(preferredCold: Boolean, warmLead: Boolean): Long = when {
    warmLead || preferredCold -> 0L
    else -> 1_200L
}
