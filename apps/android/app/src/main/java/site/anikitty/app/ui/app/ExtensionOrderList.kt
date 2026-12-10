// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.material.icons.outlined.Delete
import site.anikitty.app.ui.components.IconTextAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import site.anikitty.app.ui.icons.V3Icons
import site.anikitty.app.ui.tv.TvConfirmDialog
import site.anikitty.app.ui.tv.TvFocusMemory
import site.anikitty.app.ui.tv.awaitTvFocus
import site.anikitty.app.ui.tv.isTelevision
import site.anikitty.app.ui.tv.rememberTvRowFocus
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import site.anikitty.app.ui.theme.KittyType
import site.anikitty.app.ui.theme.KittyGreen
import site.anikitty.app.ui.theme.KittyHaptics
import site.anikitty.app.ui.theme.KittyMono
import site.anikitty.app.ui.theme.KittyRadius
import site.anikitty.app.ui.theme.KittySpring
import site.anikitty.app.ui.theme.KittySurfaces
import site.anikitty.app.ui.theme.prefersReducedMotion
import site.anikitty.app.ui.theme.kittySpringSpec
import site.anikitty.app.ui.theme.kittyStateSpec

/** Lazy item key for one reorderable extension row. */
internal fun extensionRowKey(id: String): String = "ext-row-$id"

/**
 * Default TV focus-memory id for the source / extension order rows. Both the
 * settings Extensions page and the manga sources page use it; a caller that
 * shows two such lists at once passes its own [ExtensionOrderRow.tvListId].
 */
internal const val TV_SOURCE_ORDER_LIST = "source-order"

/**
 * UI v3 extension icon: an 8dp plate on a #101010 fill with a #292929 edge.
 * The shared ExtensionIcon plate clips at 10dp, so v3 rows use this one.
 */
@Composable
internal fun V3ExtensionIcon(
    iconUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val shape = RoundedCornerShape(KittyRadius.xs)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(KittyMono.Coal)
            .border(1.dp, KittyMono.Line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!iconUrl.isNullOrBlank()) {
            AsyncImage(
                model = iconUrl,
                contentDescription = contentDescription,
                modifier = Modifier.size(size).clip(shape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                V3Icons.Extensions,
                contentDescription = contentDescription,
                tint = KittyMono.Silver,
                modifier = Modifier.size(size * 0.48f),
            )
        }
    }
}

private const val ROW_KEY_PREFIX = "ext-row-"

/**
 * Drag state for the extension rows that live directly in the settings page's
 * LazyColumn. The dragged row is translated to follow the finger in viewport
 * coordinates, so reorders and edge auto-scroll never make it jump. Swaps are
 * reported to the caller as (draggedId, targetId); the caller owns the list.
 */
