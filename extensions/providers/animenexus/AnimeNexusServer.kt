// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * On-device [Anime Nexus](https://anime.nexus/) resolve.
 *
 * Catalog is AniList-keyed through `/api/anime/shows` + `/api/anime/details`.
 * Episode stream meta returns an HLS master on `api.anime.nexus` plus soft ASS
 * captions on `assets.anime.nexus`. Playback bytes need short-lived CDN tokens
 * (`requestType=master|manifest|segment`) carried on [PlayableSource.nexus] and
 * installed into [NexusTokenVault] only when PlaybackPipeline / CastRelay apply
 * the winner — never from warm resolve races.
 */
class AnimeNexusServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
    private val tokenHarvester: NexusTokenHarvester = NexusTokenHarvester.Noop,
    /**
     * Cloudflare blocks OkHttp on `/episode/stream` even when search still
     * answers. A fetch inside the site page is the request the API accepts.
     */
    private val fetchBridge: WebFetchBridge = WebFetchBridge.Noop,
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Anime Nexus",
        description = "On-device anime.nexus resolve. Soft-sub AV1 HLS plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=anime.nexus&sz=128",
        siteUrl = SITE,
    )

    private val jar = NexusCookieJar()
    private val client: OkHttpClient = http.newBuilder().cookieJar(jar).build()
    private val fingerprint = AtomicReference(nexusNewFingerprint())

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val mode = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
        val show = findShow(anilistId, titleHint) ?: error(MISSING)
        cache?.putShow(ID, anilistId, show.id, "$SITE/anime/${show.slug}")
        val ep = findEpisode(show.id, episode) ?: error(MISSING)
        val fp = fingerprint.get()
        val watchUrl = "$SITE/watch/${ep.id}/${ep.slug}"
        // The signed playlist is harvested from the watch page. Start that while
        // the stream JSON is fetched, so a Cloudflare retry does not eat the
        // whole resolve budget before the token wait begins.
        val tokenJob = async {
            tokenHarvester.harvest(
                NexusHarvestRequest(
                    episodeId = ep.id,
                    watchUrl = watchUrl,
                    hlsUrl = "",
                    fingerprint = fp,
                    cookies = jar.snapshot(),
                ),
            )
        }
        val meta = fetchStreamMeta(ep, watchUrl) ?: run {
            tokenJob.cancel()
            error(if (jar.hasSession()) MISSING else BLOCKED)
        }
        if (meta.hls.isBlank()) {
            tokenJob.cancel()
            error(MISSING)
        }
        if (mode == "dub" && !nexusHasDub(meta.audioLanguages)) {
            tokenJob.cancel()
            error(DUB)
        }
        val tokens = tokenJob.await()
        if (tokens == null || tokens.sessionId.isBlank() || tokens.masterToken.isBlank()) {
            error(BLOCKED)
        }
        val resolvedFp = tokens.fingerprint.takeIf { it.isNotBlank() } ?: fp
        // Carry tokens on the source — vault installs only when PlaybackPipeline /
        // CastRelay apply this winner so warm races cannot stomp a live episode.
        val nexus = NexusPlayback(
            episodeId = ep.id,
            videoId = nexusVideoId(meta.hls).orEmpty(),
            fingerprint = resolvedFp,
            sessionId = tokens.sessionId,
            masterToken = tokens.masterToken,
            manifestToken = tokens.manifestToken.ifBlank { tokens.masterToken },
            challenge = tokens.challenge,
            encryptedSecret = tokens.encryptedSecret,
            accessToken = tokens.accessToken,
            watchUrl = watchUrl,
            hlsUrl = meta.hls,
        )
        val headers = nexusMediaHeaders(resolvedFp, tokens.sessionId, tokens.accessToken)
        val caps = nexusPickSubtitles(meta.subtitles, preferEnglish = true)
        val quality = nexusBestQuality(meta.qualities)
        val fields = BuiltInSourceMeta.animegg(quality ?: "HD", mode)
        val thumbs = meta.thumbnails?.takeIf { it.startsWith("http") }?.let {
            ThumbnailTrack(url = it, headers = headers)
        }
        namedByServer(
            listOf(
                PlayableSource(
                    url = nexusSignedUrl(meta.hls, tokens.masterToken, "master", tokens.sessionId),
                    headers = headers,
                    label = fields.quality ?: quality ?: "SUB",
                    stripBytes = 0,
                    pngXor = false,
                    subtitles = caps,
                    hls = true,
                    quality = fields.quality ?: quality,
                    audio = fields.audio,
                    qualityRating = fields.qualityRating,
                    audioLanguage = requestedAudioLanguage(mode),
                    thumbnails = thumbs,
                    leadKey = ep.id,
                    nexus = nexus,
                ),
            ),
            server.name,
        )
    }

    private suspend fun findShow(anilistId: Int, titleHint: String?): NexusShow? {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { it.isNotBlank() }?.let { cached ->
            fetchDetails(cached)?.takeIf { it.anilistId == anilistId }?.let {
                return NexusShow(id = it.id, slug = it.slug, name = it.name, anilistId = it.anilistId)
            }
        }
        val queries = nexusSearchQueries(titleHint)
        for (query in queries) {
            val hits = searchShows(query)
            for (hit in hits) {
                val details = fetchDetails(hit.id) ?: continue
                if (details.anilistId == anilistId) {
                    return NexusShow(
                        id = details.id,
                        slug = details.slug.ifBlank { hit.slug },
                        name = details.name.ifBlank { hit.name },
                        anilistId = details.anilistId,
                    )
                }
            }
        }
        return null
    }

    private suspend fun findEpisode(showId: String, episode: Int): NexusEpisode? {
        var page = 1
        while (page <= 40) {
            val batch = fetchEpisodes(showId, page) ?: break
            if (batch.isEmpty()) break
            batch.firstOrNull { it.number == episode }?.let { return it }
            if (batch.size < 12) break
            page += 1
        }
        return null
    }

    private suspend fun searchShows(query: String): List<NexusShowHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val url = nexusShowsUrl(q)
        val body = get(url, jsonHeaders()) ?: return emptyList()
        return nexusParseShows(body)
    }

    private suspend fun fetchDetails(showId: String): NexusShowDetails? {
        val body = get("$API/api/anime/details?id=${urlEncode(showId)}", jsonHeaders()) ?: return null
        return nexusParseDetails(body)
    }

    private suspend fun fetchEpisodes(showId: String, page: Int): List<NexusEpisode>? {
        val url = "$API/api/anime/details/episodes?id=${urlEncode(showId)}" +
            "&page=$page&perPage=24&order=asc&fillers=true&recaps=true"
        val body = get(url, jsonHeaders()) ?: return null
        return nexusParseEpisodes(body)
    }

    private suspend fun fetchStreamMeta(episode: NexusEpisode, watchUrl: String): NexusStreamMeta? {
        val url = "$API/api/anime/details/episode/stream?id=${urlEncode(episode.id)}" +
            "&fillers=true&recaps=true"
        val body = get(url, jsonHeaders(referer = watchUrl)) ?: return null
        return nexusParseStreamMeta(body)
    }

    private suspend fun get(url: String, headers: Map<String, String>): String? {
        val direct = read(url, headers)
        if (direct.code in 200..299 &&
            direct.text.isNotBlank() &&
            !providerChallenged(direct.code, direct.text)
        ) {
            return direct.text
        }
        if (direct.code == 404) return null
        // /episode/stream is a Cloudflare "Page error" for OkHttp. The same
        // URL from the site page is the request the API accepts.
        val bridged = fetchBridge.fetchFrom(SITE, url, "GET", null, headers) ?: return null
        val trimmed = bridged.trimStart()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return null
        if (providerChallenged(403, trimmed)) return null
        return bridged
    }

    private fun read(url: String, headers: Map<String, String>): Reply {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        val call = client.newCall(builder.build())
        call.timeout().timeout(8, TimeUnit.SECONDS)
        val response = runCatching { call.execute() }.getOrNull()
            ?: return Reply(0, "")
        response.use {
            return Reply(it.code, it.body?.string().orEmpty())
        }
    }

    private data class Reply(val code: Int, val text: String)

    private fun jsonHeaders(referer: String = "$SITE/"): Map<String, String> {
        val fp = fingerprint.get()
        return linkedMapOf(
            "Accept" to "application/json, text/plain, */*",
            "Origin" to SITE.trimEnd('/'),
            "Referer" to referer,
            "User-Agent" to USER_AGENT,
            "X-Client-Fingerprint" to fp,
            "X-Fingerprint" to fp,
        )
    }

    companion object {
        const val ID = "animenexus"
        const val SITE = "https://anime.nexus"
        const val API = "https://api.anime.nexus"
        const val MISSING = "Anime Nexus does not have this episode."
        const val BLOCKED = "Anime Nexus could not be reached."
        const val DUB = "Anime Nexus only has subbed audio for this episode."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .callTimeout(22, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal data class NexusShow(
    val id: String,
    val slug: String,
    val name: String,
    val anilistId: Int,
)

internal data class NexusShowHit(
    val id: String,
    val slug: String,
    val name: String,
    val nameAlt: String,
)

internal data class NexusShowDetails(
    val id: String,
    val slug: String,
    val name: String,
    val anilistId: Int,
    val malId: Int,
)

internal data class NexusEpisode(
    val id: String,
    val slug: String,
    val number: Int,
    val title: String,
)

internal data class NexusSubtitle(
    val label: String,
    val language: String,
    val url: String,
)

internal data class NexusStreamMeta(
    val hls: String,
    val thumbnails: String?,
    val audioLanguages: List<String>,
    val qualities: Map<String, Int>,
    val subtitles: List<NexusSubtitle>,
)

data class NexusHarvestRequest(
    val episodeId: String,
    val watchUrl: String,
    val hlsUrl: String,
    val fingerprint: String,
    val cookies: Map<String, String>,
)

data class NexusHarvestedTokens(
    val sessionId: String,
    val masterToken: String,
    val manifestToken: String = "",
    val challenge: String = "",
    val encryptedSecret: String = "",
    val accessToken: String = "",
    /** Player fingerprint when harvested from WebView request headers. */
    val fingerprint: String = "",
)

fun interface NexusTokenHarvester {
    suspend fun harvest(request: NexusHarvestRequest): NexusHarvestedTokens?

    object Noop : NexusTokenHarvester {
        override suspend fun harvest(request: NexusHarvestRequest): NexusHarvestedTokens? = null
    }
}

internal fun nexusNewFingerprint(): String {
    val a = UUID.randomUUID().toString()
    val b = UUID.randomUUID().toString()
    return "$a:$b"
}

internal fun nexusShowsUrl(query: String): String {
    val q = query.trim()
    if (q.isEmpty()) return ""
    return "${AnimeNexusServer.API}/api/anime/shows?search=${urlEncode(q)}" +
        "&sortBy=name+asc&page=1&hasVideos=1"
}

internal fun nexusSearchQueries(titleHint: String?): List<String> {
    val raw = titleHint.orEmpty()
        .substringBefore("||")
        .trim()
    if (raw.isEmpty()) return emptyList()
    val out = LinkedHashSet<String>()
    out += raw
    raw.split(Regex("""\s*[|/·]\s*"""))
        .map { it.trim() }
        .filter { it.length >= 3 }
        .forEach { out += it }
    // Drop season suffixes for broader Nexus search hits.
    Regex("""(?i)\s+(season|cour|part)\s+\d+$""").replace(raw, "").trim()
        .takeIf { it.length >= 3 && it != raw }
        ?.let { out += it }
    return out.toList().take(6)
}

internal fun nexusTitleMatches(name: String, nameAlt: String, titleHint: String?): Boolean {
    val hint = titleHint.orEmpty().substringBefore("||").trim().lowercase()
    if (hint.isEmpty()) return false
    val needle = hint.replace(Regex("""\s+"""), " ")
    fun norm(s: String) = s.lowercase().replace(Regex("""\s+"""), " ").trim()
    val a = norm(name)
    val b = norm(nameAlt)
    if (a == needle || b == needle) return true
    if (needle.length >= 6 && (a.startsWith(needle) || b.startsWith(needle))) return true
    return false
}

internal fun nexusParseShows(payload: String): List<NexusShowHit> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val arr = root.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<NexusShowHit>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optString("id").trim()
        if (id.isEmpty()) continue
        out += NexusShowHit(
            id = id,
            slug = obj.optString("slug").trim(),
            name = obj.optString("name").trim(),
            nameAlt = obj.optString("name_alt").trim(),
        )
    }
    return out
}

