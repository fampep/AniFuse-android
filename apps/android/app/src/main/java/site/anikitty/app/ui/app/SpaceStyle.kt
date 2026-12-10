// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package site.anikitty.app.ui.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import site.anikitty.app.ui.icons.FluentuiSystemIconsPersonOutline
import site.anikitty.app.ui.theme.LocalKittyPalette
import site.anikitty.app.ui.components.KittyAttention
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMotion
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.kittyFloatingChrome
import site.anikitty.app.ui.theme.kittySpringSpec
import site.anikitty.app.ui.theme.kittyStateSpec
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.theme.prefersReducedMotion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.tv.awaitTvFocus
import site.anikitty.app.ui.tv.isTelevision

/** Round AniList picture, the same mark My Space uses next to the name. */
@Composable
fun ProfileMark(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.surface),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "AniList profile",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            site.anikitty.app.ui.components.KittyFace(
                modifier = Modifier.size(size * 0.82f),
                contentDescription = "Profile",
            )
        }
    }
}
// Hairline card: 6dp radius, #292929 edge on #101010.
private val SpaceShape = RoundedCornerShape(12.dp)

/**
 * Press sinks the control, then a spring brings it back. Reduced motion stays still.
 * On a television the same control grows slightly and draws a white focus stroke.
 * [grabFocus] is for the first action on a television screen, such as Play.
 */
fun Modifier.spacePress(onClick: () -> Unit): Modifier =
    spacePressInternal(onClick = onClick, grabFocus = false, onLongClick = null)

fun Modifier.spacePress(onClick: () -> Unit, grabFocus: Boolean): Modifier =
    spacePressInternal(onClick = onClick, grabFocus = grabFocus, onLongClick = null)

/** Same control with a long-press shortcut (null keeps the plain click). */
fun Modifier.spacePress(onClick: () -> Unit, onLongClick: (() -> Unit)?): Modifier =
    spacePressInternal(onClick = onClick, grabFocus = false, onLongClick = onLongClick)

private fun Modifier.spacePressInternal(
    onClick: () -> Unit,
    grabFocus: Boolean,
    onLongClick: (() -> Unit)?,
): Modifier = composed {
    val reduced = prefersReducedMotion()
    val television = isTelevision()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = when {
            !reduced && pressed -> KittyMotion.pressScale
            television && focused && !reduced -> 1.02f
            else -> 1f
        },
        animationSpec = kittySpringSpec(KittySpring.press()),
        label = "press",
    )
    val view = androidx.compose.ui.platform.LocalView.current
    val requester = remember { FocusRequester() }
    if (grabFocus) {
        LaunchedEffect(Unit) { awaitTvFocus(requester) }
    }
    var chain = graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (television) {
        chain = chain
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
    }
    if (grabFocus) {
        chain = chain.focusRequester(requester)
    }
    // A double tap on Back or a title card used to run the action twice (two screens
    // popped, two pages pushed). Taps closer together than this count once.
    val lastTap = remember { longArrayOf(0L) }
    val tapOnce: () -> Boolean = {
        val now = android.os.SystemClock.uptimeMillis()
        val fresh = now - lastTap[0] >= DOUBLE_TAP_GUARD_MS
        if (fresh) lastTap[0] = now
        fresh
    }
    val click = Modifier.clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClick = {
            if (tapOnce()) {
                KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                KittyAttention.nudge(0.25f, 0f)
                onClick()
            }
        },
    )
    chain.then(
        if (onLongClick == null) {
            click
        } else {
            Modifier.combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onLongClick = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    KittyAttention.nudge(0.25f, 0f)
                    onLongClick()
                },
                onClick = {
                    if (tapOnce()) {
                        KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                        KittyAttention.nudge(0.25f, 0f)
                        onClick()
                    }
                },
            )
        },
    )
}

private const val DOUBLE_TAP_GUARD_MS = 250L

/**
 * Floating glass page header — matches Home / Discover / Inbox grammar:
 * optional SpaceHeaderChrome back, uppercase eyebrow, black title, muted subtitle, trailing chrome.
 */
