package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

/**
 * Standard card variants (v3): radius 20, press spring on tap
 * (D5 catalog: scale 0.97 + springy return + light haptic).
 *
 * [contentPadding] defaults to the M3 card padding, so every existing call site is
 * unchanged. The settings *list* idiom of mockup `19-ai-settings.html` needs the
 * tighter `4/12` the mockup draws, and that is a per-call difference rather than a
 * new kind of card — so it is a parameter, not a second component.
 */
enum class HamCardVariant { Elevated, Outlined, Filled }

@Composable
fun HamCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    variant: HamCardVariant = HamCardVariant.Elevated,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Radius.Card)
    
    val colors: androidx.compose.material3.CardColors
    val elevation: androidx.compose.material3.CardElevation
    val border: androidx.compose.foundation.BorderStroke?

    when (variant) {
        HamCardVariant.Elevated -> {
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            elevation = CardDefaults.cardElevation(defaultElevation = Spacing.S1)
            border = null
        }
        HamCardVariant.Outlined -> {
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }
        HamCardVariant.Filled -> {
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            border = null
        }
    }

    Card(
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        modifier = modifier.then(
            if (onClick != null) Modifier.hamPress(onClick = onClick)
            else Modifier,
        ),
        content = { Column(Modifier.padding(contentPadding)) { content() } },
    )
}