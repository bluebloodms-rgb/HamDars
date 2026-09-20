package com.hamdars.app.ui.theme

import androidx.compose.material3.Typography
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

/**
 * App type scale (v3 "Blossom"): display 34/700 (heroes + big numbers only),
 * headline 26/700, title 18/600, body 16/400 ×1.6, label 13/500.
 * Times and list numbers use tabular figures where the font supports them.
 */
val HamdarsTypography = Typography(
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
