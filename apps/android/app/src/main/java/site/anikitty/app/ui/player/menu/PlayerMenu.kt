// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.app.SpaceChromeIcon
import site.anikitty.app.ui.app.SpaceChromePill
import site.anikitty.app.ui.tv.awaitTvFocus
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySans
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittySheetIn
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.kittySpringSpec

internal enum class PlayerMenuPage {
    None,
    Root,
    Speed,
    Quality,
    Subs,
    Size,
    Timing,
    Volume,
    Audio,
    Color,
    Edge,
    Background,
    Resize,
    Sleep,
    Seek,
    Gesture,
    Episodes,
}

internal fun playerMenuTitle(page: PlayerMenuPage): String = when (page) {
    PlayerMenuPage.Speed -> "Play Speed"
    PlayerMenuPage.Quality -> "Quality"
    PlayerMenuPage.Subs -> "Subtitles"
    PlayerMenuPage.Size -> "Subtitle Size"
    PlayerMenuPage.Timing -> "Subtitle Position"
    PlayerMenuPage.Volume -> "Volume Boost"
    PlayerMenuPage.Audio -> "Audio Tracks"
    PlayerMenuPage.Color -> "Subtitle Color"
    PlayerMenuPage.Edge -> "Subtitle Edge"
    PlayerMenuPage.Background -> "Subtitle Background"
    PlayerMenuPage.Resize -> "Picture"
    PlayerMenuPage.Sleep -> "Sleep timer"
    PlayerMenuPage.Seek -> "Seek Step"
    PlayerMenuPage.Gesture -> "Swipe Distance"
    PlayerMenuPage.Episodes -> "Episodes"
    PlayerMenuPage.None, PlayerMenuPage.Root -> "Settings"
}

/** Caption look pages stay open while you tweak — no accidental dimmer dismiss. */
internal fun PlayerMenuPage.isStickyStylePage(): Boolean = when (this) {
    PlayerMenuPage.Size,
    PlayerMenuPage.Timing,
    PlayerMenuPage.Color,
    PlayerMenuPage.Edge,
    PlayerMenuPage.Background,
    PlayerMenuPage.Subs,
    -> true
    else -> false
}

/**
 * Any open menu owns vertical/horizontal drags — sticky pages (Subs, Size, …)
 * still must scroll their lists instead of stealing volume / brightness.
 */
internal fun playerMenuBlocksTheaterGestures(page: PlayerMenuPage): Boolean =
    page != PlayerMenuPage.None

private val LocalMenuCompact = staticCompositionLocalOf { false }

/** One open menu page claims a single initial D-pad target. */
internal class MenuFocusGate {
    private var claimed = false

    fun claim(): Boolean {
        if (claimed) return false
        claimed = true
        return true
    }
}

private val LocalMenuFocusGate = staticCompositionLocalOf<MenuFocusGate?> { null }

@Composable
internal fun Modifier.menuInitialFocus(enabled: Boolean = true): Modifier {
    val gate = LocalMenuFocusGate.current
    val claim = remember(gate, enabled) { enabled && gate?.claim() == true }
    val requester = remember { FocusRequester() }
    if (claim) {
        LaunchedEffect(gate) { awaitTvFocus(requester) }
    }
    return if (claim) this.then(Modifier.focusRequester(requester)) else this
}

/**
 * Sized from the space left after cutouts and system bars.
 * A short landscape phone stays above the pills. A narrow portrait
 * phone uses a bottom sheet. A tablet stays a 360dp card.
 */
