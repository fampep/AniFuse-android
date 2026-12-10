// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context

/**
 * How the reader is set up: page direction, how a page fills the screen and
 * the colour behind it.
 *
 * A reader that forgets these on every open is worse than one that has no
 * settings at all, so they live in preferences rather than in composition
 * state.
 */
class MangaReaderPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Right-to-left paging, the traditional manga direction. */
    var rightToLeft: Boolean
        get() = prefs.getBoolean(KEY_RTL, false)
        set(value) = prefs.edit().putBoolean(KEY_RTL, value).apply()

    /**
     * Fill the screen width and let the reader pan the rest, instead of
     * fitting the whole page inside the window.
     */
    var fitWidth: Boolean
        get() = prefs.getBoolean(KEY_FIT_WIDTH, true)
        set(value) = prefs.edit().putBoolean(KEY_FIT_WIDTH, value).apply()

    /** One of [MODES]: auto, paged or vertical. */
    var readingMode: String
        get() = prefs.getString(KEY_MODE, MODE_AUTO) ?: MODE_AUTO
        set(value) = prefs.edit().putString(KEY_MODE, value).apply()

    /** One of [BACKGROUNDS]. */
    var background: String
        get() = prefs.getString(KEY_BACKGROUND, BACKGROUND_BLACK) ?: BACKGROUND_BLACK
        set(value) = prefs.edit().putString(KEY_BACKGROUND, value).apply()

    /** Turn the last page and the reader opens the next chapter by itself. */
    var autoAdvance: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ADVANCE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_ADVANCE, value).apply()

    /** The zoom this series was left at, so every page of it opens the same way. */
    fun zoomFor(key: String): Float = prefs.getFloat(KEY_ZOOM_PREFIX + key, 1f).coerceIn(1f, 4f)

    fun setZoom(key: String, value: Float) {
        prefs.edit().putFloat(KEY_ZOOM_PREFIX + key, value.coerceIn(1f, 4f)).apply()
    }

    companion object {
        const val BACKGROUND_BLACK = "black"
        const val BACKGROUND_WINE = "wine"
        const val BACKGROUND_PAPER = "paper"
        val BACKGROUNDS = listOf(BACKGROUND_BLACK, BACKGROUND_WINE, BACKGROUND_PAPER)

        const val MODE_AUTO = "auto"
        const val MODE_PAGED = "paged"
        const val MODE_VERTICAL = "vertical"
        val MODES = listOf(MODE_AUTO, MODE_PAGED, MODE_VERTICAL)

        private const val PREFS = "anikitty_manga_reader"
        private const val KEY_RTL = "right_to_left"
        private const val KEY_FIT_WIDTH = "fit_width"
        private const val KEY_BACKGROUND = "background"
        private const val KEY_MODE = "reading_mode"
        private const val KEY_ZOOM_PREFIX = "zoom_"
        private const val KEY_AUTO_ADVANCE = "auto_advance"
    }
}
