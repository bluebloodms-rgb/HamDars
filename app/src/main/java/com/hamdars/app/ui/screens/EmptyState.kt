package com.hamdars.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

// NOTE: milestone 1 — Today screen shows only the Jalali date header and an
// empty timeline/empty states. Timeline merging (sessions + fixed blocks +
// plan chunks), deadlines card and habits land in Milestone 4.

/** Shared friendly empty-state composable used by every list screen (§2). */
@Composable
fun EmptyState(message: String, actionHint: String? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(Spacing.S6),
        ) {
            // §15.5: small flat illustration in the brand palette (no glyphs) —
            // a rounded tile in the primary-container tonal role.
            Box(
                Modifier
                    .size(Spacing.S7.times(1.5f))
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(Radius.Card),
                    ),
            )
            Spacer(Modifier.height(Spacing.S4))
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (actionHint != null) {
                Spacer(Modifier.height(Spacing.S2))
                Text(
                    actionHint,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A small colored bar representing one item on a timeline. */
@Composable
fun TimelineBar(name: String, timeText: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(Spacing.S3),
        ) {
            Box(
                Modifier
                    .size(Spacing.S3)
                    .background(color, RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.size(Spacing.S3))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(timeText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
