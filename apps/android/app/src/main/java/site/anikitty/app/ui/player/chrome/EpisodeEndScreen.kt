// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.data.net.runCatchingCancellable
import site.anikitty.app.data.ratings.EpisodeRatings
import site.anikitty.app.ui.components.EpisodeSlide
import site.anikitty.app.ui.components.KittyImage
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyMono

/**
 * Full-screen end of episode: the show's art fading into the page, the XP
 * line, an Up next card with a countdown ring, Play now / Stay, and five
 * stars to rate the episode just finished (synced to the account when signed
 * in, kept on the device otherwise).
 */
@Composable
internal fun EpisodeEndScreen(
    title: String,
    anilistId: Int,
    finishedEpisode: Int,
    nextEpisode: Int,
    nextSlide: EpisodeSlide?,
    art: String?,
    secondsLeft: Int,
    totalSeconds: Int,
    busy: Boolean,
    xpLine: String?,
    onPlayNow: () -> Unit,
    onStay: () -> Unit,
    onClose: () -> Unit,
    accountStore: site.anikitty.app.data.account.AccountStore? = null,
    accountApi: site.anikitty.app.data.account.AccountApi? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedInToken = accountStore?.sessionToken?.takeIf { it.isNotBlank() }
    var stars by remember(anilistId, finishedEpisode) {
        mutableIntStateOf(EpisodeRatings.get(context, anilistId, finishedEpisode))
    }
    // Signed in: the account is the source of truth. A rating made on another
    // device lands here; a rating made offline is pushed up on the next open.
    LaunchedEffect(anilistId, finishedEpisode, signedInToken) {
        val api = accountApi ?: return@LaunchedEffect
        val token = signedInToken ?: return@LaunchedEffect
        val local = EpisodeRatings.get(context, anilistId, finishedEpisode)
        val remote = runCatchingCancellable { api.episodeRatings(token, anilistId) }.getOrNull()
            ?: return@LaunchedEffect
        val server = remote[finishedEpisode] ?: 0
        when {
            server > 0 && server != local -> {
                EpisodeRatings.set(context, anilistId, finishedEpisode, server)
                stars = server
            }
            server == 0 && local > 0 -> {
                runCatchingCancellable { api.putEpisodeRating(token, anilistId, finishedEpisode, local) }
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .background(KittyMono.Black)
            // Swallow taps so the stage below does not toggle its controls.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        KittyImage(
            url = art,
            contentDescription = null,
            widthPx = 1280,
            heightPx = 720,
            placeholder = KittyMono.Black,
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(362.dp)
                .background(
                    Brush.verticalGradient(
                        0f to KittyMono.Black.copy(alpha = 0.35f),
                        0.55f to KittyMono.Black.copy(alpha = 0.7f),
                        1f to KittyMono.Black,
                    ),
                ),
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title.uppercase(),
                        color = KittyMono.Silver,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Episode $finishedEpisode finished",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                EndCircleButton(Icons.Outlined.Close, "Close player", onClose)
            }
            if (!xpLine.isNullOrBlank()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Bolt, contentDescription = null, tint = KittyGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(xpLine, color = KittyGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(28.dp))
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                if (nextEpisode > 0) {
                    UpNextCard(
                        nextEpisode = nextEpisode,
                        slide = nextSlide,
                        art = art,
                        secondsLeft = secondsLeft,
                        totalSeconds = totalSeconds,
                        busy = busy,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EndPill(
                            label = if (busy) "Loading…" else "Play now",
                            icon = Icons.Outlined.PlayArrow,
                            filled = true,
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            onClick = onPlayNow,
                        )
                        EndPill(
                            label = "Not now",
                            icon = Icons.Outlined.Pause,
                            filled = false,
                            enabled = true,
                            modifier = Modifier.weight(1f),
                            onClick = onStay,
                        )
                    }
                } else {
                    Text(
                        "That was the last episode.",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (signedInToken != null) {
                            "The series is finished. Your rating is saved to your account."
                        } else {
                            "The series is finished. Your rating stays on this device."
                        },
                        color = KittyMono.Silver,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    EndPill(
                        label = "Back to title",
                        icon = Icons.Outlined.Close,
                        filled = true,
                        enabled = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onClose,
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "RATE THIS EPISODE",
                    color = KittyMono.Ash,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 1..5) {
                        val on = i <= stars
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    val next = if (stars == i) 0 else i
                                    stars = next
                                    EpisodeRatings.set(context, anilistId, finishedEpisode, next)
                                    signedInToken?.let { token ->
                                        accountApi?.let { api ->
                                            scope.launch {
                                                runCatchingCancellable {
                                                    api.putEpisodeRating(token, anilistId, finishedEpisode, next)
                                                }
                                            }
                                        }
                                    }
                                }
                                .semantics { contentDescription = "Rate $i of 5" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (on) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = null,
                                tint = if (on) Color.White else KittyMono.Ash,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
                if (stars > 0) {
                    Text(
                        "Saved on this device",
                        color = KittyMono.Ash,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UpNextCard(
    nextEpisode: Int,
    slide: EpisodeSlide?,
    art: String?,
    secondsLeft: Int,
    totalSeconds: Int,
    busy: Boolean,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KittyImage(
            url = slide?.imageUrl ?: art,
            contentDescription = null,
            widthPx = 320,
            heightPx = 180,
            modifier = Modifier
                .width(96.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text("UP NEXT", color = KittyGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Episode $nextEpisode", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            val name = slide?.title?.takeIf { it.isNotBlank() && it != "Episode $nextEpisode" }
            if (name != null) {
                Text(name, color = KittyMono.Silver, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            slide?.runtimeMinutes?.takeIf { it > 0 }?.let { minutes ->
                Text("$minutes min", color = KittyMono.Ash, fontSize = 12.sp)
            }
        }
        CountdownRing(secondsLeft = if (busy) 0 else secondsLeft, totalSeconds = totalSeconds, busy = busy)
    }
}

@Composable
private fun CountdownRing(secondsLeft: Int, totalSeconds: Int, busy: Boolean) {
    val fraction = endCountdownFraction(secondsLeft, totalSeconds)
    Box(
        Modifier
            .size(48.dp)
            .semantics {
                contentDescription = when {
                    busy -> "Loading next episode"
                    secondsLeft > 0 -> "Starts in $secondsLeft seconds"
                    else -> "Next episode ready"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 3.dp.toPx()
            val inset = w / 2
            val arc = Size(size.width - w, size.height - w)
            drawArc(KittyMono.Line, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(
                KittyGreen, -90f, 360f * fraction, false, Offset(inset, inset), arc,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        Text(
            if (secondsLeft > 0) "$secondsLeft" else "",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun EndPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .height(52.dp)
            .clip(shape)
            .background(if (filled) Color.White else Color.Transparent)
            .border(1.dp, if (filled) Color.White else KittyMono.Ash, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) Color.Black else Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (filled) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EndCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.56f))
            .border(1.dp, KittyMono.Line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Share of the countdown still to run, 0..1. */
internal fun endCountdownFraction(secondsLeft: Int, totalSeconds: Int): Float =
    if (totalSeconds <= 0) 0f else (secondsLeft.toFloat() / totalSeconds).coerceIn(0f, 1f)
