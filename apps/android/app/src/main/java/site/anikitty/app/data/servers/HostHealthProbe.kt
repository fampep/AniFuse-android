// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Re-probe remembered CDN hosts so Race dock / resolve ranking are hot
 * before the user hits Play. Never probes scrape siteUrl — only CDN keys
 * already stamped into [PlaybackHostHealth].
 *
 * Soft miss on failure: a HEAD timeout or HEAD-rejecting edge must not sink
 * a last-good CDN for [PlaybackHostHealth.HOLD_MS].
 */

internal data class HostProbeSample(
    val host: String,
    val ok: Boolean,
    val latencyMs: Long,
)

/** HTTPS origin for a bare CDN host. Null when the key is not a hostname. */
internal fun hostProbeUrl(host: String): String? {
    val key = host.trim().lowercase()
    if (key.isEmpty() || '.' !in key || key.contains('/') || key.contains(' ')) return null
    return "https://$key/"
}

/**
 * Preferred host for the Home / cold-open probe wave. Mapped CDN for the
 * selected provider wins; otherwise the newest affinity seed still bound to
 * that provider; otherwise the newest affinity host. Without a preferred pin
 * the wave can burn its budget on unrelated remembered edges while Race dock
 * LEAD · ms for the selected site stays blank.
 */
internal fun homeProbePreferredHost(
    mappedCdn: String?,
    selectedProviderId: String?,
    seedProviders: Map<String, String>,
    affinityHosts: List<String>,
): String? {
    val mapped = mappedCdn?.trim()?.lowercase().orEmpty()
    if (mapped.isNotEmpty()) return mapped
    val want = selectedProviderId?.trim()?.lowercase().orEmpty()
    if (want.isNotEmpty()) {
        for ((host, provider) in seedProviders) {
            val key = host.trim().lowercase()
            if (key.isEmpty()) continue
            if (provider.trim().lowercase() == want) return key
        }
    }
    return affinityHosts
        .asSequence()
        .map { it.trim().lowercase() }
        .firstOrNull { it.isNotEmpty() }
}

/**
 * Any HTTP answer means the edge is up — 403/404 still count.
 * Connection/DNS failure is the only soft-miss signal.
 */
internal fun hostProbeOutcome(httpCode: Int?, connected: Boolean): Boolean =
    connected && httpCode != null

/** Background probes only refresh on success — never wipe a working mark. */
internal fun shouldStampHostProbe(ok: Boolean): Boolean = ok

internal enum class HostProbeMethod { Head, RangeGet }

/**
 * HEAD answers replace the ledger (live edge truth for ABR soft-cap).
 * Range-GET fallback never blows away a faster resolve/HEAD stamp.
 */
internal fun hostProbeLatencyToStamp(
    previousMs: Long?,
    sampleMs: Long,
    method: HostProbeMethod = HostProbeMethod.RangeGet,
): Long {
    val sample = sampleMs.coerceAtLeast(0L)
    if (previousMs == null || previousMs <= 0L) return sample
    return when (method) {
        HostProbeMethod.Head -> sample
        HostProbeMethod.RangeGet -> minOf(previousMs, sample)
    }
}

internal data class HostProbeHit(
    val code: Int,
    val latencyMs: Long,
    val method: HostProbeMethod,
)

/**
 * Probe budget: preferred CDN always pinned. Freshest healthy marks pin next
 * but never fill the whole wave when on-sheet playlist/seed overflow exists —
 * those siblings (plus excess healthy) rotate through reserved slots so the
 * Quality sheet's 2.4s kick cycle reaches LEAD/ms rows past the first six.
 * Sunk marks must not steal slots — callers pass healthyOnly hosts.
 */
internal data class ProbeWavePlan(
    val hosts: List<String>,
    /** Add to [HostHealthProbe] rotate offset after this wave completes. */
    val rotateAdvance: Int,
)

/**
 * Slots reserved for overflow rotation when playlist/seed siblings exist.
 * Keeps healthy probe stamps from permanently filling all [cap] pins.
 */
