// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * Last-good provider + CDN host for a specific episode.
 * The next open of that episode burns the race head-start on a mirror that
 * already played, instead of cold-probing every site again.
 */
class EpisodeHostAffinity(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val memory = ConcurrentHashMap<String, Hit>()

    data class Hit(
        val providerId: String,
        val host: String,
        val atMs: Long,
    )

    fun recall(anilistId: Int, episode: Int, audio: String, nowMs: Long = System.currentTimeMillis()): Hit? {
        if (anilistId <= 0 || episode <= 0) return null
        val key = key(anilistId, episode, audio)
        memory[key]?.let { hit ->
            if (nowMs - hit.atMs <= TTL_MS) return hit
            memory.remove(key)
        }
        val provider = prefs.getString("$key.provider", null)?.takeIf { it.isNotBlank() } ?: return null
        val host = prefs.getString("$key.host", null)?.takeIf { it.isNotBlank() } ?: return null
        val at = prefs.getLong("$key.at", 0L)
        if (at <= 0L || nowMs - at > TTL_MS) {
            prefs.edit().remove("$key.provider").remove("$key.host").remove("$key.at").apply()
            return null
        }
        return Hit(providerId = provider, host = host, atMs = at).also { memory[key] = it }
    }

    fun remember(
        anilistId: Int,
        episode: Int,
        audio: String,
        providerId: String,
        host: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (anilistId <= 0 || episode <= 0) return
        val provider = providerId.trim().lowercase()
        val cdn = host.trim().lowercase()
        if (provider.isEmpty() || cdn.isEmpty()) return
        val key = key(anilistId, episode, audio)
        val hit = Hit(providerId = provider, host = cdn, atMs = nowMs)
        memory[key] = hit
        prefs.edit()
            .putString("$key.provider", provider)
            .putString("$key.host", cdn)
            .putLong("$key.at", nowMs)
            .apply()
    }

    /**
     * Newest affinity hits still inside [TTL_MS] — host + provider so a seed
     * probe can rebind [PlaybackHostHealth.noteProviderCdn] after HOLD expires.
     */
    fun recentSeeds(limit: Int = 6, nowMs: Long = System.currentTimeMillis()): List<Hit> {
        val hits = ArrayList<Hit>()
        for ((_, hit) in memory) {
            if (nowMs - hit.atMs <= TTL_MS && hit.host.isNotBlank()) hits += hit
        }
        for ((rawKey, value) in prefs.all) {
            if (!rawKey.endsWith(".host") || value !is String) continue
            val base = rawKey.removeSuffix(".host")
            val at = prefs.getLong("$base.at", 0L)
            if (at <= 0L || nowMs - at > TTL_MS) continue
            val host = value.trim().lowercase()
            if (host.isEmpty()) continue
            if (hits.any { it.host == host }) continue
            val provider = prefs.getString("$base.provider", "") ?: ""
            hits += Hit(providerId = provider, host = host, atMs = at)
        }
        return affinityRecentSeeds(hits, limit)
    }

    /** Hostnames only — probe-wave budget. Prefer [recentSeeds] for rebinding. */
    fun recentHosts(limit: Int = 6, nowMs: Long = System.currentTimeMillis()): List<String> =
        recentSeeds(limit = limit, nowMs = nowMs).map { it.host }

    companion object {
        private const val PREFS = "anikitty_episode_affinity"
        /** Affinity stays hot across a binge night, then expires. */
        internal const val TTL_MS = 18L * 60L * 60L * 1000L

        internal fun key(anilistId: Int, episode: Int, audio: String): String {
            val mode = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
            return "$anilistId:$episode:$mode"
        }
    }
}

/**
 * Keep the preferred head. Pull the affinity provider to second place so the
 * parallel window opens on a mirror that already played this episode.
 */
internal fun <T> boostAffinityProvider(
    ordered: List<T>,
    affinityProviderId: String?,
    id: (T) -> String,
): List<T> {
    val want = affinityProviderId?.trim()?.lowercase().orEmpty()
    if (want.isEmpty() || ordered.size < 2) return ordered
    val head = ordered.first()
    if (id(head).trim().lowercase() == want) return ordered
    val match = ordered.firstOrNull { id(it).trim().lowercase() == want } ?: return ordered
    return listOf(head) + match + ordered.drop(1).filterNot { id(it).trim().lowercase() == want }
}

/** Newest-first unique CDN hosts from affinity hits (TTL already filtered). */
internal fun affinityRecentHosts(
    hits: List<EpisodeHostAffinity.Hit>,
    limit: Int,
): List<String> = affinityRecentSeeds(hits, limit).map { it.host }

/**
 * Newest-first unique host hits — keeps [providerId] so Race-dock seed probes
 * can rebind provider → CDN after PlaybackHostHealth HOLD expires.
 */
internal fun affinityRecentSeeds(
    hits: List<EpisodeHostAffinity.Hit>,
    limit: Int,
): List<EpisodeHostAffinity.Hit> {
    if (limit <= 0 || hits.isEmpty()) return emptyList()
    return hits
        .sortedByDescending { it.atMs }
        .map { hit ->
            hit.copy(
                providerId = hit.providerId.trim().lowercase(),
                host = hit.host.trim().lowercase(),
            )
        }
        .filter { it.host.isNotEmpty() }
        .distinctBy { it.host }
        .take(limit)
}

/** host → providerId for successful seed probes to rebind Race dock LEAD. */
internal fun affinitySeedProviderMap(
    seeds: List<EpisodeHostAffinity.Hit>,
): Map<String, String> {
    if (seeds.isEmpty()) return emptyMap()
    return buildMap {
        for (seed in seeds) {
            val host = seed.host.trim().lowercase()
            val provider = seed.providerId.trim().lowercase()
            if (host.isEmpty() || provider.isEmpty()) continue
            // Newest-first seeds win — do not overwrite.
            if (host !in this) put(host, provider)
        }
    }
}

/**
 * Newest affinity CDN still mapped to [providerId]. Used when
 * [PlaybackHostHealth.providerCdnHost] is cold so Race dock kicks still
 * prefer that provider's last-good host.
 */
internal fun affinityPreferredHostForProvider(
    seeds: List<EpisodeHostAffinity.Hit>,
    providerId: String,
): String? {
    val want = providerId.trim().lowercase()
    if (want.isEmpty() || seeds.isEmpty()) return null
    return seeds
        .asSequence()
        .filter { it.providerId.trim().lowercase() == want }
        .filter { it.host.isNotBlank() }
        .sortedByDescending { it.atMs }
        .firstOrNull()
        ?.host
        ?.trim()
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() }
}

/**
 * Race dock kick preferred host: live CDN map wins; affinity is the cold
 * fallback so a tap still invalidates a generic background probe wave.
 */
internal fun raceDockPreferredHost(
    mappedCdn: String?,
    affinityHost: String?,
): String? {
    val mapped = mappedCdn?.trim()?.lowercase().orEmpty()
    if (mapped.isNotEmpty()) return mapped
    val affinity = affinityHost?.trim()?.lowercase().orEmpty()
    return affinity.takeIf { it.isNotEmpty() }
}
