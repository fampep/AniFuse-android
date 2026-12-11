// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * On-device anizone.to resolve.
 *
 * AniList stays the catalog. Search is the site's anime search page. A card
 * matches only when one of its titles is the same name. The episode page is
 * `/anime/{id}/{number}` (and the same path under `index.php`). That page
 * embeds the HLS master and its subtitle tracks in a `vidstackPlayer`
 * component. anizone.to serves the Japanese master with softsubs, so a dub
 * resolve is a real miss. Playback stays on this phone.
 */
class AnizoneServer(
    private val cache: ResolveCache? = null,
    private val pages: WebPageBridge = WebPageBridge.Noop,
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "anizone",
        description = "On-device anizone.to resolve. Japanese audio with English softsubs (sub only).",
        iconUrl = "https://www.google.com/s2/favicons?domain=anizone.to&sz=128",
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
        val dub = audio.equals("dub", ignoreCase = true)
        val show = findShow(anilistId, titleHint)
        val page = openPage(anizoneEpisodeUrls(show.slug, episode))
        val offer = anizoneChoose(anizoneOffers(page.text), dub)
            ?: error(if (dub) NO_DUB else MISSING)
        val playlist = read(offer.url, mediaHeaders()) ?: error(BLOCKED)
        if (anizoneBlocked(playlist.code, playlist.text)) error(BLOCKED)
        if (playlist.code !in 200..299) error(MISSING)
        listOf(
            anizonePlayable(
                url = offer.url,
                playlist = playlist.text,
                dub = offer.english,
                tracks = offer.tracks,
                userAgent = USER_AGENT,
            ) ?: error(MISSING),
        )
    }

    private suspend fun findShow(anilistId: Int, titleHint: String?): AnizoneShow {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { anizoneSlug(it) }?.let { slug ->
            return AnizoneShow(slug, titleHint.orEmpty(), emptyList())
        }
        val title = FlixCrypto.cleanTitle(titleHint)
        if (title.isBlank()) error("anizone needs a title to find this show.")
        for (query in anizoneQueries(title)) {
            val page = openPage(anizoneSearchUrls(query))
            val show = anizonePickShow(anizoneSearchHits(page.text), title) ?: continue
            cache?.putShow(ID, anilistId, show.slug, "$ORIGIN/anime/${show.slug}")
            return show
        }
        error(MISSING)
    }

    private suspend fun openPage(urls: List<String>): HttpText {
        var blocked = false
        for (url in urls) {
            val body = read(url, siteHeaders())
            if (body == null) {
                blocked = true
                continue
            }
            if (anizoneBlocked(body.code, body.text)) {
                blocked = true
                continue
            }
            if (body.code == 404) continue
            if (body.code !in 200..299) {
                blocked = true
                continue
            }
            if (body.text.isBlank()) continue
            // Client-rendered pages return an app shell with no cards in it.
            if (anizoneSearchHits(body.text).isEmpty() && anizoneOffers(body.text).isEmpty()) {
                pages.render(url)?.let { rendered ->
                    if (anizoneSearchHits(rendered).isNotEmpty() || anizoneOffers(rendered).isNotEmpty()) {
                        return HttpText(200, rendered)
                    }
                }
            }
            return body
        }
        // Everything looked blocked: let the page's own JS run once before giving up.
        for (url in urls) {
            pages.render(url)?.let { rendered ->
                if (anizoneSearchHits(rendered).isNotEmpty() || anizoneOffers(rendered).isNotEmpty()) {
                    return HttpText(200, rendered)
                }
            }
        }
        error(if (blocked) BLOCKED else MISSING)
    }

    private fun read(url: String, headers: Map<String, String>): HttpText? {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        val response = runCatching { http.newCall(builder.build()).execute() }.getOrNull() ?: return null
        response.use { return HttpText(it.code, it.body?.string().orEmpty()) }
    }

    private fun siteHeaders(): Map<String, String> = mapOf(
        "Accept" to "text/html,application/xhtml+xml",
        "Referer" to "$ORIGIN/",
        "User-Agent" to USER_AGENT,
    )

    private fun mediaHeaders(): Map<String, String> = mapOf(
        "Accept" to "application/vnd.apple.mpegurl,application/x-mpegURL,*/*",
        "Referer" to "$ORIGIN/",
        "Origin" to ORIGIN,
        "User-Agent" to USER_AGENT,
    )

    private data class HttpText(val code: Int, val text: String)

    companion object {
        const val ID = "anizone"
        const val MISSING = "anizone does not have this episode."
        const val NO_DUB = "anizone has no English dub — it serves Japanese audio with softsubs only."
        const val BLOCKED = "anizone could not be reached."
        const val ORIGIN = "https://anizone.to"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}

