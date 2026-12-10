// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

/**
 * Manga reading models.
 *
 * Manga is a different shape from streaming: a source has to list a catalogue,
 * then chapters, then page images for one chapter. Nothing here knows about
 * Media3 or episodes, so the same models serve every future manga source.
 */

/** Identity of one manga source, shown on the manga extensions page. */
data class MangaSourceInfo(
    val id: String,
    val name: String,
    val description: String,
    val iconUrl: String? = null,
    val siteUrl: String? = null,
)

/** A catalogue row: enough to draw a grid card and open the detail page. */
data class MangaSummary(
    val sourceId: String,
    val id: String,
    val title: String,
    val altTitle: String? = null,
    val coverUrl: String? = null,
    val status: String? = null,
    val year: Int? = null,
    val genres: List<String> = emptyList(),
    val chapterCount: Int? = null,
    val latestChapter: Double? = null,
    val contentRating: String? = null,
    val isAdult: Boolean = false,
    /** Webtoon style vertical strips read as one long page. */
    val isLongStrip: Boolean = false,
    val origin: String? = null,
    val webUrl: String? = null,
)

/** Everything the detail page needs that a grid card does not carry. */
data class MangaDetail(
    val summary: MangaSummary,
    val description: String? = null,
    val authors: List<String> = emptyList(),
    val artists: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val bannerUrl: String? = null,
    val languages: List<String> = emptyList(),
    val firstChapterId: String? = null,
    val firstChapterSource: String? = null,
    val rating: Double? = null,
    val viewCount: Long? = null,
)

/**
 * One readable chapter.
 *
 * [readerSource] is the source-side key the reader request needs (MangaDot
 * calls it `source`, e.g. `user`). It is not the AniFuse source id.
 */
data class MangaChapter(
    val sourceId: String,
    val mangaId: String,
    val id: String,
    val readerSource: String,
    val number: Double,
    val volume: Int? = null,
    val title: String? = null,
    val language: String = "en",
    val group: String? = null,
    val scanlator: String? = null,
    val pageCount: Int? = null,
    val dateAdded: String? = null,
    val webUrl: String? = null,
)

/** One page image. [width]/[height] are 0 when the source does not report them. */
data class MangaPage(
    val index: Int,
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
    /** Some image hosts only answer a request that looks like a browser. */
    val referer: String? = null,
    /**
     * A smaller copy of the same page, when the source publishes one.
     *
     * The data saver loads this instead of [url] while the phone is on mobile
     * data. Null means the source offers no smaller size, so the full page
     * loads either way — nothing is guessed from the url.
     */
    val smallUrl: String? = null,
)

/** A chapter plus the neighbour ids the reader uses for prev/next. */
data class MangaChapterPages(
    val chapter: MangaChapter,
    val mangaId: String,
    val pages: List<MangaPage>,
    val previousChapterId: String? = null,
    val nextChapterId: String? = null,
    val previousReaderSource: String? = null,
    val nextReaderSource: String? = null,
)

/** One page of catalogue results. */
data class MangaPageResult(
    val items: List<MangaSummary>,
    val page: Int,
    val totalPages: Int,
    val totalResults: Int,
)