@Composable
fun SpacePageHeader(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    eyebrow: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            // SpaceHeaderChrome cluster — same floating grammar as Home / Discover / Search.
            SpaceHeaderChrome {
                SpaceChromeIcon(onClick = onBack, size = 48.dp) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = if (onBack != null) 10.dp else 8.dp, end = 8.dp),
        ) {
            if (!eyebrow.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = 2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(palette.text.copy(alpha = 0.65f)),
                    )
                    Text(
                        eyebrow.uppercase(),
                        style = site.anikitty.app.ui.theme.KittyType.label,
                        color = palette.muted,
                    )
                }
            }
            Text(
                text = title,
                style = site.anikitty.app.ui.theme.KittyType.title,
                color = palette.text,
                modifier = Modifier.sectionHeading(),
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Capsule floating chrome for header actions — same frost cluster as
 * Home / Discover / Inbox / Continue trailing controls.
 */
@Composable
fun SpaceHeaderChrome(
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .kittyFloatingChrome(shape = RoundedCornerShape(999.dp), elevation = 12.dp)
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/** Glass pill inside [SpaceHeaderChrome] — tap target or status chip. */
@Composable
fun SpaceChromeAction(
    label: String,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(999.dp)
    site.anikitty.app.ui.components.AudioTrackLabel(
        label = label,
        color = when {
            selected -> palette.onAccent
            enabled -> palette.text
            else -> palette.faint
        },
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.1.sp,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(
                if (selected) {
                    Modifier
                        .clip(shape)
                        .background(palette.accent)
                        .border(0.5.dp, palette.accent.copy(alpha = 0.55f), shape)
                } else {
                    Modifier.kittyGlassRail(shape = shape, elevation = 0.dp)
                },
            )
            .then(
                if (onClick != null && enabled) {
                    Modifier.spacePress(onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

/**
 * Circular icon twin of [SpaceChromeAction] — nested inside [SpaceHeaderChrome]
 * or floated alone on hero / continue art / theater chrome (kittyGlassRail, white when selected).
 *
 * The icon inside carries its own description; [label] is the spoken name for a
 * control whose content has none of its own (a spinner while refreshing, say).
 */
@Composable
fun SpaceChromeIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 48.dp,
    label: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalKittyPalette.current
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (selected) {
                    Modifier
                        .clip(CircleShape)
                        .background(palette.accent)
                        .border(0.5.dp, palette.accent.copy(alpha = 0.55f), CircleShape)
                } else {
                    Modifier.kittyGlassRail(shape = CircleShape, elevation = 0.dp)
                },
            )
            .spacePress(onClick)
            .then(
                if (label != null) {
                    Modifier.semantics { contentDescription = label }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Icon + label pill twin of [SpaceChromeAction] — theater dock / floating tools.
 * Optional [trailing] hosts micro chips (e.g. Subs ageHint) without leaving glass grammar.
 * Selected fills white for flagship invert; unselected stays dark glass readable over video.
 */
@Composable
fun SpaceChromePill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalKittyPalette.current
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(
                if (selected) {
                    Modifier
                        .clip(shape)
                        .background(palette.accent)
                        .border(0.5.dp, palette.accent.copy(alpha = 0.55f), shape)
                } else {
                    Modifier.kittyGlassRail(shape = shape, elevation = 0.dp)
                },
            )
            .then(
                if (enabled) {
                    Modifier.spacePress(onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        leading?.invoke()
        Text(
            label,
            color = when {
                selected -> palette.onAccent
                enabled -> palette.text
                else -> palette.faint
            },
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = 0.1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

@Composable
fun SpaceLabel(text: String, padded: Boolean = true) {
    Text(
        text = text,
        modifier = (if (padded) Modifier.padding(horizontal = 20.dp) else Modifier).sectionHeading(),
        style = site.anikitty.app.ui.theme.KittyType.label,
        color = LocalKittyPalette.current.muted,
    )
}

/** Status / toast chip — same frost pill as Sources / Account feedback. */
@Composable
fun SpaceStatusChip(
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKittyPalette.current
    Text(
        label,
        color = palette.muted,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .kittyGlassRail(shape = RoundedCornerShape(999.dp), elevation = 4.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
fun SpaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    grabFocus: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .then(if (onClick != null) Modifier.spacePress(onClick, grabFocus) else Modifier)
            .clip(SpaceShape)
            .background(site.anikitty.app.ui.theme.KittySurfaces.card)
            .border(1.dp, site.anikitty.app.ui.theme.KittyMono.Line, SpaceShape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun SpaceChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val palette = LocalKittyPalette.current
    val text by animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.muted,
        animationSpec = kittyStateSpec(),
        label = "chipText",
    )
    // UI v3 chip: white when selected, otherwise a 1dp #292929 outline over a
    // 2% white wash, at 11/600. The 48dp floor stays for the touch target.
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (selected) palette.accent else Color.White.copy(alpha = 0.02f))
            .border(
                1.dp,
                if (selected) palette.accent else site.anikitty.app.ui.theme.KittyMono.Line,
                shape,
            )
            .spacePress(onClick)
            .semantics { role = Role.RadioButton; this.selected = selected }
            .padding(start = if (icon != null) 12.dp else 13.dp, end = 13.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = text, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = text,
            fontWeight = FontWeight(600),
            fontSize = 11.sp,
            letterSpacing = 0.2.sp,
        )
    }
}
