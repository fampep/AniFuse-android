// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.ExpandMore
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import site.anikitty.app.data.anilist.AnimeRelation
import site.anikitty.app.data.anilist.AnimeSummary
import site.anikitty.app.data.animethemes.AnimeThemeClip
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.components.HeroBanner
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyGreenSoft
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpace
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.kittySheetIn
import java.util.Locale

/*
 * Phone title page, tabbed: banner → poster beside title and stat pills →
 * one wide watch action → Overview / Episodes / Details / More dock, in
 * AniFuse's monochrome language: #080808 page, hairline #292929 cards with 6dp radius,
 * solid white pills, artwork as the only colour, green only for score,
 * progress and "airing".
 */

internal enum class TitleInfoTab(val label: String) {
    Overview("Overview"),
    Episodes("Episodes"),
    Details("Details"),
    More("More"),
}

private val InfoCard = RoundedCornerShape(KittyRadius.sm)
private val InfoPillShape = RoundedCornerShape(KittyRadius.pill)

/** Flat hairline card: #101010 fill, #292929 edge, 6dp radius. */
private fun Modifier.infoCard(selected: Boolean = false): Modifier = this
    .clip(InfoCard)
    .background(if (selected) KittyMono.Graphite else KittyMono.Coal)
    .border(1.dp, if (selected) KittyMono.White else KittyMono.Line, InfoCard)

@Immutable
internal data class InfoPill(val text: String, val kind: Kind = Kind.Plain) {
    enum class Kind { Plain, Score, Airing, Ended }
}

/** Score, season, format, episode count, runtime and status, only those the app really has. */
internal fun infoStatPills(
    detail: AnimeSummary,
    episodeCount: Int,
    runtimeMinutes: Int?,
    mal: site.anikitty.app.data.tenrai.TenraiAnime? = null,
): List<InfoPill> {
    val movie = detail.format.equals("MOVIE", true)
    // MAL first where it knows the field; AniList fills the rest.
    val score = (mal?.score ?: detail.malScore)?.let(::malScoreText) ?: detail.scoreLabel()
    val episodes = mal?.episodes ?: episodeCount.takeIf { it > 0 }
    val runtime = mal?.durationMinutes ?: runtimeMinutes
    return listOfNotNull(
        score?.let { InfoPill(it, InfoPill.Kind.Score) },
        (mal?.rank ?: detail.malRank)?.let { InfoPill("#$it") },
        (malSeasonLabel(mal) ?: detail.seasonLabel() ?: (detail.seasonYear ?: detail.startYear)?.toString())?.let { InfoPill(it) },
        infoFormatLabel(detail.format)?.let { InfoPill(it) },
        if (movie) null else episodes?.let { InfoPill(if (it == 1) "1 episode" else "$it episodes") },
        runtime?.takeIf { it > 0 }?.let { InfoPill(if (movie) "$it min" else "${it}m / ep") },
        malRatingShort(mal?.rating)?.let { InfoPill(it) },
        detail.statusLabel()?.let { label ->
            val live = detail.status.equals("RELEASING", true)
            InfoPill(label, if (live) InfoPill.Kind.Airing else InfoPill.Kind.Ended)
        },
    )
}

internal fun infoFormatLabel(format: String?): String? = when (format?.uppercase(Locale.US)) {
    null, "" -> null
    "TV" -> "TV"
    "TV_SHORT" -> "TV Short"
    "MOVIE" -> "Movie"
    "SPECIAL" -> "Special"
    "OVA" -> "OVA"
    "ONA" -> "ONA"
    "MUSIC" -> "Music"
    else -> format.orEmpty().lowercase(Locale.US).replace('_', ' ').replaceFirstChar { it.titlecase(Locale.US) }
}

/**
 * Second line of the watch button: how far into the episode, what comes next,
 * or how long the movie is. Null when there is nothing honest to say.
 */
internal fun infoWatchSubline(
    movie: Boolean,
    episode: Int,
    resumingThis: Boolean,
    resumeAtMs: Long,
    resumeDurationMs: Long,
    watchedThrough: Int,
    runtimeMinutes: Int?,
): String? {
    if (resumingThis && resumeDurationMs > 0L && resumeAtMs in 1 until resumeDurationMs) {
        val leftMin = ((resumeDurationMs - resumeAtMs) / 60_000L).coerceAtLeast(1L)
        return "$leftMin min left"
    }
    if (movie) return runtimeMinutes?.takeIf { it > 0 }?.let { "$it min" }
    return when {
        watchedThrough > 0 -> "Up next · $watchedThrough watched"
        episode <= 1 -> "Start from the beginning"
        else -> "Pick up at episode $episode"
    }
}

