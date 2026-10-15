package com.hamdars.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * «حاشیه‌نویس» — the app as a well-kept paper notebook: warm paper, ink
 * hierarchy, green study marks, restrained terracotta for urgency.
 * Source of truth: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §2 and
 * `BUILD_PROMPT.md` (Phase 1 = tokens only). This supersedes the v3 "Blossom"
 * palette that shipped in the D0–D7 pass.
 *
 * Conflict resolved on evidence, not taste: the two source files disagree on
 * `onSurfaceVariant`. DESIGN_SPEC's light `#6F756F` measures **4.26:1** on
 * `background` — below WCAG AA for body text, which the same spec mandates.
 * BUILD_PROMPT's `#424741` measures **8.59:1**. We ship BUILD_PROMPT's values
 * and `TokenContrastTest` locks the choice. Recorded in REBUILD/TEST_REPORT.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF315A4A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E8DE),
    onPrimaryContainer = Color(0xFF153428),
    secondary = Color(0xFF8D4A2F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3D9CB),
    onSecondaryContainer = Color(0xFF462112),
    tertiary = Color(0xFF6C657A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4DFEA),
    onTertiaryContainer = Color(0xFF383244),
    background = Color(0xFFF7F3EB),
    onBackground = Color(0xFF1D211F),
    surface = Color(0xFFFFFCF6),
    onSurface = Color(0xFF1D211F),
    surfaceVariant = Color(0xFFEEE7D9),
    onSurfaceVariant = Color(0xFF424741),
    surfaceDim = Color(0xFFDDD9D1),
    surfaceBright = Color(0xFFFFFCF6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EEE6),
    surfaceContainer = Color(0xFFECE8E0),
    surfaceContainerHigh = Color(0xFFE7E3DB),
    surfaceContainerHighest = Color(0xFFE1DDD5),
    outline = Color(0xFF6F756F),
    outlineVariant = Color(0xFFBFC2BA),
    error = Color(0xFFA64032),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF8DAD4),
    onErrorContainer = Color(0xFF45130D),
    inverseSurface = Color(0xFF2E322F),
    inverseOnSurface = Color(0xFFF8F7F2),
    inversePrimary = Color(0xFFA9DCC3),
)

/** Work domain accent tokens (DOMAIN_ACCENTS.md). Additive extension — core palette unchanged. */
val WorkLight = WorkTokens(
    workPrimary = Color(0xFF3A4F6A),
    workPrimaryContainer = Color(0xFFE8EDF2),
    onWorkPrimaryContainer = Color(0xFF1A1A2E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9ED2B8),
    onPrimary = Color(0xFF17362A),
    primaryContainer = Color(0xFF315A4A),
    onPrimaryContainer = Color(0xFFE0F2E8),
    secondary = Color(0xFFE3A78A),
    onSecondary = Color(0xFF472315),
    secondaryContainer = Color(0xFF6E3A26),
    onSecondaryContainer = Color(0xFFFCE3D7),
    tertiary = Color(0xFFC9C0D5),
    onTertiary = Color(0xFF342E3D),
    tertiaryContainer = Color(0xFF51495C),
    onTertiaryContainer = Color(0xFFEFE7F7),
    background = Color(0xFF171A18),
    onBackground = Color(0xFFEDEBE5),
    surface = Color(0xFF202420),
    onSurface = Color(0xFFEDEBE5),
    surfaceVariant = Color(0xFF2A2D28),
    onSurfaceVariant = Color(0xFFD7D9D4),
    surfaceDim = Color(0xFF121512),
    surfaceBright = Color(0xFF2A2E2B),
    surfaceContainerLowest = Color(0xFF0F120F),
    surfaceContainerLow = Color(0xFF1A1E1B),
    surfaceContainer = Color(0xFF202420),
    surfaceContainerHigh = Color(0xFF2A2E2B),
    surfaceContainerHighest = Color(0xFF343834),
    outline = Color(0xFF9A9B94),
    outlineVariant = Color(0xFF474A45),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF561F18),
    errorContainer = Color(0xFF7F3026),
    onErrorContainer = Color(0xFFFFDAD4),
    inverseSurface = Color(0xFFEDEBE5),
    inverseOnSurface = Color(0xFF2E322F),
    inversePrimary = Color(0xFF315A4A),
)

/** Work domain accent tokens (DOMAIN_ACCENTS.md). Additive extension — core palette unchanged. */
val WorkDark = WorkTokens(
    workPrimary = Color(0xFF7BA8D4),
    workPrimaryContainer = Color(0xFF2C3E50),
    onWorkPrimaryContainer = Color(0xFFE3F2FD),
)

/** Work domain accent token bundle. Additive extension — core palette unchanged. */
data class WorkTokens(
    val workPrimary: Color,
    val workPrimaryContainer: Color,
    val onWorkPrimaryContainer: Color,
)

/** Domain enum for type-safe domain-aware theming (Study, Work, Personal). */
enum class HamDomain { Study, Work, Personal }

/** Domain accent tokens resolved per theme. */
@Composable
fun domainAccents(): DomainAccents {
    val isDark = LocalHamDarkTheme.current
    return if (isDark) DomainAccents.Dark else DomainAccents.Light
}

