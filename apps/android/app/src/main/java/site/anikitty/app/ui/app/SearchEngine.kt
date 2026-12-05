// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import site.anikitty.app.data.search.animeMatches
import site.anikitty.app.data.search.mergeSearchHits
import site.anikitty.app.data.search.missingMalIds
import site.anikitty.app.data.tenrai.TenraiCatalog
import site.anikitty.app.data.tenrai.TenraiCharacterHit
import site.anikitty.app.data.tenrai.TenraiEntitySearch
import site.anikitty.app.data.tenrai.TenraiPersonHit
import site.anikitty.app.data.tenrai.TenraiStudioHit

/** One page of title results. */
internal data class TitlePage(
    val items: List<AnimeSummary>,
    val duplicates: Int,
    /** Fewer hits than a page: there is no next page. */
    val end: Boolean,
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
 * Every call is cancellable: a newer keystroke cancels the old job, and that
 * cancels the HTTP calls too.
 */
internal class SearchEngine(private val aniList: AniListClient) {

    fun cachedTitles(query: String, filter: CatalogFilter): SearchQueryCache.Hit<AnimeSummary>? =
        titleCache.get(query, filter.key())

    fun lastTitlePage(query: String, filter: CatalogFilter): TitlePage? =
        pageCache.get(query, filter.key())?.items?.firstOrNull()

    /** Instant preview from a shorter cached query (or a known-empty prefix). */
    fun narrowed(query: String, filter: CatalogFilter): List<AnimeSummary>? =
        titleCache.narrow(query, filter.key()) { anime, q -> animeMatches(anime, q) }

    /**
     * Page [page] of titles. Page 1 runs AniList and Tenrai in parallel and
     * merges them; later pages come from the source that answers the filter.
     */
    suspend fun titles(query: String, filter: CatalogFilter, page: Int = 1): TitlePage {
        val q = query.trim()
        val result = if (filter.malOnly()) malTitles(q, filter, page) else aniListTitles(q, filter, page)
        if (page == 1) {
            titleCache.put(q, filter.key(), result.items, complete = result.end)
            pageCache.put(q, filter.key(), listOf(result), complete = result.end)
        }
        LocalSearchMemory.remember(result.items)
        return result
    }

    private suspend fun aniListTitles(q: String, filter: CatalogFilter, page: Int): TitlePage = coroutineScope {
        val sort = if (q.length >= 2 && filter.sort == CatalogFilter.DEFAULT_SORT) "SEARCH_MATCH" else filter.sort
        val ani = async {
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
                perPage = PAGE,
            )
        }
        // MAL title search adds alternate and regional names AniList does not know.
        // Only for plain text searches on page 1, and only within the search budget.
        val mal = if (page == 1 && q.length >= 3 && !filter.active() && budget.tryTake()) {
            async { runCatching { TenraiEntitySearch.titles(q, 12).map { it.malId } }.getOrElse { e -> if (e is CancellationException) throw e; emptyList() } }
        } else {
            null
        }
        val aniItems = ani.await()
        val malIds = mal?.await().orEmpty()
        val missing = missingMalIds(aniItems, malIds)
        val resolved = if (missing.isEmpty()) {
            emptyMap()
        } else {
            runCatching { aniList.mediaByMalIds(missing) }.getOrElse { e ->
                if (e is CancellationException) throw e
                emptyList()
            }.mapNotNull { anime -> anime.malId?.let { it to anime } }.toMap()
        }
        val merged = mergeSearchHits(q, aniItems, malIds, resolved)
        TitlePage(merged.items, merged.duplicates, end = aniItems.size < PAGE)
    }

    private suspend fun malTitles(q: String, filter: CatalogFilter, page: Int): TitlePage {
        if (!budget.tryTake()) throw IllegalStateException("Searching a lot right now. Try again in a moment.")
        val ids = TenraiCatalog.search(filter.toTenraiQuery(q), page = page, limit = MAL_PAGE)
        if (ids.isEmpty()) return TitlePage(emptyList(), 0, end = true)
        val byMal = aniList.mediaByMalIds(ids).associateBy { it.malId }
        val items = ids.mapNotNull { byMal[it] }.distinctBy { it.id }
        return TitlePage(items, ids.size - items.size, end = ids.size < MAL_PAGE)
    }

    fun cachedEntities(query: String, kinds: Set<EntityKind>, limit: Int): EntityResults? =
        entityCache.get(query, entityKey(kinds, limit))?.items?.firstOrNull()

    /** Characters, people and studios in parallel. Each kind costs one Tenrai call. */
    suspend fun entities(query: String, kinds: Set<EntityKind>, limit: Int): EntityResults = coroutineScope {
        val q = query.trim()
        if (q.length < 2 || kinds.isEmpty()) return@coroutineScope EntityResults()
        if (!budget.tryTake(kinds.size)) throw IllegalStateException("Searching a lot right now. Try again in a moment.")
        val chars = if (EntityKind.CHARACTERS in kinds) async { TenraiEntitySearch.characters(q, limit) } else null
        val people = if (EntityKind.PEOPLE in kinds) async { TenraiEntitySearch.people(q, limit) } else null
        val studios = if (EntityKind.STUDIOS in kinds) async { TenraiEntitySearch.studios(q, (limit / 2).coerceAtLeast(3)) } else null
        val out = EntityResults(chars?.await().orEmpty(), people?.await().orEmpty(), studios?.await().orEmpty())
        entityCache.put(q, entityKey(kinds, limit), listOf(out), complete = false)
        out
    }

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

    companion object {
        const val PAGE = 24
        const val MAL_PAGE = 24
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
