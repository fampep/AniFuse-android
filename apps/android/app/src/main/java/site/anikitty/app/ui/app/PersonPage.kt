// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.tenrai.Collaborator
import site.anikitty.app.data.tenrai.PersonFact
import site.anikitty.app.data.tenrai.PersonHistoryRow
import site.anikitty.app.data.tenrai.RoleFilter
import site.anikitty.app.data.tenrai.RoleSort
import site.anikitty.app.data.tenrai.RoleTitleFacts
import site.anikitty.app.data.tenrai.StaffWork
import site.anikitty.app.data.tenrai.TenraiAnime
import site.anikitty.app.data.tenrai.TenraiBatch
import site.anikitty.app.data.tenrai.TenraiCharacter
import site.anikitty.app.data.tenrai.TenraiCharacters
import site.anikitty.app.data.tenrai.TenraiPeople
import site.anikitty.app.data.tenrai.TenraiPersonFull
import site.anikitty.app.data.tenrai.TenraiPersonSummary
import site.anikitty.app.data.tenrai.TenraiVoiceRole
import site.anikitty.app.data.tenrai.collaboratorScanTitles
import site.anikitty.app.data.tenrai.countByYear
import site.anikitty.app.data.tenrai.filterVoiceRoles
import site.anikitty.app.data.tenrai.groupStaffPositions
import site.anikitty.app.data.tenrai.libraryStatusLabel
import site.anikitty.app.data.tenrai.mergeStaffWorks
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.tenrai.notableRoles
import site.anikitty.app.data.tenrai.notableStudios
import site.anikitty.app.data.tenrai.parsePersonAbout
import site.anikitty.app.data.tenrai.personAge
import site.anikitty.app.data.tenrai.personDetailFacts
import site.anikitty.app.data.tenrai.personDisplayName
import site.anikitty.app.data.tenrai.personDubLanguage
import site.anikitty.app.data.tenrai.personLinks
import site.anikitty.app.data.tenrai.summarizePersonHistory
import site.anikitty.app.data.tenrai.topCollaborators
import site.anikitty.app.data.tmdb.TmdbCatalog
import site.anikitty.app.data.tmdb.TmdbPersonFull
import site.anikitty.app.ui.components.EpisodeSearchField
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittyMenu
import site.anikitty.app.ui.components.KittyMenuEntry
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.components.KittySwitch
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import java.time.LocalDate

private const val TAB_OVERVIEW = "overview"
private const val TAB_ROLES = "roles"
private const val TAB_STAFF = "staff"
private const val TAB_PICTURES = "pictures"

/** Cap on the title batches a staff page loads for missing years and studios. */
private const val STAFF_BATCH_CAP = 4

/**
 * Person page for a MAL person: voice actor, director or other staff. Facts
 * come from public Tenrai data, years/formats from AniList, the photo and
 * biography from a matched TMDB person when the match is certain, and the
 * library and history parts from the phone. Every section hides when empty.
 */
