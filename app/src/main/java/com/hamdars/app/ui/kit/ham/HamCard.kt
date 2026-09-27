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
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

/**
 * Standard card (v3): radius 20, surface color, level-1 elevation, press
 * spring on tap (D5 catalog: scale 0.97 + springy return + light haptic).
 *
 * [contentPadding] defaults to the M3 card padding, so every existing call site is
 * unchanged. The settings *list* idiom of mockup `19-ai-settings.html` needs the
 * tighter `4/12` the mockup draws, and that is a per-call difference rather than a
 * new kind of card — so it is a parameter, not a second component.
 */
@Composable
fun HamCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Radius.Card)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Spacing.S1),
        modifier = modifier.then(
            if (onClick != null) Modifier.hamPress(onClick = onClick)
            else Modifier,
        ),
        content = { Column(Modifier.padding(contentPadding)) { content() } },
    )
}
