// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.search.CatalogFilter
import site.anikitty.app.data.search.LocalOrigin
import site.anikitty.app.data.search.LocalSearchEntry
import site.anikitty.app.data.search.LocalSearchIndex
import site.anikitty.app.data.search.LocalSearchMemory
import site.anikitty.app.data.search.SearchBudget
import site.anikitty.app.data.search.SearchQueryCache
import site.anikitty.app.data.search.SlowSourceException
import site.anikitty.app.data.search.guardedSource
import site.anikitty.app.data.search.idsToResolve
import site.anikitty.app.data.search.animeMatches
import site.anikitty.app.data.search.mergeSearchHits
import site.anikitty.app.data.tenrai.TenraiCatalog
import site.anikitty.app.data.tenrai.TenraiCharacterHit
import site.anikitty.app.data.tenrai.TenraiEntitySearch
import site.anikitty.app.data.tenrai.TenraiPersonHit
import site.anikitty.app.data.tenrai.TenraiStudioHit

/** One page of title results. */
internal data class TitlePage(
    val items: List<AnimeSummary>,
    val duplicates: Int,
    /** No hits: every page before this one has been fully drained. */
    val end: Boolean,
    /** More sources are still answering; this page may grow. */
    val partial: Boolean = false,
    /** A source failed or timed out, so this page is not worth caching as complete. */
    val degraded: Boolean = false,
)

internal data class EntityResults(
    val characters: List<TenraiCharacterHit> = emptyList(),
    val people: List<TenraiPersonHit> = emptyList(),
    val studios: List<TenraiStudioHit> = emptyList(),
) {
    fun isEmpty() = characters.isEmpty() && people.isEmpty() && studios.isEmpty()
}

/** Which entity lists a search should fetch. */
internal enum class EntityKind { CHARACTERS, PEOPLE, STUDIOS }

/**
 * Search orchestration for [SearchFeed]: parallel AniList + public Tenrai,
 * merged by MAL id, behind process-wide query caches and a Tenrai budget.
 *
 * Results stream: each source publishes as soon as it answers, every source has
 * its own time limit, and a slow or failed source never holds back the others.
 * Every call is cancellable: a newer keystroke cancels the old job, and that
 * cancels the HTTP calls too. All work runs off the main thread.
 */
internal class SearchEngine(private val aniList: AniListClient) {

    fun cachedTitles(query: String, filter: CatalogFilter, perPage: Int = PAGE): SearchQueryCache.Hit<AnimeSummary>? =
        titleCache.get(query, keyFor(filter, perPage))

    fun lastTitlePage(query: String, filter: CatalogFilter, perPage: Int = PAGE): TitlePage? =
        pageCache.get(query, keyFor(filter, perPage))?.items?.firstOrNull()

    /** Instant preview from a shorter cached query (or a known-empty prefix). */
    fun narrowed(query: String, filter: CatalogFilter): List<AnimeSummary>? =
        titleCache.narrow(query, filter.key()) { anime, q -> animeMatches(anime, q) }

    /**
     * Page [page] of titles as a stream. Page 1 runs AniList and Tenrai in
     * parallel and emits as each answers; the last emission has `partial = false`.
     * Fails (throws) only when nothing at all could be shown.
     */
    fun titlesFlow(query: String, filter: CatalogFilter, page: Int = 1, perPage: Int = PAGE): Flow<TitlePage> {
        val q = query.trim()
        val flow = if (filter.malOnly()) malTitlesFlow(q, filter, page) else aniListTitlesFlow(q, filter, page, perPage)
        return flow.onEach { result ->
            if (result.items.isNotEmpty()) LocalSearchMemory.remember(result.items)
            if (page == 1 && !result.partial && !result.degraded) {
                val key = keyFor(filter, perPage)
                titleCache.put(q, key, result.items, complete = result.end)
                pageCache.put(q, key, listOf(result), complete = result.end)
            }
        }.flowOn(Dispatchers.Default)
    }

    /** The last page of [titlesFlow], for callers that do not stream (Discover). */
    suspend fun titles(query: String, filter: CatalogFilter, page: Int = 1): TitlePage =
        titlesFlow(query, filter, page).last()