internal fun probeWaveOverflowReserve(cap: Int, overflowCount: Int): Int {
    if (cap <= 0 || overflowCount <= 0) return 0
    // At least one rotating slot; at most ~1/3 of the wave (~2 of 6).
    return minOf(overflowCount, maxOf(1, cap / 3))
}

internal fun hostsForProbeWave(
    healthyHostsNewestFirst: List<String>,
    preferredHost: String?,
    playlistHosts: List<String> = emptyList(),
    seedHosts: List<String> = emptyList(),
    limit: Int = HOST_PROBE_LIMIT,
    rotateOffset: Int = 0,
): List<String> = planProbeWave(
    healthyHostsNewestFirst = healthyHostsNewestFirst,
    preferredHost = preferredHost,
    playlistHosts = playlistHosts,
    seedHosts = seedHosts,
    limit = limit,
    rotateOffset = rotateOffset,
).hosts

internal fun planProbeWave(
    healthyHostsNewestFirst: List<String>,
    preferredHost: String?,
    playlistHosts: List<String> = emptyList(),
    seedHosts: List<String> = emptyList(),
    limit: Int = HOST_PROBE_LIMIT,
    rotateOffset: Int = 0,
): ProbeWavePlan {
    val cap = limit.coerceAtLeast(0)
    if (cap == 0) return ProbeWavePlan(emptyList(), 0)
    val preferred = preferredHost?.trim()?.lowercase()
        ?.takeIf { hostProbeUrl(it) != null }
    val playlist = playlistHosts.mapNotNull { raw ->
        raw.trim().lowercase().takeIf { hostProbeUrl(it) != null }
    }
    val seeds = seedHosts.mapNotNull { raw ->
        raw.trim().lowercase().takeIf { hostProbeUrl(it) != null }
    }
    val healthy = healthyHostsNewestFirst.mapNotNull { raw ->
        raw.trim().lowercase().takeIf { it.isNotEmpty() }
    }
    val preferredPinned = buildList {
        if (preferred != null) add(preferred)
    }
    val healthySet = buildSet {
        addAll(preferredPinned)
        for (host in healthy) add(host)
    }
    // Reserve only for on-sheet playlist CDNs that are not already healthy —
    // already-stamped playlist hosts do not need to eject LEAD pins.
    val playlistNeedReserve = buildList {
        for (host in playlist) {
            if (host !in healthySet && host !in this) add(host)
        }
    }
    val playlistOverflow = buildList {
        for (host in playlist) {
            if (host !in preferredPinned && host !in this) add(host)
        }
    }
    val seedOverflow = buildList {
        for (seed in seeds) {
            if (seed !in preferredPinned && seed !in playlistOverflow && seed !in this) {
                add(seed)
            }
        }
    }
    val reserve = probeWaveOverflowReserve(cap, playlistNeedReserve.size)
    val healthyPinBudget = (cap - preferredPinned.size - reserve).coerceAtLeast(0)
    val healthyPinned = ArrayList<String>(healthyPinBudget)
    val healthyOverflow = ArrayList<String>()
    for (host in healthy) {
        if (host in preferredPinned || host in healthyPinned || host in healthyOverflow) continue
        if (healthyPinned.size < healthyPinBudget) {
            healthyPinned.add(host)
        } else {
            healthyOverflow.add(host)
        }
    }
    val pinned = preferredPinned + healthyPinned
    // Rotate playlist siblings + excess healthy only. Affinity seeds fill
    // leftover slots after rotation — never jump ahead of LEAD marks (#67).
    val rotatePool = buildList {
        for (host in playlistOverflow) {
            if (host !in pinned && host !in this) add(host)
        }
        for (host in healthyOverflow) {
            if (host !in pinned && host !in this) add(host)
        }
    }
    if (pinned.size >= cap) {
        return ProbeWavePlan(pinned.take(cap), 0)
    }
    val room = cap - pinned.size
    if (rotatePool.isEmpty() && seedOverflow.isEmpty()) {
        return ProbeWavePlan(pinned, 0)
    }
    if (rotatePool.isEmpty()) {
        val seedFill = seedOverflow.filter { it !in pinned }.take(room)
        return ProbeWavePlan(pinned + seedFill, 0)
    }
    if (rotatePool.size <= room) {
        val leftovers = room - rotatePool.size
        val seedFill = seedOverflow
            .filter { it !in pinned && it !in rotatePool }
            .take(leftovers)
        return ProbeWavePlan(pinned + rotatePool + seedFill, 0)
    }
    val start = Math.floorMod(rotateOffset, rotatePool.size)
    val rotated = buildList(room) {
        for (i in 0 until room) {
            add(rotatePool[(start + i) % rotatePool.size])
        }
    }
    // Full rotate window — no leftover room for seeds this kick.
    return ProbeWavePlan(pinned + rotated, rotateAdvance = room)
}

