// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Last focused row of every TV list, keyed by list id.
 *
 * A list is *awaiting* a restore once its last row has left the composition —
 * the screen went away — and until one of its rows takes focus again. The
 * remembered row then asks for focus as soon as it is composed, so coming back
 * to a list lands where the remote left it instead of at the top.
 *
 * Rows opt in through [rememberTvRowFocus]; a list that never registers a row
 * is never remembered and nothing is requested.
 */
object TvFocusMemory {
    private val lastRow = LinkedHashMap<String, String>()
    private val awaiting = LinkedHashSet<String>()
    private val liveRows = HashMap<String, Int>()

    /** A row of [listId] was composed. */
    fun enter(listId: String) {
        liveRows[listId] = (liveRows[listId] ?: 0) + 1
    }

    /** A row of [listId] left the composition; the last one out arms the restore. */
    fun exit(listId: String) {
        val left = (liveRows[listId] ?: 0) - 1
        if (left > 0) {
            liveRows[listId] = left
        } else {
            liveRows.remove(listId)
            if (lastRow.containsKey(listId)) awaiting += listId
        }
    }

    /** [rowKey] of [listId] took focus — the row itself or anything inside it. */
    fun focused(listId: String, rowKey: String) {
        lastRow[listId] = rowKey
        awaiting -= listId
    }

    /** Row key the remote left [listId] on, if any. */
    fun lastRow(listId: String): String? = lastRow[listId]

    /** True while [listId] has come back but nothing has taken focus yet. */
    fun awaiting(listId: String): Boolean = listId in awaiting

    /** The restore has been served; later rows of the same visit must not steal focus. */
    fun restored(listId: String) {
        awaiting -= listId
    }

    /** Drops what is remembered about [listId] (a list whose rows all changed). */
    fun forget(listId: String) {
        lastRow.remove(listId)
        awaiting -= listId
    }
}

/** Modifier plus the requester behind it, so a caller can re-take focus itself. */
class TvRowFocus(
    val requester: FocusRequester,
    val modifier: Modifier,
)

/**
 * Focus memory for one row of a TV list. Put [TvRowFocus.modifier] on the
 * focusable node of the row, before [androidx.compose.foundation.focusable] or
 * a clickable: it records the row whenever it takes focus, and asks for focus
 * again when the list comes back and this row is the remembered one.
 *
 * Rows that are not composed (scrolled far out of a long list) cannot restore
 * themselves; a list that owns its scroll state should scroll to
 * [TvFocusMemory.lastRow] first, as the extension store does.
 *
 * Does nothing on a phone.
 */
@Composable
fun rememberTvRowFocus(listId: String, rowKey: String): TvRowFocus {
    val television = isTelevision()
    val requester = remember { FocusRequester() }
    if (television) {
        DisposableEffect(listId, rowKey) {
            TvFocusMemory.enter(listId)
            onDispose { TvFocusMemory.exit(listId) }
        }
        LaunchedEffect(listId, rowKey) {
            if (!TvFocusMemory.awaiting(listId)) return@LaunchedEffect
            if (TvFocusMemory.lastRow(listId) != rowKey) return@LaunchedEffect
            TvFocusMemory.restored(listId)
            awaitTvFocus(requester)
        }
    }
    val modifier = if (television) {
        Modifier
            .focusRequester(requester)
            .onFocusChanged { if (it.hasFocus) TvFocusMemory.focused(listId, rowKey) }
    } else {
        Modifier
    }
    return TvRowFocus(requester, modifier)
}
