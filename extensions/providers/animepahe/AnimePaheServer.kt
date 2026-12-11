// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * On-device animepahe.pw resolve.
 *
 * The site sits behind a Cloudflare bot check, so every call goes through a
 * [MemoryCookieJar]: when an answer is a challenge page, [cfClearance] loads the
 * origin in a hidden WebView, harvests `cf_clearance`, seeds the jar, and the
 * call is repeated once. The same jar keeps the kwik.cx embed warm.
 *
 * 1. `GET /api?m=search&q=` names the show and its session.
 * 2. `GET /api?m=release&id=&sort=episode_asc&page=` names the episode session.
 * 3. `GET /play/{show}/{episode}` lists one kwik embed per fansub, picture
 *    size, and audio. The page also states the AniList id, which must match.
 * 4. The kwik embed ships its master inside a packed script (`const source=`).
 * Playback stays on this phone and sends the kwik Referer.
 */
class AnimePaheServer(
    private val cache: ResolveCache? = null,
    private val cfClearance: AnipmCfClearance = AnipmCfClearance.Noop,
    private val jar: MemoryCookieJar = AnimePaheCookies.jar,
    private val http: OkHttpClient = ProviderHttp.base.newBuilder()
        .cookieJar(jar)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
) : StreamResolver {
    override val server = StreamServer(
        id = ID,
        name = "animepahe",
        description = "On-device animepahe.pw resolve through its kwik embeds. Sub and dub.",
        iconUrl = "https://www.google.com/s2/favicons?domain=animepahe.pw&sz=128",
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
        val row = openEpisode(show, episode)
        val page = openPlay(show.session, row.session)
        // Never play a different show than the one the app asked for.
        val listed = animepaheAnilistId(page.text)
        if (listed != null && listed != anilistId) error(MISSING)
        // Only a show the play page confirmed is remembered for the next episode.
        cache?.putShow(ID, anilistId, "${show.id}:${show.session}", "$ORIGIN/anime/${show.session}")
        val embed = animepahePickEmbed(animepaheEmbeds(page.text), dub)
            ?: error(if (dub) NO_DUB else MISSING)
        listOf(openKwik(embed, dub))
    }

    private suspend fun findShow(anilistId: Int, titleHint: String?): AnimePaheShow {
        cache?.getShow(ID, anilistId)?.siteId?.let { animepaheCachedShow(it) }?.let { return it }
        val titles = animepaheTitleCandidates(titleHint)
        if (titles.isEmpty()) error("animepahe needs a title to find this show.")
        for (title in titles) {
            val body = get("$ORIGIN/api?m=search&q=${enc(title)}", jsonHeaders(), ORIGIN)
            if (body.code == 404) continue
            if (body.code !in 200..299) error(BLOCKED)
            val show = animepahePickShow(animepaheSearch(body.text), titles) ?: continue
            return show
        }
        error(MISSING)
    }

    private suspend fun openEpisode(show: AnimePaheShow, episode: Int): AnimePaheEpisode {
        val first = get("$ORIGIN/api?m=release&id=${show.id}&sort=episode_asc&page=1", jsonHeaders(), ORIGIN)
        if (first.code == 404) error(MISSING)
        if (first.code !in 200..299) error(BLOCKED)
        val page1 = animepaheRelease(first.text)
        animepaheEpisode(page1.rows, episode)?.let { return it }
        val perPage = page1.perPage.takeIf { it > 0 } ?: 30
        val seen = HashSet<Int>().apply { add(1) }
        val guess = ((episode - 1) / perPage) + 1
        if (guess in 2..page1.lastPage && seen.add(guess)) {
            val body = get("$ORIGIN/api?m=release&id=${show.id}&sort=episode_asc&page=$guess", jsonHeaders(), ORIGIN)
            if (body.code in 200..299) {
                animepaheEpisode(animepaheRelease(body.text).rows, episode)?.let { return it }
            }
        }
        for (page in 2..page1.lastPage.coerceAtMost(MAX_PAGES)) {
            if (!seen.add(page)) continue
            val body = get("$ORIGIN/api?m=release&id=${show.id}&sort=episode_asc&page=$page", jsonHeaders(), ORIGIN)
            if (body.code !in 200..299) continue
            animepaheEpisode(animepaheRelease(body.text).rows, episode)?.let { return it }
        }
        error(MISSING)
    }

    private suspend fun openPlay(showSession: String, episodeSession: String): HttpText {
        val body = get("$ORIGIN/play/$showSession/$episodeSession", htmlHeaders(), ORIGIN)
        if (body.code == 404) error(MISSING)
        if (body.code !in 200..299) error(BLOCKED)
        return body
    }

    private suspend fun openKwik(embed: AnimePaheEmbed, dub: Boolean): PlayableSource {
        val origin = kwikOrigin(embed.url) ?: error(MISSING)
        val page = get(embed.url, embedHeaders(), origin)
        if (page.code == 404) error(MISSING)
        if (page.code !in 200..299) error(BLOCKED)
        val source = kwikSource(page.text) ?: error(MISSING)
        val headers = mapOf(
            "Referer" to "$origin/",
            "User-Agent" to USER_AGENT,
        )
        val playlist = get(source, headers, kwikOrigin(source) ?: origin)
        if (playlist.code !in 200..299) error(BLOCKED)
        return animepahePlayable(source, headers, playlist.text, embed, dub) ?: error(MISSING)
    }

    /**
     * One read, and one retry behind a fresh Cloudflare clearance when the
     * answer is a challenge page.
     */
    private suspend fun get(
        url: String,
        headers: Map<String, String>,
        origin: String,
        attempted: Boolean = false,
    ): HttpText {
        val body = read(url, headers) ?: error(BLOCKED)
        if (!animepaheChallenged(body.code, body.text)) return body
        if (attempted || !clearCloudflare(origin)) error(BLOCKED)
        return get(url, headers, origin, attempted = true)
    }

    private fun read(url: String, headers: Map<String, String>): HttpText? {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        val response = runCatching { http.newCall(builder.build()).execute() }.getOrNull() ?: return null
        response.use { return HttpText(it.code, it.body?.string().orEmpty()) }
    }

    /** One WebView clearance at a time per origin — parallel opens share it. */
    private suspend fun clearCloudflare(origin: String): Boolean {
        if (cfClearance === AnipmCfClearance.Noop) return false
        val lock = clearanceLocks.getOrPut(origin.lowercase()) { Mutex() }
        return lock.withLock {
            withTimeoutOrNull(CF_BUDGET_MS) {
                val cleared = cfClearance.clear(origin) ?: return@withTimeoutOrNull false
                jar.seed(cleared.origin, cleared.cookies)
                true
            } ?: false
        }
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun jsonHeaders(): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "Referer" to "$ORIGIN/",
        "User-Agent" to USER_AGENT,
        "X-Requested-With" to "XMLHttpRequest",
    )

    private fun htmlHeaders(): Map<String, String> = mapOf(
        "Accept" to "text/html,application/xhtml+xml",
        "Referer" to "$ORIGIN/",
        "User-Agent" to USER_AGENT,
    )

    private fun embedHeaders(): Map<String, String> = mapOf(
        "Accept" to "text/html,application/xhtml+xml",
        "Referer" to "$ORIGIN/",
        "User-Agent" to USER_AGENT,
    )

    private val clearanceLocks = ConcurrentHashMap<String, Mutex>()

    private data class HttpText(val code: Int, val text: String)

    companion object {
        const val ID = "animepahe"
        const val MISSING = "animepahe does not have this episode."
        const val NO_DUB = "animepahe has no English dub for this episode."
        const val BLOCKED = "animepahe could not be reached."
        const val ORIGIN = "https://animepahe.pw"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val CF_BUDGET_MS = 4_500L
        private const val MAX_PAGES = 12
    }
}

