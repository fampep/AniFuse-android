// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

/**
 * MAL-only catalogue filters (studio, age rating, source material, dub
 * language) on the public `/anime` search. Returns MAL ids in Tenrai's order;
 * the caller maps them to AniList titles as the other Tenrai shelves do.
 */
internal data class TenraiCatalogQuery(
    /** Typed title text (2+ characters); MAL matches English, romaji and synonyms. */
    val q: String? = null,
    val genre: String? = null,
    /** More genres, all required (MAL `genres=` takes a comma list). */
    val extraGenres: List<String> = emptyList(),
    val year: Int? = null,
    /** Year range (start date between Jan 1 [yearFrom] and Dec 31 [yearTo]). */
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val season: String? = null,
    val format: String? = null,
    val status: String? = null,
    /** AniList scale (0–100); sent to MAL as 0–10. */
    val minScore: Int? = null,
    val studioId: Int? = null,
    val rating: String? = null,
    val source: String? = null,
    val dub: String? = null,
    /** AniList sort key, mapped to MAL's order_by. */
    val sort: String = "POPULARITY_DESC",
)

/** Well-known studios with their MAL producer ids (checked against Tenrai). */
internal val TENRAI_STUDIOS: List<Pair<String, Int>> = listOf(
    "MAPPA" to 569,
    "Madhouse" to 11,
    "Bones" to 4,
    "Kyoto Animation" to 2,
    "ufotable" to 43,
    "Wit Studio" to 858,
    "Production I.G" to 10,
    "CloverWorks" to 1835,
    "A-1 Pictures" to 56,
    "Trigger" to 803,
    "Sunrise" to 14,
    "David Production" to 287,
)

/** label -> MAL `rating` value. Rx is never offered. */
internal val TENRAI_RATINGS: List<Pair<String, String>> = listOf(
    "All ages" to "g",
    "Children" to "pg",
    "PG-13" to "pg13",
    "17+" to "r17",
)

internal val TENRAI_SOURCES: List<Pair<String, String>> = listOf(
    "Original" to "original",
    "Manga" to "manga",
    "Light novel" to "light_novel",
    "Web manga" to "web_manga",
    "Novel" to "novel",
    "Visual novel" to "visual_novel",
    "Game" to "game",
)

internal val TENRAI_DUBS: List<Pair<String, String>> = listOf(
    "English" to "english",
    "Spanish" to "spanish",
    "Portuguese (BR)" to "portuguese_br",
    "German" to "german",
    "French" to "french",
    "Italian" to "italian",
)

