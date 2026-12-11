// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.skip.SkipInterval
import site.anikitty.app.data.skip.SkipTimes
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * On-device [Pahenime](https://pahenime.com/) resolve.
 *
 * Search is by title. `/api/anime/{uuid}` confirms the AniList id, then the
 * episode id plays from `/stream/start`. The file is fMP4 HLS wearing a short
 * image header; the player drops that header before decode.
 */
class PahenimeServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Pahenime",
        description = "On-device pahenime.com resolve. The episode playlist plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=pahenime.com&sz=128",
        siteUrl = SITE,
    )

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val dub = audio.equals("dub", ignoreCase = true)
        val show = findShow(anilistId, titleHint) ?: error(MISSING)
        cache?.putShow(ID, anilistId, show.uuid, "$SITE/anime?id=${show.uuid}")
        cache?.putEpisodes(
            ID,
            show.uuid,
            show.episodes.map { row ->
                ResolveCache.CachedEpisode(
                    number = row.number,
                    ids = row.id,
                    hasSub = true,
                    hasDub = row.dual,
                )
            },
        )
        val row = pahenimeEpisode(show.episodes, episode) ?: error(MISSING)
        val details = episode(row.id)
        val meta = metadata(row.id)
        val audioIndex = pahenimeDubIndex(meta?.tracks.orEmpty(), dub, row.dual)
            ?: error(if (dub) DUB else MISSING)
        val qualities = meta?.qualities?.takeIf { it.isNotEmpty() } ?: listOf("1080p", "720p")
        val files = ArrayList<PlayableSource>()
        val seen = HashSet<String>()
        for (quality in qualities.take(3)) {
            val url = start(row.id, quality, audioIndex) ?: continue
            if (!seen.add(url)) continue
            if (!pahenimeMatchesAudio(url, audioIndex)) continue
            val label = pahenimeQuality(url) ?: quality
            val fields = BuiltInSourceMeta.animegg(label, if (dub) "dub" else "sub")
            files += PlayableSource(
                url = url,
                headers = pahenimePlaybackHeaders(USER_AGENT),
                label = fields.quality ?: label,
                subtitles = emptyList(),
                skip = details?.skip ?: SkipTimes(),
                hls = true,
                quality = fields.quality ?: label,
                audio = fields.audio,
                audioLanguage = requestedAudioLanguage(if (dub) "dub" else "sub"),
            )
        }
        if (files.isEmpty()) error(if (dub) DUB else MISSING)
        namedByServer(files, server.name)
    }

    private fun findShow(anilistId: Int, titleHint: String?): PahenimeShow? {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { pahenimeUuid(it) }?.let { cached ->
            anime(cached)?.takeIf { it.anilistId == anilistId }?.let { return it }
        }
        val queries = pahenimeSearchQueries(titleHint)
        if (queries.isEmpty()) error("Pahenime needs a title to find this show.")
        for (query in queries) {
            val hits = search(query)
            val ranked = hits
                .filter { pahenimeTitleRank(it, query) > 0 }
                .sortedByDescending { pahenimeTitleRank(it, query) }
                .take(4)
            for (hit in ranked) {
                val details = anime(hit.uuid) ?: continue
                if (details.anilistId == anilistId) return details
            }
        }
        return null
    }

    private fun search(query: String): List<PahenimeHit> {
        val body = post("$SITE/api/catalog/find", """{"q":${JSONObject.quote(query)},"page":1}""")
            ?: return emptyList()
        return pahenimeSearchHits(body)
    }

    private fun anime(uuid: String): PahenimeShow? {
        if (!pahenimeUuid(uuid)) return null
        val body = get("$SITE/api/anime/$uuid") ?: return null
        return pahenimeAnime(body)
    }

    private fun episode(id: String): PahenimeEpisodeDetails? {
        if (!pahenimeEpisodeId(id)) return null
        val body = get("$SITE/api/episode/$id") ?: return null
        return pahenimeEpisodeDetails(body)
    }

    private fun metadata(id: String): PahenimeMeta? {
        if (!pahenimeEpisodeId(id)) return null
        val body = get("$SITE/stream/metadata/$id") ?: return null
        return pahenimeMetadata(body)
    }

    private fun start(id: String, quality: String, audioIndex: Int): String? {
        if (!pahenimeEpisodeId(id)) return null
        val payload = JSONObject()
            .put("quality", quality)
            .put("audioIndex", audioIndex)
            .put("serverUrl", "")
            .toString()
        val body = post("$SITE/stream/start/$id", payload) ?: return null
        return pahenimeStreamUrl(body, id)
    }

    private fun get(url: String): String? {
        val builder = Request.Builder().url(url).get()
        headers().forEach { (name, value) -> builder.header(name, value) }
        return read(builder.build())
    }

    private fun post(url: String, json: String): String? {
        val builder = Request.Builder()
            .url(url)
            .post(json.toRequestBody(JSON))
        headers().forEach { (name, value) -> builder.header(name, value) }
        builder.header("Content-Type", "application/json")
        return read(builder.build())
    }

    private fun read(request: Request): String? {
        val call = http.newCall(request)
        call.timeout().timeout(12, TimeUnit.SECONDS)
        val response = runCatching { call.execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (providerChallenged(it.code, text)) return null
            if (it.code !in 200..299) return null
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    private fun headers(): Map<String, String> = linkedMapOf(
        "Accept" to "application/json, text/plain, */*",
        "Origin" to SITE,
        "Referer" to "$SITE/",
        "User-Agent" to USER_AGENT,
        "X-Requested-With" to "XMLHttpRequest",
        // catalog/find rejects a request that does not look like a same-origin fetch.
        "Sec-Fetch-Site" to "same-origin",
        "Sec-Fetch-Mode" to "cors",
        "Sec-Fetch-Dest" to "empty",
    )

    companion object {
        const val ID = "pahenime"
        const val SITE = "https://pahenime.com"
        const val MISSING = "Pahenime does not have this episode."
        const val BLOCKED = "Pahenime could not be reached."
        const val DUB = "Pahenime only has subbed audio for this episode."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal data class PahenimeHit(
    val uuid: String,
    val name: String,
    val english: String,
)

internal data class PahenimeEpisodeRow(
    val id: String,
    val number: Int,
    val dual: Boolean = false,
)

internal data class PahenimeShow(
    val uuid: String,
    val anilistId: Int,
    val episodes: List<PahenimeEpisodeRow>,
)

internal data class PahenimeTrack(
    val index: Int,
    val lang: String,
)

internal data class PahenimeMeta(
    val qualities: List<String>,
    val tracks: List<PahenimeTrack>,
)

internal data class PahenimeEpisodeDetails(
    val skip: SkipTimes,
)

internal fun pahenimeSearchQueries(titleHint: String?): List<String> {
    val raw = titleHint.orEmpty()
    if (raw.isBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    raw.split(Regex("""\s*\|\|\s*"""))
        .map { it.trim() }
        .filter { it.length >= 2 && !it.startsWith("mal:", ignoreCase = true) }
        .forEach { out += it }
    return out.toList().take(4)
}

internal fun pahenimeSearchHits(json: String): List<PahenimeHit> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<PahenimeHit>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val uuid = row.optString("id").trim()
        if (!pahenimeUuid(uuid)) continue
        out += PahenimeHit(
            uuid = uuid,
            name = row.optString("name").trim(),
            english = row.optString("english_title").trim(),
        )
    }
    return out
}

internal fun pahenimeTitleRank(hit: PahenimeHit, query: String): Int {
    val wanted = pahenimeNormalize(query)
    if (wanted.isEmpty()) return 0
    val names = listOf(hit.name, hit.english).map { pahenimeNormalize(it) }.filter { it.isNotEmpty() }
    if (names.any { it == wanted }) return 2
    if (names.any { it.contains(wanted) || wanted.contains(it) }) return 1
    return 0
}

internal fun pahenimeAnime(json: String): PahenimeShow? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val series = root.optJSONObject("series") ?: root
    val uuid = series.optString("uuid").ifBlank { series.optString("id") }.trim()
    val anilistId = pahenimeJsonInt(series, "anilist_id")
    if (!pahenimeUuid(uuid) || anilistId <= 0) return null
    val rows = root.optJSONArray("episodes") ?: series.optJSONArray("episodes") ?: JSONArray()
    val episodes = ArrayList<PahenimeEpisodeRow>()
    for (index in 0 until rows.length()) {
        val row = rows.optJSONObject(index) ?: continue
        val id = row.optString("id").trim()
        val number = pahenimeJsonInt(row, "episode_number")
        if (!pahenimeEpisodeId(id) || number <= 0) continue
        episodes += PahenimeEpisodeRow(
            id = id,
            number = number,
            dual = row.optBoolean("is_dual_audio", false),
        )
    }
    return PahenimeShow(uuid, anilistId, episodes)
}

internal fun pahenimeEpisode(rows: List<PahenimeEpisodeRow>, number: Int): PahenimeEpisodeRow? =
    rows.firstOrNull { it.number == number }

internal fun pahenimeMetadata(json: String): PahenimeMeta? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val qualities = ArrayList<String>()
    val resolutionRows = root.optJSONArray("resolutions") ?: JSONArray()
    for (index in 0 until resolutionRows.length()) {
        val quality = resolutionRows.optJSONObject(index)?.optString("quality")?.trim().orEmpty()
        if (quality.matches(Regex("""\d{3,4}p""", RegexOption.IGNORE_CASE))) qualities += quality
    }
    val tracks = ArrayList<PahenimeTrack>()
    val trackRows = root.optJSONArray("audioTracks") ?: JSONArray()
    for (index in 0 until trackRows.length()) {
        val row = trackRows.optJSONObject(index) ?: continue
        val lang = row.optString("lang").trim()
        if (lang.isEmpty()) continue
        tracks += PahenimeTrack(row.optInt("index", index), lang)
    }
    if (qualities.isEmpty() && tracks.isEmpty()) return null
    return PahenimeMeta(
        qualities = qualities.distinctBy { it.lowercase() }.sortedByDescending { pahenimeHeight(it) },
        tracks = tracks,
    )
}

