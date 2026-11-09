package com.hamdars.app.ui.lazhvard.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * «لاجورد» palette (DESIGN_V5.md). The only file that may contain colour
 * literals. Every text/background pair below is covered by LazhvardContrastTest
 * (≥ 4.5:1 for text, ≥ 3:1 for graphical marks).
 *
 * Role mapping:
 *  - primary   = lapis      → actions and selection
 *  - secondary = saffron    → "now" (current time, running timer, today)
 *  - tertiary  = turquoise  → done / success
 *  - error     = jujube     → late and destructive only
 */
internal val LazhvardLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF2748B8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E1FA),
    onPrimaryContainer = Color(0xFF0F2370),
    secondary = Color(0xFF8A5E00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE9B0),
    onSecondaryContainer = Color(0xFF4D3500),
    tertiary = Color(0xFF0B7A71),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDEFEA),
    onTertiaryContainer = Color(0xFF00423C),
    error = Color(0xFFB3382F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDAD6),
    onErrorContainer = Color(0xFF4A0F0A),
    background = Color(0xFFEEF1F6),
    onBackground = Color(0xFF14204A),
    surface = Color(0xFFF7F8FB),
    onSurface = Color(0xFF14204A),
    surfaceVariant = Color(0xFFE3E8F1),
    onSurfaceVariant = Color(0xFF4A5578),
    outline = Color(0xFF7B86A8),
    outlineVariant = Color(0xFFD0D7E5),
    scrim = Color(0xFF000000),
)

internal val LazhvardDark: ColorScheme = darkColorScheme(
    primary = Color(0xFF8FA8FF),
    onPrimary = Color(0xFF0A1A5C),
    primaryContainer = Color(0xFF22337A),
    onPrimaryContainer = Color(0xFFDDE4FF),
    secondary = Color(0xFFFFC445),
    onSecondary = Color(0xFF3A2900),
    secondaryContainer = Color(0xFF5A4000),
    onSecondaryContainer = Color(0xFFFFE3A0),
    tertiary = Color(0xFF4FD1C5),
    onTertiary = Color(0xFF00302C),
    tertiaryContainer = Color(0xFF0F4F49),
    onTertiaryContainer = Color(0xFFBDF3EC),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF4A0A06),
    errorContainer = Color(0xFF7A2A24),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0D1226),
    onBackground = Color(0xFFE8ECF8),
    surface = Color(0xFF151B36),
    onSurface = Color(0xFFE8ECF8),
    surfaceVariant = Color(0xFF1F2747),
    onSurfaceVariant = Color(0xFFAEB7D6),
    outline = Color(0xFF6B77A3),
    outlineVariant = Color(0xFF2C3560),
    scrim = Color(0xFF000000),
)

/**
 * Colours Material has no role for. [now] is saffron as a *graphic* (the dot on
 * the time thread, the running-timer arc); for saffron *text* use
 * `colorScheme.secondary`.
 */
@Immutable
data class LzExtras(
    val now: Color,
    val done: Color,
    val late: Color,
    val thread: Color,
)

internal val LzExtrasLight = LzExtras(
    now = Color(0xFFB87800),
    done = Color(0xFF0B7A71),
    late = Color(0xFFB3382F),
    thread = Color(0xFFD0D7E5),
)

internal val LzExtrasDark = LzExtras(
    now = Color(0xFFFFC445),
    done = Color(0xFF4FD1C5),
    late = Color(0xFFFF8A80),
    thread = Color(0xFF2C3560),
)

val LocalLzExtras = staticCompositionLocalOf { LzExtrasLight }
val LocalLzDark = staticCompositionLocalOf { false }
