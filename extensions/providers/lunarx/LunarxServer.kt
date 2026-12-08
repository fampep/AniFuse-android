// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume

/**
 * On-device [Lunar](https://lunarx.lol/) resolve.
 *
 * `/anime/{anilistId}/{season}/{episode}` is their watch page. The player can
 * source an episode either from Lunar's own servers (`nero`, `yuki`, `sora`, …)
 * or from the third-party FlixCloud mirror the page itself defaults to.
 *
 * Their own servers now answer with opaque tokens the page decodes in the
 * bundle, so when no plain URL comes back the FlixCloud embed from
 * `/api/3rdprovider` is unwrapped on the phone. Only if that fails too is the
 * page opened in a hidden WebView and its playlist reused.
 */
class LunarxServer(
    private val cache: ResolveCache? = null,
    private val streams: WebStreamSniffer = WebStreamSniffer.Noop,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Lunar",
        description = "On-device lunarx.lol resolve. Lunar's servers, with its FlixCloud mirror when they hand out tokens.",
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
        if (providers.isEmpty()) {
            lunarFlixSource(anilistId, episode, lane)?.let { flix ->
                cache?.putShow(ID, anilistId, "$anilistId:$episode", pageUrl)
                return@withContext namedByServer(listOf(flix), server.name)
            }
            error(if (dub) DUB else MISSING)
        }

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

        // Lunar's own servers now answer with opaque tokens only, and the
        // watch page itself defaults to the third-party FlixCloud mirror.
        // That embed is listed by /api/3rdprovider and this phone can unwrap
        // it, so try it before opening a hidden WebView.
        lunarFlixSource(anilistId, episode, lane)?.let { flix ->
            cache?.putShow(ID, anilistId, "$anilistId:$episode", pageUrl)
            return@withContext namedByServer(listOf(flix), server.name)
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

    /**
     * The third-party mirror Lunar's own watch page plays. `/api/3rdprovider`
     * lists FlixCloud embeds for the episode; [openFlixEmbed] unwraps one on
     * this phone. Any failure stays quiet so the WebView sniffer can still try.
     */
    private suspend fun lunarFlixSource(anilistId: Int, episode: Int, lane: String): PlayableSource? {
        val body = try {
            get("$API/api/3rdprovider?anilist=$anilistId&episode=$episode")
        } catch (err: CancellationException) {
            throw err
        } catch (err: Throwable) {
            null
        } ?: return null
        for (embed in lunarThirdPartyEmbeds(body, lane)) {
            val opened = try {
                openFlixEmbed(embed.playerUrl, lane, embed.server)
            } catch (err: CancellationException) {
                throw err
            } catch (err: Throwable) {
                null
            }
            if (opened != null) return opened
        }
        return null
    }

    /** FlixCloud embed → playlist key, segment mask and clear HLS master. */
    private suspend fun openFlixEmbed(pageUrl: String, lane: String, server: String): PlayableSource {
        val page = getRaw(pageUrl, referer = "$FLIX_ORIGIN/", accept = "text/html")
        if (page.timedOut) error(TIMEOUT)
        if (page.challenged) error(FLIX_BLOCKED)
        if (page.code == 404) error(FLIX_MISSING)
        if (page.code !in 200..299) error(lunarFlixFailure(page.code, page.body))
        coroutineContext.ensureActive()

        val raw = FlixCrypto.extractEmbedData(page.body) ?: error(lunarFlixFailure(page.code, page.body))
        val data = JSONObject(FlixCrypto.jsObjectToJson(raw))
        val seed = data.optString("obfuscation_seed")
        val wasm = Base64.getDecoder().decode(data.optString("w_payload"))
        if (seed.length < 8 || wasm.isEmpty()) error(FLIX_MISSING)
        val names = FlixCrypto.fieldNames(seed)
        val token = data.optString(names.tokenField)
        val frag2 = flixDecode(data.optString(names.keyFrag2Field))
        val node = data.getJSONObject("obfuscated_crypto_data")
            .getJSONObject(names.container)
            .getJSONArray(names.array)
            .getJSONObject(0)
            .getJSONObject(names.objectName)
        val frag1 = flixDecode(node.getString(names.keyField))
        val iv = flixDecode(node.getString(names.ivField))
        if (token.isBlank()) error(FLIX_MISSING)

        val tokenBody = getRaw("$FLIX_ORIGIN/api/m3u8/$token", referer = pageUrl, accept = "application/json")
        if (tokenBody.timedOut) error(TIMEOUT)
        if (tokenBody.challenged) error(FLIX_BLOCKED)
        if (tokenBody.code !in 200..299) error(lunarFlixFailure(tokenBody.code, tokenBody.body))
        coroutineContext.ensureActive()

        val tokenJson = JSONObject(tokenBody.body)
        val vidKey = FlixCrypto.sha256Hex(token + "vid").take(10)
        val keyKey = FlixCrypto.sha256Hex(token + "key").take(10)
        val url = FlixCrypto.decryptStreamUrl(
            wasm = wasm,
            frag1 = frag1,
            frag2 = frag2,
            keyFrag = flixDecode(tokenJson.getString(keyKey)),
            seed = seed,
            iv = iv,
            ciphertext = flixDecode(tokenJson.getString(vidKey)),
        )
        if (!url.startsWith("http")) error(FLIX_MISSING)

        val key = FlixCrypto.playlistKey(wasm)
        val playlist = fetchFlixPlaylist(url, key)
        if (!playlist.startsWith("#EXTM3U")) error(FLIX_MISSING)
        val tuned = FlixCrypto.preferAudio(playlist, lane == "dub")
        val variant = tuned.lineSequence().firstOrNull { it.startsWith("#EXT-X-STREAM-INF") }.orEmpty()
        val fields = BuiltInSourceMeta.anirex(variant, lane)
        val mask = FlixCrypto.parseSegmentMask(page.body) ?: FlixCrypto.fallbackSegmentMask
        val headers = flixHeaders()
        return PlayableSource(
            url = url,
            headers = headers,
            label = fields.quality ?: server.ifBlank { "sv-2" },
            stripBytes = 0,
            subtitles = flixSubtitles(data),
            quality = fields.quality,
            audio = fields.audio,
            flix = FlixUnwrap(
                playlistKey = Base64.getEncoder().encodeToString(key),
                segmentMask = Base64.getEncoder().encodeToString(mask),
                englishAudio = lane == "dub",
            ),
            thumbnails = thumbnailTrackFromJson(data, headers),
            skip = site.anikitty.app.data.skip.skipTimesFromJson(data),
        )
    }

    private suspend fun fetchFlixPlaylist(url: String, key: ByteArray): String {
        val response = getRaw(url, referer = "$FLIX_ORIGIN/", accept = "*/*")
        if (response.timedOut) error(TIMEOUT)
        if (response.challenged) error(FLIX_BLOCKED)
        if (response.code !in 200..299) error(FLIX_MISSING)
        return FlixCrypto.decryptPlaylist(response.body, key)
    }

    /**
     * Raw GET for the embed, its token and the obfuscated playlist. The JSON
     * [get] above cannot carry the navigation headers FlixCloud checks.
     */
    private suspend fun getRaw(url: String, referer: String, accept: String): Reply {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", accept)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .header("Origin", flixOriginOf(referer))
            .header("Sec-Fetch-Site", "same-origin")
        if (accept.contains("text/html", ignoreCase = true)) {
            builder.header("Sec-Fetch-Dest", "iframe")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-User", "?1")
                .header("Upgrade-Insecure-Requests", "1")
        } else {
            builder.header("Sec-Fetch-Dest", "empty")
                .header("Sec-Fetch-Mode", "cors")
        }
        val call = http.newCall(builder.build())
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            try {
                call.execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (cont.isActive) {
                        cont.resume(
                            Reply(
                                code = response.code,
                                body = body,
                                challenged = providerChallenged(response.code, body),
                            ),
                        )
                    }
                }
            } catch (err: IOException) {
                if (!cont.isActive || call.isCanceled()) return@suspendCancellableCoroutine
                val timedOut = err is SocketTimeoutException ||
                    (err.message?.contains("timeout", ignoreCase = true) == true)
                cont.resume(Reply(0, "", challenged = false, timedOut = timedOut))
            }
        }
    }

    private data class Reply(
        val code: Int,
        val body: String,
        val challenged: Boolean,
        val timedOut: Boolean = false,
    )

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
        const val TIMEOUT = "Lunar timed out."
        const val FLIX_MISSING = "Lunar has no working mirror for this episode."
        const val FLIX_BLOCKED = "Lunar's mirror could not be reached."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        /** FlixCloud wants its own origin on the playlist and segments. */
        internal fun flixHeaders(): Map<String, String> = linkedMapOf(
            "User-Agent" to USER_AGENT,
            "Referer" to "$FLIX_ORIGIN/",
            "Origin" to FLIX_ORIGIN,
            "Accept" to "*/*",
        )

        private const val FLIX_ORIGIN = "https://flixcloud.cc"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(16, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .cookieJar(FlixCookieJar.jar)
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
        when {
            // "sv-2" is SV-2, not Sv-2: short tags are acronyms.
            part.length == 2 && part.all { it.isLetter() } -> part.uppercase()
            else -> part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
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

/** One FlixCloud mirror from Lunar's `/api/3rdprovider` answer. */
internal data class LunarThirdPartyEmbed(
    val playerUrl: String,
    val server: String,
    val audio: String,
)

/**
 * Mirrors `/api/3rdprovider?anilist=&episode=` lists for the episode. Lunar
 * keeps the third-party embeds under `data`, each with a `player_url`.
 */
internal fun lunarThirdPartyEmbeds(payload: String, lane: String): List<LunarThirdPartyEmbed> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("data") ?: return emptyList()
    val dub = lane.equals("dub", ignoreCase = true)
    val out = ArrayList<LunarThirdPartyEmbed>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val url = row.optString("player_url").trim()
        if (!url.startsWith("http")) continue
        val audio = row.optString("audio").trim().ifBlank { "dual" }
        if (!lunarAudioMatches(audio, dub)) continue
        out += LunarThirdPartyEmbed(
            playerUrl = url,
            server = row.optString("server").trim().ifBlank { "sv-2" },
            audio = audio,
        )
    }
    return out
}

