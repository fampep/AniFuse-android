// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * On-device [AnimePahe](https://animepahe.pw/) resolve.
 *
 * The catalog stays AniList. AnimePahe is searched by title, its release list
 * names the episode session, and `/play/{show}/{episode}` lists kwik embeds per
 * resolution and audio. The kwik page decodes its packed player into a
 * `uwucdn` HLS master, which plays on this phone.
 *
 * Both the API and kwik sit behind Cloudflare. Plain OkHttp is tried first;
 * when the page is challenged the shared [WebFetchBridge] fetches it inside the
 * site's own WebView context, which is how the phone gets a clearance.
 */
class AnimePaheServer(
    private val cache: ResolveCache? = null,
    private val fetch: WebFetchBridge = WebFetchBridge.Noop,
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "AnimePahe",
        description = "On-device animepahe.pw resolve. Their kwik HLS plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=animepahe.pw&sz=128",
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
        val show = findShow(anilistId, titleHint)
        val entry = findEpisode(show.session, episode, dub)
        val playUrl = "$SITE/play/${show.session}/${entry.session}"
        val page = page(playUrl, "$SITE/")
        val mirrors = animePaheMirrors(page)
        if (mirrors.isEmpty()) error(MISSING)
        val chosen = animePahePickMirror(mirrors, dub) ?: error(if (dub) DUB else MISSING)

        val sources = ArrayList<PlayableSource>()
        for (mirror in chosen) {
            val embed = page(mirror.url, "$SITE/")
            val stream = animePaheStreamUrl(embed) ?: continue
            sources += PlayableSource(
                url = stream,
                headers = playbackHeaders(),
                label = "${mirror.resolution}p",
                hls = true,
                quality = "${mirror.resolution}p",
                audio = if (dub) "DUB" else "SUB",
                audioLanguage = requestedAudioLanguage(if (dub) "dub" else "sub"),
            )
            if (sources.size >= 2) break
        }
        if (sources.isEmpty()) error(BLOCKED)
        cache?.putShow(ID, anilistId, show.session, playUrl)
        namedByServer(sources, server.name)
    }

    private suspend fun findShow(anilistId: Int, titleHint: String?): PaheShow {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { it.isNotBlank() }?.let { session ->
            return PaheShow(session = session, title = "AnimePahe", year = null, type = "", episodes = 0, score = 0.0)
        }
        val titles = animePaheTitles(titleHint)
        if (titles.isEmpty()) error("AnimePahe needs a title to find this show.")
        var best: PaheShow? = null
        var sawPage = false
        for (title in titles.take(2)) {
            val body = runCatching { page(searchUrl(title), "$SITE/") }.getOrNull() ?: continue
            sawPage = true
            val hit = animePahePickShow(animePaheShows(body), title) ?: continue
            if (best == null || hit.score > best.score) best = hit
            if ((best?.score ?: 0.0) >= 90.0) break
        }
        return best ?: error(if (sawPage) MISSING else BLOCKED)
    }

    private suspend fun findEpisode(session: String, episode: Int, dub: Boolean): PaheEpisode {
        val cached = episodeCache[session]
        val now = System.currentTimeMillis()
        if (cached != null && now - cached.first < EPISODE_TTL_MS) {
            animePaheEpisode(cached.second, episode, dub)?.let { return it }
        }
        val first = page("$SITE/api?m=release&id=$session&sort=episode_asc&page=1", "$SITE/")
        episodeCache[session] = now to first
        animePaheEpisode(first, episode, dub)?.let { return it }

        val root = runCatching { JSONObject(first) }.getOrNull() ?: error(if (dub) DUB else MISSING)
        val last = root.optInt("last_page", 1).coerceAtLeast(1)
        val perPage = root.optInt("per_page", 30).coerceAtLeast(1)
        val target = ((episode - 1) / perPage + 1).coerceIn(1, last)
        // One jump to the page that should hold the episode, plus its neighbours;
        // a 1000-episode show must not walk every page inside the resolve race.
        val around = listOf(target - 1, target, target + 1).filter { it in 1..last && it != 1 }
        for (pageNo in around) {
            val body = page("$SITE/api?m=release&id=$session&sort=episode_asc&page=$pageNo", "$SITE/")
            animePaheEpisode(body, episode, dub)?.let { return it }
        }
        error(if (dub) DUB else MISSING)
    }

    /** Direct HTTP first, then the WebView bridge for challenged pages. */
    private suspend fun page(url: String, referer: String): String {
        val direct = runCatching { httpGet(url, referer) }.getOrNull()
        if (direct != null && !animePaheChallenged(direct)) return direct
        val bridged = runCatching { fetch.fetch(url, "GET", null) }.getOrNull()
        if (bridged != null && !animePaheChallenged(bridged)) return bridged
        error(BLOCKED)
    }

    private fun httpGet(url: String, referer: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json, text/html, */*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code !in 200..299) return null
            return response.body?.string()?.takeIf { it.isNotBlank() }
        }
    }

    companion object {
        const val ID = "animepahe"
        const val SITE = "https://animepahe.pw"
        const val MISSING = "AnimePahe does not have this episode."
        const val BLOCKED = "AnimePahe could not be reached."
        const val DUB = "AnimePahe does not have this episode in English."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private const val EPISODE_TTL_MS = 10 * 60 * 1000L
        private val episodeCache = ConcurrentHashMap<String, Pair<Long, String>>()

        internal fun searchUrl(title: String): String {
            val query = java.net.URLEncoder.encode(title.trim(), Charsets.UTF_8.name())
            return "$SITE/api?m=search&q=$query"
        }

        fun playbackHeaders(): Map<String, String> = linkedMapOf(
            "User-Agent" to USER_AGENT,
            "Referer" to "https://kwik.cx/",
            "Origin" to "https://kwik.cx",
            "Accept" to "*/*",
        )
    }
}