@Stable
internal class ExtensionDragState(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val edgeZonePx: Float,
    private val onSwap: (draggedId: String, targetId: String) -> Unit,
    private val onCommit: () -> Unit,
    private val onHaptic: (KittyHaptics.Kind) -> Unit,
) {
    var draggingId by mutableStateOf<String?>(null)
        private set

    private var startOffset by mutableFloatStateOf(0f)
    private var delta by mutableFloatStateOf(0f)
    private var autoScroll: Job? = null

    /** Visible key order right after the last swap; no second swap until the layout reflects it. */
    private var swappedAtOrder: List<Any>? = null

    fun start(id: String) {
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == extensionRowKey(id) } ?: return
        draggingId = id
        swappedAtOrder = null
        startOffset = info.offset.toFloat()
        delta = 0f
        onHaptic(KittyHaptics.Kind.Confirm)
        autoScroll?.cancel()
        autoScroll = scope.launch {
            while (isActive && draggingId != null) {
                val speed = edgeSpeed()
                if (speed != 0f) listState.scrollBy(speed)
                checkSwap()
                delay(16)
            }
        }
    }

    fun dragBy(dy: Float) {
        if (draggingId == null) return
        delta += dy
        checkSwap()
    }

    fun end() {
        if (draggingId == null) return
        draggingId = null
        autoScroll?.cancel()
        autoScroll = null
        onHaptic(KittyHaptics.Kind.Tick)
        onCommit()
    }

    /** Pixels the dragged row sits away from its list slot, for graphicsLayer. */
    fun translationFor(id: String): Float {
        if (draggingId != id) return 0f
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == extensionRowKey(id) }
            ?: return 0f
        return startOffset + delta - info.offset
    }

    private fun edgeSpeed(): Float {
        val id = draggingId ?: return 0f
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == extensionRowKey(id) }
            ?: return 0f
        val layout = listState.layoutInfo
        val top = startOffset + delta
        val bottom = top + info.size
        val nearTop = (layout.viewportStartOffset + edgeZonePx) - top
        val nearBottom = bottom - (layout.viewportEndOffset - edgeZonePx)
        return when {
            nearTop > 0f -> -(nearTop / edgeZonePx).coerceAtMost(1f) * MAX_SCROLL_PX
            nearBottom > 0f -> (nearBottom / edgeZonePx).coerceAtMost(1f) * MAX_SCROLL_PX
            else -> 0f
        }
    }

    private fun checkSwap() {
        val id = draggingId ?: return
        val items = listState.layoutInfo.visibleItemsInfo
        if (items.map { it.key } == swappedAtOrder) return
        val dragged = items.firstOrNull { it.key == extensionRowKey(id) } ?: return
        val center = startOffset + delta + dragged.size / 2f
        val target = items.firstOrNull { item ->
            val key = item.key as? String
            key != null && key.startsWith(ROW_KEY_PREFIX) && key != extensionRowKey(id) &&
                center >= item.offset && center <= item.offset + item.size
        } ?: return
        swappedAtOrder = items.map { it.key }
        onSwap(id, (target.key as String).removePrefix(ROW_KEY_PREFIX))
        onHaptic(KittyHaptics.Kind.Tick)
    }

    private companion object {
        const val MAX_SCROLL_PX = 22f
    }
}

@Composable
internal fun rememberExtensionDragState(
    listState: LazyListState,
    onSwap: (draggedId: String, targetId: String) -> Unit,
    onCommit: () -> Unit,
): ExtensionDragState {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val view = LocalView.current
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val swap = androidx.compose.runtime.rememberUpdatedState(onSwap)
    val commit = androidx.compose.runtime.rememberUpdatedState(onCommit)
    return remember(listState) {
        ExtensionDragState(
            listState = listState,
            scope = scope,
            edgeZonePx = edge,
            onSwap = { a, b -> swap.value(a, b) },
            onCommit = { commit.value() },
            onHaptic = { KittyHaptics.perform(view, it) },
        )
    }
}

/** What the page really knows about a source. Never a per-title guess. */
internal enum class ExtensionHealth { Healthy, Unreachable, Off }

/** Totals for the Extensions header and summary card. */
internal data class ExtensionCounts(val total: Int, val healthy: Int, val unreachable: Int, val off: Int)

/** Above this many rows the Extensions page shows a search field. */
internal const val EXT_SEARCH_MIN = 6

/**
 * One numbered, draggable extension card (extensions.jpg concept): grey
 * priority number, thumbnail, name, a status line from real provider health,
 * a monochrome toggle and a six-dot drag handle. Long-press anywhere or drag
 * the handle. TalkBack gets Move up / Move down actions.
 *
 * On a TV the grip becomes the row's reorder control: while it holds focus,
 * D-pad up / down (and channel up / down from anywhere in the row) move the row
 * one place, keep focus on it and announce the new position. Uninstall asks for
 * confirmation first.
 */
