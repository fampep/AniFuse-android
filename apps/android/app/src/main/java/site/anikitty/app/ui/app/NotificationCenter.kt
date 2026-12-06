// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import site.anikitty.app.data.download.EpisodeDownloadEntity
import java.util.concurrent.TimeUnit
import site.anikitty.app.AnikittyApp
import site.anikitty.app.BuildConfig
import site.anikitty.app.data.anilist.AniListClient
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.download.LaneCandidate
import site.anikitty.app.data.download.downloadAhead
import site.anikitty.app.data.download.downloadShelfSubtitle
import site.anikitty.app.data.servers.PlaybackHostHealth
import site.anikitty.app.data.local.WatchHistoryEntity
import site.anikitty.app.ui.components.KittyEmptyState
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.components.stageArrive
import site.anikitty.app.data.updates.AppReleaseClient
import site.anikitty.app.data.updates.BuildChannelStore
import site.anikitty.app.data.updates.channelBuild
import site.anikitty.app.data.updates.isNewerAppBuild
import site.anikitty.app.data.updates.selectedBuildChannel
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.ShimmerBox
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittyPageBrush
import site.anikitty.app.ui.theme.LookState
import site.anikitty.app.data.net.runCatchingCancellable

private val inboxHttp: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(4, TimeUnit.SECONDS)
        .build()
}

private const val PREFS = "anifuse_inbox"
private const val KEY_READ = "read"
private const val KEY_CLEARED = "cleared"

internal data class InboxNote(
    val id: String,
    val title: String,
    val body: String,
    val anime: AnimeSummary? = null,
    val episode: Int? = null,
)

/**
 * Saved episodes already on the phone. The id ignores progress ticks so
 * mark-read and clear survive the next download write.
 */
internal fun downloadInboxNotes(
    rows: List<EpisodeDownloadEntity>,
    playingHost: String? = null,
): List<InboxNote> {
    val lane = rows.filter { it.phase == "QUEUED" || it.phase == "RUNNING" }.map { row ->
        LaneCandidate(row.anilistId, row.episode, row.url, row.updatedAtEpochMs)
    }
    return rows.map { row ->
        val state = downloadShelfSubtitle(
            episode = row.episode,
            phase = row.phase,
            percent = row.progressPercent,
            error = row.error,
            url = row.url,
            playingHost = playingHost,
            ahead = downloadAhead(row.updatedAtEpochMs, row.anilistId, row.episode, lane),
        ).substringAfter(" · ")
        InboxNote(
            id = "dl-${row.anilistId}-${row.episode}",
            title = row.title.ifBlank { "Episode ${row.episode}" },
            body = "Episode ${row.episode} · $state",
        )
    }
}

internal suspend fun localInboxNotes(context: Context): List<InboxNote> = withContext(Dispatchers.IO) {
    val rows = runCatching {
        (context.applicationContext as AnikittyApp).database.episodeDownloadDao().recent()
    }.getOrDefault(emptyList())
    downloadInboxNotes(rows, PlaybackHostHealth.playingHost())
}

/**
 * Network notes only. Airing and the release check run together and each
 * gives up quickly, so a dead CDN or a rate limit cannot hold the list.
 */
/**
 * Drop airing noise for episodes already finished.
 * [completedThrough] is [WatchHistoryEntity.episodesFinished] — AniList
 * progress / finished count. Catalog seeds finish at 0 so premieres still ping.
 */
internal fun airingInboxKeep(scheduleEpisode: Int, completedThrough: Int): Boolean =
    scheduleEpisode > completedThrough.coerceAtLeast(0)

