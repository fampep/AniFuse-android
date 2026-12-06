// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal data class MalTokens(val access: String, val refresh: String, val expiresAtMs: Long) {
    /** Refresh a minute early so a request never leaves with a token that dies in flight. */
    fun needsRefresh(nowMs: Long): Boolean = nowMs >= expiresAtMs - SKEW_MS

    companion object {
        const val SKEW_MS = 60_000L

        /** Parses MAL's token response. Null when a field is missing. */
        fun parse(body: String, nowMs: Long): MalTokens? = runCatching {
            val o = JSONObject(body)
            val access = o.optString("access_token").takeIf { it.isNotBlank() } ?: return null
            val refresh = o.optString("refresh_token").takeIf { it.isNotBlank() } ?: return null
            val expiresIn = o.optLong("expires_in", 3600L).coerceAtLeast(60L)
            MalTokens(access, refresh, nowMs + expiresIn * 1000L)
        }.getOrNull()
    }
}

/** The refresh token was rejected: the person has to connect again. */
internal class MalSignedOutException : IllegalStateException("MyAnimeList signed you out. Connect again.")

/**
 * Hands out a valid access token. Single-flight: when several calls find the
 * token expired (or get a 401) at once, only one refresh runs; the others wait
 * and reuse its result. Pure apart from the injected load/save/refresh.
 */
internal class MalTokenGate(
    private val load: () -> MalTokens?,
    private val save: (MalTokens?) -> Unit,
    private val refresh: suspend (refreshToken: String) -> MalTokens?,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Mutex()

    /** A token good for at least a minute, refreshing first when needed. Null when signed out. */
    suspend fun access(): String? {
        val now = load() ?: return null
        if (!now.needsRefresh(clock())) return now.access
        return refreshed(staleAccess = now.access)
    }

    /**
     * The server answered 401 for [failedAccess]. Refreshes once; when another
     * call already replaced that token, its new token is returned without a
     * second refresh.
     */
    suspend fun afterUnauthorized(failedAccess: String): String? = refreshed(staleAccess = failedAccess)

    private suspend fun refreshed(staleAccess: String): String? = lock.withLock {
        val current = load() ?: return@withLock null
        if (current.access != staleAccess && !current.needsRefresh(clock())) return@withLock current.access
        val next = refresh(current.refresh)
        if (next == null) {
            save(null)
            throw MalSignedOutException()
        }
        save(next)
        next.access
    }
}