internal data class AnizoneShow(
    val slug: String,
    val title: String,
    val aliases: List<String>,
)

internal data class AnizoneOffer(
    val url: String,
    val english: Boolean,
    val tracks: List<SubtitleTrack>,
)

internal fun anizoneSlug(value: String): Boolean = SLUG.matches(value)

/**
 * anizone.to keeps apostrophes as backticks ("Beyond Journey`s End") and
 * searches its own titles as a plain substring, so a query carrying a real
 * apostrophe comes back empty. Ask with the site's spelling first, then plain.
 */
internal fun anizoneQueries(title: String): List<String> {
    val full = title.trim()
    if (full.isEmpty()) return emptyList()
    val head = full.substringBefore(':').trim()
    return listOf(anizoneSiteSpelling(full), full, anizoneSiteSpelling(head), head)
        .filter { it.isNotEmpty() }
        .distinct()
}

private fun anizoneSiteSpelling(query: String): String = query.replace(APOSTROPHE, "`")

internal fun anizoneSearchUrls(query: String): List<String> {
    val q = URLEncoder.encode(query, Charsets.UTF_8.name()).replace("+", "%20")
    return listOf(
        "${AnizoneServer.ORIGIN}/anime?search=$q",
        "${AnizoneServer.ORIGIN}/index.php/anime?search=$q",
    )
}

internal fun anizoneEpisodeUrls(slug: String, episode: Int): List<String> {
    require(anizoneSlug(slug))
    require(episode > 0)
    return listOf(
        "${AnizoneServer.ORIGIN}/anime/$slug/$episode",
        "${AnizoneServer.ORIGIN}/index.php/anime/$slug/$episode",
    )
}

internal fun anizoneSearchHits(html: String): List<AnizoneShow> {
    val page = anizoneHtml(html)
    val shows = ArrayList<AnizoneShow>()
    val seen = HashSet<String>()
    // The index/search page is an Alpine component: `items: JSON.parse('[…]')`.
    for (match in ITEMS_JSON.findAll(page)) {
        val arr = runCatching { JSONArray(anizoneJsString(match.groupValues[1])) }.getOrNull() ?: continue
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val slug = item.optString("slug").trim()
            if (slug.isEmpty() || !anizoneSlug(slug) || !seen.add(slug)) continue
            val titles = anizoneItemTitles(item)
            if (titles.isEmpty()) continue
            shows += AnizoneShow(slug, titles.first(), titles.drop(1))
        }
    }
    return shows
}

internal fun anizonePickShow(hits: List<AnizoneShow>, titleHint: String): AnizoneShow? {
    val want = anizoneNormalize(titleHint)
    if (want.isBlank()) return null
    val exact = hits.filter { show ->
        anizoneNormalize(show.title) == want || show.aliases.any { anizoneNormalize(it) == want }
    }
    if (exact.isEmpty()) return null
    return exact.minByOrNull { show ->
        if (anizoneNormalize(show.title) == want) 0 else 1
    }
}

internal fun anizoneOffers(html: String): List<AnizoneOffer> {
    val page = anizoneHtml(html)
    val offers = ArrayList<AnizoneOffer>()
    val seen = HashSet<String>()
    // The episode page embeds `vidstackPlayer(JSON.parse('{…}'))` with `src`
    // (the HLS master) and a `subtitles` array beside it.
    for (match in VIDSTACK.findAll(page)) {
        val obj = runCatching { JSONObject(anizoneJsString(match.groupValues[1])) }.getOrNull() ?: continue
        val url = obj.optString("src").trim()
        if (!anizoneMediaUrl(url) || !seen.add(url)) continue
        // anizone.to serves the Japanese master with softsubs; no separate
        // English-audio file is on the page, so a dub resolve is a real miss.
        offers += AnizoneOffer(url, english = false, tracks = anizoneTracks(obj))
    }
    return offers
}

internal fun anizoneChoose(offers: List<AnizoneOffer>, dub: Boolean): AnizoneOffer? {
    if (dub) return offers.firstOrNull { it.english }
    return offers.firstOrNull { !it.english }
}

internal fun anizoneBlocked(code: Int, body: String): Boolean {
    if (code == 403 || code == 429 || code == 503) return true
    val head = body.take(5_000).lowercase()
    return "just a moment" in head ||
        "cf-browser-verification" in head ||
        "challenge-platform" in head ||
        "attention required" in head ||
        "you have been blocked" in head
}