internal suspend fun remoteInboxNotes(
    context: Context,
    aniList: AniListClient,
    history: List<WatchHistoryEntity>,
): List<InboxNote> = coroutineScope {
    val followed = history.map { it.anilistId }.toSet()
    val finishedById = history.associate { it.anilistId to it.episodesFinished() }
    val airing = async {
        if (followed.isEmpty()) {
            emptyList()
        } else {
            withTimeoutOrNull(6_000) {
                val now = System.currentTimeMillis() / 1000L
                runCatchingCancellable {
                    aniList.airingSchedule(
                        now - 3L * 24 * 60 * 60,
                        now + 2L * 24 * 60 * 60,
                        newestFirst = true,
                    )
                }.getOrDefault(emptyList())
                    .filter { it.anime.id in followed }
                    .filter { slot ->
                        airingInboxKeep(
                            scheduleEpisode = slot.episode,
                            completedThrough = finishedById[slot.anime.id] ?: 0,
                        )
                    }
                    .take(12)
                    .map { slot ->
                        InboxNote(
                            id = "air-${slot.anime.id}-${slot.episode}",
                            title = slot.anime.title,
                            body = "Episode ${slot.episode} is on the airing schedule",
                            anime = slot.anime,
                            episode = slot.episode,
                        )
                    }
            }.orEmpty()
        }
    }
    val build = async {
        withTimeoutOrNull(4_000) {
            runCatchingCancellable {
                val releases = AppReleaseClient(inboxHttp).load()
                val installed = BuildConfig.VERSION_NAME
                val channel = selectedBuildChannel(BuildChannelStore(context).get(), installed)
                val remote = channelBuild(channel, releases)
                if (remote != null && isNewerAppBuild(remote.versionName, installed)) {
                    listOf(
                        InboxNote(
                            id = "build-${remote.versionName}",
                            title = "AniFuse ${remote.versionName}",
                            body = "A newer build is published. Open About to install it.",
                        ),
                    )
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
        }.orEmpty()
    }
    airing.await() + build.await()
}

@Composable
internal fun NotificationCenter(
    aniList: AniListClient,
    history: List<WatchHistoryEntity>,
    onBack: () -> Unit,
    onOpen: (AnimeSummary, Int?) -> Unit,
    accountApi: site.anikitty.app.data.account.AccountApi? = null,
    accountToken: String? = null,
) {
    val context = LocalContext.current
    val palette = LocalKittyPalette.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var notes by remember { mutableStateOf<List<InboxNote>?>(null) }
    var read by remember { mutableStateOf(prefs.getStringSet(KEY_READ, emptySet()).orEmpty()) }
    var cleared by remember { mutableStateOf(prefs.getStringSet(KEY_CLEARED, emptySet()).orEmpty()) }

    val historyKey = remember(history) {
        history.map { it.anilistId }.distinct().sorted().joinToString(",")
    }
    LaunchedEffect(historyKey) {
        val local = localInboxNotes(context)
        notes = local
        val remote = runCatchingCancellable { remoteInboxNotes(context, aniList, history) }.getOrDefault(emptyList())
        notes = local + remote
    }

    fun persist(nextRead: Set<String>, nextCleared: Set<String>) {
        read = nextRead
        cleared = nextCleared
        prefs.edit()
            .putStringSet(KEY_READ, nextRead)
            .putStringSet(KEY_CLEARED, nextCleared)
            .apply()
    }

    val visible = notes.orEmpty().filter { it.id !in cleared }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(kittyPageBrush(LookState.look != "amoled")),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // SpaceHeaderChrome cluster — same floating grammar as Home / Discover / Search.
            SpaceHeaderChrome {
                SpaceChromeIcon(onClick = onBack, size = 40.dp) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    "INBOX",
                    color = palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.8.sp,
                )
                Text(
                    "Notifications",
                    color = palette.text,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    letterSpacing = (-0.6).sp,
                )
            }
            val canMark = visible.any { it.id !in read }
            val canClear = visible.isNotEmpty()
            SpaceHeaderChrome {
                SpaceChromeAction(
                    "Mark read",
                    onClick = { persist(read + visible.map { it.id }, cleared) },
                    enabled = canMark,
                )
                SpaceChromeAction(
                    "Clear",
                    onClick = { persist(read, cleared + visible.map { it.id }) },
                    enabled = canClear,
                )
            }
        }
        if (accountApi != null) {
            // Latest team post on top; the full list lives in Settings → Team news.
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                AnnouncementsFeed(
                    accountApi = accountApi,
                    token = accountToken,
                    isAdmin = false,
                    limit = 1,
                    header = "TEAM NEWS",
                )
            }
        }
        when {
            notes == null -> {
                ShimmerBox(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                        .height(88.dp),
                )
            }
            visible.isEmpty() -> {
                KittyEmptyState(
                    title = "You're all caught up",
                    body = "New episodes for shows you follow, finished downloads, and app updates show up here.",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 36.dp),
                )
            }
            else -> {
                val groupedPrefixes = listOf("air-", "dl-", "build-")
                val otherNotes = visible.filterNot { note ->
                    groupedPrefixes.any { note.id.startsWith(it) }
                }
                val groups = listOf(
                    "New episodes" to visible.filter { it.id.startsWith("air-") },
                    "Downloads" to visible.filter { it.id.startsWith("dl-") },
                    "App updates" to visible.filter { it.id.startsWith("build-") },
                ).filter { it.second.isNotEmpty() } +
                    if (otherNotes.isNotEmpty()) listOf("More" to otherNotes) else emptyList()
                LazyColumn(
                    modifier = Modifier.stageArrive(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    groups.forEach { (label, notes) ->
                        item(key = "header-$label") {
                            InboxSectionHeader(
                                label = label,
                                count = notes.size,
                                unread = notes.count { it.id !in read },
                            )
                        }
                        items(notes.distinctBy { it.id }, key = { it.id }) { note ->
                            val unread = note.id !in read
                            Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .kittyFloatingChrome(
                                    shape = RoundedCornerShape(22.dp),
                                    elevation = if (unread) 14.dp else 8.dp,
                                )
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (unread) 0.12f else 0.05f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .spacePress {
                                    persist(read + note.id, cleared)
                                    note.anime?.let { onOpen(it, note.episode) }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .width(3.dp)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (unread) Color.White else Color.Transparent),
                            )
                            val cover = note.anime?.coverImageUrl
                            if (!cover.isNullOrBlank()) {
                                KittyImage(
                                    url = cover,
                                    contentDescription = null,
                                    widthPx = 126,
                                    heightPx = 174,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .size(width = 42.dp, height = 58.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    note.title,
                                    color = if (unread) palette.text else palette.muted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    note.body,
                                    color = palette.muted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun InboxSectionHeader(label: String, count: Int, unread: Int) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(),
            color = palette.muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
            modifier = Modifier.weight(1f).sectionHeading(),
        )
        Text(
            if (unread > 0) "$unread new · $count" else "$count",
            color = palette.faint,
            fontSize = 11.sp,
        )
    }
}
