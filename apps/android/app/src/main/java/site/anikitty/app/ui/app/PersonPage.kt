// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.tenrai.TenraiPeople
import site.anikitty.app.data.tenrai.TenraiPersonFull
import site.anikitty.app.data.tenrai.TenraiPersonSummary
import site.anikitty.app.data.tenrai.TenraiStaffRole
import site.anikitty.app.data.tenrai.TenraiVoiceRole
import site.anikitty.app.ui.components.EpisodeSearchField
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome

@Composable
internal fun PersonPage(
    malId: Int,
    aniList: AniListClient,
    onBack: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onOpenMalTitle: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var person by remember(malId) { mutableStateOf<TenraiPersonFull?>(null) }
    var animeByMal by remember(malId) { mutableStateOf<Map<Int, AnimeSummary>>(emptyMap()) }
    var loading by remember(malId) { mutableStateOf(true) }
    var roleFilter by remember(malId) { mutableStateOf("all") }
    LaunchedEffect(malId) {
        loading = true
        val loaded = runCatching { TenraiPeople.full(malId) }.getOrNull()
        person = loaded
        if (loaded != null) {
            val anime = runCatching {
                aniList.mediaByMalIds(
                    loaded.roles.map { it.animeMalId } + loaded.staffRoles.map { it.animeMalId },
                )
            }.getOrDefault(emptyList())
            animeByMal = anime.associateBy { it.malId ?: 0 }
        }
        loading = false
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
            item(key = "person-bar") {
                PersonTopBar(
                    title = person?.name ?: "Voice actor",
                    onBack = onBack,
                )
            }
            val current = person
            if (loading && current == null) {
                item(key = "person-loading") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 24.dp)) {
                        Box(
                            Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(palette.text.copy(alpha = 0.06f)),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Loading voice actor…", color = palette.muted, fontSize = 13.sp)
                    }
                }
            } else if (current == null) {
                item(key = "person-empty") {
                    Text(
                        "Couldn't load this voice actor.",
                        color = palette.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                item(key = "person-hero") {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KittyImage(
                            url = current.imageUrl,
                            contentDescription = current.name,
                            widthPx = 320,
                            heightPx = 320,
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .border(1.dp, palette.text.copy(alpha = 0.14f), CircleShape),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                current.name,
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            current.birthday?.let { birthday ->
                                Text(
                                    "Born ${birthday.take(10)}",
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            current.favorites?.let { favorites ->
                                Text(
                                    "★ ${compactPersonCount(favorites)} favorites",
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            if (current.alternateNames.isNotEmpty()) {
                                Text(
                                    current.alternateNames.take(3).joinToString(" · "),
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
                current.about?.takeIf { it.isNotBlank() }?.let { about ->
                    item(key = "person-about") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            KittySectionHeading("About", padded = false)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                about,
                                color = palette.text.copy(alpha = 0.78f),
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
                item(key = "person-roles-head") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        val filteredRoles = current.roles.filter { role ->
                            roleFilter == "all" || role.role?.equals(roleFilter, ignoreCase = true) == true
                        }
                        KittySectionHeading(
                            "Voice roles · ${filteredRoles.size}",
                            padded = false,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("all" to "All", "main" to "Main", "supporting" to "Supporting")
                                .forEach { (key, label) ->
                                    SpaceChip(
                                        label = label,
                                        selected = roleFilter == key,
                                        onClick = { roleFilter = key },
                                    )
                                }
                        }
                    }
                }
                current.roles
                    .filter { role ->
                        roleFilter == "all" || role.role?.equals(roleFilter, ignoreCase = true) == true
                    }
                    .forEach { role ->
                    item(key = "role-${role.animeMalId}-${role.characterName}") {
                        PersonRoleRow(
                            role = role,
                            anime = animeByMal[role.animeMalId],
                            onOpen = {
                                val mapped = animeByMal[role.animeMalId]
                                if (mapped != null) onOpenAnime(mapped)
                                else onOpenMalTitle(role.animeMalId)
                            },
                        )
                    }
                }
                if (current.staffRoles.isNotEmpty()) {
                    item(key = "person-staff-head") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            KittySectionHeading(
                                "Staff work · ${current.staffRoles.size}",
                                padded = false,
                            )
                        }
                    }
                    current.staffRoles.forEach { staff ->
                        item(key = "staff-${staff.animeMalId}-${staff.position}") {
                            PersonStaffRow(
                                staff = staff,
                                anime = animeByMal[staff.animeMalId],
                                onOpen = {
                                    val mapped = animeByMal[staff.animeMalId]
                                    if (mapped != null) onOpenAnime(mapped)
                                    else onOpenMalTitle(staff.animeMalId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonRoleRow(
    role: TenraiVoiceRole,
    anime: AnimeSummary?,
    onOpen: () -> Unit,
) {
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
            url = anime?.coverImageUrl ?: role.animeImageUrl,
            contentDescription = null,
            widthPx = 180,
            heightPx = 260,
            modifier = Modifier
                .width(54.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                anime?.title ?: role.animeTitle,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (role.characterName.isNotBlank()) {
                Text(
                    "as ${role.characterName}",
                    color = palette.muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            role.role?.let { label ->
                Text(
                    label,
                    color = palette.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        role.characterImageUrl?.let { url ->
            Spacer(Modifier.width(8.dp))
            KittyImage(
                url = url,
                contentDescription = role.characterName,
                widthPx = 120,
                heightPx = 120,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
private fun PersonStaffRow(
    staff: TenraiStaffRole,
    anime: AnimeSummary?,
    onOpen: () -> Unit,
) {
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
            url = anime?.coverImageUrl ?: staff.animeImageUrl,
            contentDescription = null,
            widthPx = 180,
            heightPx = 260,
            modifier = Modifier
                .width(54.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                anime?.title ?: staff.animeTitle,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                staff.position,
                color = palette.accent,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
internal fun PeopleSearchPage(
    onBack: () -> Unit,
    onOpenPerson: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TenraiPersonSummary>>(emptyList()) }
    var top by remember { mutableStateOf<List<TenraiPersonSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        top = runCatching { TenraiPeople.top(28) }.getOrDefault(emptyList())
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
        results = runCatching { TenraiPeople.search(q) }.getOrDefault(emptyList())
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
                item(key = "people-loading") {
                    Text(
                        "Searching…",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else if (searched && results.isEmpty()) {
                item(key = "people-empty") {
                    Text(
                        "No voice actors matched.",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else if (!searched) {
                if (top.isNotEmpty()) {
                    item(key = "people-top-head") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            KittySectionHeading("Top voice actors", padded = false)
                        }
                    }
                    items(top, key = { "top-${it.malId}" }) { person ->
                        PersonResultRow(person) { onOpenPerson(person.malId) }
                    }
                }
            } else {
                items(results, key = { it.malId }) { person ->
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
