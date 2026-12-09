package site.anikitty.app.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono

/*
 * Library chrome from the UI v3 render (04-library.png): 16dp gutter,
 * "Library" 24sp/800 over a 10.5sp count line with the sort and grid tools
 * on the title row, 29dp status pills inside a 48dp touch target (solid white
 * when active, #292929 outline over a 2% white wash otherwise) and a dashed
 * empty-state card.
 */

internal val LibraryGutter = 16.dp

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
internal fun LibraryHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    /** UI v3 puts the sort and grid tools on the title row; null keeps the plain header. */
    actions: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.padding(start = LibraryGutter, end = LibraryGutter, top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                color = KittyMono.White,
                fontWeight = FontWeight(800),
                fontSize = 24.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.9).sp,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (actions != null) {
                actions()
            }
        }
        Text(
            subtitle,
            color = KittyMono.Silver,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight(600),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
internal fun LibraryTabPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    // UI v3: a 29dp pill drawn inside a 48dp touch target.
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .spacePress(onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(29.dp)
                .clip(shape)
                .background(
                    if (selected) KittyMono.White else KittyMono.White.copy(alpha = 0.02f),
                )
                .border(1.dp, if (selected) KittyMono.White else KittyMono.Line, shape)
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = if (selected) KittyMono.Black else KittyMono.Silver,
                fontWeight = FontWeight(600),
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

/**
 * Header tool: a bare 19dp glyph inside a 48dp touch target (UI v3 draws no
 * plate). A small green dot still marks a non-default state (filter applied,
 * grid on).
 */
@Composable
internal fun LibraryToolButton(
    contentDescription: String,
    onClick: () -> Unit,
    marked: Boolean = false,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .spacePress(onClick)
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
                    .padding(11.dp)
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
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LibraryGutter)
            .height(40.dp)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = KittyMono.Ash,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, color = KittyMono.Ash, fontSize = 13.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                textStyle = TextStyle(color = KittyMono.White, fontSize = 13.sp),
                cursorBrush = SolidColor(KittyMono.White),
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
                    tint = KittyMono.Silver,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * UI v3 empty tab: a centred card on a 1dp dashed #292929 edge, 12.5sp/650
 * title, a 10.5sp Ash line and an outlined 30dp pill.
 */
@Composable
internal fun LibraryEmptyCard(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    body: String? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LibraryGutter)
            .clip(shape)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawRoundRect(
                    color = KittyMono.Line,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
                            0f,
                        ),
                    ),
                )
            }
            .padding(13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            color = KittyMono.White,
            fontWeight = FontWeight(650),
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
        )
        if (!body.isNullOrBlank()) {
            Text(
                body,
                color = KittyMono.Ash,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (actionLabel != null && onAction != null) {
            // 30dp pill centred in a 48dp touch target: 1dp + 9dp puts it 10dp under the body.
            Box(
                modifier = Modifier
                    .padding(top = 1.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .spacePress(onAction),
                contentAlignment = Alignment.Center,
            ) {
                val pill = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(pill)
                        .border(1.dp, KittyMono.Line, pill)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        actionLabel,
                        color = KittyMono.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight(600),
                    )
                }
            }
        }
    }
}
