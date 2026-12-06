// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.runtime.saveable.Saver
import site.anikitty.app.data.search.CatalogFilter

/** Survives process death, so a restored Search screen keeps its filter pills. */
internal val CatalogFilterSaver: Saver<CatalogFilter, Any> = Saver(
    save = { f -> f.toSavedList() },
    restore = { raw -> CatalogFilter.fromSavedList(raw) },
)
