// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * On-device anivault.bz resolve.
 *
 * The site is a SvelteKit player. Search is `GET /api/search?keyword=…`, which
 * answers with `{id, watchCode, name, romanizedName, …}` — no AniList id, so the
 * show is matched on the title. The episode page carries a short-lived
 * `playbackGrant` and a `playback` cookie; the player then asks
 * `POST /api/titles/{id}/episodes/{n}` with an empty body and that grant, and
 * gets back `tracks[].streams[].url` HLS masters with captions.
 *
 * The grant is only honoured over HTTP/2, which OkHttp negotiates by itself.
 * Playback then needs `Origin: https://strm.cx` — the embedded player — not anivault.bz.
 */
class AnivaultServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .build(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Anivault",
        description = "On-device resolve through strm.cx, the player anivault uses. HLS with subtitle tracks.",
        iconUrl = "https://www.google.com/s2/favicons?domain=anivault.bz&sz=128",
        siteUrl = ORIGIN,
    )

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val mode = audioMode(audio)
        // The player behind anivault is strm.cx, and strm.cx addresses a stream
        // by AniList id: no search, no title match, no grant. Try that first.
        strmcxSession(anilistId, episode, mode)?.let { session ->
            val direct = strmcxSources(session, mode).filter { reachable(it) }
            if (direct.isNotEmpty()) return@withContext direct
        }
        if (anivaultHintTitles(titleHint).isEmpty()) error(MISSING)
        val show = findShow(anilistId, titleHint, mode) ?: error(MISSING)
        val page = openWatchPage(show, episode, mode) ?: error(MISSING)
        val tracks = requestEpisode(show, episode, page) ?: error(UNPLAYABLE)
        // The CDN can refuse this caller outright. Prove the master opens before
        // handing it to the player: a refused URL in the player is a black
        // screen that retries, while a miss here fails over to the next source.
        val sources = anivaultSources(tracks, mode, page.cookie).filter { reachable(it) }
        if (sources.isEmpty()) error(UNPLAYABLE)
        sources
    }

    /** `https://strm.cx/stream/anilist/{id}/{episode}/{sub|dub|raw}` embeds the session. */
    private fun strmcxSession(anilistId: Int, episode: Int, mode: String): JSONObject? {
        val track = when (mode) {
            "dub" -> "dub"
            "raw" -> "raw"
            else -> "sub"
        }
        val body = get("$PLAYER/stream/anilist/$anilistId/$episode/$track")
        if (body.code == 404) return null
        if (body.code !in 200..299) return null
        return strmcxRead(body.text)
    }

    private fun findShow(anilistId: Int, titleHint: String?, mode: String): AnivaultShow? {
        cache?.getShow(ID, anilistId)?.let { cached ->
            if (cached.siteId.isNotBlank() && cached.watchUrl.isNotBlank()) {
                return AnivaultShow(cached.siteId, cached.watchUrl)
            }
        }
        val first = anivaultHintTitles(titleHint).firstOrNull() ?: return null
        val body = get("$ORIGIN/api/search?keyword=${enc(first)}")
        if (body.code == 404) return null
        if (body.code !in 200..299) error(BLOCKED)
        val hit = anivaultPickShow(body.text, titleHint) ?: return null
        cache?.putShow(ID, anilistId, hit.id, hit.watchCode)
        return hit
    }

    /** The episode page carries the grant and the playback cookie. */
    private fun openWatchPage(show: AnivaultShow, episode: Int, mode: String): AnivaultPage? {
        val lane = if (mode == "dub") "dub" else "sub"
        val body = get("$ORIGIN/watch/${show.watchCode}/ep-$episode?track=$lane")
        if (body.code == 404) return null
        if (body.code !in 200..299) return null
        return anivaultReadPage(body.text, body.cookie)
    }

    private fun requestEpisode(show: AnivaultShow, episode: Int, page: AnivaultPage): JSONArray? {
        if (page.grant.isBlank()) return null
        val builder = Request.Builder()
            .url("$ORIGIN/api/titles/${show.id}/episodes/$episode")
            .header("Accept", "*/*")
            .header("Origin", ORIGIN)
            .header("User-Agent", USER_AGENT)
            .header("X-Playback-Grant", page.grant)
            .header("Content-Type", "application/json")
        if (page.cookie.isNotBlank()) builder.header("Cookie", page.cookie)
        val request = builder.post(ByteArray(0).toRequestBody(JSON_MEDIA)).build()
        val response = runCatching { http.newCall(request).execute() }.getOrElse { error(BLOCKED) }
        response.use {
            if (it.code == 404) return null
            if (it.code !in 200..299) return null
            val text = it.body?.string().orEmpty()
            return runCatching { JSONObject(text).optJSONArray("tracks") }.getOrNull()
        }
    }

    private fun get(url: String): AnivaultBody {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/json,*/*")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val response = runCatching { http.newCall(request).execute() }.getOrElse { error(BLOCKED) }
        response.use {
            val cookie = it.headers("Set-Cookie")
                .mapNotNull { line -> line.substringBefore(';').trim().takeIf { c -> c.startsWith("playback=") } }
                .joinToString("; ")
            return AnivaultBody(it.code, it.body?.string().orEmpty(), cookie)
        }
    }

    /** True when the master playlist answers; a short timeout keeps it cheap. */
    private fun reachable(source: PlayableSource): Boolean {
        val request = Request.Builder()
            .url(source.url)
            .header("Accept", "*/*")
            .get()
            .apply { source.headers.forEach { (k, v) -> header(k, v) } }
            .build()
        val response = runCatching { probeHttp.newCall(request).execute() }.getOrNull() ?: return false
        response.use { return it.code in 200..399 }
    }

    private val probeHttp by lazy {
        http.newBuilder().callTimeout(6, TimeUnit.SECONDS).build()
    }

    private fun enc(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    companion object {
        const val ID = "anivault"
        const val MISSING = "anivault does not have this episode."
        const val UNPLAYABLE = "anivault has no playable file for this episode."
        const val BLOCKED = "anivault could not be reached."
        const val ORIGIN = "https://anivault.bz"
        const val PLAYER = "https://strm.cx"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA = "application/json".toMediaType()

        /**
         * The CDN ignores anivault.bz and wants the embedded player's origin
         * (`playerOrigin` on the episode page). Without it the master and every
         * segment answer 403, which reads as a black screen.
         */
        const val PLAYER_ORIGIN = "https://strm.cx"

        fun playbackHeaders(): Map<String, String> = mapOf(
            "Referer" to "$PLAYER_ORIGIN/",
            "Origin" to PLAYER_ORIGIN,
            "User-Agent" to USER_AGENT,
        )
    }
}

/** One catalog row: the title id used by the episode endpoint, and its watch code. */
internal data class AnivaultShow(val id: String, val watchCode: String)

/** The short-lived grant and the playback cookie an episode page hands out. */
internal data class AnivaultPage(val grant: String, val cookie: String)

internal data class AnivaultBody(val code: Int, val text: String, val cookie: String)

/** `Title || Alt Title || mal:21` — the parts worth searching for. */
internal fun anivaultHintTitles(hint: String?): List<String> =
    hint.orEmpty().split("||")
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.matches(Regex("""(?i)mal:\d+""")) }

