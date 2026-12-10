// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import site.anikitty.app.data.net.runCatchingCancellable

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

    /**
     * The lighter copy of [page], for the reader's data saver.
     *
     * A source that publishes a smaller image answers with it; every other
     * source answers null and the full page loads, because a url that merely
     * looks resizable is not proof that a smaller file is there. The default
     * reads [MangaPage.smallUrl], so a source only has to fill that in.
     */
    fun smallerPage(page: MangaPage): MangaPage? {
        val small = page.smallUrl?.takeIf { it.isNotBlank() && it != page.url } ?: return null
        return page.copy(url = small)
    }

    /**
     * Other series from this source to put beside [mangaId] on the detail page.
     *
     * The default reads the source's own search: the same author (or artist)
     * first, then the genres the series already has, and the catalogue when it
     * has neither. A source that publishes a real "related" or "recommended"
     * listing should override this instead.
     *
     * Rows never include [mangaId] itself. Callers filter 18+ titles, so a
     * source does not have to.
     */
    suspend fun related(mangaId: String, detail: MangaDetail): List<MangaSummary> {
        val out = LinkedHashMap<String, MangaSummary>()

        fun take(rows: List<MangaSummary>) {
            for (row in rows) {
                if (row.id.isBlank() || row.id == mangaId) continue
                out.putIfAbsent("${row.sourceId}:${row.id}", row)
            }
        }

        val names = (detail.authors + detail.artists)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
        for (name in names) {
            if (out.size >= RELATED_LIMIT) break
            take(runCatchingCancellable { search(name, 1).items }.getOrElse { emptyList() })
        }

        // A source that answers with a WebView pays for every one of these, so
        // the genre pass asks for a few, not for all of them.
        val genres = detail.summary.genres
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
        for (genre in genres) {
            if (out.size >= RELATED_LIMIT) break
            take(runCatchingCancellable { search(genre, 1).items }.getOrElse { emptyList() })
        }

        // A series with no author and no genres still gets a row of its
        // neighbours rather than an empty shelf.
        if (out.isEmpty()) {
            take(runCatchingCancellable { browse(1).items }.getOrElse { emptyList() })
        }
        return out.values.take(RELATED_LIMIT)
    }

    companion object {
        /** How many related titles the detail page asks for. */
        const val RELATED_LIMIT = 12
    }
}
