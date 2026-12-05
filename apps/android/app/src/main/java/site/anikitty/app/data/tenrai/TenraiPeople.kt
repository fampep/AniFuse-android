// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

internal data class TenraiPersonSummary(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val favorites: Int?,
    val birthday: String?,
)

internal data class TenraiVoiceRole(
    val animeMalId: Int,
    val animeTitle: String,
    val animeImageUrl: String?,
    val characterName: String,
    val characterImageUrl: String?,
    val role: String?,
    val characterMalId: Int = 0,
)

internal data class TenraiStaffRole(
    val animeMalId: Int,
    val animeTitle: String,
    val animeImageUrl: String?,
    val position: String,
)

internal data class TenraiPersonFull(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val alternateNames: List<String>,
    val birthday: String?,
    val favorites: Int?,
    val about: String?,
    val roles: List<TenraiVoiceRole>,
    val staffRoles: List<TenraiStaffRole> = emptyList(),
    /** Native name from family + given, e.g. "関智一"; null when the source has none. */
    val nativeName: String? = null,
    /** Agency or official site from the source, when it has one. */
    val websiteUrl: String? = null,
    /** Public profile page on the source site. */
    val profileUrl: String? = null,
)

/** Pure parser for a `people/{id}/full` data object. */
internal fun parseTenraiPerson(data: JSONObject, fallbackMalId: Int = 0): TenraiPersonFull {
    val roles = ArrayList<TenraiVoiceRole>()
    data.optJSONArray("voices")?.let { voices ->
        for (i in 0 until voices.length()) {
            val row = voices.optJSONObject(i) ?: continue
            val anime = row.optJSONObject("anime") ?: continue
            val animeMalId = anime.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
            val title = anime.optString("title").trim()
            if (title.isEmpty()) continue
            val character = row.optJSONObject("character")
            roles += TenraiVoiceRole(
                animeMalId = animeMalId,
                animeTitle = title,
                animeImageUrl = jpgImage(anime, "large_image_url") ?: jpgImage(anime, "image_url"),
                characterName = character?.optString("name")?.trim().orEmpty().cleanNull(),
                characterImageUrl = character?.let { jpgImage(it, "image_url") },
                role = row.optString("role").trim().cleanNull().takeIf { it.isNotEmpty() },
                characterMalId = character?.optInt("mal_id", 0)?.takeIf { it > 0 } ?: 0,
            )
        }
    }
    val alternate = ArrayList<String>()
    data.optJSONArray("alternate_names")?.let { names ->
        for (i in 0 until names.length()) {
            val name = names.optString(i).trim().cleanNull()
            if (name.isNotEmpty() && name !in alternate) alternate += name
        }
    }
    val staffRoles = ArrayList<TenraiStaffRole>()
    data.optJSONArray("anime")?.let { positions ->
        for (i in 0 until positions.length()) {
            val row = positions.optJSONObject(i) ?: continue
            val anime = row.optJSONObject("anime") ?: continue
            val animeMalId = anime.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
            val title = anime.optString("title").trim()
            if (title.isEmpty()) continue
            val position = row.optString("position").trim().cleanNull()
            if (position.isEmpty()) continue
            staffRoles += TenraiStaffRole(
                animeMalId = animeMalId,
                animeTitle = title,
                animeImageUrl = jpgImage(anime, "large_image_url") ?: jpgImage(anime, "image_url"),
                position = position,
            )
        }
    }
    val family = data.optString("family_name").trim().cleanNull()
    val given = data.optString("given_name").trim().cleanNull()
    return TenraiPersonFull(
        malId = data.optInt("mal_id", fallbackMalId).takeIf { it > 0 } ?: fallbackMalId,
        name = data.optString("name").trim().cleanNull().ifEmpty { "Person" },
        imageUrl = malHostedImage(jpgImage(data, "image_url")),
        alternateNames = alternate,
        birthday = data.optString("birthday").trim().cleanNull().takeIf { it.isNotEmpty() },
        favorites = data.optInt("favorites", 0).takeIf { it > 0 },
        about = data.optString("about").trim().cleanNull().takeIf { it.isNotEmpty() },
        roles = roles,
        staffRoles = staffRoles,
        nativeName = personNativeName(family, given),
        websiteUrl = data.optString("website_url").trim().cleanNull().takeIf { it.startsWith("https://") || it.startsWith("http://") },
        profileUrl = data.optString("url").trim().cleanNull().takeIf { it.startsWith("https://") },
    )
}