@Composable
internal fun PlayerMenuFrame(
    theater: Boolean,
    page: PlayerMenuPage,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    focusGate: MenuFocusGate? = null,
    content: @Composable () -> Unit,
) {
    val television = site.anikitty.app.ui.tv.isTelevision()
    Box(
        modifier
            .kittySheetIn()
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout)
                    .union(WindowInsets.statusBars),
            ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight
            val shortSide = if (maxWidth < maxHeight) maxWidth else maxHeight
            val tablet = shortSide >= 600.dp
            val compactHeight = maxHeight < 480.dp
            // Landscape keeps the video on the left and the drawer on the right.
            // Portrait uses a bottom sheet.
            val side = landscape
            val sheet = !side
            val sticky = page.isStickyStylePage()
            val tall = page == PlayerMenuPage.Episodes
            Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.46f))
                        .then(
                            if (sticky) {
                                // Keep Size / Color / … open while previewing on the video.
                                Modifier.pointerInput(page) { detectTapGestures { } }
                            } else {
                                Modifier.clickable(onClick = onDismiss)
                            },
                        ),
                )
            val aboveControls = if (compactHeight) 104.dp else 116.dp
            val panelMax = when {
                tall -> maxHeight * 0.82f
                sticky -> maxHeight * 0.72f
                else -> maxHeight * 0.64f
            }
            val panelWidth = when {
                // Phone Episodes page: a wide right-hand sheet over the dimmed video.
                tall && side && !television -> playerEpisodeSheetWidth(maxWidth)
                tablet && side -> 380.dp
                side -> 340.dp
                tablet -> 420.dp
                else -> maxWidth
            }
            val shape = if (side) {
                RoundedCornerShape(14.dp)
            } else {
                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
            }
            Column(
                modifier = Modifier
                    .align(if (side) Alignment.CenterEnd else Alignment.BottomCenter)
                    .padding(
                        start = if (side) 0.dp else if (tablet) 12.dp else 0.dp,
                        end = if (side || tablet) 12.dp else 0.dp,
                        bottom = if (!side && theater && landscape) aboveControls else if (side) 12.dp else 0.dp,
                    )
                    .then(if (side || tablet) Modifier.width(panelWidth) else Modifier.fillMaxWidth())
                    .then(if (side) Modifier.heightIn(max = maxHeight * 0.94f) else Modifier.heightIn(max = panelMax))
                    // v3 sheet surface: the same glass the Sources & Quality
                    // panel uses — rgba(14,14,15,.82) on a 10% white edge.
                    .clip(shape)
                    .background(Color(0xD10E0E0F))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                if (page != PlayerMenuPage.None) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (page != PlayerMenuPage.Root) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .playerFocusCue(CircleShape)
                                    .clickable(onClick = onBack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    V3Icons.Back,
                                    contentDescription = "Back",
                                    tint = Color(0xFFE8E8E8),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        // v3 heading: the same small caps label the Sources
                        // & Quality sheet carries.
                        Text(
                            playerMenuTitle(page).uppercase(),
                            color = KittyMono.Silver,
                            fontSize = 11.sp,
                            fontWeight = FontWeight(750),
                            fontFamily = KittySans,
                            letterSpacing = 1.1.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp),
                        )
                        // Ghost pill: 30dp visual inside a 48dp touch row.
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .playerFocusCue(RoundedCornerShape(999.dp))
                                .clickable(onClick = onDismiss)
                                .clearAndSetSemantics { contentDescription = "Close menu" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Done",
                                    color = KittyMono.Silver,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight(600),
                                    fontFamily = KittySans,
                                )
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(remember(page) { ScrollState(0) }),
                ) {
                    CompositionLocalProvider(
                        LocalMenuCompact provides compactHeight,
                        LocalMenuFocusGate provides focusGate,
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerMenuRow(
    label: String,
    value: String = "",
    icon: ImageVector? = null,
    glyph: String? = null,
    selected: Boolean = false,
    showChevron: Boolean = false,
    onClick: () -> Unit,
) {
    val compact = LocalMenuCompact.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)
    val scale by animateFloatAsState(
        targetValue = when {
            focused -> 1.02f
            selected -> 1.015f
            else -> 1f
        },
        animationSpec = kittySpringSpec(KittySpring.toggle()),
        label = "menuRowScale",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .height(48.dp)
            .menuInitialFocus()
            .onFocusChanged { focused = it.hasFocus }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            // v3 row: no box, the selected row is a 7% white wash, focus keeps
            // a white outline for the remote.
            .background(
                when {
                    focused -> Color.White.copy(alpha = 0.18f)
                    selected -> Color.White.copy(alpha = 0.07f)
                    else -> Color.Transparent
                },
            )
            .then(
                if (focused) Modifier.border(1.dp, Color.White, shape) else Modifier,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = menuRowDescription(label, value, selected)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(6.dp))
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when {
                icon != null -> Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (selected) 1f else 0.92f),
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                )
                glyph != null -> Text(
                    glyph,
                    color = Color.White,
                    fontSize = if (compact) 14.sp else 16.sp,
                    fontFamily = KittySans,
                )
            }
        }
        Text(
            label,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight(700) else FontWeight(600),
            fontFamily = KittySans,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp),
        )
        if (value.isNotEmpty()) {
            // v3 value pill: 9.5sp Ash on a 1dp #292929 edge.
            Text(
                value,
                color = if (selected) Color.White else KittyMono.Ash,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = KittySans,
                maxLines = 1,
                modifier = Modifier
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        if (showChevron) {
            Icon(
                V3Icons.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF5E5E5E),
                modifier = Modifier.padding(start = 4.dp).size(14.dp),
            )
        } else if (selected) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.padding(start = 4.dp).size(16.dp),
            )
        }
    }
}

