// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * AniFuse UI v3 icons, traced from the v3 render sheet: a 24dp grid, ~1.9
 * stroke, round caps and joins. Line icons are stroke-only so
 * [androidx.compose.material3.Icon] can tint them; play, pause, star and the
 * status glyphs are solid fills.
 *
 * Generated from the render's SVG symbol set — edit the SVG, not this file.
 * Circles and rounded rects are drawn with [PathBuilder.arcTo] because the
 * ImageVector path DSL has no addOval/addRoundRect.
 */
object V3Icons {

    /** `i-home` */
    val Home: ImageVector by lazy {
        icon("home") {
            line(1.9f) {
                moveTo(3.5f, 10.5f)
                lineTo(12.0f, 3.5f)
                lineToRelative(8.5f, 7.0f)
            }
            line(1.9f) {
                moveTo(5.5f, 9.5f)
                verticalLineTo(20.0f)
                horizontalLineToRelative(13.0f)
                verticalLineTo(9.5f)
            }
            line(1.9f) {
                moveTo(10.0f, 20.0f)
                verticalLineToRelative(-5.5f)
                horizontalLineToRelative(4.0f)
                verticalLineTo(20.0f)
            }
        }
    }

    /** `i-compass` */
    val Compass: ImageVector by lazy {
        icon("compass") {
            line(1.9f) {
                moveTo(3.5f, 12.0f)
                arcTo(8.5f, 8.5f, 0.0f, false, true, 20.5f, 12.0f)
                arcTo(8.5f, 8.5f, 0.0f, false, true, 3.5f, 12.0f)
                close()
            }
            line(1.9f) {
                moveTo(15.2f, 8.8f)
                lineTo(13.4f, 13.4f)
                lineTo(8.8f, 15.2f)
                lineTo(10.6f, 10.6f)
                close()
            }
        }
    }

    /** `i-search` */
    val Search: ImageVector by lazy {
        icon("search") {
            line(2.0f) {
                moveTo(4.0f, 11.0f)
                arcTo(7.0f, 7.0f, 0.0f, false, true, 18.0f, 11.0f)
                arcTo(7.0f, 7.0f, 0.0f, false, true, 4.0f, 11.0f)
                close()
            }
            line(2.0f) {
                moveTo(20.0f, 20.0f)
                lineToRelative(-4.0f, -4.0f)
            }
        }
    }

    /** `i-chat` */
    val Chat: ImageVector by lazy {
        icon("chat") {
            line(1.9f) {
                moveTo(20.5f, 12.0f)
                curveToRelative(0.0f, 4.1f, -3.8f, 7.4f, -8.5f, 7.4f)
                curveToRelative(-1.0f, 0.0f, -2.0f, -0.15f, -2.9f, -0.43f)
                lineTo(4.0f, 20.5f)
                lineToRelative(1.5f, -4.2f)
                curveTo(4.2f, 15.0f, 3.5f, 13.6f, 3.5f, 12.0f)
                curveTo(3.5f, 7.9f, 7.3f, 4.6f, 12.0f, 4.6f)
                curveToRelative(4.7f, 0.0f, 8.5f, 3.3f, 8.5f, 7.4f)
                close()
            }
        }
    }

    /** `i-book` */
    val Book: ImageVector by lazy {
        icon("book") {
            line(1.9f) {
                moveTo(5.0f, 4.5f)
                horizontalLineToRelative(5.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 13.0f, 7.0f)
                verticalLineToRelative(13.0f)
                arcToRelative(2.0f, 2.0f, 0.0f, false, false, -2.0f, -2.0f)
                horizontalLineTo(5.0f)
                close()
            }
            line(1.9f) {
                moveTo(19.0f, 4.5f)
                horizontalLineToRelative(-5.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, false, 11.0f, 7.0f)
                verticalLineToRelative(13.0f)
                arcToRelative(2.0f, 2.0f, 0.0f, false, true, 2.0f, -2.0f)
                horizontalLineToRelative(6.0f)
                close()
            }
        }
    }