/** Next rotate cursor after a completed overflow wave. */
internal fun probeWaveNextRotateOffset(current: Int, advance: Int): Int {
    if (advance <= 0) return current
    val next = current + advance
    // Keep the cursor bounded so long binge sessions do not grow forever.
    return if (next < 0) 0 else next % 10_000
}

internal const val HOST_PROBE_LIMIT = 6
internal const val HOST_PROBE_TIMEOUT_MS = 1_200L

/** True when a second refresh should join the in-flight probe wave. */
internal fun shouldReuseProbeFlight(flightActive: Boolean): Boolean = flightActive

/**
 * Empty/stale coalesce: a flight started before a resolve stamp must not
 * poison joiners after [PlaybackHostHealth.ledgerGeneration] advances.
 * Generation only moves when a **new** host is noted — probe RTT refreshes
 * of hosts already in the ledger keep the active flight joinable.
 */
internal fun shouldInvalidateProbeFlight(
    flightActive: Boolean,
    flightGeneration: Long,
    ledgerGeneration: Long,
): Boolean = flightActive && flightGeneration != ledgerGeneration

/**
 * A Race-dock / post-resolve kick with a preferred CDN must not join a
 * background wave that never put that host first (or at all) in the six.
 */
internal fun shouldInvalidateProbeFlightForPreferred(
    flightActive: Boolean,
    flightPreferred: String?,
    requestedPreferred: String?,
): Boolean {
    if (!flightActive) return false
    val want = requestedPreferred?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        ?: return false
    val have = flightPreferred?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    return have != want
}

/**
 * Quality-sheet kick with on-sheet playlist CDNs must not join a wave that
 * never scheduled those hosts — otherwise sibling Sources rows miss the first
 * six-slot probe and stay blank until the 2.4s retry.
 *
 * Only playlist hosts that fit in [scheduledWaveHosts] (the capped six) can
 * invalidate. Overflow siblings that never get a slot must not cancel the
 * wave and restart the same six forever.
 */
internal fun shouldInvalidateProbeFlightForPlaylist(
    flightActive: Boolean,
    flightHosts: Collection<String>,
    requestedPlaylistHosts: Collection<String>,
    scheduledWaveHosts: Collection<String>,
): Boolean {
    if (!flightActive) return false
    val have = flightHosts.mapNotNull { raw ->
        raw.trim().lowercase().takeIf { it.isNotEmpty() && hostProbeUrl(it) != null }
    }.toSet()
    val scheduled = scheduledWaveHosts.mapNotNull { raw ->
        raw.trim().lowercase().takeIf { it.isNotEmpty() && hostProbeUrl(it) != null }
    }.toSet()
    for (raw in requestedPlaylistHosts) {
        val want = raw.trim().lowercase()
        if (want.isEmpty() || hostProbeUrl(want) == null) continue
        // Would not fit the six — joining the active wave is correct.
        if (want !in scheduled) continue
        if (want !in have) return true
    }
    return false
}

internal fun shouldStartProbeFlight(
    flightActive: Boolean,
    flightGeneration: Long,
    ledgerGeneration: Long,
): Boolean = !flightActive ||
    shouldInvalidateProbeFlight(flightActive, flightGeneration, ledgerGeneration)

