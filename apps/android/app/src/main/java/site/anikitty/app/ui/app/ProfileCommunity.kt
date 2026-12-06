package site.anikitty.app.ui.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import site.anikitty.app.data.account.AccountApi
import site.anikitty.app.data.account.AccountStore
import site.anikitty.app.data.account.ActivityDto
import site.anikitty.app.data.account.GenreCountDto
import site.anikitty.app.ui.theme.KittyMono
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
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "TOP GENRES",
                color = KittyMono.Silver,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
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
                color = KittyMono.Ash,
                fontSize = 13.sp,
            )
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                genres.forEach { g ->
                    HairlinePill(if (g.count > 0) "${g.name} ${g.count}" else g.name, selected = false, onClick = null)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "ACTIVITY",
                color = KittyMono.Silver,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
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
            rows == null -> Text("Loading…", color = KittyMono.Ash, fontSize = 13.sp)
            rows.isEmpty() -> Text("Nothing yet — comments, forum posts and room messages show here.", color = KittyMono.Ash, fontSize = 13.sp)
            else -> rows.forEach { item -> ActivityRow(item) }
        }
        note?.let { Text(it, color = KittyMono.Ash, fontSize = 12.sp) }
    }
}

@Composable
private fun ActivityRow(item: ActivityDto) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(activityLabel(item), color = KittyMono.Silver, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(activityAge(item.createdAt), color = KittyMono.Ash, fontSize = 12.sp)
        }
        val body = when {
            item.spoiler -> "Spoiler"
            item.body.isNotBlank() -> item.body
            else -> item.title.orEmpty()
        }
        if (body.isNotBlank()) {
            Text(body, color = KittyMono.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun HairlinePill(label: String, selected: Boolean, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        label,
        color = if (selected) KittyMono.Black else KittyMono.White,
        fontSize = 13.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) KittyMono.White else KittyMono.Black)
            .border(1.dp, KittyMono.Line, shape)
            .then(if (onClick != null) Modifier.spacePress { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}
