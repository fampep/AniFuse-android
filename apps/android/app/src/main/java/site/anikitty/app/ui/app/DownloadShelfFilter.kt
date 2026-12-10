// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import site.anikitty.app.data.download.EpisodeDownloadEntity

/** Downloads shelf filter: everything, ready to watch, still moving, held, or needing a retry. */
internal enum class DownloadFilter(val label: String) {
    All("All"),
    Ready("Ready"),
    Active("In progress"),
    Paused("Paused"),
    Failed("Failed"),
}

internal fun DownloadFilter.matches(phase: String): Boolean = when (this) {
    DownloadFilter.All -> true
    DownloadFilter.Ready -> phase == "READY"
    DownloadFilter.Active -> phase == "QUEUED" || phase == "RUNNING"
    DownloadFilter.Paused -> phase == "PAUSED"
    DownloadFilter.Failed -> phase == "FAILED"
}

/** Chips worth showing: All, plus each bucket that has rows. "Ready · 4". */
internal fun downloadFilterChips(rows: List<EpisodeDownloadEntity>): List<Pair<DownloadFilter, String>> {
    val chips = DownloadFilter.entries.mapNotNull { filter ->
        val count = rows.count { filter.matches(it.phase) }
        when {
            filter == DownloadFilter.All -> filter to "All · ${rows.size}"
            count > 0 -> filter to "${filter.label} · $count"
            else -> null
        }
    }
    // One bucket alone is the same as All: no row of chips for nothing.
    return if (chips.size <= 2) emptyList() else chips
}
