// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tmdb

import org.json.JSONArray
import org.json.JSONObject

/** One credit on a TMDB person, cast or crew, merged per title. */
data class TmdbPersonCredit(
    val tmdbId: Int,
    val movie: Boolean,
    val title: String,
    val year: Int?,
    /** Character for cast, job(s) for crew. */
    val role: String,
    /** "Acting" for cast, else the crew department. */
    val department: String,
    val episodeCount: Int?,
    val posterUrl: String?,
    val popularity: Double,
    /** Animation from Japan; only these can be in AniFuse. */
    val anime: Boolean,
    /** AniList id when this title is in the anime index. */
    val anilistId: Int?,
)

data class TmdbPersonLink(val label: String, val detail: String, val url: String)

/** Full TMDB person: profile, facts, external ids, photos and every credit. */
data class TmdbPersonFull(
    val id: Int,
    val name: String,
    val biography: String?,
    val birthday: String?,
    val deathday: String?,
    val placeOfBirth: String?,
    val department: String?,
    val alsoKnownAs: List<String>,
    val photoUrl: String?,
    val photos: List<String>,
    val links: List<TmdbPersonLink>,
    val credits: List<TmdbPersonCredit>,
)

/**
 * Pure parser for `person/{id}?append_to_response=combined_credits,external_ids,images`.
 * [anilistFor] maps a TMDB title (id, movie) to an AniList id, or null.
 */
fun parseTmdbPerson(json: JSONObject, anilistFor: (Int, Boolean) -> Int?): TmdbPersonFull? {
    val id = json.optInt("id", 0).takeIf { it > 0 } ?: return null
    val name = json.optString("name").trim().takeIf { it.isNotEmpty() } ?: return null
    val aliases = ArrayList<String>()
    json.optJSONArray("also_known_as")?.let { list ->
        for (i in 0 until list.length()) {
            val alias = list.optString(i).trim()
            if (alias.isNotEmpty() && alias != name && alias !in aliases) aliases += alias
        }
    }
    val photos = ArrayList<String>()
    json.optJSONObject("images")?.optJSONArray("profiles")?.let { list ->
        for (i in 0 until list.length()) {
            val url = imageUrl(list.optJSONObject(i)?.optString("file_path"), "w342") ?: continue
            if (url !in photos) photos += url
            if (photos.size >= 24) break
        }
    }
    val credits = json.optJSONObject("combined_credits")
    return TmdbPersonFull(
        id = id,
        name = name,
        biography = json.optString("biography").trim().takeIf { it.isNotEmpty() && it != "null" },
        birthday = json.optString("birthday").trim().takeIf { it.length >= 10 && it != "null" },
        deathday = json.optString("deathday").trim().takeIf { it.length >= 10 && it != "null" },
        placeOfBirth = json.optString("place_of_birth").trim().takeIf { it.isNotEmpty() && it != "null" },
        department = json.optString("known_for_department").trim().takeIf { it.isNotEmpty() && it != "null" },
        alsoKnownAs = aliases,
        photoUrl = imageUrl(json.optString("profile_path"), "w342"),
        photos = photos,
        links = tmdbPersonLinks(json.optJSONObject("external_ids"), json.optString("homepage"), id),
        credits = mergeTmdbCredits(credits?.optJSONArray("cast"), credits?.optJSONArray("crew"), anilistFor),
    )
}

/** External ids -> social and reference link-outs. Never a streaming link. */
fun tmdbPersonLinks(ids: JSONObject?, homepage: String?, tmdbId: Int): List<TmdbPersonLink> {
    val out = ArrayList<TmdbPersonLink>()
    fun id(key: String): String? = ids?.optString(key)?.trim()?.takeIf {
        it.isNotEmpty() && it != "null" && Regex("^[A-Za-z0-9_.]{1,60}$").matches(it)
    }
    homepage?.trim()?.takeIf { it.startsWith("https://") }?.let {
        out += TmdbPersonLink("Website", it.substringAfter("://").substringBefore('/').removePrefix("www."), it)
    }
    id("instagram_id")?.let { out += TmdbPersonLink("Instagram", "@$it", "https://www.instagram.com/$it") }
    id("twitter_id")?.let { out += TmdbPersonLink("X", "@$it", "https://x.com/$it") }
    id("tiktok_id")?.let { out += TmdbPersonLink("TikTok", "@$it", "https://www.tiktok.com/@$it") }
    id("youtube_id")?.let { out += TmdbPersonLink("YouTube", it, "https://www.youtube.com/@$it") }
    id("imdb_id")?.let { out += TmdbPersonLink("IMDb", it, "https://www.imdb.com/name/$it") }
    id("wikidata_id")?.let { out += TmdbPersonLink("Wikidata", it, "https://www.wikidata.org/wiki/$it") }
    if (tmdbId > 0) out += TmdbPersonLink("TMDB", "Profile and full credits", "https://www.themoviedb.org/person/$tmdbId")
    return out
}