/** Process-wide cookies so animepahe.pw and kwik.cx keep their clearance. */
object AnimePaheCookies {
    val jar = MemoryCookieJar()
}

internal data class AnimePaheShow(
    val id: Int,
    val session: String,
    val title: String,
)

internal data class AnimePaheEpisode(
    val number: Int,
    val session: String,
)

internal data class AnimePaheRelease(
    val rows: List<AnimePaheEpisode>,
    val perPage: Int,
    val lastPage: Int,
)

internal data class AnimePaheEmbed(
    val url: String,
    val resolution: Int,
    val audio: String,
    val fansub: String,
)

/** The names to search, in the order the hint lists them. */
internal fun animepaheTitleCandidates(hint: String?): List<String> {
    if (hint.isNullOrBlank()) return emptyList()
    return hint.split("||")
        .map { FlixCrypto.cleanTitle(it) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(3)
}

internal fun animepaheSearch(payload: String): List<AnimePaheShow> {
    val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    val rows = root.optJSONArray("data") ?: return emptyList()
    val shows = ArrayList<AnimePaheShow>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val id = row.optInt("id")
        val session = row.optString("session").trim()
        if (id <= 0 || session.isEmpty()) continue
        shows += AnimePaheShow(id, session, row.optString("title").trim())
    }
    return shows
}

