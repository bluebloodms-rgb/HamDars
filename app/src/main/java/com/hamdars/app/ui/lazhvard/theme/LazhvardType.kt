package com.hamdars.app.ui.lazhvard.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hamdars.app.R

/** Vazirmatn, bundled and OFL-licensed. Real weights only — no synthetic bold. */
val LzFont = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = LzFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
)

/**
 * Hierarchy comes from size and weight contrast on one family
 * (DESIGN_V5: day title 32/700, headline 24/700, title 17/600, body 15 ×1.7,
 * label 13/500). Persian needs the generous line height.
 */
val LazhvardTypography = Typography(
    displayLarge = style(32, 44, FontWeight.Bold),
    displayMedium = style(32, 44, FontWeight.Bold),
    displaySmall = style(28, 40, FontWeight.Bold),
    headlineLarge = style(24, 34, FontWeight.Bold),
    headlineMedium = style(24, 34, FontWeight.Bold),
    headlineSmall = style(20, 30, FontWeight.SemiBold),
    titleLarge = style(20, 30, FontWeight.SemiBold),
    titleMedium = style(17, 26, FontWeight.SemiBold),
    titleSmall = style(15, 24, FontWeight.SemiBold),
    bodyLarge = style(15, 26, FontWeight.Normal),
    bodyMedium = style(15, 26, FontWeight.Normal),
    bodySmall = style(13, 22, FontWeight.Normal),
    labelLarge = style(15, 22, FontWeight.Medium),
    labelMedium = style(13, 20, FontWeight.Medium),
    labelSmall = style(13, 20, FontWeight.Medium),
)