    /** `i-user` */
    val User: ImageVector by lazy {
        icon("user") {
            line(1.9f) {
                moveTo(8.2f, 8.5f)
                arcTo(3.8f, 3.8f, 0.0f, false, true, 15.8f, 8.5f)
                arcTo(3.8f, 3.8f, 0.0f, false, true, 8.2f, 8.5f)
                close()
            }
            line(1.9f) {
                moveTo(4.5f, 20.5f)
                curveToRelative(1.4f, -4.0f, 4.0f, -6.0f, 7.5f, -6.0f)
                curveToRelative(3.5f, 0.0f, 6.1f, 2.0f, 7.5f, 6.0f)
            }
        }
    }

    /** `i-play` */
    val Play: ImageVector by lazy {
        icon("play") {
            solid {
                moveTo(8.0f, 5.2f)
                lineTo(19.0f, 12.0f)
                lineTo(8.0f, 18.8f)
                close()
            }
        }
    }

    /** `i-pause` */
    val Pause: ImageVector by lazy {
        icon("pause") {
            solid {
                moveTo(8.0f, 5.0f)
                lineTo(9.6f, 5.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 10.6f, 6.0f)
                lineTo(10.6f, 18.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 9.6f, 19.0f)
                lineTo(8.0f, 19.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 7.0f, 18.0f)
                lineTo(7.0f, 6.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 8.0f, 5.0f)
                close()
            }
            solid {
                moveTo(14.4f, 5.0f)
                lineTo(16.0f, 5.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 17.0f, 6.0f)
                lineTo(17.0f, 18.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 16.0f, 19.0f)
                lineTo(14.4f, 19.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 13.4f, 18.0f)
                lineTo(13.4f, 6.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 14.4f, 5.0f)
                close()
            }
        }
    }

    /** `i-plus` */
    val Plus: ImageVector by lazy {
        icon("plus") {
            line(2.0f) {
                moveTo(12.0f, 5.0f)
                verticalLineToRelative(14.0f)
                moveTo(5.0f, 12.0f)
                horizontalLineToRelative(14.0f)
            }
        }
    }

    /** `i-download` */
    val Download: ImageVector by lazy {
        icon("download") {
            line(1.9f) {
                moveTo(12.0f, 4.0f)
                verticalLineToRelative(10.0f)
            }
            line(1.9f) {
                moveTo(7.5f, 10.0f)
                lineTo(12.0f, 14.5f)
                lineTo(16.5f, 10.0f)
            }
            line(1.9f) {
                moveTo(5.0f, 18.5f)
                horizontalLineToRelative(14.0f)
            }
        }
    }

    /** `i-share` */
    val Share: ImageVector by lazy {
        icon("share") {
            line(1.9f) {
                moveTo(15.5f, 5.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 20.5f, 5.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 15.5f, 5.5f)
                close()
            }
            line(1.9f) {
                moveTo(3.5f, 12.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 8.5f, 12.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 3.5f, 12.0f)
                close()
            }
            line(1.9f) {
                moveTo(15.5f, 18.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 20.5f, 18.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 15.5f, 18.5f)
                close()
            }
            line(1.9f) {
                moveTo(8.3f, 10.8f)
                lineTo(15.7f, 6.9f)
                moveTo(8.3f, 13.2f)
                lineToRelative(7.4f, 3.9f)
            }
        }
    }

    /** `i-chev` */
    val ChevronRight: ImageVector by lazy {
        icon("chev") {
            line(2.2f) {
                moveTo(9.0f, 5.0f)
                lineToRelative(7.0f, 7.0f)
                lineToRelative(-7.0f, 7.0f)
            }
        }
    }

    /** `i-down` */
    val ChevronDown: ImageVector by lazy {
        icon("down") {
            line(1.9f) {
                moveTo(6.0f, 9.0f)
                lineToRelative(6.0f, 6.0f)
                lineToRelative(6.0f, -6.0f)
            }
        }
    }