@Composable
internal fun PersonPage(
    malId: Int,
    aniList: AniListClient,
    historyDao: WatchHistoryDao,
    onBack: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onOpenMalTitle: (Int) -> Unit,
    onOpenPerson: (Int) -> Unit = {},
    onOpenCharacter: (Int) -> Unit = {},
    onOpenTmdbPerson: (Int) -> Unit = {},
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val openUrl = rememberPeopleUrlOpener()
    var person by remember(malId) { mutableStateOf<TenraiPersonFull?>(null) }
    var loading by remember(malId) { mutableStateOf(true) }
    var animeByMal by remember(malId) { mutableStateOf<Map<Int, AnimeSummary>>(emptyMap()) }
    var animeLoaded by remember(malId) { mutableStateOf(false) }
    var batch by remember(malId) { mutableStateOf<Map<Int, TenraiAnime>>(emptyMap()) }
    var history by remember(malId) { mutableStateOf<Map<Int, WatchHistoryEntity>>(emptyMap()) }
    var tmdb by remember(malId) { mutableStateOf<TmdbPersonFull?>(null) }
    var pictures by remember(malId) { mutableStateOf<List<String>>(emptyList()) }
    var casts by remember(malId) { mutableStateOf<List<List<TenraiCharacter>>?>(null) }
    var tab by rememberSaveable(malId) { mutableStateOf(TAB_OVERVIEW) }
    var layout by rememberSaveable(malId) { mutableStateOf(RoleLayout.Rows) }
    var filter by remember(malId) { mutableStateOf(RoleFilter()) }
    var filterSheet by remember(malId) { mutableStateOf(false) }
    var staffYear by remember(malId) { mutableStateOf<Int?>(null) }
    var photo by remember(malId) { mutableStateOf<String?>(null) }
    var retry by remember(malId) { mutableStateOf(0) }

    LaunchedEffect(malId, retry) {
        loading = true
        val loaded = runCatchingCancellable { TenraiPeople.full(malId) }.getOrNull()
        person = loaded
        loading = false
        if (loaded == null) return@LaunchedEffect
        if (loaded.roles.isEmpty() && loaded.staffRoles.isNotEmpty()) tab = TAB_STAFF
        history = runCatchingCancellable {
            withContext(Dispatchers.IO) { historyDao.getAll() }
        }.getOrDefault(emptyList()).filter { (it.malId ?: 0) > 0 }.associateBy { it.malId ?: 0 }
        val anime = runCatchingCancellable {
            aniList.mediaByMalIds(loaded.roles.map { it.animeMalId } + loaded.staffRoles.map { it.animeMalId })
        }.getOrDefault(emptyList())
        animeByMal = anime.associateBy { it.malId ?: 0 }
        animeLoaded = true
    }
    // Certain MAL <-> TMDB match only (name + birthday or native name); cached a week.
    LaunchedEffect(person?.malId) {
        val p = person ?: return@LaunchedEffect
        tmdb = runCatchingCancellable {
            withContext(Dispatchers.IO) {
                TmdbCatalog.shared(context).matchMalPerson(p.malId, p.name, p.birthday, p.nativeName, p.alternateNames)
            }
        }.getOrNull()
    }
    LaunchedEffect(person?.malId) {
        if (person == null) return@LaunchedEffect
        pictures = runCatchingCancellable { TenraiPeople.pictures(malId) }.getOrDefault(emptyList())
    }
    // Worked together: capped scan of the most popular main-role titles, only once the
    // page is open on Overview and popularity is known.
    LaunchedEffect(person?.malId, animeLoaded, tab) {
        val p = person ?: return@LaunchedEffect
        if (!animeLoaded || tab != TAB_OVERVIEW || casts != null || p.roles.isEmpty()) return@LaunchedEffect
        delay(400)
        val ids = collaboratorScanTitles(p.roles, { animeByMal[it]?.popularity })
        val out = ArrayList<List<TenraiCharacter>>()
        for (id in ids) {
            out += runCatchingCancellable { TenraiCharacters.load(id) }.getOrDefault(emptyList())
        }
        casts = out
    }
    // Staff works AniList could not date: a few public batches, lazily, for years and studios.
    LaunchedEffect(person?.malId, animeLoaded, tab) {
        val p = person ?: return@LaunchedEffect
        if (!animeLoaded || tab != TAB_STAFF || p.staffRoles.isEmpty() || batch.isNotEmpty()) return@LaunchedEffect
        val missing = p.staffRoles.map { it.animeMalId }.distinct().filter { id ->
            val a = animeByMal[id]
            a == null || (a.seasonYear ?: a.startYear) == null || a.studios.isEmpty()
        }
        val found = HashMap<Int, TenraiAnime>()
        for (chunk in missing.chunked(TenraiBatch.MAX_IDS).take(STAFF_BATCH_CAP)) {
            found += runCatchingCancellable { TenraiBatch.load(chunk) }.getOrDefault(emptyMap())
        }
        batch = found
    }

    fun openTitle(id: Int) {
        val anime = animeByMal[id]
        if (anime != null) onOpenAnime(anime) else onOpenMalTitle(id)
    }
    fun yearOf(id: Int): Int? = animeByMal[id]?.let { it.seasonYear ?: it.startYear } ?: batch[id]?.year
    fun formatOf(id: Int): String? = animeByMal[id]?.format
    fun studiosOf(id: Int): List<String> = animeByMal[id]?.studios?.takeIf { it.isNotEmpty() } ?: batch[id]?.studios.orEmpty()
    fun scoreOf(id: Int): String? = animeByMal[id]?.averageScore?.takeIf { it > 0 }?.let { "★ %.1f".format(java.util.Locale.US, it / 10.0) }
        ?: batch[id]?.score?.let { "★ %.2f".format(java.util.Locale.US, it) }
    fun libraryOf(id: Int): Pair<String, String?>? {
        val row = history[id] ?: return null
        val label = libraryStatusLabel(row.listStatus, row.episode) ?: return null
        val total = row.totalEpisodes ?: animeByMal[id]?.episodes
        val progress = if (row.episode > 0) "EP ${row.episode}${total?.let { "/$it" } ?: ""}" else null
        return label to progress
    }
    fun factsOf(id: Int): RoleTitleFacts = RoleTitleFacts(
        year = yearOf(id),
        format = formatOf(id),
        popularity = animeByMal[id]?.popularity,
        inLibrary = libraryOf(id) != null,
        finished = history[id]?.listStatus == "COMPLETED",
    )

    Box(Modifier.fillMaxSize().background(palette.page)) {
        val current = person
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = KittySpace.xl),
        ) {
            item(key = "bar") {
                PeopleTopBar(
                    title = if (tab == TAB_OVERVIEW || current == null) "" else personDisplayName(current.name),
                    subtitle = when (tab) {
                        TAB_ROLES -> "Voice roles"
                        TAB_STAFF -> "Staff work"
                        TAB_PICTURES -> "Pictures"
                        else -> null
                    },
                    avatarUrl = if (tab == TAB_OVERVIEW) null else tmdb?.photoUrl ?: current?.imageUrl,
                    onBack = onBack,
                )
            }
            if (current == null) {
                item(key = "state") {
                    PeoplePageState(loading = loading, what = "person", onRetry = { retry++ })
                }
                return@LazyColumn
            }
            val about = parsePersonAbout(current.about)
            val staffGroups = groupStaffPositions(current.staffRoles)
            val language = casts?.let { personDubLanguage(current.malId, it) }
            val voiceTitles = current.roles.map { it.animeMalId }.distinct()
            val staffTitles = current.staffRoles.map { it.animeMalId }.distinct()
            val allYears = (voiceTitles + staffTitles).mapNotNull { yearOf(it) }
            val age = personAge(current.birthday, LocalDate.now(), tmdb?.deathday)
            val tabs = buildList {
                add(TAB_OVERVIEW to "Overview")
                if (current.roles.isNotEmpty()) add(TAB_ROLES to "Roles ${current.roles.size}")
                if (current.staffRoles.isNotEmpty()) add(TAB_STAFF to "Staff ${staffTitles.size}")
                val pics = (pictures + tmdb?.photos.orEmpty()).distinct().size
                if (pics > 0) add(TAB_PICTURES to "Pictures $pics")
            }
            if (tab == TAB_OVERVIEW) {
                item(key = "hero") {
                    val tags = buildList {
                        if (current.roles.isNotEmpty()) add(PeopleTag("Voice actor", Icons.Outlined.Mic))
                        else staffGroups.firstOrNull()?.let { add(PeopleTag(it.position, Icons.Outlined.Movie)) }
                        language?.let { add(PeopleTag(it, Icons.Outlined.Translate)) }
                        if (current.roles.isNotEmpty()) {
                            staffGroups.firstOrNull()?.let { g ->
                                val singer = g.position.contains("Theme Song", true) || g.position.contains("Insert Song", true)
                                add(PeopleTag(if (singer) "Singer" else g.position, if (singer) Icons.Outlined.MusicNote else Icons.Outlined.Movie))
                            }
                        }
                    }
                    PeopleHero(
                        photoUrl = tmdb?.photoUrl ?: current.imageUrl,
                        name = personDisplayName(current.name),
                        nativeName = current.nativeName,
                        secondaryName = current.name.takeIf { it.contains(',') },
                        tags = tags,
                    )
                }
                item(key = "actions") {
                    val agency = current.websiteUrl
                    PeopleActions(
                        primary = when {
                            current.roles.isNotEmpty() -> "${current.roles.size} roles"
                            current.staffRoles.isNotEmpty() -> "${staffTitles.size} works"
                            else -> null
                        },
                        primaryIcon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        onPrimary = { tab = if (current.roles.isNotEmpty()) TAB_ROLES else TAB_STAFF },
                        secondary = agency?.let { "Agency site" },
                        onSecondary = agency?.let { url -> { openUrl(url) } },
                    )
                }
                item(key = "stats") {
                    val stats = buildList {
                        if (current.roles.isNotEmpty()) {
                            add(SpineFact("Voice roles", current.roles.size.toString()))
                            add(SpineFact("Main", current.roles.count { it.role.equals("Main", true) }.toString()))
                            add(SpineFact("Titles", voiceTitles.size.toString()))
                        } else if (current.staffRoles.isNotEmpty()) {
                            add(SpineFact("Works", staffTitles.size.toString()))
                            add(SpineFact("Positions", staffGroups.size.toString()))
                            if (allYears.size >= 2) add(SpineFact("Active", "${allYears.min()}–${allYears.max()}"))
                        }
                        current.favorites?.let { add(SpineFact("Favourites", peopleCount(it))) }
                        age?.let { add(SpineFact("Age", it.toString())) }
                    }
                    PeopleStatStrip(stats)
                }
            }
            item(key = "tabs") { PeopleTabs(tabs, tab) { tab = it } }
            when (tab) {
                TAB_ROLES -> rolesTab(
                    roles = current.roles,
                    filter = filter,
                    layout = layout,
                    factsOf = ::factsOf,
                    onFilter = { filter = it },
                    onLayout = { layout = it },
                    onOpenSheet = { filterSheet = true },
                    titleOf = { animeByMal[it]?.title },
                    posterOf = { animeByMal[it]?.coverImageUrl },
                    scoreOf = ::scoreOf,
                    libraryOf = ::libraryOf,
                    onOpenTitle = ::openTitle,
                    onOpenCharacter = onOpenCharacter,
                )
                TAB_STAFF -> staffTab(
                    works = mergeStaffWorks(current.staffRoles),
                    positions = staffGroups.take(6).map { it.position to it.titles },
                    studios = notableStudios(staffTitles, ::studiosOf),
                    years = countByYear(staffTitles, ::yearOf),
                    selectedYear = staffYear,
                    onSelectYear = { staffYear = it },
                    layout = layout,
                    onLayout = { layout = it },
                    yearOf = ::yearOf,
                    formatOf = ::formatOf,
                    studiosOf = ::studiosOf,
                    scoreOf = ::scoreOf,
                    titleOf = { animeByMal[it]?.title },
                    posterOf = { animeByMal[it]?.coverImageUrl },
                    libraryOf = ::libraryOf,
                    onOpenTitle = ::openTitle,
                )
                TAB_PICTURES -> {
                    val all = (tmdb?.photos.orEmpty() + pictures).distinct()
                    items(all.chunked(3), key = { "pics-" + it.first() }) { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = KittySpace.md, vertical = KittySpace.xs),
                            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                        ) {
                            row.forEach { url ->
                                KittyImage(
                                    url = url,
                                    contentDescription = "Photo",
                                    widthPx = 360,
                                    heightPx = 480,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.75f)
                                        .clip(RoundedCornerShape(KittyRadius.xs))
                                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs))
                                        .spacePress { photo = url },
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                else -> overviewTab(
                    person = current,
                    detailFacts = buildList {
                        peopleDate(current.birthday)?.let { add(PersonFact("Born", it)) }
                        peopleDate(tmdb?.deathday)?.let { add(PersonFact("Died", it)) }
                        val parsed = personDetailFacts(about.facts)
                        addAll(parsed)
                        if (parsed.none { it.label.equals("Hometown", true) || it.label.contains("birth", true) }) {
                            tmdb?.placeOfBirth?.let { add(PersonFact("Birthplace", it)) }
                        }
                        if (allYears.isNotEmpty()) add(PersonFact("Active since", allYears.min().toString()))
                        language?.let { add(PersonFact("Language", it)) }
                    }.distinctBy { it.label.lowercase() }.take(10),
                    bio = tmdb?.biography ?: about.prose.joinToString("\n\n").takeIf { it.isNotBlank() },
                    notable = notableRoles(current.roles, { animeByMal[it]?.popularity }),
                    titleOf = { animeByMal[it]?.title },
                    posterOf = { animeByMal[it]?.coverImageUrl },
                    yearOf = ::yearOf,
                    historyRows = history.values.map {
                        PersonHistoryRow(
                            malId = it.malId ?: 0,
                            episodesWatched = it.episode,
                            episodeMs = if (it.durationMs > 0) it.durationMs else (it.durationMinutes ?: 0) * 60_000L,
                            listStatus = it.listStatus,
                        )
                    },
                    workIds = (voiceTitles + staffTitles).toSet(),
                    historyCovers = (voiceTitles + staffTitles).distinct().mapNotNull { id ->
                        history[id]?.let { h -> Triple(id, h.coverImageUrl ?: animeByMal[id]?.coverImageUrl, libraryOf(id)?.first) }
                    }.take(12),
                    collaborators = casts?.let { topCollaborators(current.malId, it, language) }.orEmpty(),
                    pictures = (tmdb?.photos.orEmpty() + pictures).distinct().take(12),
                    staffPreview = if (current.roles.isNotEmpty()) mergeStaffWorks(current.staffRoles).take(4) else emptyList(),
                    staffCount = staffTitles.size,
                    links = personLinks(about.facts, current.websiteUrl, current.profileUrl)
                        .map { PeopleLinkRow(it.label, it.detail, it.url) },
                    tmdb = tmdb,
                    onOpenTitle = ::openTitle,
                    onOpenCharacter = onOpenCharacter,
                    onOpenPerson = onOpenPerson,
                    onOpenTmdb = onOpenTmdbPerson,
                    onOpenUrl = openUrl,
                    onPhoto = { photo = it },
                    onAllRoles = { tab = TAB_ROLES },
                    onAllStaff = { tab = TAB_STAFF },
                    onAllPictures = { tab = TAB_PICTURES },
                )
            }
            item(key = "nav-space") { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
        }
    }
    val sheetPerson = person
    if (filterSheet && sheetPerson != null) {
        RoleFilterSheet(
            roles = sheetPerson.roles,
            filter = filter,
            factsOf = ::factsOf,
            onChange = { filter = it },
            onDismiss = { filterSheet = false },
        )
    }
    photo?.let { url ->
        KittyBottomSheet(title = "Photo", onDismiss = { photo = null }) {
            KittyImage(
                url = url,
                contentDescription = "Photo",
                widthPx = 900,
                heightPx = 1200,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
            )
            Spacer(Modifier.height(KittySpace.lg))
        }
    }
}

