// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.servers.AnipmEpisodeAudio
import site.anikitty.app.data.servers.AnipmEpisodeAvailability
import site.anikitty.app.data.servers.BuiltInSourceMeta
import site.anikitty.app.data.servers.PlayableSource
import site.anikitty.app.data.servers.ProviderHttp
import site.anikitty.app.data.servers.StreamResolver
import site.anikitty.app.data.servers.StreamServer
import site.anikitty.app.data.servers.SubtitleTrack
import site.anikitty.app.data.servers.requestedAudioLanguage
import site.anikitty.app.data.servers.thumbnailTrackFromJson
import site.anikitty.app.data.skip.malIdFromTitleHint
import site.anikitty.app.data.skip.skipTimesFromJson
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Stream resolver that calls a user-hosted HTTP extension (apiVersion 1).
 */
class HttpExtensionResolver(
    private val manifest: ExtensionManifest,
) : StreamResolver {
    /**
     * Shares DNS, TLS and HTTP/2 sessions with the bundled resolvers
     * ([ProviderHttp]) instead of building them per extension, so a race across
     * many installed extensions reuses warm connections.
     */
    private val resolveClient: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Short-lived client for the protocol 1.3 readiness probe. */
    private val healthClient: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    override val server = StreamServer(
        id = manifest.id,
        name = manifest.name,
        description = buildString {
            if (manifest.description.isNotBlank()) append(manifest.description)
            if (manifest.author.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(manifest.author)
            }
            if (isEmpty()) append("Community extension")
            append(" · v").append(manifest.version)
        },
        iconUrl = manifest.iconUrl,
        siteUrl = manifest.siteUrl ?: manifest.homepage,
    )

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val mode = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
        var endpoint = manifest.resolveEndpoint()
        var payload = resolvePayload(anilistId, episode, mode, titleHint).toString()
        var post = true
        for (hop in 0 until MAX_HOPS) {
            val req = if (post) jsonPost(endpoint, payload) else jsonGet(endpoint)
            val (code, body) = postOnce(req)
            if (code !in 200..299) throw extensionFailure(manifest.name, code, body)
            val sources = parseSources(body, mode)
            if (sources.isNotEmpty()) return@withContext sources
            val next = extensionContinue(body, manifest.baseUrl)
                ?: error("${manifest.name} returned no playable sources")
            if (hop == MAX_HOPS - 1) error("${manifest.name} took too many steps")
            endpoint = next.url
            payload = next.body
            post = next.post
        }
        error("${manifest.name} returned no playable sources")
    }

    fun supportsAvailability(): Boolean = manifest.supportsAvailability()

    fun supportsBatch(): Boolean = manifest.supportsBatch()

    /**
     * Episode map for the title page. Null when this server did not declare
     * `availability`, or the call failed. A miss must not block playback.
     */
    internal suspend fun availability(
        anilistId: Int,
        titleHint: String?,
    ): AnipmEpisodeAvailability? = withContext(Dispatchers.IO) {
        if (!manifest.supportsAvailability() || anilistId <= 0) return@withContext null
        val payload = JSONObject()
            .put("anilistId", anilistId)
            .put("titleHint", titleHint)
        val malId = malIdFromTitleHint(titleHint)
        if (malId > 0) payload.put("malId", malId)
        payload.put("client", clientObject())
        val (code, body) = postOnce(jsonPost(manifest.availabilityEndpoint(), payload.toString()))
        if (code !in 200..299) return@withContext null
        parseAvailability(body)
    }

    /**
     * One call for several episodes. Empty map when this server did not declare
     * `batch`. A failed call throws the same way a single resolve does.
     */
    suspend fun resolveBatch(
        anilistId: Int,
        episodes: List<Int>,
        audio: String,
        titleHint: String?,
    ): Map<Int, List<PlayableSource>> = withContext(Dispatchers.IO) {
        if (!manifest.supportsBatch()) return@withContext emptyMap()
        val wanted = episodes.filter { it > 0 }.distinct().take(8)
        if (anilistId <= 0 || wanted.isEmpty()) return@withContext emptyMap()
        val mode = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
        val items = JSONArray()
        for (episode in wanted) {
            items.put(resolvePayload(anilistId, episode, mode, titleHint))
        }
        val payload = JSONObject().put("items", items).put("client", clientObject()).toString()
        val (code, body) = postOnce(jsonPost(manifest.batchEndpoint(), payload))
        if (code !in 200..299) throw extensionFailure(manifest.name, code, body)
        parseBatch(body, mode)
    }

    /**
     * Protocol 1.4 readiness probe.
     * Null when this server did not declare `health` — a missing probe is not
     * a down mark. False when it declared one and the probe failed, so the
     * race can skip a 30s resolve. True when `ok` is not false.
     */
    suspend fun probeHealth(): Boolean? = withContext(Dispatchers.IO) {
        if (!manifest.supportsHealth()) return@withContext null
        val req = Request.Builder()
            .url(manifest.healthEndpoint())
            .header("Accept", "application/json")
            .header("User-Agent", "AniFuse-ExtensionClient/${ExtensionProtocol.CURRENT}")
            .header("X-AniFuse-Protocol", ExtensionProtocol.CURRENT)
            .get()
            .build()
        runCatching {
            healthClient.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299) return@use false
                val body = resp.body?.string().orEmpty()
                runCatching { JSONObject(body).optBoolean("ok", true) }.getOrDefault(true)
            }
        }.getOrDefault(false)
    }

    /** One retry when the connection drops. HTTP errors are returned as-is. */
    private fun postOnce(req: Request): Pair<Int, String> {
        fun call(): Pair<Int, String> {
            resolveClient.newCall(req).execute().use { resp ->
                return resp.code to resp.body?.string().orEmpty()
            }
        }
        return try {
            call()
        } catch (first: IOException) {
            try {
                call()
            } catch (_: IOException) {
                throw first
            }
        }
    }

    private fun resolvePayload(
        anilistId: Int,
        episode: Int,
        mode: String,
        titleHint: String?,
    ): JSONObject {
        val payload = JSONObject()
            .put("anilistId", anilistId)
            .put("episode", episode)
            .put("audio", mode)
            .put("titleHint", titleHint)
            .put("client", clientObject())
        val malId = malIdFromTitleHint(titleHint)
        if (malId > 0) payload.put("malId", malId)
        return payload
    }

    private fun clientObject(): JSONObject = JSONObject()
        .put("name", "AniFuse")
        .put("version", BuildConfig.VERSION_NAME)
        .put("protocol", ExtensionProtocol.CURRENT)
        .put("apiVersion", ExtensionManifest.SUPPORTED_API)
        .put(
            "capabilities",
            JSONArray().put("availability").put("batch").put("errors").put("namedAudio").put("continue").put("ladder"),
        )
        .put(
            "playback",
            JSONObject()
                .put("hls", true)
                .put("dash", false)
                .put("namedAudio", true)
                .put("stripBytes", true)
                .put("subtitles", JSONArray().put("vtt").put("srt").put("ass")),
        )

    private fun jsonGet(url: String): Request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("User-Agent", "AniFuse-ExtensionClient/${ExtensionProtocol.CURRENT}")
        .header("X-AniFuse-Protocol", ExtensionProtocol.CURRENT)
        .header("X-AniFuse-Version", BuildConfig.VERSION_NAME)
        .get()
        .build()

    private fun jsonPost(url: String, payload: String): Request = Request.Builder()
        .url(url)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .header("User-Agent", "AniFuse-ExtensionClient/${ExtensionProtocol.CURRENT}")
        .header("X-AniFuse-Protocol", ExtensionProtocol.CURRENT)
        .header("X-AniFuse-Version", BuildConfig.VERSION_NAME)
        .post(payload.toRequestBody(JSON_MEDIA))
        .build()

    internal fun parseAvailability(body: String): AnipmEpisodeAvailability? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val rows = root.optJSONArray("episodes") ?: return null
        if (rows.length() == 0) return null
        val episodes = HashMap<Int, AnipmEpisodeAudio>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val number = row.optInt("number", 0).takeIf { it > 0 }
                ?: row.optInt("episode", 0).takeIf { it > 0 }
                ?: continue
            val sub = flag(row, "sub") || flag(row, "is_sub")
            val dub = flag(row, "dub") || flag(row, "is_dub")
            if (!sub && !dub) continue
            episodes[number] = AnipmEpisodeAudio(sub = sub, dub = dub)
        }
        if (episodes.isEmpty()) return null
        return AnipmEpisodeAvailability(
            episodes = episodes,
            subCount = root.optInt("subCount", episodes.count { it.value.sub }),
            dubCount = root.optInt("dubCount", episodes.count { it.value.dub }),
        )
    }

    internal fun parseBatch(body: String, audio: String): Map<Int, List<PlayableSource>> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyMap()
        val rows = root.optJSONArray("results") ?: return emptyMap()
        val out = LinkedHashMap<Int, List<PlayableSource>>()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val episode = row.optInt("episode", 0)
            if (episode <= 0) continue
            if (row.has("error") && !row.isNull("error")) continue
            val sources = row.optJSONArray("sources")?.let { arr ->
                parseSources(JSONObject().put("sources", arr).put("ttlMs", row.optLong("ttlMs", 0L)).toString(), audio)
            } ?: parseSources(row.toString(), audio)
            if (sources.isNotEmpty()) out[episode] = sources
        }
        return out
    }

    private fun flag(row: JSONObject, key: String): Boolean {
        if (!row.has(key) || row.isNull(key)) return false
        return when (val value = row.opt(key)) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            else -> row.optString(key) == "1" || row.optString(key).equals("true", ignoreCase = true)
        }
    }

    internal fun parseSources(body: String, audio: String = "sub"): List<PlayableSource> {
        val root = JSONObject(body)
        val arr = root.optJSONArray("sources") ?: JSONArray()
        val now = System.currentTimeMillis()
        val ttlMs = root.optLong("ttlMs", 0L).takeIf { it > 0L }
        val out = ArrayList<PlayableSource>()
        val priorities = HashMap<String, Int>()
        for (i in 0 until arr.length()) {
            // One malformed entry (bare string, null) must not sink the whole
            // list — skip it and keep the playable sources around it.
            val s = arr.optJSONObject(i) ?: continue
            val url = s.optString("url", "").trim()
            if (!url.startsWith("http")) continue
            // A DRM/encrypted stream cannot play through Media3 here; never
            // offer it as a normal source — and skip its headers/subs work.
            if (s.optBoolean("drm", false) || s.optBoolean("protected", false)) continue
            val headersObj = s.optJSONObject("headers")
            val headers = buildMap {
                if (headersObj != null) {
                    val keys = headersObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, headersObj.optString(k, ""))
                    }
                }
            }.filterValues { it.isNotBlank() }.toMutableMap()
            val referer = s.optString("referer").ifBlank { s.optString("Referer") }.trim()
            if (referer.startsWith("http") && headers.keys.none { it.equals("Referer", true) }) {
                headers["Referer"] = referer
            }
            val origin = s.optString("origin").ifBlank { s.optString("Origin") }.trim()
            if (origin.startsWith("http") && headers.keys.none { it.equals("Origin", true) }) {
                headers["Origin"] = origin
            }
            val subsArr = s.optJSONArray("subtitles")
            val subs = buildList {
                if (subsArr != null) {
                    for (j in 0 until subsArr.length()) {
                        val t = subsArr.getJSONObject(j)
                        val su = t.optString("url", "").trim()
                        if (!su.startsWith("http")) continue
                        add(
                            SubtitleTrack(
                                url = su,
                                label = t.optString("label", "Subs"),
                                language = t.optString("language").takeIf { it.isNotBlank() },
                                mimeType = t.optString("mimeType").takeIf { it.isNotBlank() },
                            ),
                        )
                    }
                }
            }
            val fields = BuiltInSourceMeta.fromExtension(
                quality = s.optString("quality").takeIf { it.isNotBlank() },
                audio = s.optString("audio").takeIf { it.isNotBlank() },
                qualityRating = s.optString("qualityRating").takeIf { it.isNotBlank() },
            )
            val serverName = s.optString("serverName")
                .ifBlank { s.optString("server") }
                .trim()
                .takeIf { it.isNotBlank() }
            val lang = s.optString("audioLanguage")
                .ifBlank { s.optString("language") }
                .trim()
                .takeIf { it.length in 2..8 && !it.contains(':') }
            val trackLanguages = audioTrackLanguages(s.optJSONArray("audioTracks"))
            val wanted = requestedAudioLanguage(audio)
            val namedFromTracks = trackLanguages.size > 1 && wanted in trackLanguages
            val locked = if (namedFromTracks) wanted else lang
            val statedExpiry = s.optLong("expiresAtMs", 0L).takeIf { it > 0L }
            val ttlExpiry = ttlMs?.let { now + it }
            val expiresAt = listOfNotNull(statedExpiry, ttlExpiry).minOrNull() ?: 0L
            if (expiresAt > 0L && expiresAt <= now) continue
            val label = s.optString("label", "Stream").ifBlank { "Stream" }
            val rungs = extensionLadder(s).ifEmpty { listOf(url to label) }
            for ((rungUrl, rungLabel) in rungs) {
            out += PlayableSource(
                url = rungUrl,
                headers = headers,
                label = rungLabel,
                stripBytes = s.optInt("stripBytes", 0).coerceAtLeast(0),
                subtitles = subs,
                quality = fields.quality,
                audio = fields.audio,
                qualityRating = fields.qualityRating,
                thumbnails = thumbnailTrackFromJson(s, headers),
                skip = skipTimesFromJson(s),
                // Extensions serving HLS whose URL path does not say .m3u8
                // (anigato's proxy, deeznuts.txt, .ico variants, MegaPlay
                // masters) flag it so playback forces the HLS pipeline.
                hls = s.optBoolean("hls", false),
                serverName = serverName,
                audioLanguage = locked,
                namedAudio = s.optBoolean("namedAudio", false) || namedFromTracks,
                expiresAtMs = expiresAt,
            )
            val priority = s.optInt("priority", 0)
            if (priority != 0) priorities[rungUrl] = priority
            }
        }
        return out
            .distinctBy { it.url }
            .sortedWith(
                compareByDescending<PlayableSource> { priorities[it.url] ?: 0 }
                    .thenByDescending { qualityHeight(it.label) },
            )
    }

    private fun audioTrackLanguages(tracks: JSONArray?): Set<String> {
        if (tracks == null) return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until tracks.length()) {
            val row = tracks.optJSONObject(i) ?: continue
            val code = row.optString("language")
                .ifBlank { row.optString("lang") }
                .trim()
                .lowercase()
                .substringBefore('-')
            if (code.length == 2) out += code
        }
        return out
    }

    /** 1080p / 720 / HD-style labels so the best listed quality plays first. */
    private fun qualityHeight(label: String): Int {
        Regex("""(\d{3,4})\s*p""", RegexOption.IGNORE_CASE).find(label)?.groupValues?.get(1)
            ?.toIntOrNull()?.let { return it }
        Regex("""\b(2160|1440|1080|720|480|360|240)\b""").find(label)?.groupValues?.get(1)
            ?.toIntOrNull()?.let { return it }
        return when {
            label.contains("4k", true) || label.contains("ultra", true) -> 2160
            label.contains("hd", true) || label.contains("high", true) -> 1080
            label.contains("sd", true) || label.contains("low", true) -> 480
            else -> 0
        }
    }

    private companion object {
        const val MAX_HOPS = 3
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
