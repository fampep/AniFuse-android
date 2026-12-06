// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * On-device [Zanix](https://zanix.tr/) resolve.
 *
 * Search is by title. The series slug carries its numeric id, and
 * `/watch/{slug}-{id}?ep={n}` renders the player with the episode already in
 * the URL. Zanix serves its embeds through `zanixcloud.blog`, which gates with
 * Cloudflare + Turnstile, so the page is opened in a hidden WebView and the
 * HLS playlist its own player loads is reused.
 *
 * The site stores the chosen audio in localStorage and defaults to sub, so
 * only subbed playback is offered here.
 */
class ZanixServer(
    private val cache: ResolveCache? = null,
    private val streams: WebStreamSniffer = WebStreamSniffer.Noop,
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
        name = "Zanix",
        description = "On-device zanix.tr resolve. Their own player loads the playlist.",
        iconUrl = "https://www.google.com/s2/favicons?domain=zanix.tr&sz=128",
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
        if (audio.equals("dub", ignoreCase = true)) error(DUB)
        val show = findShow(anilistId, titleHint)
        val watchUrl = "$SITE/watch/${show.slug}?ep=$episode"
        val playlist = streams.playlist(watchUrl, emptyList())
            ?: error(if (episode > show.episodes && show.episodes > 0) MISSING else SITE_ONLY)
        PlayableSource(
            url = playlist,
            headers = playbackHeaders(),
            label = "Zanix",
            hls = true,
            audio = "SUB",
            audioLanguage = requestedAudioLanguage("sub"),
        ).let { namedByServer(listOf(it), server.name) }
    }

    private suspend fun findShow(anilistId: Int, titleHint: String?): ZanixShow {
        cache?.getShow(ID, anilistId)?.siteId?.takeIf { it.isNotBlank() }?.let { slug ->
            return ZanixShow(slug = slug, title = "")
        }
        val titles = zanixTitles(titleHint)
        if (titles.isEmpty()) error("Zanix needs a title to find this show.")
        var best: ZanixShow? = null
        var sawPage = false
        for (title in titles.take(2)) {
            val html = runCatching { get(zanixSearchUrl(title)) }.getOrNull() ?: continue
            sawPage = true
            val hit = zanixPickShow(zanixShows(html), title) ?: continue
            if (best == null || hit.score > best.score) best = hit
            if ((best?.score ?: 0) >= 90) break
        }
        val show = best ?: error(if (sawPage) MISSING else BLOCKED)
        cache?.putShow(ID, anilistId, show.slug, show.title)
        return show
    }

    private fun get(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", "$SITE/")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code !in 200..299) return null
            return response.body?.string()?.takeIf { it.isNotBlank() }
        }
    }

    companion object {
        const val ID = "zanix"
        const val SITE = "https://zanix.tr"
        const val MISSING = "Zanix does not have this episode."
        const val BLOCKED = "Zanix could not be reached."
        const val DUB = "Zanix only plays subbed on this phone."
        const val SITE_ONLY = "Zanix only plays this on their site."
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        internal fun zanixSearchUrl(title: String): String {
            val query = java.net.URLEncoder.encode(title.trim(), Charsets.UTF_8.name())
            return "$SITE/search?keyword=$query"
        }

        fun playbackHeaders(): Map<String, String> = linkedMapOf(
            "User-Agent" to USER_AGENT,
            "Referer" to "$SITE/",
            "Origin" to SITE,
            "Accept" to "*/*",
        )
    }
}

/** One series row from the search page. */
internal data class ZanixShow(
    val slug: String,
    val title: String,
    val episodes: Int = 0,
    val score: Int = 0,
)

internal fun zanixTitles(titleHint: String?): List<String> =
    titleHint.orEmpty()
        .split("||")
        .map { it.trim() }
        .filter { it.length >= 2 && !it.startsWith("mal:", ignoreCase = true) }
        .distinct()

/**
 * Series links from `/search?keyword=`: `<a class="film-poster-ahref"
 * href="/black-clover-season-2-19706" title="Black Clover Season 2">`. The
 * href keeps the slug that `/watch/` expects; the trailing number is the id.
 */
internal fun zanixShows(html: String): List<ZanixShow> {
    val out = ArrayList<ZanixShow>()
    val seen = HashSet<String>()
    val anchor = Regex("(?is)<a\\b[^>]*class\\s*=\\s*[\"'][^\"']*film-poster-ahref[^\"']*[\"'][^>]*>")
    val slugPattern = Regex("(?i)[a-z0-9][a-z0-9._-]*-\\d+")
    for (match in anchor.findAll(html)) {
        val tag = match.value
        val slug = zanixAttr(tag, "href").removePrefix("/").trim().trimEnd('/')
        if (!slug.matches(slugPattern)) continue
        if (!seen.add(slug)) continue
        val title = zanixAttr(tag, "title").ifBlank { slug.substringBeforeLast('-').replace('-', ' ') }
        out += ZanixShow(slug = slug, title = title)
    }
    return out
}

internal fun zanixPickShow(shows: List<ZanixShow>, query: String): ZanixShow? =
    shows.map { it.copy(score = zanixScore(query, it.title)) }
        .filter { it.score >= 60 }
        .maxByOrNull { it.score }

internal fun zanixScore(query: String, candidate: String): Int {
    val left = zanixFold(query)
    val right = zanixFold(candidate)
    if (left.isEmpty() || right.isEmpty()) return 0
    if (left == right) return 100
    val ratio = minOf(left.length, right.length).toDouble() / maxOf(left.length, right.length)
    if (right.startsWith(left) || left.startsWith(right)) return if (ratio >= 0.6) 80 else 30
    if (right.contains(left) || left.contains(right)) return if (ratio >= 0.6) 60 else 25
    return 0
}

internal fun zanixFold(value: String): String =
    value.lowercase().replace(Regex("[^a-z0-9]"), "")

private fun zanixAttr(tag: String, name: String): String {
    val match = Regex("(?i)(?:^|\\s)${Regex.escape(name)}\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").find(tag)
        ?: return ""
    return match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }.orEmpty()
}