/** Opens a link-out in the browser; failures are silent. */
@Composable
internal fun rememberPeopleUrlOpener(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { url: String ->
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            Unit
        }
    }
}

private fun LazyListScope.overviewTab(
    person: TenraiPersonFull,
    detailFacts: List<PersonFact>,
    bio: String?,
    notable: List<TenraiVoiceRole>,
    titleOf: (Int) -> String?,
    posterOf: (Int) -> String?,
    yearOf: (Int) -> Int?,
    historyRows: List<PersonHistoryRow>,
    workIds: Set<Int>,
    historyCovers: List<Triple<Int, String?, String?>>,
    collaborators: List<Collaborator>,
    pictures: List<String>,
    staffPreview: List<StaffWork>,
    staffCount: Int,
    links: List<PeopleLinkRow>,
    tmdb: TmdbPersonFull?,
    onOpenTitle: (Int) -> Unit,
    onOpenCharacter: (Int) -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenTmdb: (Int) -> Unit,
    onOpenUrl: (String) -> Unit,
    onPhoto: (String) -> Unit,
    onAllRoles: () -> Unit,
    onAllStaff: () -> Unit,
    onAllPictures: () -> Unit,
) {
    if (detailFacts.isNotEmpty()) {
        item(key = "details") {
            Column {
                InfoSectionHead("Details")
                PeopleFactGrid(detailFacts)
            }
        }
    }
    if (person.alternateNames.isNotEmpty()) {
        item(key = "aka") {
            Column {
                InfoSectionHead("Also known as")
                PeoplePillFlow(person.alternateNames.take(8))
            }
        }
    }
    if (!bio.isNullOrBlank()) {
        item(key = "about") {
            Column {
                InfoSectionHead("About")
                PeopleProse(bio)
            }
        }
    }
    if (notable.isNotEmpty()) {
        item(key = "notable") {
            Column {
                InfoSectionHead("Notable roles", "All ${person.roles.size}", onAllRoles)
                PeoplePosterLane(
                    notable.map { role ->
                        PeoplePosterItem(
                            key = "n-${role.animeMalId}-${role.characterMalId}",
                            title = role.characterName.ifBlank { titleOf(role.animeMalId) ?: role.animeTitle }.let(::personDisplayName),
                            caption = listOfNotNull(titleOf(role.animeMalId) ?: role.animeTitle, yearOf(role.animeMalId)?.toString()).joinToString(" · "),
                            posterUrl = posterOf(role.animeMalId) ?: role.animeImageUrl,
                            badgeUrl = role.characterImageUrl,
                            flag = role.role,
                            onClick = { onOpenTitle(role.animeMalId) },
                        )
                    },
                )
            }
        }
    }
    val summary = summarizePersonHistory(workIds, historyRows)
    if (summary != null) {
        item(key = "history") {
            val palette = LocalKittyPalette.current
            Column {
                InfoSectionHead("Your history")
                PeopleStatStrip(
                    buildList {
                        add(SpineFact("In library", summary.titlesInLibrary.toString()))
                        add(SpineFact("Watched", summary.titlesWatched.toString()))
                        if (summary.episodes > 0) add(SpineFact("Episodes", summary.episodes.toString()))
                        peopleWatchTime(summary.watchMs)?.let { add(SpineFact("Watch time", it)) }
                    },
                )
                if (historyCovers.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
                        horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                    ) {
                        historyCovers.forEach { (id, cover, label) ->
                            Column(Modifier.width(72.dp).spacePress { onOpenTitle(id) }) {
                                KittyImage(
                                    url = cover,
                                    contentDescription = titleOf(id),
                                    widthPx = 216,
                                    heightPx = 300,
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(100.dp)
                                        .clip(RoundedCornerShape(KittyRadius.xs))
                                        .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
                                )
                                if (label != null) {
                                    Text(label, style = KittyType.label, color = palette.muted, maxLines = 1, modifier = Modifier.padding(top = KittySpace.xs))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (collaborators.isNotEmpty()) {
        item(key = "collab") {
            Column {
                InfoSectionHead("Worked together")
                PeopleFaceLane(
                    collaborators.map { PeopleFace(it.malId, personDisplayName(it.name), it.imageUrl, "${it.sharedTitles} titles") },
                    onOpenPerson,
                )
            }
        }
    }
    if (pictures.isNotEmpty()) {
        item(key = "pictures") {
            Column {
                InfoSectionHead("Pictures", "All", onAllPictures)
                PeoplePhotoStrip(pictures, onPhoto)
            }
        }
    }
    if (staffPreview.isNotEmpty()) {
        item(key = "also-staff") {
            val palette = LocalKittyPalette.current
            Column {
                InfoSectionHead("Also staff on", if (staffCount > staffPreview.size) "All $staffCount" else null, onAllStaff)
                Column(Modifier.fillMaxWidth().padding(horizontal = KittySpace.md).peopleCard()) {
                    staffPreview.forEachIndexed { index, work ->
                        if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .spacePress { onOpenTitle(work.animeMalId) }
                                .padding(KittySpace.smd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(titleOf(work.animeMalId) ?: work.title, style = KittyType.cardTitle, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(work.positions.joinToString(" · "), style = KittyType.meta, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            yearOf(work.animeMalId)?.let { Text(it.toString(), style = KittyType.meta, color = palette.muted) }
                        }
                    }
                }
            }
        }
    }
    if (tmdb != null) {
        item(key = "tmdb-match") {
            Column {
                InfoSectionHead("Also on TMDB")
                PeopleMatchCard(
                    imageUrl = tmdb.photoUrl,
                    title = tmdb.name,
                    subtitle = listOfNotNull(tmdb.department, "${tmdb.credits.size} credits").joinToString(" · "),
                    action = "Open",
                    icon = Icons.Outlined.Person,
                    onClick = { onOpenTmdb(tmdb.id) },
                )
            }
        }
    }
    if (links.isNotEmpty()) {
        item(key = "links") {
            Column {
                InfoSectionHead("Links")
                PeopleLinks(links, onOpenUrl)
            }
        }
    }
}

private fun roleDecadeLabel(start: Int): String = "${start}s"

private fun LazyListScope.rolesTab(
    roles: List<TenraiVoiceRole>,
    filter: RoleFilter,
    layout: RoleLayout,
    factsOf: (Int) -> RoleTitleFacts,
    onFilter: (RoleFilter) -> Unit,
    onLayout: (RoleLayout) -> Unit,
    onOpenSheet: () -> Unit,
    titleOf: (Int) -> String?,
    posterOf: (Int) -> String?,
    scoreOf: (Int) -> String?,
    libraryOf: (Int) -> Pair<String, String?>?,
    onOpenTitle: (Int) -> Unit,
    onOpenCharacter: (Int) -> Unit,
) {
    val shown = filterVoiceRoles(roles, filter, factsOf)
    item(key = "roles-controls") {
        var sortOpen by remember { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = KittySpace.md, vertical = KittySpace.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoleLayoutSwitch(layout, onLayout)
            Spacer(Modifier.weight(1f))
            Box {
                PeoplePill(filter.sort.name, Icons.AutoMirrored.Outlined.Sort, onClick = { sortOpen = true })
                KittyMenu(
                    expanded = sortOpen,
                    onDismiss = { sortOpen = false },
                    entries = RoleSort.entries.map { sort -> KittyMenuEntry(sort.name) { onFilter(filter.copy(sort = sort)) } },
                )
            }
        }
    }
    item(key = "roles-chips") {
        val decades = roles.mapNotNull { factsOf(it.animeMalId).year }.map { it / 10 * 10 }.distinct().sortedDescending().take(3)
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            SpaceChip(
                label = "Filters" + if (filter.active > 0) " ${filter.active}" else "",
                selected = filter.active > 0,
                icon = Icons.Outlined.Tune,
                onClick = onOpenSheet,
            )
            listOf("Main", "Supporting").forEach { role ->
                val on = filter.role == role
                SpaceChip(
                    label = role,
                    selected = on,
                    icon = if (on) Icons.Outlined.Close else Icons.Outlined.Mic,
                    onClick = { onFilter(filter.copy(role = if (on) null else role)) },
                )
            }
            decades.forEach { start ->
                val on = filter.fromYear == start && filter.toYear == start + 9
                SpaceChip(
                    label = roleDecadeLabel(start),
                    selected = on,
                    icon = if (on) Icons.Outlined.Close else Icons.Outlined.Movie,
                    onClick = {
                        onFilter(if (on) filter.copy(fromYear = null, toYear = null) else filter.copy(fromYear = start, toYear = start + 9))
                    },
                )
            }
            SpaceChip(
                label = "In my library",
                selected = filter.libraryOnly,
                icon = if (filter.libraryOnly) Icons.Outlined.Close else Icons.Outlined.BookmarkBorder,
                onClick = { onFilter(filter.copy(libraryOnly = !filter.libraryOnly)) },
            )
        }
    }
    item(key = "roles-summary") {
        val palette = LocalKittyPalette.current
        Row(
            Modifier.fillMaxWidth().padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${shown.size} of ${roles.size} roles", style = KittyType.meta, color = palette.muted, modifier = Modifier.weight(1f))
            if (filter.active > 0) {
                Row(
                    Modifier.spacePress { onFilter(RoleFilter(sort = filter.sort)) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = null, tint = palette.text, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(KittySpace.xs))
                    Text("Reset", style = KittyType.meta, color = palette.text)
                }
            }
        }
    }
    val grouped = filter.sort == RoleSort.Newest || filter.sort == RoleSort.Oldest
    if (layout == RoleLayout.Grid) {
        items(shown.chunked(3).withIndex().toList(), key = { (i, row) -> "g-$i-" + row.joinToString("_") { "${it.animeMalId}-${it.characterMalId}" } }) { (_, row) ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = KittySpace.md, vertical = KittySpace.xs),
                horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
            ) {
                row.forEach { role ->
                    Box(Modifier.weight(1f)) {
                        RoleGridTile(role, titleOf(role.animeMalId), posterOf(role.animeMalId), factsOf(role.animeMalId).year) {
                            onOpenTitle(role.animeMalId)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        return
    }
    var lastYear: Int? = Int.MIN_VALUE
    shown.forEachIndexed { index, role ->
        val year = factsOf(role.animeMalId).year
        if (grouped && year != lastYear) {
            lastYear = year
            val count = shown.count { factsOf(it.animeMalId).year == year }
            item(key = "y-$year-$index") { RoleYearHeader(year?.toString() ?: "Year unknown", count) }
        }
        item(key = "r-$index-${role.animeMalId}-${role.characterMalId}") {
            val lib = libraryOf(role.animeMalId)
            val meta = listOfNotNull(year?.toString(), formatLabel(factsOf(role.animeMalId).format), scoreOf(role.animeMalId)).joinToString(" · ")
            if (layout == RoleLayout.Rows) {
                RoleRowCard(
                    role = role,
                    title = titleOf(role.animeMalId) ?: role.animeTitle,
                    posterUrl = posterOf(role.animeMalId) ?: role.animeImageUrl,
                    meta = meta,
                    library = lib,
                    onOpen = { onOpenTitle(role.animeMalId) },
                    onCharacter = role.characterMalId.takeIf { it > 0 }?.let { id -> { onOpenCharacter(id) } },
                )
            } else {
                RoleListRow(
                    role = role,
                    title = titleOf(role.animeMalId) ?: role.animeTitle,
                    meta = meta,
                    library = lib?.first,
                    onOpen = { onOpenTitle(role.animeMalId) },
                )
            }
        }
    }
}

private fun formatLabel(format: String?): String? = when (format) {
    null -> null
    "TV" -> "TV"
    "TV_SHORT" -> "TV Short"
    "MOVIE" -> "Movie"
    "SPECIAL" -> "Special"
    "OVA" -> "OVA"
    "ONA" -> "ONA"
    "MUSIC" -> "Music"
    else -> format.lowercase().replaceFirstChar { it.uppercase() }
}

@Composable
private fun RoleYearHeader(label: String, count: Int) {
    val palette = LocalKittyPalette.current
    Row(
        Modifier.fillMaxWidth().padding(start = KittySpace.md, end = KittySpace.md, top = KittySpace.md, bottom = KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = KittyType.section, color = palette.text)
        Spacer(Modifier.width(KittySpace.sm))
        Text(if (count == 1) "1 role" else "$count roles", style = KittyType.meta, color = palette.muted)
        Spacer(Modifier.width(KittySpace.sm))
        Box(Modifier.weight(1f).height(1.dp).background(KittyMono.Line))
    }
}

@Composable
private fun RoleRowCard(
    role: TenraiVoiceRole,
    title: String,
    posterUrl: String?,
    meta: String,
    library: Pair<String, String?>?,
    onOpen: () -> Unit,
    onCharacter: (() -> Unit)?,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.xs)
            .peopleCard()
            .spacePress(onOpen)
            .padding(KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterWithBadge(posterUrl, role.characterImageUrl, 64.dp, 92.dp, badge = 32.dp, contentDescription = title)
        Spacer(Modifier.width(KittySpace.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = KittyType.cardTitle, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (role.characterName.isNotBlank()) {
                Row(
                    Modifier
                        .padding(top = KittySpace.xs)
                        .then(if (onCharacter != null) Modifier.spacePress(onCharacter) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("as ", style = KittyType.meta, color = palette.muted)
                    Text(
                        personDisplayName(role.characterName),
                        style = KittyType.cardTitle,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(KittySpace.sm))
                    RoleFlag(role.role)
                }
            }
            if (meta.isNotBlank()) {
                Text(meta, style = KittyType.meta, color = palette.muted, modifier = Modifier.padding(top = KittySpace.xxs))
            }
            if (library != null) {
                Spacer(Modifier.height(KittySpace.sm))
                LibraryStatePill(library.first, library.second)
            }
        }
    }
}

@Composable
private fun RoleListRow(role: TenraiVoiceRole, title: String, meta: String, library: String?, onOpen: () -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress(onOpen)
            .padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = role.characterImageUrl,
            contentDescription = null,
            widthPx = 120,
            heightPx = 120,
            modifier = Modifier.size(36.dp).clip(CircleShape).border(1.dp, KittyMono.Line, CircleShape),
        )
        Spacer(Modifier.width(KittySpace.smd))
        Column(Modifier.weight(1f)) {
            Text(
                personDisplayName(role.characterName).ifBlank { title },
                style = KittyType.cardTitle,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(title, meta).filter { it.isNotBlank() }.joinToString(" · "),
                style = KittyType.meta,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (library != null) {
            Text(library, style = KittyType.meta, color = palette.text, modifier = Modifier.padding(horizontal = KittySpace.sm))
        }
        RoleFlag(role.role)
    }
}

@Composable
private fun RoleGridTile(role: TenraiVoiceRole, title: String?, posterUrl: String?, year: Int?, onOpen: () -> Unit) {
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth().spacePress(onOpen)) {
        Box(Modifier.fillMaxWidth()) {
            KittyImage(
                url = posterUrl ?: role.animeImageUrl,
                contentDescription = title ?: role.animeTitle,
                widthPx = 300,
                heightPx = 450,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.7f)
                    .clip(RoundedCornerShape(KittyRadius.xs))
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
            )
            Box(Modifier.align(Alignment.TopStart).padding(KittySpace.xs)) { RoleFlag(role.role) }
            if (role.characterImageUrl != null) {
                KittyImage(
                    url = role.characterImageUrl,
                    contentDescription = null,
                    widthPx = 120,
                    heightPx = 120,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(KittySpace.xs)
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(2.dp, KittyMono.Black, CircleShape),
                )
            }
        }
        Text(
            personDisplayName(role.characterName).ifBlank { title ?: role.animeTitle },
            style = KittyType.meta,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = KittySpace.xs),
        )
        Text(
            listOfNotNull(title ?: role.animeTitle, year?.toString()).joinToString(" · "),
            style = KittyType.label,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoleFilterSheet(
    roles: List<TenraiVoiceRole>,
    filter: RoleFilter,
    factsOf: (Int) -> RoleTitleFacts,
    onChange: (RoleFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val years = roles.mapNotNull { factsOf(it.animeMalId).year }
    val formats = roles.mapNotNull { factsOf(it.animeMalId).format }.groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }.map { it.key }
    val count = filterVoiceRoles(roles, filter, factsOf).size
    KittyBottomSheet(title = "Filter roles", onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = KittySpace.md)) {
            Text("ROLE", style = KittyType.label, color = palette.muted, modifier = Modifier.padding(top = KittySpace.sm, bottom = KittySpace.sm))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm), verticalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                listOf<String?>(null, "Main", "Supporting").forEach { role ->
                    SpaceChip(
                        label = role ?: "All",
                        selected = filter.role == role,
                        icon = Icons.Outlined.Mic,
                        onClick = { onChange(filter.copy(role = role)) },
                    )
                }
            }
            if (years.size >= 2 && years.min() < years.max()) {
                val min = years.min()
                val max = years.max()
                Text("RELEASE YEAR", style = KittyType.label, color = palette.muted, modifier = Modifier.padding(top = KittySpace.lg, bottom = KittySpace.sm))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm), verticalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                    (min / 10 * 10..max step 10).toList().reversed().forEach { start ->
                        val on = filter.fromYear == start && filter.toYear == start + 9
                        SpaceChip(
                            label = "${start}s",
                            selected = on,
                            icon = Icons.Outlined.Movie,
                            onClick = { onChange(if (on) filter.copy(fromYear = null, toYear = null) else filter.copy(fromYear = start, toYear = start + 9)) },
                        )
                    }
                }
                val from = (filter.fromYear ?: min).coerceIn(min, max)
                val to = (filter.toYear ?: max).coerceIn(min, max)
                Text(
                    "$from – $to",
                    style = KittyType.cardTitle,
                    color = palette.text,
                    modifier = Modifier.padding(top = KittySpace.smd),
                )
                RangeSlider(
                    value = from.toFloat()..to.toFloat(),
                    onValueChange = { range ->
                        val a = range.start.toInt()
                        val b = range.endInclusive.toInt()
                        onChange(filter.copy(fromYear = a.takeIf { it > min }, toYear = b.takeIf { it < max }))
                    },
                    valueRange = min.toFloat()..max.toFloat(),
                    steps = (max - min - 1).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = KittyMono.White,
                        activeTrackColor = KittyMono.White,
                        inactiveTrackColor = KittyMono.Line,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                )
            }
            if (formats.size >= 2) {
                Text("FORMAT", style = KittyType.label, color = palette.muted, modifier = Modifier.padding(top = KittySpace.lg, bottom = KittySpace.sm))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm), verticalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                    formats.forEach { format ->
                        val on = format in filter.formats
                        SpaceChip(
                            label = formatLabel(format) ?: format,
                            selected = on,
                            icon = Icons.Outlined.Movie,
                            onClick = { onChange(filter.copy(formats = if (on) filter.formats - format else filter.formats + format)) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(KittySpace.lg))
            PeopleSwitchRow("In my library", filter.libraryOnly) { onChange(filter.copy(libraryOnly = it)) }
            PeopleSwitchRow("Hide ones I finished", filter.hideFinished) { onChange(filter.copy(hideFinished = it)) }
            Spacer(Modifier.height(KittySpace.md))
            PeopleActions(
                primary = if (count == 1) "Show 1 role" else "Show $count roles",
                primaryIcon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                onPrimary = onDismiss,
                secondary = if (filter.active > 0) "Reset" else null,
                secondaryIcon = Icons.Outlined.RestartAlt,
                onSecondary = if (filter.active > 0) ({ onChange(RoleFilter(sort = filter.sort)) }) else null,
            )
            Spacer(Modifier.height(KittySpace.lg))
        }
    }
}

@Composable
private fun PeopleSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = KittyType.body, color = palette.text, modifier = Modifier.weight(1f))
        KittySwitch(checked = checked, onCheckedChange = onChange)
    }
}

private fun LazyListScope.staffTab(
    works: List<StaffWork>,
    positions: List<Pair<String, Int>>,
    studios: List<Pair<String, Int>>,
    years: List<Pair<Int, Int>>,
    selectedYear: Int?,
    onSelectYear: (Int?) -> Unit,
    layout: RoleLayout,
    onLayout: (RoleLayout) -> Unit,
    yearOf: (Int) -> Int?,
    formatOf: (Int) -> String?,
    studiosOf: (Int) -> List<String>,
    scoreOf: (Int) -> String?,
    titleOf: (Int) -> String?,
    posterOf: (Int) -> String?,
    libraryOf: (Int) -> Pair<String, String?>?,
    onOpenTitle: (Int) -> Unit,
) {
    if (positions.isNotEmpty()) {
        item(key = "positions") {
            Column {
                InfoSectionHead("Positions")
                PeopleCountBars(positions, "titles")
            }
        }
    }
    if (studios.isNotEmpty()) {
        item(key = "studios") {
            Column {
                InfoSectionHead("Notable studios")
                PeoplePillFlow(studios.map { (name, n) -> "$name  $n" })
            }
        }
    }
    if (years.size >= 2) {
        item(key = "years") {
            Column {
                InfoSectionHead("Works by year", if (selectedYear != null) "Clear" else null, { onSelectYear(null) })
                PeopleYearChart(years, selectedYear, onSelectYear)
            }
        }
    }
    val shown = works
        .filter { selectedYear == null || yearOf(it.animeMalId) == selectedYear }
        .sortedWith(compareByDescending<StaffWork> { yearOf(it.animeMalId) ?: Int.MIN_VALUE })
    item(key = "works-head") {
        val palette = LocalKittyPalette.current
        Row(
            Modifier.fillMaxWidth().padding(start = KittySpace.md, end = KittySpace.md, top = KittySpace.lg, bottom = KittySpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Works", style = KittyType.section, color = palette.text)
            Spacer(Modifier.width(KittySpace.sm))
            Text("${shown.size}", style = KittyType.meta, color = palette.muted, modifier = Modifier.weight(1f))
            RoleLayoutSwitch(layout, onLayout)
        }
    }
    if (layout == RoleLayout.Grid) {
        items(shown.chunked(3).withIndex().toList(), key = { (i, row) -> "sg-$i-" + row.joinToString("_") { it.animeMalId.toString() } }) { (_, row) ->
            val palette = LocalKittyPalette.current
            Row(
                Modifier.fillMaxWidth().padding(horizontal = KittySpace.md, vertical = KittySpace.xs),
                horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
            ) {
                row.forEach { work ->
                    Column(Modifier.weight(1f).spacePress { onOpenTitle(work.animeMalId) }) {
                        KittyImage(
                            url = posterOf(work.animeMalId) ?: work.imageUrl,
                            contentDescription = work.title,
                            widthPx = 300,
                            heightPx = 450,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.7f)
                                .clip(RoundedCornerShape(KittyRadius.xs))
                                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
                        )
                        Text(titleOf(work.animeMalId) ?: work.title, style = KittyType.meta, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = KittySpace.xs))
                        Text(work.positions.firstOrNull().orEmpty(), style = KittyType.label, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        return
    }
    items(shown.distinctBy { "w-${it.animeMalId}" }, key = { "w-${it.animeMalId}" }) { work ->
        val palette = LocalKittyPalette.current
        val id = work.animeMalId
        val meta = listOfNotNull(
            yearOf(id)?.toString(),
            formatLabel(formatOf(id)),
            studiosOf(id).firstOrNull(),
            scoreOf(id),
        ).joinToString(" · ")
        val lib = libraryOf(id)
        if (layout == RoleLayout.List) {
            Row(
                Modifier.fillMaxWidth().spacePress { onOpenTitle(id) }.padding(horizontal = KittySpace.md, vertical = KittySpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(titleOf(id) ?: work.title, style = KittyType.cardTitle, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOf(work.positions.joinToString(", "), meta).filter { it.isNotBlank() }.joinToString(" · "), style = KittyType.meta, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                lib?.let { Text(it.first, style = KittyType.meta, color = palette.text, modifier = Modifier.padding(start = KittySpace.sm)) }
            }
        } else {
            StaffWorkRow(work, titleOf(id) ?: work.title, posterOf(id) ?: work.imageUrl, meta, lib) { onOpenTitle(id) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffWorkRow(
    work: StaffWork,
    title: String,
    posterUrl: String?,
    meta: String,
    library: Pair<String, String?>?,
    onOpen: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.xs)
            .peopleCard()
            .spacePress(onOpen)
            .padding(KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = posterUrl,
            contentDescription = title,
            widthPx = 180,
            heightPx = 270,
            modifier = Modifier
                .width(56.dp)
                .height(80.dp)
                .clip(RoundedCornerShape(KittyRadius.xs))
                .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.xs)),
        )
        Spacer(Modifier.width(KittySpace.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = KittyType.cardTitle, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) {
                Text(meta, style = KittyType.meta, color = palette.muted, modifier = Modifier.padding(top = KittySpace.xxs))
            }
            if (work.positions.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = KittySpace.sm),
                    horizontalArrangement = Arrangement.spacedBy(KittySpace.xs),
                    verticalArrangement = Arrangement.spacedBy(KittySpace.xs),
                ) {
                    work.positions.take(4).forEach { RoleTag(it) }
                }
            }
            if (library != null) {
                Spacer(Modifier.height(KittySpace.sm))
                LibraryStatePill(library.first, library.second)
            }
        }
    }
}

@Composable
private fun RoleTag(label: String) {
    val shape = RoundedCornerShape(4.dp)
    Text(
        label,
        style = KittyType.label,
        color = KittyMono.Silver,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .border(1.dp, KittyMono.Line, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
internal fun PeopleSearchPage(
    onBack: () -> Unit,
    onOpenPerson: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TenraiPersonSummary>>(emptyList()) }
    var top by remember { mutableStateOf<List<TenraiPersonSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var topTick by remember { mutableStateOf(0) }
    var topLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(topTick) {
        topLoaded = false
        top = runCatchingCancellable { TenraiPeople.top(28) }.getOrDefault(emptyList())
        topLoaded = true
    }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            loading = false
            searched = false
            return@LaunchedEffect
        }
        loading = true
        delay(320)
        results = runCatchingCancellable { TenraiPeople.search(q) }.getOrDefault(emptyList())
        loading = false
        searched = true
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.page),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item(key = "people-bar") {
                PersonTopBar(title = "Voice actors", onBack = onBack)
            }
            item(key = "people-search") {
                EpisodeSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search voice actors",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (loading) {
                items(6, key = { "people-skel-$it" }) {
                    Box(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.xs)) { PeopleRowSkeleton() }
                }
            } else if (searched && results.isEmpty()) {
                item(key = "people-empty") {
                    KittyEmptyState(
                        title = "No voice actors matched",
                        body = "Try the romaji name, or fewer letters.",
                        modifier = Modifier.padding(KittySpace.md),
                    )
                }
            } else if (!searched) {
                if (top.isEmpty() && !topLoaded) {
                    items(6, key = { "people-top-skel-$it" }) {
                        Box(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.xs)) { PeopleRowSkeleton() }
                    }
                } else if (top.isEmpty()) {
                    item(key = "people-top-error") {
                        KittyEmptyState(
                            title = "Top voice actors didn't load",
                            body = "You can still search by name.",
                            actionLabel = "Retry",
                            onAction = { topTick++ },
                            modifier = Modifier.padding(KittySpace.md),
                        )
                    }
                }
                if (top.isNotEmpty()) {
                    item(key = "people-top-head") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            KittySectionHeading("Top voice actors", padded = false)
                        }
                    }
                    items(top.distinctBy { it.malId }, key = { "top-${it.malId}" }) { person ->
                        PersonResultRow(person) { onOpenPerson(person.malId) }
                    }
                }
            } else {
                items(results.distinctBy { it.malId }, key = { it.malId }) { person ->
                    PersonResultRow(person) { onOpenPerson(person.malId) }
                }
            }
        }
    }
}

@Composable
private fun PersonResultRow(person: TenraiPersonSummary, onOpen: () -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .kittyFloatingChrome(shape = RoundedCornerShape(14.dp), elevation = 0.dp)
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = person.imageUrl,
            contentDescription = person.name,
            widthPx = 160,
            heightPx = 160,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                person.name,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            val meta = listOfNotNull(
                person.birthday?.take(10),
                person.favorites?.let { "★ ${compactPersonCount(it)}" },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    color = palette.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun PersonTopBar(title: String, onBack: () -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(palette.text.copy(alpha = 0.07f))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = palette.text,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            color = palette.text,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun compactPersonCount(value: Int): String = when {
    value >= 1_000_000 -> "${value / 1_000_000}M"
    value >= 1_000 -> "${value / 1_000}K"
    else -> value.toString()
}
