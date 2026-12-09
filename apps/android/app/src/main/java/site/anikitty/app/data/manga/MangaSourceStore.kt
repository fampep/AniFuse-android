// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Order, on/off state and the adult switch for **manga** sources.
 *
 * Deliberately separate from the streaming source store: manga and anime have
 * their own extensions page, their own lookup order and their own toggles, so
 * dragging a manga source must never move an anime source.
 */
class MangaSourceStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _order = MutableStateFlow(decode(prefs.getString(KEY_ORDER, null)))

    /** Saved lookup order, top first. Only meaningful while [customOrder] is true. */
    val order: StateFlow<List<String>> = _order.asStateFlow()

    private val _customOrder = MutableStateFlow(prefs.getBoolean(KEY_ORDER_CUSTOM, false))

    /** True once the reader dragged a source; before that the bundled order applies. */
    val customOrder: StateFlow<Boolean> = _customOrder.asStateFlow()

    private val _disabled = MutableStateFlow(decode(prefs.getString(KEY_DISABLED, null)).toSet())
    val disabled: StateFlow<Set<String>> = _disabled.asStateFlow()

    private val _adult = MutableStateFlow(prefs.getBoolean(KEY_ADULT, false))

    /** Adult titles are opt-in. Off until the reader turns them on. */
    val adult: StateFlow<Boolean> = _adult.asStateFlow()

    fun setOrder(ids: List<String>) {
        val clean = ids.distinct()
        _order.value = clean
        _customOrder.value = true
        prefs.edit()
            .putString(KEY_ORDER, encode(clean))
            .putBoolean(KEY_ORDER_CUSTOM, true)
            .apply()
    }

    fun resetOrder() {
        _order.value = emptyList()
        _customOrder.value = false
        prefs.edit().remove(KEY_ORDER).putBoolean(KEY_ORDER_CUSTOM, false).apply()
    }

    fun isEnabled(id: String): Boolean = id !in _disabled.value

    fun setEnabled(id: String, enabled: Boolean) {
        val next = _disabled.value.toMutableSet()
        if (enabled) next.remove(id) else next.add(id)
        _disabled.value = next
        prefs.edit().putString(KEY_DISABLED, encode(next.toList())).apply()
    }

    fun enableAll() {
        if (_disabled.value.isEmpty()) return
        _disabled.value = emptySet()
        prefs.edit().remove(KEY_DISABLED).apply()
    }

    fun setAdult(enabled: Boolean) {
        _adult.value = enabled
        prefs.edit().putBoolean(KEY_ADULT, enabled).apply()
    }

    private fun encode(ids: List<String>): String = JSONArray(ids).toString()

    private fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.opt(it) as? String }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFS = "anikitty_manga_sources"
        const val KEY_ORDER = "order"
        const val KEY_ORDER_CUSTOM = "order_custom"
        const val KEY_DISABLED = "disabled"
        const val KEY_ADULT = "adult"
    }
}