/** One AnimePahe search result. */
internal data class PaheShow(
    val session: String,
    val title: String,
    val year: Int?,
    val type: String,
    val episodes: Int,
    val score: Double,
)

/** The release row that carries the kwik embed for one episode. */
internal data class PaheEpisode(
    val session: String,
    val number: Int,
    val audio: String,
    val disc: String,
)

/** A kwik embed listed by the play page for one resolution and audio track. */
internal data class PaheMirror(
    val url: String,
    val resolution: Int,
    val audio: String,
)

internal fun animePaheTitles(titleHint: String?): List<String> =
    titleHint.orEmpty()
        .split("||")
        .map { it.trim() }
        .filter { it.length >= 2 && !it.startsWith("mal:", ignoreCase = true) }
        .distinct()

internal fun animePaheShows(payload: String): List<PaheShow> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<PaheShow>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val session = row.optString("session").trim()
        if (session.isBlank()) continue
        out += PaheShow(
            session = session,
            title = row.optString("title").trim(),
            year = row.optInt("year", 0).takeIf { it > 0 },
            type = row.optString("type").trim(),
            episodes = row.optInt("episodes", 0),
            score = row.optDouble("score", 0.0),
        )
    }
    return out
}

internal fun animePahePickShow(shows: List<PaheShow>, query: String): PaheShow? =
    shows.map { it.copy(score = animePaheScore(query, it.title).toDouble()) }
        .filter { it.score >= 60.0 }
        .maxByOrNull { it.score }

internal fun animePaheScore(query: String, candidate: String): Int {
    val left = animePaheFold(query)
    val right = animePaheFold(candidate)
    if (left.isEmpty() || right.isEmpty()) return 0
    if (left == right) return 100
    val ratio = minOf(left.length, right.length).toDouble() / maxOf(left.length, right.length)
    if (right.startsWith(left) || left.startsWith(right)) return if (ratio >= 0.6) 80 else 30
    if (right.contains(left) || left.contains(right)) return if (ratio >= 0.6) 60 else 25
    return 0
}

internal fun animePaheFold(value: String): String =
    value.lowercase().replace(Regex("[^a-z0-9]"), "")