@Immutable
internal data class FranchiseEntry(
    val id: Int,
    val title: String,
    val cover: String?,
    val caption: String,
    val current: Boolean,
    val relation: AnimeRelation?,
)

private val franchiseLinks = setOf("PREQUEL", "SEQUEL", "PARENT", "SIDE_STORY")
private val nonAnimeFormats = setOf("MANGA", "NOVEL", "ONE_SHOT")
private val seasonOrder = listOf("WINTER", "SPRING", "SUMMER", "FALL")

/**
 * The title's place in its franchise: direct prequels, sequels, parent and
 * side stories plus this title, in release order. Undated prequels sort just
 * before this title and undated sequels just after. Empty when there is no
 * franchise to show.
 */
internal fun franchiseOrder(detail: AnimeSummary): List<FranchiseEntry> {
    fun key(year: Int?, season: String?): Int? = year?.let {
        it * 4 + seasonOrder.indexOf(season?.uppercase(Locale.US)).coerceAtLeast(0)
    }
    val links = detail.relations
        .filter { it.relationType.uppercase(Locale.US) in franchiseLinks }
        .filter { (it.format?.uppercase(Locale.US) ?: "") !in nonAnimeFormats }
        .filter { it.id != detail.id }
        .distinctBy { it.id }
    if (links.isEmpty()) return emptyList()
    val here = key(detail.seasonYear ?: detail.startYear, detail.season) ?: 0
    val rows = links.map { rel ->
        val k = key(rel.seasonYear, rel.season) ?: when (rel.relationType.uppercase(Locale.US)) {
            "PREQUEL", "PARENT" -> here - 1
            else -> here + 1
        }
        val caption = listOfNotNull(
            rel.relationType.lowercase(Locale.US).replace('_', ' ').replaceFirstChar { it.titlecase(Locale.US) },
            infoFormatLabel(rel.format),
            rel.seasonYear?.toString(),
        ).joinToString(" · ")
        k to FranchiseEntry(rel.id, rel.title, rel.coverImageUrl, caption, current = false, relation = rel)
    }
    val self = here to FranchiseEntry(
        detail.id,
        detail.title,
        detail.coverImageUrl,
        listOfNotNull("Now viewing", infoFormatLabel(detail.format), (detail.seasonYear ?: detail.startYear)?.toString())
            .joinToString(" · "),
        current = true,
        relation = null,
    )
    // Stable sort: ties keep this title in the middle of its dated neighbours.
    return (rows + self).sortedWith(compareBy({ it.first }, { if (it.second.current) 0 else 1 })).map { it.second }
}