internal fun nexusParseDetails(payload: String): NexusShowDetails? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val obj = root.optJSONObject("data") ?: return null
    val id = obj.optString("id").trim()
    if (id.isEmpty()) return null
    return NexusShowDetails(
        id = id,
        slug = obj.optString("slug").trim(),
        name = obj.optString("name").trim(),
        anilistId = obj.optInt("anilist_id", 0),
        malId = obj.optInt("mal_id", 0),
    )
}

internal fun nexusParseEpisodes(payload: String): List<NexusEpisode> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val arr = root.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<NexusEpisode>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optString("id").trim()
        val number = obj.optInt("number", 0)
        if (id.isEmpty() || number <= 0) continue
        out += NexusEpisode(
            id = id,
            slug = obj.optString("slug").trim(),
            number = number,
            title = obj.optString("title").trim(),
        )
    }
    return out
}

internal fun nexusParseStreamMeta(payload: String): NexusStreamMeta? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val obj = root.optJSONObject("data") ?: return null
    val hls = obj.optString("hls").trim()
    if (hls.isEmpty()) return null
    val videoMeta = obj.optJSONObject("video_meta")
    val audio = ArrayList<String>()
    val audioArr = videoMeta?.optJSONArray("audio_languages") ?: JSONArray()
    for (i in 0 until audioArr.length()) {
        audio += audioArr.optString(i).trim().lowercase().takeIf { it.isNotEmpty() } ?: continue
    }
    val qualities = LinkedHashMap<String, Int>()
    val qObj = videoMeta?.optJSONObject("qualities")
    if (qObj != null) {
        val keys = qObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            qualities[key] = qObj.optInt(key, 0)
        }
    }
    val subs = ArrayList<NexusSubtitle>()
    val subArr = obj.optJSONArray("subtitles") ?: JSONArray()
    for (i in 0 until subArr.length()) {
        val s = subArr.optJSONObject(i) ?: continue
        val src = s.optString("src").trim()
        if (!src.startsWith("http")) continue
        subs += NexusSubtitle(
            label = s.optString("label").ifBlank { "Subtitle" },
            language = s.optString("srcLang").ifBlank { "und" },
            url = src,
        )
    }
    return NexusStreamMeta(
        hls = hls,
        thumbnails = obj.optString("thumbnails").trim().takeIf { it.startsWith("http") },
        audioLanguages = audio,
        qualities = qualities,
        subtitles = subs,
    )
}