internal object HostHealthProbe {
    private val refreshGate = Mutex()
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var refreshFlight: Deferred<List<HostProbeSample>>? = null
    @Volatile
    private var refreshFlightGeneration: Long = -1L
    @Volatile
    private var refreshFlightPreferred: String? = null
    @Volatile
    private var refreshFlightHosts: Set<String> = emptySet()
    /** Cursor into overflow playlist/seed pool across Quality-sheet kicks. */
    @Volatile
    private var probeRotateOffset: Int = 0
    @Volatile
    private var refreshFlightRotateAdvance: Int = 0

    /**
     * Home, Extension Store, and cold Play used to stamp three parallel probe
     * waves. Coalesce into one flight so Race dock RTT is not thrashed.
     * A resolve stamp that advances the ledger starts a fresh flight instead
     * of joining an empty/stale wave. A preferred CDN kick also starts fresh
     * when the active wave does not already lead with that host. A Quality
     * sheet playlist kick restarts when on-sheet CDNs are missing from the
     * active six. Completed overflow waves advance [probeRotateOffset] so the
     * next kick probes a different slice of sibling Sources rows.
     */
    suspend fun refreshRemembered(
        limit: Int = HOST_PROBE_LIMIT,
        timeoutMs: Long = HOST_PROBE_TIMEOUT_MS,
        nowMs: Long = System.currentTimeMillis(),
        preferredHost: String? = null,
        playlistHosts: List<String> = emptyList(),
        seedHosts: List<String> = emptyList(),
        /** host → providerId — rebind Race dock LEAD after HOLD expires. */
        seedProviders: Map<String, String> = emptyMap(),
    ): List<HostProbeSample> {
        val preferred = preferredHost?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val playlist = playlistHosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val seeds = seedHosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val providers = seedProviders.mapKeys { it.key.trim().lowercase() }
            .mapValues { it.value.trim().lowercase() }
            .filter { it.key.isNotEmpty() && it.value.isNotEmpty() }
        val work = refreshGate.withLock {
            val active = refreshFlight?.takeIf { it.isActive }
            val ledgerGen = PlaybackHostHealth.ledgerGeneration()
            // Cap + rotate before coalesce so playlist overflow cycles slots.
            val plan = planProbeWave(
                healthyHostsNewestFirst = PlaybackHostHealth.rememberedHosts(
                    nowMs = nowMs,
                    healthyOnly = true,
                ),
                preferredHost = preferred,
                playlistHosts = playlist,
                seedHosts = seeds,
                limit = limit,
                rotateOffset = probeRotateOffset,
            )
            val hosts = plan.hosts
            if (active != null &&
                !shouldInvalidateProbeFlight(true, refreshFlightGeneration, ledgerGen) &&
                !shouldInvalidateProbeFlightForPreferred(
                    true,
                    refreshFlightPreferred,
                    preferred,
                ) &&
                !shouldInvalidateProbeFlightForPlaylist(
                    true,
                    refreshFlightHosts,
                    playlist,
                    hosts,
                )
            ) {
                return@withLock active
            }
            // Drop empty/stale / wrong-preferred / missing-playlist wave.
            active?.cancel()
            refreshScope.async {
                if (hosts.isEmpty()) {
                    emptyList()
                } else {
                    probeHosts(hosts, timeoutMs, nowMs, seedProviders = providers)
                }
            }.also {
                refreshFlight = it
                refreshFlightGeneration = ledgerGen
                refreshFlightPreferred = preferred
                refreshFlightHosts = hosts.toSet()
                refreshFlightRotateAdvance = plan.rotateAdvance
            }
        }
        return try {
            work.await()
        } finally {
            refreshGate.withLock {
                if (refreshFlight === work) {
                    // Advance only for the flight we owned — joined waiters
                    // must not double-step the overflow cursor.
                    probeRotateOffset = probeWaveNextRotateOffset(
                        probeRotateOffset,
                        refreshFlightRotateAdvance,
                    )
                    refreshFlight = null
                    refreshFlightGeneration = -1L
                    refreshFlightPreferred = null
                    refreshFlightHosts = emptySet()
                    refreshFlightRotateAdvance = 0
                }
            }
        }
    }

