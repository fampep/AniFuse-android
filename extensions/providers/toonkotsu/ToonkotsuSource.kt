// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import site.anikitty.app.data.net.await
import site.anikitty.app.data.servers.ProviderHttp
import java.util.concurrent.TimeUnit

/**
 * On-device [Toonkotsu](https://toonkotsu.com/) source.
 *
 * The only one of the four with no signature at all: the site renders its
 * catalogue, title pages and chapter lists on the server, and page images come
 * from a predictable path —
 * `https://img.toonkotsu.com/api/page/{chapter}/data/{index}` — which 302s to a
 * signed CDN URL the image loader follows.
 *
 * The reader page only preloads the first couple of images, so the page count
 * is found by probing that path: 302 means the page exists, 404 means it does
 * not, which makes a binary search a handful of requests.
 */
class ToonkotsuSource(
    private val http: OkHttpClient = defaultClient(),
) : MangaSource {

    override val info = MangaSourceInfo(
        id = ID,
        name = "Toonkotsu",
        description = "toonkotsu.com — manga, manhwa and manhua, no signature needed.",
        iconUrl = "https://www.google.com/s2/favicons?domain=toonkotsu.com&sz=128",
        siteUrl = SITE,
    )

    override var includeAdult: Boolean = false

    override suspend fun browse(page: Int): MangaPageResult = withContext(Dispatchers.IO) {
        listing(SITE)
    }

    override suspend fun search(query: String, page: Int): MangaPageResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext browse(page)
        listing("$SITE/browse?q=" + java.net.URLEncoder.encode(clean, "UTF-8"))
    }

    override suspend fun detail(mangaId: String): MangaDetail = withContext(Dispatchers.IO) {
        val html = get("$SITE/manga/$mangaId")
        MangaDetail(
            summary = MangaSummary(
                sourceId = ID,
                id = mangaId,
                title = meta(html, "og:title") ?: title(html) ?: mangaId,
                coverUrl = meta(html, "og:image"),
                status = null,
                webUrl = "$SITE/manga/$mangaId",
            ),
            description = meta(html, "og:description") ?: meta(html, "description"),
            languages = emptyList(),
            firstChapterId = chapterLinks(html).firstOrNull()?.path,
            firstChapterSource = READER_SOURCE,
        )
    }

    override suspend fun chapters(
        mangaId: String,
        language: String?,
    ): List<MangaChapter> = withContext(Dispatchers.IO) {
        chapterLinks(get("$SITE/manga/$mangaId")).map { link ->
            MangaChapter(
                sourceId = ID,
                mangaId = mangaId,
                id = link.path,
                readerSource = READER_SOURCE,
                number = link.number,
                title = null,
                language = "en",
                webUrl = "$SITE/read/${link.path}",
            )
        }
    }

    override suspend fun pages(chapter: MangaChapter): MangaChapterPages = withContext(Dispatchers.IO) {
        val base = "$IMG/api/page/${chapter.id}/data/"
        // 302 = the page exists, 404 = past the end.
        var low = 0
        var high = MAX_PROBE
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (pageExists("$base$mid")) low = mid else high = mid - 1
        }
        val pages = (0..low).map { index ->
            MangaPage(index = index, url = "$base$index", referer = SITE)
        }
        if (pages.isEmpty()) error(MISSING)
        MangaChapterPages(chapter = chapter, mangaId = chapter.mangaId, pages = pages)
    }

    private suspend fun listing(url: String): MangaPageResult {
        val html = get(url)
        val items = CARD.findAll(html).map { match ->
            val id = match.groupValues[1]
            MangaSummary(
                sourceId = ID,
                id = id,
                title = match.groupValues[3].trim(),
                coverUrl = match.groupValues[2],
                webUrl = "$SITE/manga/$id",
            )
        }.toList().ifEmpty {
            // A list page has no cards, so fall back to its links and titles.
            val seen = LinkedHashSet<String>()
            LINK.findAll(html).mapNotNull { match ->
                val id = match.groupValues[1]
                if (!seen.add(id)) return@mapNotNull null
                MangaSummary(
                    sourceId = ID,
                    id = id,
                    title = match.groupValues[2].trim(),
                    coverUrl = null,
                    webUrl = "$SITE/manga/$id",
                )
            }.toList()
        }
        return MangaPageResult(items = items, page = 1, totalPages = 1, totalResults = items.size)
    }

    private data class ChapterLink(val path: String, val number: Double)

    private fun chapterLinks(html: String): List<ChapterLink> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<ChapterLink>()
        for (match in CHAPTER.findAll(html)) {
            val path = match.groupValues[1]
            if (!seen.add(path)) continue
            val number = match.groupValues[2].toDoubleOrNull() ?: 0.0
            out += ChapterLink(path, number)
        }
        return out.sortedBy { it.number }
    }

    private suspend fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .get()
            .build()
        http.newCall(request).await().use { response ->
            if (!response.isSuccessful) error(BLOCKED)
            return response.body?.string().orEmpty()
        }
    }

    /** A page image answers 302 to its signed CDN URL; past the end it is 404. */
    private suspend fun pageExists(url: String): Boolean {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .get()
            .build()
        http.newCall(request).await().use { response ->
            response.body?.close()
            return response.code != 404
        }
    }

    private fun meta(html: String, name: String): String? =
        Regex("""<meta[^>]+(?:property|name)="$name"[^>]+content="([^"]*)"""")
            .find(html)
            ?.groupValues
            ?.get(1)
            ?.takeIf { it.isNotBlank() }

    private fun title(html: String): String? =
        Regex("""<title>([^<]*)</title>""").find(html)?.groupValues?.get(1)
            ?.substringBefore(" —")?.substringBefore(" -")?.trim()?.takeIf { it.isNotBlank() }

    companion object {
        const val ID = "toonkotsu"
        const val SITE = "https://toonkotsu.com"
        const val IMG = "https://img.toonkotsu.com"
        const val MISSING = "Toonkotsu does not have this chapter."
        const val BLOCKED = "Toonkotsu could not be reached."
        private const val READER_SOURCE = "toonkotsu"
        private const val MAX_PROBE = 512
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        /** `data-card="id"` … title … cover. */
        private val CARD = Regex(
            """data-card="([^"]+)"[\s\S]{0,1500}?src="(https://img\.toonkotsu\.com/api/cover/[^"]+)"[\s\S]{0,2500}?<span class="name-en">([^<]*)</span>""",
        )

        /**
         * A list page carries links and title spans instead of cards. The
         * `title=` attributes on a card hold read counts and ratings, never
         * the name, so the name always comes from `span.name-en`.
         */
        private val LINK = Regex("""href="/manga/([^"/]+)"[\s\S]{0,800}?<span class="name-en">([^<]*)</span>""")

        /** `/read/{manga}~x~{key}~ch{num}` */
        private val CHAPTER = Regex("""href="/read/([^"]+?~ch(\d+(?:\.\d+)?))""")

        private fun defaultClient(): OkHttpClient = ProviderHttp.base.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
