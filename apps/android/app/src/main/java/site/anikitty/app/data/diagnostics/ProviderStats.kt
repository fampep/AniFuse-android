// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.diagnostics

/** Attempts and wins for one provider this process. */
data class ProviderStat(
    val name: String,
    val attempts: Int,
    val wins: Int,
    val averageMs: Long,
    val lastError: String?,
) {
    val winRate: Int
        get() = if (attempts <= 0) 0 else (wins * 100 / attempts)
}

/**
 * Why "is mkissa working?" should not require reading a wall of log lines:
 * every resolve records a win or a miss here, and Diagnostics shows the table.
 * Process-scoped — the point is the current session, not history.
 */
object ProviderStats {
    private val lock = Any()
    private val stats = LinkedHashMap<String, Mutable>()

    fun attempt(
        name: String,
        win: Boolean,
        ms: Long,
        error: String? = null,
    ) {
        val key = name.trim().ifBlank { "Provider" }
        synchronized(lock) {
            val row = stats.getOrPut(key) { Mutable() }
            row.attempts += 1
            row.totalMs += ms.coerceAtLeast(0L)
            if (win) {
                row.wins += 1
                // A recovery clears the old miss. Leaving it under a healthy
                // row made Diagnostics show a failure the provider no longer has.
                row.lastError = null
            } else {
                row.lastError = error
            }
        }
    }

    fun snapshot(): List<ProviderStat> = synchronized(lock) {
        stats.map { (name, row) ->
            ProviderStat(
                name = name,
                attempts = row.attempts,
                wins = row.wins,
                averageMs = if (row.attempts == 0) 0L else row.totalMs / row.attempts,
                lastError = row.lastError,
            )
        }.sortedWith(compareByDescending<ProviderStat> { it.wins }.thenByDescending { it.attempts })
    }

    /**
     * Provider health for resolver ordering. Zero until there is enough
     * evidence; then wins raise it and slow providers sink. Capped so one
     * hot streak cannot outrank the viewer's selected provider.
     */
    fun score(name: String): Int {
        val key = name.trim().ifBlank { "Provider" }
        return synchronized(lock) {
            val row = stats[key] ?: return@synchronized 0
            if (row.attempts < 2) return@synchronized 0
            val winRate = row.wins * 100 / row.attempts
            val avg = if (row.attempts == 0) 0L else row.totalMs / row.attempts
            (winRate * 2 - (avg / 120).toInt()).coerceIn(-80, 160)
        }
    }

    fun clear() {
        synchronized(lock) { stats.clear() }
    }

    private class Mutable {
        var attempts: Int = 0
        var wins: Int = 0
        var totalMs: Long = 0L
        var lastError: String? = null
    }
}