internal fun pahenimeAudioIndex(tracks: List<PahenimeTrack>, dub: Boolean): Int? {
    if (tracks.isEmpty()) return if (dub) null else 0
    val wanted = if (dub) setOf("eng", "en", "english") else setOf("jpn", "ja", "jp", "japanese")
    tracks.firstOrNull { pahenimeLang(it.lang) in wanted }?.let { return it.index }
    if (dub) return null
    return tracks.firstOrNull()?.index
}

/** English index for a dub request. A dual-audio episode still has that track when the label is missing. */
internal fun pahenimeDubIndex(tracks: List<PahenimeTrack>, dub: Boolean, dual: Boolean): Int? {
    if (!dub) return pahenimeAudioIndex(tracks, dub = false) ?: 0
    pahenimeAudioIndex(tracks, dub = true)?.let { return it }
    return if (dual) tracks.firstOrNull { it.index > 0 }?.index ?: 1 else null
}

internal fun pahenimeMatchesAudio(url: String, audioIndex: Int): Boolean {
    val marked = Regex("""_a(\d+)(?=/|$|\.)""", RegexOption.IGNORE_CASE)
        .find(url)
        ?.groupValues
        ?.get(1)
        ?.toIntOrNull()
        ?: return true
    return marked == audioIndex
}