/** `people/{id}/pictures` -> image URLs, deduped, capped. */
internal fun parseTenraiPictures(body: String?, cap: Int = 24): List<String> {
    val rows = runCatching { JSONObject(body ?: return emptyList()).optJSONArray("data") }.getOrNull()
        ?: return emptyList()
    val out = ArrayList<String>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val jpg = row.optJSONObject("jpg")
        val url = (jpg?.optString("large_image_url")?.takeIf { it.startsWith("https://") }
            ?: jpg?.optString("image_url")?.takeIf { it.startsWith("https://") }
            ?: jpgImage(row, "image_url")) ?: continue
        if (url !in out) out += url
        if (out.size >= cap) break
    }
    return out
}

/** Family + given native names: "関" + "智一" -> "関智一"; Latin names keep a space. */
internal fun personNativeName(family: String?, given: String?): String? {
    val f = family?.trim().orEmpty()
    val g = given?.trim().orEmpty()
    if (f.isEmpty() && g.isEmpty()) return null
    val nonLatin = (f + g).any { Character.UnicodeScript.of(it.code).let { s -> s == Character.UnicodeScript.HAN || s == Character.UnicodeScript.HIRAGANA || s == Character.UnicodeScript.KATAKANA || s == Character.UnicodeScript.HANGUL } }
    return if (nonLatin) f + g else null
}

private fun jpgImage(row: JSONObject, key: String): String? =
    row.optJSONObject("images")
        ?.optJSONObject("jpg")
        ?.optString(key)
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.contains("questionmark") }

private fun String.cleanNull(): String = if (equals("null", ignoreCase = true)) "" else this

internal object TenraiPeople {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private const val SEARCH_TTL_MS = 5 * 60 * 1000L
    private val people = ConcurrentHashMap<Int, Pair<Long, TenraiPersonFull>>()
    private val pictures = ConcurrentHashMap<Int, Pair<Long, List<String>>>()
    private val searches = ConcurrentHashMap<String, Pair<Long, List<TenraiPersonSummary>>>()

    suspend fun search(query: String): List<TenraiPersonSummary> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val key = q.lowercase()
        searches[key]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= SEARCH_TTL_MS) return value
            searches.remove(key)
        }
        return withContext(Dispatchers.IO) {
            val body = get("$BASE/people?q=${encode(q)}&limit=25") ?: return@withContext emptyList()
            val out = parseSummaries(body)
            searches[key] = System.currentTimeMillis() to out
            out
        }
    }

    suspend fun top(limit: Int = 28): List<TenraiPersonSummary> {
        val key = "top:$limit"
        searches[key]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            searches.remove(key)
        }
        return withContext(Dispatchers.IO) {
            val body = get("$BASE/top/people?limit=$limit&page=1") ?: return@withContext emptyList()
            val out = parseSummaries(body)
            searches[key] = System.currentTimeMillis() to out
            out
        }
    }

    suspend fun full(malId: Int): TenraiPersonFull? {
        if (malId <= 0) return null
        people[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            people.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val body = get("$BASE/people/$malId/full") ?: return@withContext null
            val data = runCatching {
                JSONObject(body).optJSONObject("data")
            }.getOrNull() ?: return@withContext null
            val parsed = parseTenraiPerson(data, malId)
            people[malId] = System.currentTimeMillis() to parsed
            parsed
        }
    }

    /** Photo gallery; one call, cached a week by the HTTP layer and 6 h in memory. */
    suspend fun pictures(malId: Int): List<String> {
        if (malId <= 0) return emptyList()
        pictures[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            pictures.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val out = parseTenraiPictures(get("$BASE/people/$malId/pictures"))
            pictures[malId] = System.currentTimeMillis() to out
            out
        }
    }

    private fun parseSummaries(body: String): List<TenraiPersonSummary> {
        val rows = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        val out = ArrayList<TenraiPersonSummary>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val malId = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
            val name = row.optString("name").trim()
            if (name.isEmpty()) continue
            out += TenraiPersonSummary(
                malId = malId,
                name = name,
                imageUrl = jpgImage(row, "image_url"),
                favorites = row.optInt("favorites", 0).takeIf { it > 0 },
                birthday = row.optString("birthday").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
            )
        }
        return out
    }

    private fun get(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        return runCatching {
            TenraiHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        }.getOrNull()
    }

    private fun encode(text: String): String =
        java.net.URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")
}
