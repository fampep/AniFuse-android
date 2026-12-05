// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import java.text.Normalizer
import java.time.LocalDate
import java.time.Period

/*
 * Pure helpers for the people pages: parsing the free-text "about" block,
 * matching a MAL person to a TMDB person, grouping staff work and counting
 * collaborators. Everything here is unit-tested; every gap returns empty so
 * the UI can hide it.
 */

internal data class PersonFact(val label: String, val value: String)

internal data class PersonAbout(
    val facts: List<PersonFact>,
    /** Free prose paragraphs, in order. */
    val prose: List<String>,
)

/** Social keys that become link-outs instead of facts. */
private val SOCIAL_KEYS = mapOf(
    "x" to "X",
    "twitter" to "X",
    "instagram" to "Instagram",
    "youtube" to "YouTube",
    "tiktok" to "TikTok",
    "blog" to "Blog",
    "official site" to "Website",
    "official website" to "Website",
    "website" to "Website",
)

private val FACT_LINE = Regex("""^([A-Za-z][A-Za-z .'/()-]{0,30}?)\s*:\s*(.+)$""")

/**
 * Splits MAL's about text into "Key: value" facts and prose. A line is a fact
 * when its key is short and its value is short; everything else is prose.
 * Source credits ("(Source: …)") are dropped.
 */
internal fun parsePersonAbout(about: String?): PersonAbout {
    if (about.isNullOrBlank()) return PersonAbout(emptyList(), emptyList())
    val facts = ArrayList<PersonFact>()
    val prose = ArrayList<String>()
    val paragraph = StringBuilder()
    fun flush() {
        val text = paragraph.toString().trim()
        if (text.isNotEmpty()) prose += text
        paragraph.setLength(0)
    }
    about.replace("\r", "").split('\n').forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty()) {
            flush()
            return@forEach
        }
        if (Regex("""^\(?\s*source\s*:""", RegexOption.IGNORE_CASE).containsMatchIn(line)) return@forEach
        if (Regex("""^\[(written|source)""", RegexOption.IGNORE_CASE).containsMatchIn(line)) return@forEach
        val match = FACT_LINE.matchEntire(line)
        val key = match?.groupValues?.get(1)?.trim()
        val value = match?.groupValues?.get(2)?.trim()
        if (key != null && value != null && value.length <= 90 && key.split(' ').size <= 4 &&
            !key.contains("http", true)
        ) {
            flush()
            if (facts.none { it.label.equals(key, true) }) facts += PersonFact(key, value)
        } else {
            if (paragraph.isNotEmpty()) paragraph.append(' ')
            paragraph.append(line)
        }
    }
    flush()
    return PersonAbout(facts, prose)
}

/** Facts worth showing in the Details grid: social keys go to Links instead. */
internal fun personDetailFacts(facts: List<PersonFact>, cap: Int = 8): List<PersonFact> =
    facts.filter { it.label.lowercase() !in SOCIAL_KEYS }
        .map { if (it.label.equals("Profile", true)) PersonFact("Agency", it.value) else it }
        .take(cap)

internal data class PersonLink(val label: String, val detail: String, val url: String)

/**
 * Social and agency link-outs only. Handles become profile URLs; anything
 * that is not https is dropped. Never a streaming link.
 */
internal fun personLinks(
    facts: List<PersonFact>,
    websiteUrl: String?,
    profileUrl: String?,
): List<PersonLink> {
    val out = ArrayList<PersonLink>()
    fun add(label: String, detail: String, url: String?) {
        val clean = url?.trim()?.replace("http://", "https://") ?: return
        if (!clean.startsWith("https://")) return
        if (out.any { it.url.trimEnd('/').equals(clean.trimEnd('/'), true) }) return
        out += PersonLink(label, detail, clean)
    }
    val agency = facts.firstOrNull { it.label.equals("Profile", true) || it.label.equals("Agency", true) }?.value
    websiteUrl?.let { add("Agency", agency ?: hostOf(it) ?: "Official site", it) }
    facts.forEach { fact ->
        val label = SOCIAL_KEYS[fact.label.lowercase()] ?: return@forEach
        val value = fact.value.trim()
        val firstUrl = Regex("""https?://\S+""").find(value)?.value
        val handle = value.removePrefix("@").trim()
        val url = when {
            firstUrl != null -> firstUrl
            handle.isEmpty() || !Regex("""^[A-Za-z0-9_.]{1,40}$""").matches(handle) -> null
            label == "X" -> "https://x.com/$handle"
            label == "Instagram" -> "https://www.instagram.com/$handle"
            label == "YouTube" -> "https://www.youtube.com/@$handle"
            label == "TikTok" -> "https://www.tiktok.com/@$handle"
            else -> null
        }
        val detail = if (firstUrl != null) hostOf(firstUrl) ?: label else "@$handle"
        add(label, detail, url)
    }
    profileUrl?.let { add("MyAnimeList", "Profile and full credits", it) }
    return out
}

