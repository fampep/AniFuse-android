// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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

    private val _seriesSources = MutableStateFlow(decodeSeries(prefs.getString(KEY_SERIES_SOURCE, null)))

    /**
     * Where a series was last read, by [mangaSeriesKey] of its title.
     *
     * The same series often lives on more than one source, and every source
     * knows it by a different id, so what is remembered is the pair: which
     * source, and the id that source uses.
     */
    fun lastSeriesSource(seriesKey: String): MangaSeriesSource? =
        _seriesSources.value[seriesKey]
            ?.takeIf { it.sourceId.isNotBlank() && it.mangaId.isNotBlank() }

    /**
     * Remembers that [summary] was read on its own source. The newest entry
     * wins, and the store keeps only the most recent few hundred series so it
     * cannot grow without bound.
     */
    fun rememberSeriesSource(summary: MangaSummary) {
        val key = mangaSeriesKey(summary.title)
        if (key.isBlank() || summary.sourceId.isBlank() || summary.id.isBlank()) return
        val current = _seriesSources.value
        val known = current[key]
        if (known != null && known.sourceId == summary.sourceId && known.mangaId == summary.id) return
        val next = LinkedHashMap(current)
        next.remove(key)
        next[key] = MangaSeriesSource(
            sourceId = summary.sourceId,
            mangaId = summary.id,
            title = summary.title,
            coverUrl = summary.coverUrl,
            isAdult = summary.isMature,
        )
        while (next.size > MAX_SERIES_SOURCES) {
            val oldest = next.keys.first()
            next.remove(oldest)
        }
        _seriesSources.value = next
        prefs.edit().putString(KEY_SERIES_SOURCE, encodeSeries(next)).apply()
    }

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

    private fun encodeSeries(rows: Map<String, MangaSeriesSource>): String {
        val json = JSONObject()
        rows.forEach { (key, row) ->
            json.put(
                key,
                JSONObject()
                    .put("sourceId", row.sourceId)
                    .put("mangaId", row.mangaId)
                    .put("title", row.title)
                    .put("coverUrl", row.coverUrl ?: "")
                    .put("isAdult", row.isAdult),
            )
        }
        return json.toString()
    }

    private fun decodeSeries(raw: String?): Map<String, MangaSeriesSource> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val out = LinkedHashMap<String, MangaSeriesSource>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val row = json.optJSONObject(key) ?: continue
                val sourceId = row.optString("sourceId")
                val mangaId = row.optString("mangaId")
                if (sourceId.isBlank() || mangaId.isBlank()) continue
                out[key] = MangaSeriesSource(
                    sourceId = sourceId,
                    mangaId = mangaId,
                    title = row.optString("title"),
                    coverUrl = row.optString("coverUrl").takeIf { it.isNotBlank() },
                    isAdult = row.optBoolean("isAdult", false),
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    private companion object {
        const val PREFS = "anikitty_manga_sources"
        const val KEY_ORDER = "order"
        const val KEY_ORDER_CUSTOM = "order_custom"
        const val KEY_DISABLED = "disabled"
        const val KEY_ADULT = "adult"
        const val KEY_SERIES_SOURCE = "series_source"

        /** How many series keep a remembered source; the oldest fall off. */
        const val MAX_SERIES_SOURCES = 200
    }
}

/** The source a series was last read on, and the id that source knows it by. */
data class MangaSeriesSource(
    val sourceId: String,
    val mangaId: String,
    val title: String,
    val coverUrl: String? = null,
    val isAdult: Boolean = false,
)

/**
 * What a series is remembered by when it can come from more than one source:
 * its title with everything but letters and digits dropped, so "One Piece" and
 * "one  piece!" are the same series.
 *
 * Sources have no shared id, so the title is the only thing they agree on.
 */
fun mangaSeriesKey(title: String): String =
    title.lowercase().filter { it.isLetterOrDigit() }