internal fun nexusHasDub(audioLanguages: List<String>): Boolean =
    audioLanguages.any { it.contains("english") || it == "en" || it == "eng" }

internal fun nexusBestQuality(qualities: Map<String, Int>): String? {
    val height = qualities.keys.mapNotNull { key ->
        Regex("""(\d{3,4})x(\d{3,4})""").find(key)?.groupValues?.getOrNull(2)?.toIntOrNull()
    }.maxOrNull() ?: return null
    return "${height}p"
}

internal fun nexusPickSubtitles(
    tracks: List<NexusSubtitle>,
    preferEnglish: Boolean,
): List<SubtitleTrack> {
    if (tracks.isEmpty()) return emptyList()
    val ordered = if (!preferEnglish) {
        tracks
    } else {
        tracks.sortedByDescending { it.language.equals("en", true) || it.label.contains("English", true) }
    }
    return ordered.map { track ->
        SubtitleTrack(
            url = track.url,
            label = track.label,
            language = track.language,
            mimeType = if (track.url.contains(".ass", true) || track.url.contains(".ssa", true)) {
                "text/x-ssa"
            } else {
                null
            },
        )
    }
}

internal fun nexusVideoId(hlsUrl: String): String? {
    val match = Regex("""/video/([0-9a-fA-F-]{16,})/""").find(hlsUrl) ?: return null
    return match.groupValues[1]
}

