// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

/**
 * A manga source: catalogue, chapters and page images.
 *
 * Sources are plain objects owned by [MangaCatalog]. They never touch the
 * streaming catalogue (AniList ids, episodes, Media3), so a manga source can be
 * added without changing anything on the anime side.
 *
 * Every call is suspending and must let cancellation through: the UI cancels a
 * search when the query changes, and a source that keeps downloading after its
 * job is cancelled writes stale results into the next screen.
 */
interface MangaSource {
    val info: MangaSourceInfo

    /**
     * Adult titles are opt-in per install and default to off. A source must
     * honour this on every catalogue call, not only on [browse].
     */
    var includeAdult: Boolean

    /** Default listing (latest updates on most sites). [page] is 1-based. */
    suspend fun browse(page: Int): MangaPageResult

    /** Free-text search. [page] is 1-based. */
    suspend fun search(query: String, page: Int): MangaPageResult

    suspend fun detail(mangaId: String): MangaDetail

    /** Chapters for [mangaId], newest first is not guaranteed — callers sort. */
    suspend fun chapters(mangaId: String, language: String? = null): List<MangaChapter>

    /** Page images for one chapter. */
    suspend fun pages(chapter: MangaChapter): MangaChapterPages
}
