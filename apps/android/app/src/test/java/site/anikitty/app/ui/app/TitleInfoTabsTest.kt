package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimeRelation
import site.anikitty.app.data.anilist.AnimeSummary

class TitleInfoTabsTest {
    private fun anime(
        relations: List<AnimeRelation> = emptyList(),
        status: String? = "FINISHED",
        format: String? = "TV",
        averageScore: Int? = 84,
    ) = AnimeSummary(
        id = 10,
        title = "Season 2",
        coverImageUrl = null,
        episodes = 12,
        format = format,
        averageScore = averageScore,
        status = status,
        season = "SPRING",
        seasonYear = 2020,
        relations = relations,
    )

    @Test
    fun pillsShowOnlyRealData() {
        val pills = infoStatPills(anime(status = "RELEASING"), episodeCount = 12, runtimeMinutes = 24)
        assertEquals(InfoPill.Kind.Score, pills.first().kind)
        assertTrue(pills.any { it.text == "12 episodes" })
        assertTrue(pills.any { it.text == "24m / ep" })
        assertEquals(InfoPill.Kind.Airing, pills.last().kind)
        val bare = infoStatPills(anime(averageScore = null, status = null, format = null), 0, null)
        assertTrue(bare.none { it.kind == InfoPill.Kind.Score })
        assertTrue(bare.none { it.text.contains("episode") })
    }

    @Test
    fun movieDropsEpisodeCountAndUsesMinutes() {
        val pills = infoStatPills(anime(format = "MOVIE"), episodeCount = 1, runtimeMinutes = 110)
        assertTrue(pills.none { it.text.contains("episode") })
        assertTrue(pills.any { it.text == "110 min" })
    }

    @Test
    fun watchSublineReadsResumeFirst() {
        assertEquals(
            "12 min left",
            infoWatchSubline(false, 3, true, 600_000L, 1_320_000L, 2, 24),
        )
        assertEquals("Up next · 2 watched", infoWatchSubline(false, 3, false, 0L, 0L, 2, 24))
        assertEquals("Start from the beginning", infoWatchSubline(false, 1, false, 0L, 0L, 0, 24))
        assertEquals("95 min", infoWatchSubline(true, 1, false, 0L, 0L, 0, 95))
    }

    @Test
    fun franchiseSortsByReleaseAndKeepsCurrent() {
        val order = franchiseOrder(
            anime(
                relations = listOf(
                    AnimeRelation(3, "Season 3", null, "SEQUEL", "TV", 12, "FALL", 2022),
                    AnimeRelation(1, "Season 1", null, "PREQUEL", "TV", 12, "WINTER", 2018),
                    AnimeRelation(5, "Manga", null, "SOURCE", "MANGA"),
                    AnimeRelation(4, "Movie", null, "SEQUEL", "MOVIE"),
                ),
            ),
        )
        assertEquals(listOf(1, 10, 4, 3), order.map { it.id })
        assertTrue(order[1].current)
    }

    @Test
    fun noFranchiseWithoutLinks() {
        assertTrue(franchiseOrder(anime()).isEmpty())
    }
}
