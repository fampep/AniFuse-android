// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.prefersReducedMotion

data class KittyNavTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

private data class DockColors(
    val surface: Color,
    val selected: Color,
    val selectedInk: Color,
    val idle: Color,
    val ink: Color,
)

@Composable
private fun dockColors(): DockColors {
    // The home dock is a solid white pill. The selected tab is a black pill
    // with white ink; idle tabs are #707070 on white. No frost, no sheen.
    return DockColors(
        surface = KittyMono.White,
        selected = KittyMono.Black,
        selectedInk = KittyMono.White,
        idle = KittyMono.Ash,
        ink = KittyMono.Black,
    )
}

/**
 * Flat white dock pill. A black pill springs under the selected tab and each
 * tab dips on press, then springs back. Reduced motion snaps.
 */
@Composable
fun KittyBottomNav(
    tabs: List<KittyNavTab>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    profileTabId: String? = null,
    profileImageUrl: String? = null,
) {
    val view = LocalView.current
    val reduced = prefersReducedMotion()
    val wide = LocalConfiguration.current.screenWidthDp >= 700
    // Labels are always on: the floating dock stays minimal but every
    // destination is readable without guessing the icon.
    val dock = dockColors()
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val tabWidth = if (wide) 78.dp else 58.dp
        Box(
            modifier = Modifier
                .width(tabWidth * tabs.size.coerceAtLeast(1) + 12.dp)
                .height(if (wide) 72.dp else 66.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.6f),
                    spotColor = Color.Black.copy(alpha = 0.45f),
                )
                .clip(shape)
                .background(dock.surface)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            if (tabs.isNotEmpty()) {
                val selectedIndex = tabs.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
                val slide by animateFloatAsState(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = if (reduced) {
                        snap()
                    } else {
                        spring(
                            dampingRatio = 0.68f,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    },
                    label = "dockSlide",
                )
                Box(
                    Modifier
                        .graphicsLayer { translationX = tabWidth.toPx() * slide }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(dock.selected),
                )
            }
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == selectedId
                    val tint by animateColorAsState(
                        targetValue = if (selected) dock.selectedInk else dock.idle,
                        animationSpec = if (reduced) snap() else tween(160),
                        label = "navTint",
                    )
                    val tabInteraction = remember { MutableInteractionSource() }
                    val pressed by tabInteraction.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = when {
                            reduced -> 1f
                            pressed -> 0.9f
                            selected -> 1.04f
                            else -> 1f
                        },
                        animationSpec = if (reduced) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = 0.68f,
                                stiffness = Spring.StiffnessMedium,
                            )
                        },
                        label = "navScale",
                    )
                    Box(
                        modifier = Modifier
                            .width(tabWidth)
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
                            if (tab.id == profileTabId && !profileImageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(profileImageUrl)
                                        .size(64)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 1.5.dp else 0.dp,
                                            color = if (selected) dock.selectedInk else Color.Transparent,
                                            shape = CircleShape,
                                        ),
                                )
                            } else {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                tab.label,
                                color = tint,
                                fontSize = 10.sp,
                                letterSpacing = 0.1.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