/** Banner fading into the page, poster on the left over the fade, title and stat pills beside it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InfoHero(
    detail: AnimeSummary,
    bannerUrl: String?,
    bannerHeight: Dp,
    posterModifier: Modifier,
    pills: List<InfoPill>,
    onPosterClick: () -> Unit,
    logoUrl: String? = null,
    posterUrl: String? = null,
    subtitle: String? = null,
    /** Landscape: shorter banner, poster and title side by side in the capped column. */
    landscape: Boolean = false,
    /** A short landscape window (a phone on its side): smaller poster so nothing clips. */
    compact: Boolean = false,
    columnCap: Dp = Dp.Infinity,
) {
    val palette = LocalKittyPalette.current
    val overlap = if (compact) 50.dp else if (landscape) 72.dp else 76.dp
    val posterWidth = if (compact) 70.dp else 112.dp
    val posterHeight = if (compact) 102.dp else 164.dp
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(bannerHeight),
        ) {
            HeroBanner(
                anilistId = detail.id,
                bannerUrl = bannerUrl,
                coverUrl = detail.coverImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                title = detail.title,
                year = detail.seasonYear,
                movie = detail.format.equals("MOVIE", true),
                locked = !bannerUrl.isNullOrBlank(),
                modifier = Modifier.fillMaxSize(),
            )
            // The one gradient the rules allow: the banner fading into the page.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.30f),
                            0.30f to Color.Transparent,
                            0.62f to palette.page.copy(alpha = 0.42f),
                            1f to palette.page,
                        ),
                    ),
            )
        }
        Box(
            modifier = Modifier
                .padding(top = bannerHeight - overlap)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
        Row(
            modifier = Modifier
                .widthIn(max = columnCap)
                .fillMaxWidth()
                // v3 watch page gutter: 18dp.
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(KittySpace.md),
        ) {
            KittyImage(
                url = posterUrl ?: detail.coverImageUrl,
                contentDescription = "${detail.title} poster",
                widthPx = 360,
                heightPx = 520,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .then(posterModifier)
                    .width(posterWidth)
                    .height(posterHeight)
                    .clip(InfoCard)
                    .border(1.dp, Color.White.copy(alpha = 0.72f), InfoCard)
                    .spacePress(onPosterClick)
                    .semantics { contentDescription = "Open poster" },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = KittySpace.xs),
                // v3: the meta line sits 5dp under the title; the stat pills keep 8dp.
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (!logoUrl.isNullOrBlank()) {
                    // TMDB title logo (white treatment) in place of the text title.
                    KittyImage(
                        url = logoUrl,
                        contentDescription = detail.title,
                        widthPx = 600,
                        heightPx = 200,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        placeholder = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 36.dp else 52.dp),
                    )
                } else {
                    Text(
                        detail.title,
                        // v3 watch title: 19sp / 800 / -0.5. The short landscape row stays small.
                        style = if (compact) {
                            KittyType.cardTitle.copy(fontWeight = FontWeight.ExtraBold)
                        } else {
                            KittyType.heading.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight(800),
                                letterSpacing = (-0.5).sp,
                            )
                        },
                        color = palette.text,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        // v3 meta line: 11.5sp in Silver, 5dp under the title.
                        style = KittyType.meta.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                        color = KittyMono.Silver,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pills.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pills.forEach { InfoStatPill(it) }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun InfoStatPill(pill: InfoPill) {
    val palette = LocalKittyPalette.current
    val score = pill.kind == InfoPill.Kind.Score
    Row(
        modifier = Modifier
            .clip(InfoPillShape)
            .background(if (score) KittyGreenSoft else KittyMono.Coal)
            .border(1.dp, if (score) KittyGreen.copy(alpha = 0.45f) else KittyMono.Line, InfoPillShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (pill.kind) {
            InfoPill.Kind.Score -> Icon(
                Icons.Rounded.Star,
                contentDescription = "Score",
                tint = KittyGreen,
                modifier = Modifier.size(13.dp),
            )
            InfoPill.Kind.Airing, InfoPill.Kind.Ended -> Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (pill.kind == InfoPill.Kind.Airing) KittyGreen else KittyMono.Ash),
            )
            InfoPill.Kind.Plain -> Unit
        }
        Text(pill.text, style = KittyType.chip, color = palette.text, maxLines = 1)
    }
}

/**
 * The one primary action: a wide solid white pill with a black play disc,
 * the target on the first line, progress or "up next" on the second, and a
 * thin progress line when resuming.
 */
@Composable
internal fun InfoWatchButton(
    label: String,
    subline: String?,
    fraction: Float,
    busy: Boolean,
    busyLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(InfoPillShape)
            .background(Color.White)
            .spacePress(onClick = { if (!busy) onClick() }, grabFocus = false)
            .semantics {
                role = Role.Button
                contentDescription = if (busy) busyLabel ?: label else listOfNotNull(label, subline).joinToString(", ")
            }
            .padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KittySpace.smd),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            } else {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (busy) busyLabel ?: "Opening…" else label,
                style = KittyType.body.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!busy && !subline.isNullOrBlank()) {
                Text(
                    subline,
                    style = KittyType.meta,
                    color = Color.Black.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!busy && fraction > 0f) {
                Box(
                    Modifier
                        .padding(top = KittySpace.xs)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(InfoPillShape)
                        .background(Color.Black.copy(alpha = 0.14f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                            .height(3.dp)
                            .background(KittyGreen),
                    )
                }
            }
        }
    }
}

