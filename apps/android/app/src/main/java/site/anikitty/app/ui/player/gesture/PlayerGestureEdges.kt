// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

/**
 * Plex / YouTube-style edge zones for brightness (left) and volume (right).
 * Center stays free for scrub + double-tap seek.
 */
internal const val PLAYER_EDGE_ZONE_FRACTION = 0.18f

internal enum class PlayerEdgeZone {
    Brightness,
    Volume,
    Center,
}

internal fun playerEdgeZone(x: Float, width: Int): PlayerEdgeZone {
    val w = width.coerceAtLeast(1).toFloat()
    val edge = w * PLAYER_EDGE_ZONE_FRACTION
    return when {
        x < edge -> PlayerEdgeZone.Brightness
        x > w - edge -> PlayerEdgeZone.Volume
        else -> PlayerEdgeZone.Center
    }
}

/** Horizontal scrub fraction while dragging across the theater surface. */
internal fun gestureScrubFraction(
    originMs: Long,
    deltaX: Float,
    width: Int,
    durationMs: Long,
): Float {
    val span = durationMs.coerceAtLeast(1L).toFloat()
    val deltaMs = (deltaX / width.coerceAtLeast(1).toFloat()) * span
    val target = (originMs + deltaMs.toLong()).coerceIn(0L, durationMs.coerceAtLeast(0L))
    return (target.toFloat() / span).coerceIn(0f, 1f)
}

/**
 * How far a vertical edge swipe has to travel before volume / brightness
 * moves. [fullRange] is the share of the stage height a finger has to cross
 * for the whole 0..1 range; Normal is the fixed behaviour the player had
 * before this setting existed.
 */
internal enum class PlayerSwipeTravel(val id: Int, val label: String, val fullRange: Float) {
    Short(0, "Short", 0.5f),
    Normal(1, "Normal", 1f),
    Long(2, "Long", 1.5f),
}

/** `anikitty_player` key holding the [PlayerSwipeTravel] id. */
internal const val PLAYER_SWIPE_TRAVEL_KEY = "gesture_swipe_travel"

/** Saved choice, falling back to Normal for anything unknown. */
internal fun playerSwipeTravel(id: Int): PlayerSwipeTravel =
    PlayerSwipeTravel.entries.firstOrNull { it.id == id } ?: PlayerSwipeTravel.Normal

/**
 * Pixels of vertical travel before an edge swipe takes over from a tap.
 * A short swipe must still be a deliberate one, so the slop never drops
 * below a fifth of the old fixed 28px.
 */
internal fun swipeStartSlopPx(travel: PlayerSwipeTravel): Float =
    (28f * travel.fullRange).coerceAtLeast(20f)

/** Stage-height share that maps a finger's travel onto the full 0..1 range. */
internal fun swipeTravelFraction(travel: PlayerSwipeTravel): Float = travel.fullRange