    /** `i-cc` */
    val Subtitles: ImageVector by lazy {
        icon("cc") {
            line(1.8f) {
                moveTo(5.5f, 5.0f)
                lineTo(18.5f, 5.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 21.5f, 8.0f)
                lineTo(21.5f, 16.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 18.5f, 19.0f)
                lineTo(5.5f, 19.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 2.5f, 16.0f)
                lineTo(2.5f, 8.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 5.5f, 5.0f)
                close()
            }
            line(1.8f) {
                moveTo(10.0f, 10.5f)
                arcToRelative(2.6f, 2.6f, 0.0f, true, false, 0.0f, 3.0f)
                moveTo(18.0f, 10.5f)
                arcToRelative(2.6f, 2.6f, 0.0f, true, false, 0.0f, 3.0f)
            }
        }
    }

    /** `i-full` */
    val Fullscreen: ImageVector by lazy {
        icon("full") {
            line(1.9f) {
                moveTo(9.0f, 4.0f)
                horizontalLineTo(4.0f)
                verticalLineToRelative(5.0f)
                moveTo(15.0f, 4.0f)
                horizontalLineToRelative(5.0f)
                verticalLineToRelative(5.0f)
                moveTo(9.0f, 20.0f)
                horizontalLineTo(4.0f)
                verticalLineToRelative(-5.0f)
                moveTo(15.0f, 20.0f)
                horizontalLineToRelative(5.0f)
                verticalLineToRelative(-5.0f)
            }
        }
    }

    /** `i-cast` */
    val Cast: ImageVector by lazy {
        icon("cast") {
            line(1.8f) {
                moveTo(3.0f, 18.5f)
                arcToRelative(2.5f, 2.5f, 0.0f, false, true, 2.5f, 2.5f)
                moveTo(3.0f, 14.5f)
                arcTo(7.0f, 7.0f, 0.0f, false, true, 10.0f, 21.5f)
                moveTo(3.0f, 10.5f)
                arcTo(11.5f, 11.5f, 0.0f, false, true, 14.5f, 22.0f)
            }
            line(1.8f) {
                moveTo(8.0f, 5.5f)
                horizontalLineToRelative(9.0f)
                arcToRelative(3.0f, 3.0f, 0.0f, false, true, 3.0f, 3.0f)
                verticalLineToRelative(6.5f)
            }
        }
    }

    /** `i-pip` */
    val PictureInPicture: ImageVector by lazy {
        icon("pip") {
            line(1.9f) {
                moveTo(5.5f, 5.0f)
                lineTo(18.5f, 5.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 21.0f, 7.5f)
                lineTo(21.0f, 16.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 18.5f, 19.0f)
                lineTo(5.5f, 19.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 3.0f, 16.5f)
                lineTo(3.0f, 7.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 5.5f, 5.0f)
                close()
            }
            line(1.9f) {
                moveTo(13.0f, 11.0f)
                lineTo(18.0f, 11.0f)
                arcTo(1.5f, 1.5f, 0.0f, false, true, 19.5f, 12.5f)
                lineTo(19.5f, 15.5f)
                arcTo(1.5f, 1.5f, 0.0f, false, true, 18.0f, 17.0f)
                lineTo(13.0f, 17.0f)
                arcTo(1.5f, 1.5f, 0.0f, false, true, 11.5f, 15.5f)
                lineTo(11.5f, 12.5f)
                arcTo(1.5f, 1.5f, 0.0f, false, true, 13.0f, 11.0f)
                close()
            }
        }
    }

    /** `i-mic` */
    val Mic: ImageVector by lazy {
        icon("mic") {
            line(1.9f) {
                moveTo(12.0f, 3.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 15.0f, 6.0f)
                lineTo(15.0f, 10.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 12.0f, 13.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 9.0f, 10.0f)
                lineTo(9.0f, 6.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 12.0f, 3.0f)
                close()
            }
            line(1.9f) {
                moveTo(5.5f, 11.5f)
                arcToRelative(6.5f, 6.5f, 0.0f, false, false, 13.0f, 0.0f)
                moveTo(12.0f, 18.0f)
                verticalLineToRelative(3.0f)
            }
        }
    }

