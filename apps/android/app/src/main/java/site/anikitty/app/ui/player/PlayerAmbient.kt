// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Soft poster light behind a letterboxed video. A low-resolution request plus
 * a heavy blur gives the 4:3 titles a modern ambient frame without another
 * full-size bitmap in memory. The player surface drops its black shutter so
 * the side bars are this wash instead of flat black.
 */
@Composable
internal fun PlayerAmbientBackdrop(
    url: String?,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrBlank()) return
    val context = LocalContext.current
    Box(modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(url)
                .size(96)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(
                    radius = 64.dp,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded,
                )
                .graphicsLayer {
                    // Overscan keeps the blurred edges out of the frame.
                    scaleX = 1.18f
                    scaleY = 1.18f
                    alpha = 0.72f
                },
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.26f),
                            Color.Black.copy(alpha = 0.44f),
                            Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                ),
        )
    }
}