    private fun aniListTitlesFlow(q: String, filter: CatalogFilter, page: Int, perPage: Int): Flow<TitlePage> = channelFlow {
        val sort = if (q.length >= 2 && filter.sort == CatalogFilter.DEFAULT_SORT) "SEARCH_MATCH" else filter.sort
        // MAL title search adds alternate and regional names AniList does not know.
        // Only for plain text searches on page 1, and only within the search budget.
        val useMal = page == 1 && q.length >= 3 && !filter.active() && budget.tryTake()

        val lock = Mutex()
        var ani: List<AnimeSummary>? = null
        var aniError: Throwable? = null
        var malIds: List<Int> = emptyList()
        var malFailed = false
        var resolved: Map<Int, AnimeSummary> = emptyMap()
        var lastIds: List<Int>? = null

        // Call with [lock] held. Sends only when the visible list changed (or at the end).
        suspend fun publish(final: Boolean) {
            val merged = mergeSearchHits(q, ani.orEmpty(), malIds, resolved)
            val ids = merged.items.map { it.id }
            if (!final && (ids.isEmpty() || ids == lastIds)) return
            lastIds = ids
            send(
                TitlePage(
                    items = merged.items,
                    duplicates = merged.duplicates,
                    // AniList can answer with fewer than perPage while later pages
                    // still exist (adult/region filters). Only an empty page ends
                    // the run, so scrolling keeps loading instead of capping early.
                    end = ani?.isEmpty() ?: true,
                    partial = !final,
                    degraded = ani == null || malFailed,
                ),
            )
        }

        val aniJob = launch {
            val r = guardedSource(ANILIST_MS) {
                aniList.browse(
                    query = q,
                    format = filter.format,
                    status = filter.status,
                    season = filter.season,
                    seasonYear = filter.seasonYear(),
                    country = filter.country,
                    genres = filter.genres.toList(),
                    tags = filter.tags.toList(),
                    yearFrom = filter.yearFrom.takeIf { filter.seasonYear() == null },
                    yearTo = filter.yearTo.takeIf { filter.seasonYear() == null },
                    episodesFrom = filter.episodesFrom,
                    episodesTo = filter.episodesTo,
                    durationFrom = filter.durationFrom,
                    durationTo = filter.durationTo,
                    minScore = filter.minScore,
                    sort = sort,
                    page = page,
                    perPage = perPage,
                    slim = true,
                )
            }
            lock.withLock {
                ani = r.getOrNull()
                aniError = r.exceptionOrNull()
                publish(false)
            }
        }
        val malJob = if (!useMal) {
            null
        } else {
            launch {
                val r = guardedSource(TENRAI_MS) { TenraiEntitySearch.titles(q, 12).map { it.malId } }
                val ids = r.getOrNull()
                lock.withLock {
                    if (ids == null) malFailed = true else malIds = ids
                }
                if (ids.isNullOrEmpty()) return@launch
                // Give AniList a short head start: most of the time it already has every title.
                withTimeoutOrNull(ANILIST_HEAD_START_MS) { aniJob.join() }
                val wanted = lock.withLock { idsToResolve(ani, ids) }
                if (wanted.isEmpty()) {
                    lock.withLock { publish(false) }
                    return@launch
                }
                val found = guardedSource(RESOLVE_MS) { aniList.mediaByMalIds(wanted, slim = true) }
                lock.withLock {
                    resolved = found.getOrDefault(emptyList()).mapNotNull { a -> a.malId?.let { it to a } }.toMap()
                    publish(false)
                }
            }
        }
        aniJob.join()
        malJob?.join()
        lock.withLock {
            val failure = aniError
            if (ani == null && resolved.isEmpty() && failure != null) throw failure
            publish(true)
        }
    }

    private fun malTitlesFlow(q: String, filter: CatalogFilter, page: Int): Flow<TitlePage> = flow {
        if (!budget.tryTake()) throw IllegalStateException("Searching a lot right now. Try again in a moment.")
        val ids = guardedSource(MAL_FILTER_MS) { TenraiCatalog.search(filter.toTenraiQuery(q), page = page, limit = MAL_PAGE) }.getOrThrow()
        if (ids.isEmpty()) {
            emit(TitlePage(emptyList(), 0, end = true))
            return@flow
        }
        val found = guardedSource(RESOLVE_MS) { aniList.mediaByMalIds(ids, slim = true) }.getOrThrow()
        val byMal = found.associateBy { it.malId }
        val items = ids.mapNotNull { byMal[it] }.distinctBy { it.id }
        emit(TitlePage(items, ids.size - items.size, end = ids.size < MAL_PAGE))
    }

    fun cachedEntities(query: String, kinds: Set<EntityKind>, limit: Int): EntityResults? =
        entityCache.get(query, entityKey(kinds, limit))?.items?.firstOrNull()