internal fun pahenimeStreamUrl(json: String, episodeId: String): String? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    return pahenimePlayUrl(root.optString("streamUrl"), episodeId)
}

internal fun pahenimePlayUrl(raw: String, episodeId: String): String? {
    val text = raw.trim()
    if (!text.startsWith("https://") || text.contains(" ") || text.contains("..")) return null
    val uri = runCatching { URI(text) }.getOrNull() ?: return null
    if (uri.userInfo != null) return null
    val host = uri.host ?: return null
    if (host.equals("localhost", true) || host.endsWith(".local") || !host.contains('.')) return null
    val path = uri.path.orEmpty()
    if (!path.contains("/streams/") || !path.contains(episodeId)) return null
    if (!path.endsWith("/index.png") && !path.endsWith(".m3u8")) return null
    return text
}

internal fun pahenimeEpisodeDetails(json: String): PahenimeEpisodeDetails? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val current = root.optJSONObject("current") ?: root
    val intro = pahenimeInterval(current, "intro_start", "intro_end")
    val outro = pahenimeInterval(current, "outro_start", "outro_end")
        ?.takeUnless { intro != null && it.startSec == intro.startSec && it.endSec == intro.endSec }
    return PahenimeEpisodeDetails(SkipTimes(intro = intro, outro = outro))
}

internal fun pahenimeQuality(url: String): String? =
    Regex("""/(\d{3,4}p)_a\d+""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)

internal fun pahenimeUuid(value: String): Boolean =
    value.matches(Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"""))

internal fun pahenimeEpisodeId(value: String): Boolean =
    value.matches(Regex("""[0-9a-fA-F]{32,128}"""))

internal fun pahenimePlaybackHeaders(userAgent: String): Map<String, String> = linkedMapOf(
    "Referer" to "${PahenimeServer.SITE}/",
    "Origin" to PahenimeServer.SITE,
    "User-Agent" to userAgent,
    "Accept" to "*/*",
)

private fun pahenimeInterval(row: JSONObject, startKey: String, endKey: String): SkipInterval? {
    val start = row.optDouble(startKey, Double.NaN)
    val end = row.optDouble(endKey, Double.NaN)
    if (!start.isFinite() || !end.isFinite()) return null
    if (end - start < 1.0 || end - start > 300.0) return null
    return SkipInterval(start, end)
}

private fun pahenimeJsonInt(row: JSONObject, key: String): Int {
    val value = row.opt(key)
    return when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull() ?: 0
        else -> 0
    }
}

private fun pahenimeLang(raw: String): String = raw.trim().lowercase().substringBefore('-')

private fun pahenimeNormalize(raw: String): String =
    raw.lowercase()
        .replace(Regex("""[^a-z0-9]+"""), " ")
        .trim()

private fun pahenimeHeight(quality: String): Int =
    Regex("""(\d{3,4})""").find(quality)?.groupValues?.get(1)?.toIntOrNull() ?: 0
