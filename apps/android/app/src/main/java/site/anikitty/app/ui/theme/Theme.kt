// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import site.anikitty.app.R

/**
 * AniFuse canvas — strictly monochrome. Artwork supplies the colour;
 * chrome only ever uses the eight steps in [KittyMono].
 */
object KittyMono {
    val Black = Color(0xFF080808)
    val Coal = Color(0xFF101010)
    val Carbon = Color(0xFF151515)
    val Graphite = Color(0xFF1C1C1C)
    val Line = Color(0xFF292929)
    val Ash = Color(0xFF707070)
    val Silver = Color(0xFFA1A1A1)
    val White = Color(0xFFFFFFFF)

    /** Hairline on a solid black dock or control bar. */
    val Hairline = Color.White.copy(alpha = 0.22f)
}

/**
 * The one accent. Muted green, used sparingly: progress fills, score badges,
 * "Next episode" labels, and focus/active indicators. Never a surface, never a
 * gradient, never a whole button.
 */
val KittyGreen = Color(0xFF5DB98A)

/** Green at low alpha for a focus ring or a score badge backing. */
val KittyGreenSoft = Color(0x295DB98A)

/**
 * Layered surfaces. Page → card → raised → pressed, split by #292929 hairlines.
 */
object KittySurfaces {
    val page = KittyMono.Black
    val card = KittyMono.Coal
    val raised = KittyMono.Carbon
    val pressed = KittyMono.Graphite
    val hairline = KittyMono.Line
}

val KittyInk = KittyMono.Black
val KittyPage = KittyMono.Black
val KittySurface = KittyMono.Coal
val KittySurfaceElevated = KittyMono.Carbon
val KittyGlass = KittyMono.Coal
val KittyGlassStrong = KittyMono.Graphite
val KittyText = KittyMono.White
val KittyMuted = KittyMono.Silver
val KittyFaint = KittyMono.Ash
val KittyDisabled = KittyMono.Ash
val KittyOutline = KittyMono.Line
val KittyOutlineSoft = KittyMono.Line

/** Selected controls are solid white with ink text. No hue accent. */
val KittyAccent = KittyMono.White
val KittyAccentGlow = KittyMono.White
val KittyOnAccent = KittyMono.Black

/** The home dock is a solid white pill; the selected tab is a black pill. */
val KittyNavPillSurface = KittyMono.White
val KittyNavPillBorder = KittyMono.White
val KittyNavPillSelected = KittyMono.Black
val KittyNavPillSelectedContent = KittyMono.White
val KittyNavPillContent = KittyMono.Ash

val KittyAmbientWash = Color.Transparent

/** Flat #080808 page — AMOLED / true-black mode. */
val KittyPageFlatBrush: Brush
    get() = Brush.verticalGradient(
        colors = listOf(KittyPage, KittyPage),
    )

/**
 * One grey step at the top fading to the page. Still inside the palette;
 * artwork stays the only source of colour.
 */
val KittyPageGlassBrush: Brush
    get() = Brush.verticalGradient(
        0f to KittyMono.Coal,
        0.35f to KittyMono.Black,
        1f to KittyMono.Black,
    )

fun kittyPageBrush(glass: Boolean): Brush =
    if (glass) KittyPageGlassBrush else KittyPageFlatBrush

object PlayerChrome {
    val Paper = KittyMono.White
    val Ink = KittyMono.Black
    val Graphite = KittyMono.Silver
    val Faint = KittyMono.Ash
    val Smoke = Color(0xCC080808)
    /** Control bars are flat: solid black with a white hairline. */
    val Sheet = KittyMono.Carbon
    val SheetStroke = KittyMono.Line
    val Bar = KittyMono.Black
    val BarStroke = KittyMono.Hairline
    val RowSelected = KittyMono.Graphite
    val Disc = KittyMono.Coal
    val DiscStroke = KittyMono.Hairline
    val DiscLarge = KittyMono.Graphite
    val Accent = KittyAccent
    /** Played part of the seek bar. The green accent, flat. */
    val Progress = KittyGreen
    val ProgressGlow = KittyGreen.copy(alpha = 0.35f)
    val TrackGlass = KittyMono.Line
    val MarkerIntro = Color.White.copy(alpha = 0.55f)
    val MarkerCredits = Paper.copy(alpha = 0.35f)
    val MarkerRecap = Paper.copy(alpha = 0.45f)
}

@Immutable
data class KittyPalette(
    val page: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val surface: Color,
    val hairline: Color,
    val accent: Color,
    val onAccent: Color,
    val dark: Boolean,
)

val KittyDarkPalette = KittyPalette(
    page = KittyPage,
    text = KittyText,
    muted = KittyMuted,
    faint = KittyFaint,
    surface = KittySurface,
    hairline = KittyOutlineSoft,
    accent = KittyAccent,
    onAccent = KittyOnAccent,
    dark = true,
)

val LocalKittyPalette = staticCompositionLocalOf { KittyDarkPalette }

private val DarkColors = darkColorScheme(
    primary = KittyAccent,
    onPrimary = KittyOnAccent,
    secondary = KittySurfaceElevated,
    onSecondary = KittyText,
    background = KittyPage,
    onBackground = KittyText,
    surface = KittySurface,
    onSurface = KittyText,
    onSurfaceVariant = KittyMuted,
    outline = KittyOutline,
    error = KittyMono.White,
    surfaceVariant = KittySurfaceElevated,
    outlineVariant = KittyOutline,
    surfaceContainer = KittySurface,
    surfaceContainerHigh = KittySurfaceElevated,
    surfaceContainerHighest = KittyGlassStrong,
)

/** Brand type — the same Plus Jakarta Sans family the website uses. */
val KittySans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.Black),
)

private val KittyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Black,
        fontSize = 48.sp,
        letterSpacing = (-1.6).sp,
        lineHeight = 52.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Black,
        fontSize = 40.sp,
        letterSpacing = (-1.4).sp,
        lineHeight = 44.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = (-0.9).sp,
        lineHeight = 38.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        letterSpacing = (-0.8).sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.6).sp,
        lineHeight = 31.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = (-0.5).sp,
        lineHeight = 29.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = (-0.3).sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.2).sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = (-0.1).sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = KittySans,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun AniKittyTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    LookState.ensure(context)
    // AniFuse is a black-and-white product. There is no light theme: system
    // light mode does not introduce a second palette or a coloured accent.
    val glassLook = LookState.look != "amoled"
    val palette = KittyDarkPalette.copy(
        accent = KittyAccent,
        onAccent = KittyOnAccent,
        surface = KittySurface,
        dark = true,
    )
    CompositionLocalProvider(LocalKittyPalette provides palette) {
        MaterialTheme(
            colorScheme = DarkColors,
            typography = KittyTypography,
            content = content,
        )
    }
}
