package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.anikitty.app.data.anilist.AnimePerson
import site.anikitty.app.data.anilist.AnimeSummary

class TitleSpineTest {
    private fun anime(
        staff: List<AnimePerson> = emptyList(),
        studios: List<String> = emptyList(),
        genres: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        malThemes: List<String> = emptyList(),
    ) = AnimeSummary(
        id = 1,
        title = "Frieren",
        coverImageUrl = null,
        episodes = 28,
        format = "TV",
        averageScore = 91,
        staff = staff,
        studios = studios,
        genres = genres,
        tags = tags,
        malThemes = malThemes,
    )

    @Test
    fun crewKeepsOnlyDirectorAndSeriesComposition() {
        val facts = spineCrewFacts(
            anime(
                studios = listOf("Madhouse"),
                staff = listOf(
                    AnimePerson(1, "Keiichiro Saito", null, "Director"),
                    AnimePerson(2, "Someone Else", null, "Episode Director (ep 3)"),
                    AnimePerson(3, "Tomohiro Suzuki", null, "Series Composition"),
                    AnimePerson(4, "Sound Person", null, "Sound Director"),
                ),
            ),
        )
        assertEquals(
            listOf(
                SpineFact("Studio", "Madhouse"),
                SpineFact("Director", "Keiichiro Saito"),
                SpineFact("Series composition", "Tomohiro Suzuki"),
            ),
            facts,
        )
    }

    @Test
    fun crewHidesRowsWithoutData() {
        assertTrue(spineCrewFacts(anime()).isEmpty())
        assertEquals(listOf("Studio"), spineCrewFacts(anime(studios = listOf("Madhouse"))).map { it.label })
    }

    @Test
    fun themesDropGenresAndDuplicates() {
        val labels = spineThemeLabels(
            anime(
                genres = listOf("Adventure", "Fantasy"),
                malThemes = listOf("Time Skip", "Shounen"),
                tags = listOf("time skip", "Elf", "Fantasy", "Travel"),
            ),
        )
        assertEquals(listOf("Time Skip", "Shounen", "Elf", "Travel"), labels)
    }
}
