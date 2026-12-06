// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.fanart.FanartTv
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.tmdb.AnimeListIndex
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.local.WatchHistoryDao
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.data.tenrai.TenraiCharacterFull
import site.anikitty.app.data.tenrai.TenraiCharacterRole
import site.anikitty.app.data.tenrai.TenraiCharacterVa
import site.anikitty.app.data.tenrai.TenraiCharacters
import site.anikitty.app.data.tenrai.libraryStatusLabel
import site.anikitty.app.data.tenrai.parsePersonAbout
import site.anikitty.app.data.tenrai.personDetailFacts
import site.anikitty.app.data.tenrai.personDisplayName
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette

/**
 * Full MAL character profile: every credited voice by language, where the
 * character appears (with library state), parsed facts, and the story text
 * hidden until asked for, since it often spoils.
 */
@Composable
internal fun CharacterPage(
    malId: Int,
    aniList: AniListClient,
    historyDao: WatchHistoryDao,
    onBack: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onOpenMalTitle: (Int) -> Unit,
    onOpenPerson: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var character by remember(malId) { mutableStateOf<TenraiCharacterFull?>(null) }
    var animeByMal by remember(malId) { mutableStateOf<Map<Int, AnimeSummary>>(emptyMap()) }
    var history by remember(malId) { mutableStateOf<Map<Int, WatchHistoryEntity>>(emptyMap()) }
    var loading by remember(malId) { mutableStateOf(true) }
    var storyOpen by remember(malId) { mutableStateOf(false) }
    var retry by remember(malId) { mutableStateOf(0) }
    var fanartPhoto by remember(malId) { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(malId, retry) {
        loading = true
        val loaded = runCatchingCancellable { TenraiCharacters.full(malId) }.getOrNull()
        character = loaded
        loading = false
        if (loaded == null) return@LaunchedEffect
        history = runCatchingCancellable { withContext(Dispatchers.IO) { historyDao.getAll() } }
            .getOrDefault(emptyList())
            .filter { (it.malId ?: 0) > 0 }
            .associateBy { it.malId ?: 0 }
        val mapped = runCatchingCancellable {
            aniList.mediaByMalIds(loaded.animeography.map { it.animeMalId })
        }.getOrDefault(emptyList())
        animeByMal = mapped.associateBy { it.malId ?: 0 }
        fanartPhoto = withContext(Dispatchers.IO) {
            val titles = mapped.mapNotNull { anime ->
                runCatching { AnimeListIndex.get(context).find(anime.id) }.getOrNull()
            }
            FanartTv.shared(context).characterArt(titles, loaded.name)
        }
    }

    fun openTitle(id: Int) {
        val anime = animeByMal[id]
        if (anime != null) onOpenAnime(anime) else onOpenMalTitle(id)
    }

    Box(Modifier.fillMaxSize().background(palette.page)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = KittySpace.xl)) {
            item(key = "bar") { PeopleTopBar(title = "", onBack = onBack) }
            val current = character
            if (current == null) {
                item(key = "state") {
                    PeoplePageState(loading = loading, what = "character", onRetry = { retry++ })
                }
                return@LazyColumn
            }
            val about = parsePersonAbout(current.about)
            val titles = current.animeography.distinctBy { it.animeMalId }
            val inLibrary = titles.count { history[it.animeMalId] != null }
            val languages = voicesByLanguage(current.voices)
            item(key = "hero") {
                val tags = buildList {
                    if (current.animeography.any { it.role.equals("Main", true) }) add(PeopleTag("Main character"))
                    else if (current.animeography.isNotEmpty()) add(PeopleTag("Supporting"))
                    current.favorites?.let { add(PeopleTag(peopleCount(it), Icons.Outlined.FavoriteBorder)) }
                }
                PeopleHero(
                    photoUrl = fanartPhoto ?: current.imageUrl,
                    name = personDisplayName(current.name),
                    nativeName = current.kanji,
                    secondaryName = current.nicknames.take(3).joinToString(" · ").ifBlank { null },
                    tags = tags,
                )
            }
            item(key = "stats") {
                PeopleStatStrip(
                    buildList {
                        current.favorites?.let { add(SpineFact("Favourites", peopleCount(it))) }
                        if (titles.isNotEmpty()) add(SpineFact("Titles", titles.size.toString()))
                        if (inLibrary > 0) add(SpineFact("In library", inLibrary.toString()))
                        if (languages.isNotEmpty()) add(SpineFact("Voices", current.voices.distinctBy { it.personMalId }.size.toString()))
                    },
                )
            }
            if (languages.isNotEmpty()) {
                item(key = "voices-head") { InfoSectionHead("Voiced by") }
                item(key = "voices") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KittySpace.md)
                            .peopleCard(),
                    ) {
                        languages.forEachIndexed { index, (language, actors) ->
                            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(KittyMono.Line))
                            actors.forEachIndexed { i, va ->
                                VoiceRow(language = if (i == 0) language else null, va = va) { onOpenPerson(va.personMalId) }
                            }
                        }
                    }
                }
            }
            if (titles.isNotEmpty()) {
                item(key = "appears-head") { InfoSectionHead("Appears in", if (inLibrary > 0) "$inLibrary in your library" else null, null) }
                items(titles.distinctBy { "a-${it.animeMalId}" }, key = { "a-${it.animeMalId}" }) { role ->
                    val anime = animeByMal[role.animeMalId]
                    val row = history[role.animeMalId]
                    AppearsRow(
                        role = role,
                        anime = anime,
                        library = row?.let { h ->
                            libraryStatusLabel(h.listStatus, h.episode)?.let { label ->
                                val total = h.totalEpisodes ?: anime?.episodes
                                label to (if (h.episode > 0) "EP ${h.episode}${total?.let { "/$it" } ?: ""}" else null)
                            }
                        },
                    ) { openTitle(role.animeMalId) }
                }
            }
            val facts = personDetailFacts(about.facts, cap = 8)
            if (facts.isNotEmpty()) {
                item(key = "facts") {
                    Column {
                        InfoSectionHead("Details")
                        PeopleFactGrid(facts)
                    }
                }
            }
            if (current.nicknames.size > 3) {
                item(key = "nicknames") {
                    Column {
                        InfoSectionHead("Nicknames")
                        PeoplePillFlow(current.nicknames.take(12))
                    }
                }
            }
            val story = about.prose.joinToString("\n\n")
            if (story.isNotBlank()) {
                item(key = "story") {
                    Column {
                        InfoSectionHead("Story")
                        if (storyOpen) {
                            PeopleProse(story, maxLines = 12)
                            Spacer(Modifier.height(KittySpace.sm))
                        } else {
                            Text(
                                "May contain spoilers.",
                                style = KittyType.meta,
                                color = palette.muted,
                                modifier = Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.xs),
                            )
                        }
                        Box(Modifier.padding(horizontal = KittySpace.md, vertical = KittySpace.xs)) {
                            PeoplePill(
                                if (storyOpen) "Hide story text" else "Show story text",
                                if (storyOpen) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                onClick = { storyOpen = !storyOpen },
                            )
                        }
                    }
                }
            }
            item(key = "nav-space") { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
        }
    }
}

