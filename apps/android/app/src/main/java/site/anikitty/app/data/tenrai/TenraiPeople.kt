// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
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
)

internal object TenraiPeople {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private const val SEARCH_TTL_MS = 5 * 60 * 1000L
    private val people = ConcurrentHashMap<Int, Pair<Long, TenraiPersonFull>>()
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
            val rows = runCatching { JSONObject(body).optJSONArray("data") }
                .getOrNull() ?: return@withContext emptyList()
            val out = ArrayList<TenraiPersonSummary>(rows.length())
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val malId = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                val name = row.optString("name").trim()
                if (name.isEmpty()) continue
                out += TenraiPersonSummary(
                    malId = malId,
                    name = name,
                    imageUrl = personImage(row),
                    favorites = row.optInt("favorites", 0).takeIf { it > 0 },
                    birthday = row.optString("birthday").trim()
                        .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                )
            }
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
            val rows = runCatching { JSONObject(body).optJSONArray("data") }
                .getOrNull() ?: return@withContext emptyList()
            val out = ArrayList<TenraiPersonSummary>(rows.length())
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val malId = row.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                val name = row.optString("name").trim()
                if (name.isEmpty()) continue
                out += TenraiPersonSummary(
                    malId = malId,
                    name = name,
                    imageUrl = personImage(row),
                    favorites = row.optInt("favorites", 0).takeIf { it > 0 },
                    birthday = row.optString("birthday").trim()
                        .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                )
            }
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
            val roles = ArrayList<TenraiVoiceRole>()
            data.optJSONArray("voices")?.let { voices ->
                for (i in 0 until voices.length()) {
                    val row = voices.optJSONObject(i) ?: continue
                    val anime = row.optJSONObject("anime") ?: continue
                    val animeMalId = anime.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                    val title = anime.optString("title").trim()
                    if (title.isEmpty()) continue
                    roles += TenraiVoiceRole(
                        animeMalId = animeMalId,
                        animeTitle = title,
                        animeImageUrl = anime.optJSONObject("images")
                            ?.optJSONObject("jpg")
                            ?.optString("large_image_url")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() },
                        characterName = row.optJSONObject("character")
                            ?.optString("name")
                            ?.trim()
                            .orEmpty(),
                        characterImageUrl = row.optJSONObject("character")
                            ?.optJSONObject("images")
                            ?.optJSONObject("jpg")
                            ?.optString("image_url")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() },
                        role = row.optString("role").trim().takeIf { it.isNotEmpty() },
                    )
                }
            }
            val alternate = ArrayList<String>()
            data.optJSONArray("alternate_names")?.let { names ->
                for (i in 0 until names.length()) {
                    val name = names.optString(i).trim()
                    if (name.isNotEmpty()) alternate += name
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
                    val position = row.optString("position").trim()
                    if (position.isEmpty()) continue
                    staffRoles += TenraiStaffRole(
                        animeMalId = animeMalId,
                        animeTitle = title,
                        animeImageUrl = anime.optJSONObject("images")
                            ?.optJSONObject("jpg")
                            ?.optString("large_image_url")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() },
                        position = position,
                    )
                }
            }
            val parsed = TenraiPersonFull(
                malId = data.optInt("mal_id", malId),
                name = data.optString("name").trim().ifEmpty { "Voice actor" },
                imageUrl = personImage(data),
                alternateNames = alternate,
                birthday = data.optString("birthday").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                favorites = data.optInt("favorites", 0).takeIf { it > 0 },
                about = data.optString("about").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                roles = roles,
                staffRoles = staffRoles,
            )
            people[malId] = System.currentTimeMillis() to parsed
            parsed
        }
    }

    private fun personImage(row: JSONObject): String? =
        row.optJSONObject("images")
            ?.optJSONObject("jpg")
            ?.optString("image_url")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun get(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        return runCatching {
            PlaybackHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        }.getOrNull()
    }

    private fun encode(text: String): String =
        java.net.URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")
}
