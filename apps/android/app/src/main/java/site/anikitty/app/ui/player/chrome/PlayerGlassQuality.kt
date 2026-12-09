// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.PlayerChrome
import site.anikitty.app.ui.theme.kittyGlassRail
import site.anikitty.app.ui.tv.isTelevision

/** Compact chip label for Auto / 1080p / 720p rows. */
internal fun glassResolutionChipLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "Auto"
    val auto = trimmed.startsWith("Auto", ignoreCase = true)
    val height = Regex("""(\d{3,4})\s*[pP]""").find(trimmed)?.groupValues?.getOrNull(1)
    return when {
        auto && height != null -> "Auto · ${height}p"
        auto -> "Auto"
        height != null -> "${height}p"
        else -> trimmed.take(18)
    }
}

/**
 * Live ABR rung for the selected Auto chip — matches the theater dock's
 * `Auto · Np` so the Quality sheet does not stay bare "Auto" while ceiling
 * climbs mid-episode.
 */
internal fun glassAutoResolutionLabel(renderedHeight: Int): String {
    val h = renderedHeight.coerceAtLeast(0)
    return when {
        h >= 2160 -> "Auto · 2160p"
        h >= 1440 -> "Auto · 1440p"
        h >= 1080 -> "Auto · 1080p"
        h >= 720 -> "Auto · 720p"
        h > 0 -> "Auto · ${h}p"
        else -> "Auto"
    }
}

/**
 * Quality-sheet option label. Only the selected Auto chip injects live
 * [renderedHeight]; locked height chips and unselected Auto keep [rawLabel]
 * (plus optional Cast suffix already baked into raw).
 */
internal fun glassResolutionOptionLabel(
    id: String,
    rawLabel: String,
    selectedId: String,
    renderedHeight: Int,
): String {
    val selectedAuto = id.equals("auto", ignoreCase = true) &&
        selectedId.equals("auto", ignoreCase = true)
    if (selectedAuto) return glassAutoResolutionLabel(renderedHeight)
    return rawLabel
}

/** TalkBack string for a resolution chip. */
internal fun glassResolutionChipDescription(label: String, selected: Boolean): String =
    if (selected) "$label, selected" else label