internal fun animepahePickShow(shows: List<AnimePaheShow>, titles: List<String>): AnimePaheShow? {
    val wanted = titles.map { animepaheNormalize(it) }.filter { it.isNotEmpty() }
    if (wanted.isEmpty()) return null
    shows.firstOrNull { show -> wanted.any { animepaheNormalize(show.title) == it } }?.let { return it }
    // The play page states the AniList id, so a loose match is still safe.
    return shows.firstOrNull { show ->
        val title = animepaheNormalize(show.title)
        title.isNotEmpty() && wanted.any { title.contains(it) || it.contains(title) }
    }
}

/** The cache keeps `id:session` because the release API wants the numeric id. */
internal fun animepaheCachedShow(raw: String): AnimePaheShow? {
    val id = raw.substringBefore(':').toIntOrNull() ?: return null
    val session = raw.substringAfter(':', "").trim()
    if (session.isEmpty()) return null
    return AnimePaheShow(id, session, "")
}

internal fun animepaheRelease(payload: String): AnimePaheRelease {
    val root = runCatching { JSONObject(payload) }.getOrNull()
        ?: return AnimePaheRelease(emptyList(), 0, 0)
    val rows = root.optJSONArray("data")
    val episodes = ArrayList<AnimePaheEpisode>()
    if (rows != null) {
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val session = row.optString("session").trim()
            if (session.isEmpty()) continue
            episodes += AnimePaheEpisode(row.optInt("episode"), session)
        }
    }
    return AnimePaheRelease(episodes, root.optInt("per_page"), root.optInt("last_page"))
}

internal fun animepaheEpisode(rows: List<AnimePaheEpisode>, number: Int): AnimePaheEpisode? =
    rows.firstOrNull { it.number == number }

/** The play page states which AniList entry it is playing. */
internal fun animepaheAnilistId(html: String): Int? {
    val tag = ANILIST_META.find(html)?.value ?: return null
    return CONTENT.find(tag)?.groupValues?.get(1)?.toIntOrNull()
}

internal fun animepaheEmbeds(html: String): List<AnimePaheEmbed> {
    val embeds = ArrayList<AnimePaheEmbed>()
    for (match in EMBED_BUTTON.findAll(html)) {
        val tag = match.value
        val url = match.groupValues[1].trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) continue
        embeds += AnimePaheEmbed(
            url = url,
            resolution = dataAttr(tag, "resolution").toIntOrNull() ?: 0,
            audio = dataAttr(tag, "audio").lowercase(),
            fansub = dataAttr(tag, "fansub"),
        )
    }
    return embeds
}

internal fun animepahePickEmbed(embeds: List<AnimePaheEmbed>, dub: Boolean): AnimePaheEmbed? {
    val pool = embeds.filter { if (dub) animepaheIsDub(it.audio) else animepaheIsSub(it.audio) }
    if (pool.isEmpty()) return null
    return pool.maxByOrNull { it.resolution }
}

private fun animepaheIsDub(audio: String): Boolean =
    audio == "eng" || audio == "en" || audio == "english"

private fun animepaheIsSub(audio: String): Boolean =
    audio == "jpn" || audio == "ja" || audio == "japanese"

internal fun animepaheChallenged(code: Int, body: String): Boolean {
    if (code == 403 || code == 503) return true
    val head = body.take(5_000).lowercase()
    return "just a moment" in head ||
        "cf-browser-verification" in head ||
        "challenge-platform" in head ||
        "attention required" in head ||
        "you have been blocked" in head
}

internal fun animepaheNormalize(raw: String): String =
    raw.lowercase()
        .replace(APOSTROPHE, "")
        .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
        .trim()

internal fun animepahePlayable(
    url: String,
    headers: Map<String, String>,
    playlist: String,
    embed: AnimePaheEmbed,
    dub: Boolean,
): PlayableSource? {
    if (!playlist.trimStart().startsWith("#EXTM3U")) return null
    val mode = if (dub) "dub" else "sub"
    val fields = BuiltInSourceMeta.animepahe(embed.resolution, mode)
    return PlayableSource(
        url = url,
        headers = headers,
        label = fields.quality ?: if (dub) "DUB" else "SUB",
        stripBytes = 0,
        subtitles = emptyList(),
        quality = fields.quality,
        audio = fields.audio,
        hls = !url.contains(".m3u8", ignoreCase = true),
        audioLanguage = requestedAudioLanguage(mode),
    )
}

