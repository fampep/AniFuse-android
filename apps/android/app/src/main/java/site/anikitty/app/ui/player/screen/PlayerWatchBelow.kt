// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.AccountSync
import site.anikitty.app.ui.app.CommentsSection
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyGlassRail

/**
 * Portrait watch shelf under the 16:9 stage — episode picker + episode comments.
 */
@Composable
internal fun PlayerWatchBelow(
    title: String,
    episode: Int,
    totalEpisodes: Int,
    watchedThrough: Int,
    positionFraction: Float,
    slides: List<EpisodeSlide>,
    fallbackArt: String?,
    minutesLeft: Int?,
    anilistId: Int,
    isMovie: Boolean,
    accountStore: AccountStore?,
    accountApi: AccountApi?,
    accountSync: AccountSync?,
    onPickEpisode: ((Int) -> Unit)?,
    onToggleWatched: ((Int) -> Unit)?,
    onExpandTheater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var tab by rememberSaveable { mutableStateOf("episodes") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.page)
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            isMovie -> "Movie"
                            else -> "Episode $episode of ${totalEpisodes.coerceAtLeast(1)}"
                        },
                        color = palette.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 0.dp)
                        .spacePress(onExpandTheater)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Fullscreen,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        "Fullscreen",
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }
            }
            if (!isMovie && positionFraction.isFinite() && positionFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.text.copy(alpha = 0.10f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(positionFraction.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(palette.text.copy(alpha = 0.62f)),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .kittyGlassRail(shape = RoundedCornerShape(14.dp), elevation = 0.dp)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WatchTab(
                label = "Episodes",
                selected = tab == "episodes",
                onClick = { tab = "episodes" },
                modifier = Modifier.weight(1f),
            )
            WatchTab(
                label = "Comments",
                selected = tab == "comments",
                onClick = { tab = "comments" },
                modifier = Modifier.weight(1f),
            )
        }

        when (tab) {
            "comments" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                ) {
                    item {
                        CommentsSection(
                            anilistId = anilistId.toLong(),
                            episode = episode.takeIf { !isMovie },
                            accountStore = accountStore,
                            accountApi = accountApi,
                            accountSync = accountSync,
                            preferEpisodeScope = true,
                        )
                    }
                }
            }
            else -> {
                if (isMovie || onPickEpisode == null) {
                    Text(
                        "No episode list for this title.",
                        color = palette.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    EpisodeSelectorPanel(
                        episode = episode,
                        totalEpisodes = totalEpisodes.coerceAtLeast(1),
                        watchedThrough = watchedThrough,
                        positionFraction = positionFraction,
                        slides = slides,
                        fallbackArt = fallbackArt,
                        minutesLeft = minutesLeft,
                        anilistId = anilistId,
                        onPick = { picked ->
                            if (picked != episode) onPickEpisode.invoke(picked)
                        },
                        onToggleWatched = onToggleWatched,
                        fillerEpisodes = remember(anilistId) {
                            site.anikitty.app.data.filler.FillerCatalog.fillerSet(context, anilistId)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(11.dp)
    Text(
        label,
        color = if (selected) palette.page else palette.text,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = modifier
            .clip(shape)
            .background(if (selected) palette.text else palette.page.copy(alpha = 0f))
            .then(
                if (selected) {
                    Modifier
                } else {
                    Modifier.border(0.5.dp, palette.text.copy(alpha = 0.08f), shape)
                },
            )
            .spacePress(onClick)
            .padding(vertical = 10.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
