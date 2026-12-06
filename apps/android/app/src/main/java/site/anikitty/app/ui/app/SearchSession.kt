// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.runtime.saveable.Saver
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.search.CatalogFilter

/**
 * Last search grid, so a tab switch does not show an empty "nothing matches".
 * The filter is kept with it: the saved grid was filtered, so restoring it
 * under a reset filter would show results that no pill explains.
 */
internal object SearchSession {
    var query: String = ""
    var filter: CatalogFilter = CatalogFilter()
    var items: List<AnimeSummary> = emptyList()

    fun restore(query: String, filter: CatalogFilter = CatalogFilter()): List<AnimeSummary> {
        if (query.trim().length < 2) return emptyList()
        if (!this.query.equals(query.trim(), ignoreCase = true)) return emptyList()
        if (this.filter != filter) return emptyList()
        return items
    }

    fun save(query: String, items: List<AnimeSummary>, filter: CatalogFilter = CatalogFilter()) {
        this.query = query.trim()
        this.filter = filter
        this.items = items
    }
}

/** Survives process death, so a restored Search screen keeps its filter pills. */
@Suppress("UNCHECKED_CAST")
internal val CatalogFilterSaver: Saver<CatalogFilter, Any> = Saver(
    save = { f ->
        arrayListOf<Any?>(
            f.format, f.status, f.country, f.season,
            f.yearFrom, f.yearTo, f.episodesFrom, f.episodesTo, f.durationFrom, f.durationTo,
            f.minScore, ArrayList(f.genres), ArrayList(f.tags), f.sort, f.studioId, f.studioName,
            f.rating, f.source, f.dub,
        )
    },
    restore = { raw ->
        runCatching {
            val v = raw as List<Any?>
            CatalogFilter(
                format = v[0] as String?,
                status = v[1] as String?,
                country = v[2] as String?,
                season = v[3] as String?,
                yearFrom = v[4] as Int?,
                yearTo = v[5] as Int?,
                episodesFrom = v[6] as Int?,
                episodesTo = v[7] as Int?,
                durationFrom = v[8] as Int?,
                durationTo = v[9] as Int?,
                minScore = v[10] as Int?,
                genres = (v[11] as List<String>).toSet(),
                tags = (v[12] as List<String>).toSet(),
                sort = v[13] as String,
                studioId = v[14] as Int?,
                studioName = v[15] as String?,
                rating = v[16] as String?,
                source = v[17] as String?,
                dub = v[18] as String?,
            )
        }.getOrNull()
    },
)