/** The origin the kwik embed is served from, e.g. `https://kwik.cx`. */
internal fun kwikOrigin(embedUrl: String): String? {
    val match = ORIGIN_OF.matchEntire(embedUrl.trim()) ?: return null
    return match.groupValues[1]
}

/**
 * The master kwik's player points at. Newer embeds ship it inside a packed
 * script (`const source='…'` after unpacking); a plain one is read as is.
 */
internal fun kwikSource(html: String): String? {
    KWIK_SOURCE.find(html)?.let { return it.groupValues[1] }
    for (match in PACKED_ARGS.findAll(html)) {
        val radix = match.groupValues[2].toIntOrNull() ?: continue
        val count = match.groupValues[3].toIntOrNull() ?: continue
        val unpacked = kwikUnpack(
            jsString(match.groupValues[1]),
            radix,
            count,
            jsString(match.groupValues[4]).split('|'),
        ) ?: continue
        KWIK_SOURCE.find(unpacked)?.let { return it.groupValues[1] }
    }
    return null
}

/** The classic `eval(function(p,a,c,k,e,d){…}(payload,radix,count,words))` unpack. */
internal fun kwikUnpack(payload: String, radix: Int, count: Int, words: List<String>): String? {
    if (radix <= 0 || count <= 0) return null
    var text = payload
    for (index in count - 1 downTo 0) {
        val word = words.getOrNull(index) ?: continue
        if (word.isEmpty()) continue
        val token = kwikEncode(index, radix)
        text = text.replace(Regex("\\b" + Regex.escape(token) + "\\b")) { word }
    }
    return text
}

private fun kwikEncode(value: Int, radix: Int): String {
    val head = if (value < radix) "" else kwikEncode(value / radix, radix)
    val rem = value % radix
    val tail = if (rem > 35) (rem + 29).toChar().toString() else rem.toString(36)
    return head + tail
}

/** A JavaScript string literal, quotes included, as the text it stands for. */
private fun jsString(literal: String): String {
    val body = literal.removePrefix("'").removeSuffix("'")
    val out = StringBuilder(body.length)
    var index = 0
    while (index < body.length) {
        val char = body[index]
        if (char != '\\' || index + 1 >= body.length) {
            out.append(char)
            index += 1
            continue
        }
        when (val next = body[index + 1]) {
            'n' -> { out.append('\n'); index += 2 }
            'r' -> { out.append('\r'); index += 2 }
            't' -> { out.append('\t'); index += 2 }
            'b' -> { out.append('\b'); index += 2 }
            'f' -> { out.append('\u000C'); index += 2 }
            'x' -> {
                val code = body.substring(index + 2, (index + 4).coerceAtMost(body.length)).toIntOrNull(16)
                if (code == null) { out.append(char); index += 1 } else { out.append(code.toChar()); index += 4 }
            }
            'u' -> {
                val code = body.substring(index + 2, (index + 6).coerceAtMost(body.length)).toIntOrNull(16)
                if (code == null) { out.append(char); index += 1 } else { out.append(code.toChar()); index += 6 }
            }
            else -> { out.append(next); index += 2 }
        }
    }
    return out.toString()
}

private fun dataAttr(tag: String, name: String): String =
    Regex("""data-$name="([^"]*)"""").find(tag)?.groupValues?.get(1)?.trim().orEmpty()

private val APOSTROPHE = Regex("['\u2018\u2019\u02BC\u00B4\u2032`]")
private val ANILIST_META = Regex("""<meta[^>]*name="anilist"[^>]*>""")
private val CONTENT = Regex("""content="(\d+)"""")
private val EMBED_BUTTON = Regex("""<button[^>]*data-src="([^"]+)"[^>]*>""")
private val KWIK_SOURCE = Regex("""(?:const|var|let)\s+source\s*=\s*['"](https?://[^'"]+)['"]""")
private val PACKED_ARGS =
    Regex("""\}\(('(?:[^'\\]|\\.)*'),(\d+),(\d+),('(?:[^'\\]|\\.)*')\.split\('\|'\),0,\{\}\)\)""")
private val ORIGIN_OF = Regex("""(https?://[^/]+)/.*""")
