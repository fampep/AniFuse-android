// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.tenrai.PersonFact
import site.anikitty.app.data.tenrai.PersonHistoryRow
import site.anikitty.app.data.tenrai.TenraiPeople
import site.anikitty.app.data.tenrai.TenraiPersonFull
import site.anikitty.app.data.tenrai.personAge
import site.anikitty.app.data.tenrai.personDisplayName
import site.anikitty.app.data.tenrai.personNameKey
import site.anikitty.app.data.tenrai.samePerson
import site.anikitty.app.data.tenrai.summarizePersonHistory
import site.anikitty.app.data.tmdb.TmdbCatalog
import site.anikitty.app.data.tmdb.TmdbPersonCredit
import site.anikitty.app.data.tmdb.TmdbPersonFull
import site.anikitty.app.data.tmdb.tmdbDepartments
import site.anikitty.app.data.tmdb.tmdbKnownFor
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import java.time.LocalDate

private const val FILMO_ALL = "All"
private const val FILMO_MOVIES = "Movies"
private const val FILMO_TV = "TV"
private const val FILMO_ANIME = "Anime"

/** Max filmography rows drawn before "Show more". */
private const val FILMO_PAGE = 60

/**
 * Full page for a TMDB person (live-action actor, dub actor, director). Facts,
 * links and credits come from one TMDB call; a MAL profile is linked only when
 * the name matches and the birthday or native name agrees.
 */
