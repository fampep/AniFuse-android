// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

/**
 * Glass Race dock labels — selection chrome still marks ownership, but a
 * cold / sunk lead must read DOWN so the dock tells the truth about resolve
 * health instead of painting LEAD · stale-ms over a soft-blocked provider.
 */
internal fun raceDockPulseLabel(
    selected: Boolean,
    cold: Boolean,
    score: Int,
    latencyMs: Long?,
): String? = when {
    cold || score < 0 -> "DOWN"
    selected -> raceDockLeadLabel(latencyMs)
    latencyMs != null && latencyMs > 0L -> "${latencyMs.coerceAtMost(9_999L)}ms"
    score > 0 -> "HOT"
    else -> null
}

/**
 * Animation key for the pulse chip — kind only, so live RTT ms can tick
 * outside AnimatedContent without freezing or ghosting every probe refresh.
 */
internal fun raceDockPulseKind(
    selected: Boolean,
    cold: Boolean,
    score: Int,
    latencyMs: Long?,
): String = when {
    cold || score < 0 -> "down"
    selected -> "lead"
    latencyMs != null && latencyMs > 0L -> "rtt"
    score > 0 -> "hot"
    else -> "none"
}

/** Bounded positive RTT for the live suffix outside the kind animation. */
internal fun raceDockPulseMs(latencyMs: Long?): Long? =
    latencyMs?.takeIf { it > 0L }?.coerceAtMost(9_999L)

/** Selected chip: LEAD, or LEAD · 42ms when a probe has answered. */
internal fun raceDockLeadLabel(latencyMs: Long?): String {
    val ms = raceDockPulseMs(latencyMs)
    return if (ms != null) "LEAD · ${ms}ms" else "LEAD"
}

/** Player Sources standby chip — mirrors LEAD · ms vocabulary. */
internal fun raceDockStandbyLabel(latencyMs: Long?): String {
    val ms = raceDockPulseMs(latencyMs)
    return if (ms != null) "STANDBY · ${ms}ms" else "STANDBY"
}

internal fun <T> raceDockOrdered(
    servers: List<T>,
    scoreOf: (T) -> Int,
): List<T> = servers.sortedByDescending(scoreOf)