/** Picks the release row for [episode], preferring the requested audio. */
internal fun animePaheEpisode(payload: String, episode: Int, dub: Boolean): PaheEpisode? {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val rows = root.optJSONArray("data") ?: return null
    val matches = ArrayList<PaheEpisode>()
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val number = row.optInt("episode", -1)
        if (number != episode) continue
        val session = row.optString("session").trim()
        if (session.isBlank()) continue
        matches += PaheEpisode(
            session = session,
            number = number,
            audio = row.optString("audio").trim().lowercase(),
            disc = row.optString("disc").trim().lowercase(),
        )
    }
    if (matches.isEmpty()) return null
    val wanted = if (dub) "eng" else "jpn"
    // Never cross audio: a jpn-only release is not a dub, and the player
    // labels whatever comes back with the requested language.
    val ranked = matches.sortedWith(
        compareByDescending<PaheEpisode> { it.audio == wanted || it.audio.isBlank() }
            .thenByDescending { it.disc == "bd" },
    )
    return ranked.firstOrNull { it.audio == wanted || it.audio.isBlank() }
}

/** kwik embeds from `/play/{show}/{episode}`, newest markup first. */
internal fun animePaheMirrors(html: String): List<PaheMirror> {
    val out = ArrayList<PaheMirror>()
    val button = Regex("(?is)<button\\b[^>]*data-src\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>")
    for (tag in button.findAll(html)) {
        val whole = tag.value
        val url = tag.groupValues[1].trim()
        if (url.isEmpty()) continue
        val resolution = animePaheAttr(whole, "data-resolution").toIntOrNull() ?: 0
        val audio = animePaheAttr(whole, "data-audio").trim().lowercase()
        out += PaheMirror(url, resolution, audio)
    }
    if (out.isEmpty()) {
        // Older markup: one click-to-load div with the default embed.
        val div = Regex("(?is)<div\\b[^>]*class\\s*=\\s*[\"'][^\"']*click-to-load[^\"']*[\"'][^>]*>")
            .find(html)?.value
        val url = div?.let { animePaheAttr(it, "data-url") }.orEmpty()
        if (url.isNotBlank()) out += PaheMirror(url, 1080, "")
    }
    return out
}

/** Highest resolution for the requested audio, then the other audio as backup. */
internal fun animePahePickMirror(mirrors: List<PaheMirror>, dub: Boolean): List<PaheMirror>? {
    val wanted = if (dub) "eng" else "jpn"
    val exact = mirrors.filter { it.audio == wanted }.sortedByDescending { it.resolution }
    if (exact.isNotEmpty()) return exact.take(3)
    if (dub) return null
    val other = mirrors.filter { it.audio.isBlank() || it.audio == "jpn" }.sortedByDescending { it.resolution }
    return other.take(3).ifEmpty { null }
}

/** True when the body is a Cloudflare gate instead of the requested page. */
internal fun animePaheChallenged(body: String): Boolean {
    val head = body.trimStart().take(900).lowercase()
    if (head.startsWith("{") || head.startsWith("[")) return false
    return "just a moment" in head ||
        "attention required" in head ||
        "cf-browser-verification" in head ||
        "checking your browser" in head
}

/** `const source='https://…m3u8'` from a kwik page, unpacked when packed. */
internal fun animePaheStreamUrl(html: String): String? {
    val plain = Regex("""https?://[^'"\s<>]+\.m3u8[^'"\s<>]*""").find(html)?.value
    if (plain != null) return plain
    val unpacked = animePaheUnpack(html) ?: return null
    val fromSource = Regex("""(?:source|file)\s*[=:]\s*['"]([^'"]+\.m3u8[^'"]*)['"]""")
        .find(unpacked)?.groupValues?.getOrNull(1)
    return fromSource ?: Regex("""https?://[^'"\s<>]+\.m3u8[^'"\s<>]*""").find(unpacked)?.value
}

/**
 * Unpacks the P.A.C.K.E.R. `eval(function(p,a,c,k,e,d){…})` blob kwik uses.
 * Returns the decoded script, or null when the page is not packed.
 */
