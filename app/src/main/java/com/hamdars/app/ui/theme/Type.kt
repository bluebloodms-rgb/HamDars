package com.hamdars.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hamdars.app.R

/** Vazirmatn font family (bundled, OFL licensed). The only family in the app:
 *  DESIGN_SPEC §3 — "Do not use faux bold or alternate Latin UI fonts". */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/**
 * «حاشیه‌نویس» type scale (DESIGN_SPEC §3): size / line-height / weight.
 *
 * The previous v3 "Blossom" scale ran body at 16sp with display at 34; this
 * direction is *denser* — display drops to 30, body to 15, and the line-height
 * stays generous (25/15 ≈ 1.67) because Persian needs the vertical room. Every
 * weight is a real bundled weight, never synthetic bold.
 */
val HamdarsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 30.sp, lineHeight = 38.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 30.sp, lineHeight = 38.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 32.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp, lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 25.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 23.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp, lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp, lineHeight = 19.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 18.sp,
    ),
)

/**
 * The hero numeral for Today / summary surfaces (DESIGN_SPEC §3 `numeralHero`
 * 42/44/700). Typography-only, with a semantic label supplied by the caller —
 * a bare giant number is never shown alone.
 */
val HamNumeralHero = TextStyle(
    fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
    fontSize = 42.sp, lineHeight = 44.sp,
)
