package com.hamdars.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// v3 "Blossom" palettes (DESIGN_SPEC.md — code exactly these values).
// Warm paper light theme; amber secondary, terracotta tertiary (urgency only).
private val LightColors = lightColorScheme(
    primary = Color(0xFF2D6A4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB7E4C7),
    onPrimaryContainer = Color(0xFF0B2E1F),
    secondary = Color(0xFFA47148),
    onSecondary = Color(0xFFFFFFFF), // large/bold text only (~4.0:1); body text uses the container pair
    secondaryContainer = Color(0xFFF0E3D5),
    onSecondaryContainer = Color(0xFF3A2A1A),
    tertiary = Color(0xFFA44A3F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF5DDD8),
    onTertiaryContainer = Color(0xFF4A1F19),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DAD8),
    onErrorContainer = Color(0xFF5C100B),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1C1B17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF23211C),
    surfaceVariant = Color(0xFFF1EDE6),
    onSurfaceVariant = Color(0xFF6B6557),
    surfaceContainer = Color(0xFFF0EDE9),
    outline = Color(0xFFDDD6C8),
    outlineVariant = Color(0xFFC7C2BC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FC79E),
    onPrimary = Color(0xFF0B2B1D),
    primaryContainer = Color(0xFF1F4735),
    onPrimaryContainer = Color(0xFFD7F0E0),
    secondary = Color(0xFFD4A373),
    onSecondary = Color(0xFF1C1B17),
    secondaryContainer = Color(0xFF4A3524),
    onSecondaryContainer = Color(0xFFF0E3D5),
    tertiary = Color(0xFFE08A7E),
    onTertiary = Color(0xFF2A0E0B),
    tertiaryContainer = Color(0xFF5C2822),
    onTertiaryContainer = Color(0xFFF5DDD8),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF4B130C),
    errorContainer = Color(0xFF8C2B24),
    onErrorContainer = Color(0xFFFFDCD7),
    background = Color(0xFF14161A),
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF1B1E23),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF23262C),
    onSurfaceVariant = Color(0xFFB0A99E),
    surfaceContainer = Color(0xFF24272C),
    outline = Color(0xFF3A3E45),
    outlineVariant = Color(0xFF565B5F),
)

/** Names for the DEBUG-BUILDS theme override pref. Only the ThemeDebugReceiver
 *  (src/debug) ever writes it; release builds never set it, so HamdarsTheme just
 *  follows the OS dark mode for them. */
object DebugTheme {
    const val PREFS = "hamdars_debug_theme"
    const val KEY_SCHEME = "scheme"
}

/** Reads the debug theme override ("dark"/"light"), falling back to the OS.
 *  Only a DEBUG-BUILDS receiver ever writes the pref, so release builds just
 *  follow the system (§10). An unset key simply returns the system value. */
@Composable
private fun resolvedDark(): Boolean {
    val override = LocalContext.current.getSharedPreferences(
        DebugTheme.PREFS, android.content.Context.MODE_PRIVATE,
    ).getString(DebugTheme.KEY_SCHEME, null)
    return when (override) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
}

/** App theme: follows system dark mode (debug-overridable via ThemeDebugReceiver).
 *  RTL is FORCED app-wide (§12.2): the UI is Persian regardless of the system
 *  language, so the layout direction must always be RTL. */
@Composable
fun HamdarsTheme(
    darkTheme: Boolean = resolvedDark(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            // Keep the brand palette; do not use dynamic color so the app
            // looks the same on every device and in screenshots.
            if (darkTheme) DarkColors else LightColors
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HamdarsTypography,
            content = content,
        )
    }
}
