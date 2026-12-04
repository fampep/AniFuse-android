// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.extensions

/**
 * User-defined lookup order for sources (bundled live sites and installed
 * extensions). Pure functions so the merge and move rules are unit-tested
 * without Android.
 *
 * Rules:
 * - Saved ids that are still installed keep their saved rank.
 * - Sources that are not in the saved list yet (new installs, a first run
 *   with no saved order) go to the end, in the order they arrive. That is
 *   today's implicit order, so an untouched install behaves as before.
 * - Saved ids that are no longer installed are dropped.
 * - Duplicates collapse to the first occurrence.
 */
internal fun mergeSourceOrder(saved: List<String>, current: List<String>): List<String> {
    val present = current.toHashSet()
    val kept = LinkedHashSet<String>()
    for (id in saved) if (id in present) kept.add(id)
    for (id in current) kept.add(id)
    return kept.toList()
}

/**
 * Stable sort of [items] by the saved [order]. Items whose id is not in
 * [order] keep their relative position after the ranked ones.
 */
internal fun <T> applySourceOrder(items: List<T>, order: List<String>, id: (T) -> String): List<T> {
    if (items.size < 2 || order.isEmpty()) return items
    val rank = HashMap<String, Int>(order.size)
    order.forEachIndexed { index, key -> rank.putIfAbsent(key, index) }
    val (ranked, unranked) = items.partition { id(it) in rank }
    return ranked.sortedBy { rank.getValue(id(it)) } + unranked
}

/** Moves one entry; out-of-range targets are clamped, a no-op returns the same list. */
internal fun <T> moveSource(list: List<T>, from: Int, to: Int): List<T> {
    if (from !in list.indices) return list
    val target = to.coerceIn(0, list.lastIndex)
    if (target == from) return list
    val out = list.toMutableList()
    out.add(target, out.removeAt(from))
    return out
}

/** Serialises ids for SharedPreferences. Ids never contain a newline. */
internal fun encodeSourceOrder(order: List<String>): String = order.joinToString("\n")

internal fun decodeSourceOrder(raw: String?): List<String> =
    raw.orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