private fun hostOf(url: String): String? =
    url.substringAfter("://").substringBefore('/').removePrefix("www.").takeIf { it.isNotBlank() }

/** Age in whole years from an ISO birthday ("1972-09-08T00:00:00+00:00"); null when unknown or odd. */
internal fun personAge(birthday: String?, today: LocalDate, deathday: String? = null): Int? {
    val born = isoDate(birthday) ?: return null
    if (born.year < 1880) return null
    val end = isoDate(deathday) ?: today
    if (end.isBefore(born)) return null
    return Period.between(born, end).years.takeIf { it in 1..120 }
}

internal fun isoDate(raw: String?): LocalDate? =
    raw?.trim()?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** "Seki, Tomokazu" -> "Tomokazu Seki"; other names stay as they are. */
internal fun personDisplayName(name: String): String {
    val parts = name.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    return if (parts.size == 2) "${parts[1]} ${parts[0]}" else name.trim()
}

/**
 * Order-free, accent-free name key with long vowels folded, so "Seki, Tomokazu",
 * "Tomokazu Seki" and "Seki Tomokazu" match, and "Kouichi" matches "Kōichi".
 */
internal fun personNameKey(name: String?): String {
    if (name.isNullOrBlank()) return ""
    val folded = Normalizer.normalize(personDisplayName(name), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
    val tokens = folded.split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotEmpty() }
        .map { it.replace("ou", "o").replace("uu", "u").replace("oo", "o").replace("aa", "a").replace("ii", "i") }
    return tokens.sorted().joinToString("")
}

private fun compactNative(name: String?): String =
    name.orEmpty().replace(Regex("[\\s\\u3000・·.]"), "")

/**
 * True only when two records are the same person: the names must match AND
 * either the birthdays agree or the native name appears in the other record's
 * aliases. A name-only match never merges.
 */
internal fun samePerson(
    malName: String,
    malBirthday: String?,
    malNative: String?,
    malAlternates: List<String>,
    tmdbName: String,
    tmdbBirthday: String?,
    tmdbAliases: List<String>,
): Boolean {
    val malKeys = (listOf(malName) + malAlternates).map(::personNameKey).filter { it.isNotEmpty() }.toSet()
    val tmdbKeys = (listOf(tmdbName) + tmdbAliases).map(::personNameKey).filter { it.isNotEmpty() }.toSet()
    val nameMatch = malKeys.any { it in tmdbKeys }
    val native = compactNative(malNative)
    val nativeMatch = native.length >= 2 && tmdbAliases.any { compactNative(it) == native }
    val a = isoDate(malBirthday)
    val b = isoDate(tmdbBirthday)
    val birthdayMatch = a != null && b != null && a == b
    return (nameMatch || nativeMatch) && (birthdayMatch || nativeMatch && nameMatch)
}

/** "Theme Song Performance (OP)" -> "Theme Song Performance"; "episode director" -> "Episode Director". */
internal fun normalizeStaffPosition(raw: String): String {
    val base = raw.replace(Regex("\\s*\\([^)]*\\)"), "").replace(Regex("\\s+"), " ").trim()
    if (base.isEmpty()) return ""
    return base.split(' ').joinToString(" ") { word ->
        if (word.length <= 3 && word.all { it.isUpperCase() }) word
        else word.lowercase().replaceFirstChar { it.uppercase() }
    }
}

internal data class StaffPositionCount(val position: String, val titles: Int)

/** Distinct titles per normalized position, most first; ties keep first-seen order. */
internal fun groupStaffPositions(roles: List<TenraiStaffRole>): List<StaffPositionCount> {
    val byPosition = LinkedHashMap<String, MutableSet<Int>>()
    roles.forEach { role ->
        val key = normalizeStaffPosition(role.position)
        if (key.isEmpty()) return@forEach
        byPosition.getOrPut(key) { LinkedHashSet() } += role.animeMalId
    }
    return byPosition.entries
        .map { StaffPositionCount(it.key, it.value.size) }
        .sortedByDescending { it.titles }
}

