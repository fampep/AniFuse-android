// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.anilist

import androidx.compose.runtime.Immutable

@Immutable
data class AnimeTrailer(
    val id: String,
    val site: String,
    val thumbnailUrl: String? = null,
) {
    fun watchUrl(): String? = when (site.lowercase()) {
        "youtube" -> "https://www.youtube.com/watch?v=$id"
        "dailymotion" -> "https://www.dailymotion.com/video/$id"
        else -> null
    }
}

@Immutable
data class AnimeExternalLink(
    val site: String,
    val url: String,
)

@Immutable
data class AnimeStreamingEpisode(
    val title: String,
    val thumbnailUrl: String? = null,
    val url: String? = null,
    val site: String? = null,
)

/** Resolved episode row for the Plex-style selector. */
@Immutable
data class AnimeEpisodeItem(
    val number: Int,
    val title: String,
    val thumbnailUrl: String? = null,
    val site: String? = null,
    /** "Recap" or "Filler" when a source actually says so. Never guessed. */
    val marker: String? = null,
)

@Immutable
data class ScoreBucket(val score: Int, val amount: Int)

@Immutable
data class MediaRank(
    val rank: Int,
    val type: String,
    val context: String,
    val season: String? = null,
    val year: Int? = null,
    val allTime: Boolean = false,
)

@Immutable
data class AnimeRelation(
    val id: Int,
    val title: String,
    val coverImageUrl: String?,
    val relationType: String,
    val format: String? = null,
    val episodes: Int? = null,
    val season: String? = null,
    val seasonYear: Int? = null,
) {
    /** AniList airing season label (e.g. "Fall 2024"). */
    fun seasonLabel(): String? {
        val s = season?.lowercase()?.replaceFirstChar { it.titlecase() }
        return when {
            s != null && seasonYear != null -> "$s $seasonYear"
            seasonYear != null -> seasonYear.toString()
            s != null -> s
            else -> null
        }
    }

    /**
     * Title-page series switcher label (AniList media, not TMDB seasons).
     * Prefer airing season + media title, e.g. "Fall 2023 · Jujutsu Kaisen 2nd Season".
     */
    fun seriesSwitcherLabel(): String {
        val whenLabel = seasonLabel()
        return if (whenLabel != null) "$whenLabel · $title" else title
    }
}

@Immutable
data class AnimePerson(
    val id: Int,
    val name: String,
    val imageUrl: String?,
    val role: String?,
    /** MAL Japanese voice actor, when Tenrai supplied one. */
    val voiceActor: String? = null,
    val voiceActorId: Int? = null,
    val voiceActorImageUrl: String? = null,
    /** MAL character id, when Tenrai matched this cast row. */
    val characterMalId: Int? = null,
)

@Immutable
data class NextAiring(
    val episode: Int,
    val airingAtEpochSec: Long,
)

/** The signed-in viewer's AniList list row for one show. Score is 0–100. */
@Immutable
data class AnimeListState(
    val status: String,
    val progress: Int,
    val score: Int,
)

@Immutable
data class AiringSlot(
    val anime: AnimeSummary,
    val episode: Int,
    val airingAtEpochSec: Long,
    /** Highest Sub episode hosted on the scrape site, when known. */
    val subEpisodes: Int? = null,
    /** Highest Dub episode hosted on the scrape site, when known. */
    val dubEpisodes: Int? = null,
)

