// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.servers.WebResponseSniffer
import site.anikitty.app.data.servers.WebViewResponseSniffer

/**
 * On-device [MangaFire](https://mangafire.to/) source.
 *
 * MangaFire renders nothing on the server: the page is a shell and every list
 * comes from `/api/v2`, which answers `403 missing_token` without the `vrf`
 * signature the site's own bundle mints. That signature is single use — a
 * replayed one comes back `invalid_token` — so it cannot be lifted and reused.
 *
 * The source therefore loads the real page in a WebView and captures the
 * response the site fetches for itself:
 *
 * - `/` → `/api/v2/titles` and `/api/v2/titles/top`
 * - `/title/{hid}` → `/api/v2/titles/{hid}` and `/api/v2/titles/{hid}/chapters`
 * - `/title/{hid}/chapter/{chapter}` → `/api/v2/chapters/{chapter}`
 *
 * Page images live on a hashed CDN path and need no signature of their own.
 */
class MangaFireSource(
    context: Context,
    private val sniffer: WebResponseSniffer = WebViewResponseSniffer(context.applicationContext),
) : MangaSource {

    override val info = MangaSourceInfo(
        id = ID,
        name = "MangaFire",
        description = "mangafire.to — manga, manhwa and manhua behind a signed reader.",
        iconUrl = "https://www.google.com/s2/favicons?domain=mangafire.to&sz=128",
        siteUrl = SITE,
    )

    override var includeAdult: Boolean = false

    override suspend fun browse(page: Int): MangaPageResult = withContext(Dispatchers.IO) {
        val body = sniffer.capture(urlMarker = "/api/v2/titles?", origin = "$SITE/") ?: error(BLOCKED)
        listing(body)
    }

    override suspend fun search(query: String, page: Int): MangaPageResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext browse(page)
        val body = sniffer.capture(
            urlMarker = "/api/v2/titles?",
            origin = "$SITE/filter?keyword=" + java.net.URLEncoder.encode(clean, "UTF-8"),
        ) ?: error(BLOCKED)
        listing(body)
    }

    override suspend fun detail(mangaId: String): MangaDetail = withContext(Dispatchers.IO) {
        val body = sniffer.capture(
            urlMarker = "/api/v2/titles/$mangaId?",
            origin = "$SITE/title/$mangaId",
        ) ?: error(BLOCKED)
        val manga = JSONObject(body).firstObject() ?: error(MISSING)
        MangaDetail(
            summary = manga.toSummary(mangaId),
            description = manga.text("synopsis") ?: manga.text("description"),
            authors = manga.stringList("authors"),
            artists = manga.stringList("artists"),
            tags = manga.stringList("tags") + manga.stringList("genres"),
            languages = manga.stringList("languages"),
            firstChapterId = null,
            firstChapterSource = READER_SOURCE,
            rating = manga.double("rating") ?: manga.double("score"),
            viewCount = manga.long("views") ?: 0L,
        )
    }

    override suspend fun chapters(
        mangaId: String,
        language: String?,
    ): List<MangaChapter> = withContext(Dispatchers.IO) {
        val body = sniffer.capture(
            urlMarker = "/api/v2/titles/$mangaId/chapters",
            origin = "$SITE/title/$mangaId",
        ) ?: error(BLOCKED)
        JSONObject(body).firstArray().filterIsInstance<JSONObject>().mapNotNull { row ->
            val id = row.text("id") ?: row.text("hid") ?: return@mapNotNull null
            MangaChapter(
                sourceId = ID,
                mangaId = mangaId,
                id = id,
                readerSource = READER_SOURCE,
                number = row.double("number") ?: row.double("chapter") ?: 0.0,
                volume = row.int("volume"),
                title = row.text("title"),
                language = row.text("language") ?: language ?: "en",
                group = row.text("group") ?: row.text("group_name"),
                scanlator = null,
                pageCount = row.int("pages") ?: row.int("page_count"),
                dateAdded = row.text("created_at"),
                webUrl = "$SITE/title/$mangaId/chapter/$id",
            )
        }
    }

    override suspend fun pages(chapter: MangaChapter): MangaChapterPages = withContext(Dispatchers.IO) {
        val pageUrl = chapter.webUrl ?: "$SITE/title/${chapter.mangaId}/chapter/${chapter.id}"
        val body = sniffer.capture(
            urlMarker = "/api/v2/chapters/${chapter.id}",
            origin = pageUrl,
        ) ?: error(BLOCKED)
        val pages = JSONObject(body).firstArray().mapIndexedNotNull { index, row ->
            val url = when (row) {
                is String -> row
                is JSONObject -> row.text("url") ?: row.text("src") ?: row.text("image")
                    ?: row.text("file")
                else -> null
            } ?: return@mapIndexedNotNull null
            MangaPage(
                index = index,
                url = if (url.startsWith("http")) url else SITE + url,
                width = (row as? JSONObject)?.int("width") ?: 0,
                height = (row as? JSONObject)?.int("height") ?: 0,
            )
        }
        if (pages.isEmpty()) error(MISSING)
        MangaChapterPages(chapter = chapter, mangaId = chapter.mangaId, pages = pages)
    }

    private fun listing(body: String): MangaPageResult {
        val rows = JSONObject(body).firstArray()
        return MangaPageResult(
            items = rows.mapNotNull { row -> (row as? JSONObject)?.toSummary() },
            page = 1,
            totalPages = 1,
            totalResults = rows.size,
        )
    }

    private fun JSONObject.toSummary(fallbackId: String = ""): MangaSummary {
        val hid = text("hid") ?: text("id") ?: fallbackId
        val type = text("type")?.lowercase()
        return MangaSummary(
            sourceId = ID,
            id = hid,
            title = text("title") ?: text("name") ?: "",
            altTitle = text("alt_title") ?: text("altTitle"),
            coverUrl = coverUrl(),
            status = text("status"),
            year = int("year"),
            genres = stringList("genres"),
            chapterCount = int("chapters_count") ?: int("latest_chapter"),
            latestChapter = double("latest_chapter"),
            contentRating = text("content_rating"),
            isAdult = text("content_rating").let {
                it == "erotica" || it == "pornographic"
            },
            isLongStrip = type == "manhwa" || type == "manhua",
            origin = when (type) {
                "manhwa" -> "KR"
                "manhua" -> "CN"
                "manga" -> "JP"
                else -> null
            },
            webUrl = if (hid.isBlank()) null else "$SITE/title/$hid",
        )
    }

    private fun JSONObject.coverUrl(): String? {
        val poster = optJSONObject("poster") ?: optJSONObject("cover")
        val raw = poster?.text("large") ?: poster?.text("medium") ?: poster?.text("url")
            ?: text("cover") ?: text("poster") ?: text("thumbnail")
        return raw?.let { if (it.startsWith("http")) it else SITE + it }
    }

    private fun JSONObject.text(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key) ?: return null
        return value.toString().takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.int(key: String): Int? =
        if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toInt()

    private fun JSONObject.long(key: String): Long? =
        if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toLong()

    private fun JSONObject.double(key: String): Double? =
        if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toDouble()

    private fun JSONObject.stringList(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.opt(i)
            val text = when (value) {
                is String -> value
                is JSONObject -> value.text("name") ?: value.text("title")
                else -> null
            }
            if (!text.isNullOrBlank()) out += text
        }
        return out
    }

    /** The first array anywhere in a response: items, data, chapters or images. */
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

    /** The detail object: the response itself, or its `data`/`title` wrapper. */
    private fun JSONObject.firstObject(): JSONObject? =
        optJSONObject("data") ?: optJSONObject("title") ?: optJSONObject("manga") ?: this

    companion object {
        const val ID = "mangafire"
        const val SITE = "https://mangafire.to"
        const val MISSING = "MangaFire does not have this chapter."
        const val BLOCKED = "MangaFire could not be reached."
        private const val READER_SOURCE = "mangafire"
    }
}