@Composable
internal fun ExtensionOrderRow(
    id: String,
    name: String,
    iconUrl: String?,
    kind: String,
    version: String?,
    position: Int,
    count: Int,
    health: ExtensionHealth,
    drag: ExtensionDragState,
    dragEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onUninstall: (() -> Unit)?,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** Which list this row belongs to, for TV focus memory. */
    tvListId: String = TV_SOURCE_ORDER_LIST,
) {
    val reduced = prefersReducedMotion()
    val dragging = drag.draggingId == id
    val enabled = health != ExtensionHealth.Off
    val shape = RoundedCornerShape(KittyRadius.sm)
    val television = isTelevision()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    // On a TV the grip is the row's D-pad target: it carries the focus memory and
    // the up / down reorder. Left / right still walk the switch and the actions,
    // which stay siblings of the grip.
    val gripFocus = rememberTvRowFocus(tvListId, extensionRowKey(id))
    var gripFocused by remember { mutableStateOf(false) }
    var confirmUninstall by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(
        targetValue = if (dragging && !reduced) 1.03f else 1f,
        animationSpec = kittySpringSpec(KittySpring.press()),
        label = "extLift",
    )
    val outline by animateColorAsState(
        targetValue = if (dragging) KittyMono.White else KittyMono.Line,
        animationSpec = kittyStateSpec(),
        label = "extOutline",
    )
    val statusText = when (health) {
        ExtensionHealth.Healthy -> "Healthy"
        ExtensionHealth.Unreachable -> "Unreachable"
        ExtensionHealth.Off -> "Off"
    }

    /** One move, from the D-pad or a TalkBack action: reorder, announce, keep focus. */
    fun moveRow(up: Boolean) {
        val move = (if (up) onMoveUp else onMoveDown) ?: return
        move()
        val landed = if (up) position - 1 else position + 1
        runCatching { view.announceForAccessibility("$name moved to position $landed of $count") }
        if (television) {
            scope.launch {
                delay(60)
                awaitTvFocus(gripFocus.requester)
            }
        }
    }

    /** Uninstall asks first on a TV, where a mis-press is easy. */
    fun askUninstall() {
        val uninstall = onUninstall ?: return
        if (television) confirmUninstall = true else uninstall()
    }

    val actions = buildList {
        if (onMoveUp != null) add(CustomAccessibilityAction("Move up") { moveRow(true); true })
        if (onMoveDown != null) add(CustomAccessibilityAction("Move down") { moveRow(false); true })
        if (onRetry != null) add(CustomAccessibilityAction("Check again") { onRetry(); true })
        if (onUninstall != null) add(CustomAccessibilityAction("Uninstall") { askUninstall(); true })
    }
    // Outer box is the slot. While lifted it shows the dashed drop marker.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .zIndex(if (dragging) 1f else 0f)
            .drawBehind {
                if (dragging) {
                    drawRoundRect(
                        color = KittyMono.Ash,
                        cornerRadius = CornerRadius(KittyRadius.sm.toPx()),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                        size = Size(size.width, size.height),
                    )
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = drag.translationFor(id)
                    scaleX = lift
                    scaleY = lift
                }
                .clip(shape)
                .background(if (dragging) KittySurfaces.raised else KittySurfaces.card)
                .border(
                    width = if (television && gripFocused) 2.dp else 1.dp,
                    color = if (television && gripFocused) KittyMono.White else outline,
                    shape = shape,
                )
                .then(
                    if (television) {
                        // The row itself takes no focus — the grip, the switch and the
                        // actions stay siblings — but it remembers which row the remote
                        // was on and hands the reorder keys to the row.
                        Modifier
                            .onFocusChanged { state ->
                                if (state.hasFocus) {
                                    TvFocusMemory.focused(tvListId, extensionRowKey(id))
                                }
                            }
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                val pressed = event.key
                                val channel = pressed == Key.ChannelUp || pressed == Key.ChannelDown ||
                                    pressed == Key.PageUp || pressed == Key.PageDown
                                val up = pressed == Key.DirectionUp ||
                                    pressed == Key.ChannelUp || pressed == Key.PageUp
                                val down = pressed == Key.DirectionDown ||
                                    pressed == Key.ChannelDown || pressed == Key.PageDown
                                if (!up && !down) return@onPreviewKeyEvent false
                                // D-pad up / down reorders while the move grip holds focus;
                                // from the switch or an action, up / down still walks the
                                // list. Channel keys reorder from anywhere in the row.
                                if (!gripFocused && !channel) return@onPreviewKeyEvent false
                                // No move that way: let the key through so focus can leave.
                                if ((if (up) onMoveUp else onMoveDown) == null) {
                                    return@onPreviewKeyEvent false
                                }
                                moveRow(up)
                                true
                            }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (dragEnabled) {
                        Modifier.pointerInput(id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { drag.start(id) },
                                onDrag = { change, amount ->
                                    change.consume()
                                    drag.dragBy(amount.y)
                                },
                                onDragEnd = { drag.end() },
                                onDragCancel = { drag.end() },
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = "$name, $kind, $statusText"
                    stateDescription = "Position $position of $count"
                    customActions = actions
                }
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (enabled) 1f else 0.4f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    position.toString(),
                    style = KittyType.section,
                    color = if (position <= 5) KittyMono.White else KittyMono.Silver,
                    modifier = Modifier.width(28.dp),
                )
                V3ExtensionIcon(iconUrl = iconUrl, contentDescription = null, size = 48.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 8.dp),
                ) {
                    Text(
                        name,
                        style = KittyType.button,
                        color = KittyMono.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusDot(filled = health == ExtensionHealth.Healthy)
                        Text(
                            listOfNotNull(statusText, kind, version?.let { "v$it" }).joinToString(" · "),
                            style = KittyType.meta,
                            color = KittyMono.Ash,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    if (onRetry != null || onUninstall != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            // Unreachable sources sit out the race for a while; this clears
                            // the marks so the next lookup tries them again.
                            if (onRetry != null) {
                                IconTextAction(
                                    Icons.Outlined.Refresh,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .spacePress(onRetry),
                                    tint = KittyMono.White,
                                ) {
                                    Text("Check again", color = KittyMono.White, style = KittyType.button)
                                }
                            }
                            if (onUninstall != null) {
                                IconTextAction(
                                    Icons.Outlined.Delete,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .spacePress(onClick = { askUninstall() }),
                                    tint = KittyMono.Ash,
                                ) {
                                    Text("Uninstall", color = KittyMono.Ash, style = KittyType.button)
                                }
                            }
                        }
                    }
                }
            }
            MonoSwitch(checked = enabled, onCheckedChange = onToggle)
            DragHandle(
                enabled = dragEnabled,
                onDragStart = { drag.start(id) },
                onDrag = { drag.dragBy(it) },
                onDragEnd = { drag.end() },
                modifier = if (television) {
                    // The grip is what the remote moves: focus memory, then up / down.
                    Modifier
                        .then(gripFocus.modifier)
                        .onFocusChanged { gripFocused = it.isFocused }
                        .focusable()
                } else {
                    Modifier
                },
            )
        }
    }
    if (confirmUninstall) {
        TvConfirmDialog(
            title = "Uninstall $name?",
            body = "It leaves the lookup order and stops joining playback. " +
                "You can install it again from the store.",
            confirmLabel = "Uninstall",
            onConfirm = {
                confirmUninstall = false
                onUninstall?.invoke()
            },
            onDismiss = { confirmUninstall = false },
        )
    }
}

