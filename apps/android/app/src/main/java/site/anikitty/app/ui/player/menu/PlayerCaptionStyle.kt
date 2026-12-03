// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.player

import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.Color as AndroidColor
import androidx.annotation.OptIn
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView

/** Caption backdrop: none, soft tint, solid box, or dense plate (Media3 has no real blur). */
internal enum class SubBgMode { None, Soft, Solid, Blur }

/** Typeface family for Media3 CaptionStyleCompat. */
internal enum class SubTypeface { Sans, Serif, Mono }

/**
 * Fully user-controlled caption look.
 * [sizeSp] is the real text size in sp — no forced “large” floor.
 * [bottomPad] is Media3 bottom padding fraction — higher lifts captions up.
 */
internal data class SubStyle(
    val sizeSp: Float = DEFAULT_SUB_SIZE_SP,
    val bottomPad: Float = DEFAULT_SUB_BOTTOM_PAD,
    val color: Int = AndroidColor.rgb(242, 242, 242),
    val bgMode: SubBgMode = SubBgMode.None,
    val edgeType: Int = CaptionStyleCompat.EDGE_TYPE_OUTLINE,
    val bold: Boolean = false,
    val italic: Boolean = true,
    val bgAlpha: Float = 0.55f,
    val typeface: SubTypeface = SubTypeface.Sans,
)

/** Italic outlined captions, clear of the control pills. A saved custom look is kept. */
internal const val SUB_STYLE_VERSION = 6
/** First saved version that already records an intentional overlay caption look. */
internal const val SUB_STYLE_OVERLAY = 5
internal const val DEFAULT_SUB_SIZE_SP = 20f
/** Free-range caption size — small enough for dense lines, large enough for big-screen theater. */
internal const val SUB_SIZE_SP_MIN = 6f
internal const val SUB_SIZE_SP_MAX = 72f
/** Sits the line just above the progress bar and control pills. */
internal const val DEFAULT_SUB_BOTTOM_PAD = 0.20f
internal const val SUB_BOTTOM_MIN = 0.03f
internal const val SUB_BOTTOM_MAX = 0.30f

/** PiP fights artwork less with a thicker outline and higher bottom pad. */
internal fun pipCaptionStyle(style: SubStyle): SubStyle = style.copy(
    edgeType = CaptionStyleCompat.EDGE_TYPE_OUTLINE,
    bold = true,
    bottomPad = (style.bottomPad + 0.06f).coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX),
    bgMode = if (style.bgMode == SubBgMode.None) SubBgMode.Soft else style.bgMode,
    bgAlpha = style.bgAlpha.coerceAtLeast(0.45f),
)

@OptIn(UnstableApi::class)
internal fun applyCaptionStyle(playerView: PlayerView?, style: SubStyle, scale: Float = 1f) {
    val view = playerView?.subtitleView ?: return
    view.visibility = android.view.View.VISIBLE
    view.setApplyEmbeddedStyles(false)
    view.setApplyEmbeddedFontSizes(false)
    val alpha = (style.bgAlpha.coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255)
    // Backdrop modes approximate caption plates on Media3 SubtitleView.
    // "Blur" is a dense plate — Media3 cannot frosted-blur cue backgrounds.
    val (bg, window) = when (style.bgMode) {
        SubBgMode.None -> AndroidColor.TRANSPARENT to AndroidColor.TRANSPARENT
        SubBgMode.Soft -> AndroidColor.TRANSPARENT to AndroidColor.argb((alpha * 0.7f).toInt(), 0, 0, 0)
        SubBgMode.Blur -> AndroidColor.argb((alpha * 0.62f).toInt(), 0, 0, 0) to
            AndroidColor.argb(alpha, 0, 0, 0)
        SubBgMode.Solid -> AndroidColor.argb(alpha, 0, 0, 0) to AndroidColor.TRANSPARENT
    }
    val family = when (style.typeface) {
        SubTypeface.Sans -> Typeface.SANS_SERIF
        SubTypeface.Serif -> Typeface.SERIF
        SubTypeface.Mono -> Typeface.MONOSPACE
    }
    view.setStyle(
        CaptionStyleCompat(
            style.color,
            bg,
            window,
            style.edgeType,
            AndroidColor.BLACK,
            Typeface.create(
                family,
                when {
                    style.bold && style.italic -> Typeface.BOLD_ITALIC
                    style.bold -> Typeface.BOLD
                    style.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                },
            ),
        ),
    )
    val metrics = view.resources.displayMetrics
    val sizeSp = style.sizeSp.coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX)
    // Exact sp → px. No hidden density floor that keeps captions oversized.
    val px = sizeSp * metrics.density * scale.coerceIn(0.45f, 1.4f)
    view.setFixedTextSize(Cue.TEXT_SIZE_TYPE_ABSOLUTE, px)
    view.setBottomPaddingFraction(style.bottomPad.coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX))
}

