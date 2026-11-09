package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.lazhvard.theme.Space

/**
 * An empty screen is an invitation to act: say what goes here and offer the
 * one action that fills it. Start-aligned like all body copy.
 */
@Composable
fun LzEmpty(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(Space.S5),
        verticalArrangement = Arrangement.spacedBy(Space.S3),
        horizontalAlignment = Alignment.Start,
    ) {
        LzMedallion(progress = 0f, size = 64.dp)
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionText != null && onAction != null) LzButton(actionText, onAction)
    }
}