/** One title, all its positions. Order of first appearance is kept. */
internal data class StaffWork(
    val animeMalId: Int,
    val title: String,
    val imageUrl: String?,
    val positions: List<String>,
)

internal fun mergeStaffWorks(roles: List<TenraiStaffRole>): List<StaffWork> {
    val byId = LinkedHashMap<Int, StaffWork>()
    roles.forEach { role ->
        val pos = normalizeStaffPosition(role.position)
        val prev = byId[role.animeMalId]
        byId[role.animeMalId] = if (prev == null) {
            StaffWork(role.animeMalId, role.animeTitle, role.animeImageUrl, listOfNotNull(pos.takeIf { it.isNotEmpty() }))
        } else {
            prev.copy(positions = (prev.positions + pos).filter { it.isNotEmpty() }.distinct())
        }
    }
    return byId.values.toList()
}

/** Titles per year over the full span, gaps filled with 0. Empty when fewer than 2 dated titles. */
internal fun countByYear(ids: Collection<Int>, yearOf: (Int) -> Int?): List<Pair<Int, Int>> {
    val years = ids.distinct().mapNotNull { yearOf(it) }.filter { it in 1900..2100 }
    if (years.size < 2) return emptyList()
    val counts = years.groupingBy { it }.eachCount()
    return (years.min()..years.max()).map { it to (counts[it] ?: 0) }
}

/** Studios across titles, most frequent first. */
internal fun notableStudios(ids: Collection<Int>, studiosOf: (Int) -> List<String>, cap: Int = 6): List<Pair<String, Int>> {
    val counts = LinkedHashMap<String, Int>()
    ids.distinct().forEach { id ->
        studiosOf(id).map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach {
            counts[it] = (counts[it] ?: 0) + 1
        }
    }
    return counts.entries.sortedByDescending { it.value }.take(cap).map { it.key to it.value }
}

internal enum class RoleSort { Newest, Oldest, Title, Popular }

internal data class RoleFilter(
    /** null = all, else "Main" or "Supporting". */
    val role: String? = null,
    val fromYear: Int? = null,
    val toYear: Int? = null,
    /** AniList formats to keep (TV, MOVIE, OVA…); empty keeps all. */
    val formats: Set<String> = emptySet(),
    val libraryOnly: Boolean = false,
    val hideFinished: Boolean = false,
    val sort: RoleSort = RoleSort.Newest,
) {
    val active: Int
        get() = listOf(role != null, fromYear != null || toYear != null, formats.isNotEmpty(), libraryOnly, hideFinished)
            .count { it }
}

/** Facts about one title used to filter and sort roles. */
internal data class RoleTitleFacts(
    val year: Int? = null,
    val format: String? = null,
    val popularity: Int? = null,
    val inLibrary: Boolean = false,
    val finished: Boolean = false,
)

/** Filters and sorts voice roles. Unknown facts never hide a role unless that filter is on. */
internal fun filterVoiceRoles(
    roles: List<TenraiVoiceRole>,
    filter: RoleFilter,
    factsOf: (Int) -> RoleTitleFacts,
): List<TenraiVoiceRole> {
    val kept = roles.filter { role ->
        val f = factsOf(role.animeMalId)
        (filter.role == null || role.role.equals(filter.role, true)) &&
            (filter.fromYear == null || (f.year != null && f.year >= filter.fromYear)) &&
            (filter.toYear == null || (f.year != null && f.year <= filter.toYear)) &&
            (filter.formats.isEmpty() || (f.format != null && f.format in filter.formats)) &&
            (!filter.libraryOnly || f.inLibrary) &&
            (!filter.hideFinished || !f.finished)
    }
    return when (filter.sort) {
        RoleSort.Newest -> kept.sortedWith(compareByDescending<TenraiVoiceRole> { factsOf(it.animeMalId).year ?: Int.MIN_VALUE }.thenBy { it.animeTitle.lowercase() })
        RoleSort.Oldest -> kept.sortedWith(compareBy<TenraiVoiceRole> { factsOf(it.animeMalId).year ?: Int.MAX_VALUE }.thenBy { it.animeTitle.lowercase() })
        RoleSort.Title -> kept.sortedBy { it.animeTitle.lowercase() }
        RoleSort.Popular -> kept.sortedWith(compareByDescending<TenraiVoiceRole> { factsOf(it.animeMalId).popularity ?: -1 }.thenBy { it.animeTitle.lowercase() })
    }
}