internal fun loadSubStyle(prefs: SharedPreferences): SubStyle {
    val version = prefs.getInt("sub_style_v", 0)
    if (version < SUB_STYLE_VERSION && stockCaptionLook(prefs, version)) return SubStyle()
    val bgMode = when (prefs.getString("sub_bg_mode", null)) {
        SubBgMode.None.name -> SubBgMode.None
        SubBgMode.Soft.name -> SubBgMode.Soft
        SubBgMode.Blur.name -> SubBgMode.Blur
        SubBgMode.Solid.name -> SubBgMode.Solid
        else -> if (prefs.getBoolean("sub_bg", true)) SubBgMode.Soft else SubBgMode.None
    }
    val storedSize = if (prefs.contains("sub_size_sp")) {
        prefs.getFloat("sub_size_sp", DEFAULT_SUB_SIZE_SP)
    } else {
        DEFAULT_SUB_SIZE_SP
    }
    // The 10.5 default rewrite is only for looks saved before the overlay.
    // A size chosen on version 5 or later stays, even when it sits near 10.5.
    val sizeSp = when {
        version >= SUB_STYLE_OVERLAY && prefs.contains("sub_size_sp") -> storedSize
        !prefs.contains("sub_size_sp") -> DEFAULT_SUB_SIZE_SP
        kotlin.math.abs(storedSize - 10.5f) < 0.25f -> DEFAULT_SUB_SIZE_SP
        else -> storedSize
    }
    // Persist Low→Top as saved. Only clamp to valid slider bounds — never rewrite Low up.
    val rawBottom = if (prefs.contains("sub_bottom")) {
        prefs.getFloat("sub_bottom", DEFAULT_SUB_BOTTOM_PAD)
    } else {
        DEFAULT_SUB_BOTTOM_PAD
    }
    val bottom = if (rawBottom.isFinite()) {
        rawBottom.coerceIn(SUB_BOTTOM_MIN, SUB_BOTTOM_MAX)
    } else {
        DEFAULT_SUB_BOTTOM_PAD
    }
    val typeface = when (prefs.getString("sub_typeface", null)) {
        SubTypeface.Serif.name -> SubTypeface.Serif
        SubTypeface.Mono.name -> SubTypeface.Mono
        else -> SubTypeface.Sans
    }
    return SubStyle(
        sizeSp = sizeSp.coerceIn(SUB_SIZE_SP_MIN, SUB_SIZE_SP_MAX),
        bottomPad = bottom,
        color = prefs.getInt("sub_color", AndroidColor.WHITE),
        bgMode = bgMode,
        edgeType = prefs.getInt("sub_edge", CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW),
        bold = prefs.getBoolean("sub_bold", false),
        italic = prefs.getBoolean("sub_italic", false),
        bgAlpha = prefs.getFloat("sub_bg_alpha", 0.55f).let { if (it.isFinite()) it.coerceIn(0.15f, 1f) else 0.55f },
        typeface = typeface,
    )
}

/**
 * True when the saved look is still a stock caption style we can replace.
 * The old 9/10.5sp soft-box fingerprint only applies before version 5.
 * From the overlay onward, the only stock look we replace is the untouched
 * drop-shadow default. A chosen size, box, or color stays.
 */
internal fun stockCaptionLook(prefs: SharedPreferences, version: Int): Boolean {
    if (version >= SUB_STYLE_OVERLAY) return shadowStockFromOverlay(prefs)
    if (!prefs.contains("sub_size_sp") && !prefs.contains("sub_bg_mode")) return true
    val size = prefs.getFloat("sub_size_sp", 9f)
    val bg = prefs.getString("sub_bg_mode", SubBgMode.Soft.name)
    val edge = prefs.getInt("sub_edge", CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
    val color = prefs.getInt("sub_color", AndroidColor.WHITE)
    val bold = prefs.getBoolean("sub_bold", false)
    val previousSize = kotlin.math.abs(size - 9f) < 0.4f || kotlin.math.abs(size - 10.5f) < 0.25f
    return previousSize &&
        bg == SubBgMode.Soft.name &&
        edge == CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW &&
        color == AndroidColor.WHITE &&
        !bold
}

/**
 * The 1.2.7-dev.6 stock look: 20sp italic, no box, drop shadow, light grey.
 * That was written as soon as the player opened, so it is not a custom choice.
 */
internal fun shadowStockFromOverlay(prefs: SharedPreferences): Boolean {
    if (!prefs.contains("sub_size_sp") || !prefs.contains("sub_edge")) return false
    val size = prefs.getFloat("sub_size_sp", 0f)
    val bottom = prefs.getFloat("sub_bottom", -1f)
    val alpha = prefs.getFloat("sub_bg_alpha", -1f)
    return kotlin.math.abs(size - 20f) < 0.4f &&
        kotlin.math.abs(bottom - 0.20f) < 0.02f &&
        kotlin.math.abs(alpha - 0.55f) < 0.02f &&
        prefs.getString("sub_bg_mode", null) == SubBgMode.None.name &&
        prefs.getInt("sub_edge", -1) == CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW &&
        prefs.getInt("sub_color", 0) == AndroidColor.rgb(242, 242, 242) &&
        !prefs.getBoolean("sub_bold", true) &&
        prefs.getBoolean("sub_italic", false)
}

internal fun subtitlePercent(sizeSp: Float): Int =
    (sizeSp / DEFAULT_SUB_SIZE_SP * 100f).toInt().coerceIn(30, 360)
