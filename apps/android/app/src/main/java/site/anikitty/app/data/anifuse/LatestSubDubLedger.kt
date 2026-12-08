// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.data.anilist.AiringSlot
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.servers.AnikotoLatestItem
import site.anikitty.app.data.servers.ProviderLatestMapper
import site.anikitty.app.data.net.runCatchingCancellable

/**
 * Parallel Sub/Dub episode ledger for Home.
 *
 * Fans out `/v1/latest?provider=…` across every known resolver **and** the
 * Anikoto site scrape (true `latestSub` / `latestDub`) concurrently, then
 * keeps the **max** Sub and Dub per AniList id so Seasonal pills and Latest
 * rails show the true hosted counts — wall-clock of the slowest provider,
 * not a sequential crawl.
 */
object LatestSubDubLedger {
    private var cachedAtMs = 0L
    private var cached: Snapshot? = null
    private const val CACHE_MS = 5 * 60 * 1000L

    /** A provider that has not answered by now is dropped from this pass. */
    private const val SLOW_FEED_MS = 6_000L
    private const val LOOKUP_PARALLELISM = 8

    data class Snapshot(
        val subSlots: List<AiringSlot>,
        val dubSlots: List<AiringSlot>,
        val subById: Map<Int, Int>,
        val dubById: Map<Int, Int>,
        /** Number of distinct provider feeds that reported this AniList id. */
        val sourcesById: Map<Int, Int> = emptyMap(),
        /** Every resolver feed failed this pass; rows below come from the schedule fallback. */
        val providersDown: Boolean = false,
    ) {
        val isEmpty: Boolean get() = subSlots.isEmpty() && dubSlots.isEmpty() &&
            subById.isEmpty() && dubById.isEmpty()
    }

