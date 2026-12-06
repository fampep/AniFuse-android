// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.friendlyFailure
import site.anikitty.app.data.net.await
import site.anikitty.app.data.plainSynopsis
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * AniList GraphQL — public catalog + optional authenticated MediaList sync.
 * Cached + rate-limited so the app does not trip AniList's public API limits.
 */
class AniListClient(
    context: Context? = null,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        // A response that trickles in forever would otherwise hold a pacer slot and a spinner.
        .callTimeout(75, TimeUnit.SECONDS)
        .build(),
) {
    private val cache = context?.let { AniListCache(it) }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val pacer = AniListPacer()
    /**
     * Bumped on interactive MediaList forceRefresh so a late warm pull cannot
     * [AniListCache.put] a pre-Sync body over the Sync result.
     */
    private val mediaListWriteEpoch = AtomicLong(0L)

    /** Invalidate in-flight warm MediaList cache writes (force Sync / coalesce). */
    fun bumpMediaListWriteEpoch(): Long = mediaListWriteEpoch.incrementAndGet()

    private val mediaFields = """
        id
        idMal
        title { romaji english native }
        synonyms
        coverImage { extraLarge large }
        bannerImage
        episodes
        format
        status
        season
        seasonYear
        startDate { day month year }
        endDate { day month year }
        duration
        popularity
        averageScore
        genres
        description(asHtml: false)
        studios(isMain: true) { nodes { name } }
        trailer { id site thumbnail }
        externalLinks { site url }
    """.trimIndent()

    /**
     * Result-list payload for search and filters: what a row, list line or poster
     * shows (titles, cover, format, status, year, episodes, score, genres, studio).
     * No description, trailer, external links, banner or end date, which made every
     * search page several times larger than it needed to be.
     */
    private val searchFields = """
        id
        idMal
        title { romaji english native }
        synonyms
        coverImage { extraLarge large }
        episodes
        format
        status
        season
        seasonYear
        startDate { day month year }
        duration
        popularity
        averageScore
        genres
        studios(isMain: true) { nodes { name } }
    """.trimIndent()

    /**
     * Sync-only payload. Full [mediaFields] on every MediaList row was megabytes
     * of unused relations/trailers — this keeps pull fast and local-first.
     */
    private val mediaListFields = """
        id
        idMal
        title { romaji english native }
        coverImage { extraLarge large }
    """.trimIndent()

    /** Richer payload for the title detail screen (episodes + relations). */
    private val mediaDetailFields = """
        $mediaFields
        streamingEpisodes { title thumbnail url site }
        characters(perPage: 12, sort: [ROLE, RELEVANCE]) {
          edges {
            role
            node { id name { full } image { large } }
            voiceActors(language: JAPANESE, sort: [RELEVANCE, ID]) { id name { full } image { large } }
          }
        }
        staff(perPage: 8, sort: [RELEVANCE]) {
          edges {
            role
            node { id name { full } image { large } }
          }
        }
        tags { name rank isMediaSpoiler }
        isFavourite
        favourites
        rankings { rank type context year season allTime }
        stats { scoreDistribution { score amount } }
        nextAiringEpisode { episode airingAt }
        airingSchedule(notYetAired: true, perPage: 6) { nodes { episode airingAt } }
        mediaListEntry { status progress score }
        recommendations(perPage: 12, sort: RATING_DESC) {
          nodes {
            mediaRecommendation {
              id
              type
              title { romaji english }
              coverImage { extraLarge large }
              format
              status
              episodes
              averageScore
            }
          }
        }
        relations {
          edges {
            relationType
            node {
              id
              title { romaji english }
              coverImage { extraLarge large }
              format
              type
              episodes
              season
              seasonYear
            }
          }
        }
    """.trimIndent()

    /**
     * The signed-in viewer's most-watched genres (AniList statistics, by
     * count). Used for the opt-in AniFuse profile summary; read-only.
     */
    suspend fun viewerTopGenres(accessToken: String, limit: Int = 8): List<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            val graphql = """
                query {
                  Viewer {
                    statistics {
                      anime {
                        genres(limit: $limit, sort: COUNT_DESC) { genre count }
                      }
                    }
                  }
                }
            """.trimIndent()
            val payload = JSONObject().put("query", graphql).toString()
            val body = execute(payload, accessToken, background = true)
            parseViewerTopGenres(JSONObject(body))
        }

    suspend fun viewer(accessToken: String): AniListViewer? = withContext(Dispatchers.IO) {
        val graphql = """
            query {
              Viewer {
                id
                name
                about
                avatar { large }
                bannerImage
                statistics {
                  anime {
                    count
                    episodesWatched
                    minutesWatched
                    meanScore
                    statuses { status count }
                  }
                }
              }
            }
        """.trimIndent()
        val payload = JSONObject().put("query", graphql).toString()
        val body = execute(payload, accessToken, background = true)
        val viewer = JSONObject(body).optJSONObject("data")?.optJSONObject("Viewer")
            ?: return@withContext null
        val animeStats = viewer.optJSONObject("statistics")?.optJSONObject("anime")
        val statuses = animeStats?.optJSONArray("statuses")
        fun statusCount(name: String): Int {
            if (statuses == null) return 0
            for (i in 0 until statuses.length()) {
                val row = statuses.optJSONObject(i) ?: continue
                if (row.optString("status").equals(name, ignoreCase = true)) {
                    return row.optInt("count")
                }
            }
            return 0
        }
        AniListViewer(
            id = viewer.getInt("id"),
            name = viewer.optString("name").ifBlank { "AniList" },
            avatarUrl = viewer.optJSONObject("avatar")?.nullableString("large"),
            bannerUrl = viewer.nullableString("bannerImage"),
            about = viewer.nullableString("about"),
            animeCount = animeStats?.optInt("count") ?: 0,
            episodesWatched = animeStats?.optInt("episodesWatched") ?: 0,
            minutesWatched = animeStats?.optInt("minutesWatched") ?: 0,
            meanScore = animeStats?.optDouble("meanScore", 0.0)?.takeIf { it.isFinite() } ?: 0.0,
            watching = statusCount("CURRENT"),
            completed = statusCount("COMPLETED"),
            planning = statusCount("PLANNING"),
            paused = statusCount("PAUSED"),
            dropped = statusCount("DROPPED"),
        )
    }

    suspend fun mediaListEntries(
        accessToken: String,
        userId: Int,
        forceRefresh: Boolean = false,
        /** Sync / My Space stay interactive; periodic pulls yield to Home shelf. */
        interactive: Boolean = false,
    ): List<AniListMediaListEntry> = withContext(Dispatchers.IO) {
        val cacheKey = mediaListCacheKey(userId)
        if (forceRefresh) {
            // Interactive Sync must not import a 2-minute-stale MediaList after
            // another device moved progress.
            cache?.invalidate(cacheKey)
            // Retire in-flight warm puts before this force body is written.
            mediaListWriteEpoch.incrementAndGet()
        } else {
            cache?.get(cacheKey, AniListCache.TTL_LIST_MS)?.let { cached ->
                return@withContext parseMediaListBody(cached)
            }
        }
        // Capture after the force bump so this flight's own increment does not
        // self-skip the put — only a later Sync bump retires the write.
        val putEpoch = mediaListWriteEpoch.get()
        val graphql = """
            query (${'$'}userId: Int, ${'$'}type: MediaType) {
              MediaListCollection(userId: ${'$'}userId, type: ${'$'}type) {
                lists {
                  status
                  entries {
                    id
                    status
                    progress
                    media { $mediaListFields }
                  }
                }
              }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put(
                "variables",
                JSONObject()
                    .put("userId", userId)
                    .put("type", "ANIME"),
            )
            .toString()
        val body = execute(
            payload,
            accessToken,
            background = aniListMediaListUsesBackgroundPace(interactive),
        )
        // Warm (or drained forceRefresh) superseded by Sync — parse for the
        // caller but do not stamp the cache over the interactive body.
        if (!anilistMediaListShouldPutCache(putEpoch, mediaListWriteEpoch.get())) {
            return@withContext parseMediaListBody(body)
        }
        cache?.put(cacheKey, body)
        parseMediaListBody(body)
    }

    private fun parseMediaListBody(body: String): List<AniListMediaListEntry> {
        val lists = JSONObject(body)
            .optJSONObject("data")
            ?.optJSONObject("MediaListCollection")
            ?.optJSONArray("lists")
            ?: return emptyList()
        // A custom list repeats entries that are also in a status list. Each row
        // carries its own status, so keeping one copy per title is lossless and
        // stops Library from showing (and keying) the same title twice.
        return buildList {
            for (i in 0 until lists.length()) {
                val list = lists.optJSONObject(i) ?: continue
                val listStatus = list.optString("status").ifBlank { "CURRENT" }
                val entries = list.optJSONArray("entries") ?: continue
                for (j in 0 until entries.length()) {
                    val row = entries.optJSONObject(j) ?: continue
                    val media = row.optJSONObject("media") ?: continue
                    add(
                        AniListMediaListEntry(
                            status = row.optString("status").ifBlank { listStatus },
                            progress = row.optInt("progress", 0).coerceAtLeast(0),
                            media = parseMedia(media),
                            id = row.optInt("id", 0),
                        ),
                    )
                }
            }
        }.distinctBy { it.media.id }
    }

    suspend fun saveProgress(
        accessToken: String,
        mediaId: Int,
        progress: Int,
        status: String = "CURRENT",
        interactive: Boolean = false,
    ): Boolean = withContext(Dispatchers.IO) {
        val graphql = """
            mutation (${'$'}mediaId: Int, ${'$'}status: MediaListStatus, ${'$'}progress: Int) {
              SaveMediaListEntry(mediaId: ${'$'}mediaId, status: ${'$'}status, progress: ${'$'}progress) {
                id
                status
                progress
              }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put(
                "variables",
                JSONObject()
                    .put("mediaId", mediaId)
                    .put("status", status)
                    .put("progress", progress),
            )
            .toString()
        runCatching {
            val body = execute(payload, accessToken, background = !interactive)
            val ok = JSONObject(body).optJSONObject("data")?.optJSONObject("SaveMediaListEntry") != null
            if (ok) cache?.invalidatePrefix("mediaList:")
            ok
        }.getOrDefault(false)
    }

    /**
     * One paced HTTP call for up to [ANILIST_PUSH_CHUNK] pending progress rows.
     * Returns the mediaIds AniList accepted. [allowPartial] keeps alias successes
     * when GraphQL returns errors[] for a bad mediaId in the same mutation.
     */
    internal suspend fun saveProgressBatch(
        accessToken: String,
        items: List<AniListBatchPushItem>,
        interactive: Boolean = false,
    ): Set<Int> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext emptySet()
        val payload = JSONObject().put("query", buildSaveProgressBatchMutation(items)).toString()
        runCatching {
            val body = execute(
                payload,
                accessToken,
                background = !interactive,
                allowPartial = true,
            )
            val accepted = acceptedMediaIdsFromBatch(body, items)
            if (accepted.isNotEmpty()) cache?.invalidatePrefix("mediaList:")
            accepted
        }.getOrDefault(emptySet())
    }

    /** Update list status and/or score without touching episode progress. Score is 0–100. */
    suspend fun saveList(
        accessToken: String,
        mediaId: Int,
        status: String? = null,
        score: Int? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val decls = mutableListOf("\$mediaId: Int")
        val args = mutableListOf("mediaId: \$mediaId")
        val variables = JSONObject().put("mediaId", mediaId)
        if (status != null) {
            decls += "\$status: MediaListStatus"
            args += "status: \$status"
            variables.put("status", status)
        }
        if (score != null) {
            decls += "\$score: Float"
            args += "score: \$score"
            variables.put("score", score)
        }
        val graphql = """
            mutation (${decls.joinToString(", ")}) {
              SaveMediaListEntry(${args.joinToString(", ")}) {
                id
                status
                score
                progress
              }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put("variables", variables)
            .toString()
        runCatching {
            val body = execute(payload, accessToken)
            val root = JSONObject(body)
            val errors = root.optJSONArray("errors")
            val ok = errors == null && root.optJSONObject("data")?.optJSONObject("SaveMediaListEntry") != null
            if (ok) cache?.invalidatePrefix("mediaList:")
            ok
        }.getOrDefault(false)
    }

    /**
     * List-entry id, or null when the show is not on the list.
     * A network or GraphQL failure is a failed [Result], not a missing entry.
     */
    suspend fun lookupListEntryId(accessToken: String, mediaId: Int): Result<Int?> = withContext(Dispatchers.IO) {
        runCatching {
            val graphql = """
                query (${'$'}id: Int) {
                  Media(id: ${'$'}id, type: ANIME) {
                    mediaListEntry { id }
                  }
                }
            """.trimIndent()
            val payload = JSONObject()
                .put("query", graphql)
                .put("variables", JSONObject().put("id", mediaId))
                .toString()
            val root = JSONObject(execute(payload, accessToken))
            if (root.optJSONArray("errors") != null) error("AniList list lookup failed")
            val media = root.optJSONObject("data")?.optJSONObject("Media")
                ?: error("AniList list lookup failed")
            media.optJSONObject("mediaListEntry")?.optInt("id", 0)?.takeIf { it > 0 }
        }
    }

    /** List-entry id for this show, when it is on the signed-in user's list. */
    suspend fun listEntryId(accessToken: String, mediaId: Int): Int? = withContext(Dispatchers.IO) {
        val graphql = """
            query (${'$'}id: Int) {
              Media(id: ${'$'}id, type: ANIME) {
                mediaListEntry { id }
              }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put("variables", JSONObject().put("id", mediaId))
            .toString()
        runCatching {
            val body = execute(payload, accessToken)
            JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Media")
                ?.optJSONObject("mediaListEntry")
                ?.optInt("id", 0)
                ?.takeIf { it > 0 }
        }.getOrNull()
    }

    /** Take a show off the signed-in user's list. */
    suspend fun deleteListEntry(accessToken: String, entryId: Int): Boolean = withContext(Dispatchers.IO) {
        if (entryId <= 0) return@withContext false
        val graphql = """
            mutation (${'$'}id: Int) {
              DeleteMediaListEntry(id: ${'$'}id) {
                deleted
              }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put("variables", JSONObject().put("id", entryId))
            .toString()
        runCatching {
            val body = execute(payload, accessToken)
            val root = JSONObject(body)
            val errors = root.optJSONArray("errors")
            val ok = errors == null &&
                root.optJSONObject("data")
                    ?.optJSONObject("DeleteMediaListEntry")
                    ?.optBoolean("deleted") == true
            if (ok) cache?.invalidatePrefix("mediaList:")
            ok
        }.getOrDefault(false)
    }

    fun invalidateCache() {
        cache?.clearAll()
    }

    /**
     * Drop warm MediaList bodies after a successful offline delete when the
     * entry was already gone (no DeleteMediaListEntry mutation ran).
     */
    fun invalidateMediaListCache() {
        cache?.invalidatePrefix("mediaList:")
    }

    suspend fun trending(
        page: Int = 1,
        perPage: Int = 24,
        forceRefresh: Boolean = false,
    ): List<AnimeSummary> =
        queryMedia(
            cacheKey = "trending:$page:$perPage",
            ttlMs = AniListCache.TTL_FEED_MS,
            forceRefresh = forceRefresh,
            graphql = """
            query (${'$'}page: Int, ${'$'}perPage: Int) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(type: ANIME, sort: TRENDING_DESC) { $mediaFields }
              }
            }
            """.trimIndent(),
            variables = mapOf("page" to page, "perPage" to perPage),
        )

    suspend fun popular(
        page: Int = 1,
        perPage: Int = 24,
        forceRefresh: Boolean = false,
    ): List<AnimeSummary> =
        queryMedia(
            cacheKey = "popular:$page:$perPage",
            ttlMs = AniListCache.TTL_FEED_MS,
            forceRefresh = forceRefresh,
            graphql = """
            query (${'$'}page: Int, ${'$'}perPage: Int) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(type: ANIME, sort: POPULARITY_DESC) { $mediaFields }
              }
            }
            """.trimIndent(),
            variables = mapOf("page" to page, "perPage" to perPage),
        )

    /**
     * Titles for one AniList season. Defaults to the calendar season in flight
     * (Fall 2026 in late November) — never a vague RELEASING score dump.
     */
    suspend fun seasonal(
        page: Int = 1,
        perPage: Int = 24,
        forceRefresh: Boolean = false,
        season: String? = null,
        seasonYear: Int? = null,
    ): List<AnimeSummary> {
        val now = java.util.Calendar.getInstance()
        val seasonKey = season?.uppercase() ?: when (now.get(java.util.Calendar.MONTH)) {
            in 0..2 -> "WINTER"
            in 3..5 -> "SPRING"
            in 6..8 -> "SUMMER"
            else -> "FALL"
        }
        val year = seasonYear ?: now.get(java.util.Calendar.YEAR)
        return queryMedia(
            cacheKey = "seasonal:$seasonKey:$year:$page:$perPage",
            ttlMs = AniListCache.TTL_FEED_MS,
            forceRefresh = forceRefresh,
            graphql = """
            query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}season: MediaSeason, ${'$'}seasonYear: Int) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(
                  type: ANIME,
                  season: ${'$'}season,
                  seasonYear: ${'$'}seasonYear,
                  sort: POPULARITY_DESC,
                  isAdult: false
                ) { $mediaFields }
              }
            }
            """.trimIndent(),
            variables = mapOf(
                "page" to page,
                "perPage" to perPage,
                "season" to seasonKey,
                "seasonYear" to year,
            ),
        )
    }

    suspend fun search(query: String, page: Int = 1, perPage: Int = 24): List<AnimeSummary> =
        browse(query = query, page = page, perPage = perPage, sort = "SEARCH_MATCH")

    /**
     * Resolve many latest-episode titles in a handful of documents instead of
     * one full search each. A bad alias is split off so the rest of the chunk stays.
     */
    suspend fun searchMany(titles: List<String>): Map<String, List<AnimeSummary>> {
        val cleaned = titles.map { it.trim() }.filter { it.length >= 2 }.distinct()
        if (cleaned.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, List<AnimeSummary>>()
        for (chunk in chunkedList(cleaned, ANILIST_SEARCH_CHUNK)) {
            out.putAll(searchChunk(chunk))
        }
        return out
    }

    private suspend fun searchChunk(titles: List<String>): Map<String, List<AnimeSummary>> {
        if (titles.isEmpty()) return emptyMap()
        val (query, variables) = searchManyQuery(titles)
        val payload = JSONObject().put("query", query).put("variables", variables).toString()
        val body = try {
            execute(payload, accessToken = null, allowPartial = true)
        } catch (_: Exception) {
            if (titles.size <= 1) return emptyMap()
            val mid = titles.size / 2
            return searchChunk(titles.take(mid)) + searchChunk(titles.drop(mid))
        }
        val parsed = parseSearchAliases(body, titles)
        val mapped = parsed.hits.mapValues { (_, arr) ->
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (item.optJSONObject("title") == null) continue
                    add(parseMedia(item))
                }
            }
        }
        if (parsed.missing.isEmpty() || titles.size <= 1) return mapped
        return mapped + searchChunk(parsed.missing)
    }

    /** Released episode counts for Continue, one page per chunk instead of one detail query per show. */
    suspend fun mediaBrief(ids: List<Int>): Map<Int, Int> = withContext(Dispatchers.IO) {
        val unique = ids.filter { it > 0 }.distinct()
        if (unique.isEmpty()) return@withContext emptyMap()
        buildMap {
            for (chunk in unique.chunked(ANILIST_BRIEF_CHUNK)) {
                val graphql = """
                    query (${'$'}ids: [Int]) {
                      Page(page: 1, perPage: ${chunk.size.coerceAtLeast(1)}) {
                        media(id_in: ${'$'}ids, type: ANIME) {
                          id
                          episodes
                          nextAiringEpisode { episode }
                        }
                      }
                    }
                """.trimIndent()
                val payload = JSONObject()
                    .put("query", graphql)
                    .put("variables", JSONObject().put("ids", org.json.JSONArray(chunk)))
                    .toString()
                val body = try {
                    execute(payload, accessToken = null)
                } catch (_: Exception) {
                    continue
                }
                putAll(parseBriefCounts(body))
            }
        }
    }

    /**
     * Catalog browse. Empty filters with a blank query is not useful; callers
     * should pass a title or at least one filter.
     */
    suspend fun browse(
        query: String = "",
        format: String? = null,
        status: String? = null,
        season: String? = null,
        genre: String? = null,
        tag: String? = null,
        seasonYear: Int? = null,
        country: String? = null,
        genres: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        yearFrom: Int? = null,
        yearTo: Int? = null,
        episodesFrom: Int? = null,
        episodesTo: Int? = null,
        durationFrom: Int? = null,
        durationTo: Int? = null,
        minScore: Int? = null,
        sort: String = "POPULARITY_DESC",
        page: Int = 1,
        perPage: Int = 24,
        slim: Boolean = false,
    ): List<AnimeSummary> {
        val parts = browseParts(
            query, format, status, season, genre, tag, seasonYear, country, genres, tags,
            yearFrom, yearTo, episodesFrom, episodesTo, durationFrom, durationTo, minScore, sort, page, perPage,
        )
        val decls = parts.decls
        val args = parts.args
        val variables = parts.variables
        val key = parts.key
        return queryMedia(
            cacheKey = if (slim) "browse:slim:$key" else "browse:$key",
            ttlMs = AniListCache.TTL_SEARCH_MS,
            graphql = """
            query (${decls.joinToString(", ")}) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(${args.joinToString(", ")}, sort: ${'$'}sort) { ${if (slim) searchFields else mediaFields} }
              }
            }
            """.trimIndent(),
            variables = variables,
        )
    }

    /**
     * How many titles match a browse/search (AniList `pageInfo.total`), for the
     * filter sheet's "Show N results". One tiny request (perPage 1), cached like search.
     */
    suspend fun browseTotal(
        query: String = "",
        format: String? = null,
        status: String? = null,
        season: String? = null,
        genre: String? = null,
        tag: String? = null,
        seasonYear: Int? = null,
        country: String? = null,
        genres: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        yearFrom: Int? = null,
        yearTo: Int? = null,
        episodesFrom: Int? = null,
        episodesTo: Int? = null,
        durationFrom: Int? = null,
        durationTo: Int? = null,
        minScore: Int? = null,
        sort: String = "POPULARITY_DESC",
    ): Int? = withContext(Dispatchers.IO) {
        val parts = browseParts(
            query, format, status, season, genre, tag, seasonYear, country, genres, tags,
            yearFrom, yearTo, episodesFrom, episodesTo, durationFrom, durationTo, minScore, sort, 1, 1,
        )
        val cacheKey = "browseTotal:${parts.key}"
        cache?.get(cacheKey, AniListCache.TTL_SEARCH_MS)?.let { body ->
            return@withContext parseBrowseTotal(body)
        }
        val payload = JSONObject()
            .put(
                "query",
                """
                query (${parts.decls.joinToString(", ")}) {
                  Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                    pageInfo { total }
                    media(${parts.args.joinToString(", ")}, sort: ${'$'}sort) { id }
                  }
                }
                """.trimIndent(),
            )
            .put("variables", JSONObject(parts.variables))
            .toString()
        val body = runCatching { execute(payload, accessToken = null) }.getOrElse { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            return@withContext null
        }
        cache?.put(cacheKey, body)
        parseBrowseTotal(body)
    }

    private fun parseBrowseTotal(body: String): Int? = runCatching {
        JSONObject(body).getJSONObject("data").getJSONObject("Page").getJSONObject("pageInfo")
            .optInt("total", -1).takeIf { it >= 0 }
    }.getOrNull()

    private class BrowseParts(
        val decls: List<String>,
        val args: List<String>,
        val variables: Map<String, Any>,
        val key: String,
    )

    private fun browseParts(
        query: String,
        format: String?,
        status: String?,
        season: String?,
        genre: String?,
        tag: String?,
        seasonYear: Int?,
        country: String?,
        genres: List<String>,
        tags: List<String>,
        yearFrom: Int?,
        yearTo: Int?,
        episodesFrom: Int?,
        episodesTo: Int?,
        durationFrom: Int?,
        durationTo: Int?,
        minScore: Int?,
        sort: String,
        page: Int,
        perPage: Int,
    ): BrowseParts {
        val args = mutableListOf("type: ANIME", "isAdult: false")
        val decls = mutableListOf("\$page: Int", "\$perPage: Int", "\$sort: [MediaSort]")
        val variables = mutableMapOf<String, Any>(
            "page" to page,
            "perPage" to perPage,
            "sort" to listOf(sort),
        )
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            decls += "\$search: String"
            args += "search: \$search"
            variables["search"] = trimmed
        }
        format?.let {
            decls += "\$format: MediaFormat"
            args += "format: \$format"
            variables["format"] = it
        }
        status?.let {
            decls += "\$status: MediaStatus"
            args += "status: \$status"
            variables["status"] = it
        }
        season?.let {
            decls += "\$season: MediaSeason"
            args += "season: \$season"
            variables["season"] = it
        }
        seasonYear?.let {
            decls += "\$seasonYear: Int"
            args += "seasonYear: \$seasonYear"
            variables["seasonYear"] = it
        }
        country?.let {
            decls += "\$country: CountryCode"
            args += "countryOfOrigin: \$country"
            variables["country"] = it
        }
        val genreList = (genres + listOfNotNull(genre)).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (genreList.isNotEmpty()) {
            args += "genre_in: [${genreList.joinToString(",") { "\"${it.replace("\"", "")}\"" }}]"
        }
        val tagList = (tags + listOfNotNull(tag)).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (tagList.isNotEmpty()) {
            args += "tag_in: [${tagList.joinToString(",") { "\"${it.replace("\"", "")}\"" }}]"
        }
        yearFrom?.let { args += "startDate_greater: ${it * 10000}" }
        yearTo?.let { args += "startDate_lesser: ${it * 10000 + 1231}" }
        episodesFrom?.let { args += "episodes_greater: $it" }
        episodesTo?.let { args += "episodes_lesser: $it" }
        durationFrom?.let { args += "duration_greater: $it" }
        durationTo?.let { args += "duration_lesser: $it" }
        // AniList scores are 0–100. Push the cutoff into the query so a
        // one-page response is not mistaken for "nothing matches".
        val scoreFloor = minScore?.takeIf { it in 0..100 }
        scoreFloor?.let { args += "averageScore_greater: $it" }
        val key = listOf(
            trimmed.lowercase(),
            format,
            status,
            season,
            genre,
            tag,
            seasonYear,
            country,
            genreList.joinToString(","),
            tagList.joinToString(","),
            yearFrom,
            yearTo,
            episodesFrom,
            episodesTo,
            durationFrom,
            durationTo,
            scoreFloor,
            sort,
            page,
            perPage,
        ).joinToString("|")
        return BrowseParts(decls, args, variables, key)
    }

    /**
     * Episodes airing between [fromSec] and [toSec] (unix seconds).
     * [newestFirst] asks AniList for the latest airings on page 1, so a short
     * page cap does not fill up with the oldest slots in a long window.
     */
    suspend fun airingSchedule(
        fromSec: Long,
        toSec: Long,
        newestFirst: Boolean = false,
    ): List<AiringSlot> = withContext(Dispatchers.IO) {
        val sort = if (newestFirst) "TIME_DESC" else "TIME"
        val graphql = """
            query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}from: Int, ${'$'}to: Int) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                airingSchedules(airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, sort: $sort) {
                  episode
                  airingAt
                  media { $mediaFields isAdult }
                }
              }
            }
        """.trimIndent()
        val slots = mutableListOf<AiringSlot>()
        for (page in 1..2) {
            val payload = JSONObject()
                .put("query", graphql)
                .put(
                    "variables",
                    JSONObject()
                        .put("page", page)
                        .put("perPage", 50)
                        .put("from", fromSec)
                        .put("to", toSec),
                )
                .toString()
            val body = execute(payload, accessToken = null)
            val rows = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("airingSchedules")
                ?: break
            if (rows.length() == 0) break
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val media = row.optJSONObject("media") ?: continue
                if (media.optBoolean("isAdult", false)) continue
                val episode = row.optInt("episode", 0)
                val airingAt = row.optLong("airingAt", 0L)
                if (episode <= 0 || airingAt <= 0L) continue
                slots += AiringSlot(
                    anime = parseMedia(media),
                    episode = episode,
                    airingAtEpochSec = airingAt,
                )
            }
            if (rows.length() < 50) break
        }
        if (newestFirst) slots.sortedByDescending { it.airingAtEpochSec } else slots.sortedBy { it.airingAtEpochSec }
    }

    /**
     * Airing schedule for specific titles only (followed shows), so alarms for
     * the next days never get cut off by the 100-row cap of [airingSchedule].
     */
    suspend fun airingScheduleFor(
        mediaIds: List<Int>,
        fromSec: Long,
        toSec: Long,
    ): List<AiringSlot> = withContext(Dispatchers.IO) {
        val ids = mediaIds.distinct().filter { it > 0 }
        if (ids.isEmpty()) return@withContext emptyList()
        val graphql = """
            query (${'$'}page: Int, ${'$'}from: Int, ${'$'}to: Int, ${'$'}ids: [Int]) {
              Page(page: ${'$'}page, perPage: 50) {
                airingSchedules(airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, mediaId_in: ${'$'}ids, sort: TIME) {
                  episode
                  airingAt
                  media { $mediaFields isAdult }
                }
              }
            }
        """.trimIndent()
        val slots = mutableListOf<AiringSlot>()
        for (chunk in ids.chunked(50)) {
            for (page in 1..3) {
                val payload = JSONObject()
                    .put("query", graphql)
                    .put(
                        "variables",
                        JSONObject()
                            .put("page", page)
                            .put("from", fromSec)
                            .put("to", toSec)
                            .put("ids", org.json.JSONArray(chunk)),
                    )
                    .toString()
                val rows = JSONObject(execute(payload, accessToken = null))
                    .optJSONObject("data")
                    ?.optJSONObject("Page")
                    ?.optJSONArray("airingSchedules")
                    ?: break
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val media = row.optJSONObject("media") ?: continue
                    if (media.optBoolean("isAdult", false)) continue
                    val episode = row.optInt("episode", 0)
                    val airingAt = row.optLong("airingAt", 0L)
                    if (episode <= 0 || airingAt <= 0L) continue
                    slots += AiringSlot(anime = parseMedia(media), episode = episode, airingAtEpochSec = airingAt)
                }
                if (rows.length() < 50) break
            }
        }
        slots.sortedBy { it.airingAtEpochSec }
    }

    /** Resolve MAL ids in batched AniList round-trips (Tenrai seasonal/top/person rows). */
    suspend fun mediaByMalIds(malIds: List<Int>, slim: Boolean = false): List<AnimeSummary> = withContext(Dispatchers.IO) {
        val ids = malIds.distinct().filter { it > 0 }
        if (ids.isEmpty()) return@withContext emptyList()
        val out = ArrayList<AnimeSummary>(ids.size)
        for (chunk in ids.chunked(50)) {
            val graphql = """
                query (${'$'}ids: [Int]) {
                  Page(perPage: 50) {
                    media(idMal_in: ${'$'}ids, type: ANIME) { ${if (slim) searchFields else mediaFields} }
                  }
                }
            """.trimIndent()
            val payload = JSONObject()
                .put("query", graphql)
                .put("variables", JSONObject().put("ids", JSONArray(chunk)))
                .toString()
            val body = runCatching { execute(payload, null) }.getOrNull() ?: continue
            val media = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("media")
                ?: continue
            for (index in 0 until media.length()) {
                media.optJSONObject(index)?.let(::parseMedia)?.let(out::add)
            }
        }
        out
    }

    suspend fun media(id: Int, accessToken: String? = null): AnimeSummary? = withContext(Dispatchers.IO) {
        val authed = !accessToken.isNullOrBlank()
        val cacheKey = "mediaDetail:v4:$id"
        if (!authed) {
            cache?.get(cacheKey, AniListCache.TTL_MEDIA_MS)?.let { body ->
                val media = JSONObject(body).optJSONObject("data")?.optJSONObject("Media")
                if (media != null) return@withContext parseMedia(media, detail = true)
            }
        }
        val graphql = """
            query (${'$'}id: Int) {
              Media(id: ${'$'}id, type: ANIME) { $mediaDetailFields }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put("variables", JSONObject().put("id", id))
            .toString()
        val body = try {
            execute(payload, accessToken)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Offline: the last saved detail page (public fields only).
            val stale = cache?.getStale(cacheKey) ?: throw e
            val media = JSONObject(stale).optJSONObject("data")?.optJSONObject("Media")
                ?: throw e
            return@withContext parseMedia(media, detail = true)
        }
        // List status stays on this response. The disk copy is the public document
        // so a later shelf open does not skip the cache just because someone is signed in.
        cache?.put(cacheKey, publicCatalogBody(body))
        val media = JSONObject(body).optJSONObject("data")?.optJSONObject("Media")
            ?: return@withContext null
        parseMedia(media, detail = true)
    }

    /** Live favourite bit for one title — drain compares before ToggleFavourite. */
    suspend fun isFavourite(accessToken: String, animeId: Int): Boolean? = withContext(Dispatchers.IO) {
        isFavourites(accessToken, listOf(animeId))[animeId]
    }

    /**
     * Batched favourite probes. One GraphQL round-trip for the pending drain
     * instead of serial Media lookups that crawl Sync · N under rate limits.
     */
    suspend fun isFavourites(
        accessToken: String,
        animeIds: List<Int>,
    ): Map<Int, Boolean> = withContext(Dispatchers.IO) {
        val ids = animeIds.distinct().filter { it > 0 }
        if (ids.isEmpty()) return@withContext emptyMap()
        buildMap {
            for (chunk in ids.chunked(20)) {
                val aliases = chunk.mapIndexed { index, id ->
                    "m$index: Media(id: $id, type: ANIME) { id isFavourite }"
                }.joinToString("\n")
                val body = execute(
                    JSONObject().put("query", "query {\n$aliases\n}").toString(),
                    accessToken,
                )
                val data = JSONObject(body).optJSONObject("data") ?: continue
                for (index in chunk.indices) {
                    val media = data.optJSONObject("m$index") ?: continue
                    val id = media.optInt("id", 0)
                    if (id <= 0) continue
                    put(id, media.optBoolean("isFavourite", false))
                }
            }
        }
    }

    /** AniList favourite toggle. Throws when the request fails. */
    suspend fun toggleFavourite(accessToken: String, animeId: Int) = withContext(Dispatchers.IO) {
        val graphql = """
            mutation (${'$'}id: Int) {
              ToggleFavourite(animeId: ${'$'}id) {
                anime { nodes { id } }
              }
            }
        """.trimIndent()
        val payload = JSONObject()
            .put("query", graphql)
            .put("variables", JSONObject().put("id", animeId))
            .toString()
        val body = execute(payload, accessToken)
        val errors = JSONObject(body).optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            val message = errors.optJSONObject(0)?.optString("message").orEmpty()
            throw IllegalStateException(message.ifBlank { "Could not update favourite" })
        }
        // Heart flipped — drop every favourites shelf so MySpace reloads live.
        cache?.invalidatePrefix("favourites:")
    }

    /**
     * Viewer favourites shelf. Stale-while-revalidate like MediaList — cold /
     * airplane must paint last-good posters, not an empty "No favourites" wall.
     */
    suspend fun favourites(
        accessToken: String,
        userId: Int = 0,
        forceRefresh: Boolean = false,
    ): List<AnimeSummary> = withContext(Dispatchers.IO) {
        // Never alias under favourites:v1:0 — that leaks across AniList accounts.
        // Offline callers must pass the stored auth userId (see favouritesLookupUserId).
        val key = favouritesCacheKey(userId)
        // Capture before fresh get() deletes an expired disk body.
        val staleBody = cache?.getStale(key)
        if (forceRefresh) {
            cache?.invalidate(key)
        } else {
            cache?.get(key, AniListCache.TTL_LIST_MS)?.let { cached ->
                return@withContext parseFavouritesBody(cached) { parseMedia(it) }
            }
        }
        val graphql = """
            query {
              Viewer {
                favourites {
                  anime(page: 1, perPage: 25) {
                    nodes {
                      id
                      type
                      title { romaji english }
                      coverImage { extraLarge large }
                      bannerImage
                      genres
                      format
                      episodes
                      averageScore
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val payload = JSONObject().put("query", graphql).toString()
        val body = runCatching { execute(payload, accessToken) }.getOrElse {
            return@withContext favouritesResolveFromCacheOrLive(
                live = Result.failure(it),
                cached = staleBody?.let { raw -> parseFavouritesBody(raw) { parseMedia(it) } },
            )
        }
        cache?.put(key, body)
        parseFavouritesBody(body) { parseMedia(it) }
    }

    private suspend fun queryMedia(
        cacheKey: String,
        ttlMs: Long,
        graphql: String,
        variables: Map<String, Any>,
        forceRefresh: Boolean = false,
    ): List<AnimeSummary> = withContext(Dispatchers.IO) {
        if (forceRefresh) {
            cache?.invalidate(cacheKey)
        } else {
            cache?.getList(cacheKey, ttlMs) { arr ->
                buildList {
                    for (i in 0 until arr.length()) add(parseMedia(arr.getJSONObject(i)))
                }
            }?.let { return@withContext it }
        }

        val payload = JSONObject()
            .put("query", graphql)
            .put("variables", JSONObject(variables))
            .toString()
        val body = try {
            execute(payload, accessToken = null)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Offline: paint the last good page instead of an error.
            cache?.getStale(cacheKey) ?: throw e
        }
        cache?.putList(cacheKey, body)
        val media = JSONObject(body)
            .getJSONObject("data")
            .getJSONObject("Page")
            .getJSONArray("media")
        buildList {
            for (i in 0 until media.length()) {
                add(parseMedia(media.getJSONObject(i)))
            }
        }
    }

    private suspend fun execute(
        payload: String,
        accessToken: String?,
        background: Boolean = false,
        allowPartial: Boolean = false,
    ): String {
        var attempt = 0
        var lastError: Exception? = null
        while (attempt < 3) {
            attempt++
            val attemptResult = pacer.run(background) {
                val requestBuilder = Request.Builder()
                    .url(ENDPOINT)
                    .post(payload.toRequestBody(jsonMedia))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                if (!accessToken.isNullOrBlank()) {
                    requestBuilder.header("Authorization", "Bearer $accessToken")
                }
                val request = requestBuilder.build()
                try {
                    http.newCall(request).await().use { response ->
                        val body = response.body?.string().orEmpty()
                        when {
                            response.code == 429 -> Attempt(
                                retryAfterSec = response.header("Retry-After")?.toLongOrNull()
                                    ?: (attempt * 2L),
                            )
                            response.code in 500..599 -> Attempt(
                                error = java.io.IOException(friendlyFailure("HTTP ${response.code}")),
                            )
                            response.code == 401 -> Attempt(
                                error = IllegalStateException(
                                    "AniList link expired — unlink and link it again",
                                ),
                            )
                            response.code == 403 -> Attempt(
                                error = IllegalStateException(
                                    "AniList refused the request (HTTP 403)",
                                ),
                            )
                            !response.isSuccessful -> Attempt(
                                error = IllegalStateException(
                                    friendlyFailure("HTTP ${response.code}"),
                                ),
                            )
                            else -> {
                                val err = JSONObject(body).optJSONArray("errors")
                                val partial = allowPartial &&
                                    JSONObject(body).optJSONObject("data") != null
                                if (err != null && err.length() > 0 && !partial) {
                                    Attempt(
                                        error = IllegalStateException(
                                            err.optJSONObject(0)?.optString("message")
                                                ?: "AniList GraphQL error",
                                        ),
                                    )
                                } else {
                                    Attempt(body = body)
                                }
                            }
                        }
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    Attempt(error = e)
                }
            }
            when {
                attemptResult.body != null -> return attemptResult.body
                attemptResult.retryAfterSec != null -> {
                    lastError = IllegalStateException(friendlyFailure("AniList rate limited"))
                    val penalty = attemptResult.retryAfterSec.coerceIn(1L, 30L) * 1000L
                    pacer.penalize(penalty)
                    delay(penalty)
                }
                attemptResult.error is java.io.IOException && attempt < 3 -> {
                    lastError = attemptResult.error
                    delay(attempt * 400L)
                }
                else -> throw attemptResult.error
                    ?: lastError
                    ?: IllegalStateException("AniList request failed")
            }
        }
        throw lastError ?: IllegalStateException("AniList request failed")
    }

    private data class Attempt(
        val body: String? = null,
        val retryAfterSec: Long? = null,
        val error: Exception? = null,
    )

    private fun JSONArray?.toPeople(): List<AnimePerson> {
        if (this == null) return emptyList()
        return toObjectList().mapNotNull { edge ->
            val node = edge.optJSONObject("node") ?: return@mapNotNull null
            val name = node.optJSONObject("name")?.nullableString("full") ?: return@mapNotNull null
            // Characters carry their Japanese voice actor; staff edges have none.
            val actor = edge.optJSONArray("voiceActors")?.optJSONObject(0)
            AnimePerson(
                id = node.optInt("id"),
                name = name,
                imageUrl = node.optJSONObject("image")?.nullableString("large"),
                role = edge.nullableString("role"),
                voiceActor = actor?.optJSONObject("name")?.nullableString("full"),
                voiceActorImageUrl = actor?.optJSONObject("image")?.nullableString("large"),
            )
        }
    }

    private fun parseMedia(item: JSONObject, detail: Boolean = false): AnimeSummary {
        val titles = item.getJSONObject("title")
        val romaji = titles.nullableString("romaji")
        val english = titles.nullableString("english")
        val native = titles.nullableString("native")
        val title = english ?: romaji ?: "Anime #${item.getInt("id")}"
        val genres = item.optJSONArray("genres")?.toStringList().orEmpty()
        val tags = if (detail) {
            item.optJSONArray("tags")
                ?.toObjectList()
                ?.mapNotNull { tag ->
                    if (tag.optBoolean("isMediaSpoiler")) return@mapNotNull null
                    if (tag.optInt("rank") < 60) return@mapNotNull null
                    tag.nullableString("name")
                }
                ?.distinct()
                ?.take(16)
                .orEmpty()
        } else {
            emptyList()
        }
        val studios = item.optJSONObject("studios")
            ?.optJSONArray("nodes")
            ?.toObjectList()
            ?.mapNotNull { it.nullableString("name") }
            .orEmpty()
        val trailerObj = item.optJSONObject("trailer")
        val trailer = trailerObj?.nullableString("id")?.let { tid ->
            AnimeTrailer(
                id = tid,
                site = trailerObj.optString("site", "youtube"),
                thumbnailUrl = trailerObj.nullableString("thumbnail"),
            )
        }
        val links = item.optJSONArray("externalLinks")
            ?.toObjectList()
            ?.mapNotNull { link ->
                val site = link.nullableString("site") ?: return@mapNotNull null
                val url = link.nullableString("url") ?: return@mapNotNull null
                AnimeExternalLink(site = site, url = url)
            }
            .orEmpty()
            .distinctBy { it.site.lowercase() }
            .take(8)
        val relations = if (detail) {
            item.optJSONObject("relations")
                ?.optJSONArray("edges")
                ?.toObjectList()
                ?.mapNotNull { edge ->
                    val node = edge.optJSONObject("node") ?: return@mapNotNull null
                    if (node.optString("type") != "ANIME") return@mapNotNull null
                    val nodeTitles = node.optJSONObject("title")
                    val relTitle = nodeTitles?.nullableString("english")
                        ?: nodeTitles?.nullableString("romaji")
                        ?: return@mapNotNull null
                    AnimeRelation(
                        id = node.getInt("id"),
                        title = relTitle,
                        coverImageUrl = node.optJSONObject("coverImage")?.let { cover ->
                            cover.nullableString("extraLarge") ?: cover.nullableString("large")
                        },
                        relationType = edge.optString("relationType", "RELATED")
                            .replace('_', ' ')
                            .lowercase()
                            .replaceFirstChar { it.titlecase() },
                        format = node.nullableString("format"),
                        episodes = node.nullableInt("episodes"),
                        season = node.nullableString("season"),
                        seasonYear = node.nullableInt("seasonYear"),
                    )
                }
                .orEmpty()
                .distinctBy { it.id }
                .take(24)
        } else {
            emptyList()
        }
        val streaming = if (detail) {
            item.optJSONArray("streamingEpisodes")
                ?.toObjectList()
                ?.mapNotNull { row ->
                    val epTitle = row.nullableString("title") ?: return@mapNotNull null
                    AnimeStreamingEpisode(
                        title = epTitle,
                        thumbnailUrl = row.nullableString("thumbnail"),
                        url = row.nullableString("url"),
                        site = row.nullableString("site"),
                    )
                }
                .orEmpty()
        } else {
            emptyList()
        }
        val characters = if (detail) {
            item.optJSONObject("characters")?.optJSONArray("edges").toPeople()
        } else {
            emptyList()
        }
        val staff = if (detail) {
            item.optJSONObject("staff")?.optJSONArray("edges").toPeople()
        } else {
            emptyList()
        }
        val nextAiring = if (detail) {
            item.optJSONObject("nextAiringEpisode")?.let { next ->
                val episode = next.optInt("episode")
                val at = next.optLong("airingAt")
                if (episode > 0 && at > 0L) NextAiring(episode, at) else null
            }
        } else {
            null
        }
        val upcomingAiring = if (detail) {
            val now = System.currentTimeMillis() / 1000L
            item.optJSONObject("airingSchedule")
                ?.optJSONArray("nodes")
                ?.toObjectList()
                ?.mapNotNull { node ->
                    val episode = node.optInt("episode")
                    val at = node.optLong("airingAt")
                    if (episode > 0 && at > now) NextAiring(episode, at) else null
                }
                .orEmpty()
                .distinctBy { it.episode }
                .sortedBy { it.airingAtEpochSec }
        } else {
            emptyList()
        }
        val listState = if (detail) {
            item.optJSONObject("mediaListEntry")?.let { entry ->
                val entryStatus = entry.nullableString("status") ?: return@let null
                val score = if (entry.has("score") && !entry.isNull("score")) {
                    entry.optDouble("score").toInt()
                } else {
                    0
                }
                AnimeListState(
                    status = entryStatus,
                    progress = entry.optInt("progress"),
                    score = score.coerceIn(0, 100),
                )
            }
        } else {
            null
        }
        val favourites = if (detail) item.nullableInt("favourites") else null
        val scoreDistribution = if (detail) {
            item.optJSONObject("stats")
                ?.optJSONArray("scoreDistribution")
                ?.toObjectList()
                ?.mapNotNull { row ->
                    val score = row.optInt("score")
                    val amount = row.optInt("amount")
                    if (amount <= 0) null else ScoreBucket(score, amount)
                }
                .orEmpty()
        } else {
            emptyList()
        }
        val rankings = if (detail) {
            item.optJSONArray("rankings")
                ?.toObjectList()
                ?.mapNotNull { row ->
                    val rank = row.optInt("rank")
                    if (rank <= 0) return@mapNotNull null
                    MediaRank(
                        rank = rank,
                        type = row.optString("type"),
                        context = row.optString("context"),
                        season = row.nullableString("season"),
                        year = row.nullableInt("year"),
                        allTime = row.optBoolean("allTime", false),
                    )
                }
                .orEmpty()
                .take(6)
        } else {
            emptyList()
        }
        val recommendations = if (detail) {
            item.optJSONObject("recommendations")
                ?.optJSONArray("nodes")
                ?.toObjectList()
                ?.mapNotNull { node ->
                    val media = node.optJSONObject("mediaRecommendation") ?: return@mapNotNull null
                    if (media.optString("type").let { it.isNotEmpty() && it != "ANIME" }) return@mapNotNull null
                    if (media.optJSONObject("title") == null) return@mapNotNull null
                    parseMedia(media)
                }
                .orEmpty()
                .distinctBy { it.id }
                .take(12)
        } else {
            emptyList()
        }
        return AnimeSummary(
            id = item.getInt("id"),
            title = title,
            coverImageUrl = item.optJSONObject("coverImage")?.let { cover ->
                cover.nullableString("extraLarge") ?: cover.nullableString("large")
            },
            bannerImageUrl = item.nullableString("bannerImage"),
            episodes = item.nullableInt("episodes"),
            format = item.nullableString("format"),
            averageScore = item.nullableInt("averageScore"),
            description = item.nullableString("description")
                ?.replace(Regex("<[^>]+>"), " ")
                ?.let(::plainSynopsis),
            romajiTitle = romaji?.takeIf { it != title },
            nativeTitle = native?.takeIf { it != title && it != romaji },
            synonyms = item.optJSONArray("synonyms")?.toStringList().orEmpty().take(8),
            malId = item.nullableInt("idMal"),
            status = item.nullableString("status"),
            season = item.nullableString("season"),
            seasonYear = item.nullableInt("seasonYear"),
            startDay = item.optJSONObject("startDate")?.nullableInt("day"),
            startMonth = item.optJSONObject("startDate")?.nullableInt("month"),
            startYear = item.optJSONObject("startDate")?.nullableInt("year"),
            endDay = item.optJSONObject("endDate")?.nullableInt("day"),
            endMonth = item.optJSONObject("endDate")?.nullableInt("month"),
            endYear = item.optJSONObject("endDate")?.nullableInt("year"),
            durationMinutes = item.nullableInt("duration"),
            popularity = item.nullableInt("popularity"),
            genres = genres,
            tags = tags,
            studios = studios,
            trailer = trailer,
            externalLinks = links,
            relations = relations,
            streamingEpisodes = streaming,
            characters = characters,
            staff = staff,
            recommendations = recommendations,
            nextAiring = nextAiring,
            upcomingAiring = upcomingAiring,
            favourites = favourites,
            scoreDistribution = scoreDistribution,
            rankings = rankings,
            listState = listState,
            isFavourite = item.optBoolean("isFavourite", false),
            detailLoaded = detail,
        )
    }

    private companion object {
        const val ENDPOINT = "https://graphql.anilist.co"

        fun JSONObject.nullableString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            return getString(key).takeIf { it.isNotBlank() }
        }

        fun JSONObject.nullableInt(key: String): Int? {
            if (!has(key) || isNull(key)) return null
            return getInt(key)
        }

        fun JSONArray.toStringList(): List<String> = buildList {
            for (i in 0 until length()) {
                optString(i)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }

        fun JSONArray.toObjectList(): List<JSONObject> = buildList {
            for (i in 0 until length()) {
                optJSONObject(i)?.let { add(it) }
            }
        }
    }
}

/** Disk/memory key for the authenticated MediaList Collection body. */
internal fun mediaListCacheKey(userId: Int): String = "mediaList:v1:$userId"

/** Disk key for Viewer favourites — scoped per AniList user like MediaList. */
internal fun favouritesCacheKey(userId: Int): String =
    "favourites:v1:${userId.coerceAtLeast(0)}"

/**
 * Parse Viewer.favourites.anime.nodes from a cached or live GraphQL body.
 * Empty / malformed → emptyList (never throw into MySpace).
 */
internal fun parseFavouritesBody(
    body: String,
    parseNode: (JSONObject) -> AnimeSummary?,
): List<AnimeSummary> {
    val nodes = JSONObject(body)
        .optJSONObject("data")
        ?.optJSONObject("Viewer")
        ?.optJSONObject("favourites")
        ?.optJSONObject("anime")
        ?.optJSONArray("nodes")
        ?: return emptyList()
    val out = ArrayList<AnimeSummary>(nodes.length())
    for (i in 0 until nodes.length()) {
        val node = nodes.optJSONObject(i) ?: continue
        if (node.optJSONObject("title") == null) continue
        parseNode(node)?.let { out += it }
    }
    return out
}

/** Prefer live; on network miss return cached shelf (possibly empty). */
internal fun favouritesResolveFromCacheOrLive(
    live: Result<List<AnimeSummary>>,
    cached: List<AnimeSummary>?,
): List<AnimeSummary> = live.getOrNull() ?: cached.orEmpty()

/**
 * Offline favourites key — prefer a live Viewer id, else the encrypted
 * auth-store userId. Never fall back to a shared 0 key (cross-account leak).
 */
internal fun favouritesLookupUserId(liveUserId: Int, storedUserId: Int): Int = when {
    liveUserId > 0 -> liveUserId
    storedUserId > 0 -> storedUserId
    else -> 0
}

/** `data.Viewer.statistics.anime.genres` → (genre, count), blanks dropped. */
internal fun parseViewerTopGenres(root: JSONObject): List<Pair<String, Int>> {
    val arr = root.optJSONObject("data")?.optJSONObject("Viewer")
        ?.optJSONObject("statistics")?.optJSONObject("anime")?.optJSONArray("genres")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val g = arr.optJSONObject(i) ?: continue
            val name = g.optString("genre").trim()
            if (name.isNotEmpty() && name != "null") add(name to g.optInt("count"))
        }
    }
}