/** "dual" plays both; a one-language embed never crosses over. */
internal fun lunarAudioMatches(audio: String, dub: Boolean): Boolean {
    val value = audio.trim().lowercase()
    if (value.isEmpty() || value == "dual" || value == "both") return true
    return if (dub) {
        value == "dub" || value == "en" || "english" in value
    } else {
        value == "sub" || value == "ja" || "japanese" in value
    }
}

/** Subtitles the FlixCloud embed state for the stream. */
private fun flixSubtitles(data: JSONObject): List<SubtitleTrack> {
    val rows = data.optJSONArray("subtitles") ?: return emptyList()
    val out = ArrayList<SubtitleTrack>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val url = row.optString("url").trim()
        if (!url.startsWith("http")) continue
        val label = row.optString("language").ifBlank { "Subtitles" }
        out += SubtitleTrack(
            url = url,
            label = label,
            language = flixLanguageCode(label),
            mimeType = "text/vtt",
        )
        if (out.size >= 12) break
    }
    return out.sortedBy { if (it.language == "en") 0 else 1 }
}

private fun flixLanguageCode(label: String): String? = when {
    label.contains("english", ignoreCase = true) -> "en"
    label.contains("japanese", ignoreCase = true) -> "ja"
    label.contains("spanish", ignoreCase = true) -> "es"
    label.contains("portuguese", ignoreCase = true) -> "pt"
    label.contains("french", ignoreCase = true) -> "fr"
    label.contains("german", ignoreCase = true) -> "de"
    label.contains("arabic", ignoreCase = true) -> "ar"
    label.contains("chinese", ignoreCase = true) -> "zh"
    label.contains("korean", ignoreCase = true) -> "ko"
    label.contains("thai", ignoreCase = true) -> "th"
    else -> null
}

private fun flixDecode(text: String): ByteArray = Base64.getDecoder().decode(text)

private fun flixOriginOf(url: String): String {
    val bare = url.substringBefore('?')
    val scheme = bare.substringBefore("://", "")
    if (scheme.isEmpty()) return bare
    val host = bare.substringAfter("://").substringBefore('/')
    return "$scheme://$host"
}

private fun lunarFlixFailure(code: Int, body: String): String = providerHttpFailure(
    code = code,
    body = body,
    missing = LunarxServer.FLIX_MISSING,
    blocked = LunarxServer.FLIX_BLOCKED,
    challenged = providerChallenged(code, body),
)

