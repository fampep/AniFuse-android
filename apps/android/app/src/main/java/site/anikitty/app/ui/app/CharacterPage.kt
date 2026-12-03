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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.tenrai.TenraiCharacterFull
import site.anikitty.app.data.tenrai.TenraiCharacters
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.KittySectionHeading
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome

/** Full MAL character profile: bio, animeography and every credited voice actor. */
@Composable
internal fun CharacterPage(
    malId: Int,
    aniList: AniListClient,
    onBack: () -> Unit,
    onOpenAnime: (AnimeSummary) -> Unit,
    onOpenMalTitle: (Int) -> Unit,
    onOpenPerson: (Int) -> Unit,
) {
    val palette = LocalKittyPalette.current
    var character by remember(malId) { mutableStateOf<TenraiCharacterFull?>(null) }
    var animeByMal by remember(malId) { mutableStateOf<Map<Int, AnimeSummary>>(emptyMap()) }
    var loading by remember(malId) { mutableStateOf(true) }

    LaunchedEffect(malId) {
        loading = true
        val loaded = runCatching { TenraiCharacters.full(malId) }.getOrNull()
        character = loaded
        if (loaded != null) {
            val mapped = runCatching {
                aniList.mediaByMalIds(loaded.animeography.map { it.animeMalId })
            }.getOrDefault(emptyList())
            animeByMal = mapped.associateBy { it.malId ?: 0 }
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
            item(key = "character-bar") {
                CharacterTopBar(title = character?.name ?: "Character", onBack = onBack)
            }
            val current = character
            if (loading && current == null) {
                item(key = "character-loading") {
                    Text(
                        "Loading character…",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else if (current == null) {
                item(key = "character-empty") {
                    Text(
                        "Couldn't load this character.",
                        color = palette.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                item(key = "character-hero") {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KittyImage(
                            url = current.imageUrl,
                            contentDescription = current.name,
                            widthPx = 240,
                            heightPx = 360,
                            modifier = Modifier
                                .width(92.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, palette.text.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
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
                            current.kanji?.let { kanji ->
                                Text(
                                    kanji,
                                    color = palette.muted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            if (current.nicknames.isNotEmpty()) {
                                Text(
                                    current.nicknames.take(3).joinToString(" · "),
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            current.favorites?.let { favorites ->
                                Text(
                                    "★ ${compactCharacterCount(favorites)} favorites",
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
                current.about?.let { about ->
                    item(key = "character-about") {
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
                if (current.animeography.isNotEmpty()) {
                    item(key = "character-anime-head") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            KittySectionHeading(
                                "Animeography · ${current.animeography.size}",
                                padded = false,
                            )
                        }
                    }
                    items(current.animeography, key = { "anime-${it.animeMalId}-${it.role}" }) { role ->
                        val mapped = animeByMal[role.animeMalId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 3.dp)
                                .kittyFloatingChrome(shape = RoundedCornerShape(14.dp), elevation = 0.dp)
                                .clickable {
                                    if (mapped != null) onOpenAnime(mapped)
                                    else onOpenMalTitle(role.animeMalId)
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KittyImage(
                                url = mapped?.coverImageUrl ?: role.animeImageUrl,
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
                                    mapped?.title ?: role.animeTitle,
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (role.role.isNotBlank()) {
                                    Text(
                                        role.role,
                                        color = palette.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (current.voices.isNotEmpty()) {
                    item(key = "character-voices-head") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            KittySectionHeading(
                                "Voice actors · ${current.voices.size}",
                                padded = false,
                            )
                        }
                    }
                    items(current.voices, key = { "va-${it.personMalId}-${it.animeTitle}" }) { va ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 3.dp)
                                .kittyFloatingChrome(shape = RoundedCornerShape(14.dp), elevation = 0.dp)
                                .clickable { onOpenPerson(va.personMalId) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.text.copy(alpha = 0.07f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    va.personName.take(1).uppercase(),
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    va.personName,
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOfNotNull(
                                        va.language.takeIf { it.isNotBlank() },
                                        va.animeTitle,
                                    ).joinToString("  ·  "),
                                    color = palette.muted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterTopBar(title: String, onBack: () -> Unit) {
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

private fun compactCharacterCount(value: Int): String = when {
    value >= 1_000_000 -> "${value / 1_000_000}M"
    value >= 1_000 -> "${value / 1_000}K"
    else -> value.toString()
}