/** Cast and crew rows merged per title and department, newest first. */
fun mergeTmdbCredits(
    cast: JSONArray?,
    crew: JSONArray?,
    anilistFor: (Int, Boolean) -> Int?,
): List<TmdbPersonCredit> {
    data class Key(val id: Int, val movie: Boolean, val department: String)
    val merged = LinkedHashMap<Key, TmdbPersonCredit>()
    fun take(item: JSONObject, acting: Boolean) {
        val tmdbId = item.optInt("id", 0).takeIf { it > 0 } ?: return
        val type = item.optString("media_type")
        if (type != "movie" && type != "tv") return
        val movie = type == "movie"
        val title = (if (movie) item.optString("title") else item.optString("name")).trim()
        if (title.isEmpty()) return
        val department = if (acting) "Acting" else item.optString("department").trim().ifEmpty { "Crew" }
        val role = (if (acting) item.optString("character") else item.optString("job")).trim()
            .takeIf { it != "null" }.orEmpty()
        val date = (if (movie) item.optString("release_date") else item.optString("first_air_date")).trim()
        val year = date.take(4).toIntOrNull()?.takeIf { it in 1880..2100 }
        val genres = item.optJSONArray("genre_ids")
        val animation = genres != null && (0 until genres.length()).any { genres.optInt(it) == 16 }
        val japanese = item.optString("original_language") == "ja" ||
            item.optJSONArray("origin_country")?.let { c -> (0 until c.length()).any { c.optString(it) == "JP" } } == true
        val episodes = item.optInt("episode_count", 0).takeIf { it > 0 }
        val key = Key(tmdbId, movie, department)
        val prev = merged[key]
        if (prev != null) {
            val roles = (prev.role.split(" / ") + role).filter { it.isNotBlank() }.distinct()
            merged[key] = prev.copy(
                role = roles.joinToString(" / "),
                episodeCount = listOfNotNull(prev.episodeCount, episodes).sum().takeIf { it > 0 },
            )
            return
        }
        merged[key] = TmdbPersonCredit(
            tmdbId = tmdbId,
            movie = movie,
            title = title,
            year = year,
            role = role,
            department = department,
            episodeCount = episodes,
            posterUrl = imageUrl(item.optString("poster_path"), "w185"),
            popularity = item.optDouble("popularity", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            anime = animation && japanese,
            anilistId = anilistFor(tmdbId, movie),
        )
    }
    if (cast != null) for (i in 0 until cast.length()) cast.optJSONObject(i)?.let { take(it, true) }
    if (crew != null) for (i in 0 until crew.length()) crew.optJSONObject(i)?.let { take(it, false) }
    return merged.values.sortedWith(
        compareByDescending<TmdbPersonCredit> { it.year ?: Int.MIN_VALUE }.thenByDescending { it.popularity },
    )
}

/** Top credits by popularity, one per title, for "Known for". */
fun tmdbKnownFor(credits: List<TmdbPersonCredit>, cap: Int = 10): List<TmdbPersonCredit> =
    credits.sortedByDescending { it.popularity }.distinctBy { it.tmdbId to it.movie }.take(cap)

/** Departments present, Acting first, then by credit count. */
fun tmdbDepartments(credits: List<TmdbPersonCredit>): List<String> =
    credits.groupingBy { it.department }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.key == "Acting" }.thenByDescending { it.value })
        .map { it.key }

/** `search/person` rows: id, name, department; first [cap] only. */
fun parseTmdbPersonSearch(body: String?, cap: Int = 5): List<Triple<Int, String, String?>> {
    val rows = runCatching { JSONObject(body ?: return emptyList()).optJSONArray("results") }.getOrNull()
        ?: return emptyList()
    val out = ArrayList<Triple<Int, String, String?>>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("id", 0).takeIf { it > 0 } ?: continue
        val name = row.optString("name").trim().takeIf { it.isNotEmpty() } ?: continue
        out += Triple(id, name, row.optString("known_for_department").trim().takeIf { it.isNotEmpty() })
        if (out.size >= cap) break
    }
    return out
}

/** Cache codec: the raw TMDB body is stored and re-parsed, so only this marker is needed. */
internal const val TMDB_PERSON_CACHE = "pfull1_"

/** Keeps only the fields [parseTmdbPerson] reads, so the disk cache stays small. */
fun slimTmdbPersonBody(json: JSONObject): JSONObject {
    val out = JSONObject()
    listOf("id", "name", "biography", "birthday", "deathday", "place_of_birth", "known_for_department", "profile_path", "homepage")
        .forEach { key -> if (json.has(key)) out.put(key, json.opt(key)) }
    json.optJSONArray("also_known_as")?.let { out.put("also_known_as", it) }
    json.optJSONObject("external_ids")?.let { out.put("external_ids", it) }
    json.optJSONObject("images")?.optJSONArray("profiles")?.let { profiles ->
        val slim = JSONArray()
        for (i in 0 until minOf(profiles.length(), 24)) {
            profiles.optJSONObject(i)?.optString("file_path")?.let { slim.put(JSONObject().put("file_path", it)) }
        }
        out.put("images", JSONObject().put("profiles", slim))
    }
    val keep = listOf(
        "id", "media_type", "title", "name", "character", "job", "department", "release_date",
        "first_air_date", "episode_count", "poster_path", "popularity", "genre_ids", "original_language", "origin_country",
    )
    fun slimList(list: JSONArray?): JSONArray {
        val arr = JSONArray()
        if (list == null) return arr
        for (i in 0 until minOf(list.length(), 400)) {
            val row = list.optJSONObject(i) ?: continue
            val o = JSONObject()
            keep.forEach { k -> if (row.has(k)) o.put(k, row.opt(k)) }
            arr.put(o)
        }
        return arr
    }
    json.optJSONObject("combined_credits")?.let { credits ->
        out.put(
            "combined_credits",
            JSONObject()
                .put("cast", slimList(credits.optJSONArray("cast")))
                .put("crew", slimList(credits.optJSONArray("crew"))),
        )
    }
    return out
}
