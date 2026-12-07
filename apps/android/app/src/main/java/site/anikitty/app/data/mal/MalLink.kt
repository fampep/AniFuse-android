// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.mal

import org.json.JSONObject

/**
 * What one device (or the AniFuse account vault) knows about the MyAnimeList
 * link. The link follows the AniFuse account: the vault carries this record, and
 * every device merges it with its own by [mergeMalLink].
 *
 * [linkedAtMs] is when someone last connected, [unlinkedAtMs] when someone last
 * disconnected. The newer of the two says whether the account is linked, so a
 * disconnect on one phone reaches the others, and a later reconnect beats it.
 */
internal data class MalLinkRecord(
    val linkedAtMs: Long = 0L,
    val unlinkedAtMs: Long = 0L,
    val tokens: MalTokens? = null,
    /** When [tokens] were issued; the newest tokens of one link win. */
    val tokensAtMs: Long = 0L,
    val name: String? = null,
    val picture: String? = null,
) {
    /** True when this record says anything about the link at all. */
    val known: Boolean get() = linkedAtMs > 0L || unlinkedAtMs > 0L

    /** Linked, and holding the sign-in that proves it. */
    val connected: Boolean get() = tokens != null && linkedAtMs > unlinkedAtMs

    /** The vault block. Tokens are written only while linked. */
    fun toJson(): JSONObject = JSONObject().apply {
        put("linked_at_ms", linkedAtMs)
        put("unlinked_at_ms", unlinkedAtMs)
        val t = tokens
        if (t != null && connected) {
            put("access", t.access)
            put("refresh", t.refresh)
            put("expires_at_ms", t.expiresAtMs)
            put("tokens_at_ms", tokensAtMs)
            name?.let { put("name", it) }
            picture?.let { put("picture", it) }
        }
    }

    companion object {
        /** Null when [o] is missing or says nothing about the link. */
        fun fromJson(o: JSONObject?): MalLinkRecord? {
            if (o == null) return null
            val linked = o.optLong("linked_at_ms", 0L).coerceAtLeast(0L)
            val unlinked = o.optLong("unlinked_at_ms", 0L).coerceAtLeast(0L)
            if (linked == 0L && unlinked == 0L) return null
            val access = o.optString("access").takeIf { it.isNotBlank() }
            val refresh = o.optString("refresh").takeIf { it.isNotBlank() }
            val tokens = if (access != null && refresh != null) {
                MalTokens(access, refresh, o.optLong("expires_at_ms", 0L))
            } else {
                null
            }
            return MalLinkRecord(
                linkedAtMs = linked,
                unlinkedAtMs = unlinked,
                tokens = tokens,
                tokensAtMs = if (tokens != null) o.optLong("tokens_at_ms", 0L).coerceAtLeast(0L) else 0L,
                name = o.optString("name").takeIf { it.isNotBlank() },
                picture = o.optString("picture").takeIf { it.isNotBlank() },
            )
        }
    }
}

/**
 * Merges this device's [local] record with the account's [remote] one.
 *
 * - The newest event wins. A link is live only when it is strictly newer than
 *   every disconnect, so a tie counts as disconnected.
 * - Tokens come from the side with the newest link; within one link the newest
 *   tokens win. Tokens older than a disconnect are never revived.
 * - A refresh token this device already saw rejected is not adopted again.
 *
 * Pure: the caller applies the result to the device and pushes it to the vault.
 */
internal fun mergeMalLink(
    local: MalLinkRecord,
    remote: MalLinkRecord?,
    rejectedRefresh: String? = null,
): MalLinkRecord {
    if (remote == null || !remote.known) return local
    val unlinked = maxOf(local.unlinkedAtMs, remote.unlinkedAtMs)
    val linked = maxOf(local.linkedAtMs, remote.linkedAtMs)
    if (linked <= unlinked) return MalLinkRecord(linkedAtMs = linked, unlinkedAtMs = unlinked)
    // Only sides that belong to the live link can supply tokens, and a refresh token
    // this phone saw rejected is skipped. Ties go to the local side.
    val best = listOf(local, remote)
        .filter { it.linkedAtMs == linked && it.tokens != null && it.tokens.refresh != rejectedRefresh }
        .maxByOrNull { it.tokensAtMs }
    return MalLinkRecord(
        linkedAtMs = linked,
        unlinkedAtMs = unlinked,
        tokens = best?.tokens,
        tokensAtMs = best?.tokensAtMs ?: 0L,
        name = best?.name,
        picture = best?.picture,
    )
}