@Composable
internal fun TmdbPersonPage(
    tmdbId: Int,
    aniList: AniListClient,
    historyDao: WatchHistoryDao,
    onBack: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onOpenPerson: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openUrl = rememberPeopleUrlOpener()
    var person by remember(tmdbId) { mutableStateOf<TmdbPersonFull?>(null) }
    var loading by remember(tmdbId) { mutableStateOf(true) }
    var mal by remember(tmdbId) { mutableStateOf<TenraiPersonFull?>(null) }
    var historyRows by remember(tmdbId) { mutableStateOf<List<PersonHistoryRow>>(emptyList()) }
    var filmo by rememberSaveable(tmdbId) { mutableStateOf(FILMO_ALL) }
    var shown by rememberSaveable(tmdbId) { mutableStateOf(FILMO_PAGE) }
    var photo by remember(tmdbId) { mutableStateOf<String?>(null) }
    var retry by remember(tmdbId) { mutableStateOf(0) }

    LaunchedEffect(tmdbId, retry) {
        loading = true
        person = runCatchingCancellable { withContext(Dispatchers.IO) { TmdbCatalog.shared(context).personFull(tmdbId) } }.getOrNull()
        loading = false
        val p = person ?: return@LaunchedEffect
        val ids = p.credits.mapNotNull { it.anilistId }.toSet()
        if (ids.isNotEmpty()) {
            historyRows = runCatchingCancellable {
                withContext(Dispatchers.IO) { historyDao.getByIds(ids.toList()) }
            }.getOrDefault(emptyList()).map {
                PersonHistoryRow(
                    malId = it.anilistId,
                    episodesWatched = it.episode,
                    episodeMs = if (it.durationMs > 0) it.durationMs else (it.durationMinutes ?: 0) * 60_000L,
                    listStatus = it.listStatus,
                )
            }
        }
        // TMDB -> MAL: public people search, then the same certain-match rule.
        val wanted = personNameKey(p.name)
        val candidates = runCatchingCancellable { TenraiPeople.search(p.name) }.getOrDefault(emptyList())
            .filter { personNameKey(it.name) == wanted }
            .take(2)
        for (candidate in candidates) {
            val quick = candidate.birthday != null && p.birthday != null &&
                samePerson(candidate.name, candidate.birthday, null, emptyList(), p.name, p.birthday, p.alsoKnownAs)
            val full = runCatchingCancellable { TenraiPeople.full(candidate.malId) }.getOrNull() ?: continue
            if (quick || samePerson(full.name, full.birthday, full.nativeName, full.alternateNames, p.name, p.birthday, p.alsoKnownAs)) {
                mal = full
                break
            }
        }
    }

    fun openAnilist(id: Int) {
        scope.launch {
            runCatchingCancellable { aniList.media(id) }.getOrNull()?.let(onOpenAnime)
        }
    }

    Box(Modifier.fillMaxSize().background(palette.page)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = KittySpace.xl)) {
            item(key = "bar") { PeopleTopBar(title = "", onBack = onBack) }
            val p = person
            if (p == null) {
                item(key = "state") {
                    PeoplePageState(loading = loading, what = "person", onRetry = { retry++ })
                }
                return@LazyColumn
            }
            val native = p.alsoKnownAs.firstOrNull { alias -> alias.any { it.code > 0x2E80 } }
            val voice = p.credits.any { it.department == "Acting" && it.role.contains("(voice)", true) }
            val age = personAge(p.birthday, LocalDate.now(), p.deathday)
            val animeCredits = p.credits.filter { it.anime }
            item(key = "hero") {
                val tags = buildList {
                    val department = p.department
                    when (department) {
                        null -> Unit
                        "Acting" -> add(PeopleTag("Actor", Icons.Outlined.Person))
                        "Directing" -> add(PeopleTag("Director", Icons.Outlined.Movie))
                        else -> add(PeopleTag(department, Icons.Outlined.Movie))
                    }
                    if (voice) add(PeopleTag("Also voice actor", Icons.Outlined.Mic))
                }
                PeopleHero(
                    photoUrl = p.photoUrl ?: mal?.imageUrl,
                    name = p.name,
                    nativeName = native,
                    secondaryName = listOfNotNull(age?.let { "$it years" }, p.placeOfBirth).joinToString(" · ").ifBlank { null },
                    tags = tags,
                )
            }
            item(key = "stats") {
                PeopleStatStrip(
                    buildList {
                        add(SpineFact("Credits", p.credits.distinctBy { it.tmdbId to it.movie }.size.toString()))
                        if (animeCredits.isNotEmpty()) add(SpineFact("Anime", animeCredits.distinctBy { it.tmdbId }.size.toString()))
                        val inApp = p.credits.count { it.anilistId != null }
                        if (inApp > 0) add(SpineFact("In AniFuse", inApp.toString()))
                        age?.let { add(SpineFact("Age", it.toString())) }
                    },
                )
            }
            val facts = buildList {
                peopleDate(p.birthday)?.let { add(PersonFact("Born", it)) }
                peopleDate(p.deathday)?.let { add(PersonFact("Died", it)) }
                p.placeOfBirth?.let { add(PersonFact("Birthplace", it)) }
                p.department?.let { add(PersonFact("Known for", it)) }
            }
            if (facts.isNotEmpty()) {
                item(key = "facts") {
                    Column {
                        InfoSectionHead("Details")
                        PeopleFactGrid(facts)
                    }
                }
            }
            val m = mal
            if (m != null) {
                item(key = "mal") {
                    Column {
                        InfoSectionHead("Anime profile")
                        PeopleMatchCard(
                            imageUrl = m.imageUrl,
                            title = personDisplayName(m.name),
                            subtitle = listOfNotNull(
                                m.nativeName,
                                m.roles.size.takeIf { it > 0 }?.let { "$it voice roles" },
                                m.staffRoles.size.takeIf { it > 0 }?.let { "$it staff credits" },
                            ).joinToString(" · "),
                            action = "Open",
                            icon = Icons.Outlined.Mic,
                            onClick = { onOpenPerson(m.malId) },
                        )
                    }
                }
            }
            p.biography?.let { bio ->
                item(key = "bio") {
                    Column {
                        InfoSectionHead("Biography")
                        PeopleProse(bio, maxLines = 6)
                    }
                }
            }
            val known = tmdbKnownFor(p.credits)
            if (known.isNotEmpty()) {
                item(key = "known") {
                    Column {
                        InfoSectionHead("Known for")
                        PeoplePosterLane(
                            known.map { credit ->
                                PeoplePosterItem(
                                    key = "k-${credit.tmdbId}-${credit.movie}",
                                    title = credit.title,
                                    caption = listOfNotNull(credit.year?.toString(), credit.role.takeIf { it.isNotBlank() }).joinToString(" · "),
                                    posterUrl = credit.posterUrl,
                                    badgeUrl = null,
                                    onClick = credit.anilistId?.let { id -> { openAnilist(id) } },
                                )
                            },
                        )
                    }
                }
            }
            val summary = summarizePersonHistory(p.credits.mapNotNull { it.anilistId }.toSet(), historyRows)
            if (summary != null) {
                item(key = "history") {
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
                    }
                }
            }
            val departments = tmdbDepartments(p.credits)
            val chips = buildList {
                add(FILMO_ALL)
                addAll(departments.filter { it != "Crew" }.take(3))
                if (p.credits.any { it.movie } && p.credits.any { !it.movie }) {
                    add(FILMO_MOVIES)
                    add(FILMO_TV)
                }
                if (animeCredits.isNotEmpty() && animeCredits.size < p.credits.size) add(FILMO_ANIME)
            }
            val filtered = p.credits.filter { credit ->
                when (filmo) {
                    FILMO_ALL -> true
                    FILMO_MOVIES -> credit.movie
                    FILMO_TV -> !credit.movie
                    FILMO_ANIME -> credit.anime
                    else -> credit.department == filmo
                }
            }
            if (p.credits.isNotEmpty()) {
                item(key = "filmo-head") {
                    Column {
                        InfoSectionHead("Filmography")
                        if (chips.size > 2) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = KittySpace.md),
                                horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
                            ) {
                                chips.forEach { chip ->
                                    SpaceChip(
                                        label = chip,
                                        selected = filmo == chip,
                                        icon = when (chip) {
                                            FILMO_TV -> Icons.Outlined.Tv
                                            FILMO_ANIME -> Icons.Outlined.PlayArrow
                                            "Acting" -> Icons.Outlined.Person
                                            else -> Icons.Outlined.Movie
                                        },
                                        onClick = {
                                            filmo = chip
                                            shown = FILMO_PAGE
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                var lastYear: Int? = Int.MIN_VALUE
                filtered.take(shown).forEachIndexed { index, credit ->
                    if (credit.year != lastYear) {
                        lastYear = credit.year
                        val label = credit.year?.toString() ?: "Upcoming or undated"
                        item(key = "fy-$index") {
                            Row(
                                Modifier.fillMaxWidth().padding(start = KittySpace.md, end = KittySpace.md, top = KittySpace.md, bottom = KittySpace.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, style = KittyType.section, color = palette.text)
                                Spacer(Modifier.width(KittySpace.sm))
                                Box(Modifier.weight(1f).height(1.dp).background(KittyMono.Line))
                            }
                        }
                    }
                    item(key = "f-$index-${credit.tmdbId}-${credit.department}") {
                        TmdbCreditRow(credit, onOpen = credit.anilistId?.let { id -> { openAnilist(id) } })
                    }
                }
                if (filtered.size > shown) {
                    item(key = "filmo-more") {
                        Box(Modifier.fillMaxWidth().padding(KittySpace.md), contentAlignment = Alignment.Center) {
                            PeoplePill(
                                "Show ${minOf(FILMO_PAGE, filtered.size - shown)} more · ${filtered.size} credits",
                                Icons.Outlined.VideoLibrary,
                                onClick = { shown += FILMO_PAGE },
                            )
                        }
                    }
                }
            }
            if (p.photos.isNotEmpty()) {
                item(key = "photos") {
                    Column {
                        InfoSectionHead("Pictures")
                        PeoplePhotoStrip(p.photos) { photo = it }
                    }
                }
            }
            if (p.links.isNotEmpty()) {
                item(key = "links") {
                    Column {
                        InfoSectionHead("Links")
                        PeopleLinks(p.links.map { PeopleLinkRow(it.label, it.detail, it.url) }, openUrl)
                    }
                }
            }
            item(key = "nav-space") { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
        }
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

@Composable
private fun TmdbCreditRow(credit: TmdbPersonCredit, onOpen: (() -> Unit)?) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.xs)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md, vertical = KittySpace.xs)
            .peopleCard()
            .then(if (onOpen != null) Modifier.spacePress(onOpen) else Modifier)
            .padding(KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = credit.posterUrl,
            contentDescription = credit.title,
            widthPx = 150,
            heightPx = 225,
            modifier = Modifier.width(44.dp).height(64.dp).clip(shape).border(1.dp, KittyMono.Line, shape),
        )
        Spacer(Modifier.width(KittySpace.smd))
        Column(Modifier.weight(1f)) {
            Text(credit.title, style = KittyType.cardTitle, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (credit.role.isNotBlank()) {
                Text(
                    if (credit.department == "Acting") "as ${credit.role}" else credit.role,
                    style = KittyType.meta,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                listOfNotNull(
                    if (credit.movie) "Movie" else "TV",
                    credit.episodeCount?.let { if (it == 1) "1 episode" else "$it episodes" },
                    credit.department.takeIf { it != "Acting" },
                ).joinToString(" · "),
                style = KittyType.label,
                color = palette.muted,
            )
        }
        if (onOpen != null) {
            Spacer(Modifier.width(KittySpace.sm))
            PeoplePill("In AniFuse", Icons.Outlined.PlayArrow, filled = true)
        }
    }
}
