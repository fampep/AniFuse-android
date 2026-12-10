// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * One installed source's answer for one episode.
 *
 * [hasEpisode] is null when nothing is known yet: the source was never asked,
 * or it could not be reached. A source that was never asked must not read as a
 * source without the episode, so unknown stays null and the title page marks
 * only what is actually known.
 */
data class SourceEpisodeAvailability(
    val serverId: String,
    val serverName: String,
    val hasEpisode: Boolean?,
    val sub: Boolean = false,
    val dub: Boolean = false,
)

/**
 * What the resolves already learned about "does this source have this
 * episode".
 *
 * [ServerCatalog.resolveWithFailover] writes one note per source it actually
 * asked: a playable stream means the source has the episode, a soft miss
 * ("does not have this episode", empty sources) means it does not, and a hard
 * provider failure stays unknown because an unreachable site proves nothing
 * either way — see [isHardProviderFailure].
 *
 * Notes live in memory and expire quickly: they describe the resolve that just
 * happened, not a catalogue. [revision] bumps when a note actually changes so
 * an open title page can re-read instead of showing a stale row.
 */
internal object EpisodeSourceAvailability {
    private const val TTL_MS = 30 * 60 * 1000L

    private data class Note(val at: Long, val hasEpisode: Boolean?)

    private val notes = ConcurrentHashMap<String, Note>()
    private val _revision = MutableStateFlow(0)

    /** Bumps whenever a note changes, so a visible page can refresh. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    /** Remember what one source answered for one episode. */
    fun note(anilistId: Int, episode: Int, serverId: String, hasEpisode: Boolean?) {
        if (anilistId <= 0 || episode <= 0 || serverId.isBlank()) return
        val noteKey = key(anilistId, episode, serverId)
        val now = System.currentTimeMillis()
        val current = notes[noteKey]
        // A race asks the same source twice (retry, shadow pass). Only a real
        // change may wake the pages that read this.
        if (current != null && now - current.at <= TTL_MS && current.hasEpisode == hasEpisode) {
            return
        }
        notes[noteKey] = Note(now, hasEpisode)
        _revision.value = _revision.value + 1
    }

    /** What this source last answered, or null when nothing fresh is known. */
    fun recall(anilistId: Int, episode: Int, serverId: String): Boolean? {
        if (anilistId <= 0 || episode <= 0 || serverId.isBlank()) return null
        val noteKey = key(anilistId, episode, serverId)
        val note = notes[noteKey] ?: return null
        if (System.currentTimeMillis() - note.at > TTL_MS) {
            notes.remove(noteKey)
            return null
        }
        return note.hasEpisode
    }

    /** Drop everything for a title — its episode list moved under us. */
    fun forgetTitle(anilistId: Int) {
        if (anilistId <= 0) return
        val needle = "$anilistId:"
        val stale = notes.keys.filter { it.startsWith(needle) }
        if (stale.isEmpty()) return
        stale.forEach { notes.remove(it) }
        _revision.value = _revision.value + 1
    }

    private fun key(anilistId: Int, episode: Int, serverId: String): String =
        "$anilistId:$episode:${serverId.trim().lowercase()}"
}
