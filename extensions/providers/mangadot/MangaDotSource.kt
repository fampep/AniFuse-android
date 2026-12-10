// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import site.anikitty.app.data.net.await
import site.anikitty.app.data.servers.ProviderHttp
import java.util.concurrent.TimeUnit

/**
 * On-device [MangaDot](https://mangadot.net/) source.
 *
 * MangaDot is a React Router app with a small public JSON API next to it:
 *
 * - `GET /api/search?search=&page=&limit=&hide_adult=1` — catalogue and search
 * - `GET /api/manga/{id}` — detail, plus the first chapter to open
 * - `GET /api/manga/{id}/chapters/list?lang=` — every chapter, no auth
 * - `GET /chapter/{id}.data?source=` — the reader payload (see [TurboStream])
 *
 * `/api/manga/{id}/chapters` (without `/list`) answers 401 for guests, so the
 * chapter list deliberately goes through the `/list` route.
 *
 * Adult titles are filtered server side with `hide_adult=1` unless the reader
 * turned the adult switch on, which is why [includeAdult] is read on every
 * catalogue call instead of only on [browse].
 */
class MangaDotSource(
    private val http: OkHttpClient = defaultClient(),
) : MangaSource {

    override val info = MangaSourceInfo(
        id = ID,
        name = "MangaDot",
        description = "mangadot.net — manga, manhwa and manhua with a paged reader.",
        iconUrl = "https://www.google.com/s2/favicons?domain=mangadot.net&sz=128",
        siteUrl = SITE,
    )

    override var includeAdult: Boolean = false

    override suspend fun browse(page: Int): MangaPageResult = listing(page, "")

    override suspend fun search(query: String, page: Int): MangaPageResult =
        listing(page, query.trim())

    /**
     * MangaDot has no related listing, so the closest thing is its own genre
     * filter: `/api/search?genres=` narrows the catalogue to the series that
     * carry every genre asked for, and the same author fills the rest.
     */
    override suspend fun related(mangaId: String, detail: MangaDetail): List<MangaSummary> =
        withContext(Dispatchers.IO) {
            val out = LinkedHashMap<String, MangaSummary>()

            fun take(rows: List<MangaSummary>) {
                for (row in rows) {
                    if (row.id.isBlank() || row.id == mangaId) continue
                    out.putIfAbsent(row.id, row)
                }
            }

            val genres = detail.summary.genres.map { it.trim() }.filter { it.isNotBlank() }
            if (genres.isNotEmpty()) {
                take(listing(1, "", genres.take(3).joinToString(",")).items)
            }
            if (out.size < MangaSource.RELATED_LIMIT) {
                val name = (detail.authors + detail.artists).firstOrNull { it.isNotBlank() }
                if (name != null) take(listing(1, name).items)
            }
            if (out.isEmpty()) {
                take(listing(1, "").items)
            }
            out.values.take(MangaSource.RELATED_LIMIT)
        }

    override suspend fun detail(mangaId: String): MangaDetail = withContext(Dispatchers.IO) {
        val json = JSONObject(get("$API/manga/$mangaId"))
        val manga = json.optJSONObject("manga") ?: error(MISSING)
        MangaDetail(
            summary = manga.toSummary(),
            description = manga.text("description"),
            authors = manga.names("authors"),
            artists = manga.names("artists"),
            tags = manga.tagNames(),
            bannerUrl = manga.text("banner_image")?.absolute(),
            languages = manga.strings("chapter_languages"),
            firstChapterId = json.long("first_chapter_id")?.takeIf { it > 0 }?.toString(),
            firstChapterSource = json.text("first_chapter_source"),
            rating = manga.double("avg_rating")?.takeIf { it > 0.0 },
            viewCount = manga.long("view_count") ?: 0L,
        )
    }

    override suspend fun chapters(
        mangaId: String,
        language: String?,
    ): List<MangaChapter> = withContext(Dispatchers.IO) {
        val url = "$API/manga/$mangaId/chapters/list".toHttpUrl().newBuilder()
            .apply { language?.takeIf { it.isNotBlank() }?.let { addQueryParameter("lang", it) } }
            .build()
        val rows = JSONArray(get(url.toString()))
        val out = ArrayList<MangaChapter>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val id = row.long("id")?.toString() ?: continue
            val readerSource = row.text("source") ?: DEFAULT_READER_SOURCE
            out += MangaChapter(
                sourceId = ID,
                mangaId = mangaId,
                id = id,
                readerSource = readerSource,
                number = row.double("chapter_number") ?: 0.0,
                volume = row.int("volume_number"),
                title = row.text("chapter_title"),
                language = row.text("language") ?: "en",
                group = row.text("group_name"),
                scanlator = row.text("scanlator_name"),
                pageCount = row.int("page_count"),
                dateAdded = row.text("date_added"),
                webUrl = "$SITE/chapter/$id?source=$readerSource",
            )
        }
        out
    }

    override suspend fun pages(chapter: MangaChapter): MangaChapterPages = withContext(Dispatchers.IO) {
        val url = "$SITE/chapter/${chapter.id}.data".toHttpUrl().newBuilder()
            .addQueryParameter("source", chapter.readerSource)
            .build()
        val root = TurboStream(get(url.toString())).root()
        // The reader payload is the one map that carries the page list; the
        // route id around it changes with every deploy.
        val holder = root.findMapWith("images") ?: error(MISSING)
        val rawImages = holder["images"] as? List<*> ?: error(MISSING)
        val pages = rawImages.mapIndexedNotNull { index, raw ->
            val image = raw as? Map<*, *> ?: return@mapIndexedNotNull null
            val path = (image["url"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            MangaPage(
                index = index,
                url = path.absolute(),
                width = (image["w"] as? Number)?.toInt() ?: 0,
                height = (image["h"] as? Number)?.toInt() ?: 0,
            )
        }
        if (pages.isEmpty()) error(MISSING)
        val manga = holder["manga"] as? Map<*, *>
        MangaChapterPages(
            chapter = chapter,
            mangaId = (manga?.get("id") as? Number)?.toLong()?.toString()
                ?: chapter.mangaId,
            pages = pages,
            previousChapterId = holder.longString("prev_chapter_id"),
            nextChapterId = holder.longString("next_chapter_id"),
            previousReaderSource = holder["prev_source"] as? String,
            nextReaderSource = holder["next_source"] as? String,
        )
    }

    private suspend fun listing(page: Int, query: String, genres: String = ""): MangaPageResult =
        withContext(Dispatchers.IO) {
            val url = "$API/search".toHttpUrl().newBuilder()
                .addQueryParameter("search", query)
                .addQueryParameter("page", page.coerceAtLeast(1).toString())
                .addQueryParameter("limit", PAGE_SIZE.toString())
                .apply { if (genres.isNotBlank()) addQueryParameter("genres", genres) }
                .apply { if (!includeAdult) addQueryParameter("hide_adult", "1") }
                .build()
            val json = JSONObject(get(url.toString()))
            val pagination = json.optJSONObject("pagination")
            MangaPageResult(
                items = json.optJSONArray("manga_list").toSummaries(),
                page = pagination?.int("current_page") ?: page,
                totalPages = pagination?.int("total_pages") ?: 1,
                totalResults = pagination?.int("total_results") ?: 0,
            )
        }

    private suspend fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "$SITE/")
            .get()
            .build()
        http.newCall(request).await().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error(BLOCKED)
            if (body.isBlank()) error(MISSING)
            return body
        }
    }

    private fun JSONArray?.toSummaries(): List<MangaSummary> {
        if (this == null) return emptyList()
        val out = ArrayList<MangaSummary>(length())
        for (i in 0 until length()) {
            val row = optJSONObject(i) ?: continue
            out += row.toSummary()
        }
        return out
    }

    private fun JSONObject.toSummary(): MangaSummary {
        val id = long("id")?.toString().orEmpty()
        return MangaSummary(
            sourceId = ID,
            id = id,
            title = text("title").orEmpty(),
            altTitle = text("title_romanized") ?: text("title_native"),
            coverUrl = text("photo")?.absolute(),
            status = text("status"),
            year = int("year"),
            genres = strings("genres"),
            chapterCount = int("chapter_count"),
            latestChapter = double("latest_chapter_number"),
            contentRating = text("content_rating"),
            isAdult = optBoolean("is_adult", false),
            isLongStrip = optBoolean("is_longstrip", false),
            origin = text("country_of_origin"),
            webUrl = if (id.isBlank()) null else "$SITE/manga/$id",
        )
    }

    /** `tags` is a list of categories, each holding its own list of tags. */
    private fun JSONObject.tagNames(): List<String> {
        val categories = optJSONArray("tags") ?: return emptyList()
        val out = LinkedHashSet<String>()
        for (i in 0 until categories.length()) {
            val category = categories.optJSONObject(i) ?: continue
            val tags = category.optJSONArray("tags") ?: continue
            for (j in 0 until tags.length()) {
                val tag = tags.optJSONObject(j) ?: continue
                tag.text("name")?.let { out += it }
            }
        }
        return out.toList()
    }

    private fun JSONObject.strings(key: String): List<String> {
        val raw = opt(key)
        val array = when (raw) {
            is JSONArray -> raw
            // Authors and artists arrive as a JSON array encoded in a string.
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
        if (array == null) {
            // A lone name rather than a list.
            return listOfNotNull((raw as? String)?.takeIf { it.isNotBlank() })
        }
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

    /** Authors and artists arrive as objects, plain strings, or not at all. */
    private fun JSONObject.names(key: String): List<String> = strings(key)

    private fun JSONObject.text(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key) ?: return null
        return value.toString().takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.int(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toInt()
    }

    private fun JSONObject.long(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toLong()
    }

    private fun JSONObject.double(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toDouble()
    }

    private fun Map<*, *>.longString(key: String): String? =
        (this[key] as? Number)?.toLong()?.takeIf { it > 0 }?.toString()

    private fun String.absolute(): String =
        if (startsWith("http://") || startsWith("https://")) this else SITE + this

    companion object {
        const val ID = "mangadot"
        const val SITE = "https://mangadot.net"
        const val API = "$SITE/api"
        const val MISSING = "MangaDot does not have this chapter."
        const val BLOCKED = "MangaDot could not be reached."
        const val PAGE_SIZE = 24
        private const val DEFAULT_READER_SOURCE = "user"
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