/** Outline pill beside the watch button (Trailer). */
@Composable
internal fun InfoSecondaryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(InfoPillShape)
            .border(1.dp, Color.White, InfoPillShape)
            .spacePress(onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(KittySpace.sm))
        Text(label, style = KittyType.cardTitle, color = palette.text, maxLines = 1)
    }
}

/** Round hairline icon button for the hero top bar. */
@Composable
internal fun InfoCircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(if (active) Color.White else Color.Black.copy(alpha = 0.56f))
            .border(1.dp, if (active) Color.White else KittyMono.Hairline, CircleShape)
            .spacePress(onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (active) Color.Black else Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Overview / Episodes / Details / More: flat hairline bar, the active tab a solid white pill. */
@Composable
internal fun InfoTabDock(
    selected: TitleInfoTab,
    onSelect: (TitleInfoTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .infoCard()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TitleInfoTab.entries.forEach { tab ->
            val active = tab == selected
            val fill by animateColorAsState(
                targetValue = if (active) Color.White else Color.Transparent,
                animationSpec = site.anikitty.app.ui.theme.kittySpringSpec(KittySpring.toggle()),
                label = "infoTabFill",
            )
            val ink by animateColorAsState(
                targetValue = if (active) Color.Black else KittyMono.Silver,
                animationSpec = site.anikitty.app.ui.theme.kittySpringSpec(KittySpring.toggle()),
                label = "infoTabInk",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(InfoPillShape)
                    .background(fill)
                    .spacePress { onSelect(tab) }
                    .semantics {
                        role = Role.Tab
                        this.selected = active
                        contentDescription = tab.label
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(tab.icon(), contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                Spacer(Modifier.height(2.dp))
                Text(tab.label, style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1)
            }
        }
    }
}

private fun TitleInfoTab.icon(): ImageVector = when (this) {
    TitleInfoTab.Overview -> Icons.Rounded.Dashboard
    TitleInfoTab.Episodes -> Icons.Rounded.VideoLibrary
    TitleInfoTab.Details -> Icons.Outlined.Info
    TitleInfoTab.More -> Icons.Rounded.MusicNote
}

/** Left-aligned section head with an optional "View all"-style link. */
@Composable
internal fun InfoSectionHead(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .padding(top = KittySpace.lg, bottom = KittySpace.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = KittyType.section, color = palette.text, modifier = Modifier.weight(1f).sectionHeading())
        if (action != null && onAction != null) {
            Text(
                action,
                style = KittyType.meta.copy(fontWeight = FontWeight.SemiBold),
                color = palette.text,
                modifier = Modifier
                    .clip(InfoPillShape)
                    .spacePress(onAction)
                    .padding(horizontal = KittySpace.sm, vertical = KittySpace.xs),
            )
        }
    }
}

/** Storyline clipped to a few lines with "Read more", or the whole text on Details. */
@Composable
internal fun InfoStoryline(text: String, maxLines: Int, onReadMore: (() -> Unit)?) {
    val palette = LocalKittyPalette.current
    var overflows by remember(text, maxLines) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Storyline")
        Text(
            text,
            style = KittyType.body,
            color = palette.muted,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow) overflows = true },
            modifier = Modifier
                .padding(horizontal = KittySpace.md)
                .then(
                    if (onReadMore != null) {
                        Modifier.spacePress { if (overflows) onReadMore() }
                    } else {
                        Modifier
                    },
                ),
        )
        if (overflows && onReadMore != null) {
            IconTextAction(
                Icons.Outlined.ExpandMore,
                modifier = Modifier
                    .padding(start = KittySpace.sm, top = KittySpace.xs)
                    .clip(InfoPillShape)
                    .spacePress(onReadMore)
                    .padding(horizontal = KittySpace.sm, vertical = KittySpace.sm),
                tint = palette.text,
                trailing = true,
            ) {
                Text(
                    "Read more",
                    style = KittyType.cardTitle,
                    color = palette.text
                )
            }
        }
    }
}

