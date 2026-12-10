package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.ActivityDto
import site.anikitty.app.data.account.GenreCountDto
import site.anikitty.app.ui.components.KittyBottomSheet
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittyType
import java.time.Duration
import java.time.OffsetDateTime
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.userFailure

private const val PROFILE_PREFS = "anifuse_profile"
private const val KEY_SHARE_GENRES = "share_genres"

/**
 * Your AniFuse community profile: top genres (from your own AniList stats,
 * read on the phone) and your recent public activity from the backend.
 *
 * Genres stay private until "Share" is on; only then are the names + counts
 * sent to `/v1/me/profile-summary` and shown on `/v1/users/{you}`. Turning
 * it off clears them server-side. Activity visibility is the backend's
 * `activity_public` flag (comments / forum / room messages are public
 * anyway; this only controls the combined feed).
 */
@Composable
internal fun ProfileCommunityCard(
    accountStore: AccountStore,
    accountApi: AccountApi,
    /** Reads (genre, count) from AniList; null when AniList is not linked. */
    loadGenres: (suspend () -> List<Pair<String, Int>>)?,
    modifier: Modifier = Modifier,
) {
    val username = accountStore.username?.takeIf { it.isNotBlank() } ?: return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var share by remember { mutableStateOf(prefs.getBoolean(KEY_SHARE_GENRES, false)) }
    var genres by remember { mutableStateOf<List<GenreCountDto>>(emptyList()) }
    var activity by remember { mutableStateOf<List<ActivityDto>?>(null) }
    var activityPublic by remember { mutableStateOf<Boolean?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    // The full feed behind the row below; loaded only when the row is opened.
    var feedOpen by remember { mutableStateOf(false) }
    var feed by remember { mutableStateOf<List<ActivityDto>?>(null) }
    var feedNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedOpen, username) {
        if (!feedOpen) return@LaunchedEffect
        feed = null
        feedNote = null
        val token = accountStore.sessionToken
        feed = runCatchingCancellable { accountApi.activity(username, token, limit = 30) }
            .getOrElse { failure ->
                feedNote = userFailure(failure, "Could not load the activity")
                emptyList()
            }
    }

    LaunchedEffect(username, loadGenres != null) {
        val local = loadGenres?.let { load -> runCatching { load() }.getOrNull() }
            ?.map { (name, count) -> GenreCountDto(name, count) }
        val profile = runCatchingCancellable { accountApi.publicProfile(username) }.getOrNull()
        activityPublic = profile?.activityPublic
        genres = local ?: profile?.topGenres.orEmpty()
        val token = accountStore.sessionToken
        if (share && !token.isNullOrBlank() && !local.isNullOrEmpty() && local != profile?.topGenres) {
            runCatchingCancellable { accountApi.putProfileSummary(token, local) }
        }
        activity = runCatchingCancellable { accountApi.activity(username, token, limit = 8) }.getOrElse { emptyList() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(KittyRadius.sm))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(KittyRadius.sm))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "TOP GENRES",
                style = KittyType.label,
                color = KittyMono.Ash,
            )
            Spacer(Modifier.weight(1f))
            HairlinePill(if (share) "Shared" else "Private", selected = share) {
                val token = accountStore.sessionToken ?: return@HairlinePill
                val next = !share
                scope.launch {
                    runCatchingCancellable {
                        accountApi.putProfileSummary(token, if (next) genres else emptyList())
                    }.onSuccess {
                        share = next
                        prefs.edit().putBoolean(KEY_SHARE_GENRES, next).apply()
                        note = if (next) "Genres show on your public profile" else "Genres removed from your profile"
                    }.onFailure { note = userFailure(it, "Could not update") }
                }
            }
        }
        if (genres.isEmpty()) {
            Text(
                if (loadGenres == null) "Genre stats need a connected list." else "No genre stats yet.",
                style = KittyType.bodySmall,
                color = KittyMono.Ash,
            )
        } else {
            // UI v3 genre rows: name left, share right, 3dp grey bar on a Graphite track.
            val total = genres.sumOf { it.count }.coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                genres.forEach { g ->
                    val fraction = (g.count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                g.name,
                                style = KittyType.button,
                                color = KittyMono.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${Math.round(fraction * 100f)}%",
                                style = KittyType.meta,
                                color = KittyMono.Ash,
                                maxLines = 1,
                            )
                        }
                        Box(
                            Modifier
                                .padding(top = 5.dp)
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(KittyMono.Graphite),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                                    .height(3.dp)
                                    .background(Color(0xFF6F6F6F)),
                            )
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "ACTIVITY",
                style = KittyType.label,
                color = KittyMono.Ash,
            )
            Spacer(Modifier.weight(1f))
            activityPublic?.let { isPublic ->
                HairlinePill(if (isPublic) "Public" else "Only you", selected = isPublic) {
                    val token = accountStore.sessionToken ?: return@HairlinePill
                    scope.launch {
                        runCatchingCancellable { accountApi.putProfileSummary(token, null, activityPublic = !isPublic) }
                            .onSuccess { activityPublic = !isPublic }
                            .onFailure { note = userFailure(it, "Could not update") }
                    }
                }
            }
        }
        val rows = activity
        when {
            rows == null -> Text("Loading…", style = KittyType.bodySmall, color = KittyMono.Ash)
            rows.isEmpty() -> Text("Nothing yet — comments, forum posts and room messages show here.", style = KittyType.bodySmall, color = KittyMono.Ash)
            else -> rows.forEach { item -> ActivityRow(item) }
        }
        // The row that opens the whole public feed, not just the few rows above.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .spacePress { feedOpen = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Recent public activity", style = KittyType.button, color = KittyMono.White)
                Text(
                    "Every comment, forum post and room message",
                    style = KittyType.meta,
                    color = KittyMono.Ash,
                )
            }
            Icon(V3Icons.ChevronRight, contentDescription = null, tint = KittyMono.Ash, modifier = Modifier.size(20.dp))
        }
        note?.let { Text(it, style = KittyType.caption, color = KittyMono.Ash) }
    }

    if (feedOpen) {
        KittyBottomSheet(title = "Recent activity", onDismiss = { feedOpen = false }) {
            val all = feed
            when {
                all == null -> Text("Loading…", style = KittyType.bodySmall, color = KittyMono.Ash)
                all.isEmpty() -> Text(
                    "Nothing yet — comments, forum posts and room messages show here.",
                    style = KittyType.bodySmall,
                    color = KittyMono.Ash,
                )
                else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                    items(all, key = { "${it.type}-${it.id}" }) { item -> ActivityRow(item) }
                }
            }
            feedNote?.let { Text(it, style = KittyType.caption, color = KittyMono.Ash) }
        }
    }
}

