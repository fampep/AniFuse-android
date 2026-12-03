// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.animethemes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.servers.PlaybackHttp
import java.util.concurrent.ConcurrentHashMap

internal data class AnimeThemeVideo(
    val link: String,
    val mimetype: String,
    val resolution: Int?,
    val creditless: Boolean,
)

internal data class AnimeThemeEntry(
    val version: Int,
    val episodes: String?,
    val nsfw: Boolean,
    val videos: List<AnimeThemeVideo>,
)

internal data class AnimeThemeClip(
    val id: Int,
    val type: String,
    val sequence: Int?,
    val songTitle: String?,
    val artist: String?,
    val entries: List<AnimeThemeEntry>,
) {
    /** Prefer MP4, then the highest resolution, skipping NSFW cuts. */
    val bestVideo: AnimeThemeVideo?
        get() = entries
            .asSequence()
            .filter { !it.nsfw }
            .flatMap { it.videos.asSequence() }
            .sortedWith(
                compareByDescending<AnimeThemeVideo> { it.mimetype.equals("video/mp4", ignoreCase = true) }
                    .thenByDescending { it.resolution ?: 0 },
            )
            .firstOrNull()

    val label: String
        get() = type + (sequence?.toString().orEmpty())
}

/**
 * AnimeThemes.moe GraphQL: OP/ED video clips matched to a MAL id.
 * Public API, no key. A 5xx returns an empty list so the title page falls
 * back to the text-only themes from Jikan.
 */
internal object AnimeThemesClient {
    private const val ENDPOINT = "https://graphql.animethemes.moe/"
    private const val USER_AGENT =
        "AniFuse/1.0 (https://anikitty.moe; Android metadata client)"
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<Int, Pair<Long, List<AnimeThemeClip>>>()

    private const val QUERY = """
        query (${'$'}id: [Int!]) {
          findAnimeByExternalSite(site: MAL, id: ${'$'}id) {
            id
            slug
            animethemes {
              id
              type
              sequence
              song {
                title { romaji native }
                performances { artist { name { main } } }
              }
              animethemeentries {
                version
                episodes
                nsfw
                spoiler
                videos { nodes { link mimetype resolution nc } }
              }
            }
          }
        }
    """

    suspend fun themes(malId: Int): List<AnimeThemeClip> {
        if (malId <= 0) return emptyList()
        cache[malId]?.let { (at, value) ->
            if (System.currentTimeMillis() - at <= TTL_MS) return value
            cache.remove(malId)
        }
        return withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("query", QUERY.trimIndent())
                .put("variables", JSONObject().put("id", JSONArray().put(malId)))
                .toString()
            val request = Request.Builder()
                .url(ENDPOINT)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val body = runCatching {
                PlaybackHttp.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    response.body?.string()
                }
            }.getOrNull() ?: return@withContext emptyList()
            val parsed = runCatching { parse(body) }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) cache[malId] = System.currentTimeMillis() to parsed
            parsed
        }
    }

    private fun parse(body: String): List<AnimeThemeClip> {
        val root = JSONObject(body)
            .optJSONObject("data")
            ?.optJSONArray("findAnimeByExternalSite")
            ?: return emptyList()
        if (root.length() == 0) return emptyList()
        val anime = root.optJSONObject(0) ?: return emptyList()
        val rows = anime.optJSONArray("animethemes") ?: return emptyList()
        val out = ArrayList<AnimeThemeClip>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val type = row.optString("type").trim()
            if (type.isEmpty()) continue
            val song = row.optJSONObject("song")
            val title = song?.optJSONObject("title")
                ?.let { t ->
                    t.optString("romaji").trim().takeIf { it.isNotEmpty() }
                        ?: t.optString("native").trim().takeIf { it.isNotEmpty() }
                }
            val artist = song?.optJSONArray("performances")
                ?.optJSONObject(0)
                ?.optJSONObject("artist")
                ?.optJSONObject("name")
                ?.optString("main")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val entries = ArrayList<AnimeThemeEntry>()
            row.optJSONArray("animethemeentries")?.let { entryRows ->
                for (e in 0 until entryRows.length()) {
                    val entry = entryRows.optJSONObject(e) ?: continue
                    val videos = ArrayList<AnimeThemeVideo>()
                    val videoNodes = entry.optJSONObject("videos")?.optJSONArray("nodes")
                        ?: entry.optJSONArray("videos")
                    videoNodes?.let { videoRows ->
                        for (v in 0 until videoRows.length()) {
                            val video = videoRows.optJSONObject(v) ?: continue
                            val link = video.optString("link").trim()
                            if (link.isEmpty()) continue
                            videos += AnimeThemeVideo(
                                link = link,
                                mimetype = video.optString("mimetype").trim(),
                                resolution = video.optInt("resolution", 0).takeIf { it > 0 },
                                creditless = video.optBoolean("nc", false),
                            )
                        }
                    }
                    entries += AnimeThemeEntry(
                        version = entry.optInt("version", 1),
                        episodes = entry.optString("episodes").trim()
                            .takeIf { it.isNotEmpty() && !it.equals("null", true) },
                        nsfw = entry.optBoolean("nsfw", false),
                        videos = videos,
                    )
                }
            }
            out += AnimeThemeClip(
                id = row.optInt("id", 0),
                type = type,
                sequence = row.optInt("sequence", 0).takeIf { it > 0 },
                songTitle = title,
                artist = artist,
                entries = entries,
            )
        }
        return out.sortedWith(
            compareBy<AnimeThemeClip> { if (it.type == "OP") 0 else 1 }
                .thenBy { it.sequence ?: Int.MAX_VALUE },
        )
    }
}