/** Genre chips that wrap instead of scrolling sideways. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InfoChipFlow(title: String, labels: List<String>, onClick: ((String) -> Unit)?) {
    if (labels.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead(title)
        FlowRow(
            modifier = Modifier.padding(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
            verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            labels.forEach { label ->
                Text(
                    label,
                    style = KittyType.chip.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.text,
                    maxLines = 1,
                    modifier = Modifier
                        .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
                        .defaultMinSize(minHeight = 32.dp)
                        .clip(InfoPillShape)
                        .border(1.dp, KittyMono.Line, InfoPillShape)
                        .then(if (onClick != null) Modifier.spacePress { onClick(label) } else Modifier)
                        .padding(horizontal = KittySpace.smd, vertical = 7.dp),
                )
            }
        }
    }
}

/** Release-order lane: numbered hairline cards, this title outlined in white. */
@Composable
internal fun FranchiseLane(entries: List<FranchiseEntry>, onOpen: (AnimeRelation) -> Unit) {
    if (entries.size < 2) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Franchise order")
        LazyRow(
            contentPadding = PaddingValues(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            itemsIndexed(entries.distinctBy { entry -> entry.id }, key = { _, entry -> entry.id }, contentType = { _, _ -> "franchise" }) { index, entry ->
                Row(
                    modifier = Modifier
                        .width(248.dp)
                        .infoCard(selected = entry.current)
                        .then(
                            if (entry.relation != null) Modifier.spacePress { onOpen(entry.relation) } else Modifier,
                        )
                        .padding(KittySpace.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KittyImage(
                        url = entry.cover,
                        contentDescription = null,
                        widthPx = 160,
                        heightPx = 240,
                        modifier = Modifier
                            .width(56.dp)
                            .height(80.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = KittySpace.smd),
                    ) {
                        Text(
                            (index + 1).toString().padStart(2, '0'),
                            style = KittyType.mono,
                            color = if (entry.current) palette.text else palette.muted,
                        )
                        Text(
                            entry.title,
                            style = KittyType.cardTitle,
                            color = palette.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            entry.caption,
                            style = KittyType.meta,
                            color = if (entry.current) palette.text else palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Two opening/ending cards on Overview; "View all" opens the More tab. */
@Composable
internal fun InfoThemePreview(
    clips: List<AnimeThemeClip>,
    fallback: List<Pair<String, String>>,
    onPlay: (AnimeThemeClip) -> Unit,
    onViewAll: () -> Unit,
) {
    if (clips.isEmpty() && fallback.isEmpty()) return
    val palette = LocalKittyPalette.current
    val cards: List<Triple<String, String, (() -> Unit)>> = if (clips.isNotEmpty()) {
        clips.take(2).map { clip ->
            val line = listOfNotNull(clip.songTitle, clip.artist).joinToString(" · ").ifBlank { clip.label }
            Triple(clip.label, line, if (clip.bestVideo != null) ({ onPlay(clip) }) else onViewAll)
        }
    } else {
        fallback.take(2).map { (kind, line) -> Triple(kind, line, onViewAll) }
    }
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead("Openings & endings", action = "View all", onAction = onViewAll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KittySpace.md),
            horizontalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            cards.forEach { (kind, line, open) ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .infoCard()
                        .spacePress(open)
                        .padding(KittySpace.smd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(KittyMono.Graphite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.text, modifier = Modifier.size(18.dp))
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = KittySpace.smd),
                    ) {
                        Text(kind, style = KittyType.meta, color = palette.muted, maxLines = 1)
                        Text(
                            line,
                            style = KittyType.cardTitle,
                            color = palette.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (cards.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Big-number callouts (score, rank, popularity, favourites). */
@Composable
internal fun InfoStatCallouts(stats: List<SpineFact>) {
    if (stats.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KittySpace.md)
            .padding(top = KittySpace.md),
        verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
    ) {
        stats.take(6).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                row.forEach { stat ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .infoCard()
                            .padding(horizontal = KittySpace.smd, vertical = KittySpace.smd),
                    ) {
                        Text(
                            stat.value,
                            style = KittyType.heading.copy(fontWeight = FontWeight.ExtraBold),
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stat.label,
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Two-column grid of label / value cells for the Details tab. */
@Composable
internal fun InfoFactGrid(title: String, facts: List<SpineFact>) {
    if (facts.isEmpty()) return
    val palette = LocalKittyPalette.current
    Column(Modifier.fillMaxWidth()) {
        InfoSectionHead(title)
        Column(
            modifier = Modifier.padding(horizontal = KittySpace.md),
            verticalArrangement = Arrangement.spacedBy(KittySpace.sm),
        ) {
            facts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(KittySpace.sm)) {
                    pair.forEach { fact ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .infoCard()
                                .padding(horizontal = KittySpace.smd, vertical = 10.dp),
                        ) {
                            Text(fact.label, style = KittyType.meta, color = palette.muted, maxLines = 1)
                            Text(
                                fact.value,
                                style = KittyType.cardTitle,
                                color = palette.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

internal fun infoCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f).replace(".0M", "M")
    value >= 10_000 -> "${value / 1_000}K"
    value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000f).replace(".0K", "K")
    else -> value.toString()
}

/**
 * The vertical episode list: still, title, then "EP n · 24m · Watched".
 * Watched rows carry a check, the episode in progress sits in a white-framed
 * card with the time left and a green bar, and episodes that have not aired
 * yet follow with "Airing in 2d 4h" (bell to get a reminder) or "Airs 12 Dec".
 * Rows come in pages of [pageSize] so a long cour never composes a hundred
 * stills at once. Long-press a row for its details.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EpisodeThumbRows(
    slides: List<EpisodeSlide>,
    current: Int,
    watchedThrough: Int,
    currentProgress: Float,
    fallbackArt: String?,
    onPlay: (Int) -> Unit,
    onDetails: (Int) -> Unit,
    onComments: ((Int) -> Unit)? = null,
    pageSize: Int = 24,
    upcoming: List<UpcomingEpisode> = emptyList(),
    showId: Int = 0,
    totalEpisodes: Int = 0,
    communityRatings: Map<Int, site.anikitty.app.data.account.EpisodeRatingSummary> = emptyMap(),
) {
    val palette = LocalKittyPalette.current
    var shown by remember(slides.firstOrNull()?.number, slides.size) {
        val focus = slides.indexOfFirst { it.number == current }
        mutableIntStateOf(maxOf(pageSize, focus + 4))
    }
    val total = maxOf(totalEpisodes, slides.maxOfOrNull { it.number } ?: 0, upcoming.maxOfOrNull { it.episode } ?: 0)
    Column(Modifier.padding(horizontal = KittySpace.md)) {
        Text(
            episodeListLabel(total, watchedThrough),
            style = KittyType.label,
            color = palette.muted,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        if (slides.isEmpty() && upcoming.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "No episodes yet",
                    style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                    color = palette.text,
                )
                Text(
                    "Episodes show up here once they air.",
                    style = KittyType.meta,
                    color = palette.muted,
                )
            }
        }
        slides.take(shown).forEach { slide ->
            val isCurrent = slide.number == current
            val watched = watchedThrough > 0 && slide.number <= watchedThrough
            val progress = when {
                isCurrent && currentProgress > 0f -> currentProgress.coerceIn(0f, 1f)
                watched -> 1f
                else -> 0f
            }
            val done = progress >= 0.9f || (watched && !isCurrent)
            val active = isCurrent && !done
            val name = slide.title.takeIf { it.isNotBlank() && it != "Episode ${slide.number}" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (active) {
                            Modifier
                                .padding(vertical = 4.dp)
                                .clip(InfoCard)
                                .background(KittyMono.Coal)
                                .border(1.5.dp, KittyMono.White, InfoCard)
                        } else {
                            Modifier
                        },
                    )
                    .combinedClickable(
                        onClick = { onPlay(slide.number) },
                        onLongClick = { onDetails(slide.number) },
                    )
                    .semantics { contentDescription = "Episode ${slide.number}" + (name?.let { ", $it" } ?: "") }
                    .padding(horizontal = if (active) 10.dp else 0.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EpisodeRowThumb(slide.imageUrl ?: fallbackArt)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = KittySpace.smd),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        name ?: "Episode ${slide.number}",
                        style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val romaji = slide.subtitle?.takeIf { it.isNotBlank() && name != null }
                    if (romaji != null) {
                        Text(
                            romaji,
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (active && progress > 0f) {
                        Text(
                            episodeRowMeta(slide.number, null, minutesLeftLabel(slide.runtimeMinutes, progress)),
                            style = KittyType.meta.copy(fontWeight = FontWeight.SemiBold),
                            color = KittyGreen,
                            maxLines = 1,
                        )
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(InfoPillShape)
                                .background(KittyMono.Line),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                                    .height(3.dp)
                                    .background(KittyGreen),
                            )
                        }
                    } else {
                        Text(
                            episodeRowMeta(
                                slide.number,
                                slide.runtimeMinutes,
                                when {
                                    done -> "Watched"
                                    else -> slide.airLabel?.takeIf { it.isNotBlank() }
                                },
                            ),
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    EpisodeRowFlags(slide)
                    communityRatings[slide.number]?.takeIf { it.count > 0 }?.let { rating ->
                        Text(
                            "★ " + String.format(java.util.Locale.US, "%.1f", rating.average) +
                                " · " + rating.count +
                                if (rating.count == 1) " rating" else " ratings",
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                        )
                    }
                    val overview = slide.overview?.trim()?.takeIf { it.isNotEmpty() }
                    if (overview != null && !active) {
                        Text(
                            overview,
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (active && onComments != null) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .spacePress { onComments(slide.number) }
                            .semantics { contentDescription = "Episode ${slide.number} comments" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
                    }
                }
                when {
                    done -> Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = "Watched",
                        tint = KittyMono.Silver,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .size(20.dp),
                    )
                    else -> Box(
                        Modifier
                            .padding(start = 4.dp)
                            .size(if (active) 40.dp else 34.dp)
                            .clip(CircleShape)
                            .background(if (active) Color.White else Color.Transparent)
                            .border(1.dp, if (active) Color.White else KittyMono.Line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (active) Color.Black else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (!active) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(KittyMono.Line),
                )
            }
        }
        if (slides.size > shown) {
            Text(
                "Show ${minOf(pageSize, slides.size - shown)} more · ${slides.size - shown} left",
                style = KittyType.cardTitle,
                color = palette.text,
                modifier = Modifier
                    .padding(top = KittySpace.sm)
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .infoCard()
                    .spacePress { shown += pageSize }
                    .padding(horizontal = KittySpace.md, vertical = 14.dp),
            )
        } else if (upcoming.isNotEmpty()) {
            val reminder = if (showId > 0) rememberReminderToggle(showId) else null
            val nowSec = System.currentTimeMillis() / 1000L
            upcoming.forEachIndexed { index, next ->
                val first = index == 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EpisodeRowThumb(fallbackArt, dim = true)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = KittySpace.smd),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            "Episode ${next.episode}",
                            style = KittyType.cardTitle.copy(fontWeight = FontWeight.Bold),
                            color = palette.muted,
                            maxLines = 1,
                        )
                        Text(
                            "EP ${next.episode} · " + if (first) {
                                "Airing in ${airingCountdownLabel(next.airingAtSec - nowSec)}"
                            } else {
                                "Airs ${airDateLabel(next.airingAtSec)}"
                            },
                            style = KittyType.meta,
                            color = palette.muted,
                            maxLines = 1,
                        )
                    }
                    if (first && reminder != null) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (reminder.on) Color.White else Color.Transparent)
                                .border(1.dp, if (reminder.on) Color.White else KittyMono.Line, CircleShape)
                                .spacePress { reminder.toggle() }
                                .semantics {
                                    contentDescription = if (reminder.on) "Reminder on, turn off" else "Remind me when it airs"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (reminder.on) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                                contentDescription = null,
                                tint = if (reminder.on) Color.Black else Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    } else {
                        Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = KittyMono.Ash,
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(20.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(KittyMono.Line),
                )
            }
        }
    }
}

@Composable
private fun EpisodeRowThumb(url: String?, dim: Boolean = false) {
    Box(
        Modifier
            .width(96.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(4.dp)),
    ) {
        KittyImage(
            url = url,
            contentDescription = null,
            widthPx = 320,
            heightPx = 180,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (dim) 0.45f else 1f },
        )
    }
}

/** One episode that has not aired yet, for the bottom of the list. */
@Immutable
internal data class UpcomingEpisode(val episode: Int, val airingAtSec: Long)

/**
 * The next airing episode at its AniList time, then up to [max] - 1 more
 * a week apart (estimates), never past [total] when it is known.
 */
internal fun upcomingEpisodeRows(
    nextEpisode: Int?,
    nextAiringAtSec: Long?,
    total: Int?,
    releasedThrough: Int,
    max: Int = 3,
): List<UpcomingEpisode> {
    val first = nextEpisode?.takeIf { it > 0 } ?: return emptyList()
    val at = nextAiringAtSec?.takeIf { it > 0 } ?: return emptyList()
    if (first <= releasedThrough) return emptyList()
    val last = total?.takeIf { it > 0 }
    if (last != null && first > last) return emptyList()
    val out = ArrayList<UpcomingEpisode>()
    var n = first
    while (out.size < max && (last == null || n <= last)) {
        out += UpcomingEpisode(n, at + (n - first) * WEEK_SEC)
        if (last == null) break
        n++
    }
    return out
}

private const val WEEK_SEC = 7L * 24L * 60L * 60L

/** "24 EPISODES · 7 WATCHED"; drops the watched part at zero. */
internal fun episodeListLabel(total: Int, watched: Int): String {
    val head = if (total == 1) "1 EPISODE" else "$total EPISODES"
    val shown = if (total > 0) watched.coerceAtMost(total) else watched
    return if (shown > 0) "$head · $shown WATCHED" else head
}

/** "EP 6 · 24m · Watched", skipping missing parts. */
internal fun episodeRowMeta(number: Int, runtimeMinutes: Int?, tail: String?): String =
    listOfNotNull(
        "EP $number",
        runtimeMinutes?.takeIf { it > 0 }?.let { "${it}m" },
        tail?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

/** "14 min left" from the runtime and progress; "In progress" when the runtime is unknown. */
internal fun minutesLeftLabel(runtimeMinutes: Int?, progress: Float): String {
    val runtime = runtimeMinutes?.takeIf { it > 0 } ?: return "In progress · ${(progress.coerceIn(0f, 1f) * 100).toInt()}%"
    val left = kotlin.math.ceil(runtime * (1f - progress.coerceIn(0f, 1f))).toInt().coerceAtLeast(1)
    return "$left min left"
}

/** "2d 4h", "5h 12m", "18m"; "now" once it is due. */
internal fun airingCountdownLabel(secondsLeft: Long): String {
    if (secondsLeft <= 0) return "now"
    val days = secondsLeft / 86_400
    val hours = (secondsLeft % 86_400) / 3_600
    val minutes = (secondsLeft % 3_600) / 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes.coerceAtLeast(1)}m"
    }
}

/** "12 Dec" in the device's zone. */
internal fun airDateLabel(epochSec: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
    val date = java.time.Instant.ofEpochSecond(epochSec).atZone(zone).toLocalDate()
    return "${date.dayOfMonth} ${date.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH)}"
}

/** Full-screen poster with pinch-zoom, pan and double-tap; tap outside or Close to leave. */
@Composable
internal fun PosterPreview(url: String, title: String, onDismiss: () -> Unit) {
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .kittySheetIn()
                .fillMaxSize()
                .background(KittyMono.Black.copy(alpha = 0.97f))
                .pointerInput(url) {
                    detectTapGestures(
                        onTap = { if (scale <= 1.01f) onDismiss() },
                        onDoubleTap = {
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                }
                .pointerInput(url) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale <= 1.01f) Offset.Zero else offset + pan
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            KittyImage(
                url = url,
                contentDescription = title,
                widthPx = 1000,
                heightPx = 1500,
                contentScale = ContentScale.Fit,
                placeholder = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(KittySpace.lg)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(KittySpace.md),
            ) {
                InfoCircleButton(Icons.Rounded.Close, "Close", onDismiss)
            }
        }
    }
}

/** RECAP / FILLER (MAL, filler list), FINALE (TMDB) and the MAL episode score. */
@Composable
private fun EpisodeRowFlags(slide: EpisodeSlide) {
    val flags = listOfNotNull(
        slide.marker?.takeIf { it == "RECAP" || it == "FILLER" },
        slide.badge?.takeIf { it.isNotBlank() },
    )
    val score = slide.score?.takeIf { it > 0.0 }
    if (flags.isEmpty() && score == null) return
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        flags.forEach { flag ->
            Text(
                flag,
                style = KittyType.chip,
                color = palette.text,
                maxLines = 1,
                modifier = Modifier
                    .clip(InfoPillShape)
                    .border(1.dp, KittyMono.Line, InfoPillShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (score != null) {
            Text(
                "★ " + String.format(java.util.Locale.US, "%.2f", score),
                style = KittyType.meta,
                color = KittyGreen,
                maxLines = 1,
            )
        }
    }
}