internal fun anivaultNormalize(raw: String?): String =
    raw.orEmpty().lowercase().filter { it.isLetterOrDigit() }

/**
 * Best search row for the hint. An exact normalised name wins; a row that only
 * starts with the hint is taken when nothing better exists, so a season suffix
 * does not hide the show.
 */
internal fun anivaultPickShow(payload: String, hint: String?): AnivaultShow? {
    val rows = runCatching { JSONArray(payload) }.getOrNull() ?: return null
    val wants = anivaultHintTitles(hint).map(::anivaultNormalize).filter { it.isNotEmpty() }
    if (wants.isEmpty()) return null
    var prefix: AnivaultShow? = null
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optString("id").trim()
        val code = row.optString("watchCode").trim()
        if (id.isEmpty() || code.isEmpty()) continue
        val names = listOf(row.optString("name"), row.optString("romanizedName"))
            .map(::anivaultNormalize)
            .filter { it.isNotEmpty() }
        val hit = AnivaultShow(id, code)
        if (names.any { name -> wants.any { it == name } }) return hit
        if (prefix == null && names.any { name -> wants.any { name.startsWith(it) || it.startsWith(name) } }) {
            prefix = hit
        }
    }
    return prefix
}

/** Reads `playbackGrant:"…"` out of the episode page and keeps the cookie. */
internal fun anivaultReadPage(html: String, cookie: String): AnivaultPage? {
    val grant = GRANT_RE.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    if (grant.isEmpty()) return null
    return AnivaultPage(grant, cookie)
}

/**
 * The playable rows for the track that matches [mode]. A dub request never
 * falls back to a sub track, and raw only plays a raw track.
 */