    /** `i-spark` */
    val Sparkle: ImageVector by lazy {
        icon("spark") {
            line(1.8f) {
                moveTo(12.0f, 3.5f)
                lineTo(13.8f, 9.0f)
                lineToRelative(5.7f, 1.9f)
                lineToRelative(-5.7f, 1.9f)
                lineTo(12.0f, 18.3f)
                lineToRelative(-1.8f, -5.5f)
                lineToRelative(-5.7f, -1.9f)
                lineTo(10.2f, 9.0f)
                close()
            }
            line(1.8f) {
                moveTo(18.5f, 17.5f)
                lineToRelative(0.7f, 2.0f)
                lineToRelative(2.0f, 0.7f)
                lineToRelative(-2.0f, 0.7f)
                lineToRelative(-0.7f, 2.0f)
                lineToRelative(-0.7f, -2.0f)
                lineToRelative(-2.0f, -0.7f)
                lineToRelative(2.0f, -0.7f)
                close()
            }
        }
    }

    /** `i-settings` */
    val Settings: ImageVector by lazy {
        icon("settings") {
            line(1.8f) {
                moveTo(8.8f, 12.0f)
                arcTo(3.2f, 3.2f, 0.0f, false, true, 15.2f, 12.0f)
                arcTo(3.2f, 3.2f, 0.0f, false, true, 8.8f, 12.0f)
                close()
            }
            line(1.8f) {
                moveTo(12.0f, 3.5f)
                verticalLineToRelative(2.2f)
                moveTo(12.0f, 18.3f)
                verticalLineToRelative(2.2f)
                moveTo(20.5f, 12.0f)
                horizontalLineToRelative(-2.2f)
                moveTo(5.7f, 12.0f)
                horizontalLineTo(3.5f)
                moveTo(18.0f, 6.0f)
                lineToRelative(-1.6f, 1.6f)
                moveTo(7.6f, 16.4f)
                lineTo(6.0f, 18.0f)
                moveTo(18.0f, 18.0f)
                lineToRelative(-1.6f, -1.6f)
                moveTo(7.6f, 7.6f)
                lineTo(6.0f, 6.0f)
            }
        }
    }

    /** `i-ext` */
    val Extensions: ImageVector by lazy {
        icon("ext") {
            line(1.8f) {
                moveTo(9.0f, 4.5f)
                horizontalLineTo(6.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, false, 4.0f, 7.0f)
                verticalLineToRelative(12.0f)
                arcToRelative(2.5f, 2.5f, 0.0f, false, false, 2.5f, 2.5f)
                horizontalLineTo(17.0f)
                arcToRelative(2.5f, 2.5f, 0.0f, false, false, 2.5f, -2.5f)
                verticalLineTo(15.0f)
            }
            line(1.8f) {
                moveTo(14.0f, 3.5f)
                horizontalLineToRelative(6.5f)
                verticalLineTo(10.0f)
                moveTo(20.0f, 4.0f)
                lineTo(11.0f, 13.0f)
            }
        }
    }

    /** `i-bell` */
    val Bell: ImageVector by lazy {
        icon("bell") {
            line(1.8f) {
                moveTo(6.5f, 10.0f)
                arcToRelative(5.5f, 5.5f, 0.0f, false, true, 11.0f, 0.0f)
                curveToRelative(0.0f, 4.0f, 1.5f, 5.5f, 1.5f, 5.5f)
                horizontalLineTo(5.0f)
                curveTo(5.0f, 15.5f, 6.5f, 14.0f, 6.5f, 10.0f)
                close()
            }
            line(1.8f) {
                moveTo(10.0f, 19.0f)
                arcToRelative(2.2f, 2.2f, 0.0f, false, false, 4.0f, 0.0f)
            }
        }
    }

    /** `i-film` */
    val Film: ImageVector by lazy {
        icon("film") {
            line(1.8f) {
                moveTo(5.5f, 5.0f)
                lineTo(18.5f, 5.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 21.0f, 7.5f)
                lineTo(21.0f, 16.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 18.5f, 19.0f)
                lineTo(5.5f, 19.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 3.0f, 16.5f)
                lineTo(3.0f, 7.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 5.5f, 5.0f)
                close()
            }
            line(1.8f) {
                moveTo(8.0f, 5.0f)
                verticalLineToRelative(14.0f)
                moveTo(16.0f, 5.0f)
                verticalLineToRelative(14.0f)
                moveTo(3.0f, 12.0f)
                horizontalLineToRelative(18.0f)
            }
        }
    }

