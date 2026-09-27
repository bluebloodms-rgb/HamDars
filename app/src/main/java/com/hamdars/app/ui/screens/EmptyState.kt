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

/**
 * Shared empty state for every list screen (§2).
 *
 * This is now a thin delegate to `HamEmptyState` rather than a second
 * implementation. It used to draw a plain `primaryContainer` tile with no art,
 * and eight screens were still calling it while the rest of the app had moved
 * to the marks ported from the design package — so the same "nothing here" state
 * looked like two different screens depending on which list you opened.
 *
 * One delegate fixes all of them at once, and there is now exactly one place
 * where an empty state is defined. [art] defaults to [HamEmptyArt.Tasks] for
 * callers that have no strong opinion; screens whose subject is obvious pass
 * their own.
 */
@Composable
fun EmptyState(
    message: String,
    actionHint: String? = null,
    art: com.hamdars.app.ui.kit.ham.HamEmptyArt = com.hamdars.app.ui.kit.ham.HamEmptyArt.Tasks,
) {
    com.hamdars.app.ui.kit.ham.HamEmptyState(
        art = art,
        message = message,
        actionHint = actionHint.orEmpty(),
    )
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