/** Fixed last row for the hosted fallback. It is always checked after every other source. */
@Composable
internal fun ExtensionFallbackRow(name: String, iconUrl: String?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, shape)
            .semantics(mergeDescendants = true) {
                contentDescription = "$name, fallback, always checked last"
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp))
        V3ExtensionIcon(iconUrl = iconUrl, contentDescription = null, size = 48.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(name, style = KittyType.button, color = KittyMono.White)
            Text(
                "Fallback · always checked last",
                style = KittyType.meta,
                color = KittyMono.Ash,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * extensions.jpg stat strip: three counts in one hairline card, split by #292929 rules.
 * Every number comes from the rows below it; nothing is estimated.
 */
@Composable
internal fun ExtensionSummaryCard(
    total: Int,
    healthy: Int,
    unreachable: Int,
    off: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KittyRadius.sm)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(shape)
            .background(KittySurfaces.card)
            .border(1.dp, KittyMono.Line, shape)
            .height(IntrinsicSize.Min)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append("$total sources, $healthy healthy")
                    if (unreachable > 0) append(", $unreachable unreachable")
                    if (off > 0) append(", $off off")
                }
            }
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The third slot shows whichever problem the user can act on: unreachable first, then off.
        val third = when {
            unreachable > 0 -> unreachable to "Unreachable"
            else -> off to "Off"
        }
        listOf(total to "Sources", healthy to "Healthy", third).forEachIndexed { i, (value, label) ->
            if (i > 0) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(KittyMono.LineSoft),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (label == "Healthy" && value > 0) {
                        StatusDot(filled = true)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(value.toString(), color = KittyMono.White, style = KittyType.heading)
                }
                Text(
                    label,
                    color = KittyMono.Silver,
                    style = KittyType.caption,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusDot(filled: Boolean) {
    Box(
        Modifier
            .size(10.dp)
            .clip(CircleShape)
            .then(
                if (filled) {
                    // Healthy is an active state: the one muted green, per spec-v2 extensions.
                    Modifier.background(KittyGreen)
                } else {
                    Modifier.border(1.5.dp, KittyMono.Silver, CircleShape)
                },
            ),
    )
}

/** Extension toggle: white track and black knob when on, #292929 track and grey knob when off. */
@Composable
private fun MonoSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val view = LocalView.current
    val television = isTelevision()
    var focused by remember { mutableStateOf(false) }
    val knobX by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = kittySpringSpec(KittySpring.toggle()),
        label = "monoKnob",
    )
    val track by animateColorAsState(
        targetValue = if (checked) KittyMono.White else KittyMono.Line,
        animationSpec = kittyStateSpec(),
        label = "monoTrack",
    )
    val knob by animateColorAsState(
        targetValue = if (checked) KittyMono.Black else KittyMono.Silver,
        animationSpec = kittyStateSpec(),
        label = "monoKnobColor",
    )
    Box(
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = {
                    KittyHaptics.perform(view, KittyHaptics.Kind.Tick)
                    onCheckedChange(it)
                },
            )
            // 30dp track + 9dp either side = a 48dp touch target.
            .padding(vertical = 9.dp, horizontal = 4.dp)
            .size(width = 52.dp, height = 30.dp)
            .clip(CircleShape)
            .background(track)
            // A remote needs to see which control has focus.
            .border(if (television && focused) 2.dp else 0.dp, KittyMono.White, CircleShape)
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = knobX)
                .size(22.dp)
                .clip(CircleShape)
                .background(knob),
        )
    }
}

