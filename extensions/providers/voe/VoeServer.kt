// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * On-device [VOE](https://voe.sx/) resolve.
 *
 * voe.sx is the file host, not a catalog. The episode page on anihq.cc names
 * the voe embed for sub and dub. That page answers with a script redirect to
 * the current player host. The host's JSON blob unpacks to the HLS master and every MP4 in `fallback`.
 * mixdrop embeds on the same page are ignored. A dub request never plays a
 * sub file.
 */
class VoeServer(
    private val cache: ResolveCache? = null,
    private val http: OkHttpClient = defaultClient(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "VOE",
        description = "On-device voe.sx resolve. The episode file plays on this phone.",
        iconUrl = "https://www.google.com/s2/favicons?domain=voe.sx&sz=128",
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
        val hints = voeSearchQueries(titleHint)
        val slug = findShow(anilistId, hints) ?: error(failure(MISSING))
        cache?.putShow(ID, anilistId, slug, "$CATALOG/anime-show/$slug/")
        val page = watchPage(slug, episode) ?: error(failure(MISSING))
        if (!page.contains("/anime-show/$slug/")) error(MISSING)
        if (voeEpisodeNumber(page)?.let { it != episode } == true) error(MISSING)
        val embed = voeChoose(voePageEmbeds(page), dub) ?: error(if (dub) DUB else MISSING)
        // The episode exists. A dead file is a miss, not a block, so one bad
        // embed cannot sink this provider for the next title.
        val opened = openEmbed(embed.url, dub)
        if (opened.isEmpty()) error(MISSING)
        namedByServer(opened, server.name)
    }

    private fun findShow(anilistId: Int, hints: List<String>): String? {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { voeSlug(it) }?.let { cached ->
            val page = getHtml("$CATALOG/anime-show/$cached/")
            if (page != null && voeShowMatches(page, anilistId, hints)) return cached
        }
        if (hints.isEmpty()) error("VOE needs a title to find this show.")
        var titleOnly: String? = null
        for (query in hints) {
            val hits = search(query)
            val exact = hits.filter { voeTitleRank(it.title, query) == 2 }
            val partial = hits.filter { voeTitleRank(it.title, query) == 1 }.take(4)
            for (hit in if (exact.isNotEmpty()) exact else partial) {
                val page = getHtml("$CATALOG/anime-show/${hit.slug}/") ?: continue
                val banner = voeBannerId(page)
                if (banner != null) {
                    if (banner == anilistId) return hit.slug
                    continue
                }
                if (titleOnly == null && voeShowMatches(page, anilistId, hints)) titleOnly = hit.slug
            }
        }
        return titleOnly
    }

    private fun search(query: String): List<VoeHit> {
        repeat(2) { attempt ->
            val token = searchNonce(force = attempt > 0) ?: return emptyList()
            val url = "$CATALOG/wp-admin/admin-ajax.php?action=instant_search&query=${enc(query)}&nonce=$token"
            val body = get(url, ajax = true)
            if (body != null && body != "-1" && body != "0") return voeSearchHits(body)
            nonce = null
            challenged = false
        }
        return emptyList()
    }

    private fun searchNonce(force: Boolean): String? {
        if (!force) nonce?.let { return it }
        val page = getHtml("$CATALOG/home/") ?: getHtml("$CATALOG/") ?: return null
        return voeSearchNonce(page)?.also { nonce = it }
    }

    private fun watchPage(slug: String, episode: Int): String? {
        if (!voeSlug(slug) || episode <= 0) return null
        return getHtml(voeWatchUrl(slug, episode))
    }

    private fun openEmbed(embedUrl: String, dub: Boolean): List<PlayableSource> {
        val player = loadPlayer(embedUrl) ?: return emptyList()
        val packed = voePacked(player.html) ?: return emptyList()
        val unpacked = voeUnpack(packed) ?: return emptyList()
        val file = voeOpened(unpacked) ?: return emptyList()
        val headers = voePlaybackHeaders(USER_AGENT, player.origin)
        val out = ArrayList<PlayableSource>()
        file.playlist?.let { openPlaylist(it, headers, dub) }?.let { out += it }
        for (item in file.files) {
            if (!rangeOk(item.url, headers)) continue
            out += playable(item.url, headers, item.label, dub, hls = false)
        }
        return out
    }

    private fun openPlaylist(url: String, headers: Map<String, String>, dub: Boolean): PlayableSource? {
        val master = getText(url, headers) ?: return null
        if (!master.trimStart().startsWith("#EXTM3U")) return null
        val mediaUrl = voeMediaUrl(master, url) ?: return null
        val media = if (mediaUrl == url) master else getText(mediaUrl, headers) ?: return null
        if (!media.trimStart().startsWith("#EXTM3U")) return null
        val segment = voeSegmentUrl(media, mediaUrl) ?: return null
        if (!rangeOk(segment, headers)) return null
        return playable(url, headers, voeBestVariant(master), dub, hls = true)
    }

    private fun playable(
        url: String,
        headers: Map<String, String>,
        variant: String,
        dub: Boolean,
        hls: Boolean,
    ): PlayableSource {
        val mode = if (dub) "dub" else "sub"
        val fields = BuiltInSourceMeta.voe(variant, mode)
        return PlayableSource(
            url = url,
            headers = headers,
            label = fields.quality ?: "Stream",
            quality = fields.quality,
            audio = fields.audio,
            audioLanguage = requestedAudioLanguage(mode),
            hls = hls,
        )
    }

    private fun loadPlayer(embedUrl: String): VoePlayer? {
        if (!embedUrl.startsWith("https://")) return null
        var url = embedUrl
        var referer = "$CATALOG/"
        repeat(3) {
            val html = getHtml(url, referer) ?: return null
            val origin = voeOrigin(url) ?: return null
            if (voePacked(html) != null) return VoePlayer(html, origin)
            val next = voeJump(html, url) ?: return null
            referer = "$origin/"
            url = next
        }
        return null
    }

    private fun getHtml(url: String, referer: String = "$CATALOG/"): String? = get(url, ajax = false, referer = referer)

    private fun getText(url: String, headers: Map<String, String>): String? {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        return read(builder.build(), media = true)
    }

    private fun get(url: String, ajax: Boolean, referer: String = "$CATALOG/"): String? {
        val builder = Request.Builder().url(url).get()
        pageHeaders(referer, ajax).forEach { (name, value) -> builder.header(name, value) }
        return read(builder.build(), media = false)
    }

    private fun rangeOk(url: String, headers: Map<String, String>): Boolean {
        val builder = Request.Builder().url(url).get().header("Range", "bytes=0-180")
        headers.forEach { (name, value) -> builder.header(name, value) }
        val call = http.newCall(builder.build())
        call.timeout().timeout(8, TimeUnit.SECONDS)
        val response = runCatching { call.execute() }.getOrNull() ?: return false
        response.use {
            if (it.code != 200 && it.code != 206) return false
            val bytes = it.body?.bytes() ?: return false
            if (bytes.size < 12) return false
            val head = String(bytes, Charsets.ISO_8859_1).lowercase()
            return "<html" !in head && "just a moment" !in head
        }
    }

    private fun read(request: Request, media: Boolean): String? {
        val call = http.newCall(request)
        call.timeout().timeout(12, TimeUnit.SECONDS)
        val response = runCatching { call.execute() }.getOrNull() ?: return null
        response.use {
            val text = it.body?.string().orEmpty()
            if (it.code == 429) {
                limited = true
                return null
            }
            if (!media && providerChallenged(it.code, text)) {
                challenged = true
                return null
            }
            if (it.code !in 200..299) return null
            reached = true
            return text.takeIf { body -> body.isNotBlank() }
        }
    }

    private fun failure(missing: String): String = when {
        limited -> "VOE rate limit."
        challenged || !reached -> BLOCKED
        else -> missing
    }

    private fun pageHeaders(referer: String, ajax: Boolean): Map<String, String> = linkedMapOf(
        "Accept" to if (ajax) "application/json, text/plain, */*" else "text/html,application/xhtml+xml",
        "Referer" to referer,
        "User-Agent" to USER_AGENT,
    ).also { headers ->
        if (ajax) headers["X-Requested-With"] = "XMLHttpRequest"
    }

    @Suppress("DEPRECATION")
    private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    private var nonce: String? = null
    private var challenged = false
    private var limited = false
    private var reached = false

    companion object {
        const val ID = "voe"
        const val SITE = "https://voe.sx"
        const val CATALOG = "https://anihq.cc"
        const val MISSING = "VOE does not have this episode."
        const val BLOCKED = "VOE could not be reached."
        const val DUB = "VOE only has subbed audio for this episode."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

private data class VoePlayer(val html: String, val origin: String)

internal data class VoeHit(val slug: String, val title: String)

internal data class VoeEmbed(val url: String, val dub: Boolean, val code: String)

internal data class VoeFile(val url: String, val label: String)

internal data class VoeOpened(val playlist: String?, val files: List<VoeFile>)

internal fun voeSearchQueries(titleHint: String?): List<String> {
    val raw = titleHint.orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(Regex("""\s*\|\|\s*"""))
        .map { it.trim() }
        .filter { it.length >= 2 && !it.startsWith("mal:", ignoreCase = true) }
        .distinct()
        .take(4)
}

internal fun voeSearchNonce(html: String): String? =
    NONCE.find(html)?.groupValues?.get(1)

internal fun voeSearchHits(json: String): List<VoeHit> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    if (!root.optBoolean("success")) return emptyList()
    val html = root.optJSONObject("data")?.optString("html").orEmpty()
    val hits = ArrayList<VoeHit>()
    val seen = HashSet<String>()
    for (match in SHOW_LINK.findAll(html)) {
        val slug = match.groupValues[1].lowercase()
        val title = TITLE_ATTR.find(match.value)?.groupValues?.get(1)?.let { voeHtmlText(it) }.orEmpty()
        if (!voeSlug(slug) || title.isBlank() || !seen.add(slug)) continue
        hits += VoeHit(slug, title)
    }
    return hits
}

internal fun voeTitleRank(title: String, query: String): Int {
    val want = voeNormalize(query)
    val got = voeNormalize(title)
    if (want.isEmpty() || got.isEmpty()) return 0
    return when {
        got == want -> 2
        got.startsWith("$want ") || want.startsWith("$got ") -> 1
        else -> 0
    }
}

internal fun voeBannerId(html: String): Int? {
    val ids = BANNER.findAll(html).mapNotNull { it.groupValues[1].toIntOrNull() }.distinct()
    return ids.singleOrNull()
}

internal fun voeShowTitles(html: String): List<String> {
    val out = LinkedHashSet<String>()
    SERIES_NAME.find(html)?.let { out += voeHtmlText(it.groupValues[1]) }
    for (match in ANIME_TITLE.findAll(html)) out += voeHtmlText(match.groupValues[1])
    return out.filter { it.isNotBlank() }
}

internal fun voeShowMatches(html: String, anilistId: Int, hints: List<String>): Boolean {
    val banner = voeBannerId(html)
    if (banner != null) return banner == anilistId
    if (hints.isEmpty()) return false
    return voeShowTitles(html).any { title ->
        hints.any { hint ->
            val want = voeNormalize(hint)
            want.length >= 3 && want == voeNormalize(title)
        }
    }
}

internal fun voeWatchUrl(slug: String, episode: Int): String {
    require(voeSlug(slug))
    require(episode > 0)
    return "${VoeServer.CATALOG}/watch/$slug-episode-$episode/"
}

internal fun voeEpisodeNumber(html: String): Int? =
    EPISODE_NUMBER.find(html)?.groupValues?.get(1)?.toIntOrNull()

internal fun voePageEmbeds(html: String): List<VoeEmbed> {
    val sub = voeSlice(html, "player-sub", "player-dub")
    val dub = voeSlice(html, "player-dub", null)
    val out = ArrayList<VoeEmbed>()
    voeCollectEmbeds(if (sub.isBlank()) html else sub, dub = false, out)
    voeCollectEmbeds(dub, dub = true, out)
    return out.distinctBy { it.code + it.dub }
}

internal fun voeChoose(embeds: List<VoeEmbed>, dub: Boolean): VoeEmbed? =
    embeds.firstOrNull { it.dub == dub }

internal fun voeJump(html: String, current: String): String? {
    if (voePacked(html) != null) return null
    val urls = JUMP.findAll(html).map { it.groupValues[1].trim() }
        .filter { it.startsWith("https://") && it != current }
        .distinct()
        .toList()
    return urls.firstOrNull { url ->
        val uri = runCatching { URI(url) }.getOrNull() ?: return@firstOrNull false
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()
        host.isNotEmpty() &&
            host != "voe.sx" &&
            !host.endsWith(".voe.sx") &&
            ("/e/" in path || "/access/" in path)
    }
}

internal fun voePacked(html: String): String? {
    val marker = html.indexOf("application/json")
    if (marker < 0) return null
    val open = html.indexOf('[', marker)
    val close = html.indexOf("</script>", open)
    if (open < 0 || close < 0) return null
    val arr = runCatching { JSONArray(html.substring(open, close).trim()) }.getOrNull() ?: return null
    return arr.optString(0).takeIf { it.length > 40 }
}

internal fun voeUnpack(raw: String): String? {
    var text = voeRot13(raw)
    for (token in VOE_TOKENS) text = text.replace(token, "_")
    val first = voeDecode64(text.replace("_", "")) ?: return null
    val shifted = ByteArray(first.size) { i -> (((first[i].toInt() and 0xFF) - 3) and 0xFF).toByte() }
    val reversed = String(shifted.reversedArray(), Charsets.ISO_8859_1)
    val second = voeDecode64(reversed) ?: return null
    return String(second, Charsets.UTF_8).takeIf { it.startsWith("{") }
}

internal fun voeOpened(json: String): VoeOpened? {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
    val playlist = root.optString("source").takeIf { voePlayableUrl(it) }
    val files = ArrayList<VoeFile>()
    val seen = HashSet<String>()
    fun add(url: String, label: String) {
        if (!voePlayableUrl(url)) return
        if (!seen.add(voeFileKey(url))) return
        files += VoeFile(url, voeQualityLabel(label))
    }
    val fallback = root.optJSONArray("fallback")
    if (fallback != null) {
        for (i in 0 until fallback.length()) {
            val row = fallback.optJSONObject(i) ?: continue
            val url = row.optString("file").ifBlank { row.optString("url") }
            add(url, row.optString("label"))
        }
    }
    add(root.optString("direct_access_url"), "")
    if (playlist == null && files.isEmpty()) return null
    return VoeOpened(playlist, files.sortedByDescending { voeHeight(it.label) })
}

internal fun voeFileKey(url: String): String {
    val path = runCatching { URI(url).path }.getOrNull().orEmpty()
    return path.substringAfterLast('/').lowercase()
}

internal fun voeQualityLabel(raw: String): String {
    val height = voeHeight(raw)
    return if (height >= 360) "${height}p" else raw.trim()
}

internal fun voeHeight(raw: String): Int =
    Regex("""(\d{3,4})""").find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0

internal fun voePlayableUrl(url: String): Boolean {
    if (!url.startsWith("https://")) return false
    val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
    if (host == "test-videos.co.uk" || host.endsWith(".test-videos.co.uk")) return false
    return true
}

internal fun voeIsMaster(playlist: String): Boolean =
    playlist.contains("#EXT-X-STREAM-INF")

internal fun voeBestVariant(playlist: String): String {
    var best = ""
    var height = -1
    for (line in playlist.lineSequence()) {
        val found = RESOLUTION.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: continue
        if (found > height) {
            height = found
            best = line.trim()
        }
    }
    return best
}

internal fun voeMediaUrl(master: String, masterUrl: String): String? {
    if (!voeIsMaster(master)) return masterUrl
    val lines = master.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val idx = lines.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF") }
    if (idx < 0 || idx + 1 >= lines.size) return null
    return voeResolve(masterUrl, lines[idx + 1])
}

internal fun voeSegmentUrl(media: String, mediaUrl: String): String? {
    val line = media.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
        ?: return null
    return voeResolve(mediaUrl, line)
}

internal fun voePlaybackHeaders(userAgent: String, origin: String): Map<String, String> {
    val root = origin.trim().trimEnd('/')
    return linkedMapOf(
        "Accept" to "*/*",
        "Origin" to root,
        "Referer" to "$root/",
        "User-Agent" to userAgent,
    )
}

internal fun voeSlug(value: String): Boolean = SLUG.matches(value)

private fun voeCollectEmbeds(block: String, dub: Boolean, out: MutableList<VoeEmbed>) {
    if (block.isBlank()) return
    for (match in EMBED_ID.findAll(block)) {
        val parts = match.groupValues[1].split(':', limit = 2)
        if (parts.size != 2) continue
        val label = voeText64(parts[0]).orEmpty().lowercase()
        val url = voeText64(parts[1]).orEmpty()
        val code = voeCode(url) ?: continue
        val isDub = "dub" in label
        if (dub != isDub && label.isNotEmpty()) continue
        if (!dub && isDub) continue
        out += VoeEmbed(url, dub = isDub || dub, code = code)
    }
    if (!dub && out.none { !it.dub }) {
        val iframe = IFRAME.find(block)?.groupValues?.get(1) ?: return
        val code = voeCode(iframe) ?: return
        out += VoeEmbed(iframe, dub = false, code = code)
    }
}

private fun voeSlice(html: String, startMark: String, endMark: String?): String {
    val start = html.indexOf(startMark)
    if (start < 0) return ""
    val from = start + startMark.length
    val end = if (endMark == null) html.length else html.indexOf(endMark, from).let { if (it < 0) html.length else it }
    return html.substring(start, end)
}

private fun voeCode(url: String): String? {
    if (!url.startsWith("https://")) return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host != "voe.sx" && !host.endsWith(".voe.sx")) return null
    return CODE.find(uri.path.orEmpty())?.groupValues?.get(1)
}