/** Secondary line under a source card — server · quality · audio. */
internal fun glassSourceMetaLine(
    serverName: String?,
    quality: String?,
    audio: String?,
    subtitleFallback: String? = null,
): String {
    val primary = listOfNotNull(
        serverName?.takeIf { it.isNotBlank() },
        quality?.takeIf { it.isNotBlank() },
        audio?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    if (primary.isNotBlank()) return primary
    return subtitleFallback?.takeIf { it.isNotBlank() }.orEmpty()
}

/** Race-dock style RTT badge, or null when the host has no sample. */
internal fun glassSourceRttLabel(latencyMs: Long?): String? {
    val ms = latencyMs?.takeIf { it > 0L } ?: return null
    return if (ms >= 1000L) {
        String.format("%.1fs", ms / 1000.0)
    } else {
        "${ms}ms"
    }
}

/**
 * CDN hosts for the open Sources sheet probe wave — playlist mirrors first,
 * optional shadow standby included. Invalid / blank hosts are dropped.
 */
internal fun glassSourceProbeHosts(
    urls: List<String>,
    extraHost: String? = null,
): List<String> {
    val out = LinkedHashSet<String>()
    for (url in urls) {
        val host = site.anikitty.app.data.servers.playableHost(url).trim().lowercase()
        if (host.isNotEmpty() &&
            site.anikitty.app.data.servers.hostProbeUrl(host) != null
        ) {
            out += host
        }
    }
    val extra = extraHost?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    if (extra != null && site.anikitty.app.data.servers.hostProbeUrl(extra) != null) {
        out += extra
    }
    return out.toList()
}

/**
 * Provider id keys derived from a Sources card [PlayableSource.serverName].
 * Display names like "ani.pm" / "AniPM" must still hit [PlaybackHostHealth]
 * bindings stored under the catalog id `anipm`.
 */
internal fun glassSourcesProviderKeys(serverName: String?): List<String> {
    val raw = serverName?.trim().orEmpty()
    if (raw.isEmpty()) return emptyList()
    val lower = raw.lowercase()
    val compact = lower.replace(Regex("[^a-z0-9]"), "")
    return listOf(lower, compact).distinct().filter { it.isNotEmpty() }
}

/** First CDN still bound for any [glassSourcesProviderKeys] of [serverName]. */
internal fun glassSourcesMappedCdn(
    serverName: String?,
    lookup: (providerId: String) -> String?,
): String? {
    for (key in glassSourcesProviderKeys(serverName)) {
        val host = lookup(key)?.trim()?.lowercase().orEmpty()
        if (host.isNotEmpty()) return host
    }
    return null
}

/**
 * Playlist sibling preferred for Sources [HostHealthProbe.kickRemembered].
 * Highest Race-dock [scoreOf] wins; equal scores keep the earlier playlist
 * index so a HOT mirror later in resolve order still leads the probe wave.
 */
internal fun glassSourcesPlaylistPreferredHost(
    playlistHosts: List<String>,
    playing: String,
    mapped: String,
    scoreOf: (String) -> Int = { 0 },
): String? {
    fun clean(raw: String?): String =
        raw?.trim()?.lowercase().orEmpty()
    val candidates = ArrayList<String>(playlistHosts.size)
    for (host in playlistHosts) {
        val key = clean(host)
        if (key.isEmpty() || key == playing || key == mapped) continue
        candidates += key
    }
    if (candidates.isEmpty()) return null
    return candidates.withIndex().minWithOrNull(
        compareByDescending<IndexedValue<String>> { scoreOf(it.value) }
            .thenBy { it.index },
    )?.value
}

/**
 * Shadow preferred for Sources kick only when [shadowStandbyReady] — stale
 * or same-host standby must not pin [HostHealthProbe.kickRemembered].
 */
internal fun glassSourcesShadowPreferredForKick(
    playingHost: String?,
    shadowHost: String?,
    standbyAgeMs: Long,
    freshMs: Long = SHADOW_FRESH_MS,
): String? {
    val playing = playingHost?.trim()?.lowercase().orEmpty()
    val standby = shadowHost?.trim()?.lowercase().orEmpty()
    if (
        !shadowStandbyReady(
            playingHost = playing,
            standbyHost = standby,
            standbyAgeMs = standbyAgeMs,
            freshMs = freshMs,
        )
    ) {
        return null
    }
    return standby
}

/**
 * Preferred host for Sources-sheet [HostHealthProbe.kickRemembered].
 * A site hostname (ani.pm brand page) with no live RTT must not win over
 * STANDBY, sibling playlist edges, or binge affinity seeds — those paint
 * LEAD · ms. Mapped CDN only wins when it itself has a live RTT sample;
 * a brand-page [noteProviderCdn] binding is treated as cold.
 * Playlist peers prefer Race score ([scoreOf]), not forward resolve order.
 */
internal fun glassSourcesPreferredHost(
    playingHost: String?,
    playingLatencyMs: Long?,
    mappedCdn: String? = null,
    mappedLatencyMs: Long? = null,
    playlistHosts: List<String> = emptyList(),
    affinityHosts: List<String> = emptyList(),
    shadowHost: String? = null,
    shadowStandbyAgeMs: Long = -1L,
    scoreOf: (String) -> Int = { 0 },
): String? {
    fun clean(raw: String?): String =
        raw?.trim()?.lowercase().orEmpty()

    val mapped = clean(mappedCdn)
    if (mapped.isNotEmpty() && mappedLatencyMs != null && mappedLatencyMs > 0L) {
        return mapped
    }

    val playing = clean(playingHost)
    if (playing.isNotEmpty() && (playingLatencyMs != null && playingLatencyMs > 0L)) {
        return playing
    }

    glassSourcesShadowPreferredForKick(
        playingHost = playingHost,
        shadowHost = shadowHost,
        standbyAgeMs = shadowStandbyAgeMs,
    )?.let { return it }

    glassSourcesPlaylistPreferredHost(
        playlistHosts = playlistHosts,
        playing = playing,
        mapped = mapped,
        scoreOf = scoreOf,
    )?.let { return it }
    for (host in affinityHosts) {
        val key = clean(host)
        if (key.isNotEmpty() && key != playing && key != mapped) return key
    }
    // Cold mapped (no RTT) still beats a cold brand page as a probe target
    // when nothing else is armed — but only when it differs from playing.
    if (mapped.isNotEmpty() && mapped != playing) return mapped
    return playing.takeIf { it.isNotEmpty() }
}

/**
 * Sources section title — Live race when this episode's playlist is probing;
 * Affinity race only when binge seeds alone are warming the wave.
 */
internal fun glassSourcesSectionLabel(
    playlistHostCount: Int,
    affinityWarm: Boolean,
): String = when {
    playlistHostCount > 0 -> "Sources · Live race"
    affinityWarm -> "Sources · Affinity race"
    else -> "Sources"
}

/**
 * Playlist source pulse — LEAD on the playing row, live ms / HOT / DOWN on
 * the rest. Same vocabulary as the Store Race dock so Sources feels wired.
 */
internal fun glassSourcePulseLabel(
    selected: Boolean,
    latencyMs: Long?,
    score: Int = 0,
    cold: Boolean = false,
): String? = site.anikitty.app.ui.app.raceDockPulseLabel(
    selected = selected,
    cold = cold,
    score = score,
    latencyMs = latencyMs,
)

/**
 * Glass Sources row order — playing index stays LEAD on top; every other
 * mirror sorts like the Store Race dock (higher [PlaybackHostHealth] score
 * rises). Returns playlist indices, never copies the sources.
 */
internal fun glassSourceRowsOrdered(
    count: Int,
    playingIndex: Int,
    scoreOf: (Int) -> Int,
): List<Int> {
    if (count <= 0) return emptyList()
    val pin = playingIndex.takeIf { it in 0 until count }
    val rest = (0 until count).filter { it != pin }
    val ordered = site.anikitty.app.ui.app.raceDockOrdered(rest, scoreOf)
    return if (pin != null) listOf(pin) + ordered else ordered
}

/**
 * Compose identity for a Sources row — playlist index, not visual position,
 * so live reorders keep TV focus / remembered focus on the same mirror.
 */
internal fun glassSourceRowKey(playlistIndex: Int): Int = playlistIndex

/**
 * Resume position for Sources mirror / STANDBY taps. Prefer the live player
 * clock; fall back to [playheadMs] (progress loop). Never use a stale seek/
 * open-frame stamp that lags minutes behind watch time.
 */
internal fun glassStandbyResumeMs(playerPositionMs: Long?, playheadMs: Long): Long =
    phonePlaybackLiveMs(
        playerPositionMs = playerPositionMs ?: -1L,
        positionMs = playheadMs,
        playheadMs = playheadMs,
        resumeAtMs = 0L,
    )

/** Armed shadow failover chip — never LEAD; always STANDBY · ms when probed. */
internal fun glassShadowStandbyLabel(latencyMs: Long?): String =
    site.anikitty.app.ui.app.raceDockStandbyLabel(latencyMs)

/** Meta under a standby card — server · quality · audio · failover. */
internal fun glassShadowStandbyMeta(
    serverName: String?,
    quality: String?,
    audio: String?,
    prefetchHot: Boolean = false,
): String {
    val base = glassSourceMetaLine(serverName, quality, audio)
    val core = if (base.isBlank()) "Failover standby" else "$base · failover"
    return if (prefetchHot) "$core · buffered" else core
}

/**
 * Theater status pill — append STANDBY · ms when a fresh shadow is armed so
 * failover is visible before the Sources sheet opens. [prefetchHot] adds · BUF
 * once the muted shadow ExoPlayer has a warm window in ShadowStandbyCache.
 */
internal fun glassTheaterStatusWithShadow(
    baseParts: List<String>,
    shadowReady: Boolean,
    standbyLatencyMs: Long?,
    prefetchHot: Boolean = false,
): String {
    val parts = ArrayList<String>(baseParts.size + 1)
    for (part in baseParts) {
        if (part.isNotBlank()) parts += part
    }
    if (shadowReady) parts += glassShadowStandbyPrefetchLabel(standbyLatencyMs, prefetchHot)
    return parts.joinToString(" · ")
}

/** Center glass plate while recoverExhausted owns the overlay. */
internal fun glassRefreshOverlayTitle(hostHint: String?): String {
    val host = hostHint?.trim().orEmpty()
    return if (host.isEmpty()) "Looking for a fresh stream…" else "Switching source · $host"
}

/**
 * Meta under the refresh plate. Armed / promoting standby is a handoff, not
 * a cold CDN probe — the amateur "Probing the next healthy CDN" line lied
 * whenever shadowList was already hot.
 */
internal fun glassRefreshOverlayMeta(shadowReady: Boolean): String =
    if (shadowReady) "Handing off to standby" else "Probing the next healthy CDN"

/**
 * Index of [selectedId] in chip ids (case-insensitive). Missing → 0 so Auto /
 * first chip remains the scroll/focus fallback.
 */
internal fun glassChipRowSelectedIndex(ids: List<String>, selectedId: String): Int {
    val want = selectedId.trim().lowercase()
    if (want.isEmpty()) return 0
    val hit = ids.indexOfFirst { it.trim().lowercase() == want }
    return if (hit >= 0) hit else 0
}

/** Source cards: only the selected row claims MenuFocusGate. */
internal fun glassChipRowClaimsInitialFocus(selected: Boolean): Boolean = selected

/**
 * Chip rows: claim by [selectedIndex] (miss falls back to 0) so TV always has
 * a D-pad target even when [selectedId] is not in the list yet.
 */
internal fun glassChipRowClaimsInitialFocusAt(index: Int, selectedIndex: Int): Boolean =
    index >= 0 && index == selectedIndex

/**
 * Compose key for a chip — id alone collides when Cast sidecar captions emit
 * duplicate language+label rows; index keeps siblings distinct while id still
 * moves identity across sticky insert/drop.
 */
internal fun glassChipRowItemKey(id: String, index: Int): String = "$index\u0000$id"

/**
 * Scroll X so [selectedIndex] is fully visible (prefer centered when the chip
 * is narrower than the viewport). Empty / invalid inputs → 0.
 */
internal fun glassChipRowScrollOffsetPx(
    selectedIndex: Int,
    chipWidthsPx: List<Float>,
    spacingPx: Float,
    viewportPx: Float,
    paddingStartPx: Float = 0f,
): Int {
    if (selectedIndex < 0 || chipWidthsPx.isEmpty() || viewportPx <= 0f) return 0
    val index = selectedIndex.coerceIn(0, chipWidthsPx.lastIndex)
    var start = paddingStartPx
    for (i in 0 until index) {
        start += chipWidthsPx[i].coerceAtLeast(0f) + spacingPx.coerceAtLeast(0f)
    }
    val width = chipWidthsPx[index].coerceAtLeast(0f)
    val end = start + width
    val contentEnd = chipWidthsPx.foldIndexed(paddingStartPx) { i, acc, w ->
        acc + w.coerceAtLeast(0f) + if (i < chipWidthsPx.lastIndex) spacingPx.coerceAtLeast(0f) else 0f
    }
    val maxScroll = (contentEnd + paddingStartPx - viewportPx).coerceAtLeast(0f)
    if (width >= viewportPx) return start.coerceIn(0f, maxScroll).toInt()
    // Prefer center; clamp so the chip stays fully inside the viewport.
    val centered = start - (viewportPx - width) / 2f
    val minKeepVisible = (end - viewportPx).coerceAtLeast(0f)
    val maxKeepVisible = start.coerceAtLeast(0f)
    val target = centered.coerceIn(minKeepVisible, maxKeepVisible)
    return target.coerceIn(0f, maxScroll).toInt()
}

@Composable
internal fun GlassResolutionChipRow(
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val television = isTelevision()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val spacingPx = with(density) { 8.dp.toPx() }
    val paddingStartPx = with(density) { 12.dp.toPx() }
    var viewportPx by remember { mutableStateOf(0f) }
    var widthsTick by remember { mutableStateOf(0) }
    val optionIds = options.map { it.first }
    val chipWidths = remember(optionIds) { MutableList(optionIds.size) { 0f } }
    val selectedIndex = glassChipRowSelectedIndex(optionIds, selectedId)
    LaunchedEffect(selectedId, optionIds, viewportPx, widthsTick, television) {
        if (television || viewportPx <= 0f) return@LaunchedEffect
        if (chipWidths.any { it <= 0f }) return@LaunchedEffect
        val target = glassChipRowScrollOffsetPx(
            selectedIndex = selectedIndex,
            chipWidthsPx = chipWidths.toList(),
            spacingPx = spacingPx,
            viewportPx = viewportPx,
            paddingStartPx = paddingStartPx,
        )
        if (scroll.value != target) scroll.scrollTo(target)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportPx = it.width.toFloat() }
            // Horizontal scroll eats D-pad left/right on TV — phone only.
            .horizontalScroll(scroll, enabled = !television)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, (id, label) ->
            // Key by id+index so sticky insert/drop moves identity with the
            // selected chip, while duplicate caption ids stay distinct.
            key(glassChipRowItemKey(id, index)) {
                GlassResolutionChip(
                    label = glassResolutionChipLabel(label),
                    selected = id.equals(selectedId, ignoreCase = true),
                    claimInitialFocus = glassChipRowClaimsInitialFocusAt(index, selectedIndex),
                    onClick = { onSelect(id) },
                    onWidthPx = { w ->
                        if (index in chipWidths.indices && chipWidths[index] != w) {
                            chipWidths[index] = w
                            widthsTick++
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun GlassResolutionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onWidthPx: ((Float) -> Unit)? = null,
    claimInitialFocus: Boolean = glassChipRowClaimsInitialFocus(selected),
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(999.dp)
    var focused by remember { mutableStateOf(false) }
    site.anikitty.app.ui.components.AudioTrackLabel(
        label = label,
        color = if (selected) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        modifier = Modifier
            .onSizeChanged { onWidthPx?.invoke(it.width.toFloat()) }
            .menuInitialFocus(enabled = claimInitialFocus)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(shape)
            .background(
                when {
                    selected -> Color.White
                    focused -> Color.White.copy(alpha = 0.18f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
            )
            .border(
                // Constant 2.dp so focus does not resize the chip (TV-safe).
                width = 2.dp,
                color = when {
                    focused -> Color.White
                    selected -> Color.White.copy(alpha = 0.0f)
                    else -> Color.White.copy(alpha = 0.16f)
                },
                shape = shape,
            )
            .clickable(role = Role.Button) {
                KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                onClick()
            }
            .clearAndSetSemantics {
                contentDescription = glassResolutionChipDescription(label, selected)
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
internal fun GlassSourceCard(
    title: String,
    meta: String,
    rttLabel: String?,
    selected: Boolean,
    onClick: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(9.dp)
    var focused by remember { mutableStateOf(false) }
    // The right-hand pill is the resolution inside the meta line
    // ("server · 1080p · Sub"). Rows with no resolution stay pill-less.
    val quality = remember(meta) {
        Regex("""(\d{3,4}p)""", RegexOption.IGNORE_CASE).find(meta)?.groupValues?.getOrNull(1)
    }
    Row(
        modifier = cardModifier
            .fillMaxWidth()
            // The visual row is ~32dp; keep the tap target at 48dp.
            .heightIn(min = 48.dp)
            .menuInitialFocus(enabled = glassChipRowClaimsInitialFocus(selected))
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(shape)
            .background(if (selected) Color.White.copy(alpha = 0.07f) else Color.Transparent)
            .border(
                width = if (focused) 1.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = shape,
            )
            .clickable(role = Role.Button) {
                KittyHaptics.perform(view, KittyHaptics.Kind.Confirm)
                onClick()
            }
            .clearAndSetSemantics {
                contentDescription = buildString {
                    append(title)
                    if (meta.isNotBlank()) append(", ").append(meta)
                    if (rttLabel != null) append(", ").append(rttLabel)
                    if (selected) append(", selected")
                }
            }
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceRadio(selected = selected)
        Spacer(modifier = Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight(600),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    meta,
                    color = PlayerChrome.Faint,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (rttLabel != null) {
            Text(
                rttLabel,
                color = PlayerChrome.Faint,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (quality != null) {
            Text(
                quality,
                color = KittyMono.Ash,
                fontSize = 9.5.sp,
                maxLines = 1,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .border(1.dp, KittyMono.Line, RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * v3 source radio: a 13dp circle with a 1.5dp #6A6A6A ring; the selected one
 * is a white disc with a 3dp #141416 centre.
 */
@Composable
private fun SourceRadio(selected: Boolean) {
    Box(modifier = Modifier.size(13.dp), contentAlignment = Alignment.Center) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
            Box(
                modifier = Modifier
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141416)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, Color(0xFF6A6A6A), CircleShape),
            )
        }
    }
}
