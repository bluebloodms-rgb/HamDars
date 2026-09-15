package com.hamdars.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.data.onboarding.WhatsNew
import com.hamdars.app.ui.theme.Spacing

/**
 * One-time upgrade changelog (§16.3): existing installs (DB present) get
 * this bottom sheet instead of the welcome carousel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(Spacing.S4)) {
            Text("تازه‌ها", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(Spacing.S2))
            WhatsNew.notes.forEach { note ->
                Text(
                    "• $note",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = Spacing.S1),
                )
            }
            Spacer(Modifier.height(Spacing.S3))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("فهمیدم")
            }
            Spacer(Modifier.height(Spacing.S2))
        }
    }
}