private fun voeOrigin(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val host = uri.host ?: return null
    if (!url.startsWith("https://") || host.isBlank()) return null
    val port = if (uri.port > 0 && uri.port != 443) ":${uri.port}" else ""
    return "https://$host$port"
}

internal fun voeResolve(base: String, ref: String): String? {
    val raw = ref.trim()
    if (raw.isEmpty() || raw.startsWith("#") || raw.startsWith("http://")) return null
    if (raw.startsWith("https://")) return raw.takeIf { voePlayableUrl(it) }
    return runCatching { URI(base).resolve(raw).toString() }.getOrNull()
        ?.takeIf { voePlayableUrl(it) }
}

internal fun voeRot13(text: String): String = buildString(text.length) {
    for (ch in text) {
        append(
            when (ch) {
                in 'A'..'Z' -> 'A' + ((ch - 'A' + 13) % 26)
                in 'a'..'z' -> 'a' + ((ch - 'a' + 13) % 26)
                else -> ch
            },
        )
    }
}

private fun voeText64(text: String): String? {
    val bytes = voeDecode64(text) ?: return null
    return String(bytes, Charsets.UTF_8)
}

private fun voeDecode64(text: String): ByteArray? {
    val cleaned = text.filter { !it.isWhitespace() }
    if (cleaned.isEmpty()) return null
    val pad = when (cleaned.length % 4) {
        0 -> cleaned
        2 -> "$cleaned=="
        3 -> "$cleaned="
        else -> return null
    }
    return runCatching { java.util.Base64.getDecoder().decode(pad) }.getOrNull()
}

