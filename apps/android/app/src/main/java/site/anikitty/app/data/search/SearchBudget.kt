// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.search

/**
 * Share of the Tenrai budget (4 rps / 110 rpm in [site.anikitty.app.data.tenrai.TenraiHttp])
 * that search may spend, so typing never starves title pages and score fills.
 * Sliding 60 s window. Disk-cache hits do not take a token. Pure, unit-tested.
 */
internal class SearchBudget(
    private val perMinute: Int = 30,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val starts = ArrayDeque<Long>()

    @Synchronized fun tryTake(cost: Int = 1): Boolean {
        val now = clock()
        while (starts.isNotEmpty() && now - starts.first() >= 60_000L) starts.removeFirst()
        if (starts.size + cost > perMinute) return false
        repeat(cost) { starts.addLast(now) }
        return true
    }

    @Synchronized fun remaining(): Int {
        val now = clock()
        while (starts.isNotEmpty() && now - starts.first() >= 60_000L) starts.removeFirst()
        return perMinute - starts.size
    }
}
