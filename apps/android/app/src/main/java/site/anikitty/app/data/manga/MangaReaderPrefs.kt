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

    /**
     * The page fit this one series was left on, exactly like [zoomFor].
     *
     * A series the reader has never set follows [fitWidth], so the app-wide
     * choice still means something; the moment the reader picks a size for a
     * series, that series keeps it even if the app-wide choice changes later.
     */
    fun fitWidthFor(key: String): Boolean = prefs.getBoolean(KEY_FIT_WIDTH_PREFIX + key, fitWidth)

    fun setFitWidthFor(key: String, value: Boolean) {
        prefs.edit().putBoolean(KEY_FIT_WIDTH_PREFIX + key, value).apply()
    }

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

    /**
     * How many pages are fetched ahead of the one on screen.
     *
     * Zero fetches nothing ahead, which is the choice on a metered connection;
     * the default keeps the next few pages in flight so a turn never stalls.
     */
    var preloadAhead: Int
        get() = prefs.getInt(KEY_PRELOAD_AHEAD, DEFAULT_PRELOAD_AHEAD)
            .takeIf { it in PRELOAD_CHOICES }
            ?: DEFAULT_PRELOAD_AHEAD
        set(value) = prefs.edit().putInt(KEY_PRELOAD_AHEAD, value).apply()

    /** The zoom this series was left at, so every page of it opens the same way. */
    fun zoomFor(key: String): Float = prefs.getFloat(KEY_ZOOM_PREFIX + key, 1f).coerceIn(1f, 4f)

    fun setZoom(key: String, value: Float) {
        prefs.edit().putFloat(KEY_ZOOM_PREFIX + key, value.coerceIn(1f, 4f)).apply()
    }

    /**
     * How bright the page area is while the reader is open, or
     * [SYSTEM_BRIGHTNESS] to follow the phone's own setting.
     *
     * The reader restores the window on the way out, so this only ever holds
     * for the reader itself and never changes the phone.
     */
    var brightness: Float
        get() = prefs.getFloat(KEY_BRIGHTNESS, SYSTEM_BRIGHTNESS)
            .takeIf { it == SYSTEM_BRIGHTNESS || it in MIN_BRIGHTNESS..1f }
            ?: SYSTEM_BRIGHTNESS
        set(value) = prefs.edit().putFloat(KEY_BRIGHTNESS, value).apply()

    /**
     * Edge tap zones: the left edge goes back a page, the right edge goes
     * forward and the middle shows or hides the controls. Off, a tap anywhere
     * toggles the controls.
     */
    var tapZones: Boolean
        get() = prefs.getBoolean(KEY_TAP_ZONES, false)
        set(value) = prefs.edit().putBoolean(KEY_TAP_ZONES, value).apply()

    /**
     * Load the smaller page image while the phone is on mobile data, when the
     * source offers one. Wi-Fi always loads the full size.
     */
    var dataSaver: Boolean
        get() = prefs.getBoolean(KEY_DATA_SAVER, true)
        set(value) = prefs.edit().putBoolean(KEY_DATA_SAVER, value).apply()

    /**
     * Let the reader turn the phone sideways.
     *
     * Off, the reader pins the window to portrait, which is what a tall page
     * wants. On, the pin is released and the window follows the sensor, so a
     * wide spread reads the way it was drawn. Either way the app's own
     * orientation comes back the moment the reader closes.
     */
    var allowLandscape: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_LANDSCAPE, false)
        set(value) = prefs.edit().putBoolean(KEY_ALLOW_LANDSCAPE, value).apply()

    companion object {
        const val BACKGROUND_BLACK = "black"
        const val BACKGROUND_WINE = "wine"
        const val BACKGROUND_PAPER = "paper"
        val BACKGROUNDS = listOf(BACKGROUND_BLACK, BACKGROUND_WINE, BACKGROUND_PAPER)

        const val MODE_AUTO = "auto"
        const val MODE_PAGED = "paged"
        const val MODE_VERTICAL = "vertical"
        val MODES = listOf(MODE_AUTO, MODE_PAGED, MODE_VERTICAL)

        /** Pages fetched ahead of the one on screen, before the reader chose. */
        const val DEFAULT_PRELOAD_AHEAD = 3

        /** What the reader may pick: nothing ahead, or a few pages of lookahead. */
        val PRELOAD_CHOICES = listOf(0, 1, 3, 6, 10)

        /** Brightness that follows the phone's own setting. */
        const val SYSTEM_BRIGHTNESS = -1f

        /** The dimmest the reader will go; below this a page is unreadable. */
        const val MIN_BRIGHTNESS = 0.05f

        private const val PREFS = "anikitty_manga_reader"
        private const val KEY_RTL = "right_to_left"
        private const val KEY_FIT_WIDTH = "fit_width"
        private const val KEY_FIT_WIDTH_PREFIX = "fit_width_"
        private const val KEY_BACKGROUND = "background"
        private const val KEY_MODE = "reading_mode"
        private const val KEY_ZOOM_PREFIX = "zoom_"
        private const val KEY_AUTO_ADVANCE = "auto_advance"
        private const val KEY_PRELOAD_AHEAD = "preload_ahead"
        private const val KEY_BRIGHTNESS = "brightness"
        private const val KEY_TAP_ZONES = "tap_zones"
        private const val KEY_DATA_SAVER = "data_saver"
        private const val KEY_ALLOW_LANDSCAPE = "allow_landscape"
    }
}