/** Six-dot grip. Dragging it starts the reorder at once, no long-press needed. */
@Composable
private fun DragHandle(
    enabled: Boolean,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A remote cannot drag, so the grip shows what the D-pad does instead.
    val television = isTelevision()
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 48.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDrag = { change, amount ->
                                change.consume()
                                onDrag(amount.y)
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd,
                        )
                    }
                } else {
                    Modifier
                },
            )
            // TV: focus requester, focus memory and focusable, in that order.
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (television) {
            Canvas(Modifier.size(width = 14.dp, height = 22.dp)) {
                val stroke = Stroke(width = 1.6.dp.toPx())
                val w = size.width
                val h = size.height
                val up = Path().apply {
                    moveTo(w * 0.08f, h * 0.36f)
                    lineTo(w * 0.5f, h * 0.1f)
                    lineTo(w * 0.92f, h * 0.36f)
                }
                val down = Path().apply {
                    moveTo(w * 0.08f, h * 0.64f)
                    lineTo(w * 0.5f, h * 0.9f)
                    lineTo(w * 0.92f, h * 0.64f)
                }
                drawPath(up, color = Color(0xFFA1A1A1), style = stroke)
                drawPath(down, color = Color(0xFFA1A1A1), style = stroke)
            }
        } else {
            Canvas(Modifier.size(width = 14.dp, height = 22.dp)) {
                val r = 1.8.dp.toPx()
                val xs = listOf(size.width * 0.18f, size.width * 0.82f)
                val ys = listOf(size.height * 0.1f, size.height * 0.5f, size.height * 0.9f)
                for (x in xs) for (y in ys) drawCircle(Color(0xFFA1A1A1), radius = r, center = Offset(x, y))
            }
        }
    }
}

/** White "Add extension" pill from the concept. */
@Composable
internal fun AddExtensionPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(56.dp)
            .spacePress(onClick)
            .clip(RoundedCornerShape(999.dp))
            .background(KittyMono.White),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(V3Icons.Plus, contentDescription = null, tint = KittyMono.Black, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add extension", style = KittyType.button, color = KittyMono.Black)
        }
    }
}

/** Quiet text action under the pill. */
@Composable
internal fun ExtensionTextAction(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .spacePress(onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = KittyMono.Silver, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            style = KittyType.button,
            color = KittyMono.Silver,
        )
    }
}

