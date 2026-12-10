// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.servers

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The last time a primary resolve had to leave the provider the reader pinned.
 *
 * [ServerCatalog.resolveWithFailover] keeps the selected provider selected and
 * silently plays a fallback for that episode. This remembers the swap so the
 * title page can say which source failed instead of looking like the pinned
 * one played.
 *
 * In memory only: the warning is about the resolve that just happened, and a
 * process restart resolves again from scratch.
 */
object PinnedSourceFallback {
    /** One fallback: the pinned provider, the one that actually won. */
    data class Note(
        val anilistId: Int,
        val episode: Int,
        val pinned: String,
        val used: String,
    )

    private val _latest = MutableStateFlow<Note?>(null)
    val latest: StateFlow<Note?> = _latest.asStateFlow()

    /** Record that [pinned] failed for this episode and [used] played instead. */
    fun note(anilistId: Int, episode: Int, pinned: String, used: String) {
        if (anilistId <= 0 || episode <= 0) return
        val pinnedName = pinned.trim()
        val usedName = used.trim()
        if (pinnedName.isEmpty() || usedName.isEmpty()) return
        _latest.value = Note(anilistId, episode, pinnedName, usedName)
    }

    /** Drop the note for [anilistId] — the pinned provider just won a resolve. */
    fun clear(anilistId: Int) {
        if (_latest.value?.anilistId == anilistId) _latest.value = null
    }
}