@Composable
private fun ActivityRow(item: ActivityDto) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                activityLabel(item),
                style = KittyType.button,
                color = KittyMono.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(activityAge(item.createdAt), style = KittyType.meta, color = KittyMono.Ash)
        }
        val body = when {
            item.spoiler -> "Spoiler"
            item.body.isNotBlank() -> item.body
            else -> item.title.orEmpty()
        }
        if (body.isNotBlank()) {
            Text(
                body,
                style = KittyType.meta,
                color = KittyMono.Ash,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

internal fun activityLabel(item: ActivityDto): String = when (item.type) {
    "comment" -> "Comment" + (item.episode?.let { " · EP $it" } ?: "")
    "reply" -> "Reply" + (item.episode?.let { " · EP $it" } ?: "")
    "forum_post" -> "Forum" + (item.title?.let { " · $it" } ?: "")
    "room_message" -> "Room · " + (item.roomName ?: item.roomId ?: "chat")
    else -> item.type.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

private fun activityAge(raw: String): String {
    val t = runCatching { OffsetDateTime.parse(raw) }.getOrNull() ?: return ""
    val m = Duration.between(t, OffsetDateTime.now()).toMinutes()
    return when {
        m < 1 -> "now"
        m < 60 -> "${m}m"
        m < 60 * 24 -> "${m / 60}h"
        else -> "${m / (60 * 24)}d"
    }
}

/**
 * UI v3 chip pill: 11sp/600, solid white when selected, otherwise a 1dp #292929
 * outline over a 2% white wash. Clickable pills keep a 48dp tap target.
 */
@Composable
private fun HairlinePill(label: String, selected: Boolean, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(KittyRadius.pill)
    Box(
        modifier = Modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .spacePress { onClick() }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = KittyType.chip,
            color = if (selected) KittyMono.Black else KittyMono.White,
            maxLines = 1,
            modifier = Modifier
                .clip(shape)
                .background(if (selected) KittyMono.White else Color.White.copy(alpha = 0.02f))
                .border(1.dp, if (selected) KittyMono.White else KittyMono.Line, shape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}
