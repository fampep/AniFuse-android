// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * On-device [Lunar](https://lunarx.lol/) resolve.
 *
 * `/anime/{anilistId}/{season}/{episode}` is their watch page. The player can
 * source an episode either from Lunar's own servers (`nero`, `yuki`, `sora`, …)
 * or from the third-party "party" player. Only the servers are used here: the
 * party embed is never opened.
 *
 * The server answer sometimes carries an opaque token instead of a URL, because
 * their bundle decodes it in the page. Those episodes are opened in a hidden
 * WebView once and the playlist Lunar's own player asks for is used.
 */
class LunarxServer(
    private val cache: ResolveCache? = null,
    private val streams: WebStreamSniffer = WebStreamSniffer.Noop,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Lunar",
        description = "On-device lunarx.lol resolve. Their own servers, never the party player.",
        iconUrl = "https://www.google.com/s2/favicons?domain=lunarx.lol&sz=128",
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
        val lane = if (dub) "dub" else "sub"
        val pageUrl = lunarWatchUrl(anilistId, episode, lane)

        val providers = lunarProviders(anilistId, episode, lane)
        if (providers.isEmpty()) error(if (dub) DUB else MISSING)

        val direct = ArrayList<PlayableSource>()
        val seen = HashSet<String>()
        for (host in providers) {
            val body = get("$API/api/animes/vermillion/sources?id=$anilistId&host=$host&epNum=$episode&type=$lane")
                ?: continue
            for (source in lunarParseSources(body, host, lane)) {
                if (!seen.add(source.url)) continue
                direct += source
            }
        }
        if (direct.isNotEmpty()) {
            cache?.putShow(ID, anilistId, "$anilistId:$episode", pageUrl)
            return@withContext namedByServer(direct, server.name)
        }

        // Opaque tokens: let the page decode them and report its playlist.
        val sniffed = streams.playlist(pageUrl, providers)
            ?: error(
                "Lunar server ${providers.firstOrNull()?.let(::lunarProviderName) ?: "Lunar"} " +
                    "returned no playlist for this episode.",
            )
        val name = providers.firstOrNull()?.let(::lunarProviderName)
        val source = PlayableSource(
            url = sniffed,
            headers = lunarPlaybackHeaders(null, lane),
            label = name ?: "Lunar",
            hls = true,
            quality = null,
            audio = if (dub) "DUB" else "SUB",
            audioLanguage = requestedAudioLanguage(lane),
            serverName = name,
        )
        cache?.putShow(ID, anilistId, "$anilistId:$episode", pageUrl)
        namedByServer(listOf(source), server.name)
    }

    /** Server ids the episode lists, Lunar's default server first. Cached briefly. */
    private fun lunarProviders(anilistId: Int, episode: Int, lane: String): List<String> {
        val key = "$anilistId|$episode|$lane"
        val cached = providerCache[key]
        val now = System.currentTimeMillis()
        if (cached != null && now - cached.first < PROVIDER_TTL_MS) return cached.second
        val body = get("$API/api/animes/v2/episodes?id=$anilistId") ?: return emptyList()
        val providers = lunarPickProviders(body, episode, lane)
        if (providers.isNotEmpty()) providerCache[key] = now to providers
        return providers
    }

    private fun get(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .header("Origin", SITE)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (providerChallenged(it.code, text)) error(BLOCKED)
            if (it.code == 404) return null
            if (it.code !in 200..299) error(BLOCKED)
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    companion object {
        private const val PROVIDER_TTL_MS = 10 * 60 * 1000L
        private val providerCache =
            java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<String>>>()

        const val ID = "lunarx"
        const val SITE = "https://lunarx.lol"
        const val API = "https://api.lunarx.lol"
        const val MISSING = "Lunar does not have this episode."
        const val BLOCKED = "Lunar could not be reached."
        const val DUB = "Lunar does not have this episode in English."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(16, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal fun lunarWatchUrl(anilistId: Int, episode: Int, lane: String): String {
    val mode = if (lane.equals("dub", ignoreCase = true)) "dub" else "sub"
    return "${LunarxServer.SITE}/anime/$anilistId/1/$episode?audio=$mode"
}

/** "nero" → "Nero", "sv-2" → "SV-2". */
internal fun lunarProviderName(host: String): String {
    val raw = host.trim()
    if (raw.isEmpty()) return "Lunar"
    return raw.split("-", "_").joinToString("-") { part ->
        part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}

/**
 * Reads the provider list for one episode. The API names the servers under
 * `subProviders` / `dubProviders`, and each entry is `{id, tip, default}`.
 * Only Lunar's servers are returned; the third-party player is not one.
 */
internal fun lunarPickProviders(payload: String, episode: Int, lane: String): List<String> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("data") ?: return emptyList()
    var row: JSONObject? = null
    for (i in 0 until rows.length()) {
        val item = rows.optJSONObject(i) ?: continue
        if (item.optInt("number", -1) == episode) {
            row = item
            break
        }
    }
    val match = row ?: return emptyList()
    val key = if (lane.equals("dub", ignoreCase = true)) "dubProviders" else "subProviders"
    val list = match.optJSONArray(key) ?: match.optJSONArray("subProviders") ?: return emptyList()
    val preferred = LinkedHashSet<String>()
    val rest = LinkedHashSet<String>()
    for (i in 0 until list.length()) {
        val entry = list.optJSONObject(i) ?: continue
        val id = entry.optString("id").trim()
        if (id.isBlank() || id.equals("zen", ignoreCase = true) || id.equals("3rdprovider", ignoreCase = true)) continue
        if (entry.optBoolean("default", false)) preferred += id else rest += id
    }
    return (preferred + rest).toList()
}

/**
 * Turns one `vermillion/sources` answer into playable servers.
 *
 * A plain `https` URL is used as-is. An opaque token is skipped: the extension
 * falls back to the WebView sniff, because only Lunar's page can decode it.
 */
internal fun lunarParseSources(payload: String, host: String, lane: String): List<PlayableSource> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val data = root.optJSONObject("data") ?: root
    val sources = data.optJSONArray("sources") ?: return emptyList()
    if (sources.length() == 0) return emptyList()
    val headers = lunarPlaybackHeaders(data.optJSONObject("headers"), lane)
    val captions = lunarCaptions(data.optJSONArray("subtitles"))
    val name = lunarProviderName(host)
    val out = ArrayList<PlayableSource>()
    for (i in 0 until sources.length()) {
        val row = sources.optJSONObject(i) ?: continue
        val url = row.optString("url").trim()
        if (!url.startsWith("http")) continue
        val quality = lunarQuality(row.optString("quality"))
        out += PlayableSource(
            url = url,
            headers = headers,
            label = quality ?: name,
            hls = row.optString("type").contains("mpegurl", ignoreCase = true) ||
                url.contains(".m3u8", ignoreCase = true) ||
                row.optBoolean("isM3U8", false),
            quality = quality,
            audio = if (lane.equals("dub", ignoreCase = true)) "DUB" else "SUB",
            audioLanguage = requestedAudioLanguage(lane),
            subtitles = captions,
            serverName = name,
        )
    }
    return out
}

/** Playback headers Lunar states for the server, with a fallback referer. */
internal fun lunarPlaybackHeaders(raw: JSONObject?, lane: String): Map<String, String> {
    val out = linkedMapOf<String, String>()
    if (raw != null) {
        for (key in listOf("Referer", "Origin", "User-Agent")) {
            val value = raw.optString(key).trim()
            if (value.isNotBlank()) out[key] = value
        }
    }
    if (out["Referer"].isNullOrBlank()) out["Referer"] = "${LunarxServer.SITE}/"
    out.putIfAbsent("User-Agent", LunarxServer.USER_AGENT)
    return out
}

internal fun lunarCaptions(rows: JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val out = ArrayList<SubtitleTrack>()
    val seen = HashSet<String>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val url = row.optString("url").trim()
        if (!url.startsWith("http") || !seen.add(url)) continue
        val label = row.optString("label").ifBlank {
            row.optString("lang").ifBlank { "Subtitles" }
        }
        val language = row.optString("lang").ifBlank { row.optString("language") }
        out += SubtitleTrack(
            url = url,
            label = label,
            language = language.takeIf { it.isNotBlank() },
            mimeType = if (url.contains(".srt", ignoreCase = true)) "application/x-subrip" else "text/vtt",
        )
    }
    return out
}

/** "auto" and blank are not a picture size, so they are dropped. */
internal fun lunarQuality(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    if (value.equals("auto", ignoreCase = true)) return null
    return value
}
