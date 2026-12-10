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
 * Rank emblems and badge glyphs, drawn in the UI v3 icon language: a 24dp
 * grid, a ~1.9 stroke, round caps and joins, stroke-only so
 * [androidx.compose.material3.Icon] can tint them. Monochrome by
 * construction — the only colour a level surface may use is the #5DB98A
 * accent, and that is applied by the caller, never baked in here.
 *
 * The keys are the icon keys the account server sends in `LevelTitles`
 * (`icon`) and the badge ids in `Badges`; [rank] and [badgeGlyph] map them.
 * The helpers at the bottom are a copy of the ones in [V3Icons] on purpose:
 * that file is generated from the render sheet and must stay untouched.
 */
object LevelIcons {

    // ——— rank emblems ———

    /** Newcomer — a first spark. */
    val Spark: ImageVector by lazy {
        icon("level-spark") {
            line(1.8f) {
                moveTo(12f, 4.5f)
                lineTo(13.7f, 10.3f)
                lineTo(19.5f, 12f)
                lineTo(13.7f, 13.7f)
                lineTo(12f, 19.5f)
                lineTo(10.3f, 13.7f)
                lineTo(4.5f, 12f)
                lineTo(10.3f, 10.3f)
                close()
            }
        }
    }

    /** Viewer — an eye. */
    val Eye: ImageVector by lazy {
        icon("level-eye") {
            line(1.9f) {
                moveTo(2.5f, 12f)
                curveTo(5.4f, 7.6f, 8.5f, 6.2f, 12f, 6.2f)
                curveTo(15.5f, 6.2f, 18.6f, 7.6f, 21.5f, 12f)
                curveTo(18.6f, 16.4f, 15.5f, 17.8f, 12f, 17.8f)
                curveTo(8.5f, 17.8f, 5.4f, 16.4f, 2.5f, 12f)
                close()
            }
            line(1.9f) { circleAt(12f, 12f, 2.7f) }
        }
    }

    /** Fan — a heart. */
    val Heart: ImageVector by lazy {
        icon("level-heart") {
            line(1.9f) {
                moveTo(12f, 20f)
                curveTo(6.6f, 15.6f, 3.5f, 12.7f, 3.5f, 9.3f)
                curveTo(3.5f, 6.7f, 5.5f, 4.8f, 7.8f, 4.8f)
                curveTo(9.5f, 4.8f, 11f, 5.7f, 12f, 7.2f)
                curveTo(13f, 5.7f, 14.5f, 4.8f, 16.2f, 4.8f)
                curveTo(18.5f, 4.8f, 20.5f, 6.7f, 20.5f, 9.3f)
                curveTo(20.5f, 12.7f, 17.4f, 15.6f, 12f, 20f)
                close()
            }
        }
    }

    /** Regular — a calendar: here most days. */
    val Calendar: ImageVector by lazy {
        icon("level-calendar") {
            line(1.9f) {
                moveTo(6.5f, 5.5f)
                lineTo(17.5f, 5.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 20f, 8f)
                lineTo(20f, 17.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 17.5f, 20f)
                lineTo(6.5f, 20f)
                arcTo(2.5f, 2.5f, 0f, false, true, 4f, 17.5f)
                lineTo(4f, 8f)
                arcTo(2.5f, 2.5f, 0f, false, true, 6.5f, 5.5f)
                close()
            }
            line(1.9f) {
                moveTo(4f, 10f)
                horizontalLineTo(20f)
                moveTo(8.5f, 3.5f)
                verticalLineTo(6.5f)
                moveTo(15.5f, 3.5f)
                verticalLineTo(6.5f)
            }
        }
    }

    /** Binger — fast forward: one more episode. */
    val Forward: ImageVector by lazy {
        icon("level-forward") {
            line(1.9f) {
                moveTo(4.5f, 6.5f)
                lineTo(11f, 12f)
                lineTo(4.5f, 17.5f)
                close()
            }
            line(1.9f) {
                moveTo(12.5f, 6.5f)
                lineTo(19f, 12f)
                lineTo(12.5f, 17.5f)
                close()
            }
        }
    }

