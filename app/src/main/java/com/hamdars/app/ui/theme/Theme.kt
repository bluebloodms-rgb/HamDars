package com.hamdars.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hamdars.app.R

/** Vazirmatn font family (bundled, OFL licensed). */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

val HamdarsTypography = Typography(
    // Token type scale (§15.1): Vazirmatn 400/500/600/700, Persian line-height 1.6.
    displayMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = TypeScale.DISPLAY_SP.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = TypeScale.HEADLINE_SP.sp,
        lineHeight = (TypeScale.HEADLINE_SP * TypeScale.LINE_HEIGHT).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = TypeScale.TITLE_SP.sp,
        lineHeight = (TypeScale.TITLE_SP * TypeScale.LINE_HEIGHT).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = TypeScale.BODY_SP.sp,
        lineHeight = (TypeScale.BODY_SP * TypeScale.LINE_HEIGHT).sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 14.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 12.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = TypeScale.LABEL_SP.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 11.sp,
    ),
)

// §15.1: M3 role palettes derived from the single brand seed (tonal).
// includes surface container + primary/secondary/tertiary and container roles.
private val LightColors = lightColorScheme(
    primary = Color(0xFF2D6A4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDE7CF),
    onPrimaryContainer = Color(0xFF0B3B21),
    secondary = Color(0xFF52796F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4E6DC),
    onSecondaryContainer = Color(0xFF1C3A30),
    tertiary = Color(0xFF7B5AA6),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4D6F2),
    onTertiaryContainer = Color(0xFF3B2457),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DAD8),
    onErrorContainer = Color(0xFF5C100B),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFE7E3DE),
    surfaceContainer = Color(0xFFF0EDE9),
    outlineVariant = Color(0xFFC7C2BC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF74C69D),
    onPrimary = Color(0xFF0B2B1D),
    primaryContainer = Color(0xFF3A762A),
    onPrimaryContainer = Color(0xFFE2F5E8),
    secondary = Color(0xFF84A98C),
    onSecondary = Color(0xFF15332A),
    secondaryContainer = Color(0xFF2E5147),
    onSecondaryContainer = Color(0xFFD9E8E0),
    tertiary = Color(0xFFC7A8E0),
    onTertiary = Color(0xFF33204D),
    tertiaryContainer = Color(0xFF5C3F80),
    onTertiaryContainer = Color(0xFFEFE4F7),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF4B130C),
    errorContainer = Color(0xFF8C2B24),
    onErrorContainer = Color(0xFFFFDCD7),
    background = Color(0xFF14161A),
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF1D2024),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF3A3E45),
    surfaceContainer = Color(0xFF24272C),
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
