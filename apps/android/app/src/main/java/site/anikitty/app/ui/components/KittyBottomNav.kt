// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import site.anikitty.app.ui.app.spacePress
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyMotion
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.kittySpringSpec
import site.anikitty.app.ui.theme.kittyStateSpec

data class KittyNavTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/** Idle dock ink. v3 keeps the whole dock quiet so the white chip can lead. */
private val DockIdle = Color(0xFF8F8F8F)

/**
 * The one dock on every screen, in the UI v3 shape: a floating 22dp glass
 * capsule that blurs whatever scrolls under it, six roots, and a small white
 * chip behind the selected icon instead of a full-height pill. Labels are
 * 9.5sp; idle roots are #8F8F8F, the selected root is white.
 *
 * The dock never hides on scroll — v3 keeps it on top of every screen except
 * fullscreen playback — so callers should not drive [KittyDock] here.
 */
@Composable
fun KittyBottomNav(
    tabs: List<KittyNavTab>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    profileTabId: String? = null,
    profileImageUrl: String? = null,
    badgeTabId: String? = null,
) {
    val view = LocalView.current
    val reduced = prefersReducedMotion()
    val wide = LocalConfiguration.current.screenWidthDp >= 700
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .then(if (wide) Modifier.width(560.dp) else Modifier.fillMaxWidth())
                .height(62.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.6f),
                    spotColor = Color.Black.copy(alpha = 0.5f),
                )
                .stageDockGlass(shape)
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == selectedId
                    val chip by animateColorAsState(
                        targetValue = if (selected) Color.White else Color.Transparent,
                        animationSpec = kittyStateSpec(),
                        label = "dockChip",
                    )
                    val tint by animateColorAsState(
                        targetValue = if (selected) KittyMono.Black else DockIdle,
                        animationSpec = kittyStateSpec(),
                        label = "dockTint",
                    )
                    val tabInteraction = remember { MutableInteractionSource() }
                    val pressed by tabInteraction.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (pressed && !reduced) KittyMotion.chipPressScale else 1f,
                        animationSpec = kittySpringSpec(KittySpring.press()),
                        label = "dockScale",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                this.selected = selected
                                contentDescription = tab.label
                            }
                            .clickable(
                                interactionSource = tabInteraction,
                                indication = null,
                                onClick = {
                                    if (!selected) KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                                    onSelect(tab.id)
                                },
                            )
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 30.dp, height = 26.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(chip),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (tab.id == profileTabId && !profileImageUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(profileImageUrl)
                                            .size(64)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) KittyMono.Black else KittyMono.Line,
                                                shape = CircleShape,
                                            ),
                                    )
                                } else {
                                    Icon(
                                        // v3 uses one line icon per root; the white
                                        // chip carries the selected state.
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (tab.id == badgeTabId) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(7.dp)
                                            .border(1.5.dp, Color(0xFF141416), CircleShape)
                                            .background(KittyGreen, CircleShape),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tab.label,
                                // The tab already announces its label; the visible text
                                // would be read a second time by screen readers.
                                modifier = Modifier.clearAndSetSemantics {},
                                color = if (selected) Color.White else DockIdle,
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                letterSpacing = 0.1.sp,
                                fontWeight = FontWeight(600),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Living-room version of the phone dock. Same destinations, sized for a remote.
 * Focus fills the row white so the selection is obvious from the couch.
 */
@Composable
fun KittySideNav(
    tabs: List<KittyNavTab>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The side rail is the black dock: white pill on focus/selection, black ink on it.
    val palette = LocalKittyPalette.current
    val view = LocalView.current
    val sideShape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .width(196.dp)
            .fillMaxHeight()
            .kittyFloatingChrome(shape = sideShape, elevation = 18.dp)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp),
        ) {
            PrismMark(modifier = Modifier.size(22.dp), glow = false)
            Text(
                "AniFuse",
                color = palette.text,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                letterSpacing = (-0.4).sp,
            )
        }
        tabs.forEach { tab ->
            val selected = tab.id == selectedId
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.hasFocus }
                    .clip(shape)
                    .background(if (focused || selected) KittyMono.White else Color.Transparent)
                    .border(
                        width = if (selected && !focused) 1.dp else 0.dp,
                        color = if (selected && !focused) KittyMono.White else Color.Transparent,
                        shape = shape,
                    )
                    .clickable {
                        if (!selected) KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                        onSelect(tab.id)
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.icon,
                    contentDescription = null,
                    tint = if (focused || selected) KittyMono.Black else KittyMono.Silver,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    tab.label,
                    color = if (focused || selected) KittyMono.Black else KittyMono.Silver,
                    fontSize = 15.sp,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun KittyRoundIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .spacePress(onClick)
            .clip(CircleShape)
            .background(KittyMono.Black)
            .border(0.5.dp, KittyMono.Hairline, CircleShape),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}
