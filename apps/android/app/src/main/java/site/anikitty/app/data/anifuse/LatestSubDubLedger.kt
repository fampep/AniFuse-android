// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anifuse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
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

    data class Snapshot(
        val subSlots: List<AiringSlot>,
        val dubSlots: List<AiringSlot>,
        val subById: Map<Int, Int>,
        val dubById: Map<Int, Int>,
        /** Number of distinct provider feeds that reported this AniList id. */
        val sourcesById: Map<Int, Int> = emptyMap(),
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
                runCatchingCancellable { api.providers() }.getOrDefault(emptyList())
            }
            val anikotoJob = async {
                runCatching { anikotoLatest() }.getOrDefault(emptyList())
            }
            val providerIds = providersJob.await()
                .map { it.id.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .ifEmpty { FALLBACK_PROVIDER_IDS }

            val perProvider = providerIds.map { id ->
                async {
                    runCatchingCancellable {
                        api.latest(provider = id, limit = perProviderLimit)
                    }.getOrDefault(emptyList())
                }
            }
            val apiItems = perProvider.awaitAll().flatten()
                .ifEmpty {
                    // Soft fallback when every per-provider feed is empty/null.
                    runCatchingCancellable { api.latest(limit = perProviderLimit) }
                        .getOrDefault(emptyList())
                }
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
            if (hints.isEmpty()) return@coroutineScope Snapshot(emptyList(), emptyList(), emptyMap(), emptyMap())

            val resolved = resolveHints(hints, aniList, known)
            merge(hints, resolved, railLimit)
        }
    }

    /**
     * Same fan-out as [collect], reused for five minutes so opening Schedule
     * twice does not re-hit every provider.
     */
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
    ): Snapshot {
        data class Acc(
            var anime: AnimeSummary,
            var sub: Int = 0,
            var dub: Int = 0,
            var imageUrl: String? = null,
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
            hint.sub?.takeIf { it > 0 }?.let { acc.sub = maxOf(acc.sub, it) }
            hint.dub?.takeIf { it > 0 }?.let { acc.dub = maxOf(acc.dub, it) }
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
                subSlots += slot.copy(episode = acc.sub)
            }
            if (acc.dub > 0) {
                dubSlots += slot.copy(episode = acc.dub)
            }
        }
        return Snapshot(
            subSlots = subSlots.take(railLimit),
            dubSlots = dubSlots.take(railLimit),
            subById = subById,
            dubById = dubById,
            sourcesById = sourcesById,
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

        for (hint in hints) {
            if (out.containsKey(hint.title)) continue
            val directId = hint.anilistId
            if (directId != null) {
                val hit = known[directId]
                    ?: runCatchingCancellable { aniList.media(directId) }.getOrNull()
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
            val hit = knownHit ?: runCatchingCancellable { aniList.media(id) }.getOrNull() ?: continue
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