internal fun animePaheUnpack(html: String): String? {
    val marker = "eval(function(p,a,c,k,e,d)"
    val at = html.indexOf(marker)
    if (at < 0) return null
    val callAt = html.indexOf("}(", at)
    if (callAt < 0) return null
    val open = callAt + 1
    val close = animePaheClosingParen(html, open) ?: return null
    val args = animePaheSplitArgs(html.substring(open + 1, close))
    if (args.size < 4) return null
    val payload = animePaheJsString(args[0]) ?: return null
    val base = args[1].trim().toIntOrNull() ?: return null
    val count = args[2].trim().toIntOrNull() ?: return null
    val dictExpr = args[3].trim()
    val splitAt = dictExpr.indexOf(".split(")
    if (splitAt < 0) return null
    val dictRaw = animePaheJsString(dictExpr.substring(0, splitAt)) ?: return null
    val words = dictRaw.split("|")
    if (words.isEmpty()) return null

    val lookup = HashMap<String, String>(count * 2)
    for (index in 0 until count) {
        val token = animePaheBaseWord(index, base)
        lookup[token] = words.getOrElse(index) { token }
    }
    return Regex("\\b\\w+\\b").replace(payload) { match ->
        lookup[match.value] ?: match.value
    }
}

private fun animePaheBaseWord(value: Int, base: Int): String {
    if (base < 2) return value.toString()
    val digits = StringBuilder()
    var n = value
    while (n >= base) {
        digits.append(animePaheBaseChar(n % base))
        n /= base
    }
    digits.append(animePaheBaseChar(n))
    return digits.reverse().toString()
}

private fun animePaheBaseChar(value: Int): Char =
    if (value > 35) (value + 29).toChar() else value.toString(36).first()

private fun animePaheClosingParen(text: String, openIndex: Int): Int? {
    var depth = 0
    var quote: Char? = null
    var escaped = false
    for (i in openIndex until text.length) {
        val ch = text[i]
        if (quote != null) {
            if (escaped) escaped = false
            else if (ch == '\\') escaped = true
            else if (ch == quote) quote = null
            continue
        }
        when (ch) {
            '\'', '"', '`' -> quote = ch
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return i
            }
        }
    }
    return null
}

private fun animePaheSplitArgs(text: String): List<String> {
    val out = ArrayList<String>()
    val current = StringBuilder()
    var depth = 0
    var quote: Char? = null
    var escaped = false
    for (ch in text) {
        if (quote != null) {
            current.append(ch)
            if (escaped) escaped = false
            else if (ch == '\\') escaped = true
            else if (ch == quote) quote = null
            continue
        }
        when (ch) {
            '\'', '"', '`' -> {
                quote = ch
                current.append(ch)
            }
            '(', '[', '{' -> {
                depth++
                current.append(ch)
            }
            ')', ']', '}' -> {
                depth--
                current.append(ch)
            }
            ',' -> if (depth == 0) {
                out += current.toString()
                current.clear()
            } else {
                current.append(ch)
            }
            else -> current.append(ch)
        }
    }
    if (current.isNotBlank()) out += current.toString()
    return out
}

/** Reads a JS single- or double-quoted literal, unescaping `\\` and the quote. */
private fun animePaheJsString(raw: String): String? {
    val text = raw.trim()
    if (text.length < 2) return null
    val quote = text.first()
    if (quote != '\'' && quote != '"') return null
    val body = text.substring(1, text.length - 1)
    val out = StringBuilder(body.length)
    var i = 0
    while (i < body.length) {
        val ch = body[i]
        if (ch == '\\' && i + 1 < body.length) {
            when (val next = body[i + 1]) {
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                '\\' -> out.append('\\')
                '\'' -> out.append('\'')
                '"' -> out.append('"')
                else -> out.append(next)
            }
            i += 2
        } else {
            out.append(ch)
            i++
        }
    }
    return out.toString()
}

private fun animePaheAttr(tag: String, name: String): String {
    val match = Regex("(?i)(?:^|\\s)${Regex.escape(name)}\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").find(tag)
        ?: return ""
    return match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }.orEmpty()
}
