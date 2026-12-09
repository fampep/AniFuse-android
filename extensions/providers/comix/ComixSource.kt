// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.net.await
import site.anikitty.app.data.servers.ProviderHttp
import site.anikitty.app.data.servers.WebResponseSniffer
import site.anikitty.app.data.servers.WebViewResponseSniffer
import java.util.concurrent.TimeUnit

/**
 * On-device [Comix](https://comix.ws/) source.
 *
 * Comix renders its catalogue on the server and ships it as an `initial-data`
 * JSON blob keyed by query, so browse and detail are plain HTTP:
 *
 * - `/` → `["manga","top",{…}]`
 * - `/title/{hid}-{slug}` → `["manga","detail",{hid}]`
 *
 * Everything else is behind `/api/v1/…`, which answers `403 missing_token`
 * unless the request carries a `_` signature minted by the site's own bundle.
 * That bundle is VM-obfuscated and its config carries a Cloudflare Turnstile
 * key, so the signature is not portable. Search, chapters and pages therefore
 * run the page in a WebView and capture the response the site fetches for
 * itself, which keeps working when the signature scheme changes.
 */
class ComixSource(
    context: Context,
    private val http: OkHttpClient = defaultClient(),
    private val sniffer: WebResponseSniffer = WebViewResponseSniffer(context.applicationContext),
) : MangaSource {

    override val info = MangaSourceInfo(
        id = ID,
        name = "Comix",
        description = "comix.ws — manhwa, manga and manhua with a signed reader.",
        iconUrl = "https://www.google.com/s2/favicons?domain=comix.ws&sz=128",
        siteUrl = SITE,
    )

    override var includeAdult: Boolean = false

    override suspend fun browse(page: Int): MangaPageResult = withContext(Dispatchers.IO) {
        val data = initialData(SITE)
        val rows = data.queryArray("manga", "top")
        MangaPageResult(
            items = rows.map { it.toSummary() },
            page = 1,
            totalPages = 1,
            totalResults = rows.size,
        )
    }

    override suspend fun search(query: String, page: Int): MangaPageResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext browse(page)
        val body = sniffer.capture(
            urlMarker = "/api/v1/manga/search",
            origin = "$SITE/browse?q=" + java.net.URLEncoder.encode(clean, "UTF-8"),
        ) ?: error(BLOCKED)
        val rows = JSONObject(body).firstArray().filterIsInstance<JSONObject>()
        MangaPageResult(
            items = rows.map { it.toSummary() },
            page = 1,
            totalPages = 1,
            totalResults = rows.size,
        )
    }

    override suspend fun detail(mangaId: String): MangaDetail = withContext(Dispatchers.IO) {
        val data = initialData("$SITE/title/$mangaId")
        val manga = data.queryObject("manga", "detail")
            ?: error(MISSING)
        MangaDetail(
            summary = manga.toSummary(),
            description = manga.optString("synopsis").takeIf { it.isNotBlank() },
            authors = manga.stringList("authors"),
            artists = manga.stringList("artists"),
            tags = manga.stringList("tags"),
            bannerUrl = null,
            languages = emptyList(),
            firstChapterId = manga.optString("firstChapterUrl").chapterIdFromUrl(),
            firstChapterSource = READER_SOURCE,
            rating = manga.optDouble("ratedScore", 0.0).takeIf { it > 0.0 },
            viewCount = manga.optLong("followsTotal", 0L),
        )
    }

    override suspend fun chapters(
        mangaId: String,
        language: String?,
    ): List<MangaChapter> = withContext(Dispatchers.IO) {
        val body = sniffer.capture(
            urlMarker = "/api/v1/manga/$mangaId/chapters",
            origin = "$SITE/title/$mangaId",
        ) ?: error(BLOCKED)
        JSONObject(body).firstArray().filterIsInstance<JSONObject>().mapNotNull { row ->
            val id = row.optString("id").ifBlank { row.optString("hid") }
            if (id.isBlank()) return@mapNotNull null
            MangaChapter(
                sourceId = ID,
                mangaId = mangaId,
                id = id,
                readerSource = READER_SOURCE,
                number = row.optDouble("number", row.optDouble("chapter", 0.0)),
                volume = row.optInt("volume", 0).takeIf { it > 0 },
                title = row.optString("title").takeIf { it.isNotBlank() },
                language = row.optString("language").ifBlank { "en" },
                group = row.optString("group").ifBlank { row.optString("groupName") }
                    .takeIf { it.isNotBlank() },
                scanlator = null,
                pageCount = row.optInt("pages", row.optInt("pageCount", 0)).takeIf { it > 0 },
                dateAdded = null,
                webUrl = row.optString("url").takeIf { it.isNotBlank() }?.let { SITE + it },
            )
        }
    }

    override suspend fun pages(chapter: MangaChapter): MangaChapterPages = withContext(Dispatchers.IO) {
        val pageUrl = chapter.webUrl ?: "$SITE/title/${chapter.mangaId}/${chapter.id}"
        val body = sniffer.capture(
            urlMarker = "/api/v1/chapters/${chapter.id}",
            origin = pageUrl,
        ) ?: error(BLOCKED)
        val pages = JSONObject(body).firstArray().mapIndexedNotNull { index, row ->
            val url = when (row) {
                is String -> row
                is JSONObject -> row.optString("url")
                    .ifBlank { row.optString("src") }
                    .ifBlank { row.optString("image") }
                    .ifBlank { row.optString("file") }
                else -> ""
            }
            if (url.isBlank()) return@mapIndexedNotNull null
            MangaPage(
                index = index,
                url = if (url.startsWith("http")) url else SITE + url,
                width = (row as? JSONObject)?.optInt("width", 0) ?: 0,
                height = (row as? JSONObject)?.optInt("height", 0) ?: 0,
            )
        }
        if (pages.isEmpty()) error(MISSING)
        MangaChapterPages(
            chapter = chapter,
            mangaId = chapter.mangaId,
            pages = pages,
        )
    }

    /** The SSR blob: `{ page, queries: { "<json query key>": result } }`. */
    private suspend fun initialData(url: String): JSONObject {
        val html = get(url)
        val match = Regex(
            """<script type="application/json" id="initial-data">(.*?)</script>""",
            RegexOption.DOT_MATCHES_ALL,
        ).find(html) ?: error(MISSING)
        return JSONObject(match.groupValues[1])
    }

    /**
     * Query keys are serialized JSON arrays that carry their parameters, e.g.
     * `["manga","top",{"type":"trending",�}]`, so they are matched by prefix.
     */
    private fun JSONObject.queryEntry(vararg parts: String): Any? {
        val queries = optJSONObject("queries") ?: return null
        val prefix = parts.joinToString(",") { JSONObject.quote(it) }.let { "[$it" }
        val keys = queries.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key.startsWith(prefix)) return queries.opt(key)
        }
        return null
    }

    private fun JSONObject.queryArray(vararg parts: String): List<JSONObject> {
        val rows = queryEntry(*parts) as? JSONArray ?: return emptyList()
        return (0 until rows.length()).mapNotNull { rows.opt(it) as? JSONObject }
    }

    private fun JSONObject.queryObject(vararg parts: String): JSONObject? =
        queryEntry(*parts) as? JSONObject

    private suspend fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .get()
            .build()
        http.newCall(request).await().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error(BLOCKED)
            return body
        }
    }

    private fun JSONObject.toSummary(): MangaSummary {
        val hid = optString("hid").ifBlank { optString("id") }
        val type = optString("type")
        val poster = optJSONObject("poster")
        return MangaSummary(
            sourceId = ID,
            id = hid,
            title = optString("title"),
            altTitle = optJSONArray("altTitles")?.optString(0)?.takeIf { it.isNotBlank() },
            coverUrl = (poster?.optString("large") ?: poster?.optString("medium"))
                ?.takeIf { it.isNotBlank() }
                ?.let { if (it.startsWith("http")) it else SITE + it },
            status = optString("status").takeIf { it.isNotBlank() },
            year = optInt("year", 0).takeIf { it > 0 },
            genres = stringList("genres"),
            chapterCount = optInt("latestChapter", 0).takeIf { it > 0 },
            latestChapter = optDouble("latestChapter", 0.0).takeIf { it > 0.0 },
            contentRating = optString("contentRating").takeIf { it.isNotBlank() },
            isAdult = optString("contentRating").let {
                it == "erotica" || it == "pornographic"
            },
            // Webtoons are the vertical format; the site ships them as manhwa
            // and manhua rather than flagging a long strip.
            isLongStrip = type == "manhwa" || type == "manhua",
            origin = when (type) {
                "manhwa" -> "KR"
                "manhua" -> "CN"
                "manga" -> "JP"
                else -> null
            },
            webUrl = optString("url").takeIf { it.isNotBlank() }?.let { SITE + it },
        )
    }

    private fun JSONObject.stringList(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.opt(i)
            val text = when (value) {
                is String -> value
                is JSONObject -> value.optString("name").ifBlank { value.optString("title") }
                else -> ""
            }
            if (text.isNotBlank()) out += text
        }
        return out
    }

    /** The first array of objects (or strings) anywhere in a response. */
    private fun JSONObject.firstArray(): List<Any> {
        val direct = optJSONArray("data") ?: optJSONArray("items") ?: optJSONArray("chapters")
            ?: optJSONArray("images") ?: optJSONArray("pages")
        if (direct != null) return (0 until direct.length()).mapNotNull { direct.opt(it) }
        val keys = keys()
        while (keys.hasNext()) {
            val value = opt(keys.next())
            if (value is JSONArray && value.length() > 0) {
                return (0 until value.length()).mapNotNull { value.opt(it) }
            }
        }
        return emptyList()
    }

    /** `/title/{hid}-{slug}/{chapterId}-chapter-{n}` → the chapter id. */
    private fun String.chapterIdFromUrl(): String? =
        Regex("""/(\d+)-chapter-""").find(this)?.groupValues?.get(1)

    companion object {
        const val ID = "comix"
        const val SITE = "https://comix.ws"
        const val MISSING = "Comix does not have this chapter."
        const val BLOCKED = "Comix could not be reached."
        private const val READER_SOURCE = "comix"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
