package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyGreen

/*
 * Library chrome measured from spec-v2/library.jpg (720px render = 360dp):
 * 12dp gutter, "Library" 32sp Bold over a 15sp #A1A1A1 count line, 26dp
 * status pills (white when active, #292929 outline otherwise), two 30dp
 * square tools (sort/filter, grid) at the right end of the pill row.
 */

internal val LibraryGutter = 12.dp

/** "24 titles · 3 downloads". Downloads drop out when there are none. */
internal fun librarySubtitle(titles: Int, downloads: Int): String {
    val head = if (titles == 1) "1 title" else "$titles titles"
    return when {
        downloads <= 0 -> head
        downloads == 1 -> "$head · 1 download"
        else -> "$head · $downloads downloads"
    }
}

/**
 * "New episode" on a library row: AniList's next airing episode (or a
 * finished show's total) says more has aired than the list progress.
 */
internal fun libraryHasNewEpisode(progress: Int, nextAiringEpisode: Int?, status: String?, total: Int?): Boolean {
    if (progress <= 0) return false
    // Only airing shows carry a next episode; finished shows never read "new".
    val next = nextAiringEpisode?.takeIf { it > 0 } ?: return false
    if (status != null && !status.equals("RELEASING", ignoreCase = true)) return false
    val aired = next - 1
    return aired > progress && (total == null || progress < total)
}

/** Spec pill names. AniList's "Plan to Watch" reads "Planning". */
internal fun libraryTabLabel(tab: String): String = when (tab) {
    "Plan to Watch" -> "Planning"
    else -> tab
}

@Composable
internal fun LibraryHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(start = LibraryGutter, end = LibraryGutter, top = 10.dp)) {
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.6).sp,
            maxLines = 1,
        )
        Text(
            subtitle,
            color = Color(0xFFA1A1A1),
            fontSize = 15.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
internal fun LibraryTabPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .height(30.dp)
            .spacePress(onClick)
            .clip(shape)
            .background(if (selected) Color.White else Color.Transparent)
            .border(1.dp, if (selected) Color.White else Color(0xFF292929), shape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color(0xFF080808) else Color.White,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 14.sp,
            maxLines = 1,
        )
    }
}

/**
 * 30dp square tool with a 6dp radius and #292929 outline. A small green dot
 * marks a non-default state (filter applied, grid on).
 */
@Composable
internal fun LibraryToolButton(
    contentDescription: String,
    onClick: () -> Unit,
    marked: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .size(30.dp)
            .spacePress(onClick)
            .clip(shape)
            .background(Color(0xFF101010))
            .border(1.dp, Color(0xFF292929), shape)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (marked) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(KittyGreen),
            )
        }
    }
}

/** 40dp field like Rooms search; shown when filtering by title. */
@Composable
internal fun LibraryFilterField(
    query: String,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Filter library",
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LibraryGutter)
            .height(40.dp)
            .clip(shape)
            .background(Color(0xFF101010))
            .border(1.dp, Color(0xFF292929), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = Color(0xFF707070),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, color = Color(0xFF707070), fontSize = 14.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(Color.White),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = placeholder },
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .spacePress { onQuery("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Clear library filter",
                    tint = Color(0xFFA1A1A1),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * library.jpg empty tab: a flat #101010 card, bookmark-plus glyph on the
 * left, "Nothing planned yet" 16sp SemiBold and an outlined 13sp pill.
 */
@Composable
internal fun LibraryEmptyCard(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    body: String? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LibraryGutter)
            .clip(shape)
            .background(Color(0xFF101010))
            .border(1.dp, Color(0xFF1C1C1C), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            androidx.compose.material.icons.Icons.Outlined.BookmarkAdd,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.width(26.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 21.sp,
            )
            if (!body.isNullOrBlank()) {
                Text(
                    body,
                    color = Color(0xFFA1A1A1),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (actionLabel != null && onAction != null) {
                val pill = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .height(28.dp)
                        .spacePress(onAction)
                        .clip(pill)
                        .border(1.dp, Color(0xFF707070), pill)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(actionLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