/** Builds the `/anime` query string. Unknown values are dropped, never guessed. Pure, unit-tested. */
internal fun tenraiCatalogQueryString(
    query: TenraiCatalogQuery,
    genreId: Int?,
    page: Int = 1,
    limit: Int = 24,
    extraGenreIds: List<Int> = emptyList(),
): String {
    fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
    val parts = ArrayList<String>()
    query.q?.trim()?.takeIf { it.length >= 2 }?.let { parts += "q=${enc(it)}" }
    (listOfNotNull(genreId) + extraGenreIds).filter { it > 0 }.distinct().takeIf { it.isNotEmpty() }
        ?.let { ids -> parts += "genres=" + ids.joinToString(",") }
    query.studioId?.takeIf { it > 0 }?.let { parts += "producers=$it" }
    query.rating?.takeIf { value -> TENRAI_RATINGS.any { it.second == value } }?.let { parts += "rating=$it" }
    query.source?.takeIf { value -> TENRAI_SOURCES.any { it.second == value } }?.let { parts += "source=$it" }
    query.dub?.takeIf { value -> TENRAI_DUBS.any { it.second == value } }?.let { parts += "voice_language=$it" }
    query.minScore?.takeIf { it in 1..100 }?.let { parts += "min_score=" + String.format(Locale.US, "%.1f", it / 10.0) }
    when (query.format?.uppercase(Locale.US)) {
        "TV" -> "tv"
        "MOVIE" -> "movie"
        "OVA" -> "ova"
        "ONA" -> "ona"
        "SPECIAL" -> "special"
        else -> null
    }?.let { parts += "type=$it" }
    when (query.status?.uppercase(Locale.US)) {
        "RELEASING" -> "airing"
        "FINISHED" -> "complete"
        "NOT_YET_RELEASED" -> "upcoming"
        else -> null
    }?.let { parts += "status=$it" }
    query.season?.lowercase(Locale.US)?.takeIf { it in setOf("winter", "spring", "summer", "fall") }
        ?.let { parts += "season=$it" }
    query.year?.takeIf { it in 1900..2100 }?.let { parts += if (query.season != null) "season_year=$it" else "year=$it" }
    if (query.year == null) {
        query.yearFrom?.takeIf { it in 1900..2100 }?.let { parts += "start_date=$it-01-01" }
        query.yearTo?.takeIf { it in 1900..2100 }?.let { parts += "end_date=$it-12-31" }
    }
    val (orderBy, direction) = when (query.sort) {
        "SCORE_DESC" -> "score" to "desc"
        "START_DATE_DESC" -> "start_date" to "desc"
        "ID_DESC" -> "mal_id" to "desc"
        "TRENDING_DESC" -> "members_gained_7d" to "desc"
        else -> "members" to "desc"
    }
    parts += "order_by=${enc(orderBy)}"
    parts += "sort=$direction"
    parts += "nulls=last"
    parts += "sfw"
    parts += "page=${page.coerceAtLeast(1)}"
    parts += "limit=${limit.coerceIn(1, 25)}"
    return parts.joinToString("&")
}

/** Parses a `/genres/anime` body into lower-case name -> id. Pure, unit-tested. */
internal fun parseTenraiGenres(body: String): Map<String, Int> {
    val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyMap()
    val out = HashMap<String, Int>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
        val name = row.optString("name").trim().lowercase(Locale.US).takeIf { it.isNotEmpty() } ?: continue
        out.putIfAbsent(name, id)
    }
    return out
}

internal object TenraiCatalog {
    private const val BASE = TENRAI_BASE
    @Volatile private var genres: Map<String, Int> = emptyMap()

    /** MAL ids for [query] (first page). Empty on any failure. Cancelling the caller cancels the request. */
    suspend fun search(query: TenraiCatalogQuery, page: Int = 1, limit: Int = 24): List<Int> =
        page(query, page, limit)?.ids.orEmpty()

    /** How many titles match (MAL `pagination.items.total`), or null when Tenrai cannot say. One small request. */
    suspend fun count(query: TenraiCatalogQuery): Int? = page(query, 1, 1)?.total

    private class CatalogPage(val ids: List<Int>, val total: Int?)

    private suspend fun page(query: TenraiCatalogQuery, page: Int, limit: Int): CatalogPage? {
        val names = listOfNotNull(query.genre) + query.extraGenres
        val resolved = withContext(Dispatchers.IO) { names.map { genreId(it) } }
        // An unknown genre is never guessed: no request, no matches.
        if (resolved.any { it == null }) return null
        val genreIds = resolved.filterNotNull()
        val genreId = genreIds.firstOrNull()
        val extra = genreIds.drop(1)
        val body = TenraiHttp.getStringAwait("$BASE/anime?" + tenraiCatalogQueryString(query, genreId, page, limit, extra))
            ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val rows = root.optJSONArray("data") ?: return null
        val ids = (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optInt("mal_id", 0)?.takeIf { id -> id > 0 } }
        val total = root.optJSONObject("pagination")?.optJSONObject("items")?.let { items ->
            if (items.has("total")) items.optInt("total", -1).takeIf { it >= 0 } else null
        }
        return CatalogPage(ids, total)
    }

    private fun genreId(name: String): Int? {
        if (genres.isEmpty()) {
            genres = TenraiHttp.getString("$BASE/genres/anime")?.let(::parseTenraiGenres).orEmpty()
        }
        val key = name.trim().lowercase(Locale.US)
        return genres[key] ?: genres[key.replace("-", " ")] ?: genres[key.replace(" ", "-")]
    }
}
