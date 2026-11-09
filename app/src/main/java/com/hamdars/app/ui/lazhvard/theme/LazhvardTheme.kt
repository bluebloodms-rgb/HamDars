package com.hamdars.app.ui.lazhvard.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** Same preference the DEBUG-only ThemeDebugReceiver writes ("dark"/"light"). */
private const val DEBUG_PREFS = "hamdars_debug_theme"
private const val DEBUG_KEY = "scheme"

@Composable
private fun resolvedDark(): Boolean {
    val override = LocalContext.current
        .getSharedPreferences(DEBUG_PREFS, Context.MODE_PRIVATE)
        .getString(DEBUG_KEY, null)
    return when (override) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
}

/**
 * App theme. Palette is pinned (no dynamic colour) so every device and
 * screenshot looks identical. RTL is forced app-wide: the UI is Persian
 * regardless of the system language.
 */
@Composable
fun LazhvardTheme(
    darkTheme: Boolean = resolvedDark(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalLzDark provides darkTheme,
        LocalLzExtras provides (if (darkTheme) LzExtrasDark else LzExtrasLight),
        // TEMPORARY (removed in L7 with the old kit): screens not yet rebuilt
        // still read the old dark-mode flag for their urgency ramp.
        com.hamdars.app.ui.theme.LocalHamDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) LazhvardDark else LazhvardLight,
            typography = LazhvardTypography,
            shapes = LazhvardShapes,
            content = content,
        )
    }
}

/** `MaterialTheme.lz.now` etc. */
val MaterialTheme.lz: LzExtras
    @Composable get() = LocalLzExtras.current
