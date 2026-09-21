package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

/**
 * Standard card (v3): radius 20, surface color, level-1 elevation.
 * Press physics (scale 0.97 + radius −4, springy return) lands in the D5
 * motion pass; this component owns shape/color/elevation only.
 */
@Composable
fun HamCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Radius.Card)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Spacing.S1),
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick)
            else Modifier,
        ),
        content = content,
    )
}