    /** `i-device` */
    val Device: ImageVector by lazy {
        icon("device") {
            line(1.8f) {
                moveTo(8.5f, 2.5f)
                lineTo(15.5f, 2.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 18.0f, 5.0f)
                lineTo(18.0f, 19.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 15.5f, 21.5f)
                lineTo(8.5f, 21.5f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 6.0f, 19.0f)
                lineTo(6.0f, 5.0f)
                arcTo(2.5f, 2.5f, 0.0f, false, true, 8.5f, 2.5f)
                close()
            }
            line(1.8f) {
                moveTo(10.5f, 18.5f)
                horizontalLineToRelative(3.0f)
            }
        }
    }

    /** `i-star` */
    val Star: ImageVector by lazy {
        icon("star") {
            solid {
                moveTo(12.0f, 3.6f)
                lineToRelative(2.5f, 5.2f)
                lineToRelative(5.7f, 0.8f)
                lineToRelative(-4.1f, 4.0f)
                lineToRelative(1.0f, 5.7f)
                lineToRelative(-5.1f, -2.7f)
                lineToRelative(-5.1f, 2.7f)
                lineToRelative(1.0f, -5.7f)
                lineToRelative(-4.1f, -4.0f)
                lineToRelative(5.7f, -0.8f)
                close()
            }
        }
    }

    /** `i-filter` */
    val Filter: ImageVector by lazy {
        icon("filter") {
            line(1.9f) {
                moveTo(4.0f, 6.5f)
                horizontalLineToRelative(16.0f)
                moveTo(7.0f, 12.0f)
                horizontalLineToRelative(10.0f)
                moveTo(10.0f, 17.5f)
                horizontalLineToRelative(4.0f)
            }
        }
    }

    /** `i-grid` */
    val Grid: ImageVector by lazy {
        icon("grid") {
            line(1.9f, cap = StrokeCap.Butt) {
                moveTo(5.6f, 4.0f)
                lineTo(9.4f, 4.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 11.0f, 5.6f)
                lineTo(11.0f, 9.4f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 9.4f, 11.0f)
                lineTo(5.6f, 11.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 4.0f, 9.4f)
                lineTo(4.0f, 5.6f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 5.6f, 4.0f)
                close()
            }
            line(1.9f, cap = StrokeCap.Butt) {
                moveTo(14.6f, 4.0f)
                lineTo(18.4f, 4.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 20.0f, 5.6f)
                lineTo(20.0f, 9.4f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 18.4f, 11.0f)
                lineTo(14.6f, 11.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 13.0f, 9.4f)
                lineTo(13.0f, 5.6f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 14.6f, 4.0f)
                close()
            }
            line(1.9f, cap = StrokeCap.Butt) {
                moveTo(5.6f, 13.0f)
                lineTo(9.4f, 13.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 11.0f, 14.6f)
                lineTo(11.0f, 18.4f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 9.4f, 20.0f)
                lineTo(5.6f, 20.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 4.0f, 18.4f)
                lineTo(4.0f, 14.6f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 5.6f, 13.0f)
                close()
            }
            line(1.9f, cap = StrokeCap.Butt) {
                moveTo(14.6f, 13.0f)
                lineTo(18.4f, 13.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 20.0f, 14.6f)
                lineTo(20.0f, 18.4f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 18.4f, 20.0f)
                lineTo(14.6f, 20.0f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 13.0f, 18.4f)
                lineTo(13.0f, 14.6f)
                arcTo(1.6f, 1.6f, 0.0f, false, true, 14.6f, 13.0f)
                close()
            }
        }
    }

