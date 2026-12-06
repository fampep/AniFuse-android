// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume

/**
 * On-device [Miruro](https://miruro.cx/) resolve.
 *
 * Search hits `/api/search/browse` when Cloudflare allows it. Otherwise the
 * search page already lists the match: `items:[{id, external_ids.anilist}]`
 * plus an `/info/{id}/{slug}` card. The watch page embeds every mirror with
 * the Referer that mirror requires. Sending miruro.cx instead makes the CDN
 * answer 403, so each file keeps the header the page stated.
 */
class MiruroServer(
    private val cfClearance: AnipmCfClearance = AnipmCfClearance.Noop,
    private val pages: WebPageBridge = WebPageBridge.Noop,
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(false)
        .build(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "Miruro",
        description = "On-device miruro.cx resolve. HLS masters with soft subs.",
        iconUrl = "https://www.google.com/s2/favicons?domain=miruro.cx&sz=128",
        siteUrl = SITE,
    )

    /** Renders cost seconds; remember the match for the session. */
    private val showCache = java.util.concurrent.ConcurrentHashMap<String, Show>()

    override suspend fun resolve(
        anilistId: Int,
        episode: Int,
        audio: String,
        titleHint: String?,
    ): List<PlayableSource> = withContext(Dispatchers.IO) {
        require(anilistId > 0) { "anilistId required" }
        require(episode > 0) { "episode required" }
        val mode = if (audio.equals("dub", ignoreCase = true)) "dub" else "sub"
        val hint = titleHint?.trim().orEmpty()
        if (hint.isBlank()) error("Miruro needs a title to search.")

        val show = search(hint, anilistId) ?: error(MISSING)
        coroutineContext.ensureActive()

        val page = watchPage(show, episode, mode)
        coroutineContext.ensureActive()
        var playback = miruroPlayableSources(page, mode)
        if (playback.isEmpty()) {
            // One page usually carries sub and dub. A page that only rendered
            // the other audio still gets a second look before the episode is missing.
            val other = if (mode == "dub") "sub" else "dub"
            playback = miruroPlayableSources(watchPage(show, episode, other), other)
        }
        if (playback.isEmpty()) error(MISSING)
        namedByServer(playback, server.name)
    }

    private suspend fun search(title: String, anilistId: Int): Show? {
        val cacheKey = "$anilistId|$title"
        showCache[cacheKey]?.let { return it }
        val queryTitle = miruroSearchQueries(title).firstOrNull() ?: title
        val query = URLEncoder.encode(queryTitle, "UTF-8")
        val url = "$SITE/api/search/browse?q=$query&limit=8&type=ANIME"
        var reply = get(url, referer = "$SITE/search?q=$query", accept = "application/json")
        if (reply.challenged) {
            val cookie = ensureCookie()
            if (cookie.isNotBlank()) {
                reply = get(url, referer = "$SITE/search?q=$query", accept = "application/json", cookie = cookie)
            }
        }
        if (reply.challenged || reply.code !in 200..299) {
            return searchFromPage(title, anilistId)?.also { showCache[cacheKey] = it }
        }
        val root = runCatching { JSONObject(reply.body) }.getOrNull()
            ?: return searchFromPage(title, anilistId)?.also { showCache[cacheKey] = it }
        val rows = root.optJSONArray("data") ?: return searchFromPage(title, anilistId)
        var fallback: Show? = null
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val show = showFromRow(row, title) ?: continue
            if (show.anilistId == anilistId && anilistId > 0) {
                showCache[cacheKey] = show
                return show
            }
            if (fallback == null) fallback = show
        }
        val chosen = fallback?.takeIf { rows.length() == 1 && (anilistId <= 0 || it.anilistId == anilistId) }
        chosen?.let { showCache[cacheKey] = it }
        return chosen ?: searchFromPage(title, anilistId)?.also { showCache[cacheKey] = it }
    }

    private fun showFromRow(row: JSONObject, title: String): Show? {
        val id = row.optString("id").ifBlank { row.optString("anime_id") }.trim()
        if (id.length < 16) return null
        val titleRow = row.optJSONObject("title")
        val english = titleRow?.optString("english").orEmpty()
        val romaji = titleRow?.optString("romaji").orEmpty()
        val native = titleRow?.optString("native").orEmpty()
        val name = listOf(english, romaji, native, row.optString("title"))
            .firstOrNull { it.isNotBlank() && it != "null" }
            .orEmpty()
            .ifBlank { title }
        val slug = row.optString("slug").ifBlank {
            slugify(romaji.ifBlank { english.ifBlank { name } })
        }
        return Show(
            id = id,
            slug = slug,
            title = name,
            anilistId = miruroJsonAnilist(row),
        )
    }

    /**
     * The search page lists `/info/{id}/{slug}` and embeds
     * `external_ids.anilist`. A rendered page is only the fallback.
     */
    private suspend fun searchFromPage(title: String, anilistId: Int): Show? {
        var fallback: Show? = null
        for (query in miruroSearchQueries(title)) {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val page = get("$SITE/search?q=$encoded", referer = "$SITE/", accept = "text/html")
            var html = if (page.code in 200..299) page.body else ""
            var cards = miruroSearchCards(html)
            if (cards.isEmpty()) {
                html = pages.render("$SITE/search?q=$encoded") ?: continue
                cards = miruroSearchCards(html)
            }
            if (cards.isEmpty()) continue
            if (anilistId > 0) {
                cards.firstOrNull { it.anilistId == anilistId }?.let { return it.asShow(query) }
            }
            if (fallback == null) {
                fallback = miruroPickCard(cards, 0, query)?.asShow(query)
            }
        }
        return fallback
    }

    private fun MiruroCard.asShow(query: String) = Show(
        id = id,
        slug = slug.ifBlank { slugify(title.ifBlank { query }) },
        title = title.ifBlank { query },
        anilistId = anilistId,
    )

    private suspend fun watchPage(show: Show, episode: Int, mode: String): String {
        val base = "$SITE/watch/${show.id}/${show.slug}"
        val url = "$base?ep=$episode&audio=$mode"
        var page = get(url, referer = "$SITE/", accept = "text/html")
        if (page.challenged) {
            val cookie = ensureCookie()
            if (cookie.isNotBlank()) page = get(url, referer = "$SITE/", accept = "text/html", cookie = cookie)
        }
        if (page.challenged) error(BLOCKED)
        if (page.timedOut) error(TIMEOUT)
        if (page.code in 200..299) return page.body
        // A wrong slug still usually resolves by id; retry without it.
        val bare = get(
            "$SITE/watch/${show.id}?ep=$episode&audio=$mode",
            referer = "$SITE/",
            accept = "text/html",
            cookie = cfCookie.ifBlank { null },
        )
        if (bare.challenged) error(BLOCKED)
        if (bare.timedOut) error(TIMEOUT)
        if (bare.code !in 200..299) error(MISSING)
        return bare.body
    }

    private suspend fun get(
        url: String,
        referer: String,
        accept: String,
        cookie: String? = null,
    ): Reply {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", accept)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .header("Origin", SITE)
        if (!cookie.isNullOrBlank()) builder.header("Cookie", cookie)
        val request = builder.build()
        val call = http.newCall(request)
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
                                challenged = isChallenge(response.code, body),
                                timedOut = false,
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

    /** Load the apex in the app's hidden WebView once; reuse the cf_clearance cookie. */
    @Volatile private var cfCookie: String = ""

    private suspend fun ensureCookie(): String {
        if (cfCookie.isNotBlank()) return cfCookie
        val cleared = runCatching { cfClearance.clear(SITE) }.getOrNull() ?: return ""
        if (cleared.cookies.isEmpty()) return ""
        cfCookie = cleared.cookies.entries.joinToString("; ") { (name, value) -> "$name=$value" }
        return cfCookie
    }

    private fun isChallenge(code: Int, body: String): Boolean {
        if (code != 403 && code != 503) return false
        val text = body.lowercase()
        return text.contains("just a moment") ||
            text.contains("attention required") ||
            text.contains("cf-chl") ||
            text.contains("challenge-platform")
    }

    private data class Show(
        val id: String,
        val slug: String,
        val title: String,
        val anilistId: Int,
    )

    private data class Reply(
        val code: Int,
        val body: String,
        val challenged: Boolean,
        val timedOut: Boolean,
    )

    companion object {
        const val ID = "miruro"
        const val SITE = "https://miruro.cx"
        const val MISSING = "Miruro does not have this episode."
        const val BLOCKED = "Miruro could not be reached."
        const val TIMEOUT = "Miruro timed out."
        const val UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}

internal data class MiruroCard(
    val id: String,
    val slug: String,
    val anilistId: Int,
    val title: String = "",
)

internal fun miruroSearchQueries(titleHint: String?): List<String> {
    if (titleHint.isNullOrBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    for (part in titleHint.split("||")) {
        val cleaned = part.replace(Regex("""\bmal:\d+\b""", RegexOption.IGNORE_CASE), "").trim()
        if (cleaned.length < 2) continue
        out += cleaned
        if (out.size == 3) break
    }
    return out.toList()
}

internal fun miruroSearchCards(html: String): List<MiruroCard> {
    if (html.isBlank()) return emptyList()
    val slugs = LinkedHashMap<String, String>()
    for (match in MIRURO_HREF_RE.findAll(html)) {
        slugs.putIfAbsent(match.groupValues[1], match.groupValues[2])
    }
    val out = LinkedHashMap<String, MiruroCard>()
    for (match in MIRURO_ITEM_RE.findAll(html)) {
        val id = match.groupValues[1]
        val ids = match.groupValues[2]
        val titleBlob = match.groupValues[3]
        val anilistId = MIRURO_ANILIST_RE.find(ids)?.let { hit ->
            hit.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull()
        } ?: 0
        val romaji = miruroJsString(titleBlob, "romaji")
        val english = miruroJsString(titleBlob, "english")
        val native = miruroJsString(titleBlob, "native")
        val title = listOf(english, romaji, native).firstOrNull { it.isNotBlank() }.orEmpty()
        val slug = slugs[id] ?: slugify(romaji.ifBlank { english.ifBlank { title } })
        out.putIfAbsent(id, MiruroCard(id, slug, anilistId, title))
    }
    if (out.isNotEmpty()) return out.values.toList()
    for (match in MIRURO_HREF_RE.findAll(html)) {
        val id = match.groupValues[1]
        val slug = match.groupValues[2]
        val window = html.substring(
            match.range.last,
            (match.range.last + 700).coerceAtMost(html.length),
        )
        val anilistId = Regex("""bx(\d+)[-.]""").find(window)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        out.putIfAbsent(id, MiruroCard(id, slug, anilistId))
    }
    return out.values.toList()
}

internal fun miruroPickCard(cards: List<MiruroCard>, anilistId: Int, title: String): MiruroCard? {
    if (cards.isEmpty()) return null
    if (anilistId > 0) cards.firstOrNull { it.anilistId == anilistId }?.let { return it }
    val wanted = slugify(title).split('-').filter { it.length > 2 }.toSet()
    val scored = cards.map { card ->
        val slugScore = card.slug.split('-').count { it in wanted }
        val titleScore = slugify(card.title).split('-').count { it in wanted }
        card to maxOf(slugScore, titleScore)
    }
    return scored.filter { it.second > 0 }.maxByOrNull { it.second }?.first ?: cards.first()
}

internal data class MiruroMirror(
    val url: String,
    val server: String,
    val referer: String,
    val origin: String?,
)

/** Soft-sub first for Sub. Dub stays on the dub file so the other language is not the lead. */
internal fun miruroPlayableSources(page: String, audio: String): List<PlayableSource> {
    if (page.isBlank()) return emptyList()
    val blocks = miruroTrackBlocks(page)
    val dub = audio.equals("dub", ignoreCase = true)
    val order = if (dub) listOf("dub", "ssub", "sub") else listOf("ssub", "sub", "dub")
    for (name in order) {
        val block = blocks[name] ?: continue
        val ranked = miruroRankedMirrors(miruroMirrors(block))
        if (ranked.isEmpty()) continue
        val mode = if (name == "dub") "dub" else "sub"
        val fields = BuiltInSourceMeta.miruro("", mode)
        val captions = miruroCaptions(block)
        return ranked.map { mirror ->
            val name = miruroServerLabel(mirror)
            PlayableSource(
                url = mirror.url,
                headers = miruroPlaybackHeaders(mirror.referer, mirror.origin),
                label = fields.quality ?: name,
                stripBytes = 0,
                subtitles = captions,
                quality = fields.quality,
                audio = fields.audio ?: if (mode == "dub") "DUB" else "SUB",
                audioLanguage = requestedAudioLanguage(mode),
                // Ultracloud names the master /m/<token>, not master.m3u8.
                hls = true,
                serverName = name,
            )
        }
    }
    return emptyList()
}

internal fun miruroPlaybackHeaders(referer: String, origin: String?): Map<String, String> {
    val ref = referer.trim().ifBlank { "${MiruroServer.SITE}/" }
    val out = linkedMapOf(
        "User-Agent" to MiruroServer.UA,
        "Referer" to ref,
    )
    val stated = origin?.trim()?.takeIf { it.isNotBlank() }
    if (stated != null) out["Origin"] = stated
    return out
}

internal fun miruroTrackBlocks(page: String): Map<String, String> {
    val marks = MIRURO_TRACK_RE.findAll(page).toList()
    if (marks.isEmpty()) return emptyMap()
    val out = LinkedHashMap<String, String>()
    for (i in marks.indices) {
        val name = marks[i].groupValues[1]
        val start = marks[i].range.first
        val end = marks.getOrNull(i + 1)?.range?.first ?: page.length
        out.putIfAbsent(name, page.substring(start, end.coerceAtMost(page.length)))
    }
    return out
}

internal fun miruroMirrors(block: String): List<MiruroMirror> {
    if (block.isBlank()) return emptyList()
    val out = ArrayList<MiruroMirror>()
    val seen = HashSet<String>()
    fun add(server: String, headers: String, rawUrl: String) {
        val url = miruroUnescape(rawUrl)
        if (!url.startsWith("http") || !seen.add(url)) return
        out += MiruroMirror(
            url = url,
            server = server.trim(),
            referer = miruroHeader(headers, "Referer"),
            origin = miruroHeader(headers, "Origin").ifBlank { null },
        )
    }
    for (match in MIRURO_SERVER_RE.findAll(block)) {
        add(match.groupValues[1], match.groupValues[2], match.groupValues[3])
    }
    if (out.isNotEmpty()) return out
    for (match in MIRURO_LOOSE_RE.findAll(block)) {
        add("", match.groupValues[1], match.groupValues[2])
    }
    return out
}

internal fun miruroRankedMirrors(mirrors: List<MiruroMirror>): List<MiruroMirror> {
    val seen = HashSet<String>()
    return mirrors
        .sortedBy { miruroHostRank(it.url) }
        .filter { seen.add(miruroHost(it.url)) }
        .take(4)
}

internal fun miruroCaptions(block: String): List<SubtitleTrack> {
    if (block.isBlank()) return emptyList()
    val out = LinkedHashMap<String, SubtitleTrack>()
    for (match in MIRURO_CAPTION_RE.findAll(block)) {
        val url = miruroUnescape(match.groupValues[3])
        if (!url.startsWith("http") || out.containsKey(url)) continue
        val language = captionLanguage(match.groupValues[1])
        val label = match.groupValues[2].ifBlank { "Subtitles" }
        val format = match.groupValues.getOrNull(4).orEmpty()
        out[url] = SubtitleTrack(
            url = url,
            label = label,
            language = language,
            mimeType = captionMime(format, label, url),
        )
        if (out.size >= 8) break
    }
    return out.values.sortedBy { track ->
        when (track.language) {
            "en" -> 0
            "ja" -> 1
            else -> 2
        }
    }
}

internal fun miruroJsonAnilist(row: JSONObject): Int {
    val direct = row.optInt("anilist_id", 0)
    if (direct > 0) return direct
    val listed = row.optJSONObject("external_ids")?.optJSONArray("anilist") ?: return 0
    return listed.optString(0).toIntOrNull() ?: listed.optInt(0, 0)
}

private val MIRURO_HREF_RE =
    Regex("""href="/(?:info|watch)/([A-Za-z0-9_-]{16,})/([a-z0-9-]+)"""")

private val MIRURO_ITEM_RE =
    Regex(
        """\{id:"([A-Za-z0-9_-]{16,})",external_ids:\{(.*?)\},title:\{(.*?)\}""",
        RegexOption.DOT_MATCHES_ALL,
    )

private val MIRURO_ANILIST_RE =
    Regex("""anilist:\[(?:"(\d+)"|(\d+))\]""")

private val MIRURO_TRACK_RE =
    Regex("""track:"(ssub|dub|sub)"""")

private val MIRURO_SERVER_RE =
    Regex("""server:"([^"]*)",headers:\{([^}]*)\}(?:,embed:(?:null|"[^"]*"))?,streams:\[\{url:"([^"]+)"""")

private val MIRURO_LOOSE_RE =
    Regex("""headers:\{([^}]*)\}[\s\S]{0,220}?url:"(https?://[^"]+)"""")

private val MIRURO_CAPTION_RE =
    Regex("""\{language:"([^"]*)",label:"([^"]*)",file:"(https?://[^"]+)"(?:,format:"([^"]*)")?""")

private val MIRURO_HOST_RANK = listOf(
    "cove.reefwintercloud.top",
    "marble-6.top",
    "keeply.top",
    "megap.shiora.top",
    "fetch.nexabloom.top",
    "krussdomi.com",
    "crystalmaplewinter.top",
    "starviolet.top",
)

private fun miruroHeader(blob: String, name: String): String =
    Regex("""$name:"([^"]*)"""").find(blob)?.groupValues?.get(1).orEmpty()

private fun miruroJsString(blob: String, key: String): String {
    val raw = Regex("""$key:"((?:\\.|[^"\\])*)"""").find(blob)?.groupValues?.get(1) ?: return ""
    return raw.replace("\\\"", "\"").replace("\\/", "/")
}

private fun miruroUnescape(raw: String): String = raw
    .replace("\\u0026", "&")
    .replace("\\u002F", "/")
    .replace("\\/", "/")
    .replace("&amp;", "&")

/** The name Miruro printed for the mirror, not the provider name. */
internal fun miruroServerLabel(mirror: MiruroMirror): String {
    val stated = mirror.server.trim()
    if (stated.isNotBlank() && !stated.equals("Miruro", ignoreCase = true)) return stated
    val host = miruroHost(mirror.url).substringBefore('.').ifBlank { return "Miruro" }
    return host.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

private fun miruroHost(url: String): String = url
    .substringAfter("://", "")
    .substringBefore("/")
    .substringBefore(":")
    .lowercase()

private fun miruroHostRank(url: String): Int {
    val host = miruroHost(url)
    val index = MIRURO_HOST_RANK.indexOfFirst { host.contains(it) }
    return if (index < 0) MIRURO_HOST_RANK.size else index
}

private fun slugify(raw: String): String = raw
    .lowercase()
    .replace(Regex("""[^a-z0-9]+"""), "-")
    .trim('-')
    .ifBlank { "anime" }

private fun captionLanguage(tag: String): String {
    val raw = tag.trim().lowercase()
    return when {
        raw.startsWith("eng") || raw == "en" || raw == "sdh" -> "en"
        raw.startsWith("jp") || raw.startsWith("jpn") || raw == "ja" -> "ja"
        raw == "ch" || raw.startsWith("chi") || raw.startsWith("zho") -> "zh"
        raw.startsWith("spa") -> "es"
        raw.startsWith("fre") || raw.startsWith("fra") -> "fr"
        raw.startsWith("ger") || raw.startsWith("deu") -> "de"
        raw.startsWith("por") -> "pt"
        raw.startsWith("ita") -> "it"
        raw.startsWith("rus") -> "ru"
        raw.startsWith("ara") -> "ar"
        raw.startsWith("kor") -> "ko"
        else -> raw.take(2)
    }
}

private fun captionMime(format: String, label: String, url: String): String {
    val probe = "$format $label $url".lowercase()
    return when {
        "vtt" in probe -> "text/vtt"
        "srt" in probe -> "application/x-subrip"
        "ass" in probe || "ssa" in probe -> "text/x-ssa"
        else -> "text/vtt"
    }
}