    /**
     * Characters, people and studios as a stream: each kind appears as it answers,
     * each costs one Tenrai call and has its own time limit. Throws only when every
     * kind failed.
     */
    fun entitiesFlow(query: String, kinds: Set<EntityKind>, limit: Int): Flow<EntityResults> = channelFlow {
        val q = query.trim()
        if (q.length < 2 || kinds.isEmpty()) {
            send(EntityResults())
            return@channelFlow
        }
        if (!budget.tryTake(kinds.size)) throw IllegalStateException("Searching a lot right now. Try again in a moment.")
        val lock = Mutex()
        var current = EntityResults()
        var failures = 0
        var firstError: Throwable? = null
        coroutineScope {
            if (EntityKind.CHARACTERS in kinds) launch {
                val r = guardedSource(TENRAI_MS) { TenraiEntitySearch.characters(q, limit) }
                lock.withLock {
                    if (r.isFailure) { failures++; firstError = firstError ?: r.exceptionOrNull() }
                    current = current.copy(characters = r.getOrDefault(emptyList()))
                    send(current)
                }
            }
            if (EntityKind.PEOPLE in kinds) launch {
                val r = guardedSource(TENRAI_MS) { TenraiEntitySearch.people(q, limit) }
                lock.withLock {
                    if (r.isFailure) { failures++; firstError = firstError ?: r.exceptionOrNull() }
                    current = current.copy(people = r.getOrDefault(emptyList()))
                    send(current)
                }
            }
            if (EntityKind.STUDIOS in kinds) launch {
                val r = guardedSource(TENRAI_MS) { TenraiEntitySearch.studios(q, (limit / 2).coerceAtLeast(3)) }
                lock.withLock {
                    if (r.isFailure) { failures++; firstError = firstError ?: r.exceptionOrNull() }
                    current = current.copy(studios = r.getOrDefault(emptyList()))
                    send(current)
                }
            }
        }
        if (failures == 0) {
            entityCache.put(q, entityKey(kinds, limit), listOf(current), complete = false)
        } else if (failures == kinds.size) {
            throw firstError ?: SlowSourceException()
        }
    }.flowOn(Dispatchers.Default)

    /**
     * One further page (2+) of a single entity list, for the Characters, People and
     * Studios tabs. Costs one Tenrai call from the search budget. Throws when the
     * budget is spent or the source fails, so the screen can show a retry row.
     */
    suspend fun moreEntities(query: String, kind: EntityKind, page: Int, limit: Int): EntityResults {
        val q = query.trim()
        if (!budget.tryTake()) throw IllegalStateException("Searching a lot right now. Try again in a moment.")
        return withContext(Dispatchers.Default) {
            guardedSource(TENRAI_MS) {
                when (kind) {
                    EntityKind.CHARACTERS -> EntityResults(characters = TenraiEntitySearch.characters(q, limit, page))
                    EntityKind.PEOPLE -> EntityResults(people = TenraiEntitySearch.people(q, limit, page))
                    EntityKind.STUDIOS -> EntityResults(studios = TenraiEntitySearch.studios(q, entityPageSize(kind, limit), page))
                }
            }.getOrThrow()
        }
    }

    /** Non-streaming form of [entitiesFlow]. */
    suspend fun entities(query: String, kinds: Set<EntityKind>, limit: Int): EntityResults =
        entitiesFlow(query, kinds, limit).last()

    /** "Show N results" in the filter sheet. Null when unknown. */
    suspend fun count(query: String, filter: CatalogFilter): Int? {
        val q = query.trim()
        if (filter.malOnly()) {
            if (!budget.tryTake()) return null
            return TenraiCatalog.count(filter.toTenraiQuery(q))
        }
        return aniList.browseTotal(
            query = q,
            format = filter.format,
            status = filter.status,
            season = filter.season,
            seasonYear = filter.seasonYear(),
            country = filter.country,
            genres = filter.genres.toList(),
            tags = filter.tags.toList(),
            yearFrom = filter.yearFrom.takeIf { filter.seasonYear() == null },
            yearTo = filter.yearTo.takeIf { filter.seasonYear() == null },
            episodesFrom = filter.episodesFrom,
            episodesTo = filter.episodesTo,
            durationFrom = filter.durationFrom,
            durationTo = filter.durationTo,
            minScore = filter.minScore,
            sort = filter.sort,
        )
    }

    private fun entityKey(kinds: Set<EntityKind>, limit: Int) = kinds.sortedBy { it.ordinal }.joinToString(",") + ":$limit"

    private fun keyFor(filter: CatalogFilter, perPage: Int) = if (perPage == PAGE) filter.key() else "${filter.key()}|p$perPage"