/** Notable roles: main roles first, then by title popularity; one per title. */
internal fun notableRoles(
    roles: List<TenraiVoiceRole>,
    popularityOf: (Int) -> Int?,
    cap: Int = 10,
): List<TenraiVoiceRole> =
    roles.sortedWith(
        compareByDescending<TenraiVoiceRole> { it.role.equals("Main", true) }
            .thenByDescending { popularityOf(it.animeMalId) ?: -1 },
    ).distinctBy { it.animeMalId }.take(cap)

/** Titles to scan for "Worked together": main roles on the most popular titles, capped. */
internal fun collaboratorScanTitles(
    roles: List<TenraiVoiceRole>,
    popularityOf: (Int) -> Int?,
    cap: Int = 8,
): List<Int> = notableRoles(roles, popularityOf, cap).map { it.animeMalId }

internal data class Collaborator(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val sharedTitles: Int,
)

/**
 * Other voice actors who share titles with [selfMalId], counting each title
 * once. Only the person's own dub language is counted when known.
 */
internal fun topCollaborators(
    selfMalId: Int,
    casts: List<List<TenraiCharacter>>,
    language: String? = null,
    cap: Int = 10,
): List<Collaborator> {
    val counts = LinkedHashMap<Int, Int>()
    val actors = HashMap<Int, TenraiVoiceActor>()
    casts.forEach { cast ->
        val seen = HashSet<Int>()
        cast.forEach { character ->
            character.voices.forEach { dub ->
                val actor = dub.actor
                if (actor.malId <= 0 || actor.malId == selfMalId) return@forEach
                if (language != null && !dub.language.equals(language, true)) return@forEach
                if (seen.add(actor.malId)) {
                    counts[actor.malId] = (counts[actor.malId] ?: 0) + 1
                    actors.putIfAbsent(actor.malId, actor)
                }
            }
        }
    }
    return counts.entries
        .filter { it.value >= 2 }
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { actors[it.key]?.name.orEmpty() })
        .take(cap)
        .mapNotNull { (id, n) -> actors[id]?.let { Collaborator(id, it.name, it.imageUrl, n) } }
}

/** The dub language this person works in, read from cast lists; null when not credited. */
internal fun personDubLanguage(selfMalId: Int, casts: List<List<TenraiCharacter>>): String? {
    val counts = HashMap<String, Int>()
    casts.flatten().forEach { character ->
        character.voices.filter { it.actor.malId == selfMalId }.forEach {
            counts[it.language] = (counts[it.language] ?: 0) + 1
        }
    }
    return counts.maxByOrNull { it.value }?.key
}

/** One local watch row, mapped from the history table so this stays Android-free. */
internal data class PersonHistoryRow(
    val malId: Int,
    val episodesWatched: Int,
    val episodeMs: Long,
    val listStatus: String?,
)

internal data class PersonHistorySummary(
    val titlesInLibrary: Int,
    val titlesWatched: Int,
    val episodes: Int,
    val watchMs: Long,
    val completed: Int,
)

/** What the user has watched of this person's work. Null when nothing overlaps. */
internal fun summarizePersonHistory(workMalIds: Set<Int>, rows: List<PersonHistoryRow>): PersonHistorySummary? {
    val mine = rows.filter { it.malId > 0 && it.malId in workMalIds }.distinctBy { it.malId }
    if (mine.isEmpty()) return null
    val watched = mine.filter { it.episodesWatched > 0 || it.listStatus == "COMPLETED" }
    return PersonHistorySummary(
        titlesInLibrary = mine.size,
        titlesWatched = watched.size,
        episodes = mine.sumOf { it.episodesWatched.coerceAtLeast(0) },
        watchMs = mine.sumOf { it.episodesWatched.coerceAtLeast(0) * it.episodeMs.coerceAtLeast(0) },
        completed = mine.count { it.listStatus == "COMPLETED" },
    )
}

/** Library label for a status: "Watching", "Completed"… null when not in the library. */
internal fun libraryStatusLabel(status: String?, episodesWatched: Int = 0): String? = when (status) {
    "CURRENT" -> "Watching"
    "REPEATING" -> "Rewatching"
    "COMPLETED" -> "Completed"
    "PLANNING" -> "Planned"
    "PAUSED" -> "Paused"
    "DROPPED" -> "Dropped"
    null -> if (episodesWatched > 0) "Watched" else null
    else -> null
}
