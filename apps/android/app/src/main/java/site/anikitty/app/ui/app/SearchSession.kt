// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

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