    /** `i-signal` */
    val Signal: ImageVector by lazy {
        icon("signal") {
            solid {
                moveTo(3.0f, 14.0f)
                lineTo(4.4f, 14.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 5.4f, 15.0f)
                lineTo(5.4f, 19.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 4.4f, 20.0f)
                lineTo(3.0f, 20.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 2.0f, 19.0f)
                lineTo(2.0f, 15.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 3.0f, 14.0f)
                close()
            }
            solid {
                moveTo(8.5f, 10.0f)
                lineTo(9.9f, 10.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 10.9f, 11.0f)
                lineTo(10.9f, 19.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 9.9f, 20.0f)
                lineTo(8.5f, 20.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 7.5f, 19.0f)
                lineTo(7.5f, 11.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 8.5f, 10.0f)
                close()
            }
            solid {
                moveTo(14.0f, 6.0f)
                lineTo(15.4f, 6.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 16.4f, 7.0f)
                lineTo(16.4f, 19.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 15.4f, 20.0f)
                lineTo(14.0f, 20.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 13.0f, 19.0f)
                lineTo(13.0f, 7.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 14.0f, 6.0f)
                close()
            }
            solid {
                moveTo(19.5f, 3.0f)
                lineTo(20.9f, 3.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 21.9f, 4.0f)
                lineTo(21.9f, 19.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 20.9f, 20.0f)
                lineTo(19.5f, 20.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 18.5f, 19.0f)
                lineTo(18.5f, 4.0f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 19.5f, 3.0f)
                close()
            }
        }
    }

    /** `i-batt` */
    val Battery: ImageVector by lazy {
        icon("batt") {
            line(1.6f, cap = StrokeCap.Butt) {
                moveTo(5.5f, 7.0f)
                lineTo(15.5f, 7.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 18.5f, 10.0f)
                lineTo(18.5f, 14.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 15.5f, 17.0f)
                lineTo(5.5f, 17.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 2.5f, 14.0f)
                lineTo(2.5f, 10.0f)
                arcTo(3.0f, 3.0f, 0.0f, false, true, 5.5f, 7.0f)
                close()
            }
            line(1.6f, cap = StrokeCap.Butt) {
                moveTo(21.0f, 11.0f)
                verticalLineToRelative(2.0f)
            }
        }
    }

    /** `i-wifi` */
    val Wifi: ImageVector by lazy {
        icon("wifi") {
            line(1.8f) {
                moveTo(2.5f, 8.5f)
                arcToRelative(15.0f, 15.0f, 0.0f, false, true, 19.0f, 0.0f)
                moveTo(6.0f, 12.5f)
                arcToRelative(10.0f, 10.0f, 0.0f, false, true, 12.0f, 0.0f)
                moveTo(9.5f, 16.5f)
                arcToRelative(5.0f, 5.0f, 0.0f, false, true, 5.0f, 0.0f)
            }
            solid {
                moveTo(11.0f, 19.5f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 13.0f, 19.5f)
                arcTo(1.0f, 1.0f, 0.0f, false, true, 11.0f, 19.5f)
                close()
            }
        }
    }

    /** `i-back` */
    val Back: ImageVector by lazy {
        icon("back") {
            line(2.0f) {
                moveTo(15.0f, 5.0f)
                lineToRelative(-7.0f, 7.0f)
                lineToRelative(7.0f, 7.0f)
            }
        }
    }

    /** `i-sort` */
    val Sort: ImageVector by lazy {
        icon("sort") {
            line(1.9f) {
                moveTo(4.0f, 7.0f)
                horizontalLineToRelative(16.0f)
                moveTo(4.0f, 12.0f)
                horizontalLineToRelative(11.0f)
                moveTo(4.0f, 17.0f)
                horizontalLineToRelative(6.0f)
            }
        }
    }
}

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "v3-$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

private fun ImageVector.Builder.line(
    width: Float,
    cap: StrokeCap = StrokeCap.Round,
    join: StrokeJoin = StrokeJoin.Round,
    block: PathBuilder.() -> Unit,
) {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = cap,
        strokeLineJoin = join,
        pathBuilder = block,
    )
}

private fun ImageVector.Builder.solid(block: PathBuilder.() -> Unit) {
    path(fill = SolidColor(Color.Black), pathBuilder = block)
}