internal fun nexusSignedUrl(
    baseUrl: String,
    token: String,
    requestType: String,
    sessionId: String,
    segmentPath: String? = null,
): String {
    val parsed = baseUrl.toHttpUrlOrNull() ?: return baseUrl
    val builder = parsed.newBuilder()
        .setQueryParameter("token", token)
        .setQueryParameter("requestType", requestType)
        .setQueryParameter("sessionId", sessionId)
    if (!segmentPath.isNullOrBlank()) {
        builder.setQueryParameter("segmentPath", segmentPath)
    }
    return builder.build().toString()
}

internal fun nexusMediaHeaders(
    fingerprint: String,
    sessionId: String,
    accessToken: String = "",
): Map<String, String> {
    val headers = linkedMapOf(
        "Accept" to "*/*",
        "Origin" to AnimeNexusServer.SITE.trimEnd('/'),
        "Referer" to AnimeNexusServer.SITE.trimEnd('/') + "/",
        "User-Agent" to AnimeNexusServer.USER_AGENT,
        "X-Client-Fingerprint" to fingerprint,
        "X-Fingerprint" to fingerprint,
        "X-Session-ID" to sessionId,
    )
    if (accessToken.isNotBlank()) {
        headers["Authorization"] = "Bearer $accessToken"
    }
    return headers
}

