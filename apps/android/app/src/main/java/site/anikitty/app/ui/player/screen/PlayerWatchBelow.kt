// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
    @Suppress("UNUSED_PARAMETER") onExpandTheater: () -> Unit,
    modifier: Modifier = Modifier,
    downloadLabel: String? = null,
    onDownload: (() -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val total = totalEpisodes.coerceAtLeast(1)
    // Spec: "Season 1 · Episode 5 · 24m". Season is never guessed (AniList
    // entries are per season); runtime comes from the episode metadata.
    val runtime = slides.firstOrNull { it.number == episode }?.runtimeMinutes?.takeIf { it > 0 }
    val facts = listOfNotNull(
        if (isMovie) "Movie" else "Episode $episode",
        runtime?.let { "${it}m" } ?: minutesLeft?.takeIf { it >= 0 }?.let { "${it}m left" },
    ).joinToString(" · ")
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.page)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "now", contentType = "now") {
            // Spec: big title, one quiet facts line, then outlined action pills.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
            ) {
                Text(
                    title,
                    color = palette.text,
                    style = site.anikitty.app.ui.theme.KittyType.heading.copy(
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    facts,
                    color = palette.muted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Row(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onDownload != null && !isMovie) {
                        WatchActionPill(
                            icon = Icons.Outlined.Download,
                            label = downloadLabel ?: "Download",
                            onClick = onDownload,
                        )
                    }
                    WatchActionPill(
                        icon = Icons.Outlined.Share,
                        label = "Share",
                        onClick = {
                            val link = "https://anilist.co/anime/$anilistId"
                            val text = if (isMovie) "$title — $link" else "$title · Episode $episode — $link"
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, "Share")) }
                        },
                    )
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

/** Outlined action pill under the watch title: #292929 hairline, white label, springs on press. */
@Composable
private fun WatchActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .spacePress(onClick)
            .clip(shape)
            .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Ash, shape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