    /** Fire-and-forget after a resolve stamp so Race dock gets real CDN RTT. */
    fun kickRemembered(
        preferredHost: String? = null,
        playlistHosts: List<String> = emptyList(),
        seedHosts: List<String> = emptyList(),
        seedProviders: Map<String, String> = emptyMap(),
    ) {
        refreshScope.launch {
            runCatching {
                refreshRemembered(
                    preferredHost = preferredHost,
                    playlistHosts = playlistHosts,
                    seedHosts = seedHosts,
                    seedProviders = seedProviders,
                )
            }
        }
    }

    suspend fun probeHosts(
        hosts: List<String>,
        timeoutMs: Long = HOST_PROBE_TIMEOUT_MS,
        nowMs: Long = System.currentTimeMillis(),
        seedProviders: Map<String, String> = emptyMap(),
    ): List<HostProbeSample> = coroutineScope {
        hosts.map { host ->
            async(Dispatchers.IO) {
                probeOne(host, timeoutMs, nowMs, seedProviders = seedProviders)
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun probeOne(
        host: String,
        timeoutMs: Long,
        nowMs: Long,
        seedProviders: Map<String, String> = emptyMap(),
    ): HostProbeSample? {
        val url = hostProbeUrl(host) ?: return null
        val hit = withContext(Dispatchers.IO) {
            runCatching { probeHit(url, timeoutMs) }.getOrNull()
        }
        val ok = hostProbeOutcome(hit?.code, connected = hit != null)
        val sampleMs = hit?.latencyMs ?: 0L
        if (shouldStampHostProbe(ok) && hit != null) {
            val stamped = hostProbeLatencyToStamp(
                previousMs = PlaybackHostHealth.latencyMs(host, nowMs),
                sampleMs = sampleMs,
                method = hit.method,
            )
            PlaybackHostHealth.note(host, ok = true, latencyMs = stamped, nowMs = nowMs)
            // Affinity seeds outlive HOLD — rebind provider → CDN so LEAD · ms
            // reads the fresh stamp instead of a cold/expired providerCdns map.
            val provider = seedProviders[host.trim().lowercase()]
            if (!provider.isNullOrBlank()) {
                PlaybackHostHealth.noteProviderCdn(provider, host, nowMs = nowMs)
            }
        }
        return HostProbeSample(host = host, ok = ok, latencyMs = sampleMs)
    }

    /**
     * Time only the attempt that answers. A HEAD timeout must not inflate
     * the GET sample that follows.
     */
    private fun probeHit(url: String, timeoutMs: Long): HostProbeHit? {
        val client = probeClient(timeoutMs)
        val headStart = android.os.SystemClock.elapsedRealtime()
        val headCode = runCatching {
            client.newCall(Request.Builder().url(url).head().build()).execute().use { it.code }
        }.getOrNull()
        if (headCode != null && headCode != 405 && headCode != 501) {
            val latency = (android.os.SystemClock.elapsedRealtime() - headStart).coerceAtLeast(0L)
            return HostProbeHit(headCode, latency, HostProbeMethod.Head)
        }
        val getStart = android.os.SystemClock.elapsedRealtime()
        val get = Request.Builder()
            .url(url)
            .get()
            .header("Range", "bytes=0-0")
            .build()
        val getCode = client.newCall(get).execute().use { it.code }
        val latency = (android.os.SystemClock.elapsedRealtime() - getStart).coerceAtLeast(0L)
        return HostProbeHit(getCode, latency, HostProbeMethod.RangeGet)
    }

    private fun probeClient(timeoutMs: Long): OkHttpClient =
        PlaybackHttp.client.newBuilder()
            .callTimeout(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            .connectTimeout(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()
}
