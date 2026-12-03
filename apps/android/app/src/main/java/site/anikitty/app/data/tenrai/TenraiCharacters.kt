// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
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
)

/** MAL character rows include the Japanese voice actor AniList does not. */
internal object TenraiCharacters {
    private const val BASE = TENRAI_BASE
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, List<TenraiCharacter>>>()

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
                PlaybackHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext emptyList()
            val rows = runCatching {
                JSONObject(body).optJSONArray("data")
            }.getOrNull() ?: return@withContext emptyList()
            val out = ArrayList<TenraiCharacter>(rows.length())
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val character = row.optJSONObject("character") ?: continue
                val name = character.optString("name").trim()
                if (name.isEmpty()) continue
                val actors = row.optJSONArray("voice_actors")
                var japanese: TenraiVoiceActor? = null
                if (actors != null) {
                    for (a in 0 until actors.length()) {
                        val actor = actors.optJSONObject(a) ?: continue
                        if (!actor.optString("language").equals("Japanese", ignoreCase = true)) {
                            continue
                        }
                        val person = actor.optJSONObject("person") ?: continue
                        val actorName = person.optString("name").trim()
                        if (actorName.isEmpty()) continue
                        japanese = TenraiVoiceActor(
                            malId = person.optInt("mal_id", 0).takeIf { it > 0 } ?: 0,
                            name = actorName,
                            imageUrl = person.optJSONObject("images")
                                ?.optJSONObject("jpg")
                                ?.optString("image_url")
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() },
                        )
                        break
                    }
                }
                out += TenraiCharacter(
                    name = name,
                    role = row.optString("role").trim().takeIf { it.isNotEmpty() },
                    japaneseVoiceActor = japanese,
                )
            }
            cache[malId] = System.currentTimeMillis() to out
            out
        }
    }
}