internal fun anivaultSources(tracks: JSONArray?, mode: String, cookie: String = ""): List<PlayableSource> {
    if (tracks == null) return emptyList()
    val wanted = when (mode) {
        "dub" -> listOf("dub", "sdub")
        "raw" -> listOf("raw", "sraw")
        else -> listOf("ssub", "sub")
    }
    val rows = ArrayList<JSONObject>(tracks.length())
    for (i in 0 until tracks.length()) {
        tracks.optJSONObject(i)?.let { rows += it }
    }
    val track = wanted.firstNotNullOfOrNull { want ->
        rows.firstOrNull { it.optString("track").trim().equals(want, ignoreCase = true) }
    } ?: return emptyList()
    val streams = track.optJSONArray("streams") ?: return emptyList()
    val audio = when (mode) {
        "dub" -> "DUB"
        "raw" -> "RAW"
        else -> "SUB"
    }
    val out = ArrayList<PlayableSource>(streams.length())
    for (i in 0 until streams.length()) {
        val stream = streams.optJSONObject(i) ?: continue
        val url = stream.optString("url").trim()
        if (!url.startsWith("https://", ignoreCase = true)) continue
        out += PlayableSource(
            url = url,
            headers = AnivaultServer.playbackHeaders() + if (cookie.isBlank()) emptyMap() else mapOf("Cookie" to cookie),
            label = if (audio == "SUB") "Anivault" else "Anivault $audio",
            stripBytes = 0,
            hls = url.contains(".m3u8", ignoreCase = true),
            subtitles = anivaultCaptions(stream.optJSONArray("captions")),
            quality = null,
            audio = audio,
            audioLanguage = requestedAudioLanguage(mode),
        )
    }
    return out.distinctBy { it.url }
}

/** Caption rows from a stream payload. */
internal fun anivaultCaptions(rows: JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val out = ArrayList<SubtitleTrack>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val src = row.optString("src").trim()
        if (!src.startsWith("https://", ignoreCase = true)) continue
        val kind = row.optString("kind").trim()
        if (kind.isNotEmpty() && !kind.equals("subtitles", ignoreCase = true)) continue
        val language = row.optString("language").trim().substringBefore('-').lowercase()
        val label = row.optString("label").trim().ifBlank { language.ifBlank { "Subtitles" } }
        if (out.any { it.url == src }) continue
        out += SubtitleTrack(
            url = src,
            label = label,
            language = language.takeIf { it.isNotBlank() },
            mimeType = strmcxCaptionMime(src),
        )
    }
    return out.sortedBy { if (it.language == "en") 0 else 1 }
}

/** The `<script id="strmcx-stream">` JSON the official player page carries. */
internal fun strmcxRead(html: String): JSONObject? {
    val raw = STRMCX_STREAM_RE.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return runCatching { JSONObject(raw) }.getOrNull()
}

/** Rows from a strm.cx session: one HLS master plus its subtitle tracks. */
internal fun strmcxSources(session: JSONObject, mode: String): List<PlayableSource> {
    val url = session.optString("src").trim()
    if (!url.startsWith("https://", ignoreCase = true)) return emptyList()
    val type = session.optString("src_type")
    val audio = when (mode) {
        "dub" -> "DUB"
        "raw" -> "RAW"
        else -> "SUB"
    }
    return listOf(
        PlayableSource(
            url = url,
            headers = AnivaultServer.playbackHeaders(),
            label = "Anivault",
            stripBytes = 0,
            hls = type.contains("mpegurl", ignoreCase = true) || url.contains(".m3u8", ignoreCase = true),
            subtitles = strmcxSubtitles(session.optJSONArray("tracks")),
            quality = null,
            audio = audio,
            audioLanguage = requestedAudioLanguage(mode),
        ),
    )
}

/** `tracks[]` entries that are subtitles; English leads. */
internal fun strmcxSubtitles(rows: JSONArray?): List<SubtitleTrack> {
    if (rows == null) return emptyList()
    val out = ArrayList<SubtitleTrack>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val file = row.optString("file").trim()
        if (!file.startsWith("https://", ignoreCase = true)) continue
        val kind = row.optString("kind").trim()
        if (kind.isNotEmpty() && !kind.equals("subtitles", ignoreCase = true)) continue
        val lang = row.optString("lang").trim().lowercase()
        val label = row.optString("label").trim().ifBlank { lang.ifBlank { "Subtitles" } }
        if (out.any { it.url == file }) continue
        out += SubtitleTrack(
            url = file,
            label = label,
            language = lang.takeIf { it.isNotBlank() },
            mimeType = strmcxCaptionMime(file),
        )
    }
    return out.sortedBy { if (it.language == "en") 0 else 1 }
}

private val STRMCX_STREAM_RE =
    Regex("""<script[^>]*id="strmcx-stream"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
private val GRANT_RE = Regex("playbackGrant\"?\\s*:\\s*\"([^\"]+)\"")

private fun audioMode(audio: String): String = when {
    audio.equals("dub", ignoreCase = true) -> "dub"
    audio.equals("raw", ignoreCase = true) -> "raw"
    else -> "sub"
}

/**
 * MIME for a strm.cx sidecar. The CDN serves SubStation Alpha (ASS) behind
 * image-looking paths (`…/a/3596….jpeg`), so a suffix-based guess would hand
 * the player a WebVTT parser for an ASS file and fail the whole source.
 */
internal fun strmcxCaptionMime(url: String): String {
    val lower = url.lowercase()
    return when {
        ".srt" in lower -> "application/x-subrip"
        ".ass" in lower || ".ssa" in lower -> "text/x-ssa"
        ".vtt" in lower -> "text/vtt"
        else -> "text/x-ssa"
    }
}
