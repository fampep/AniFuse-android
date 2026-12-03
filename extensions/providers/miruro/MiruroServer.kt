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
 * The phone searches Miruro directly (`/api/search/browse`), which is the only
 * call Cloudflare refuses to a datacenter IP, then opens the server-rendered
 * watch page and lifts the HLS masters and subtitle tracks out of the HTML.
 * Nothing here needs a proxy: the request leaves from a residential phone.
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

        // Many shows ship sub only (or dub only); try the other audio before
        // declaring the episode missing.
        val modes = if (mode == "dub") listOf("dub", "sub") else listOf("sub", "dub")
        var page = ""
        var masters = emptyList<String>()
        var usedMode = mode
        for (candidate in modes) {
            page = watchPage(show, episode, candidate)
            coroutineContext.ensureActive()
            masters = masterUrls(page)
            if (masters.isNotEmpty()) {
                usedMode = candidate
                break
            }
        }
        if (masters.isEmpty()) error(MISSING)
        val picked = pickMaster(masters)
        val subtitles = subtitleTracks(page)
        val fields = BuiltInSourceMeta.miruro(pickStreamInf(page, picked), usedMode)

        namedByServer(
            listOf(
                PlayableSource(
                    url = picked,
                    headers = mapOf(
                        "User-Agent" to UA,
                        "Referer" to "$SITE/",
                        "Origin" to SITE,
                    ),
                    label = fields.quality ?: "Miruro",
                    stripBytes = 0,
                    subtitles = subtitles,
                    quality = fields.quality,
                    audio = fields.audio ?: if (usedMode == "dub") "DUB" else "SUB",
                ),
            ),
            server.name,
        )
    }

    private suspend fun search(title: String, anilistId: Int): Show? {
        val cacheKey = "$anilistId|$title"
        showCache[cacheKey]?.let { return it }
        val query = URLEncoder.encode(title, "UTF-8")
        val url = "$SITE/api/search/browse?q=$query&limit=8&type=ANIME"
        var reply = get(url, referer = "$SITE/search?q=$query", accept = "application/json")
        if (reply.challenged) {
            val cookie = ensureCookie()
            if (cookie.isNotBlank()) {
                reply = get(url, referer = "$SITE/search?q=$query", accept = "application/json", cookie = cookie)
            }
        }
        if (reply.challenged || reply.code !in 200..299) {
            // The search API is behind Bot Management even with a clearance
            // cookie; the search *page* itself is not. Render it and read links.
            return searchByRender(title)?.also { showCache[cacheKey] = it }
        }
        val root = runCatching { JSONObject(reply.body) }.getOrNull()
            ?: return searchByRender(title)?.also { showCache[cacheKey] = it }
        val rows = root.optJSONArray("data") ?: return null
        var fallback: Show? = null
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val id = row.optString("id").ifBlank { row.optString("anime_id") }.trim()
            if (id.isBlank()) continue
            val titleRow = row.optJSONObject("title")
            val english = titleRow?.optString("english").orEmpty()
            val romaji = titleRow?.optString("romaji").orEmpty()
            val native = titleRow?.optString("native").orEmpty()
            val name = listOf(english, romaji, native, row.optString("title"))
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
                .ifBlank { title }
            val slug = row.optString("slug").ifBlank { slugify(english.ifBlank { romaji.ifBlank { name } }) }
            val show = Show(
                id = id,
                slug = slug,
                title = name,
                anilistId = row.optInt("anilist_id", 0),
            )
            if (show.anilistId == anilistId) {
                showCache[cacheKey] = show
                return show
            }
            if (fallback == null) fallback = show
        }
        fallback?.let { showCache[cacheKey] = it }
        return fallback
    }

    /**
     * Cloudflare answers 403 on `/api/search/browse` even with a clearance
     * cookie, but `/search?q=` renders. Read the show links out of the DOM and
     * pick the one whose slug best matches the title.
     */
    private suspend fun searchByRender(title: String): Show? {
        val html = pages.render("$SITE/search?q=${URLEncoder.encode(title, "UTF-8")}") ?: return null
        val links = SHOW_LINK_RE.findAll(html).map { it.groupValues[1] to it.groupValues[2] }.toList()
        if (links.isEmpty()) return null
        val wanted = slugify(title).split('-').filter { it.length > 2 }.toSet()
        val scored = links.map { (id, slug) ->
            Triple(id, slug, slug.split('-').count { it in wanted })
        }
        // Prefer a real word match; otherwise the first result is what the site
        // ranked as the best answer to this query.
        val best = scored.filter { it.third > 0 }.maxByOrNull { it.third } ?: scored.first()
        return Show(id = best.first, slug = best.second, title = title, anilistId = 0)
    }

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

    private fun masterUrls(page: String): List<String> = MASTER_RE.findAll(page)
        .map { it.value }
        .map { it.replace("\\u0026", "&").replace("&amp;", "&") }
        .distinct()
        .toList()

    /** Prefer the mirrors that answered fastest in testing, keep the rest as backup. */
    private fun pickMaster(urls: List<String>): String {
        val ranked = urls.sortedBy { url ->
            HOST_RANK.indexOfFirst { url.contains(it, ignoreCase = true) }
                .let { if (it < 0) HOST_RANK.size else it }
        }
        return ranked.first()
    }

    private fun pickStreamInf(page: String, masterUrl: String): String {
        val index = page.indexOf(masterUrl)
        if (index < 0) return ""
        val window = page.substring((index - 400).coerceAtLeast(0), (index + 400).coerceAtMost(page.length))
        return window.lineSequence().firstOrNull { it.contains("RESOLUTION=") || it.contains("BANDWIDTH=") }.orEmpty()
    }

    private fun subtitleTracks(page: String): List<SubtitleTrack> {
        val out = LinkedHashMap<String, SubtitleTrack>()
        for (match in SUB_RE.findAll(page)) {
            val url = match.value.replace("\\u0026", "&").replace("&amp;", "&")
            if (!url.startsWith("http")) continue
            val tag = match.groupValues.getOrNull(1).orEmpty()
            val language = languageCode(tag)
            out[url] = SubtitleTrack(
                url = url,
                label = subtitleLabel(tag),
                language = language,
                mimeType = "text/vtt",
            )
            if (out.size >= 20) break
        }
        return out.values.sortedBy { if (it.language == "en") 0 else 1 }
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
        if (cleared == null || cleared.cookies.isEmpty()) return ""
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

    private fun blockedMessage(code: Int): String =
        if (code == 403) BLOCKED else "Miruro answered $code."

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

    private fun subtitleLabel(tag: String): String = when {
        tag.isBlank() -> "Subtitles"
        tag.equals("eng", ignoreCase = true) -> "English"
        tag.equals("jp", ignoreCase = true) -> "Japanese"
        tag.equals("sdh", ignoreCase = true) -> "English SDH"
        else -> tag.replaceFirstChar { it.uppercase() }
    }

    companion object {
        const val ID = "miruro"
        const val SITE = "https://miruro.cx"
        const val MISSING = "Miruro does not have this episode."
        const val BLOCKED = "Miruro could not be reached."
        const val TIMEOUT = "Miruro timed out."
        const val UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"

        private val HOST_RANK = listOf(
            "megap.shiora.top",
            "fetch.nexabloom.top",
            "ncdn.imgnex.top",
            "garden.crystalmaplewinter.top",
            "mistcherry.starviolet.top",
            "vault-6.keeply.top",
        )

        private val MASTER_RE =
            Regex("""https?://[^"'\s\\]+?master\.m3u8[^"'\s\\]*""")

        private val SUB_RE =
            Regex("""https?://[^"'\s\\]+/subtitles/track_\d+_([A-Za-z-]+)[^"'\s\\]*""")

        private val SHOW_LINK_RE =
            Regex("""/watch/([A-Za-z0-9_-]{16,})/([a-z0-9-]+)""")
    }
}

private fun slugify(raw: String): String = raw
    .lowercase()
    .replace(Regex("""[^a-z0-9]+"""), "-")
    .trim('-')
    .ifBlank { "anime" }

/** Miruro tags tracks with `eng`, `jp`, `SDH`, `Forced`, `spa`… Map the common ones. */
private fun languageCode(tag: String): String {
    val raw = tag.trim().lowercase()
    return when {
        raw.startsWith("eng") || raw == "sdh" -> "en"
        raw.startsWith("jp") || raw.startsWith("jpn") -> "ja"
        raw.startsWith("spa") -> "es"
        raw.startsWith("fre") || raw.startsWith("fra") -> "fr"
        raw.startsWith("ger") || raw.startsWith("deu") -> "de"
        raw.startsWith("por") -> "pt"
        raw.startsWith("ita") -> "it"
        raw.startsWith("rus") -> "ru"
        raw.startsWith("ara") -> "ar"
        raw.startsWith("kor") -> "ko"
        raw.startsWith("chi") || raw.startsWith("zho") -> "zh"
        else -> raw.take(2)
    }
}