/** Domain accent token accessors for all three domains. */
data class DomainAccents(
    val studyPrimary: Color,
    val studyPrimaryContainer: Color,
    val studyOnPrimaryContainer: Color,
    val personalTertiary: Color,
    val personalTertiaryContainer: Color,
    val personalOnTertiaryContainer: Color,
    val workPrimary: Color,
    val workPrimaryContainer: Color,
    val workOnPrimaryContainer: Color,
) {
    companion object {
        val Light = DomainAccents(
            studyPrimary = LightColors.primary,
            studyPrimaryContainer = LightColors.primaryContainer,
            studyOnPrimaryContainer = LightColors.onPrimaryContainer,
            personalTertiary = LightColors.tertiary,
            personalTertiaryContainer = LightColors.tertiaryContainer,
            personalOnTertiaryContainer = LightColors.onTertiaryContainer,
            workPrimary = WorkLight.workPrimary,
            workPrimaryContainer = WorkLight.workPrimaryContainer,
            workOnPrimaryContainer = WorkLight.onWorkPrimaryContainer,
        )
        val Dark = DomainAccents(
            studyPrimary = DarkColors.primary,
            studyPrimaryContainer = DarkColors.primaryContainer,
            studyOnPrimaryContainer = DarkColors.onPrimaryContainer,
            personalTertiary = DarkColors.tertiary,
            personalTertiaryContainer = DarkColors.tertiaryContainer,
            personalOnTertiaryContainer = DarkColors.onTertiaryContainer,
            workPrimary = WorkDark.workPrimary,
            workPrimaryContainer = WorkDark.workPrimaryContainer,
            workOnPrimaryContainer = WorkDark.onWorkPrimaryContainer,
        )
    }

    /** Returns the primary color for the given domain. */
    fun primary(domain: HamDomain): Color = when (domain) {
        HamDomain.Study -> studyPrimary
        HamDomain.Personal -> personalTertiary
        HamDomain.Work -> workPrimary
    }

    /** Returns the primary container color for the given domain. */
    fun primaryContainer(domain: HamDomain): Color = when (domain) {
        HamDomain.Study -> studyPrimaryContainer
        HamDomain.Personal -> personalTertiaryContainer
        HamDomain.Work -> workPrimaryContainer
    }

    /** Returns the on-primary-container color for the given domain. */
    fun onPrimaryContainer(domain: HamDomain): Color = when (domain) {
        HamDomain.Study -> studyOnPrimaryContainer
        HamDomain.Personal -> personalOnTertiaryContainer
        HamDomain.Work -> workOnPrimaryContainer
    }
}

/**
 * Deadline urgency ramp (DESIGN_SPEC §6). Never colour alone: every bucket
 * ships with an icon and an explicit Persian word, so the state survives
 * colour-blindness and greyscale.
 */
object HamUrgency {
    data class Ramp(val container: Color, val content: Color, val label: String)

    val NormalLight = Ramp(Color(0xFFECE8E0), Color(0xFF1D211F), "عادی")
    val NormalDark = Ramp(Color(0xFF2A2E2B), Color(0xFFEDEBE5), "عادی")
    val SoonLight = Ramp(Color(0xFFF2D1A6), Color(0xFF4E3217), "نزدیک")
    val SoonDark = Ramp(Color(0xFF644823), Color(0xFFFFE4B9), "نزدیک")
    val UrgentLight = Ramp(Color(0xFFF8DAD4), Color(0xFF45130D), "فوری")
    val UrgentDark = Ramp(Color(0xFF7F3026), Color(0xFFFFDAD4), "فوری")
}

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
    // Brand palettes are pinned on purpose: no dynamic colour, so the paper
    // canvas and the margin-rule signature look identical on every device and
    // in every screenshot.
    val colorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalHamDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HamdarsTypography,
            shapes = HamDarsShapes,
            content = content,
        )
    }
}

/**
 * Whether the app is currently rendering the dark scheme.
 *
 * Needed because several components must pick a *different* colour for the same
 * concept per theme (the urgency ramp has hand-picked light and dark values —
 * `HamUrgency` — and greyscale them differently on purpose). Deriving that from
 * `background` luminance inside a component looks clever and is wrong the first
 * time a component is drawn on a coloured surface. The theme is the only place
 * that genuinely knows, so it publishes the answer.
 */
val LocalHamDarkTheme = staticCompositionLocalOf { false }

/** The colour schemes, exposed for tests and the debug gallery. */
object HamPalettes {
    val light: androidx.compose.material3.ColorScheme get() = LightColors
    val dark: androidx.compose.material3.ColorScheme get() = DarkColors
    fun urgency(dark: Boolean, bucket: String): HamUrgency.Ramp = when (bucket) {
        "soon" -> if (dark) HamUrgency.SoonDark else HamUrgency.SoonLight
        "urgent" -> if (dark) HamUrgency.UrgentDark else HamUrgency.UrgentLight
        else -> if (dark) HamUrgency.NormalDark else HamUrgency.NormalLight
    }
}