@Immutable
data class AnimeSummary(
    val id: Int,
    val title: String,
    val coverImageUrl: String?,
    val bannerImageUrl: String? = null,
    val episodes: Int?,
    val format: String?,
    val averageScore: Int?,
    val description: String? = null,
    /** AniList romaji — often matches Anikoto page titles better than English. */
    val romajiTitle: String? = null,
    val nativeTitle: String? = null,
    val synonyms: List<String> = emptyList(),
    /** MyAnimeList id, kept with local watch history. */
    val malId: Int? = null,
    val status: String? = null,
    val season: String? = null,
    val seasonYear: Int? = null,
    /** AniList startDate.day, 1–31. */
    val startDay: Int? = null,
    /** AniList startDate.month, 1–12. */
    val startMonth: Int? = null,
    /** AniList startDate.year. Winter shows can premiere in the previous calendar year. */
    val startYear: Int? = null,
    val endDay: Int? = null,
    val endMonth: Int? = null,
    val endYear: Int? = null,
    val durationMinutes: Int? = null,
    val popularity: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val trailer: AnimeTrailer? = null,
    val externalLinks: List<AnimeExternalLink> = emptyList(),
    val relations: List<AnimeRelation> = emptyList(),
    val streamingEpisodes: List<AnimeStreamingEpisode> = emptyList(),
    val characters: List<AnimePerson> = emptyList(),
    val staff: List<AnimePerson> = emptyList(),
    val recommendations: List<AnimeSummary> = emptyList(),
    val nextAiring: NextAiring? = null,
    /** Upcoming AniList airingSchedule rows (not yet aired), soonest first. Detail payload only. */
    val upcomingAiring: List<NextAiring> = emptyList(),
    val favourites: Int? = null,
    val scoreDistribution: List<ScoreBucket> = emptyList(),
    val rankings: List<MediaRank> = emptyList(),
    val listState: AnimeListState? = null,
    val isFavourite: Boolean = false,
    /** True when this payload came from the richer Media(id) query. */
    val detailLoaded: Boolean = false,
    /** Alternate titles from MAL (display only, never used for stream matching). */
    val altTitles: List<String> = emptyList(),
    /** MAL themes and demographics that are not already AniList genres. */
    val malThemes: List<String> = emptyList(),
    val malScore: Double? = null,
    val malRank: Int? = null,
    /** MAL sequels/prequels, only filled when AniList has no relations of its own. */
    val malRelations: List<site.anikitty.app.data.tenrai.MalRelation> = emptyList(),
    /** True once Tenrai metadata has been folded in. */
    val tenraiMerged: Boolean = false,
) {
    /** Titles to try when mapping a watch page / search (romaji first — matches Anikoto). */
    fun searchTitles(): List<String> =
        (listOfNotNull(romajiTitle, title, nativeTitle) + synonyms)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()

    /**
     * Title hint for stream resolvers. Appends `mal:<id>` so Anikoto can reject
     * a same-named film or series (Ghost in the Shell vs 2.0 / The New Movie).
     */
    fun streamTitleHint(): String {
        val titles = searchTitles().joinToString(" || ")
        val mal = malId?.takeIf { it > 0 }?.let { "mal:$it" } ?: return titles
        return if (titles.isBlank()) mal else "$titles || $mal"
    }

    /** "April 2013" when AniList sent a start month, otherwise the season year. */
    fun airedLabel(): String? {
        val months = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December",
        )
        val month = startMonth?.takeIf { it in 1..12 }?.let { months[it - 1] }
        val year = startYear ?: seasonYear
        return when {
            month != null && year != null -> "$month $year"
            month != null -> month
            year != null -> year.toString()
            else -> null
        }
    }

    /** ISO-ish range for the About grid, e.g. "2002-10-03 – 2007-02-08". */
    fun airedRangeLabel(): String? {
        fun part(year: Int?, month: Int?, day: Int?): String? {
            val y = year ?: return null
            val m = month?.takeIf { it in 1..12 }
            val d = day?.takeIf { it in 1..31 }
            return when {
                m != null && d != null -> "%04d-%02d-%02d".format(y, m, d)
                m != null -> "%04d-%02d".format(y, m)
                else -> y.toString()
            }
        }
        val year = startYear ?: seasonYear ?: return part(endYear, endMonth, endDay)
        val start = part(year, startMonth, startDay) ?: return null
        val end = part(endYear, endMonth, endDay)
        return if (end != null && end != start) "$start – $end" else start
    }

    fun seasonLabel(): String? {
        val s = season?.lowercase()?.replaceFirstChar { it.titlecase() }
        return when {
            s != null && seasonYear != null -> "$s $seasonYear"
            seasonYear != null -> seasonYear.toString()
            s != null -> s
            else -> null
        }
    }

    fun statusLabel(): String? = when (status?.uppercase()) {
        "FINISHED" -> "Finished"
        "RELEASING" -> "Airing"
        "NOT_YET_RELEASED" -> "Upcoming"
        "CANCELLED" -> "Cancelled"
        "HIATUS" -> "Hiatus"
        else -> status?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.titlecase() }
    }

    /** MAL score when Tenrai filled it, else AniList; 0–100 for badges and plates. */
    val shownScore: Int?
        get() = malScore?.takeIf { it > 0.0 }?.let { kotlin.math.round(it * 10.0).toInt() }
            ?: averageScore?.takeIf { it > 0 }

    /** "8.6": MAL first, AniList as the fallback. */
    fun scoreLabel(): String? = shownScore?.let { String.format(java.util.Locale.US, "%.1f", it / 10f) }

    /**
     * Season switcher from AniList only: this media + direct PREQUEL/SEQUEL TV/ONA entries.
     * Side stories / alternatives / movies stay in [relations] — not mixed into seasons.
     */
    fun seasonEntries(): List<AnimeRelation> {
        val self = AnimeRelation(
            id = id,
            title = title,
            coverImageUrl = coverImageUrl,
            relationType = "Current",
            format = format,
            episodes = episodes,
            season = season,
            seasonYear = seasonYear,
        )
        val seasonFormats = setOf("TV", "TV_SHORT", "ONA")
        val chain = relations.filter { rel ->
            val fmt = rel.format?.uppercase()
            val kind = rel.relationType.uppercase().replace(' ', '_')
            (fmt == null || fmt in seasonFormats) && kind in setOf("PREQUEL", "SEQUEL")
        }
        return (listOf(self) + chain)
            .distinctBy { it.id }
            .sortedWith(
                compareBy<AnimeRelation> { it.seasonYear ?: Int.MAX_VALUE }
                    .thenBy { it.id },
            )
    }

    /** Related row excludes titles already shown as season chips. */
    fun relatedOutsideSeasons(): List<AnimeRelation> {
        val seasonIds = seasonEntries().map { it.id }.toSet()
        return relations.filterNot { it.id in seasonIds }
    }

    /**
     * Episodes AniList knows about.
     * Finished shows use [episodes]. Airing shows leave that null, so the count is
     * one less than [nextAiring] (the next episode has not aired yet).
     */
    fun releasedEpisodeCount(): Int {
        val listed = episodes?.takeIf { it > 0 } ?: 0
        val aired = nextAiring?.episode?.minus(1)?.takeIf { it > 0 } ?: 0
        return maxOf(listed, aired)
    }

    /** Episode list for this media. Titles and thumbs come from AniList streaming episodes when present. */
    fun episodeItems(fallbackCover: String? = coverImageUrl): List<AnimeEpisodeItem> {
        val byNumber = LinkedHashMap<Int, AnimeStreamingEpisode>()
        streamingEpisodes.forEachIndexed { index, ep ->
            val n = parseStreamingEpisodeNumber(ep.title) ?: (index + 1)
            byNumber.putIfAbsent(n, ep)
        }
        val maxFromStream = byNumber.keys.maxOrNull() ?: 0
        val max = maxOf(releasedEpisodeCount(), maxFromStream)
            .coerceAtLeast(1)
            .coerceAtMost(12_000)
        return (1..max).map { n ->
            val stream = byNumber[n]
            val rawTitle = stream?.title.orEmpty()
            val marker = when {
                rawTitle.contains("recap", ignoreCase = true) -> "Recap"
                rawTitle.contains("filler", ignoreCase = true) -> "Filler"
                else -> null
            }
            AnimeEpisodeItem(
                number = n,
                title = cleanStreamingEpisodeTitle(stream?.title) ?: "Episode $n",
                thumbnailUrl = stream?.thumbnailUrl ?: fallbackCover,
                site = stream?.site,
                marker = marker,
            )
        }
    }
}