@Preview(name = "320x640", widthDp = 320, heightDp = 640)
@Composable
private fun Preview320x640() = MenuPreview(sheet = true)

@Preview(name = "360x800", widthDp = 360, heightDp = 800)
@Composable
private fun Preview360x800() = MenuPreview(sheet = true)

@Preview(name = "800x360", widthDp = 800, heightDp = 360)
@Composable
private fun Preview800x360() = MenuPreview(sheet = false)

@Preview(name = "640x320", widthDp = 640, heightDp = 320)
@Composable
private fun Preview640x320() = MenuPreview(sheet = false)

@Preview(name = "Tablet landscape", widthDp = 1280, heightDp = 800)
@Composable
private fun PreviewTabletLandscape() = MenuPreview(sheet = false)

@Preview(name = "Tablet portrait", widthDp = 800, heightDp = 1280)
@Composable
private fun PreviewTabletPortrait() = MenuPreview(sheet = false)

@Composable
private fun MenuPreview(sheet: Boolean) {
    Box(Modifier.fillMaxSize().background(Color(0xFF1C1C1C))) {
        PlayerMenuFrame(
            theater = !sheet,
            page = PlayerMenuPage.Root,
            onBack = {},
            onDismiss = {},
        ) {
            PreviewRows()
        }
        if (!sheet) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 20.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("pills", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }
    }
}

@Composable
internal fun PlayerDrawerTabs(
    page: PlayerMenuPage,
    onSelect: (PlayerMenuPage) -> Unit,
) {
    val tabs = listOf(
        PlayerMenuPage.Episodes to "Episodes",
        PlayerMenuPage.Subs to "Audio & Subs",
        PlayerMenuPage.Quality to "Quality & Source",
        PlayerMenuPage.Speed to "Speed",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(999.dp))
            // v3 chip strip: 2% white behind a 1dp #292929 edge, 11/600 labels.
            .background(Color.White.copy(alpha = 0.02f))
            .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEach { (id, label) ->
            val selected = page == id || (id == PlayerMenuPage.Subs && page == PlayerMenuPage.Audio)
            val shape = RoundedCornerShape(999.dp)
            Text(
                label,
                color = if (selected) Color.Black else KittyMono.Silver,
                fontSize = 11.sp,
                fontWeight = FontWeight(600),
                maxLines = 1,
                modifier = Modifier
                    .clip(shape)
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onSelect(id) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PreviewRows() {
    PlayerMenuRow(label = "Play Speed", value = "Normal", icon = Icons.Outlined.PlayCircle, showChevron = true, onClick = {})
    PlayerMenuRow(label = "Quality", value = "Auto (1080p)", icon = Icons.Outlined.Equalizer, showChevron = true, onClick = {})
    PlayerMenuRow(label = "Subtitles", value = "English", icon = Icons.Outlined.ClosedCaption, showChevron = true, onClick = {})
    PlayerMenuRow(label = "Subtitle Size", value = "100%", glyph = "T", showChevron = true, onClick = {})
    PlayerMenuRow(label = "Subtitle Timing", value = "High", icon = Icons.Outlined.Schedule, showChevron = true, onClick = {})
    PlayerMenuRow(label = "Volume Boost", value = "Off", showChevron = true, onClick = {})
    PlayerMenuRow(label = "Audio Tracks", value = "Sub", showChevron = true, onClick = {})
    PlayerMenuRow(label = "Episodes", icon = Icons.Outlined.VideoLibrary, showChevron = true, onClick = {})
    PlayerMenuRow(label = "Next episode", icon = Icons.Outlined.SkipNext, showChevron = true, onClick = {})
}

/** Landscape Episodes sheet: about half the screen, between 340dp and 480dp. */
internal fun playerEpisodeSheetWidth(maxWidth: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp =
    (maxWidth * 0.5f).coerceIn(340.dp, 480.dp)