    companion object {
        const val PAGE = 24
        /** Suggestions while typing only need a handful of rows. */
        const val SUGGEST_PAGE = 8
        const val MAL_PAGE = 24
        /** Per-source limits. A source over its limit is dropped for this search, not waited for. */
        /** Rows per page of one entity list: studios run at half the limit (see [entitiesFlow]). */
        fun entityPageSize(kind: EntityKind, limit: Int): Int =
            if (kind == EntityKind.STUDIOS) (limit / 2).coerceAtLeast(3) else limit.coerceIn(1, 25)

        const val ANILIST_MS = 5_000L
        const val TENRAI_MS = 4_000L
        const val RESOLVE_MS = 4_000L
        const val MAL_FILTER_MS = 6_000L
        const val ANILIST_HEAD_START_MS = 250L
        val titleCache = SearchQueryCache<AnimeSummary>()
        private val pageCache = SearchQueryCache<TitlePage>()
        private val entityCache = SearchQueryCache<EntityResults>(maxEntries = 48)
        /** Search's share of the Tenrai budget (30 of the 110 calls a minute). */
        val budget = SearchBudget(perMinute = 30)
    }
}

/**
 * Season plus a single year is an AniList season (Winter 2027 starts in
 * December 2026), not a start-date range.
 */
internal fun CatalogFilter.seasonYear(): Int? =
    yearFrom?.takeIf { season != null && it == yearTo }

/** History and list rows as local index entries. */
internal fun localEntries(history: List<WatchHistoryEntity>): List<LocalSearchEntry> = history.map { row ->
    LocalSearchEntry(
        anime = AnimeSummary(
            id = row.anilistId,
            title = row.title,
            coverImageUrl = row.coverImageUrl,
            bannerImageUrl = row.bannerImageUrl,
            episodes = row.totalEpisodes,
            format = row.format,
            averageScore = row.averageScore,
            malId = row.malId,
            genres = row.genres?.split('|')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
            studios = listOfNotNull(row.studio),
            durationMinutes = row.durationMinutes,
        ),
        origin = if (row.listStatus != null) LocalOrigin.LIBRARY else LocalOrigin.HISTORY,
    )
}

/** Builds the local index from history, the session's seen titles and the home shelves. */
internal fun buildLocalIndex(history: List<WatchHistoryEntity>, extra: List<AnimeSummary>): LocalSearchIndex {
    val seen = (LocalSearchMemory.snapshot() + extra).map { LocalSearchEntry(it, LocalOrigin.SEEN) }
    return LocalSearchIndex.build(localEntries(history) + seen)
}

/**
 * Client-side narrowing of the anime results already on screen: format, year
 * and genre.
 *
 * These three fields ride in the slim search payload, so a pick only hides rows
 * the loaded page does not match — it never costs a request, unlike the
 * [CatalogFilter] sheet, which re-runs the query. Narrowing stacks on top of
 * that filter instead of replacing it.
 */
internal data class ResultNarrow(
    val format: String? = null,
    val year: Int? = null,
    val genre: String? = null,
) {
    fun active(): Boolean = format != null || year != null || genre != null

    fun count(): Int = listOfNotNull(format, year, genre).size

    /** A row with an unknown field cannot be shown to match, so it is hidden. */
    fun matches(anime: AnimeSummary): Boolean {
        if (format != null && !anime.format.equals(format, ignoreCase = true)) return false
        if (year != null && (anime.seasonYear ?: anime.startYear) != year) return false
        if (genre != null && anime.genres.none { it.equals(genre, ignoreCase = true) }) return false
        return true
    }

    /** This narrowing without one field, for a pill tap. */
    fun without(field: String): ResultNarrow = when (field) {
        "format" -> copy(format = null)
        "year" -> copy(year = null)
        "genre" -> copy(genre = null)
        else -> this
    }
}

/** The rows a [ResultNarrow] keeps; the untouched list when nothing is on. */
internal fun narrowTitles(items: List<AnimeSummary>, narrow: ResultNarrow): List<AnimeSummary> =
    if (!narrow.active()) items else items.filter { narrow.matches(it) }

/** What the loaded results can actually be narrowed by, so a chip never promises nothing. */
internal data class NarrowOptions(
    val formats: List<String> = emptyList(),
    val years: List<Int> = emptyList(),
    val genres: List<String> = emptyList(),
) {
    fun isEmpty(): Boolean = formats.isEmpty() && years.isEmpty() && genres.isEmpty()
}

internal fun narrowOptions(items: List<AnimeSummary>): NarrowOptions {
    val formats = items.mapNotNull { it.format?.takeIf { raw -> raw.isNotBlank() } }
        .distinct()
        .sorted()
    val years = items.mapNotNull { it.seasonYear ?: it.startYear }
        .distinct()
        .sortedDescending()
    val genres = items.flatMap { it.genres }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }
    return NarrowOptions(formats = formats, years = years, genres = genres)
}