    /** Devotee — a flame: never misses a day. */
    val Flame: ImageVector by lazy {
        icon("level-flame") {
            line(1.9f) {
                moveTo(12f, 3.5f)
                curveTo(13.4f, 7.2f, 17.2f, 9f, 17.2f, 13.6f)
                curveTo(17.2f, 17f, 14.9f, 19.6f, 12f, 19.6f)
                curveTo(9.1f, 19.6f, 6.8f, 17f, 6.8f, 13.6f)
                curveTo(6.8f, 11.4f, 7.9f, 9.6f, 9.4f, 8.2f)
                curveTo(9.8f, 10f, 10.8f, 11f, 12f, 11.2f)
                curveTo(12.4f, 8.8f, 12.2f, 6f, 12f, 3.5f)
                close()
            }
        }
    }

    /** Curator — a bookmark: picks well. */
    val Bookmark: ImageVector by lazy {
        icon("level-bookmark") {
            line(1.9f) {
                moveTo(6.5f, 4f)
                horizontalLineTo(17.5f)
                arcTo(2f, 2f, 0f, false, true, 19.5f, 6f)
                verticalLineTo(20f)
                lineTo(12f, 16f)
                lineTo(4.5f, 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 6.5f, 4f)
                close()
            }
        }
    }

    /** Archivist — a box with a lid: keeps the whole shelf. */
    val Archive: ImageVector by lazy {
        icon("level-archive") {
            line(1.9f) {
                moveTo(4f, 4.5f)
                horizontalLineTo(20f)
                verticalLineTo(8.5f)
                horizontalLineTo(4f)
                close()
            }
            line(1.9f) {
                moveTo(5.5f, 8.5f)
                verticalLineTo(18.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 7f, 20f)
                horizontalLineTo(17f)
                arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 18.5f)
                verticalLineTo(8.5f)
                moveTo(10f, 12.5f)
                horizontalLineTo(14f)
            }
        }
    }

    /** Connoisseur — a cut gem: hard to impress. */
    val Gem: ImageVector by lazy {
        icon("level-gem") {
            line(1.9f) {
                moveTo(12f, 20f)
                lineTo(3.5f, 9.5f)
                lineTo(7.5f, 4.5f)
                lineTo(16.5f, 4.5f)
                lineTo(20.5f, 9.5f)
                close()
            }
            line(1.9f) {
                moveTo(3.5f, 9.5f)
                horizontalLineTo(20.5f)
                moveTo(9.5f, 4.5f)
                lineTo(12f, 9.5f)
                lineTo(14.5f, 4.5f)
            }
        }
    }

    /** Luminary — a sun. */
    val Sun: ImageVector by lazy {
        icon("level-sun") {
            line(1.9f) { circleAt(12f, 12f, 4f) }
            line(1.9f) {
                moveTo(12f, 2.5f)
                verticalLineTo(5f)
                moveTo(12f, 19f)
                verticalLineTo(21.5f)
                moveTo(2.5f, 12f)
                horizontalLineTo(5f)
                moveTo(19f, 12f)
                horizontalLineTo(21.5f)
                moveTo(5.3f, 5.3f)
                lineTo(7.1f, 7.1f)
                moveTo(16.9f, 16.9f)
                lineTo(18.7f, 18.7f)
                moveTo(18.7f, 5.3f)
                lineTo(16.9f, 7.1f)
                moveTo(7.1f, 16.9f)
                lineTo(5.3f, 18.7f)
            }
        }
    }

    /** Legend — a crown. */
    val Crown: ImageVector by lazy {
        icon("level-crown") {
            line(1.9f) {
                moveTo(4f, 18.5f)
                lineTo(3.5f, 7.5f)
                lineTo(8.5f, 12f)
                lineTo(12f, 5f)
                lineTo(15.5f, 12f)
                lineTo(20.5f, 7.5f)
                lineTo(20f, 18.5f)
                close()
            }
        }
    }

    /** Eternal — the long loop. */
    val Infinity: ImageVector by lazy {
        icon("level-infinity") {
            line(1.9f) {
                moveTo(12f, 12f)
                curveTo(10.5f, 9.5f, 9f, 8.5f, 7.2f, 8.5f)
                curveTo(5.2f, 8.5f, 3.5f, 10f, 3.5f, 12f)
                curveTo(3.5f, 14f, 5.2f, 15.5f, 7.2f, 15.5f)
                curveTo(9f, 15.5f, 10.5f, 14.5f, 12f, 12f)
                curveTo(13.5f, 9.5f, 15f, 8.5f, 16.8f, 8.5f)
                curveTo(18.8f, 8.5f, 20.5f, 10f, 20.5f, 12f)
                curveTo(20.5f, 14f, 18.8f, 15.5f, 16.8f, 15.5f)
                curveTo(15f, 15.5f, 13.5f, 14.5f, 12f, 12f)
                close()
            }
        }
    }

    // ——— badge glyphs ———

    /** First episode — a play button in a ring. */
    val PlayCircle: ImageVector by lazy {
        icon("level-play-circle") {
            line(1.9f) { circleAt(12f, 12f, 8.5f) }
            line(1.9f) {
                moveTo(10f, 8.6f)
                lineTo(15.8f, 12f)
                lineTo(10f, 15.4f)
                close()
            }
        }
    }

    /** 500 episodes — a stack of episodes. */
    val Stack: ImageVector by lazy {
        icon("level-stack") {
            line(1.9f) {
                moveTo(12f, 4f)
                lineTo(20.5f, 8f)
                lineTo(12f, 12f)
                lineTo(3.5f, 8f)
                close()
            }
            line(1.9f) {
                moveTo(3.5f, 12f)
                lineTo(12f, 16f)
                lineTo(20.5f, 12f)
                moveTo(3.5f, 16f)
                lineTo(12f, 20f)
                lineTo(20.5f, 16f)
            }
        }
    }

    /** 1,000 episodes — a full shelf. */
    val Shelf: ImageVector by lazy {
        icon("level-shelf") {
            line(1.9f) {
                moveTo(3.5f, 20f)
                horizontalLineTo(20.5f)
                moveTo(5.5f, 20f)
                verticalLineTo(6.5f)
                horizontalLineTo(8.5f)
                verticalLineTo(20f)
                moveTo(10.5f, 20f)
                verticalLineTo(4.5f)
                horizontalLineTo(13.5f)
                verticalLineTo(20f)
                moveTo(15.5f, 20f)
                verticalLineTo(8f)
                horizontalLineTo(18.5f)
                verticalLineTo(20f)
            }
        }
    }

    /** Marathon — a bolt: twelve episodes in a day. */
    val Bolt: ImageVector by lazy {
        icon("level-bolt") {
            line(1.9f) {
                moveTo(13.5f, 3f)
                lineTo(5.5f, 13.5f)
                horizontalLineTo(11f)
                lineTo(10.5f, 21f)
                lineTo(18.5f, 10.5f)
                horizontalLineTo(13f)
                close()
            }
        }
    }

    /** Finisher — a tick in a ring. */
    val CheckCircle: ImageVector by lazy {
        icon("level-check-circle") {
            line(1.9f) { circleAt(12f, 12f, 8.5f) }
            line(1.9f) {
                moveTo(8.2f, 12.3f)
                lineTo(11f, 15f)
                lineTo(16f, 9.5f)
            }
        }
    }

    /** Completionist — two ticks. */
    val CheckAll: ImageVector by lazy {
        icon("level-check-all") {
            line(1.9f) {
                moveTo(2.5f, 13.5f)
                lineTo(6.5f, 17.5f)
                lineTo(14f, 8f)
            }
            line(1.9f) {
                moveTo(11f, 17.5f)
                lineTo(12f, 16.5f)
                lineTo(21.5f, 5.5f)
            }
        }
    }

    /** Month streak — a calendar with a tick. */
    val CalendarCheck: ImageVector by lazy {
        icon("level-calendar-check") {
            line(1.9f) {
                moveTo(6.5f, 5.5f)
                lineTo(17.5f, 5.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 20f, 8f)
                lineTo(20f, 17.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 17.5f, 20f)
                lineTo(6.5f, 20f)
                arcTo(2.5f, 2.5f, 0f, false, true, 4f, 17.5f)
                lineTo(4f, 8f)
                arcTo(2.5f, 2.5f, 0f, false, true, 6.5f, 5.5f)
                close()
            }
            line(1.9f) {
                moveTo(8.8f, 14.6f)
                lineTo(11.2f, 16.9f)
                lineTo(15.4f, 12.4f)
                moveTo(8.5f, 3.5f)
                verticalLineTo(6.5f)
                moveTo(15.5f, 3.5f)
                verticalLineTo(6.5f)
            }
        }
    }

    /** Halfway — a pennant. */
    val Flag: ImageVector by lazy {
        icon("level-flag") {
            line(1.9f) {
                moveTo(6f, 21f)
                verticalLineTo(3.5f)
            }
            line(1.9f) {
                moveTo(6f, 4.5f)
                lineTo(18f, 4.5f)
                lineTo(15f, 8.5f)
                lineTo(18f, 12.5f)
                lineTo(6f, 12.5f)
            }
        }
    }

    /** Admin — a shield with a tick. */
    val ShieldCheck: ImageVector by lazy {
        icon("level-shield-check") {
            line(1.9f) {
                moveTo(12f, 3.5f)
                lineTo(19.5f, 6f)
                verticalLineTo(11.5f)
                curveTo(19.5f, 16f, 16.5f, 19.2f, 12f, 20.5f)
                curveTo(7.5f, 19.2f, 4.5f, 16f, 4.5f, 11.5f)
                verticalLineTo(6f)
                close()
            }
            line(1.9f) {
                moveTo(8.8f, 11.8f)
                lineTo(11.2f, 14.2f)
                lineTo(15.4f, 9.6f)
            }
        }
    }

    /** Moderator — a gavel. */
    val Gavel: ImageVector by lazy {
        icon("level-gavel") {
            line(1.9f) {
                moveTo(14.5f, 4.5f)
                lineTo(19.5f, 9.5f)
                lineTo(17f, 12f)
                lineTo(12f, 7f)
                close()
            }
            line(1.9f) {
                moveTo(13f, 10f)
                lineTo(5f, 18f)
                moveTo(4f, 20.5f)
                horizontalLineTo(12f)
            }
        }
    }

    /** Neutral badge glyph, also the fallback for an id we do not know. */
    val Medal: ImageVector by lazy {
        icon("level-medal") {
            line(1.9f) { circleAt(12f, 14.5f, 5.5f) }
            line(1.9f) {
                moveTo(8.5f, 9.8f)
                lineTo(6.5f, 3.5f)
                lineTo(12f, 5.5f)
                lineTo(17.5f, 3.5f)
                lineTo(15.5f, 9.8f)
            }
        }
    }

    // ——— lookups ———

    /**
     * Glyph for a rank or staff icon key from the server. The legacy keys of
     * the old ladder are still mapped, so an older server or a cached role
     * never falls through to a blank pill.
     */
    fun rank(key: String): ImageVector = when (key) {
        "spark", "sparkle" -> Spark
        "eye" -> Eye
        "heart" -> Heart
        "calendar" -> Calendar
        "forward" -> Forward
        "flame", "phoenix" -> Flame
        "bookmark" -> Bookmark
        "archive" -> Archive
        "gem", "diamond" -> Gem
        "sun" -> Sun
        "crown", "trophy" -> Crown
        "infinity" -> Infinity
        "admin" -> ShieldCheck
        "gavel" -> Gavel
        "medal" -> Medal
        "compass" -> V3Icons.Compass
        "star" -> V3Icons.Star
        "film" -> V3Icons.Film
        "grid" -> V3Icons.Grid
        "bolt" -> Bolt
        "shield" -> ShieldCheck
        "moon", "planet", "rocket", "mountain", "sprout" -> Spark
        else -> Medal
    }

    /** Glyph for a badge id that is not a level badge; null for `level_N`. */
    fun badgeGlyph(id: String): ImageVector? = when (id) {
        "first_episode" -> PlayCircle
        "episodes_100" -> V3Icons.Film
        "episodes_500" -> Stack
        "episodes_1000" -> Shelf
        "marathon" -> Bolt
        "finisher" -> CheckCircle
        "completionist" -> CheckAll
        "collector" -> V3Icons.Grid
        "streak_7" -> Flame
        "streak_30" -> CalendarCheck
        "critic" -> V3Icons.Star
        "voice" -> V3Icons.Chat
        else -> null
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

/** A full circle as two half arcs; the path DSL has no addOval. */
private fun PathBuilder.circleAt(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}