/**
 * Accept only a signed master `video.m3u8`. Manifest / segment / thumbnail
 * tokens must not be stored as masterToken or the CDN rejects the playlist.
 */
internal fun nexusParseSignedQuery(url: String): NexusHarvestedTokens? {
    val parsed = url.toHttpUrlOrNull() ?: return null
    val path = parsed.encodedPath
    if (!path.endsWith("video.m3u8") && !path.endsWith("/stream/video.m3u8")) return null
    val token = parsed.queryParameter("token").orEmpty()
    val sessionId = parsed.queryParameter("sessionId").orEmpty()
    val type = parsed.queryParameter("requestType").orEmpty()
    if (token.isBlank() || sessionId.isBlank()) return null
    if (!type.equals("master", ignoreCase = true)) return null
    return NexusHarvestedTokens(sessionId = sessionId, masterToken = token, manifestToken = token)
}

/** True when a WebView intercepted URL is a signed Nexus master playlist. */
internal fun nexusIsSignedMasterUrl(url: String): Boolean {
    if (!url.contains("token=", ignoreCase = true)) return false
    if (!url.contains("requestType=master", ignoreCase = true)) return false
    return url.contains("video.m3u8", ignoreCase = true)
}

private fun urlEncode(value: String): String =
    java.net.URLEncoder.encode(value, Charsets.UTF_8.name())

/** In-memory cookie jar for anime.nexus session cookies. */
internal class NexusCookieJar : CookieJar {
    private val lock = Any()
    private val cookies = HashMap<String, List<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(lock) {
            val kept = this.cookies[url.host].orEmpty().filter { old ->
                cookies.none { it.name == old.name }
            }
            this.cookies[url.host] = kept + cookies
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        cookies[url.host].orEmpty().filter { it.matches(url) }
    }

    fun hasSession(): Boolean = synchronized(lock) {
        cookies.values.flatten().any { it.name.contains("session", ignoreCase = true) }
    }

    fun snapshot(): Map<String, String> = synchronized(lock) {
        cookies.values.flatten().associate { it.name to it.value }
    }
}