internal fun anizonePlayable(
    url: String,
    playlist: String,
    dub: Boolean,
    tracks: List<SubtitleTrack>,
    userAgent: String,
): PlayableSource? {
    if (!url.startsWith("https://")) return null
    if (!playlist.trimStart().startsWith("#EXTM3U")) return null
    val mode = if (dub) "dub" else "sub"
    val fields = BuiltInSourceMeta.anizone(anizoneBestVariant(playlist), mode)
    return PlayableSource(
        url = url,
        headers = mapOf(
            "Referer" to "${AnizoneServer.ORIGIN}/",
            "Origin" to AnizoneServer.ORIGIN,
            "User-Agent" to userAgent,
        ),
        label = fields.quality ?: if (dub) "DUB" else "SUB",
        stripBytes = 0,
        subtitles = tracks,
        quality = fields.quality,
        audio = fields.audio,
        qualityRating = fields.qualityRating,
        hls = !url.contains(".m3u8", ignoreCase = true),
        audioLanguage = requestedAudioLanguage(mode),
    )
}

private fun anizoneItemTitles(item: JSONObject): List<String> {
    val titles = LinkedHashSet<String>()
    item.optString("main_title").trim().takeIf { it.isNotEmpty() }?.let { titles += it }
    val list = item.optJSONObject("title_list")
    if (list != null) {
        val keys = list.keys()
        while (keys.hasNext()) {
            list.optString(keys.next()).trim().takeIf { it.isNotEmpty() }?.let { titles += it }
        }
    }
    return titles.toList()
}

private fun anizoneTracks(obj: JSONObject): List<SubtitleTrack> {
    val arr = obj.optJSONArray("subtitles") ?: return emptyList()
    val tracks = ArrayList<SubtitleTrack>()
    for (i in 0 until arr.length()) {
        val track = arr.optJSONObject(i) ?: continue
        val file = track.optString("file").trim()
        if (!file.startsWith("https://")) continue
        val language = track.optString("language").trim()
        val title = track.optString("title").trim()
        val format = track.optString("format").trim().lowercase()
        val mime = when (format) {
            "srt" -> "application/x-subrip"
            "ass", "ssa" -> "text/x-ssa"
            else -> "text/vtt"
        }
        tracks += SubtitleTrack(
            url = file,
            label = title.ifBlank { language.ifBlank { "Subtitles" } },
            language = language.takeIf { it.isNotEmpty() },
            mimeType = mime,
        )
    }
    return tracks
}

private fun anizoneMediaUrl(url: String): Boolean =
    url.startsWith("https://") && " " !in url && url.length < 2_000

private fun anizoneBestVariant(playlist: String): String {
    var best = ""
    var bestHeight = -1
    for (line in playlist.lineSequence()) {
        if (!line.contains("RESOLUTION", ignoreCase = true)) continue
        val height = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
            .find(line)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
            ?: continue
        if (height > bestHeight) {
            bestHeight = height
            best = line
        }
    }
    return best
}

private fun anizoneHtml(raw: String): String =
    raw.replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#34;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")

internal fun anizoneNormalize(raw: String): String =
    raw.lowercase()
        .replace(APOSTROPHE, "")
        .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
        .trim()

private fun anizoneJsString(raw: String): String {
    val out = StringBuilder()
    var index = 0
    while (index < raw.length) {
        val char = raw[index]
        if (char != '\\' || index + 1 >= raw.length) {
            out.append(char)
            index += 1
            continue
        }
        when (val next = raw[index + 1]) {
            'u' -> {
                if (index + 5 >= raw.length) {
                    out.append(char)
                    index += 1
                    continue
                }
                val code = raw.substring(index + 2, index + 6).toIntOrNull(16)
                if (code == null) {
                    out.append(char)
                    index += 1
                } else {
                    out.append(code.toChar())
                    index += 6
                }
            }
            '\\', '\'', '"', '/' -> {
                out.append(next)
                index += 2
            }
            'n' -> {
                out.append('\n')
                index += 2
            }
            else -> {
                out.append(next)
                index += 2
            }
        }
    }
    return out.toString()
}

private val SLUG = Regex("""[a-z0-9]+""")

/** Every apostrophe spelling, including the backtick anizone.to stores. */
private val APOSTROPHE = Regex("['\u2018\u2019\u02BC\u00B4\u2032`]")

/** The anime index / search list: `items: JSON.parse('[…]')` (Alpine x-data). */
private val ITEMS_JSON = Regex("""items\s*:\s*JSON\.parse\(\s*'((?:\\.|[^'\\])*)'\s*\)""")

/** The episode player: `vidstackPlayer(JSON.parse('{…}'))` carries `src` + `subtitles`. */
private val VIDSTACK = Regex("""vidstackPlayer\(\s*JSON\.parse\(\s*'((?:\\.|[^'\\])*)'\s*\)\s*\)""")
