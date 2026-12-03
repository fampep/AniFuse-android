// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.junit.Assert.assertEquals
import org.junit.Test

class TenraiEpisodesTest {
    private fun episode(number: Int, synopsis: String?) = TenraiEpisode(
        number = number,
        title = "Episode $number",
        synopsis = synopsis,
        filler = false,
        recap = false,
        aired = null,
        durationSeconds = null,
        imageUrl = null,
        score = null,
    )

    @Test
    fun arcFooterUsesTheLastArcOnTheLine() {
        assertEquals(
            "East Blue · Orange Town",
            TenraiEpisodes.arcLabel(
                "Synopsis.\n\nEast Blue saga: Romance Dawn arc: (4/4) Orange Town arc: (1/5)",
            ),
        )
        assertEquals(
            "East Blue · Romance Dawn",
            TenraiEpisodes.arcLabel("East Blue saga: Romance Dawn arc: (1/4)"),
        )
        assertEquals(null, TenraiEpisodes.arcLabel("No arc marker here."))
    }

    @Test
    fun buildsConsecutiveArcRanges() {
        val arcs = TenraiEpisodes.buildArcs(
            listOf(
                episode(1, "East Blue saga: Romance Dawn arc: (1/2)"),
                episode(2, "East Blue saga: Romance Dawn arc: (2/2)"),
                episode(3, "East Blue saga: Orange Town arc: (1/2)"),
                episode(4, "East Blue saga: Orange Town arc: (2/2)"),
            ),
        )
        assertEquals(
            listOf(
                TenraiArc("East Blue · Romance Dawn", 1, 2),
                TenraiArc("East Blue · Orange Town", 3, 4),
            ),
            arcs,
        )
    }
}
