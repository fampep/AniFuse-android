// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

internal data class AnipmEpisodeAudio(
    val sub: Boolean,
    val dub: Boolean,
)

internal data class AnipmEpisodeAvailability(
    val episodes: Map<Int, AnipmEpisodeAudio>,
    val subCount: Int,
    val dubCount: Int,
) {
    fun hasSub(number: Int): Boolean = episodes[number]?.sub == true
    fun hasDub(number: Int): Boolean = episodes[number]?.dub == true
}

/**
 * Per-episode Sub/Dub availability from the ani.pm core JSON. MAL does not
 * carry dub flags, so the title page uses this only for its optional
 * "Sub only / Dub only" filters; it never blocks normal playback.
 */
internal object AnipmAvailability {
    private const val TTL_MS = 10 * 60 * 1000L
    private val origins = listOf("https://anipm.pk", "https://ani.pm", "https://ani.nz")
    private val cache = ConcurrentHashMap<Int, Pair<Long, AnipmEpisodeAvailability>>()
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    suspend fun load(anilistId: Int): AnipmEpisodeAvailability? {
        if (anilistId <= 0) return null
        cache[anilistId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(anilistId)
        }
        return withContext(Dispatchers.IO) {
            for (origin in origins) {
                val body = fetch(origin, anilistId) ?: continue
                val parsed = parse(body) ?: continue
                cache[anilistId] = System.currentTimeMillis() to parsed
                return@withContext parsed
            }
            null
        }
    }

    private fun fetch(origin: String, anilistId: Int): String? {
        val request = Request.Builder()
            .url("$origin/api/anime/ani/$anilistId?phase=core")
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Referer", "$origin/")
            .header("Origin", origin)
            .build()
        return runCatching {
            PlaybackHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        }.getOrNull()
    }

    internal fun parse(payload: String): AnipmEpisodeAvailability? {
        val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
        val rows = root.optJSONArray("episodes") ?: return null
        if (rows.length() == 0) return null
        val episodes = HashMap<Int, AnipmEpisodeAudio>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val number = row.optInt("number", 0).takeIf { it > 0 } ?: continue
            episodes[number] = AnipmEpisodeAudio(
                sub = row.optBoolean("sub", false),
                dub = row.optBoolean("dub", false),
            )
        }
        if (episodes.isEmpty()) return null
        return AnipmEpisodeAvailability(
            episodes = episodes,
            subCount = root.optInt("subCount", episodes.count { it.value.sub }),
            dubCount = root.optInt("dubCount", episodes.count { it.value.dub }),
        )
    }
}