    /**
     * @param perProviderLimit rows pulled from each provider (and Anikoto).
     * @param railLimit max cards kept on the Home Latest Sub / Dub rails
     *   (maps stay complete for Seasonal pills).
     */
    suspend fun collect(
        api: AnifuseApi,
        aniList: AniListClient,
        anikotoLatest: suspend () -> List<AnikotoLatestItem>,
        known: Map<Int, AnimeSummary> = emptyMap(),
        perProviderLimit: Int = 48,
        railLimit: Int = 48,
    ): Snapshot = withContext(Dispatchers.IO) {
        coroutineScope {
            val providersJob = async {
                runCatchingCancellable { withTimeoutOrNull(SLOW_FEED_MS) { api.providers() } }.getOrNull()
            }
            val anikotoJob = async {
                runCatchingCancellable { withTimeoutOrNull(SLOW_FEED_MS) { anikotoLatest() } }.getOrNull().orEmpty()
            }
            val scheduleJob = async {
                if (!AnimeScheduleDub.available) emptyList<ScheduledEpisode>()
                else runCatchingCancellable {
                    withTimeoutOrNull(SLOW_FEED_MS) {
                        val sub = async { AnimeScheduleDub.released(dub = false) }
                        val dub = async { AnimeScheduleDub.released(dub = true) }
                        sub.await() + dub.await()
                    }
                }.getOrNull().orEmpty()
            }
            val reachableProviders = providersJob.await()
            val providerIds = reachableProviders.orEmpty()
                .map { it.id.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .ifEmpty { FALLBACK_PROVIDER_IDS }

            val perProvider = providerIds.map { id ->
                async {
                    runCatchingCancellable {
                        withTimeoutOrNull(SLOW_FEED_MS) { api.latest(provider = id, limit = perProviderLimit) }
                    }
                }
            }
            val providerResults = perProvider.awaitAll()
            val apiItems = providerResults.mapNotNull { it.getOrNull() }.flatten()
                .ifEmpty {
                    // Soft fallback when every per-provider feed is empty/null.
                    runCatchingCancellable { api.latest(limit = perProviderLimit) }
                        .getOrDefault(emptyList())
                }
            // The provider registry is unreachable and no feed answered: say so on Home
            // instead of quietly showing only the schedule fallback.
            val providersDown = reachableProviders == null &&
                providerResults.isNotEmpty() &&
                providerResults.all { it.getOrNull().isNullOrEmpty() }
            val anikotoItems = anikotoJob.await()

            val hints = buildList {
                for (item in apiItems) {
                    if (item.title.isBlank()) continue
                    val (sub, dub) = LatestAudioInference.counts(item)
                    add(
                        Hint(
                            title = item.title,
                            anilistId = item.anilistId?.takeIf { it > 0 },
                            sub = sub,
                            dub = dub,
                            imageUrl = item.imageUrl,
                            provider = item.provider,
                        ),
                    )
                }
                for (item in anikotoItems) {
                    if (item.title.isBlank()) continue
                    add(
                        Hint(
                            title = item.title,
                            anilistId = null,
                            sub = item.latestSub.takeIf { it > 0 }
                                ?: item.hrefEpisode.takeIf { it > 0 },
                            dub = item.latestDub.takeIf { it > 0 },
                            imageUrl = item.posterUrl,
                            provider = "anikoto-site",
                        ),
                    )
                }
            }
            val scheduled = scheduleJob.await()
            val allHints = hints + scheduled.map { s ->
                Hint(
                    title = s.english.ifBlank { s.title.ifBlank { s.romaji } },
                    sub = s.episode.takeIf { !s.dub },
                    dub = s.episode.takeIf { s.dub },
                    imageUrl = null,
                    provider = "animeschedule",
                    airedAtSec = s.airedAtEpochSec,
                )
            }.filter { it.title.isNotBlank() }
            if (allHints.isEmpty()) return@coroutineScope Snapshot(emptyList(), emptyList(), emptyMap(), emptyMap())

            val resolved = resolveHints(allHints, aniList, known)
            merge(allHints, resolved, railLimit, providersDown).also { if (!it.isEmpty) { cached = it; cachedAtMs = System.currentTimeMillis() } }
        }
    }

    /**
     * Same fan-out as [collect], reused for five minutes so opening Schedule
     * twice does not re-hit every provider.
     */
    /** Last good snapshot of any age, so Home can paint before the network answers. */
    fun peek(): Snapshot? = cached

    suspend fun collectCached(
        api: AnifuseApi,
        aniList: AniListClient,
        anikotoLatest: suspend () -> List<AnikotoLatestItem>,
        known: Map<Int, AnimeSummary> = emptyMap(),
        perProviderLimit: Int = 48,
        railLimit: Int = 48,
    ): Snapshot {
        val now = System.currentTimeMillis()
        cached?.takeIf { now - cachedAtMs in 0..CACHE_MS }?.let { return it }
        val fresh = collect(api, aniList, anikotoLatest, known, perProviderLimit, railLimit)
        if (!fresh.isEmpty) {
            cached = fresh
            cachedAtMs = now
        }
        return fresh
    }

    internal fun merge(
        hints: List<Hint>,
        resolved: Map<String, AnimeSummary>,
        railLimit: Int = 48,
        providersDown: Boolean = false,
    ): Snapshot {
        data class Acc(
            var anime: AnimeSummary,
            var sub: Int = 0,
            var dub: Int = 0,
            var imageUrl: String? = null,
            var subAt: Long = 0L,
            var dubAt: Long = 0L,
            val providers: MutableSet<String> = linkedSetOf(),
        )
        val byId = LinkedHashMap<Int, Acc>()
        for (hint in hints) {
            val anime = hint.anilistId?.let { id ->
                resolved.values.firstOrNull { it.id == id }
            } ?: resolved[hint.title] ?: continue
            val acc = byId.getOrPut(anime.id) {
                Acc(anime = anime.copy(coverImageUrl = anime.coverImageUrl ?: hint.imageUrl))
            }
            acc.providers += hint.provider
            hint.sub?.takeIf { it > 0 }?.let { if (it >= acc.sub) { acc.sub = it; if (hint.airedAtSec > 0) acc.subAt = hint.airedAtSec } }
            hint.dub?.takeIf { it > 0 }?.let { if (it >= acc.dub) { acc.dub = it; if (hint.airedAtSec > 0) acc.dubAt = hint.airedAtSec } }
            if (acc.imageUrl == null && !hint.imageUrl.isNullOrBlank()) {
                acc.imageUrl = hint.imageUrl
                acc.anime = acc.anime.copy(coverImageUrl = acc.anime.coverImageUrl ?: hint.imageUrl)
            }
        }
        val subById = HashMap<Int, Int>(byId.size)
        val dubById = HashMap<Int, Int>(byId.size)
        val sourcesById = HashMap<Int, Int>(byId.size)
        val subSlots = ArrayList<AiringSlot>(byId.size)
        val dubSlots = ArrayList<AiringSlot>(byId.size)
        for ((id, acc) in byId) {
            if (acc.sub > 0) subById[id] = acc.sub
            if (acc.dub > 0) dubById[id] = acc.dub
            if (acc.providers.isNotEmpty()) sourcesById[id] = acc.providers.size
            if (acc.sub <= 0 && acc.dub <= 0) continue
            val anime = acc.anime.copy(coverImageUrl = acc.anime.coverImageUrl ?: acc.imageUrl)
            val slot = AiringSlot(
                anime = anime,
                episode = maxOf(acc.sub, acc.dub, 1),
                airingAtEpochSec = 0L,
                subEpisodes = acc.sub.takeIf { it > 0 },
                dubEpisodes = acc.dub.takeIf { it > 0 },
            )
            if (acc.sub > 0) {
                subSlots += slot.copy(episode = acc.sub, airingAtEpochSec = acc.subAt)
            }
            if (acc.dub > 0) {
                dubSlots += slot.copy(episode = acc.dub, airingAtEpochSec = acc.dubAt)
            }
        }
        return Snapshot(
            subSlots = subSlots.sortedByDescending { it.airingAtEpochSec }.take(railLimit),
            dubSlots = dubSlots.sortedByDescending { it.airingAtEpochSec }.take(railLimit),
            subById = subById,
            dubById = dubById,
            sourcesById = sourcesById,
            providersDown = providersDown,
        )
    }

    private suspend fun resolveHints(
        hints: List<Hint>,
        aniList: AniListClient,
        known: Map<Int, AnimeSummary>,
    ): Map<String, AnimeSummary> {
        val out = HashMap<String, AnimeSummary>()
        val pending = ArrayList<String>()
        val pendingIds = LinkedHashSet<Int>()

        // One parallel burst instead of a serial AniList round trip per hint.
        val directIds = hints.mapNotNull { it.anilistId }.filter { it !in known }.distinct()
        val fetched: Map<Int, AnimeSummary> = if (directIds.isEmpty()) emptyMap() else coroutineScope {
            val gate = Semaphore(LOOKUP_PARALLELISM)
            directIds.map { id ->
                async {
                    gate.withPermit {
                        id to runCatchingCancellable { withTimeoutOrNull(SLOW_FEED_MS) { aniList.media(id) } }.getOrNull()
                    }
                }
            }.awaitAll().mapNotNull { (id, anime) -> anime?.let { id to it } }.toMap()
        }

        for (hint in hints) {
            if (out.containsKey(hint.title)) continue
            val directId = hint.anilistId
            if (directId != null) {
                val hit = known[directId] ?: fetched[directId]
                if (hit != null) {
                    out[hint.title] = hit
                    continue
                }
                pendingIds += directId
            }
            val cached = cachedAnime(hint.title, known)
            if (cached != null) {
                out[hint.title] = cached
            } else {
                pending += hint.title
            }
        }

        for (id in pendingIds) {
            val knownHit = known[id]
            val hit = knownHit ?: fetched[id] ?: continue
            for (hint in hints) {
                if (hint.anilistId == id && !out.containsKey(hint.title)) {
                    out[hint.title] = hit
                }
            }
        }

        val needSearch = pending.distinct().filter { title -> !out.containsKey(title) }
        if (needSearch.isNotEmpty()) {
            val hits = runCatchingCancellable { aniList.searchMany(needSearch) }.getOrDefault(emptyMap())
            for (title in needSearch) {
                val match = ProviderLatestMapper.pickMatch(title, hits[title].orEmpty())
                if (match != null) out[title] = match
            }
        }
        return out
    }

    private fun cachedAnime(
        title: String,
        known: Map<Int, AnimeSummary>,
    ): AnimeSummary? {
        val key = ProviderLatestMapper.normalize(title)
        if (key.isBlank()) return null
        return known.values.firstOrNull { ProviderLatestMapper.pickMatch(title, listOf(it)) != null }
    }

    /** Wire-shape contribution before AniList resolution. */
    internal data class Hint(
        val title: String,
        val anilistId: Int? = null,
        val sub: Int?,
        val dub: Int?,
        val imageUrl: String?,
        val provider: String,
        val airedAtSec: Long = 0L,
    )

    /** Last-known resolver ids when `/v1/providers` itself is unreachable. */
    internal val FALLBACK_PROVIDER_IDS = listOf(
        "anigato",
        "anihosts",
        "anikoto",
        "anizone",
        "animegg",
        "aninz",
        "animex",
        "aniwaves",
        "gogoanime",
        "kaa",
        "mkissa",
        "xanime",
    )
}