private fun voeHtmlText(raw: String): String = raw
    .replace("&amp;", "&")
    .replace("&#039;", "'")
    .replace("&#39;", "'")
    .replace("&quot;", "\"")
    .trim()

private fun voeNormalize(raw: String): String = raw
    .lowercase()
    .replace('`', '\'')
    .replace(Regex("[^a-z0-9]+"), " ")
    .trim()

private val SLUG = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$")
private val NONCE = Regex(""""search_actions"\s*:\s*"([0-9a-f]{6,})"""")
private val SHOW_LINK = Regex(
    """<a\b[^>]*href="[^"]*anime-show/([a-z0-9-]+)/"[^>]*>""",
    RegexOption.IGNORE_CASE,
)
private val TITLE_ATTR = Regex("""\btitle="([^"]+)"""", RegexOption.IGNORE_CASE)
private val BANNER = Regex("""/wp-content/uploads/(\d{2,9})-[A-Za-z][A-Za-z0-9]{5,}(?:-\d+x\d+)?\.webp""")
private val SERIES_NAME = Regex(""""@type"\s*:\s*"TVSeries"[\s\S]{0,500}?"name"\s*:\s*"([^"]+)"""")
private val ANIME_TITLE = Regex("""class="[^"]*\banime\b[^"]*">([^<]+)</span>""")
private val EPISODE_NUMBER = Regex(""""episodeNumber"\s*:\s*(\d+)""")
private val EMBED_ID = Regex("""data-embed-id="([^"]+)"""")
private val IFRAME = Regex("""<iframe[^>]+src=['"](https://voe\.sx/e/[A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)
private val JUMP = Regex("""(?:window\.location\.href\s*=\s*|location\.replace\(\s*)['"]([^'"]+)['"]""")
private val CODE = Regex("""/e/([A-Za-z0-9]{6,32})""")
private val RESOLUTION = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
private val VOE_TOKENS = arrayOf("@$", "^^", "~@", "%?", "*~", "!!", "#&")