internal fun parseStreamingEpisodeNumber(raw: String): Int? {
    val patterns = listOf(
        Regex("""(?i)episode\s*(\d+)"""),
        Regex("""(?i)\bep\.?\s*(\d+)"""),
        Regex("""(?i)^e(\d+)\b"""),
        Regex("""#\s*(\d+)"""),
    )
    for (p in patterns) {
        val m = p.find(raw) ?: continue
        return m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }
    return null
}

internal fun cleanStreamingEpisodeTitle(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return raw
        .replace(Regex("""(?i)^episode\s*\d+\s*[-–:|]\s*"""), "")
        .replace(Regex("""(?i)^ep\.?\s*\d+\s*[-–:|]\s*"""), "")
        .trim()
        .takeIf { it.isNotBlank() && !it.equals(raw, ignoreCase = true) }
        ?: raw.trim().takeIf { it.isNotBlank() }
}

data class AniListViewer(
    val id: Int,
    val name: String,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val about: String? = null,
    val animeCount: Int = 0,
    val episodesWatched: Int = 0,
    val minutesWatched: Int = 0,
    val meanScore: Double = 0.0,
    val watching: Int = 0,
    val completed: Int = 0,
    val planning: Int = 0,
    val paused: Int = 0,
    val dropped: Int = 0,
)

data class AniListMediaListEntry(
    val status: String,
    val progress: Int,
    val media: AnimeSummary,
    /** AniList list-entry id, used to remove the show from the list. */
    val id: Int = 0,
)
