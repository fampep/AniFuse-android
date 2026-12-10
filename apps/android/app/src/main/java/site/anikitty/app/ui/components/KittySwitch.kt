// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.kittySpringSpec
import site.anikitty.app.ui.theme.kittyStateSpec

/**
 * The AniFuse toggle. Off: #292929 track with a white knob. On: the green
 * accent track with a white knob. The knob travels on a spring and squashes
 * slightly while held. Same call shape as Material's Switch so call sites swap 1:1.
 */
@Composable
fun KittySwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val reduced = prefersReducedMotion()
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val knobX by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = kittySpringSpec(KittySpring.toggle()),
        label = "switchKnob",
    )
    val track by animateColorAsState(
        targetValue = if (checked) KittyGreen else KittyMono.Line,
        animationSpec = kittyStateSpec(),
        label = "switchTrack",
    )
    val squash by animateFloatAsState(
        targetValue = if (pressed && !reduced) 1.18f else 1f,
        animationSpec = kittySpringSpec(KittySpring.press()),
        label = "switchSquash",
    )
    val toggle = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interaction,
            indication = null,
            onValueChange = {
                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                onCheckedChange(it)
            },
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(toggle)
            .padding(vertical = 10.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(track)
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = knobX)
                .size(22.dp)
                .graphicsLayer {
                    scaleX = squash
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                        if (checked) 1f else 0f,
                        0.5f,
                    )
                }
                .clip(CircleShape)
                .background(KittyMono.White),
        )
    }
}
