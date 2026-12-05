// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

internal data class TenraiVoiceActor(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
)

internal data class TenraiCharacter(
    val name: String,
    val role: String?,
    val japaneseVoiceActor: TenraiVoiceActor?,
    val malId: Int = 0,
    /** Character art from MAL. */
    val imageUrl: String? = null,
    /** Every credited voice, by language ("Japanese", "English", "French"…). */
    val voices: List<TenraiDub> = emptyList(),
    val favorites: Int? = null,
) {
    fun voiceIn(language: String): TenraiVoiceActor? =
        voices.firstOrNull { it.language.equals(language, ignoreCase = true) }?.actor
}

/** One voice credit for a character in one dub language. */
internal data class TenraiDub(
    val language: String,
    val actor: TenraiVoiceActor,
)

/** Dub languages present in a cast, Japanese first, then by how many characters they cover. */
internal fun tenraiDubLanguages(characters: List<TenraiCharacter>): List<String> {
    val counts = LinkedHashMap<String, Int>()
    characters.forEach { character ->
        character.voices.map { it.language }.distinct().forEach { counts[it] = (counts[it] ?: 0) + 1 }
    }
    return counts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.key.equals("Japanese", true) }.thenByDescending { it.value })
        .map { it.key }
}

/** Parses the `data` array of `/anime/{id}/characters`. Pure, unit-tested. */
internal fun parseTenraiCharacters(rows: org.json.JSONArray): List<TenraiCharacter> {
    val out = ArrayList<TenraiCharacter>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val character = row.optJSONObject("character") ?: continue
        val name = character.optString("name").trim()
        if (name.isEmpty()) continue
        val voices = ArrayList<TenraiDub>()
        val actors = row.optJSONArray("voice_actors")
        if (actors != null) {
            for (a in 0 until actors.length()) {
                val actor = actors.optJSONObject(a) ?: continue
                val language = actor.optString("language").trim().takeIf { it.isNotEmpty() } ?: continue
                val person = actor.optJSONObject("person") ?: continue
                val actorName = person.optString("name").trim()
                if (actorName.isEmpty()) continue
                if (voices.any { it.language.equals(language, true) }) continue
                voices += TenraiDub(
                    language = language,
                    actor = TenraiVoiceActor(
                        malId = person.optInt("mal_id", 0).takeIf { it > 0 } ?: 0,
                        name = actorName,
                        imageUrl = malHostedImage(
                            person.optJSONObject("images")?.optJSONObject("jpg")?.optString("image_url"),
                        ),
                    ),
                )
            }
        }
        out += TenraiCharacter(
            name = name,
            role = row.optString("role").trim().takeIf { it.isNotEmpty() && !it.equals("null", true) },
            japaneseVoiceActor = voices.firstOrNull { it.language.equals("Japanese", true) }?.actor,
            malId = character.optInt("mal_id", 0).takeIf { it > 0 } ?: 0,
            imageUrl = malHostedImage(
                character.optJSONObject("images")?.optJSONObject("jpg")?.optString("image_url"),
            ),
            voices = voices,
            favorites = row.optInt("favorites", 0).takeIf { it > 0 },
        )
    }
    return out
}

internal data class TenraiCharacterRole(
    val animeMalId: Int,
    val animeTitle: String,
    val animeImageUrl: String?,
    val role: String,
)

internal data class TenraiCharacterVa(
    val personMalId: Int,
    val personName: String,
    val language: String,
    val animeTitle: String?,
)

internal data class TenraiCharacterFull(
    val malId: Int,
    val name: String,
    val kanji: String?,
    val imageUrl: String?,
    val nicknames: List<String>,
    val favorites: Int?,
    val about: String?,
    val animeography: List<TenraiCharacterRole>,
    val voices: List<TenraiCharacterVa>,
)

/** MAL character rows include the Japanese voice actor AniList does not. */
internal object TenraiCharacters {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, List<TenraiCharacter>>>()
    private val fullCache = ConcurrentHashMap<Int, Pair<Long, TenraiCharacterFull>>()

    suspend fun load(malId: Int): List<TenraiCharacter> {
        if (malId <= 0) return emptyList()
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$BASE/anime/$malId/characters")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val body = runCatching {
                TenraiHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext emptyList()
            val rows = runCatching {
                JSONObject(body).optJSONArray("data")
            }.getOrNull() ?: return@withContext emptyList()
            val out = parseTenraiCharacters(rows)
            cache[malId] = System.currentTimeMillis() to out
            out
        }
    }

    suspend fun full(malId: Int): TenraiCharacterFull? {
        if (malId <= 0) return null
        fullCache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            fullCache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$BASE/characters/$malId/full")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val body = runCatching {
                TenraiHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext null
            val data = runCatching {
                JSONObject(body).optJSONObject("data")
            }.getOrNull() ?: return@withContext null

            val animeography = ArrayList<TenraiCharacterRole>()
            data.optJSONArray("anime")?.let { rows ->
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val anime = row.optJSONObject("anime") ?: continue
                    val animeMalId = anime.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                    val title = anime.optString("title").trim()
                    if (title.isEmpty()) continue
                    animeography += TenraiCharacterRole(
                        animeMalId = animeMalId,
                        animeTitle = title,
                        animeImageUrl = anime.optJSONObject("images")
                            ?.optJSONObject("jpg")
                            ?.optString("large_image_url")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() },
                        role = row.optString("role").trim(),
                    )
                }
            }
            val voices = ArrayList<TenraiCharacterVa>()
            data.optJSONArray("voices")?.let { rows ->
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val person = row.optJSONObject("person") ?: continue
                    val personId = person.optInt("mal_id", 0).takeIf { it > 0 } ?: continue
                    val personName = person.optString("name").trim()
                    if (personName.isEmpty()) continue
                    voices += TenraiCharacterVa(
                        personMalId = personId,
                        personName = personName,
                        language = row.optString("language").trim(),
                        animeTitle = row.optJSONObject("anime")
                            ?.optString("title")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() },
                    )
                }
            }
            val nicknames = ArrayList<String>()
            data.optJSONArray("nicknames")?.let { names ->
                for (i in 0 until names.length()) {
                    val nick = names.optString(i).trim()
                    if (nick.isNotEmpty()) nicknames += nick
                }
            }
            val parsed = TenraiCharacterFull(
                malId = data.optInt("mal_id", malId),
                name = data.optString("name").trim().ifEmpty { "Character" },
                kanji = data.optString("name_kanji").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                imageUrl = data.optJSONObject("images")
                    ?.optJSONObject("jpg")
                    ?.optString("image_url")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() },
                nicknames = nicknames,
                favorites = data.optInt("favorites", 0).takeIf { it > 0 },
                about = data.optString("about").trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                animeography = animeography,
                voices = voices,
            )
            fullCache[malId] = System.currentTimeMillis() to parsed
            parsed
        }
    }
}
