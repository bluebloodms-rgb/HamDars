package com.hamdars.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.hamdars.app.data.onboarding.CoachTours
import com.hamdars.app.ui.theme.Spacing

/**
 * Coach marks overlay (§16.2): dims the screen and walks the user through
 * the screen's 2–4 highlights with short Persian text + بعدی/رد کردن.
 *
 * Implementation note: full-spotlight cutouts need anchor-measured
 * coordinates; this version uses a centered card sequence instead of fake
 * cutouts — honest, readable, and jank-free on the test device. The anchor
 * ids are kept on the tour data so true spotlights can be plugged in later
 * without changing callers.
 */
@Composable
fun CoachMarksOverlay(screen: String, onDone: () -> Unit) {
    val tips = remember(screen) { CoachTours.forScreen(screen) }
    if (tips.isEmpty()) { onDone(); return }
    var index by remember { mutableIntStateOf(0) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
            .clickable(enabled = false, onClick = {}),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .padding(Spacing.S6)
                .clip(RoundedCornerShape(com.hamdars.app.ui.theme.Radius.Sheet))
                .background(MaterialTheme.colorScheme.surface)
                .padding(Spacing.S4),
        ) {
            Text("راهنمای صفحه", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(Spacing.S2))
            Text(tips[index].text, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Spacing.S2))
            PagerDots(index, tips.size)
            Spacer(Modifier.height(Spacing.S2))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onDone) { Text("رد کردن") }
                Button(onClick = { if (index < tips.size - 1) index++ else onDone() }) {
                    Text(if (index < tips.size - 1) "بعدی" else "فهمیدم")
                }
            }
        }
    }
}
