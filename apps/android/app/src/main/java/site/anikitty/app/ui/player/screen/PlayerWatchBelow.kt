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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    val total = totalEpisodes.coerceAtLeast(1)
    val meta = listOfNotNull(
        if (isMovie) "Movie" else "of $total",
        minutesLeft?.takeIf { it >= 0 }?.let { "${it}m left" },
        watchedThrough.takeIf { it > 0 }?.let { "through $it" },
    ).joinToString(" · ")
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.page)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "now", contentType = "now") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isMovie) {
                        Text(
                            "EP $episode",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        title,
                        color = palette.text,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        letterSpacing = (-0.4).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (isMovie) 0.dp else 10.dp),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        meta,
                        color = palette.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Fullscreen",
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .spacePress(onExpandTheater)
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                    )
                }
                if (!isMovie && positionFraction.isFinite() && positionFraction > 0.02f) {
                    val track = RoundedCornerShape(999.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .height(4.dp)
                            .clip(track)
                            .background(Color.Black)
                            .border(0.5.dp, Color.White.copy(alpha = 0.16f), track),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(positionFraction.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(Color.White),
                        )
                    }
                }
            }
        }
        item(key = "episodes", contentType = "episodes") {
            if (isMovie || onPickEpisode == null) {
                Text(
                    "No episode list for this title.",
                    color = palette.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                EpisodeSelectorPanel(
                    episode = episode,
                    totalEpisodes = total,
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
                    showNowPlaying = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(key = "comments", contentType = "comments") {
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
