// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CancellationException
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * How many different hosts to probe before giving up on a live shadow.
 * The primary is already playing; this stays a short background check.
 */
internal const val SHADOW_PROBE_LIMIT = 3

/**
 * Episode / binge affinity must beat a cold global health score so shadow
 * probes do not waste the three-slot budget on a dead sibling before the CDN
 * that already played this episode.
 */
internal const val SHADOW_AFFINITY_RANK_BOOST = 2_500

/**
 * CDNs to prefer while ranking shadow mirrors — this episode's last-good host
 * first, then newest binge seeds. The playing host is always skipped.
 */
internal fun shadowAffinityHosts(
    episodeHost: String?,
    bingeHosts: List<String>,
    playingHost: String,
): List<String> {
    val playing = playingHost.trim().lowercase()
    val out = LinkedHashSet<String>()
    episodeHost
        ?.trim()
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() && it != playing }
        ?.let { out += it }
    for (raw in bingeHosts) {
        val host = raw.trim().lowercase()
        if (host.isNotEmpty() && host != playing) out += host
    }
    return out.toList()
}

/** Affinity list position maps to a decaying boost on top of [healthScore]. */
internal fun shadowAffinityBoost(host: String, affinityHosts: List<String>): Int {
    val key = host.trim().lowercase()
    val idx = affinityHosts.indexOf(key)
    if (idx < 0) return 0
    val step = 200
    return (SHADOW_AFFINITY_RANK_BOOST - idx * step).coerceAtLeast(step)
}

/**
 * Final shadow rank for one host. A sunk health score (negative) stays sunk —
 * [SHADOW_AFFINITY_RANK_BOOST] must never resurrect a mid-roll-dead CDN above
 * a healthy mirror (max health is +1_000).
 */
internal fun shadowRankScore(host: String, affinityHosts: List<String>, health: Int): Int {
    if (health < 0) return health
    return health + shadowAffinityBoost(host, affinityHosts)
}

/**
 * Runner-up sources on a host other than the one already playing.
 * A recent success outranks an unknown CDN. A recent failure sinks to the bottom
 * and is then dropped by [deadHosts].
 */
internal fun rankShadowCandidates(
    sources: List<PlayableSource>,
    playingHost: String,
    deadHosts: Set<String> = emptySet(),
    affinityHosts: List<String> = emptyList(),
    score: (String) -> Int = { 0 },
): List<PlayableSource> {
    val playing = playingHost.trim().lowercase()
    val dead = deadHosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    val affinity = affinityHosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    return sources
        .mapNotNull { source ->
            val host = playableHost(source.url)
            if (host.isEmpty() || host == playing || host in dead) null else host to source
        }
        .sortedByDescending { (host, _) ->
            shadowRankScore(host, affinity, score(host))
        }
        .map { it.second }
}

/**
 * Probe a different host and prefetch it while the primary plays.
 * A sibling URL in [known] is enough. A full provider race runs only when every
 * known URL shares the host that is already on screen.
 */
internal suspend fun armLiveShadow(
    known: List<PlayableSource>,
    playingHost: String,
    deadHosts: Set<String> = emptySet(),
    affinityHosts: List<String> = emptyList(),
    resolve: suspend () -> List<PlayableSource>,
    probe: suspend (PlayableSource) -> Boolean = { PlayableWarmProbe.alive(it) },
    prefetch: suspend (PlayableSource) -> Boolean = { StreamWarmPrefetch.touch(it) },
    score: (String) -> Int = { PlaybackHostHealth.score(it) },
    nowMs: () -> Long = { System.currentTimeMillis() },
): List<PlayableSource> {
    val local = probeFirstAlive(
        sources = known,
        playingHost = playingHost,
        deadHosts = deadHosts,
        affinityHosts = affinityHosts,
        probe = probe,
        prefetch = prefetch,
        score = score,
        nowMs = nowMs,
    )
    if (local.isNotEmpty()) return local
    val fresh = try {
        resolve()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emptyList()
    }
    if (fresh.isEmpty()) return emptyList()
    return probeFirstAlive(
        sources = fresh,
        playingHost = playingHost,
        deadHosts = deadHosts,
        affinityHosts = affinityHosts,
        probe = probe,
        prefetch = prefetch,
        score = score,
        nowMs = nowMs,
    )
}

private suspend fun probeFirstAlive(
    sources: List<PlayableSource>,
    playingHost: String,
    deadHosts: Set<String>,
    affinityHosts: List<String>,
    probe: suspend (PlayableSource) -> Boolean,
    prefetch: suspend (PlayableSource) -> Boolean,
    score: (String) -> Int,
    nowMs: () -> Long,
): List<PlayableSource> {
    val ranked = rankShadowCandidates(
        sources = sources,
        playingHost = playingHost,
        deadHosts = deadHosts,
        affinityHosts = affinityHosts,
        score = score,
    )
    for (candidate in ranked.take(SHADOW_PROBE_LIMIT)) {
        val host = playableHost(candidate.url)
        val started = nowMs()
        val alive = try {
            probe(candidate)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        val latency = (nowMs() - started).coerceAtLeast(0L)
        if (host.isNotEmpty()) PlaybackHostHealth.note(host, ok = alive, latencyMs = latency, nowMs = nowMs())
        if (!alive) continue
        runCatchingCancellable { prefetch(candidate) }
        val rest = ranked.filter { it.url != candidate.url }
        return listOf(candidate) + rest
    }
    return emptyList()
}