/** Languages in display order (Japanese first, then by count) with their actors. */
private fun voicesByLanguage(voices: List<TenraiCharacterVa>): List<Pair<String, List<TenraiCharacterVa>>> =
    voices
        .filter { it.language.isNotBlank() }
        .distinctBy { it.personMalId to it.language }
        .groupBy { it.language }
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, List<TenraiCharacterVa>>> { it.key.equals("Japanese", true) }.thenByDescending { it.value.size })
        .map { it.key to it.value.take(3) }

private fun languageCode(language: String): String = when (language.lowercase()) {
    "japanese" -> "JA"
    "english" -> "EN"
    "french" -> "FR"
    "german" -> "DE"
    "spanish" -> "ES"
    "italian" -> "IT"
    "portuguese (br)" -> "PT"
    "korean" -> "KO"
    "mandarin" -> "ZH"
    "hungarian" -> "HU"
    "hebrew" -> "HE"
    else -> language.take(2).uppercase()
}

@Composable
private fun VoiceRow(language: String?, va: TenraiCharacterVa, onOpen: () -> Unit) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .spacePress(onOpen)
            .padding(horizontal = KittySpace.smd, vertical = KittySpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(36.dp)) {
            if (language != null) {
                val shape = RoundedCornerShape(4.dp)
                Text(
                    languageCode(language),
                    style = KittyType.label,
                    color = palette.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(shape)
                        .border(1.dp, KittyMono.Line, shape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        KittyImage(
            url = va.personImageUrl,
            contentDescription = null,
            widthPx = 120,
            heightPx = 120,
            modifier = Modifier.size(36.dp).clip(CircleShape).border(1.dp, KittyMono.Line, CircleShape),
        )
        Spacer(Modifier.width(KittySpace.smd))
        Column(Modifier.weight(1f)) {
            Text(personDisplayName(va.personName), style = KittyType.cardTitle, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (language != null) Text(language, style = KittyType.meta, color = palette.muted, maxLines = 1)
        }
        androidx.compose.material3.Icon(Icons.Outlined.Mic, contentDescription = "Open ${va.personName}", tint = palette.text, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AppearsRow(
    role: TenraiCharacterRole,
    anime: AnimeSummary?,
    library: Pair<String, String?>?,
    onOpen: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(KittyRadius.xs)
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
            url = anime?.coverImageUrl ?: role.animeImageUrl,
            contentDescription = role.animeTitle,
            widthPx = 180,
            heightPx = 270,
            modifier = Modifier.width(52.dp).height(76.dp).clip(shape).border(1.dp, KittyMono.Line, shape),
        )
        Spacer(Modifier.width(KittySpace.md))
        Column(Modifier.weight(1f)) {
            Text(anime?.title ?: role.animeTitle, style = KittyType.cardTitle, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = KittySpace.xs), verticalAlignment = Alignment.CenterVertically) {
                RoleFlag(role.role)
                val meta = listOfNotNull((anime?.seasonYear ?: anime?.startYear)?.toString(), anime?.format?.replace('_', ' ')).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.width(KittySpace.sm))
                    Text(meta, style = KittyType.meta, color = palette.muted)
                }
            }
            if (library != null) {
                Spacer(Modifier.height(KittySpace.sm))
                LibraryStatePill(library.first, library.second)
            }
        }
    }
}
